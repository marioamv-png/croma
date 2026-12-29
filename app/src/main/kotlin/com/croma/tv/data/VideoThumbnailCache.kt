package com.croma.tv.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import com.croma.tv.model.MediaSourceType
import com.croma.tv.model.VideoItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

class VideoThumbnailCache(private val context: Context) {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(2)

    private val diskCacheDir: File by lazy {
        File(context.cacheDir, "croma_thumbs").apply { mkdirs() }
    }

    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
    private val cacheSizeKb = (maxMemoryKb / 8).coerceIn(8 * 1024, 24 * 1024)

    private val memoryCache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Bitmap?>>()

    suspend fun getThumbnail(video: VideoItem): Bitmap? {
        memoryCache.get(video.uri)?.let { return it }
        if (video.sourceType != MediaSourceType.LOCAL && video.sourceType != MediaSourceType.USB) {
            return null
        }

        // Deduplicate concurrent requests for the same video URI while scrolling fast
        val existing = inFlight[video.uri]
        if (existing != null) {
            return existing.await()
        }

        val deferred = CompletableDeferred<Bitmap?>()
        val raced = inFlight.putIfAbsent(video.uri, deferred)
        if (raced != null) {
            return raced.await()
        }

        return try {
            val bitmap = withContext(decodeDispatcher) {
                loadFromDiskCache(video.uri) ?: extractAndCache(video)
            }
            bitmap?.also { memoryCache.put(video.uri, it) }
            deferred.complete(bitmap)
            bitmap
        } catch (_: Throwable) {
            deferred.complete(null)
            null
        } finally {
            inFlight.remove(video.uri, deferred)
        }
    }

    suspend fun getRemotePreview(uriString: String, artworkUrl: String? = null): Bitmap? {
        val cacheKey = artworkUrl ?: uriString
        memoryCache.get(cacheKey)?.let { return it }

        val isHttpVideo = uriString.startsWith("http://", ignoreCase = true) ||
            uriString.startsWith("https://", ignoreCase = true)
        if (artworkUrl.isNullOrBlank() && !isHttpVideo) {
            return null
        }

        val existing = inFlight[cacheKey]
        if (existing != null) {
            return existing.await()
        }

        val deferred = CompletableDeferred<Bitmap?>()
        val raced = inFlight.putIfAbsent(cacheKey, deferred)
        if (raced != null) {
            return raced.await()
        }

        return try {
            val bitmap = withContext(decodeDispatcher) {
                loadFromDiskCache(cacheKey) ?: fetchRemotePreview(uriString, artworkUrl)?.also { bmp ->
                    saveToDiskCache(cacheKey, bmp)
                }
            }
            bitmap?.also { memoryCache.put(cacheKey, it) }
            deferred.complete(bitmap)
            bitmap
        } catch (_: Throwable) {
            deferred.complete(null)
            null
        } finally {
            inFlight.remove(cacheKey, deferred)
        }
    }

    private fun fetchRemotePreview(uriString: String, artworkUrl: String?): Bitmap? {
        // 1. Prefer DLNA/UPnP artwork image if advertised by the server
        if (!artworkUrl.isNullOrBlank()) {
            val art = runCatching {
                val conn = (URL(artworkUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3_000
                    readTimeout = 3_000
                    instanceFollowRedirects = true
                }
                conn.inputStream.use { input ->
                    val opts = BitmapFactory.Options().apply {
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    BitmapFactory.decodeStream(input, null, opts)
                }
            }.getOrNull()
            if (art != null) {
                val compact = toCompactRgb565(art)
                if (compact !== art) art.recycle()
                return compact
            }
        }

        // 2. Fallback: extract a remote video frame for HTTP/HTTPS media streams
        if (uriString.startsWith("http://", ignoreCase = true) ||
            uriString.startsWith("https://", ignoreCase = true)
        ) {
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(uriString, emptyMap())
                val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        3_000_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        360,
                        202
                    )
                } else {
                    retriever.getFrameAtTime(3_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } ?: return null
                val compact = toCompactRgb565(raw)
                if (compact !== raw) raw.recycle()
                compact
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
        return null
    }

    private fun extractAndCache(video: VideoItem): Bitmap? {
        val raw = runCatching {
            val uri = Uri.parse(video.uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.scheme == "content") {
                context.contentResolver.loadThumbnail(uri, Size(360, 202), null)
            } else {
                extractFrame(video)
            }
        }.getOrNull() ?: runCatching { extractFrame(video) }.getOrNull() ?: return null

        val compact = toCompactRgb565(raw)
        if (compact !== raw) {
            raw.recycle()
        }
        saveToDiskCache(video.uri, compact)
        return compact
    }

    private fun extractFrame(video: VideoItem): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            if (!video.filePath.isNullOrBlank()) {
                retriever.setDataSource(video.filePath)
            } else {
                retriever.setDataSource(context, Uri.parse(video.uri))
            }
            val targetTimeUs = if (video.durationMs > 10_000L) 5_000_000L else 1_000_000L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    targetTimeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    360,
                    202
                )
            } else {
                retriever.getFrameAtTime(targetTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun toCompactRgb565(source: Bitmap): Bitmap {
        if (source.config == Bitmap.Config.RGB_565 && source.width <= 360) return source
        val scaled = if (source.width > 360) {
            val targetHeight = ((source.height.toFloat() / source.width.toFloat()) * 360f)
                .toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(source, 360, targetHeight, true)
        } else {
            source
        }
        val rgb565 = scaled.copy(Bitmap.Config.RGB_565, false)
        if (scaled !== source && rgb565 != null) {
            scaled.recycle()
        }
        return rgb565 ?: scaled
    }

    private fun diskFileForKey(key: String): File {
        val digest = MessageDigest.getInstance("MD5").digest(key.toByteArray())
        val hex = digest.joinToString("") { "%02x".format(it) }
        return File(diskCacheDir, "$hex.jpg")
    }

    private fun loadFromDiskCache(key: String): Bitmap? {
        val file = diskFileForKey(key)
        if (!file.exists()) return null
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }.getOrNull()
    }

    private fun saveToDiskCache(key: String, bitmap: Bitmap) {
        runCatching {
            val file = diskFileForKey(key)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
            }
        }
    }
}
