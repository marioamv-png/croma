package com.croma.tv.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.croma.tv.data.CromaPreferencesRepository
import com.croma.tv.data.LocalMediaRepository
import com.croma.tv.data.OnlineSubtitleRepository
import com.croma.tv.data.VideoThumbnailCache
import com.croma.tv.model.AspectMode
import com.croma.tv.model.ChapterInfo
import com.croma.tv.model.CromaSettings
import com.croma.tv.model.EqualizerPresetInfo
import com.croma.tv.model.EqualizerState
import com.croma.tv.model.HwDecodingMode
import com.croma.tv.model.MediaTechInfo
import com.croma.tv.model.OnlineSubtitleLanguage
import com.croma.tv.model.OnlineSubtitleResult
import com.croma.tv.model.PlaybackProgress
import com.croma.tv.model.PlayerSidePanel
import com.croma.tv.model.PlayerUiState
import com.croma.tv.model.RepeatMode
import com.croma.tv.model.ResumeBehavior
import com.croma.tv.model.SubtitleColor
import com.croma.tv.model.SubtitleSize
import com.croma.tv.model.TrackInfo
import com.croma.tv.model.VideoAdjustments
import com.croma.tv.model.VideoItem
import com.croma.tv.util.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout

class VlcPlayerController(
    private val context: Context,
    private val preferencesRepository: CromaPreferencesRepository,
    private val localMediaRepository: LocalMediaRepository,
    private val thumbnailCache: VideoThumbnailCache,
    private val onlineSubtitleRepository: OnlineSubtitleRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val engineMutex = Mutex()

    private var libVlc: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private var attachedLayout: VLCVideoLayout? = null
    private var currentEqualizer: MediaPlayer.Equalizer? = null
    private var currentSettings: CromaSettings = CromaSettings()

    private var toastJob: Job? = null
    private var seekPreviewJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var metadataRefreshJob: Job? = null
    private var auxiliaryLoadJob: Job? = null
    private var progressSaveTick: Long = 0L
    private var lastUiTimeEmitMs: Long = 0L
    private var pendingSeekAfterOpenMs: Long? = null
    private var pendingExternalSubtitle: String? = null
    private var mediaSession: CromaMediaSession? = null

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            preferencesRepository.settingsFlow.collect { settings ->
                currentSettings = settings
                _uiState.update {
                    it.copy(
                        subtitleSize = settings.subtitleSize,
                        subtitleColor = settings.subtitleColor,
                        subtitleBackground = settings.subtitleBackground,
                        subtitleEncoding = settings.subtitleEncoding
                    )
                }
            }
        }
        scope.launch {
            preferencesRepository.bookmarksFlow.collect { allBookmarks ->
                val currentUri = _uiState.value.currentVideo?.uri
                _uiState.update {
                    it.copy(
                        bookmarks = if (currentUri == null) emptyList()
                        else allBookmarks.filter { b -> b.mediaUri == currentUri }
                            .sortedBy { b -> b.positionMs }
                    )
                }
            }
        }
    }

    fun attachVideoLayout(layout: VLCVideoLayout) {
        if (attachedLayout === layout) return
        attachedLayout = layout
        mediaPlayer?.let { mp ->
            runCatching {
                mp.detachViews()
                mp.attachViews(layout, null, true, false)
            }
            applyAspectMode(_uiState.value.aspectMode, showToast = false)
        }
    }

    fun detachVideoLayout() {
        runCatching { mediaPlayer?.detachViews() }
        attachedLayout = null
    }

    /**
     * Pre-warms native LibVLC on a background thread at app launch so opening the very first
     * video is instantaneous with zero UI stall.
     */
    fun prewarmEngine() {
        scope.launch {
            ensureEngineInitializedAsync(forceRecreate = false)
        }
    }

    fun startPlayback(
        video: VideoItem,
        queue: List<VideoItem> = listOf(video),
        startPositionOverrideMs: Long? = null,
        shuffle: Boolean? = null
    ) {
        // Pause background thumbnail extraction immediately so LibVLC gets full CPU/IO/MediaCodec priority
        thumbnailCache.setPaused(true)
        auxiliaryLoadJob?.cancel()

        val settings = currentSettings
        val normalizedQueue = if (queue.any { it.uri == video.uri }) queue else listOf(video) + queue
        val index = normalizedQueue.indexOfFirst { it.uri == video.uri }.coerceAtLeast(0)

        val parsedSubQuery = OnlineSubtitleRepository.parseVideoQuery(video.title)
        _uiState.update {
            it.copy(
                currentVideo = video,
                queue = normalizedQueue,
                currentQueueIndex = index,
                shuffleEnabled = shuffle ?: it.shuffleEnabled,
                isPlaying = false,
                isBuffering = true,
                bufferingPercent = 0f,
                isEnded = false,
                errorMessage = null,
                currentPositionMs = startPositionOverrideMs ?: 0L,
                durationMs = video.durationMs,
                playbackRate = 1.0f,
                aspectMode = settings.defaultAspectMode,
                audioDelayMs = 0L,
                subtitleDelayMs = 0L,
                abLoopStartMs = null,
                abLoopEndMs = null,
                activePanel = PlayerSidePanel.NONE,
                hudVisible = true,
                pendingResumePositionMs = null,
                availableExternalSubtitles = emptyList(),
                bookmarks = emptyList(),
                onlineSubQuery = parsedSubQuery.cleanTitle,
                onlineSubMatchedTitle = null,
                onlineSubResults = emptyList(),
                onlineSubError = null,
                onlineSubSearching = false,
                onlineSubDownloadingId = null,
                techInfo = MediaTechInfo(
                    title = video.title,
                    uri = video.uri,
                    hwAcceleration = (it.hwDecodingOverride ?: settings.hwDecodingMode).label
                )
            )
        }

        pendingSeekAfterOpenMs = startPositionOverrideMs
        pendingExternalSubtitle = if (settings.autoLoadSubtitles) video.externalSubtitleUri else null

        // Launch playback IMMEDIATELY without blocking on DataStore or filesystem subtitle scans
        scope.launch {
            ensureEngineInitializedAsync(forceRecreate = false)
            loadAndPlayMedia(video)
        }

        // Load resume progress, bookmarks, and nearby external subtitles in parallel in the background
        auxiliaryLoadJob = scope.launch {
            if (startPositionOverrideMs == null && settings.saveHistory && settings.resumeBehavior != ResumeBehavior.NEVER) {
                val savedProgress = preferencesRepository.getProgressForUri(video.uri)
                if (_uiState.value.currentVideo?.uri == video.uri && savedProgress != null && !savedProgress.isCompleted && savedProgress.positionMs > 5_000L) {
                    if (settings.resumeBehavior == ResumeBehavior.ASK && savedProgress.positionMs > 10_000L) {
                        _uiState.update { it.copy(pendingResumePositionMs = savedProgress.positionMs) }
                    } else if (settings.resumeBehavior == ResumeBehavior.ALWAYS) {
                        val mp = mediaPlayer
                        if (mp != null && mp.isPlaying) {
                            mp.time = savedProgress.positionMs
                            showStatusToast("Reanudado en ${FormatUtils.formatTime(savedProgress.positionMs)}")
                        } else {
                            pendingSeekAfterOpenMs = savedProgress.positionMs
                        }
                    }
                    if (settings.autoLoadSubtitles && pendingExternalSubtitle == null && savedProgress.externalSubtitleUri != null) {
                        loadExternalSubtitle(savedProgress.externalSubtitleUri, announce = false)
                    }
                }
            }

            val allBookmarks = preferencesRepository.bookmarksFlow.first()
                .filter { it.mediaUri == video.uri }
                .sortedBy { it.positionMs }
            if (_uiState.value.currentVideo?.uri == video.uri) {
                _uiState.update { it.copy(bookmarks = allBookmarks) }
            }

            val nearbySubs = localMediaRepository.findSubtitlesNearVideo(video.filePath)
            if (_uiState.value.currentVideo?.uri == video.uri) {
                _uiState.update { it.copy(availableExternalSubtitles = nearbySubs) }
            }
        }
    }

    private suspend fun ensureEngineInitializedAsync(forceRecreate: Boolean = false) {
        engineMutex.withLock {
            if (!forceRecreate && libVlc != null && mediaPlayer != null) return

            releaseEngineOnly()

            val adjustments = _uiState.value.videoAdjustments
            val settings = currentSettings
            val options = arrayListOf(
                "--network-caching=${settings.networkCachingMs}",
                "--file-caching=250",
                "--live-caching=${settings.networkCachingMs}",
                "--avcodec-fast",
                "--avcodec-threads=0",
                "--http-reconnect",
                "--deinterlace=${settings.deinterlaceMode.vlcValue}",
                "--deinterlace-mode=yadif",
                "--subsdec-encoding=${settings.subtitleEncoding}",
                "--freetype-rel-fontsize=${settings.subtitleSize.vlcRelSize}",
                "--freetype-color=${settings.subtitleColor.vlcColorInt}",
                "--freetype-background-opacity=${if (settings.subtitleBackground) 160 else 0}",
                "--freetype-outline-thickness=3",
                "--aout=audiotrack",
                "--audio-time-stretch"
            )

            if (settings.dropLateFrames) {
                options += "--drop-late-frames"
                options += "--skip-frames"
            } else {
                options += "--no-drop-late-frames"
                options += "--no-skip-frames"
            }

            if (settings.audioPassthrough) {
                options += "--spdif"
            }

            if (adjustments.enabled) {
                options += "--video-filter=adjust"
                options += "--brightness=${adjustments.brightness}"
                options += "--contrast=${adjustments.contrast}"
                options += "--saturation=${adjustments.saturation}"
                options += "--gamma=${adjustments.gamma}"
                options += "--hue=${adjustments.hue}"
            }

            // Initialize heavy native LibVLC modules off the Main thread
            val (vlc, mp) = withContext(Dispatchers.Default) {
                val createdVlc = LibVLC(context, options)
                val createdMp = MediaPlayer(createdVlc)
                createdVlc to createdMp
            }

            libVlc = vlc
            mediaPlayer = mp

            initEqualizerPresets()

            attachedLayout?.let { layout ->
                runCatching { mp.attachViews(layout, null, true, false) }
            }

            mp.setEventListener { event ->
                mainHandler.post { handleVlcEvent(event) }
            }

            if (mediaSession == null) {
                mediaSession = CromaMediaSession(
                    context = context,
                    onPlay = { play() },
                    onPause = { pause() },
                    onFastForward = { seekBySeconds(currentSettings.seekStepSeconds) },
                    onRewind = { seekBySeconds(-currentSettings.seekStepSeconds) },
                    onNext = { playNextInQueue() },
                    onPrevious = { playPreviousInQueue() },
                    onSeekTo = { seekTo(it) }
                )
            }
        }
    }

    private fun initEqualizerPresets() {
        val presetCount = runCatching { MediaPlayer.Equalizer.getPresetCount() }.getOrDefault(0)
        val presets = (0 until presetCount).map { idx ->
            EqualizerPresetInfo(
                index = idx,
                name = runCatching { MediaPlayer.Equalizer.getPresetName(idx) }.getOrDefault("Preset $idx")
            )
        }
        val bandCount = runCatching { MediaPlayer.Equalizer.getBandCount() }.getOrDefault(10)
        val freqs = (0 until bandCount).map { idx ->
            runCatching { MediaPlayer.Equalizer.getBandFrequency(idx) }.getOrDefault(0f)
        }
        val selectedPreset = currentSettings.equalizerPresetIndex.coerceIn(0, (presetCount - 1).coerceAtLeast(0))
        val eq = if (presetCount > 0) {
            runCatching { MediaPlayer.Equalizer.createFromPreset(selectedPreset) }.getOrNull()
        } else {
            runCatching { MediaPlayer.Equalizer.create() }.getOrNull()
        }
        currentEqualizer = eq
        val bands = (0 until bandCount).map { eq?.getAmp(it) ?: 0f }
        _uiState.update {
            it.copy(
                equalizer = EqualizerState(
                    enabled = currentSettings.equalizerEnabled,
                    selectedPresetIndex = selectedPreset,
                    presets = presets,
                    preamp = eq?.preAmp ?: 0f,
                    bands = bands,
                    bandFrequencies = if (freqs.isNotEmpty()) freqs else it.equalizer.bandFrequencies
                )
            )
        }
        if (currentSettings.equalizerEnabled && eq != null) {
            mediaPlayer?.setEqualizer(eq)
        }
    }

    private fun loadAndPlayMedia(video: VideoItem) {
        val vlc = libVlc ?: return
        val mp = mediaPlayer ?: return

        val media = runCatching {
            val parsedUri = Uri.parse(video.uri)
            if (parsedUri.scheme == "content") {
                val pfd = context.contentResolver.openFileDescriptor(parsedUri, "r")
                if (pfd != null) {
                    Media(vlc, pfd.fileDescriptor).also {
                        // Also keep pfd open? LibVLC duplicates fd internally, safe to close after Media creation
                        runCatching { pfd.close() }
                    }
                } else {
                    Media(vlc, parsedUri)
                }
            } else if (!video.filePath.isNullOrBlank() && parsedUri.scheme == "file") {
                Media(vlc, video.filePath)
            } else {
                Media(vlc, parsedUri)
            }
        }.getOrElse { err ->
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = "No se pudo abrir el video: ${err.message ?: "error desconocido"}"
                )
            }
            return
        }

        val hwMode = _uiState.value.hwDecodingOverride ?: currentSettings.hwDecodingMode
        when (hwMode) {
            HwDecodingMode.AUTOMATIC -> media.setHWDecoderEnabled(true, false)
            HwDecodingMode.FULL -> media.setHWDecoderEnabled(true, true)
            HwDecodingMode.DECODING_ONLY -> {
                media.setHWDecoderEnabled(true, false)
                media.addOption(":no-mediacodec-dr")
                media.addOption(":no-omxil-dr")
            }
            HwDecodingMode.DISABLED -> {
                media.setHWDecoderEnabled(false, false)
                media.addOption(":avcodec-threads=0")
            }
        }
        media.addOption(":network-caching=${currentSettings.networkCachingMs}")
        media.addOption(":file-caching=250")

        mp.media = media
        media.release()

        mp.play()
        applyAspectMode(_uiState.value.aspectMode, showToast = false)
    }

    private fun handleVlcEvent(event: MediaPlayer.Event) {
        val mp = mediaPlayer ?: return
        when (event.type) {
            MediaPlayer.Event.Opening -> {
                _uiState.update { it.copy(isBuffering = true, errorMessage = null) }
            }

            MediaPlayer.Event.Buffering -> {
                val pct = event.buffering
                _uiState.update {
                    it.copy(
                        isBuffering = pct < 99.5f,
                        bufferingPercent = pct
                    )
                }
            }

            MediaPlayer.Event.Playing -> {
                _uiState.update {
                    it.copy(
                        isPlaying = true,
                        isBuffering = false,
                        isEnded = false,
                        errorMessage = null
                    )
                }
                pendingSeekAfterOpenMs?.let { seekMs ->
                    pendingSeekAfterOpenMs = null
                    if (seekMs > 0L) {
                        mp.time = seekMs
                        showStatusToast("Reanudado en ${FormatUtils.formatTime(seekMs)}")
                    }
                }
                pendingExternalSubtitle?.let { subUri ->
                    pendingExternalSubtitle = null
                    loadExternalSubtitle(subUri, announce = true)
                }
                refreshTracksAndChapters()
                refreshMediaTechInfo()
                updateMediaSessionState()
            }

            MediaPlayer.Event.Paused -> {
                _uiState.update { it.copy(isPlaying = false, isBuffering = false) }
                persistCurrentProgress()
                updateMediaSessionState()
            }

            MediaPlayer.Event.Stopped -> {
                _uiState.update { it.copy(isPlaying = false, isBuffering = false) }
                updateMediaSessionState()
            }

            MediaPlayer.Event.TimeChanged -> {
                val timeMs = event.timeChanged.coerceAtLeast(0L)
                val state = _uiState.value

                // Handle A-B Loop immediately without throttling
                val loopStart = state.abLoopStartMs
                val loopEnd = state.abLoopEndMs
                if (loopStart != null && loopEnd != null && loopEnd > loopStart && timeMs >= loopEnd) {
                    mp.time = loopStart
                    return
                }

                // Throttle Compose state emissions when HUD is hidden to minimize UI thread work
                val now = System.currentTimeMillis()
                val minInterval = if (state.hudVisible || state.activePanel != PlayerSidePanel.NONE) 250L else 1000L
                if (now - lastUiTimeEmitMs >= minInterval || state.isBuffering) {
                    lastUiTimeEmitMs = now
                    val lengthMs = mp.length.coerceAtLeast(state.durationMs)
                    val currentChapter = if (state.chapters.isNotEmpty()) {
                        runCatching { mp.chapter }.getOrDefault(-1)
                    } else -1
                    _uiState.update {
                        it.copy(
                            currentPositionMs = timeMs,
                            durationMs = lengthMs,
                            currentChapterIndex = currentChapter,
                            isBuffering = false
                        )
                    }
                }

                if (now - progressSaveTick > 5_000L) {
                    progressSaveTick = now
                    persistCurrentProgress()
                }
            }

            MediaPlayer.Event.LengthChanged -> {
                val len = event.lengthChanged.coerceAtLeast(0L)
                _uiState.update { it.copy(durationMs = len) }
            }

            MediaPlayer.Event.ESAdded,
            MediaPlayer.Event.ESDeleted,
            MediaPlayer.Event.ESSelected,
            MediaPlayer.Event.Vout -> {
                scheduleMetadataRefresh()
            }

            MediaPlayer.Event.EndReached -> {
                persistCurrentProgress(completed = true)
                _uiState.update { it.copy(isPlaying = false, isEnded = true) }
                handlePlaybackEnded()
            }

            MediaPlayer.Event.EncounteredError -> {
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = "Error al reproducir este archivo o flujo de red. Prueba cambiar a decodificación por software en Opciones de Video."
                    )
                }
            }
        }
    }

    private fun pickRandomNextIndex(queueSize: Int, currentIndex: Int): Int {
        if (queueSize <= 1) return 0
        val candidates = (0 until queueSize).filter { it != currentIndex }
        return candidates.random()
    }

    private fun handlePlaybackEnded() {
        val state = _uiState.value
        if (state.sleepAfterCurrentVideo) {
            _uiState.update { it.copy(sleepAfterCurrentVideo = false) }
            showStatusToast("Temporizador finalizado al terminar el video")
            return
        }
        when (state.repeatMode) {
            RepeatMode.ONE -> {
                state.currentVideo?.let { startPlayback(it, state.queue, startPositionOverrideMs = 0L) }
            }
            RepeatMode.ALL -> {
                if (state.queue.isNotEmpty()) {
                    val nextIdx = if (state.shuffleEnabled) {
                        pickRandomNextIndex(state.queue.size, state.currentQueueIndex)
                    } else {
                        (state.currentQueueIndex + 1) % state.queue.size
                    }
                    startPlayback(state.queue[nextIdx], state.queue, startPositionOverrideMs = 0L)
                }
            }
            RepeatMode.OFF -> {
                if (currentSettings.autoPlayNext && state.queue.size > 1) {
                    if (state.shuffleEnabled) {
                        val nextIdx = pickRandomNextIndex(state.queue.size, state.currentQueueIndex)
                        val nextVideo = state.queue[nextIdx]
                        showStatusToast("Aleatorio: ${nextVideo.title}")
                        startPlayback(nextVideo, state.queue, startPositionOverrideMs = 0L)
                    } else if (state.currentQueueIndex + 1 < state.queue.size) {
                        val nextVideo = state.queue[state.currentQueueIndex + 1]
                        showStatusToast("Siguiente: ${nextVideo.title}")
                        startPlayback(nextVideo, state.queue, startPositionOverrideMs = 0L)
                    }
                }
            }
        }
    }

    private fun scheduleMetadataRefresh() {
        metadataRefreshJob?.cancel()
        metadataRefreshJob = scope.launch {
            delay(120L)
            refreshTracksAndChapters()
            refreshMediaTechInfo()
        }
    }

    private fun refreshTracksAndChapters() {
        val mp = mediaPlayer ?: return
        val selectedAudio = runCatching { mp.audioTrack }.getOrDefault(-1)
        val audioList = runCatching { mp.audioTracks }.getOrNull().orEmpty().map { td ->
            TrackInfo(id = td.id, name = td.name ?: "Pista ${td.id}", isSelected = td.id == selectedAudio)
        }
        val selectedSpu = runCatching { mp.spuTrack }.getOrDefault(-1)
        val spuList = runCatching { mp.spuTracks }.getOrNull().orEmpty().map { td ->
            TrackInfo(id = td.id, name = td.name ?: "Subtítulo ${td.id}", isSelected = td.id == selectedSpu)
        }
        val rawChapters = runCatching { mp.getChapters(-1) }.getOrNull().orEmpty()
        val chapters = rawChapters.mapIndexed { idx, ch ->
            ChapterInfo(
                index = idx,
                name = ch.name?.takeIf { it.isNotBlank() } ?: "Capítulo ${idx + 1}",
                timeOffsetMs = ch.timeOffset,
                durationMs = ch.duration
            )
        }
        _uiState.update {
            it.copy(
                audioTracks = audioList,
                subtitleTracks = spuList,
                chapters = chapters,
                currentChapterIndex = runCatching { mp.chapter }.getOrDefault(-1)
            )
        }
    }

    private fun refreshMediaTechInfo() {
        val mp = mediaPlayer ?: return
        val media = mp.media ?: return
        val video = _uiState.value.currentVideo ?: return

        var videoCodec = "—"
        var resolution = "—"
        var frameRate = "—"
        var audioCodec = "—"
        var audioChannels = "—"
        var audioSampleRate = "—"
        var bitrateKbps = 0

        runCatching {
            val count = media.trackCount
            for (i in 0 until count) {
                val track = media.getTrack(i)
                when (track) {
                    is IMedia.VideoTrack -> {
                        videoCodec = track.codec?.uppercase() ?: "VIDEO"
                        if (track.width > 0 && track.height > 0) {
                            resolution = "${track.width} × ${track.height}"
                        }
                        if (track.frameRateDen > 0 && track.frameRateNum > 0) {
                            val fps = track.frameRateNum.toFloat() / track.frameRateDen.toFloat()
                            frameRate = String.format(java.util.Locale.US, "%.2f fps", fps)
                        }
                        if (track.bitrate > 0) bitrateKbps += track.bitrate / 1000
                    }
                    is IMedia.AudioTrack -> {
                        audioCodec = track.codec?.uppercase() ?: "AUDIO"
                        audioChannels = when (track.channels) {
                            1 -> "Mono (1.0)"
                            2 -> "Estéreo (2.0)"
                            6 -> "Surround 5.1"
                            8 -> "Surround 7.1"
                            else -> "${track.channels} canales"
                        }
                        if (track.rate > 0) {
                            audioSampleRate = "${track.rate} Hz"
                        }
                        if (track.bitrate > 0) bitrateKbps += track.bitrate / 1000
                    }
                }
            }
        }
        media.release()

        val hwMode = _uiState.value.hwDecodingOverride ?: currentSettings.hwDecodingMode
        _uiState.update {
            it.copy(
                techInfo = MediaTechInfo(
                    title = video.title,
                    uri = video.uri,
                    videoCodec = videoCodec,
                    resolution = resolution,
                    frameRate = frameRate,
                    audioCodec = audioCodec,
                    audioChannels = audioChannels,
                    audioSampleRate = audioSampleRate,
                    bitrate = if (bitrateKbps > 0) "$bitrateKbps kbps" else "Variable",
                    hwAcceleration = hwMode.label
                )
            )
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
        if (mp.isPlaying) {
            pause()
        } else {
            play()
        }
    }

    fun play() {
        val state = _uiState.value
        if (state.isEnded && state.currentVideo != null) {
            startPlayback(state.currentVideo, state.queue, startPositionOverrideMs = 0L)
            return
        }
        mediaPlayer?.play()
    }

    fun pause() {
        mediaPlayer?.pause()
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        val maxLen = mp.length.coerceAtLeast(_uiState.value.durationMs)
        val target = if (maxLen > 0L) positionMs.coerceIn(0L, maxLen) else positionMs.coerceAtLeast(0L)
        mp.time = target
        _uiState.update { it.copy(currentPositionMs = target) }
    }

    fun seekBySeconds(deltaSeconds: Int) {
        val current = _uiState.value.currentPositionMs
        seekTo(current + deltaSeconds * 1000L)
        _uiState.update { it.copy(seekPreviewDeltaSec = deltaSeconds) }
        seekPreviewJob?.cancel()
        seekPreviewJob = scope.launch {
            delay(1_100L)
            _uiState.update { it.copy(seekPreviewDeltaSec = null) }
        }
    }

    fun acceptResumePrompt() {
        val resumeMs = _uiState.value.pendingResumePositionMs ?: return
        _uiState.update { it.copy(pendingResumePositionMs = null) }
        seekTo(resumeMs)
        showStatusToast("Reanudado en ${FormatUtils.formatTime(resumeMs)}")
    }

    fun dismissResumePrompt() {
        _uiState.update { it.copy(pendingResumePositionMs = null) }
    }

    fun playNextInQueue() {
        val state = _uiState.value
        if (state.queue.isEmpty()) return
        if (state.shuffleEnabled && state.queue.size > 1) {
            val nextIdx = pickRandomNextIndex(state.queue.size, state.currentQueueIndex)
            val nextVideo = state.queue[nextIdx]
            showStatusToast("Aleatorio: ${nextVideo.title}")
            startPlayback(nextVideo, state.queue, startPositionOverrideMs = 0L)
            return
        }
        val nextIdx = state.currentQueueIndex + 1
        if (nextIdx < state.queue.size) {
            startPlayback(state.queue[nextIdx], state.queue, startPositionOverrideMs = 0L)
        } else if (state.repeatMode == RepeatMode.ALL) {
            startPlayback(state.queue[0], state.queue, startPositionOverrideMs = 0L)
        } else {
            showStatusToast("Último video de la cola")
        }
    }

    fun toggleShuffle() {
        val enabled = !_uiState.value.shuffleEnabled
        _uiState.update { it.copy(shuffleEnabled = enabled) }
        showStatusToast(
            if (enabled) "Reproducción aleatoria: ACTIVADA" else "Reproducción aleatoria: DESACTIVADA"
        )
    }

    fun playPreviousInQueue() {
        val state = _uiState.value
        if (state.currentPositionMs > 5_000L) {
            seekTo(0L)
            showStatusToast("Reiniciado")
            return
        }
        val prevIdx = state.currentQueueIndex - 1
        if (prevIdx >= 0 && prevIdx < state.queue.size) {
            startPlayback(state.queue[prevIdx], state.queue, startPositionOverrideMs = 0L)
        } else {
            seekTo(0L)
        }
    }

    fun playQueueItemAt(index: Int) {
        val state = _uiState.value
        if (index in state.queue.indices) {
            startPlayback(state.queue[index], state.queue, startPositionOverrideMs = 0L)
        }
    }

    fun selectAudioTrack(trackId: Int) {
        mediaPlayer?.audioTrack = trackId
        refreshTracksAndChapters()
        val label = _uiState.value.audioTracks.firstOrNull { it.id == trackId }?.name ?: "Desactivado"
        showStatusToast("Audio: $label")
    }

    fun selectSubtitleTrack(trackId: Int) {
        mediaPlayer?.spuTrack = trackId
        refreshTracksAndChapters()
        val label = _uiState.value.subtitleTracks.firstOrNull { it.id == trackId }?.name ?: "Desactivados"
        showStatusToast("Subtítulos: $label")
    }

    fun loadExternalSubtitle(uriString: String, announce: Boolean = true) {
        val mp = mediaPlayer ?: return
        val added = runCatching {
            mp.addSlave(IMedia.Slave.Type.Subtitle, Uri.parse(uriString), true)
        }.getOrDefault(false)
        if (added) {
            if (announce) {
                val name = Uri.decode(uriString.substringAfterLast('/'))
                showStatusToast("Subtítulo cargado: $name")
            }
            mainHandler.postDelayed({ refreshTracksAndChapters() }, 500L)
        } else if (announce) {
            showStatusToast("No se pudo cargar el subtítulo externo")
        }
    }

    fun setOnlineSubtitleQuery(query: String) {
        _uiState.update { it.copy(onlineSubQuery = query) }
    }

    fun setOnlineSubtitleLanguage(language: OnlineSubtitleLanguage) {
        _uiState.update { it.copy(onlineSubLanguage = language) }
        if (_uiState.value.onlineSubQuery.isNotBlank() && _uiState.value.onlineSubMatchedTitle != null) {
            searchOnlineSubtitles()
        }
    }

    fun searchOnlineSubtitles(
        queryOverride: String? = null,
        season: Int? = null,
        episode: Int? = null
    ) {
        val query = (queryOverride ?: _uiState.value.onlineSubQuery).trim()
        if (query.isEmpty()) {
            _uiState.update { it.copy(onlineSubError = "Escribe el título de la película o serie.") }
            return
        }
        val language = _uiState.value.onlineSubLanguage
        _uiState.update {
            it.copy(
                onlineSubQuery = query,
                onlineSubSearching = true,
                onlineSubError = null
            )
        }
        scope.launch {
            val res = onlineSubtitleRepository.searchOnlineSubtitles(
                query = query,
                languageFilter = language,
                season = season,
                episode = episode
            )
            res.onSuccess { response ->
                _uiState.update {
                    it.copy(
                        onlineSubSearching = false,
                        onlineSubMatchedTitle = response.matchedTitle,
                        onlineSubResults = response.results,
                        onlineSubError = if (response.results.isEmpty()) {
                            "No hay subtítulos en ${language.label} para «${response.matchedTitle}». Prueba seleccionar 'Todos'."
                        } else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        onlineSubSearching = false,
                        onlineSubError = err.message ?: "No se pudo conectar para buscar subtítulos."
                    )
                }
            }
        }
    }

    fun downloadAndApplyOnlineSubtitle(item: OnlineSubtitleResult) {
        _uiState.update { it.copy(onlineSubDownloadingId = item.id, onlineSubError = null) }
        scope.launch {
            val result = onlineSubtitleRepository.downloadSubtitleToCache(item)
            result.onSuccess { localUri ->
                _uiState.update { it.copy(onlineSubDownloadingId = null) }
                loadExternalSubtitle(localUri, announce = false)
                showStatusToast("Subtítulo aplicado: ${item.languageLabel}")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        onlineSubDownloadingId = null,
                        onlineSubError = "Error al descargar: ${err.message ?: "intenta otro resultado"}"
                    )
                }
            }
        }
    }

    fun updateSubtitleAppearance(
        size: SubtitleSize? = null,
        color: SubtitleColor? = null,
        background: Boolean? = null,
        encoding: String? = null
    ) {
        scope.launch {
            preferencesRepository.updateSettings { current ->
                current.copy(
                    subtitleSize = size ?: current.subtitleSize,
                    subtitleColor = color ?: current.subtitleColor,
                    subtitleBackground = background ?: current.subtitleBackground,
                    subtitleEncoding = encoding ?: current.subtitleEncoding
                )
            }
        }
    }

    fun applySubtitleStyleLive() {
        val video = _uiState.value.currentVideo ?: return
        val resumePos = _uiState.value.currentPositionMs
        pendingSeekAfterOpenMs = resumePos
        scope.launch {
            ensureEngineInitializedAsync(forceRecreate = true)
            loadAndPlayMedia(video)
            showStatusToast("Estilo de subtítulos aplicado")
        }
    }

    fun adjustAudioDelay(deltaMs: Long) {
        val newDelay = (_uiState.value.audioDelayMs + deltaMs).coerceIn(-10_000L, 10_000L)
        mediaPlayer?.audioDelay = newDelay * 1000L
        _uiState.update { it.copy(audioDelayMs = newDelay) }
        showStatusToast("Retraso de audio: ${FormatUtils.formatSignedDelayMs(newDelay)}")
    }

    fun resetAudioDelay() {
        mediaPlayer?.audioDelay = 0L
        _uiState.update { it.copy(audioDelayMs = 0L) }
        showStatusToast("Audio sincronizado (0 ms)")
    }

    fun adjustSubtitleDelay(deltaMs: Long) {
        val newDelay = (_uiState.value.subtitleDelayMs + deltaMs).coerceIn(-30_000L, 30_000L)
        mediaPlayer?.spuDelay = newDelay * 1000L
        _uiState.update { it.copy(subtitleDelayMs = newDelay) }
        showStatusToast("Retraso de subtítulos: ${FormatUtils.formatSignedDelayMs(newDelay)}")
    }

    fun resetSubtitleDelay() {
        mediaPlayer?.spuDelay = 0L
        _uiState.update { it.copy(subtitleDelayMs = 0L) }
        showStatusToast("Subtítulos sincronizados (0 ms)")
    }

    fun setPlaybackRate(rate: Float) {
        val clamped = rate.coerceIn(0.25f, 4.0f)
        mediaPlayer?.rate = clamped
        _uiState.update { it.copy(playbackRate = clamped) }
        showStatusToast("Velocidad: ${FormatUtils.formatSpeed(clamped)}")
    }

    fun cycleAspectMode() {
        val all = AspectMode.entries
        val next = all[(all.indexOf(_uiState.value.aspectMode) + 1) % all.size]
        applyAspectMode(next, showToast = true)
    }

    fun applyAspectMode(mode: AspectMode, showToast: Boolean = true) {
        val mp = mediaPlayer
        if (mp != null) {
            when (mode) {
                AspectMode.BEST_FIT -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT
                }
                AspectMode.FIT_SCREEN -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
                }
                AspectMode.FILL -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_FILL
                }
                AspectMode.RATIO_16_9 -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_16_9
                }
                AspectMode.RATIO_4_3 -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_4_3
                }
                AspectMode.RATIO_21_9 -> {
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT
                    mp.aspectRatio = "21:9"
                }
                AspectMode.ORIGINAL -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_ORIGINAL
                }
            }
        }
        _uiState.update { it.copy(aspectMode = mode) }
        if (showToast) {
            showStatusToast("Relación de aspecto: ${mode.label}")
        }
    }

    fun cycleRepeatMode() {
        val all = RepeatMode.entries
        val next = all[(all.indexOf(_uiState.value.repeatMode) + 1) % all.size]
        _uiState.update { it.copy(repeatMode = next) }
        showStatusToast(next.label)
    }

    fun toggleAbLoopPoint() {
        val state = _uiState.value
        val pos = state.currentPositionMs
        when {
            state.abLoopStartMs == null -> {
                _uiState.update { it.copy(abLoopStartMs = pos, abLoopEndMs = null) }
                showStatusToast("Bucle A-B: Punto A en ${FormatUtils.formatTime(pos)}")
            }
            state.abLoopEndMs == null -> {
                if (pos > state.abLoopStartMs + 1_000L) {
                    _uiState.update { it.copy(abLoopEndMs = pos) }
                    showStatusToast(
                        "Bucle A-B activo: ${FormatUtils.formatTime(state.abLoopStartMs)} → ${FormatUtils.formatTime(pos)}"
                    )
                } else {
                    showStatusToast("El punto B debe estar después del punto A")
                }
            }
            else -> {
                _uiState.update { it.copy(abLoopStartMs = null, abLoopEndMs = null) }
                showStatusToast("Bucle A-B desactivado")
            }
        }
    }

    fun clearAbLoop() {
        _uiState.update { it.copy(abLoopStartMs = null, abLoopEndMs = null) }
        showStatusToast("Bucle A-B desactivado")
    }

    fun selectChapter(index: Int) {
        mediaPlayer?.chapter = index
        _uiState.update { it.copy(currentChapterIndex = index) }
        val name = _uiState.value.chapters.getOrNull(index)?.name ?: "Capítulo ${index + 1}"
        showStatusToast(name)
    }

    fun addBookmarkAtCurrentPosition(customLabel: String? = null) {
        val video = _uiState.value.currentVideo ?: return
        val pos = _uiState.value.currentPositionMs
        val label = customLabel?.takeIf { it.isNotBlank() } ?: "Marcador ${FormatUtils.formatTime(pos)}"
        scope.launch {
            preferencesRepository.addBookmark(video.uri, label, pos)
            showStatusToast("Marcador guardado: ${FormatUtils.formatTime(pos)}")
        }
    }

    fun removeBookmark(bookmarkId: String) {
        scope.launch {
            preferencesRepository.removeBookmark(bookmarkId)
        }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepAfterCurrentVideo = false) }
            showStatusToast("Temporizador desactivado")
            return
        }
        _uiState.update { it.copy(sleepAfterCurrentVideo = false, sleepTimerRemainingSec = minutes * 60) }
        showStatusToast("Temporizador: $minutes min")
        sleepTimerJob = scope.launch {
            var remaining = minutes * 60
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            pause()
            _uiState.update { it.copy(sleepTimerRemainingSec = null) }
            showStatusToast("Reproducción pausada por temporizador")
        }
    }

    fun setSleepAfterCurrentVideo() {
        sleepTimerJob?.cancel()
        _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepAfterCurrentVideo = true) }
        showStatusToast("Se pausará al finalizar este video")
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        val eq = currentEqualizer ?: runCatching { MediaPlayer.Equalizer.create() }.getOrNull()
        currentEqualizer = eq
        mediaPlayer?.setEqualizer(if (enabled) eq else null)
        _uiState.update { it.copy(equalizer = it.equalizer.copy(enabled = enabled)) }
        scope.launch {
            preferencesRepository.updateSettings { it.copy(equalizerEnabled = enabled) }
        }
        showStatusToast(if (enabled) "Ecualizador activado" else "Ecualizador desactivado")
    }

    fun selectEqualizerPreset(presetIndex: Int) {
        val eq = runCatching { MediaPlayer.Equalizer.createFromPreset(presetIndex) }.getOrNull() ?: return
        currentEqualizer = eq
        val bandCount = runCatching { MediaPlayer.Equalizer.getBandCount() }.getOrDefault(10)
        val bands = (0 until bandCount).map { eq.getAmp(it) }
        mediaPlayer?.setEqualizer(eq)
        _uiState.update {
            it.copy(
                equalizer = it.equalizer.copy(
                    enabled = true,
                    selectedPresetIndex = presetIndex,
                    preamp = eq.preAmp,
                    bands = bands
                )
            )
        }
        scope.launch {
            preferencesRepository.updateSettings {
                it.copy(equalizerEnabled = true, equalizerPresetIndex = presetIndex)
            }
        }
    }

    fun setEqualizerPreamp(preamp: Float) {
        val clamped = preamp.coerceIn(-20f, 20f)
        val eq = currentEqualizer ?: return
        eq.preAmp = clamped
        if (_uiState.value.equalizer.enabled) {
            mediaPlayer?.setEqualizer(eq)
        }
        _uiState.update { it.copy(equalizer = it.equalizer.copy(preamp = clamped)) }
    }

    fun setEqualizerBand(bandIndex: Int, amp: Float) {
        val clamped = amp.coerceIn(-20f, 20f)
        val eq = currentEqualizer ?: return
        eq.setAmp(bandIndex, clamped)
        if (_uiState.value.equalizer.enabled) {
            mediaPlayer?.setEqualizer(eq)
        }
        val updatedBands = _uiState.value.equalizer.bands.toMutableList()
        if (bandIndex in updatedBands.indices) {
            updatedBands[bandIndex] = clamped
        }
        _uiState.update { it.copy(equalizer = it.equalizer.copy(bands = updatedBands)) }
    }

    fun setHwDecodingOverride(mode: HwDecodingMode) {
        val video = _uiState.value.currentVideo ?: return
        val resumePos = _uiState.value.currentPositionMs
        _uiState.update { it.copy(hwDecodingOverride = mode) }
        pendingSeekAfterOpenMs = resumePos
        loadAndPlayMedia(video)
        showStatusToast("Decodificación: ${mode.label}")
    }

    fun updateVideoAdjustments(transform: (VideoAdjustments) -> VideoAdjustments) {
        val updated = transform(_uiState.value.videoAdjustments)
        _uiState.update { it.copy(videoAdjustments = updated) }
    }

    fun applyVideoAdjustmentsToEngine() {
        val video = _uiState.value.currentVideo ?: return
        val resumePos = _uiState.value.currentPositionMs
        pendingSeekAfterOpenMs = resumePos
        scope.launch {
            ensureEngineInitializedAsync(forceRecreate = true)
            loadAndPlayMedia(video)
            showStatusToast(
                if (_uiState.value.videoAdjustments.enabled) "Filtros de imagen aplicados"
                else "Filtros de imagen restablecidos"
            )
        }
    }

    fun openSidePanel(panel: PlayerSidePanel) {
        _uiState.update {
            it.copy(
                activePanel = if (it.activePanel == panel) PlayerSidePanel.NONE else panel,
                hudVisible = true
            )
        }
    }

    fun closeSidePanel() {
        _uiState.update { it.copy(activePanel = PlayerSidePanel.NONE) }
    }

    fun setHudVisible(visible: Boolean) {
        _uiState.update { it.copy(hudVisible = visible) }
    }

    fun toggleHud() {
        _uiState.update { it.copy(hudVisible = !it.hudVisible) }
    }

    fun showStatusToast(message: String) {
        _uiState.update { it.copy(statusToast = message) }
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(2_400L)
            _uiState.update { it.copy(statusToast = null) }
        }
    }

    fun persistCurrentProgress(completed: Boolean = false) {
        if (!currentSettings.saveHistory) return
        val state = _uiState.value
        val video = state.currentVideo ?: return
        val duration = state.durationMs.coerceAtLeast(video.durationMs)
        val position = if (completed && duration > 0L) duration else state.currentPositionMs
        if (position <= 0L && !completed) return

        val progress = PlaybackProgress(
            mediaId = video.id,
            uri = video.uri,
            title = video.title,
            positionMs = position,
            durationMs = duration,
            lastPlayedEpochMs = System.currentTimeMillis(),
            sourceType = video.sourceType,
            filePath = video.filePath,
            audioTrackId = runCatching { mediaPlayer?.audioTrack }.getOrNull(),
            subtitleTrackId = runCatching { mediaPlayer?.spuTrack }.getOrNull(),
            externalSubtitleUri = video.externalSubtitleUri
        )
        scope.launch {
            preferencesRepository.savePlaybackProgress(progress)
        }
    }

    private fun updateMediaSessionState() {
        val state = _uiState.value
        mediaSession?.updateState(
            title = state.currentVideo?.title ?: "Croma",
            isPlaying = state.isPlaying,
            positionMs = state.currentPositionMs,
            durationMs = state.durationMs,
            speed = state.playbackRate
        )
    }

    fun stopAndReset() {
        persistCurrentProgress()
        auxiliaryLoadJob?.cancel()
        sleepTimerJob?.cancel()
        runCatching { mediaPlayer?.stop() }
        thumbnailCache.setPaused(false)
        _uiState.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                activePanel = PlayerSidePanel.NONE,
                sleepTimerRemainingSec = null,
                sleepAfterCurrentVideo = false
            )
        }
    }

    private fun releaseEngineOnly() {
        runCatching {
            mediaPlayer?.setEventListener(null)
            mediaPlayer?.stop()
            mediaPlayer?.detachViews()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        runCatching { libVlc?.release() }
        libVlc = null
    }

    fun release() {
        persistCurrentProgress()
        auxiliaryLoadJob?.cancel()
        sleepTimerJob?.cancel()
        toastJob?.cancel()
        seekPreviewJob?.cancel()
        metadataRefreshJob?.cancel()
        thumbnailCache.setPaused(false)
        releaseEngineOnly()
        mediaSession?.release()
        mediaSession = null
        scope.cancel()
    }
}
