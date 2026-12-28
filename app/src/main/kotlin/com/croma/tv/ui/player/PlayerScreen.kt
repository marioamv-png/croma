package com.croma.tv.ui.player

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.croma.tv.model.PlayerSidePanel
import com.croma.tv.model.RepeatMode
import com.croma.tv.player.VlcPlayerController
import com.croma.tv.ui.components.SmallBadge
import com.croma.tv.ui.components.TvActionButton
import com.croma.tv.ui.components.TvIconButton
import com.croma.tv.ui.theme.CromaColors
import com.croma.tv.util.FormatUtils
import kotlinx.coroutines.delay
import org.videolan.libvlc.util.VLCVideoLayout

@Composable
fun PlayerScreen(
    controller: VlcPlayerController,
    seekStepSeconds: Int,
    onExitPlayer: () -> Unit
) {
    val state by controller.uiState.collectAsState()
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val playPauseFocusRequester = remember { FocusRequester() }
    val seekBarFocusRequester = remember { FocusRequester() }
    val rootFocusRequester = remember { FocusRequester() }

    fun markInteraction() {
        lastInteractionMs = System.currentTimeMillis()
        if (!state.hudVisible) {
            controller.setHudVisible(true)
        }
    }

    // Auto-hide HUD after 5.5s of inactivity while playing and no side panel open
    LaunchedEffect(state.hudVisible, state.isPlaying, state.activePanel, lastInteractionMs) {
        if (state.hudVisible && state.isPlaying && state.activePanel == PlayerSidePanel.NONE && state.pendingResumePositionMs == null) {
            delay(5_500L)
            controller.setHudVisible(false)
        }
    }

    LaunchedEffect(state.hudVisible, state.activePanel) {
        if (state.hudVisible && state.activePanel == PlayerSidePanel.NONE) {
            runCatching { playPauseFocusRequester.requestFocus() }
        } else if (!state.hudVisible) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.detachVideoLayout()
        }
    }

    BackHandler {
        when {
            state.activePanel != PlayerSidePanel.NONE -> controller.closeSidePanel()
            state.pendingResumePositionMs != null -> controller.dismissResumePrompt()
            state.hudVisible && state.isPlaying -> controller.setHudVisible(false)
            else -> {
                controller.stopAndReset()
                onExitPlayer()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (state.activePanel != PlayerSidePanel.NONE) {
                    controller.closeSidePanel()
                } else {
                    lastInteractionMs = System.currentTimeMillis()
                    controller.toggleHud()
                }
            }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode

                when (code) {
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        markInteraction()
                        controller.togglePlayPause()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> {
                        markInteraction()
                        controller.play()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        markInteraction()
                        controller.pause()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        markInteraction()
                        controller.seekBySeconds(seekStepSeconds)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> {
                        markInteraction()
                        controller.seekBySeconds(-seekStepSeconds)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_NEXT -> {
                        markInteraction()
                        controller.playNextInQueue()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                        markInteraction()
                        controller.playPreviousInQueue()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_CAPTIONS -> {
                        markInteraction()
                        controller.openSidePanel(PlayerSidePanel.SUBTITLES)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_INFO -> {
                        markInteraction()
                        controller.openSidePanel(PlayerSidePanel.MEDIA_INFO)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MENU -> {
                        markInteraction()
                        controller.openSidePanel(PlayerSidePanel.VIDEO_OPTIONS)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!state.hudVisible && state.activePanel == PlayerSidePanel.NONE) {
                            controller.seekBySeconds(-seekStepSeconds)
                            true
                        } else {
                            lastInteractionMs = System.currentTimeMillis()
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!state.hudVisible && state.activePanel == PlayerSidePanel.NONE) {
                            controller.seekBySeconds(seekStepSeconds)
                            true
                        } else {
                            lastInteractionMs = System.currentTimeMillis()
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                    AndroidKeyEvent.KEYCODE_ENTER -> {
                        if (!state.hudVisible && state.activePanel == PlayerSidePanel.NONE) {
                            markInteraction()
                            controller.togglePlayPause()
                            true
                        } else {
                            lastInteractionMs = System.currentTimeMillis()
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_UP,
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!state.hudVisible && state.activePanel == PlayerSidePanel.NONE) {
                            markInteraction()
                            true
                        } else {
                            lastInteractionMs = System.currentTimeMillis()
                            false
                        }
                    }
                    else -> false
                }
            }
    ) {
        // Isolated LibVLC Native Hardware-Accelerated Video Surface (never recomposes on HUD/timer ticks)
        VlcVideoSurface(
            controller = controller,
            modifier = Modifier.fillMaxSize()
        )

        // Buffering Indicator
        if (state.isBuffering && state.errorMessage == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xB8080B14))
                    .border(1.dp, CromaColors.Divider, RoundedCornerShape(18.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = CromaColors.Cyan,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (state.bufferingPercent > 0f) {
                            "Cargando ${state.bufferingPercent.toInt()}%"
                        } else {
                            "Cargando video..."
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = CromaColors.TextPrimary
                    )
                }
            }
        }

        // Seek Preview Badge (±10s)
        state.seekPreviewDeltaSec?.let { delta ->
            Box(
                modifier = Modifier
                    .align(if (delta > 0) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xCC090D18))
                    .border(1.5.dp, CromaColors.ChromaticGradient, RoundedCornerShape(20.dp))
                    .padding(horizontal = 22.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (delta > 0) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                        contentDescription = null,
                        tint = CromaColors.Cyan,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "${if (delta > 0) "+" else ""}${delta}s",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                }
            }
        }

        // Status Toast (Aspect Ratio, Speed, Audio/Sub Delay, A-B Loop, Sleep Timer)
        AnimatedVisibility(
            visible = state.statusToast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 26.dp)
        ) {
            state.statusToast?.let { toastText ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xE00B101D),
                    modifier = Modifier.border(1.dp, CromaColors.Cyan.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                ) {
                    Text(
                        text = toastText,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Error Overlay
        state.errorMessage?.let { error ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(CromaColors.PanelBackdrop)
                    .border(1.5.dp, CromaColors.Danger, RoundedCornerShape(20.dp))
                    .padding(28.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Error de reproducción",
                        style = MaterialTheme.typography.headlineSmall,
                        color = CromaColors.Danger
                    )
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyLarge,
                        color = CromaColors.TextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvActionButton(
                            text = "Probar Software Decode",
                            accent = true,
                            onClick = {
                                controller.setHwDecodingOverride(com.croma.tv.model.HwDecodingMode.DISABLED)
                            }
                        )
                        TvActionButton(
                            text = "Volver",
                            onClick = {
                                controller.stopAndReset()
                                onExitPlayer()
                            }
                        )
                    }
                }
            }
        }

        // Resume Confirmation Prompt (when ResumeBehavior.ASK is configured)
        state.pendingResumePositionMs?.let { resumePos ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 82.dp, end = 32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(CromaColors.PanelBackdrop)
                    .border(1.5.dp, CromaColors.ChromaticGradient, RoundedCornerShape(16.dp))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "¿Reanudar desde ${FormatUtils.formatTime(resumePos)}?",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvActionButton(
                            text = "Reanudar",
                            accent = true,
                            onClick = { controller.acceptResumePrompt() }
                        )
                        TvActionButton(
                            text = "Desde 00:00",
                            onClick = { controller.dismissResumePrompt() }
                        )
                    }
                }
            }
        }

        // Cinematic Translucent HUD (Top Bar + Bottom Transport & VLC Power Toolbar)
        AnimatedVisibility(
            visible = state.hudVisible && state.activePanel == PlayerSidePanel.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Gradient Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xE006080E), Color(0x8006080E), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 32.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        TvIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Salir",
                            onClick = {
                                controller.stopAndReset()
                                onExitPlayer()
                            }
                        )
                        Column {
                            Text(
                                text = state.currentVideo?.title ?: "Croma",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subInfo = buildString {
                                if (state.techInfo.videoCodec != "—") {
                                    append(state.techInfo.videoCodec)
                                    if (state.techInfo.resolution != "—") append(" · ${state.techInfo.resolution}")
                                }
                                if (state.techInfo.audioCodec != "—") {
                                    if (isNotEmpty()) append(" · ")
                                    append(state.techInfo.audioCodec)
                                }
                                if (state.chapters.isNotEmpty() && state.currentChapterIndex in state.chapters.indices) {
                                    if (isNotEmpty()) append(" · ")
                                    append(state.chapters[state.currentChapterIndex].name)
                                }
                            }
                            if (subInfo.isNotBlank()) {
                                Text(
                                    text = subInfo,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CromaColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Active Status Pills (Speed, Aspect, A-B Loop, Sleep Timer, Equalizer)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.playbackRate != 1.0f) {
                            SmallBadge(text = FormatUtils.formatSpeed(state.playbackRate), highlight = true)
                        }
                        if (state.shuffleEnabled) {
                            SmallBadge(text = "Aleatorio", highlight = true)
                        }
                        if (state.abLoopStartMs != null) {
                            val abText = if (state.abLoopEndMs != null) "A↔B" else "A…"
                            SmallBadge(text = abText, highlight = true)
                        }
                        if (state.equalizer.enabled) {
                            SmallBadge(text = "EQ", highlight = true)
                        }
                        state.sleepTimerRemainingSec?.let { sec ->
                            SmallBadge(text = "⏱ ${sec / 60}:${String.format("%02d", sec % 60)}", highlight = true)
                        }
                        if (state.sleepAfterCurrentVideo) {
                            SmallBadge(text = "⏱ Fin video", highlight = true)
                        }
                        SmallBadge(text = state.aspectMode.label)
                    }
                }

                // Bottom Gradient Controls Area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xCC06080E), Color(0xF506080E))
                            )
                        )
                        .padding(horizontal = 32.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Interactive Seekbar with Chapter Ticks, A-B Loop Highlight, D-Pad & Touch Scrubbing
                    PlayerSeekBar(
                        currentPositionMs = state.currentPositionMs,
                        durationMs = state.durationMs,
                        abLoopStartMs = state.abLoopStartMs,
                        abLoopEndMs = state.abLoopEndMs,
                        chapters = state.chapters.map { it.timeOffsetMs },
                        seekStepSeconds = seekStepSeconds,
                        modifier = Modifier
                            .focusRequester(seekBarFocusRequester)
                            .focusProperties { down = playPauseFocusRequester },
                        onSeekBySeconds = {
                            markInteraction()
                            controller.seekBySeconds(it)
                        },
                        onSeekToPosition = { targetMs ->
                            markInteraction()
                            controller.seekTo(targetMs)
                        },
                        onTogglePlayPause = {
                            markInteraction()
                            controller.togglePlayPause()
                        }
                    )

                    // Row 1: Primary Playback Transport Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Left: Time info
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = FormatUtils.formatTime(state.currentPositionMs),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = CromaColors.Cyan
                            )
                            Text(
                                text = "/",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CromaColors.TextMuted
                            )
                            Text(
                                text = FormatUtils.formatTime(state.durationMs),
                                style = MaterialTheme.typography.titleMedium,
                                color = CromaColors.TextSecondary
                            )
                            if (state.durationMs > state.currentPositionMs && state.durationMs > 0L) {
                                Text(
                                    text = "(-${FormatUtils.formatTime(state.durationMs - state.currentPositionMs)})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CromaColors.TextMuted
                                )
                            }
                        }

                        // Center: Prev / Rewind / Play-Pause / Forward / Next
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TvIconButton(
                                icon = Icons.Rounded.SkipPrevious,
                                contentDescription = "Anterior",
                                onClick = {
                                    markInteraction()
                                    controller.playPreviousInQueue()
                                }
                            )
                            TvIconButton(
                                icon = Icons.Rounded.FastRewind,
                                contentDescription = "Retroceder",
                                onClick = {
                                    markInteraction()
                                    controller.seekBySeconds(-seekStepSeconds)
                                }
                            )
                            TvIconButton(
                                icon = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                                size = 58.dp,
                                accent = true,
                                modifier = Modifier
                                    .focusRequester(playPauseFocusRequester)
                                    .focusProperties { up = seekBarFocusRequester },
                                onClick = {
                                    markInteraction()
                                    controller.togglePlayPause()
                                }
                            )
                            TvIconButton(
                                icon = Icons.Rounded.FastForward,
                                contentDescription = "Avanzar",
                                onClick = {
                                    markInteraction()
                                    controller.seekBySeconds(seekStepSeconds)
                                }
                            )
                            TvIconButton(
                                icon = Icons.Rounded.SkipNext,
                                contentDescription = "Siguiente",
                                onClick = {
                                    markInteraction()
                                    controller.playNextInQueue()
                                }
                            )
                        }

                        // Right: Quick Aspect Ratio + Shuffle + Repeat + A-B Loop
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TvIconButton(
                                icon = Icons.Rounded.AspectRatio,
                                contentDescription = "Relación de aspecto",
                                onClick = {
                                    markInteraction()
                                    controller.cycleAspectMode()
                                }
                            )
                            TvIconButton(
                                icon = Icons.Rounded.Shuffle,
                                contentDescription = "Reproducción aleatoria",
                                active = state.shuffleEnabled,
                                onClick = {
                                    markInteraction()
                                    controller.toggleShuffle()
                                }
                            )
                            TvIconButton(
                                icon = if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                contentDescription = "Repetir",
                                active = state.repeatMode != RepeatMode.OFF,
                                onClick = {
                                    markInteraction()
                                    controller.cycleRepeatMode()
                                }
                            )
                            TvIconButton(
                                icon = Icons.Rounded.Loop,
                                contentDescription = "Bucle A-B",
                                active = state.abLoopStartMs != null,
                                onClick = {
                                    markInteraction()
                                    controller.toggleAbLoopPoint()
                                }
                            )
                        }
                    }

                    // Row 2: Full VLC Video Power Tools Bar (Audio, Subtitles, Delay, Speed, Chapters, EQ, Video Options, Sleep, Queue, Info)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HudToolPill(
                            label = "Audio",
                            icon = Icons.Rounded.Audiotrack,
                            active = state.audioTracks.size > 1,
                            onClick = { controller.openSidePanel(PlayerSidePanel.AUDIO_TRACKS) }
                        )
                        HudToolPill(
                            label = "Subtítulos",
                            icon = Icons.Rounded.Subtitles,
                            active = state.subtitleTracks.any { it.isSelected && it.id != -1 },
                            onClick = { controller.openSidePanel(PlayerSidePanel.SUBTITLES) }
                        )
                        HudToolPill(
                            label = "Sincro",
                            icon = Icons.Rounded.Sync,
                            active = state.audioDelayMs != 0L || state.subtitleDelayMs != 0L,
                            onClick = { controller.openSidePanel(PlayerSidePanel.SYNC_DELAY) }
                        )
                        HudToolPill(
                            label = FormatUtils.formatSpeed(state.playbackRate),
                            icon = Icons.Rounded.Speed,
                            active = state.playbackRate != 1.0f,
                            onClick = { controller.openSidePanel(PlayerSidePanel.SPEED) }
                        )
                        HudToolPill(
                            label = "Capítulos",
                            icon = Icons.Rounded.Bookmarks,
                            active = state.chapters.isNotEmpty() || state.bookmarks.isNotEmpty(),
                            onClick = { controller.openSidePanel(PlayerSidePanel.CHAPTERS_BOOKMARKS) }
                        )
                        HudToolPill(
                            label = "Ecualizador",
                            icon = Icons.Rounded.Equalizer,
                            active = state.equalizer.enabled,
                            onClick = { controller.openSidePanel(PlayerSidePanel.EQUALIZER) }
                        )
                        HudToolPill(
                            label = "Video",
                            icon = Icons.Rounded.Tune,
                            active = state.videoAdjustments.enabled || state.hwDecodingOverride != null,
                            onClick = { controller.openSidePanel(PlayerSidePanel.VIDEO_OPTIONS) }
                        )
                        HudToolPill(
                            label = "Temporizador",
                            icon = Icons.Rounded.Bedtime,
                            active = state.sleepTimerRemainingSec != null || state.sleepAfterCurrentVideo,
                            onClick = { controller.openSidePanel(PlayerSidePanel.SLEEP_TIMER) }
                        )
                        HudToolPill(
                            label = "Cola (${state.queue.size})",
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            onClick = { controller.openSidePanel(PlayerSidePanel.PLAY_QUEUE) }
                        )
                        HudToolPill(
                            label = "Info",
                            icon = Icons.Rounded.Info,
                            onClick = { controller.openSidePanel(PlayerSidePanel.MEDIA_INFO) }
                        )
                    }
                }
            }
        }

        // Slide-in Side Panel for All VLC Features
        AnimatedVisibility(
            visible = state.activePanel != PlayerSidePanel.NONE,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(420.dp)
        ) {
            PlayerSidePanelHost(
                state = state,
                controller = controller
            )
        }
    }
}

