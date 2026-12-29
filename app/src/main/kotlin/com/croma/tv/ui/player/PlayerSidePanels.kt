package com.croma.tv.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.croma.tv.model.AspectMode
import com.croma.tv.model.HwDecodingMode
import com.croma.tv.model.OnlineSubtitleLanguage
import com.croma.tv.model.PlayerSidePanel
import com.croma.tv.model.PlayerUiState
import com.croma.tv.model.SubtitleColor
import com.croma.tv.model.SubtitleSize
import com.croma.tv.player.VlcPlayerController
import com.croma.tv.ui.components.SmallBadge
import com.croma.tv.ui.components.TvActionButton
import com.croma.tv.ui.components.TvFocusableRow
import com.croma.tv.ui.components.TvIconButton
import com.croma.tv.ui.theme.CromaColors
import com.croma.tv.util.FormatUtils

@Composable
fun PlayerSidePanelHost(
    state: PlayerUiState,
    controller: VlcPlayerController
) {
    val panelTitle = when (state.activePanel) {
        PlayerSidePanel.AUDIO_TRACKS -> "Pistas de Audio"
        PlayerSidePanel.SUBTITLES -> "Subtítulos"
        PlayerSidePanel.SYNC_DELAY -> "Sincronización Audio / Subtítulos"
        PlayerSidePanel.SPEED -> "Velocidad de Reproducción"
        PlayerSidePanel.CHAPTERS_BOOKMARKS -> "Capítulos, Marcadores e Ir a"
        PlayerSidePanel.EQUALIZER -> "Ecualizador VLC (10 Bandas)"
        PlayerSidePanel.VIDEO_OPTIONS -> "Opciones de Video e Imagen"
        PlayerSidePanel.PLAY_QUEUE -> "Cola de Reproducción"
        PlayerSidePanel.MEDIA_INFO -> "Información del Medio"
        PlayerSidePanel.SLEEP_TIMER -> "Temporizador de Apagado"
        PlayerSidePanel.NONE -> ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CromaColors.PanelBackdrop)
            .border(1.dp, CromaColors.Divider)
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = panelTitle,
                style = MaterialTheme.typography.titleLarge,
                color = CromaColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            TvIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Cerrar panel",
                size = 38.dp,
                onClick = { controller.closeSidePanel() }
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = CromaColors.Divider)
        Spacer(Modifier.height(14.dp))

        when (state.activePanel) {
            PlayerSidePanel.AUDIO_TRACKS -> AudioTracksPanel(state, controller)
            PlayerSidePanel.SUBTITLES -> SubtitlesPanel(state, controller)
            PlayerSidePanel.SYNC_DELAY -> SyncDelayPanel(state, controller)
            PlayerSidePanel.SPEED -> SpeedPanel(state, controller)
            PlayerSidePanel.CHAPTERS_BOOKMARKS -> ChaptersAndBookmarksPanel(state, controller)
            PlayerSidePanel.EQUALIZER -> EqualizerPanel(state, controller)
            PlayerSidePanel.VIDEO_OPTIONS -> VideoOptionsPanel(state, controller)
            PlayerSidePanel.PLAY_QUEUE -> PlayQueuePanel(state, controller)
            PlayerSidePanel.MEDIA_INFO -> MediaInfoPanel(state)
            PlayerSidePanel.SLEEP_TIMER -> SleepTimerPanel(state, controller)
            PlayerSidePanel.NONE -> Unit
        }
    }
}

@Composable
private fun AudioTracksPanel(state: PlayerUiState, controller: VlcPlayerController) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        if (state.audioTracks.isEmpty()) {
            item {
                Text(
                    text = "No se detectaron pistas de audio seleccionables.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CromaColors.TextSecondary
                )
            }
        } else {
            items(state.audioTracks, key = { it.id }) { track ->
                TvFocusableRow(
                    title = track.name,
                    subtitle = if (track.id == -1) "Silenciar pista de audio" else "ID #${track.id}",
                    icon = if (track.isSelected) Icons.Rounded.Check else Icons.Rounded.Audiotrack,
                    selected = track.isSelected,
                    onClick = { controller.selectAudioTrack(track.id) }
                )
            }
        }
    }
}

