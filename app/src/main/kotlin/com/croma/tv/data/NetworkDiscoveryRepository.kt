package com.croma.tv.data

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import com.croma.tv.model.BrowserEntry
import com.croma.tv.model.BrowserEntryType
import com.croma.tv.model.MediaSourceType
import com.croma.tv.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaDiscoverer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.interfaces.IMediaList
import kotlin.coroutines.resume

class NetworkDiscoveryRepository(private val context: Context) {

    private var libVlc: LibVLC? = null
    private val activeDiscoverers = mutableListOf<MediaDiscoverer>()
    private var multicastLock: WifiManager.MulticastLock? = null

    private val _lanDevices = MutableStateFlow<List<BrowserEntry>>(emptyList())
    val lanDevices: StateFlow<List<BrowserEntry>> = _lanDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private fun ensureLibVlc(): LibVLC {
        return libVlc ?: LibVLC(
            context,
            arrayListOf("--no-drop-late-frames", "--no-skip-frames", "--network-caching=1500")
        ).also { libVlc = it }
    }

    fun startLanDiscovery() {
        stopLanDiscovery()
        _isScanning.value = true
        _lanDevices.value = emptyList()

        runCatching {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifiManager?.createMulticastLock("croma_lan_discovery")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        val vlc = runCatching { ensureLibVlc() }.getOrNull() ?: run {
            _isScanning.value = false
            return
        }

        val descriptors = runCatching {
            MediaDiscoverer.list(vlc, MediaDiscoverer.Description.Category.Lan)
        }.getOrNull().orEmpty()

        val foundMap = LinkedHashMap<String, BrowserEntry>()

        descriptors.forEach { desc ->
            runCatching {
                val discoverer = MediaDiscoverer(vlc, desc.name)
                val list = discoverer.mediaList
                list?.setEventListener(
                    IMediaList.EventListener { event ->
                        if (event.type == IMediaList.Event.ItemAdded) {
                            val media = event.media ?: return@EventListener
                            val uriStr = media.uri?.toString() ?: return@EventListener
                            val title = media.getMeta(IMedia.Meta.Title)
                                ?: media.uri?.host
                                ?: uriStr
                            val protocolBadge = desc.longName ?: desc.name.uppercase()
                            synchronized(foundMap) {
                                foundMap[uriStr] = BrowserEntry(
                                    id = "lan_${uriStr.hashCode()}",
                                    name = title,
                                    pathOrUri = uriStr,
                                    type = BrowserEntryType.NETWORK_SERVER,
                                    subtitleHint = "$protocolBadge · $uriStr"
                                )
                                _lanDevices.value = foundMap.values.toList()
                            }
                        }
                    },
                    Handler(Looper.getMainLooper())
                )
                if (discoverer.start()) {
                    activeDiscoverers += discoverer
                } else {
                    discoverer.release()
                }
            }
        }
    }

    fun stopLanDiscovery() {
        activeDiscoverers.forEach { discoverer ->
            runCatching {
                discoverer.stop()
                discoverer.release()
            }
        }
        activeDiscoverers.clear()
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
        multicastLock = null
        _isScanning.value = false
    }

    /**
     * Browses a remote network share (SMB, FTP, SFTP, NFS, UPnP/DLNA) using LibVLC's
     * native directory parser — exactly the same mechanism VLC for Android uses.
     */
    suspend fun browseRemoteUri(remoteUri: String, cachingMs: Int = 1500): Result<List<BrowserEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val vlc = ensureLibVlc()
                val media = Media(vlc, Uri.parse(remoteUri)).apply {
                    addOption(":network-caching=$cachingMs")
                    addOption(":smb-force-v1=0")
                }

                val entries = withTimeoutOrNull(8_000L) {
                    suspendCancellableCoroutine<List<BrowserEntry>> { continuation ->
                        val collected = LinkedHashMap<String, BrowserEntry>()
                        val subItems = media.subItems()

                        fun finish() {
                            if (continuation.isActive) {
                                continuation.resume(collected.values.toList())
                            }
                        }

                        subItems.setEventListener(
                            IMediaList.EventListener { event ->
                                if (event.type == IMediaList.Event.ItemAdded) {
                                    val child = event.media ?: return@EventListener
                                    val uriStr = child.uri?.toString() ?: return@EventListener
                                    val rawName = child.getMeta(IMedia.Meta.Title)
                                        ?: Uri.decode(uriStr.substringAfterLast('/')).ifBlank { uriStr }
                                    val isDir = child.type == IMedia.Type.Directory ||
                                        child.type == IMedia.Type.Playlist ||
                                        uriStr.endsWith("/")
                                    val entryType = when {
                                        isDir -> BrowserEntryType.DIRECTORY
                                        LocalMediaRepository.isSubtitleFileName(rawName) -> BrowserEntryType.SUBTITLE
                                        else -> BrowserEntryType.VIDEO
                                    }
                                    val artworkUrl = child.getMeta(IMedia.Meta.ArtworkURL)
                                        ?.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
                                    synchronized(collected) {
                                        collected[uriStr] = BrowserEntry(
                                            id = "net_${uriStr.hashCode()}",
                                            name = rawName,
                                            pathOrUri = uriStr,
                                            type = entryType,
                                            subtitleHint = if (isDir) "Carpeta de red" else rawName.substringAfterLast('.', "STREAM").uppercase(),
                                            artworkUrl = artworkUrl
                                        )
                                    }
                                }
                            },
                            Handler(Looper.getMainLooper())
                        )

                        media.setEventListener { event ->
                            if (event.type == IMedia.Event.ParsedChanged) {
                                val status = event.parsedStatus
                                if (status == IMedia.ParsedStatus.Done ||
                                    status == IMedia.ParsedStatus.Failed ||
                                    status == IMedia.ParsedStatus.Timeout
                                ) {
                                    finish()
                                }
                            }
                        }

                        continuation.invokeOnCancellation {
                            runCatching {
                                media.setEventListener(null)
                                subItems.setEventListener(null, null)
                                subItems.release()
                                media.release()
                            }
                        }

                        media.parseAsync(IMedia.Parse.ParseNetwork or IMedia.Parse.FetchNetwork)
                    }
                } ?: emptyList()

                runCatching {
                    media.setEventListener(null)
                    media.release()
                }

                entries.sortedWith(
                    compareBy<BrowserEntry> { it.type != BrowserEntryType.DIRECTORY }
                        .thenBy { it.name.lowercase() }
                )
            }
        }

    fun remoteEntryToVideoItem(entry: BrowserEntry): VideoItem {
        val lower = entry.pathOrUri.lowercase()
        val source = when {
            lower.startsWith("smb://") -> MediaSourceType.SMB
            lower.startsWith("ftp://") -> MediaSourceType.FTP
            lower.startsWith("sftp://") -> MediaSourceType.SFTP
            lower.startsWith("nfs://") -> MediaSourceType.NFS
            lower.startsWith("upnp://") -> MediaSourceType.UPNP
            else -> MediaSourceType.NETWORK_STREAM
        }
        return VideoItem(
            id = "net_${entry.pathOrUri.hashCode()}",
            title = entry.name.substringBeforeLast('.').ifBlank { entry.name },
            uri = entry.pathOrUri,
            folderName = "Red",
            sourceType = source
        )
    }

    fun release() {
        stopLanDiscovery()
        runCatching { libVlc?.release() }
        libVlc = null
    }
}
