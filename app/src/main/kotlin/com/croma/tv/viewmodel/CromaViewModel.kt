package com.croma.tv.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.croma.tv.CromaApplication
import com.croma.tv.model.BrowserEntry
import com.croma.tv.model.BrowserEntryType
import com.croma.tv.model.CromaSettings
import com.croma.tv.model.MediaSourceType
import com.croma.tv.model.NetworkServer
import com.croma.tv.model.PlaybackProgress
import com.croma.tv.model.VideoFolder
import com.croma.tv.model.VideoItem
import com.croma.tv.model.VideoPlaylist
import com.croma.tv.model.VideoSortOrder
import com.croma.tv.player.VlcPlayerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CromaSection(val label: String) {
    LIBRARY("Videos"),
    BROWSER("Directorios"),
    NETWORK("Red y Streams"),
    PLAYLISTS("Listas"),
    SETTINGS("Ajustes"),
    ABOUT("Acerca de")
}

class CromaViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as CromaApplication
    val preferencesRepository = app.preferencesRepository
    val localMediaRepository = app.localMediaRepository
    val networkDiscoveryRepository = app.networkDiscoveryRepository
    val thumbnailCache = app.thumbnailCache
    val onlineSubtitleRepository = app.onlineSubtitleRepository

    val playerController = VlcPlayerController(
        context = app,
        preferencesRepository = preferencesRepository,
        localMediaRepository = localMediaRepository,
        thumbnailCache = thumbnailCache,
        onlineSubtitleRepository = onlineSubtitleRepository
    )

    val settings: StateFlow<CromaSettings> = preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, CromaSettings())

    val watchHistory = preferencesRepository.watchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val playlists = preferencesRepository.playlistsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val savedServers = preferencesRepository.networkServersFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val streamHistory = preferencesRepository.streamHistoryFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favoriteFolders = preferencesRepository.favoriteFoldersFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val lanDevices = networkDiscoveryRepository.lanDevices
    val isScanningLan = networkDiscoveryRepository.isScanning

    private val _activeSection = MutableStateFlow(CromaSection.LIBRARY)
    val activeSection: StateFlow<CromaSection> = _activeSection.asStateFlow()

    private val _isPlayerActive = MutableStateFlow(false)
    val isPlayerActive: StateFlow<Boolean> = _isPlayerActive.asStateFlow()

    private val _videos = MutableStateFlow<List<VideoItem>>(emptyList())
    val videos: StateFlow<List<VideoItem>> = _videos.asStateFlow()

    private val _folders = MutableStateFlow<List<VideoFolder>>(emptyList())
    val folders: StateFlow<List<VideoFolder>> = _folders.asStateFlow()

    private val _isLoadingLibrary = MutableStateFlow(false)
    val isLoadingLibrary: StateFlow<Boolean> = _isLoadingLibrary.asStateFlow()

    private val _sortOrder = MutableStateFlow(VideoSortOrder.DATE_DESC)
    val sortOrder: StateFlow<VideoSortOrder> = _sortOrder.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Local File Browser State
    private val _browserPathStack = MutableStateFlow<List<String>>(emptyList())
    private val _browserCurrentPath = MutableStateFlow<String?>(null)
    val browserCurrentPath: StateFlow<String?> = _browserCurrentPath.asStateFlow()

    private val _browserEntries = MutableStateFlow<List<BrowserEntry>>(emptyList())
    val browserEntries: StateFlow<List<BrowserEntry>> = _browserEntries.asStateFlow()

    private val _isLoadingBrowser = MutableStateFlow(false)
    val isLoadingBrowser: StateFlow<Boolean> = _isLoadingBrowser.asStateFlow()

    // Remote Network Browser State
    private val _remoteUriStack = MutableStateFlow<List<String>>(emptyList())
    private val _remoteCurrentUri = MutableStateFlow<String?>(null)
    val remoteCurrentUri: StateFlow<String?> = _remoteCurrentUri.asStateFlow()

    private val _remoteEntries = MutableStateFlow<List<BrowserEntry>>(emptyList())
    val remoteEntries: StateFlow<List<BrowserEntry>> = _remoteEntries.asStateFlow()

    private val _remoteLoading = MutableStateFlow(false)
    val remoteLoading: StateFlow<Boolean> = _remoteLoading.asStateFlow()

    private val _remoteError = MutableStateFlow<String?>(null)
    val remoteError: StateFlow<String?> = _remoteError.asStateFlow()

    init {
        playerController.prewarmEngine()
        refreshLibrary()
        loadStorageRoots()
    }

    fun selectSection(section: CromaSection) {
        _activeSection.value = section
        if (section == CromaSection.BROWSER && _browserCurrentPath.value == null) {
            loadStorageRoots()
        }
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            _isLoadingLibrary.value = true
            val found = localMediaRepository.scanLocalVideos()
            _videos.value = found
            _folders.value = localMediaRepository.groupByFolder(found)
            _isLoadingLibrary.value = false
        }
    }

    fun setSortOrder(order: VideoSortOrder) {
        _sortOrder.value = order
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun loadStorageRoots() {
        _browserPathStack.value = emptyList()
        _browserCurrentPath.value = null
        _browserEntries.value = localMediaRepository.getStorageRoots()
    }

    fun openBrowserPath(path: String) {
        viewModelScope.launch {
            _isLoadingBrowser.value = true
            _browserCurrentPath.value?.let { prev ->
                if (prev != path) _browserPathStack.value = _browserPathStack.value + prev
            }
            _browserCurrentPath.value = path
            _browserEntries.value = localMediaRepository.listDirectory(path)
            _isLoadingBrowser.value = false
        }
    }

    fun navigateBrowserUp() {
        val stack = _browserPathStack.value
        if (stack.isEmpty()) {
            loadStorageRoots()
        } else {
            val previous = stack.last()
            _browserPathStack.value = stack.dropLast(1)
            viewModelScope.launch {
                _isLoadingBrowser.value = true
                _browserCurrentPath.value = previous
                _browserEntries.value = localMediaRepository.listDirectory(previous)
                _isLoadingBrowser.value = false
            }
        }
    }

    fun playBrowserEntry(entry: BrowserEntry) {
        val currentVideos = _browserEntries.value
            .filter { it.type == BrowserEntryType.VIDEO }
            .map { localMediaRepository.fileToVideoItem(it.pathOrUri) }
        val target = currentVideos.firstOrNull { it.filePath == entry.pathOrUri }
            ?: localMediaRepository.fileToVideoItem(entry.pathOrUri)
        openPlayer(target, currentVideos.ifEmpty { listOf(target) })
    }

    fun playCurrentBrowserFolderShuffled() {
        val currentVideos = _browserEntries.value
            .filter { it.type == BrowserEntryType.VIDEO }
            .map { localMediaRepository.fileToVideoItem(it.pathOrUri) }
        playShuffled(currentVideos)
    }

    fun startLanScan() {
        networkDiscoveryRepository.startLanDiscovery()
    }

    fun browseRemoteUri(uri: String) {
        viewModelScope.launch {
            _remoteLoading.value = true
            _remoteError.value = null
            _remoteCurrentUri.value?.let { prev ->
                if (prev != uri) _remoteUriStack.value = _remoteUriStack.value + prev
            }
            _remoteCurrentUri.value = uri
            val result = networkDiscoveryRepository.browseRemoteUri(uri, settings.value.networkCachingMs)
            result.onSuccess { entries ->
                _remoteEntries.value = entries
            }.onFailure { err ->
                _remoteEntries.value = emptyList()
                _remoteError.value = err.message ?: "Error de conexión"
            }
            _remoteLoading.value = false
        }
    }

    fun navigateRemoteBack() {
        val stack = _remoteUriStack.value
        if (stack.isEmpty()) {
            _remoteCurrentUri.value = null
            _remoteEntries.value = emptyList()
            _remoteError.value = null
        } else {
            val previous = stack.last()
            _remoteUriStack.value = stack.dropLast(1)
            viewModelScope.launch {
                _remoteLoading.value = true
                _remoteError.value = null
                _remoteCurrentUri.value = previous
                val result = networkDiscoveryRepository.browseRemoteUri(previous, settings.value.networkCachingMs)
                result.onSuccess { _remoteEntries.value = it }
                    .onFailure { _remoteError.value = it.message }
                _remoteLoading.value = false
            }
        }
    }

    fun playRemoteEntry(entry: BrowserEntry) {
        val queue = _remoteEntries.value
            .filter { it.type == BrowserEntryType.VIDEO }
            .map { networkDiscoveryRepository.remoteEntryToVideoItem(it) }
        val target = queue.firstOrNull { it.uri == entry.pathOrUri }
            ?: networkDiscoveryRepository.remoteEntryToVideoItem(entry)
        openPlayer(target, queue.ifEmpty { listOf(target) })
    }

    fun playCurrentRemoteFolderShuffled() {
        val queue = _remoteEntries.value
            .filter { it.type == BrowserEntryType.VIDEO }
            .map { networkDiscoveryRepository.remoteEntryToVideoItem(it) }
        playShuffled(queue)
    }

    fun playStreamUrl(uri: String, title: String) {
        val cleanTitle = title.ifBlank {
            Uri.decode(uri.substringAfterLast('/').substringBefore('?')).ifBlank { "Stream de red" }
        }
        val item = VideoItem(
            id = "stream_${uri.hashCode()}",
            title = cleanTitle,
            uri = uri,
            folderName = "Stream",
            sourceType = MediaSourceType.NETWORK_STREAM
        )
        if (settings.value.saveHistory) {
            viewModelScope.launch {
                preferencesRepository.recordStream(uri, cleanTitle)
            }
        }
        openPlayer(item, listOf(item))
    }

    fun openExternalUri(uri: Uri) {
        val uriStr = uri.toString()
        val decodedName = Uri.decode(uri.lastPathSegment ?: uriStr.substringAfterLast('/'))
            .substringBeforeLast('.')
            .ifBlank { "Video externo" }
        val isNet = uri.scheme?.lowercase() in setOf("http", "https", "rtsp", "rtmp", "mms", "smb", "ftp", "sftp", "nfs")
        val item = VideoItem(
            id = "ext_${uriStr.hashCode()}",
            title = decodedName,
            uri = uriStr,
            filePath = if (uri.scheme == "file") uri.path else null,
            folderName = if (isNet) "Red" else "Externo",
            sourceType = if (isNet) MediaSourceType.NETWORK_STREAM else MediaSourceType.LOCAL
        )
        openPlayer(item, listOf(item))
    }

    fun openPlayer(
        video: VideoItem,
        queue: List<VideoItem> = listOf(video),
        startPositionOverrideMs: Long? = null,
        shuffle: Boolean = false
    ) {
        _isPlayerActive.value = true
        playerController.startPlayback(video, queue, startPositionOverrideMs, shuffle = shuffle)
    }

    fun playShuffled(videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        val shuffled = videos.shuffled()
        openPlayer(
            video = shuffled.first(),
            queue = shuffled,
            startPositionOverrideMs = 0L,
            shuffle = true
        )
    }

    fun resumeFromHistory(progress: PlaybackProgress) {
        val existing = _videos.value.firstOrNull { it.uri == progress.uri }
        val item = existing ?: VideoItem(
            id = progress.mediaId,
            title = progress.title,
            uri = progress.uri,
            filePath = progress.filePath,
            folderName = progress.sourceType.name,
            durationMs = progress.durationMs,
            sourceType = progress.sourceType,
            externalSubtitleUri = progress.externalSubtitleUri
        )
        val startPos = if (progress.isCompleted) 0L else progress.positionMs
        openPlayer(item, listOf(item), startPositionOverrideMs = startPos)
    }

    fun closePlayer() {
        playerController.stopAndReset()
        _isPlayerActive.value = false
    }

    fun toggleFavoriteFolder(path: String) {
        viewModelScope.launch { preferencesRepository.toggleFavoriteFolder(path) }
    }

    fun saveNetworkServer(server: NetworkServer) {
        viewModelScope.launch { preferencesRepository.saveNetworkServer(server) }
    }

    fun deleteNetworkServer(serverId: String) {
        viewModelScope.launch { preferencesRepository.removeNetworkServer(serverId) }
    }

    fun toggleStreamFavorite(uri: String) {
        viewModelScope.launch { preferencesRepository.toggleStreamFavorite(uri) }
    }

    fun createPlaylist(name: String, items: List<VideoItem>) {
        viewModelScope.launch { preferencesRepository.createPlaylist(name, items) }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch { preferencesRepository.deletePlaylist(playlistId) }
    }

    fun playPlaylist(playlist: VideoPlaylist) {
        val first = playlist.items.firstOrNull() ?: return
        openPlayer(first, playlist.items, startPositionOverrideMs = 0L, shuffle = false)
    }

    fun playPlaylistShuffled(playlist: VideoPlaylist) {
        playShuffled(playlist.items)
    }

    fun removeHistoryItem(uri: String) {
        viewModelScope.launch { preferencesRepository.removeFromHistory(uri) }
    }

    fun clearHistory() {
        viewModelScope.launch { preferencesRepository.clearWatchHistory() }
    }

    fun updateSettings(transform: (CromaSettings) -> CromaSettings) {
        viewModelScope.launch { preferencesRepository.updateSettings(transform) }
    }

    override fun onCleared() {
        super.onCleared()
        playerController.release()
        networkDiscoveryRepository.release()
    }
}