@Composable
private fun VlcVideoSurface(
    controller: VlcPlayerController,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            VLCVideoLayout(ctx).also { layout ->
                controller.attachVideoLayout(layout)
            }
        },
        modifier = modifier
    )
}

@Composable
private fun PlayerSeekBar(
    currentPositionMs: Long,
    durationMs: Long,
    abLoopStartMs: Long?,
    abLoopEndMs: Long?,
    chapters: List<Long>,
    seekStepSeconds: Int,
    onSeekBySeconds: (Int) -> Unit,
    onSeekToPosition: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    var barWidthPx by remember { mutableIntStateOf(0) }
    val fraction = if (durationMs > 0L) {
        (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isFocused) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "◀ Retroceder (-${seekStepSeconds}s)  ·  ▶ Adelantar (+${seekStepSeconds}s)  ·  Mantén pulsado para acelerar",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = CromaColors.Cyan
                )
                Text(
                    text = "${FormatUtils.formatTime(currentPositionMs)} / ${FormatUtils.formatTime(durationMs)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isFocused) 28.dp else 20.dp)
                .onSizeChanged { barWidthPx = it.width }
                .pointerInput(durationMs, barWidthPx) {
                    detectTapGestures { offset ->
                        if (barWidthPx > 0 && durationMs > 0L) {
                            val pct = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            onSeekToPosition((pct * durationMs).toLong())
                        }
                    }
                }
                .pointerInput(durationMs, barWidthPx) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        if (barWidthPx > 0 && durationMs > 0L) {
                            val pct = (change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            onSeekToPosition((pct * durationMs).toLong())
                        }
                    }
                }
                .focusable(interactionSource = interactionSource)
                .onPreviewKeyEvent { ev ->
                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val repeat = ev.nativeKeyEvent.repeatCount
                    val multiplier = when {
                        repeat >= 8 -> 4
                        repeat >= 3 -> 2
                        else -> 1
                    }
                    when (ev.nativeKeyEvent.keyCode) {
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                            onSeekBySeconds(-seekStepSeconds * multiplier)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                            onSeekBySeconds(seekStepSeconds * multiplier)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                        AndroidKeyEvent.KEYCODE_ENTER -> {
                            onTogglePlayPause()
                            true
                        }
                        else -> false
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            // Track background
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isFocused) 10.dp else 6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0x45FFFFFF))
                    .then(
                        if (isFocused) Modifier.border(1.5.dp, CromaColors.Cyan, RoundedCornerShape(6.dp))
                        else Modifier
                    )
            ) {
                // Active progress bar with Croma chromatic gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(CromaColors.ChromaticGradient)
                )
            }

            // A-B Loop indicator dots
            if (durationMs > 0L && abLoopStartMs != null) {
                val aFrac = (abLoopStartMs.toFloat() / durationMs.toFloat()).coerceIn(0.01f, 0.99f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(aFrac)
                        .height(14.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(CromaColors.Amber)
                    )
                }
                if (abLoopEndMs != null) {
                    val bFrac = (abLoopEndMs.toFloat() / durationMs.toFloat()).coerceIn(0.01f, 0.99f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(bFrac)
                            .height(14.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(CromaColors.Magenta)
                        )
                    }
                }
            }

            // Chapter marker ticks
            if (durationMs > 0L && chapters.isNotEmpty()) {
                chapters.take(24).forEach { offsetMs ->
                    val chFrac = (offsetMs.toFloat() / durationMs.toFloat()).coerceIn(0.01f, 0.99f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(chFrac)
                            .height(10.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(10.dp)
                                .background(Color.White.copy(alpha = 0.7f))
                        )
                    }
                }
            }

            // Playhead thumb (always visible subtly, enlarged & glowing when focused)
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceAtLeast(0.015f)),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isFocused) 20.dp else 12.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(2.dp, if (isFocused) CromaColors.Cyan else CromaColors.Violet, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun HudToolPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bg = when {
        isFocused -> CromaColors.SurfaceFocused
        active -> Color(0x3D00E5FF)
        else -> Color(0x99121726)
    }
    val contentColor = when {
        isFocused -> Color.White
        active -> CromaColors.Cyan
        else -> CromaColors.TextSecondary
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .then(
                if (isFocused) Modifier.border(1.5.dp, CromaColors.ChromaticGradient, RoundedCornerShape(10.dp))
                else if (active) Modifier.border(1.dp, CromaColors.Cyan.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                else Modifier.border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(10.dp))
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusable(interactionSource = interactionSource)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1
        )
    }
}