@Composable
private fun SubtitlesPanel(state: PlayerUiState, controller: VlcPlayerController) {
    // 3 friendly tabs: 0 = Pistas/Local, 1 = Buscar en línea, 2 = Estilo y Sincro
    var selectedTab by remember { mutableIntStateOf(0) }
    var seriesMode by remember { mutableStateOf(false) }
    var seasonNum by remember { mutableIntStateOf(1) }
    var episodeNum by remember { mutableIntStateOf(1) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Friendly 3-Tab Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TvActionButton(
                text = "Pistas",
                icon = Icons.Rounded.Subtitles,
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.weight(1f)
            )
            TvActionButton(
                text = "En línea",
                icon = Icons.Rounded.CloudDownload,
                selected = selectedTab == 1,
                accent = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.weight(1f)
            )
            TvActionButton(
                text = "Estilo",
                icon = Icons.Rounded.Tune,
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                modifier = Modifier.weight(1f)
            )
        }

        when (selectedTab) {
            0 -> {
                // Tab 0: Quick Off + Embedded Tracks + Local Files
                val subtitlesDisabled = state.subtitleTracks.none { it.isSelected && it.id != -1 }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item(key = "quick_actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TvActionButton(
                                text = "Desactivar",
                                icon = Icons.Rounded.SubtitlesOff,
                                selected = subtitlesDisabled,
                                onClick = { controller.selectSubtitleTrack(-1) },
                                modifier = Modifier.weight(1f)
                            )
                            TvActionButton(
                                text = "Buscar en línea",
                                icon = Icons.Rounded.Search,
                                accent = true,
                                onClick = {
                                    selectedTab = 1
                                    if (state.onlineSubResults.isEmpty() && !state.onlineSubSearching) {
                                        controller.searchOnlineSubtitles()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item(key = "emb_header") {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Subtítulos disponibles en el video",
                            style = MaterialTheme.typography.labelLarge,
                            color = CromaColors.Cyan
                        )
                    }
                    val realTracks = state.subtitleTracks.filter { it.id != -1 }
                    if (realTracks.isEmpty()) {
                        item(key = "no_emb") {
                            Text(
                                text = "Sin pistas integradas. Usa «Buscar en línea» para descargar subtítulos en Español al instante.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CromaColors.TextSecondary
                            )
                        }
                    } else {
                        items(realTracks, key = { "sub_${it.id}" }) { track ->
                            TvFocusableRow(
                                title = track.name,
                                subtitle = if (track.isSelected) "Activo en pantalla" else "Pista #${track.id}",
                                icon = if (track.isSelected) Icons.Rounded.Check else Icons.Rounded.Subtitles,
                                selected = track.isSelected,
                                onClick = { controller.selectSubtitleTrack(track.id) }
                            )
                        }
                    }

                    item(key = "ext_header") {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Archivos locales (.srt, .ass, .vtt, .sub)",
                            style = MaterialTheme.typography.labelLarge,
                            color = CromaColors.Cyan
                        )
                    }
                    if (state.availableExternalSubtitles.isEmpty()) {
                        item(key = "no_ext") {
                            Text(
                                text = "No se detectaron archivos locales cercanos.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CromaColors.TextSecondary
                            )
                        }
                    } else {
                        items(state.availableExternalSubtitles, key = { it.id }) { subFile ->
                            TvFocusableRow(
                                title = subFile.name,
                                subtitle = subFile.subtitleHint ?: "Archivo local",
                                icon = Icons.Rounded.Subtitles,
                                trailingText = "Aplicar",
                                onClick = { controller.loadExternalSubtitle(subFile.pathOrUri) }
                            )
                        }
                    }
                }
            }

            1 -> {
                // Tab 1: Online Subtitle Search (OpenSubtitles v3 — Zero API Key)
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item(key = "online_search_box") {
                        OutlinedTextField(
                            value = state.onlineSubQuery,
                            onValueChange = { controller.setOnlineSubtitleQuery(it) },
                            label = { Text("Película, serie o IMDb (ej. The Matrix)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CromaColors.FocusBorder,
                                unfocusedBorderColor = CromaColors.Divider,
                                focusedLabelColor = CromaColors.Cyan,
                                unfocusedLabelColor = CromaColors.TextSecondary,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )
                    }

                    item(key = "online_lang_pills") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OnlineSubtitleLanguage.entries.forEach { lang ->
                                TvActionButton(
                                    text = lang.label,
                                    selected = state.onlineSubLanguage == lang,
                                    onClick = { controller.setOnlineSubtitleLanguage(lang) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item(key = "online_series_toggle") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TvActionButton(
                                text = if (seriesMode) "Serie: T${seasonNum} E${episodeNum}" else "Película",
                                selected = seriesMode,
                                onClick = { seriesMode = !seriesMode },
                                modifier = Modifier.weight(1f)
                            )
                            TvActionButton(
                                text = if (state.onlineSubSearching) "Buscando..." else "Buscar",
                                icon = Icons.Rounded.Search,
                                accent = true,
                                onClick = {
                                    controller.searchOnlineSubtitles(
                                        season = if (seriesMode) seasonNum else null,
                                        episode = if (seriesMode) episodeNum else null
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (seriesMode) {
                        item(key = "series_steppers") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AdjustmentStepperRow(
                                    label = "Temporada",
                                    valueText = "T$seasonNum",
                                    onMinus = { seasonNum = (seasonNum - 1).coerceAtLeast(1) },
                                    onPlus = { seasonNum += 1 }
                                )
                                AdjustmentStepperRow(
                                    label = "Episodio",
                                    valueText = "E$episodeNum",
                                    onMinus = { episodeNum = (episodeNum - 1).coerceAtLeast(1) },
                                    onPlus = { episodeNum += 1 }
                                )
                            }
                        }
                    }

                    if (state.onlineSubSearching) {
                        item(key = "online_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = CromaColors.Cyan, modifier = Modifier.size(34.dp))
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "Buscando subtítulos en OpenSubtitles...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CromaColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    state.onlineSubError?.let { err ->
                        item(key = "online_err") {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CromaColors.Amber
                            )
                        }
                    }

                    state.onlineSubMatchedTitle?.let { matched ->
                        item(key = "online_match_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = matched,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CromaColors.Cyan,
                                    modifier = Modifier.weight(1f)
                                )
                                SmallBadge(text = "${state.onlineSubResults.size} subs")
                            }
                        }
                    }

                    items(state.onlineSubResults, key = { "os_${it.id}" }) { item ->
                        val isDownloading = state.onlineSubDownloadingId == item.id
                        TvFocusableRow(
                            title = item.fileName,
                            subtitle = "${item.languageLabel} · ${item.releaseInfo}",
                            icon = Icons.Rounded.CloudDownload,
                            trailingText = if (isDownloading) "Bajando..." else "Usar",
                            selected = isDownloading,
                            onClick = {
                                if (!isDownloading) {
                                    controller.downloadAndApplyOnlineSubtitle(item)
                                }
                            }
                        )
                    }
                }
            }

            2 -> {
                // Tab 2: Live Friendly Appearance Preview + Quick Sync
                val previewSp = when (state.subtitleSize) {
                    SubtitleSize.SMALL -> 14.sp
                    SubtitleSize.NORMAL -> 17.sp
                    SubtitleSize.LARGE -> 21.sp
                    SubtitleSize.EXTRA_LARGE -> 25.sp
                }
                val encodings = listOf("UTF-8", "Windows-1252", "ISO-8859-1")

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Live Visual Subtitle Preview Box
                    item(key = "sub_preview") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CromaColors.CardPlaceholderGradient)
                                .border(1.dp, CromaColors.Divider, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Así se verán tus subtítulos",
                                fontSize = previewSp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(state.subtitleColor.previewHex),
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (state.subtitleBackground) Color(0xB3000000) else Color.Transparent)
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    item(key = "sub_size_lbl") {
                        Text("Tamaño de letra", style = MaterialTheme.typography.labelLarge, color = CromaColors.Cyan)
                    }
                    item(key = "sub_size_row") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            SubtitleSize.entries.forEach { sz ->
                                TvActionButton(
                                    text = sz.label.take(7),
                                    selected = state.subtitleSize == sz,
                                    onClick = { controller.updateSubtitleAppearance(size = sz) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item(key = "sub_color_lbl") {
                        Text("Color de texto", style = MaterialTheme.typography.labelLarge, color = CromaColors.Cyan)
                    }
                    item(key = "sub_color_row") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            SubtitleColor.entries.forEach { col ->
                                TvActionButton(
                                    text = col.label,
                                    selected = state.subtitleColor == col,
                                    onClick = { controller.updateSubtitleAppearance(color = col) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item(key = "sub_bg_enc") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            TvActionButton(
                                text = if (state.subtitleBackground) "Fondo: SÍ" else "Fondo: NO",
                                selected = state.subtitleBackground,
                                onClick = {
                                    controller.updateSubtitleAppearance(background = !state.subtitleBackground)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            TvActionButton(
                                text = state.subtitleEncoding,
                                onClick = {
                                    val idx = encodings.indexOf(state.subtitleEncoding).coerceAtLeast(0)
                                    val next = encodings[(idx + 1) % encodings.size]
                                    controller.updateSubtitleAppearance(encoding = next)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item(key = "apply_style_btn") {
                        TvActionButton(
                            text = "Aplicar estilo ahora",
                            accent = true,
                            onClick = { controller.applySubtitleStyleLive() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    item(key = "quick_sub_sync") {
                        SyncControlBlock(
                            title = "Sincronización rápida",
                            valueText = FormatUtils.formatSignedDelayMs(state.subtitleDelayMs),
                            onMinusBig = { controller.adjustSubtitleDelay(-500L) },
                            onMinusSmall = { controller.adjustSubtitleDelay(-50L) },
                            onReset = { controller.resetSubtitleDelay() },
                            onPlusSmall = { controller.adjustSubtitleDelay(50L) },
                            onPlusBig = { controller.adjustSubtitleDelay(500L) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncDelayPanel(state: PlayerUiState, controller: VlcPlayerController) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "audio_sync") {
            SyncControlBlock(
                title = "Retraso de Audio",
                valueText = FormatUtils.formatSignedDelayMs(state.audioDelayMs),
                onMinusBig = { controller.adjustAudioDelay(-250L) },
                onMinusSmall = { controller.adjustAudioDelay(-50L) },
                onReset = { controller.resetAudioDelay() },
                onPlusSmall = { controller.adjustAudioDelay(50L) },
                onPlusBig = { controller.adjustAudioDelay(250L) }
            )
        }
        item(key = "sub_sync") {
            SyncControlBlock(
                title = "Retraso de Subtítulos",
                valueText = FormatUtils.formatSignedDelayMs(state.subtitleDelayMs),
                onMinusBig = { controller.adjustSubtitleDelay(-500L) },
                onMinusSmall = { controller.adjustSubtitleDelay(-50L) },
                onReset = { controller.resetSubtitleDelay() },
                onPlusSmall = { controller.adjustSubtitleDelay(50L) },
                onPlusBig = { controller.adjustSubtitleDelay(500L) }
            )
        }
    }
}

@Composable
private fun SyncControlBlock(
    title: String,
    valueText: String,
    onMinusBig: () -> Unit,
    onMinusSmall: () -> Unit,
    onReset: () -> Unit,
    onPlusSmall: () -> Unit,
    onPlusBig: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CromaColors.Surface, RoundedCornerShape(14.dp))
            .border(1.dp, CromaColors.Divider, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = CromaColors.TextPrimary)
            Text(
                valueText,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = CromaColors.Cyan
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TvActionButton(text = "--", onClick = onMinusBig, modifier = Modifier.weight(1f))
            TvActionButton(text = "-50", onClick = onMinusSmall, modifier = Modifier.weight(1f))
            TvActionButton(text = "0", onClick = onReset, modifier = Modifier.weight(1f))
            TvActionButton(text = "+50", onClick = onPlusSmall, modifier = Modifier.weight(1f))
            TvActionButton(text = "++", onClick = onPlusBig, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun SpeedPanel(state: PlayerUiState, controller: VlcPlayerController) {
    val presets = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 3.0f, 4.0f)

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "fine") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvIconButton(
                    icon = Icons.Rounded.Remove,
                    contentDescription = "Reducir velocidad",
                    onClick = { controller.setPlaybackRate(state.playbackRate - 0.05f) }
                )
                Text(
                    text = FormatUtils.formatSpeed(state.playbackRate),
                    style = MaterialTheme.typography.headlineMedium,
                    color = CromaColors.Cyan
                )
                TvIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Aumentar velocidad",
                    onClick = { controller.setPlaybackRate(state.playbackRate + 0.05f) }
                )
            }
        }
        items(presets, key = { it }) { rate ->
            TvFocusableRow(
                title = FormatUtils.formatSpeed(rate),
                subtitle = if (rate == 1.0f) "Velocidad normal" else null,
                selected = kotlin.math.abs(state.playbackRate - rate) < 0.02f,
                onClick = { controller.setPlaybackRate(rate) }
            )
        }
    }
}

@Composable
private fun ChaptersAndBookmarksPanel(state: PlayerUiState, controller: VlcPlayerController) {
    var jumpMinutes by remember { mutableIntStateOf((state.currentPositionMs / 60_000L).toInt()) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Jump to exact minute (Ir a tiempo)
        item(key = "goto") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CromaColors.Surface, RoundedCornerShape(14.dp))
                    .border(1.dp, CromaColors.Divider, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Ir a tiempo exacto", style = MaterialTheme.typography.titleMedium, color = CromaColors.Cyan)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvActionButton(text = "-5m", onClick = { jumpMinutes = (jumpMinutes - 5).coerceAtLeast(0) })
                    TvActionButton(text = "-1m", onClick = { jumpMinutes = (jumpMinutes - 1).coerceAtLeast(0) })
                    Text(
                        text = "${jumpMinutes}m",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    TvActionButton(text = "+1m", onClick = { jumpMinutes += 1 })
                    TvActionButton(text = "+5m", onClick = { jumpMinutes += 5 })
                }
                TvActionButton(
                    text = "Saltar a ${FormatUtils.formatTime(jumpMinutes * 60_000L)}",
                    accent = true,
                    onClick = {
                        controller.seekTo(jumpMinutes * 60_000L)
                        controller.closeSidePanel()
                    }
                )
            }
        }

        // Bookmarks
        item(key = "bm_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Marcadores", style = MaterialTheme.typography.labelLarge, color = CromaColors.Cyan)
                TvActionButton(
                    text = "Añadir aquí",
                    icon = Icons.Rounded.Add,
                    onClick = { controller.addBookmarkAtCurrentPosition() }
                )
            }
        }

        if (state.bookmarks.isEmpty()) {
            item(key = "no_bm") {
                Text(
                    text = "Sin marcadores guardados para este video.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CromaColors.TextSecondary
                )
            }
        } else {
            items(state.bookmarks, key = { it.id }) { bm ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvFocusableRow(
                        title = bm.label,
                        subtitle = FormatUtils.formatTime(bm.positionMs),
                        icon = Icons.Rounded.Bookmark,
                        onClick = { controller.seekTo(bm.positionMs) },
                        modifier = Modifier.weight(1f)
                    )
                    TvIconButton(
                        icon = Icons.Rounded.Delete,
                        contentDescription = "Eliminar marcador",
                        size = 40.dp,
                        onClick = { controller.removeBookmark(bm.id) }
                    )
                }
            }
        }

        // Embedded Chapters
        item(key = "ch_header") {
            Spacer(Modifier.height(6.dp))
            Text("Capítulos del archivo", style = MaterialTheme.typography.labelLarge, color = CromaColors.Cyan)
        }
        if (state.chapters.isEmpty()) {
            item(key = "no_ch") {
                Text(
                    text = "Este archivo no contiene capítulos MKV/MP4.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CromaColors.TextSecondary
                )
            }
        } else {
            items(state.chapters, key = { "ch_${it.index}" }) { ch ->
                TvFocusableRow(
                    title = ch.name,
                    subtitle = FormatUtils.formatTime(ch.timeOffsetMs),
                    selected = state.currentChapterIndex == ch.index,
                    onClick = { controller.selectChapter(ch.index) }
                )
            }
        }
    }
}

@Composable
private fun EqualizerPanel(state: PlayerUiState, controller: VlcPlayerController) {
    val eq = state.equalizer

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "eq_toggle") {
            TvActionButton(
                text = if (eq.enabled) "Ecualizador: ACTIVADO" else "Ecualizador: DESACTIVADO",
                accent = eq.enabled,
                onClick = { controller.setEqualizerEnabled(!eq.enabled) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item(key = "eq_preamp") {
            AdjustmentStepperRow(
                label = "Preamplificador",
                valueText = String.format(java.util.Locale.US, "%+.1f dB", eq.preamp),
                onMinus = { controller.setEqualizerPreamp(eq.preamp - 1f) },
                onPlus = { controller.setEqualizerPreamp(eq.preamp + 1f) }
            )
        }

        item(key = "eq_presets_title") {
            Text("Perfiles (Presets)", style = MaterialTheme.typography.labelLarge, color = CromaColors.Cyan)
        }
        items(eq.presets, key = { "preset_${it.index}" }) { preset ->
            TvFocusableRow(
                title = preset.name,
                selected = eq.enabled && eq.selectedPresetIndex == preset.index,
                onClick = { controller.selectEqualizerPreset(preset.index) }
            )
        }

        item(key = "eq_bands_title") {
            Spacer(Modifier.height(6.dp))
            Text("Bandas de frecuencia", style = MaterialTheme.typography.labelLarge, color = CromaColors.Cyan)
        }
        itemsIndexed(eq.bands) { idx, gain ->
            val freq = eq.bandFrequencies.getOrNull(idx) ?: 0f
            val freqLabel = if (freq >= 1000f) "${(freq / 1000f).toInt()} kHz" else "${freq.toInt()} Hz"
            AdjustmentStepperRow(
                label = freqLabel,
                valueText = String.format(java.util.Locale.US, "%+.1f dB", gain),
                onMinus = { controller.setEqualizerBand(idx, gain - 1.5f) },
                onPlus = { controller.setEqualizerBand(idx, gain + 1.5f) }
            )
        }
    }
}

@Composable
private fun VideoOptionsPanel(state: PlayerUiState, controller: VlcPlayerController) {
    val adj = state.videoAdjustments

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "aspect_title") {
            Text("Relación de aspecto y recorte", style = MaterialTheme.typography.labelLarge, color = CromaColors.Cyan)
        }
        items(AspectMode.entries, key = { it.name }) { mode ->
            TvFocusableRow(
                title = mode.label,
                selected = state.aspectMode == mode,
                onClick = { controller.applyAspectMode(mode) }
            )
        }

        item(key = "hw_title") {
            Spacer(Modifier.height(6.dp))
            Text("Decodificación (para este video)", style = MaterialTheme.typography.labelLarge, color = CromaColors.Cyan)
        }
        items(HwDecodingMode.entries, key = { it.name }) { mode ->
            TvFocusableRow(
                title = mode.label,
                subtitle = mode.description,
                selected = state.hwDecodingOverride == mode,
                onClick = { controller.setHwDecodingOverride(mode) }
            )
        }

        item(key = "adj_title") {
            Spacer(Modifier.height(6.dp))
            Text("Filtros de imagen (Color / Brillo)", style = MaterialTheme.typography.labelLarge, color = CromaColors.Cyan)
        }
        item(key = "adj_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AdjustmentStepperRow(
                    label = "Brillo",
                    valueText = String.format(java.util.Locale.US, "%.2f", adj.brightness),
                    onMinus = {
                        controller.updateVideoAdjustments {
                            it.copy(enabled = true, brightness = (it.brightness - 0.1f).coerceIn(0.2f, 2.0f))
                        }
                    },
                    onPlus = {
                        controller.updateVideoAdjustments {
                            it.copy(enabled = true, brightness = (it.brightness + 0.1f).coerceIn(0.2f, 2.0f))
                        }
                    }
                )
                AdjustmentStepperRow(
                    label = "Contraste",
                    valueText = String.format(java.util.Locale.US, "%.2f", adj.contrast),
                    onMinus = {
                        controller.updateVideoAdjustments {
                            it.copy(enabled = true, contrast = (it.contrast - 0.1f).coerceIn(0.2f, 2.0f))
                        }
                    },
                    onPlus = {
                        controller.updateVideoAdjustments {
                            it.copy(enabled = true, contrast = (it.contrast + 0.1f).coerceIn(0.2f, 2.0f))
                        }
                    }
                )
                AdjustmentStepperRow(
                    label = "Saturación",
                    valueText = String.format(java.util.Locale.US, "%.2f", adj.saturation),
                    onMinus = {
                        controller.updateVideoAdjustments {
                            it.copy(enabled = true, saturation = (it.saturation - 0.15f).coerceIn(0f, 3.0f))
                        }
                    },
                    onPlus = {
                        controller.updateVideoAdjustments {
                            it.copy(enabled = true, saturation = (it.saturation + 0.15f).coerceIn(0f, 3.0f))
                        }
                    }
                )
                AdjustmentStepperRow(
                    label = "Gamma",
                    valueText = String.format(java.util.Locale.US, "%.2f", adj.gamma),
                    onMinus = {
                        controller.updateVideoAdjustments {
                            it.copy(enabled = true, gamma = (it.gamma - 0.1f).coerceIn(0.2f, 3.0f))
                        }
                    },
                    onPlus = {
                        controller.updateVideoAdjustments {
                            it.copy(enabled = true, gamma = (it.gamma + 0.1f).coerceIn(0.2f, 3.0f))
                        }
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionButton(
                        text = "Aplicar filtros",
                        accent = true,
                        onClick = { controller.applyVideoAdjustmentsToEngine() },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = "Restablecer",
                        icon = Icons.Rounded.Refresh,
                        onClick = {
                            controller.updateVideoAdjustments {
                                com.croma.tv.model.VideoAdjustments(enabled = false)
                            }
                            controller.applyVideoAdjustmentsToEngine()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SleepTimerPanel(state: PlayerUiState, controller: VlcPlayerController) {
    val options = listOf(15, 30, 45, 60, 90, 120)

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "sleep_off") {
            TvFocusableRow(
                title = "Desactivado",
                selected = state.sleepTimerRemainingSec == null && !state.sleepAfterCurrentVideo,
                onClick = { controller.setSleepTimerMinutes(null) }
            )
        }
        item(key = "sleep_end") {
            TvFocusableRow(
                title = "Al finalizar este video",
                selected = state.sleepAfterCurrentVideo,
                onClick = { controller.setSleepAfterCurrentVideo() }
            )
        }
        items(options, key = { it }) { mins ->
            TvFocusableRow(
                title = "$mins minutos",
                onClick = { controller.setSleepTimerMinutes(mins) }
            )
        }
    }
}

@Composable
private fun PlayQueuePanel(state: PlayerUiState, controller: VlcPlayerController) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        itemsIndexed(state.queue) { idx, item ->
            TvFocusableRow(
                title = item.title,
                subtitle = item.folderName,
                icon = Icons.Rounded.Movie,
                trailingText = if (idx == state.currentQueueIndex) "En curso" else "#${idx + 1}",
                selected = idx == state.currentQueueIndex,
                onClick = { controller.playQueueItemAt(idx) }
            )
        }
    }
}

@Composable
private fun MediaInfoPanel(state: PlayerUiState) {
    val info = state.techInfo
    val rows = listOf(
        "Título" to info.title,
        "Códec de Video" to info.videoCodec,
        "Resolución" to info.resolution,
        "Fotogramas (FPS)" to info.frameRate,
        "Códec de Audio" to info.audioCodec,
        "Canales de Audio" to info.audioChannels,
        "Frecuencia Audio" to info.audioSampleRate,
        "Tasa de bits" to info.bitrate,
        "Aceleración HW" to info.hwAcceleration,
        "Relación aspecto" to state.aspectMode.label,
        "Motor" to "VideoLAN LibVLC 3.7",
        "Origen" to info.uri
    )

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        items(rows, key = { it.first }) { (label, value) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CromaColors.Surface, RoundedCornerShape(12.dp))
                    .border(1.dp, CromaColors.Divider, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = CromaColors.Cyan)
                Spacer(Modifier.height(2.dp))
                Text(value, style = MaterialTheme.typography.bodyMedium, color = CromaColors.TextPrimary)
            }
        }
    }
}

@Composable
private fun AdjustmentStepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CromaColors.Surface, RoundedCornerShape(12.dp))
            .border(1.dp, CromaColors.Divider, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = CromaColors.TextPrimary)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TvIconButton(icon = Icons.Rounded.Remove, contentDescription = "Menos", size = 34.dp, onClick = onMinus)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = CromaColors.Cyan
            )
            TvIconButton(icon = Icons.Rounded.Add, contentDescription = "Más", size = 34.dp, onClick = onPlus)
        }
    }
}
