package com.croma.tv.model

data class TrackInfo(
    val id: Int,
    val name: String,
    val isSelected: Boolean = false
)

enum class OnlineSubtitleLanguage(val label: String, val code: String?) {
    SPANISH("Español", "spa"),
    ENGLISH("Inglés", "eng"),
    PORTUGUESE("Portugués", "por"),
    ALL("Todos", null)
}

data class OnlineSubtitleResult(
    val id: String,
    val fileName: String,
    val releaseInfo: String,
    val languageCode: String,
    val languageLabel: String,
    val downloadUrl: String,
    val provider: String = "OpenSubtitles"
)

data class OnlineSubtitleSearchResponse(
    val matchedTitle: String,
    val imdbId: String,
    val results: List<OnlineSubtitleResult>
)

data class ChapterInfo(
    val index: Int,
    val name: String,
    val timeOffsetMs: Long,
    val durationMs: Long
)

data class EqualizerPresetInfo(
    val index: Int,
    val name: String
)

data class EqualizerState(
    val enabled: Boolean = false,
    val selectedPresetIndex: Int = 0,
    val presets: List<EqualizerPresetInfo> = emptyList(),
    val preamp: Float = 0f,
    val bands: List<Float> = List(10) { 0f },
    val bandFrequencies: List<Float> = listOf(
        60f, 170f, 310f, 600f, 1000f, 3000f, 6000f, 12000f, 14000f, 16000f
    )
)

data class VideoAdjustments(
    val enabled: Boolean = false,
    val brightness: Float = 1.0f, // 0.0..2.0
    val contrast: Float = 1.0f,   // 0.0..2.0
    val saturation: Float = 1.0f, // 0.0..3.0
    val gamma: Float = 1.0f,      // 0.01..10.0
    val hue: Float = 0f           // -180..180
)

data class MediaTechInfo(
    val title: String = "",
    val uri: String = "",
    val videoCodec: String = "—",
    val resolution: String = "—",
    val frameRate: String = "—",
    val audioCodec: String = "—",
    val audioChannels: String = "—",
    val audioSampleRate: String = "—",
    val bitrate: String = "—",
    val hwAcceleration: String = "Automático"
)

enum class PlayerSidePanel {
    NONE,
    AUDIO_TRACKS,
    SUBTITLES,
    SYNC_DELAY,
    SPEED,
    CHAPTERS_BOOKMARKS,
    EQUALIZER,
    VIDEO_OPTIONS,
    PLAY_QUEUE,
    MEDIA_INFO,
    SLEEP_TIMER
}

data class PlayerUiState(
    val currentVideo: VideoItem? = null,
    val queue: List<VideoItem> = emptyList(),
    val currentQueueIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val bufferingPercent: Float = 0f,
    val isEnded: Boolean = false,
    val errorMessage: String? = null,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackRate: Float = 1.0f,
    val aspectMode: AspectMode = AspectMode.BEST_FIT,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffleEnabled: Boolean = false,
    val audioTracks: List<TrackInfo> = emptyList(),
    val subtitleTracks: List<TrackInfo> = emptyList(),
    val chapters: List<ChapterInfo> = emptyList(),
    val currentChapterIndex: Int = -1,
    val audioDelayMs: Long = 0L,
    val subtitleDelayMs: Long = 0L,
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null,
    val sleepTimerRemainingSec: Int? = null,
    val sleepAfterCurrentVideo: Boolean = false,
    val hwDecodingOverride: HwDecodingMode? = null,
    val equalizer: EqualizerState = EqualizerState(),
    val videoAdjustments: VideoAdjustments = VideoAdjustments(),
    val techInfo: MediaTechInfo = MediaTechInfo(),
    val activePanel: PlayerSidePanel = PlayerSidePanel.NONE,
    val hudVisible: Boolean = true,
    val statusToast: String? = null,
    val seekPreviewDeltaSec: Int? = null,
    val pendingResumePositionMs: Long? = null,
    val availableExternalSubtitles: List<BrowserEntry> = emptyList(),
    val bookmarks: List<VideoBookmark> = emptyList(),
    val onlineSubQuery: String = "",
    val onlineSubLanguage: OnlineSubtitleLanguage = OnlineSubtitleLanguage.SPANISH,
    val onlineSubSearching: Boolean = false,
    val onlineSubDownloadingId: String? = null,
    val onlineSubMatchedTitle: String? = null,
    val onlineSubResults: List<OnlineSubtitleResult> = emptyList(),
    val onlineSubError: String? = null,
    val subtitleSize: SubtitleSize = SubtitleSize.NORMAL,
    val subtitleColor: SubtitleColor = SubtitleColor.WHITE,
    val subtitleBackground: Boolean = true,
    val subtitleEncoding: String = "UTF-8"
)
