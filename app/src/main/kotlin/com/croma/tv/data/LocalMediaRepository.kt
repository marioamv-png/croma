package com.croma.tv.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.MediaStore
import com.croma.tv.model.BrowserEntry
import com.croma.tv.model.BrowserEntryType
import com.croma.tv.model.MediaSourceType
import com.croma.tv.model.VideoFolder
import com.croma.tv.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LocalMediaRepository(private val context: Context) {

    companion object {
        val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm",
            "ts", "m2ts", "mts", "mpg", "mpeg", "m4v", "3gp",
            "3g2", "vob", "ogv", "ogm", "divx", "xvid", "rmvb",
            "asf", "f4v", "iso"
        )

        val SUBTITLE_EXTENSIONS = setOf(
            "srt", "ass", "ssa", "vtt", "sub", "smi", "idx", "sup"
        )

        fun isVideoFileName(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in VIDEO_EXTENSIONS
        }

        fun isSubtitleFileName(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in SUBTITLE_EXTENSIONS
        }
    }

    suspend fun scanLocalVideos(): List<VideoItem> = withContext(Dispatchers.IO) {
        val discoveredByKey = LinkedHashMap<String, VideoItem>()
        val subtitleDirCache = HashMap<String, List<File>>()

        fun cachedSubtitleFor(filePath: String?): String? {
            if (filePath.isNullOrBlank()) return null
            val videoFile = File(filePath)
            val parent = videoFile.parentFile ?: return null
            val subs = subtitleDirCache.getOrPut(parent.absolutePath) {
                parent.listFiles()?.filter { it.isFile && isSubtitleFileName(it.name) }.orEmpty()
            }
            if (subs.isEmpty()) return null
            val baseName = videoFile.nameWithoutExtension.lowercase()
            val match = subs.firstOrNull { it.nameWithoutExtension.lowercase() == baseName }
                ?: subs.firstOrNull { it.nameWithoutExtension.lowercase().startsWith("$baseName.") }
            return match?.let { Uri.fromFile(it).toString() }
        }

        // 1. Scan Android MediaStore for fast indexed metadata (duration, resolution, thumbnails)
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DATA
        )

        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val displayName = cursor.getString(nameCol) ?: cursor.getString(titleCol) ?: "Video $id"
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val parentFile = filePath?.let { File(it).parentFile }
                    val folderName = cursor.getString(bucketCol) ?: parentFile?.name ?: "Videos"
                    val folderPath = parentFile?.absolutePath ?: ""
                    val isUsb = filePath != null &&
                        !filePath.startsWith(Environment.getExternalStorageDirectory().absolutePath)

                    val item = VideoItem(
                        id = "ms_$id",
                        title = displayName.substringBeforeLast('.').ifBlank { displayName },
                        uri = contentUri.toString(),
                        filePath = filePath,
                        folderName = folderName,
                        folderPath = folderPath,
                        durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                        sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                        width = cursor.getInt(widthCol).coerceAtLeast(0),
                        height = cursor.getInt(heightCol).coerceAtLeast(0),
                        mimeType = cursor.getString(mimeCol) ?: "video/*",
                        dateAddedSec = cursor.getLong(dateCol),
                        sourceType = if (isUsb) MediaSourceType.USB else MediaSourceType.LOCAL,
                        externalSubtitleUri = cachedSubtitleFor(filePath)
                    )
                    val dedupKey = filePath ?: contentUri.toString()
                    discoveredByKey[dedupKey] = item
                }
            }
        }

        // 2. Supplement with direct filesystem scan on external/USB storage (for MKV/TS/AVI/VOB missed by MediaStore)
        getStorageRoots().forEach { root ->
            val rootFile = File(root.pathOrUri)
            if (rootFile.exists() && rootFile.canRead()) {
                val isUsb = root.pathOrUri != Environment.getExternalStorageDirectory().absolutePath
                scanDirectoryShallow(rootFile, maxDepth = 4) { file ->
                    if (isVideoFileName(file.name) && !discoveredByKey.containsKey(file.absolutePath)) {
                        val fileUri = Uri.fromFile(file).toString()
                        discoveredByKey[file.absolutePath] = VideoItem(
                            id = "fs_${file.absolutePath.hashCode()}",
                            title = file.nameWithoutExtension.ifBlank { file.name },
                            uri = fileUri,
                            filePath = file.absolutePath,
                            folderName = file.parentFile?.name ?: root.name,
                            folderPath = file.parentFile?.absolutePath ?: root.pathOrUri,
                            durationMs = 0L,
                            sizeBytes = file.length(),
                            dateAddedSec = file.lastModified() / 1000L,
                            sourceType = if (isUsb) MediaSourceType.USB else MediaSourceType.LOCAL,
                            externalSubtitleUri = cachedSubtitleFor(file.absolutePath)
                        )
                    }
                }
            }
        }

        discoveredByKey.values.toList()
    }

    fun groupByFolder(videos: List<VideoItem>): List<VideoFolder> {
        return videos
            .groupBy { it.folderPath.ifBlank { it.folderName } }
            .map { (path, list) ->
                VideoFolder(
                    name = list.firstOrNull()?.folderName ?: File(path).name.ifBlank { "Videos" },
                    path = path,
                    videos = list
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun getStorageRoots(): List<BrowserEntry> {
        val roots = mutableListOf<BrowserEntry>()
        val seenPaths = mutableSetOf<String>()

        val primary = Environment.getExternalStorageDirectory()
        if (primary.exists() && seenPaths.add(primary.absolutePath)) {
            roots += BrowserEntry(
                id = "root_internal",
                name = "Almacenamiento interno",
                pathOrUri = primary.absolutePath,
                type = BrowserEntryType.STORAGE_ROOT,
                subtitleHint = primary.absolutePath
            )
        }

        // Discover mounted USB drives & SD cards via /storage and StorageManager
        val storageDir = File("/storage")
        storageDir.listFiles()?.forEach { candidate ->
            if (candidate.isDirectory &&
                candidate.name !in setOf("emulated", "self") &&
                candidate.canRead() &&
                seenPaths.add(candidate.absolutePath)
            ) {
                roots += BrowserEntry(
                    id = "root_usb_${candidate.name}",
                    name = "Unidad externa (${candidate.name})",
                    pathOrUri = candidate.absolutePath,
                    type = BrowserEntryType.STORAGE_ROOT,
                    subtitleHint = candidate.absolutePath
                )
            }
        }

        runCatching {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            sm?.storageVolumes?.forEach { volume ->
                val dir = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    volume.directory
                } else {
                    null
                }
                if (dir != null && dir.canRead() && seenPaths.add(dir.absolutePath)) {
                    val label = volume.getDescription(context) ?: dir.name
                    roots += BrowserEntry(
                        id = "root_vol_${dir.name}",
                        name = label,
                        pathOrUri = dir.absolutePath,
                        type = BrowserEntryType.STORAGE_ROOT,
                        subtitleHint = dir.absolutePath
                    )
                }
            }
        }

        return roots
    }

    suspend fun listDirectory(path: String): List<BrowserEntry> = withContext(Dispatchers.IO) {
        val dir = File(path)
        if (!dir.exists() || !dir.isDirectory || !dir.canRead()) {
            return@withContext emptyList()
        }

        val children = dir.listFiles().orEmpty()
            .filterNot { it.name.startsWith(".") }

        val folders = children
            .filter { it.isDirectory && it.canRead() }
            .sortedBy { it.name.lowercase() }
            .map { folder ->
                val mediaCount = folder.listFiles()?.count {
                    it.isDirectory || isVideoFileName(it.name) || isSubtitleFileName(it.name)
                }
                BrowserEntry(
                    id = "dir_${folder.absolutePath}",
                    name = folder.name,
                    pathOrUri = folder.absolutePath,
                    type = BrowserEntryType.DIRECTORY,
                    childCount = mediaCount
                )
            }

        val videos = children
            .filter { it.isFile && isVideoFileName(it.name) }
            .sortedBy { it.name.lowercase() }
            .map { file ->
                BrowserEntry(
                    id = "vid_${file.absolutePath}",
                    name = file.name,
                    pathOrUri = file.absolutePath,
                    type = BrowserEntryType.VIDEO,
                    sizeBytes = file.length(),
                    subtitleHint = findMatchingSubtitle(file.absolutePath)?.let { "Subtítulo detectado" }
                )
            }

        val subtitles = children
            .filter { it.isFile && isSubtitleFileName(it.name) }
            .sortedBy { it.name.lowercase() }
            .map { file ->
                BrowserEntry(
                    id = "sub_${file.absolutePath}",
                    name = file.name,
                    pathOrUri = file.absolutePath,
                    type = BrowserEntryType.SUBTITLE,
                    sizeBytes = file.length()
                )
            }

        folders + videos + subtitles
    }

    fun fileToVideoItem(path: String): VideoItem {
        val file = File(path)
        val isUsb = !path.startsWith(Environment.getExternalStorageDirectory().absolutePath)
        return VideoItem(
            id = "file_${path.hashCode()}",
            title = file.nameWithoutExtension.ifBlank { file.name },
            uri = Uri.fromFile(file).toString(),
            filePath = file.absolutePath,
            folderName = file.parentFile?.name ?: "Carpeta",
            folderPath = file.parentFile?.absolutePath ?: "",
            sizeBytes = file.length(),
            dateAddedSec = file.lastModified() / 1000L,
            sourceType = if (isUsb) MediaSourceType.USB else MediaSourceType.LOCAL,
            externalSubtitleUri = findMatchingSubtitle(file.absolutePath)
        )
    }

    fun findMatchingSubtitle(videoFilePath: String?): String? {
        if (videoFilePath.isNullOrBlank()) return null
        val videoFile = File(videoFilePath)
        val parent = videoFile.parentFile ?: return null
        val baseName = videoFile.nameWithoutExtension.lowercase()
        val siblings = parent.listFiles() ?: return null

        // Exact base-name match first (e.g. Movie.mkv -> Movie.srt or Movie.es.srt)
        val exact = siblings.firstOrNull { file ->
            file.isFile && isSubtitleFileName(file.name) &&
                file.nameWithoutExtension.lowercase() == baseName
        }
        if (exact != null) return Uri.fromFile(exact).toString()

        val prefixed = siblings.firstOrNull { file ->
            file.isFile && isSubtitleFileName(file.name) &&
                file.nameWithoutExtension.lowercase().startsWith("$baseName.")
        }
        return prefixed?.let { Uri.fromFile(it).toString() }
    }

    suspend fun findSubtitlesNearVideo(videoFilePath: String?): List<BrowserEntry> = withContext(Dispatchers.IO) {
        val searchDirs = buildList {
            videoFilePath?.let { File(it).parentFile }?.let { add(it) }
            add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS))
            add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES))
            add(Environment.getExternalStorageDirectory())
        }.distinctBy { it.absolutePath }

        val results = mutableListOf<BrowserEntry>()
        val seen = mutableSetOf<String>()

        searchDirs.forEach { dir ->
            if (dir.exists() && dir.isDirectory && dir.canRead()) {
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && isSubtitleFileName(file.name) && seen.add(file.absolutePath)) {
                        results += BrowserEntry(
                            id = "sub_pick_${file.absolutePath}",
                            name = file.name,
                            pathOrUri = Uri.fromFile(file).toString(),
                            type = BrowserEntryType.SUBTITLE,
                            sizeBytes = file.length(),
                            subtitleHint = dir.name
                        )
                    }
                }
            }
        }
        results.sortedBy { it.name.lowercase() }
    }

    private fun scanDirectoryShallow(
        dir: File,
        maxDepth: Int,
        currentDepth: Int = 0,
        onFile: (File) -> Unit
    ) {
        if (currentDepth > maxDepth) return
        val name = dir.name
        if (currentDepth > 0 && (name.startsWith(".") || name == "Android")) return
        val files = dir.listFiles() ?: return
        for (child in files) {
            if (child.isFile) {
                onFile(child)
            } else if (child.isDirectory && child.canRead()) {
                scanDirectoryShallow(child, maxDepth, currentDepth + 1, onFile)
            }
        }
    }
}
