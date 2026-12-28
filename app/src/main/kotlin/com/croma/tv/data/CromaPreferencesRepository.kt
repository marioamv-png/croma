package com.croma.tv.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.croma.tv.model.CromaSettings
import com.croma.tv.model.NetworkServer
import com.croma.tv.model.PlaybackProgress
import com.croma.tv.model.StreamHistoryItem
import com.croma.tv.model.VideoBookmark
import com.croma.tv.model.VideoItem
import com.croma.tv.model.VideoPlaylist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.cromaDataStore: DataStore<Preferences> by preferencesDataStore(name = "croma_tv_store")

class CromaPreferencesRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val SETTINGS = stringPreferencesKey("settings_json")
        val WATCH_HISTORY = stringPreferencesKey("watch_history_json")
        val BOOKMARKS = stringPreferencesKey("bookmarks_json")
        val PLAYLISTS = stringPreferencesKey("playlists_json")
        val NETWORK_SERVERS = stringPreferencesKey("network_servers_json")
        val STREAM_HISTORY = stringPreferencesKey("stream_history_json")
        val FAVORITE_FOLDERS = stringPreferencesKey("favorite_folders_json")
        val FAVORITE_VIDEOS = stringPreferencesKey("favorite_videos_json")
    }

    val settingsFlow: Flow<CromaSettings> = context.cromaDataStore.data.map { prefs ->
        prefs[Keys.SETTINGS]?.let { decodeOrDefault(it, CromaSettings()) } ?: CromaSettings()
    }

    val watchHistoryFlow: Flow<List<PlaybackProgress>> = context.cromaDataStore.data.map { prefs ->
        prefs[Keys.WATCH_HISTORY]?.let { decodeOrDefault(it, emptyList<PlaybackProgress>()) }
            ?.sortedByDescending { it.lastPlayedEpochMs }
            ?: emptyList()
    }

    val bookmarksFlow: Flow<List<VideoBookmark>> = context.cromaDataStore.data.map { prefs ->
        prefs[Keys.BOOKMARKS]?.let { decodeOrDefault(it, emptyList<VideoBookmark>()) } ?: emptyList()
    }

    val playlistsFlow: Flow<List<VideoPlaylist>> = context.cromaDataStore.data.map { prefs ->
        prefs[Keys.PLAYLISTS]?.let { decodeOrDefault(it, emptyList<VideoPlaylist>()) } ?: emptyList()
    }

    val networkServersFlow: Flow<List<NetworkServer>> = context.cromaDataStore.data.map { prefs ->
        prefs[Keys.NETWORK_SERVERS]?.let { decodeOrDefault(it, emptyList<NetworkServer>()) } ?: emptyList()
    }

    val streamHistoryFlow: Flow<List<StreamHistoryItem>> = context.cromaDataStore.data.map { prefs ->
        prefs[Keys.STREAM_HISTORY]?.let { decodeOrDefault(it, emptyList<StreamHistoryItem>()) }
            ?.sortedByDescending { it.lastPlayedEpochMs }
            ?: emptyList()
    }

    val favoriteFoldersFlow: Flow<List<String>> = context.cromaDataStore.data.map { prefs ->
        prefs[Keys.FAVORITE_FOLDERS]?.let { decodeOrDefault(it, emptyList<String>()) } ?: emptyList()
    }

    val favoriteVideosFlow: Flow<List<VideoItem>> = context.cromaDataStore.data.map { prefs ->
        prefs[Keys.FAVORITE_VIDEOS]?.let { decodeOrDefault(it, emptyList<VideoItem>()) } ?: emptyList()
    }

    suspend fun updateSettings(transform: (CromaSettings) -> CromaSettings) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.SETTINGS]?.let { decodeOrDefault(it, CromaSettings()) } ?: CromaSettings()
            prefs[Keys.SETTINGS] = json.encodeToString(transform(current))
        }
    }

    suspend fun getProgressForUri(uri: String): PlaybackProgress? {
        return watchHistoryFlow.first().firstOrNull { it.uri == uri }
    }

    suspend fun savePlaybackProgress(progress: PlaybackProgress) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.WATCH_HISTORY]?.let {
                decodeOrDefault(it, emptyList<PlaybackProgress>())
            } ?: emptyList()
            val updated = (listOf(progress) + current.filterNot { it.uri == progress.uri })
                .take(80)
            prefs[Keys.WATCH_HISTORY] = json.encodeToString(updated)
        }
    }

    suspend fun clearWatchHistory() {
        context.cromaDataStore.edit { prefs ->
            prefs[Keys.WATCH_HISTORY] = json.encodeToString(emptyList<PlaybackProgress>())
        }
    }

    suspend fun removeFromHistory(uri: String) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.WATCH_HISTORY]?.let {
                decodeOrDefault(it, emptyList<PlaybackProgress>())
            } ?: emptyList()
            prefs[Keys.WATCH_HISTORY] = json.encodeToString(current.filterNot { it.uri == uri })
        }
    }

    suspend fun addBookmark(mediaUri: String, label: String, positionMs: Long) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.BOOKMARKS]?.let {
                decodeOrDefault(it, emptyList<VideoBookmark>())
            } ?: emptyList()
            val bookmark = VideoBookmark(
                id = UUID.randomUUID().toString(),
                mediaUri = mediaUri,
                label = label,
                positionMs = positionMs
            )
            prefs[Keys.BOOKMARKS] = json.encodeToString(current + bookmark)
        }
    }

    suspend fun removeBookmark(bookmarkId: String) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.BOOKMARKS]?.let {
                decodeOrDefault(it, emptyList<VideoBookmark>())
            } ?: emptyList()
            prefs[Keys.BOOKMARKS] = json.encodeToString(current.filterNot { it.id == bookmarkId })
        }
    }

    suspend fun createPlaylist(name: String, initialItems: List<VideoItem> = emptyList()) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.PLAYLISTS]?.let {
                decodeOrDefault(it, emptyList<VideoPlaylist>())
            } ?: emptyList()
            val playlist = VideoPlaylist(
                id = UUID.randomUUID().toString(),
                name = trimmed,
                items = initialItems
            )
            prefs[Keys.PLAYLISTS] = json.encodeToString(listOf(playlist) + current)
        }
    }

    suspend fun addVideoToPlaylist(playlistId: String, video: VideoItem) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.PLAYLISTS]?.let {
                decodeOrDefault(it, emptyList<VideoPlaylist>())
            } ?: emptyList()
            val updated = current.map { playlist ->
                if (playlist.id == playlistId && playlist.items.none { it.uri == video.uri }) {
                    playlist.copy(items = playlist.items + video)
                } else {
                    playlist
                }
            }
            prefs[Keys.PLAYLISTS] = json.encodeToString(updated)
        }
    }

    suspend fun removeVideoFromPlaylist(playlistId: String, videoUri: String) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.PLAYLISTS]?.let {
                decodeOrDefault(it, emptyList<VideoPlaylist>())
            } ?: emptyList()
            val updated = current.map { playlist ->
                if (playlist.id == playlistId) {
                    playlist.copy(items = playlist.items.filterNot { it.uri == videoUri })
                } else {
                    playlist
                }
            }
            prefs[Keys.PLAYLISTS] = json.encodeToString(updated)
        }
    }

    suspend fun deletePlaylist(playlistId: String) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.PLAYLISTS]?.let {
                decodeOrDefault(it, emptyList<VideoPlaylist>())
            } ?: emptyList()
            prefs[Keys.PLAYLISTS] = json.encodeToString(current.filterNot { it.id == playlistId })
        }
    }

    suspend fun saveNetworkServer(server: NetworkServer) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.NETWORK_SERVERS]?.let {
                decodeOrDefault(it, emptyList<NetworkServer>())
            } ?: emptyList()
            val updated = listOf(server) + current.filterNot { it.id == server.id }
            prefs[Keys.NETWORK_SERVERS] = json.encodeToString(updated)
        }
    }

    suspend fun removeNetworkServer(serverId: String) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.NETWORK_SERVERS]?.let {
                decodeOrDefault(it, emptyList<NetworkServer>())
            } ?: emptyList()
            prefs[Keys.NETWORK_SERVERS] = json.encodeToString(current.filterNot { it.id == serverId })
        }
    }

    suspend fun recordStream(uri: String, title: String) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.STREAM_HISTORY]?.let {
                decodeOrDefault(it, emptyList<StreamHistoryItem>())
            } ?: emptyList()
            val existing = current.firstOrNull { it.uri == uri }
            val item = StreamHistoryItem(
                uri = uri,
                title = title.ifBlank { uri.substringAfterLast('/').ifBlank { uri } },
                lastPlayedEpochMs = System.currentTimeMillis(),
                isFavorite = existing?.isFavorite ?: false
            )
            val updated = (listOf(item) + current.filterNot { it.uri == uri }).take(40)
            prefs[Keys.STREAM_HISTORY] = json.encodeToString(updated)
        }
    }

    suspend fun toggleStreamFavorite(uri: String) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.STREAM_HISTORY]?.let {
                decodeOrDefault(it, emptyList<StreamHistoryItem>())
            } ?: emptyList()
            val updated = current.map {
                if (it.uri == uri) it.copy(isFavorite = !it.isFavorite) else it
            }
            prefs[Keys.STREAM_HISTORY] = json.encodeToString(updated)
        }
    }

    suspend fun toggleFavoriteFolder(path: String) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_FOLDERS]?.let {
                decodeOrDefault(it, emptyList<String>())
            } ?: emptyList()
            val updated = if (path in current) current - path else listOf(path) + current
            prefs[Keys.FAVORITE_FOLDERS] = json.encodeToString(updated)
        }
    }

    suspend fun toggleFavoriteVideo(video: VideoItem) {
        context.cromaDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_VIDEOS]?.let {
                decodeOrDefault(it, emptyList<VideoItem>())
            } ?: emptyList()
            val updated = if (current.any { it.uri == video.uri }) {
                current.filterNot { it.uri == video.uri }
            } else {
                listOf(video) + current
            }
            prefs[Keys.FAVORITE_VIDEOS] = json.encodeToString(updated)
        }
    }

    private inline fun <reified T> decodeOrDefault(raw: String, default: T): T {
        return runCatching { json.decodeFromString<T>(raw) }.getOrDefault(default)
    }
}
