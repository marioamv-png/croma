package com.croma.tv.model

import kotlinx.serialization.Serializable

@Serializable
enum class MediaSourceType {
    LOCAL,
    USB,
    NETWORK_STREAM,
    SMB,
    FTP,
    SFTP,
    NFS,
    UPNP
}

@Serializable
data class VideoItem(
    val id: String,
    val title: String,
    val uri: String,
    val filePath: String? = null,
    val folderName: String = "Videos",
    val folderPath: String = "",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String = "video/*",
    val dateAddedSec: Long = 0L,
    val sourceType: MediaSourceType = MediaSourceType.LOCAL,
    val externalSubtitleUri: String? = null
) {
    val resolutionBadge: String?
        get() = when {
            height >= 2160 || width >= 3840 -> "4K"
            height >= 1440 -> "2K"
            height >= 1080 -> "1080p"
            height >= 720 -> "720p"
            height > 0 -> "${height}p"
            else -> null
        }

    val extensionBadge: String
        get() {
            val raw = (filePath ?: uri).substringBefore('?').substringAfterLast('.', "")
            return if (raw.length in 2..5) raw.uppercase() else "VIDEO"
        }
}

data class VideoFolder(
    val name: String,
    val path: String,
    val videos: List<VideoItem>
) {
    val count: Int get() = videos.size
    val totalDurationMs: Long get() = videos.sumOf { it.durationMs }
}

@Serializable
data class PlaybackProgress(
    val mediaId: String,
    val uri: String,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastPlayedEpochMs: Long,
    val sourceType: MediaSourceType = MediaSourceType.LOCAL,
    val filePath: String? = null,
    val audioTrackId: Int? = null,
    val subtitleTrackId: Int? = null,
    val externalSubtitleUri: String? = null
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val isCompleted: Boolean
        get() = durationMs > 0L && progressFraction >= 0.94f
}

@Serializable
data class VideoBookmark(
    val id: String,
    val mediaUri: String,
    val label: String,
    val positionMs: Long,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class VideoPlaylist(
    val id: String,
    val name: String,
    val items: List<VideoItem> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
enum class NetworkProtocol(val scheme: String, val defaultPort: Int, val displayName: String) {
    SMB("smb", 445, "SMB / Samba (Windows / NAS)"),
    FTP("ftp", 21, "FTP"),
    SFTP("sftp", 22, "SFTP (SSH)"),
    NFS("nfs", 2049, "NFS"),
    HTTP("http", 80, "HTTP / WebDAV"),
    HTTPS("https", 443, "HTTPS / WebDAV")
}

@Serializable
data class NetworkServer(
    val id: String,
    val name: String,
    val protocol: NetworkProtocol,
    val host: String,
    val port: Int = protocol.defaultPort,
    val sharePath: String = "",
    val username: String = "",
    val password: String = ""
) {
    fun buildUri(): String {
        val creds = buildString {
            if (username.isNotBlank()) {
                append(username)
                if (password.isNotBlank()) {
                    append(":")
                    append(password)
                }
                append("@")
            }
        }
        val portSegment = if (port > 0 && port != protocol.defaultPort) ":$port" else ""
        val cleanPath = sharePath.trim().trimStart('/')
        val pathSegment = if (cleanPath.isNotEmpty()) "/$cleanPath" else "/"
        return "${protocol.scheme}://$creds$host$portSegment$pathSegment"
    }
}

@Serializable
data class StreamHistoryItem(
    val uri: String,
    val title: String,
    val lastPlayedEpochMs: Long,
    val isFavorite: Boolean = false
)

enum class BrowserEntryType {
    STORAGE_ROOT,
    DIRECTORY,
    VIDEO,
    SUBTITLE,
    NETWORK_SERVER
}

data class BrowserEntry(
    val id: String,
    val name: String,
    val pathOrUri: String,
    val type: BrowserEntryType,
    val sizeBytes: Long = 0L,
    val childCount: Int? = null,
    val subtitleHint: String? = null,
    val artworkUrl: String? = null
)

enum class VideoSortOrder(val label: String) {
    NAME_ASC("Nombre (A-Z)"),
    NAME_DESC("Nombre (Z-A)"),
    DATE_DESC("Más recientes"),
    DURATION_DESC("Mayor duración"),
    SIZE_DESC("Mayor tamaño")
}
