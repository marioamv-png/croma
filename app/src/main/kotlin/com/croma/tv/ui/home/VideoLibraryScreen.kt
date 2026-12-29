package com.croma.tv.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.croma.tv.data.VideoThumbnailCache
import com.croma.tv.model.VideoFolder
import com.croma.tv.model.VideoItem
import com.croma.tv.model.VideoSortOrder
import com.croma.tv.model.VideoViewMode
import com.croma.tv.ui.components.DisneyHubTile
import com.croma.tv.ui.components.SectionHeader
import com.croma.tv.ui.components.SmallBadge
import com.croma.tv.ui.components.TvActionButton
import com.croma.tv.ui.components.VideoCard
import com.croma.tv.ui.components.VideoIconTile
import com.croma.tv.ui.components.VideoListRow
import com.croma.tv.ui.theme.CromaColors
import com.croma.tv.util.FormatUtils

@Composable
fun VideoLibraryScreen(
    videos: List<VideoItem>,
    folders: List<VideoFolder>,
    sortOrder: VideoSortOrder,
    viewMode: VideoViewMode,
    searchQuery: String,
    isLoading: Boolean,
    hasStoragePermission: Boolean,
    thumbnailCache: VideoThumbnailCache,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onSortChange: (VideoSortOrder) -> Unit,
    onViewModeChange: (VideoViewMode) -> Unit,
    onSearchChange: (String) -> Unit,
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onPlayShuffled: (List<VideoItem>) -> Unit,
    onOpenNetworkTab: () -> Unit
) {
    var groupByFolders by remember { mutableStateOf(false) }
    var selectedFolder by remember { mutableStateOf<VideoFolder?>(null) }
    var showSearchField by remember { mutableStateOf(false) }

    val filteredVideos = remember(videos, searchQuery, sortOrder, selectedFolder) {
        val base = selectedFolder?.videos ?: videos
        val queried = if (searchQuery.isBlank()) {
            base
        } else {
            val q = searchQuery.trim().lowercase()
            base.filter {
                it.title.lowercase().contains(q) || it.folderName.lowercase().contains(q)
            }
        }
        when (sortOrder) {
            VideoSortOrder.NAME_ASC -> queried.sortedBy { it.title.lowercase() }
            VideoSortOrder.NAME_DESC -> queried.sortedByDescending { it.title.lowercase() }
            VideoSortOrder.DATE_DESC -> queried.sortedByDescending { it.dateAddedSec }
            VideoSortOrder.DURATION_DESC -> queried.sortedByDescending { it.durationMs }
            VideoSortOrder.SIZE_DESC -> queried.sortedByDescending { it.sizeBytes }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 22.dp)
    ) {
        // Header + Action Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedFolder != null) {
                    TvActionButton(
                        text = "Carpetas",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        onClick = { selectedFolder = null }
                    )
                }
                SectionHeader(
                    title = selectedFolder?.name ?: "Biblioteca de Video",
                    subtitle = if (selectedFolder != null) {
                        "${filteredVideos.size} videos en esta carpeta"
                    } else {
                        "${videos.size} videos · ${folders.size} carpetas · Motor LibVLC"
                    }
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (filteredVideos.isNotEmpty()) {
                    TvActionButton(
                        text = "Aleatorio",
                        icon = Icons.Rounded.Shuffle,
                        accent = true,
                        onClick = { onPlayShuffled(filteredVideos) }
                    )
                }
                if (selectedFolder == null) {
                    TvActionButton(
                        text = if (groupByFolders) "Videos" else "Carpetas",
                        icon = if (groupByFolders) Icons.Rounded.Movie else Icons.Rounded.Folder,
                        selected = groupByFolders,
                        onClick = { groupByFolders = !groupByFolders }
                    )
                }
                TvActionButton(
                    text = sortOrder.label,
                    icon = Icons.AutoMirrored.Rounded.Sort,
                    onClick = {
                        val all = VideoSortOrder.entries
                        val next = all[(all.indexOf(sortOrder) + 1) % all.size]
                        onSortChange(next)
                    }
                )
                TvActionButton(
                    text = "Buscar",
                    icon = Icons.Rounded.Search,
                    selected = showSearchField || searchQuery.isNotBlank(),
                    onClick = { showSearchField = !showSearchField }
                )
                TvActionButton(
                    text = "Actualizar",
                    icon = Icons.Rounded.Refresh,
                    onClick = onRefresh
                )
            }
        }

        // Disney+ Cinema Hero Banner + Brand Hub Tiles (on main library view)
        if (selectedFolder == null && !showSearchField && searchQuery.isBlank()) {
            Spacer(Modifier.height(14.dp))
            DisneyHeroBanner(
                featuredVideo = filteredVideos.firstOrNull(),
                totalVideos = videos.size,
                totalFolders = folders.size,
                thumbnailCache = thumbnailCache,
                onPlayFeatured = { v -> onPlayVideo(v, filteredVideos) },
                onPlayShuffled = { if (filteredVideos.isNotEmpty()) onPlayShuffled(filteredVideos) },
                onOpenNetwork = onOpenNetworkTab
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DisneyHubTile(
                    title = "Películas",
                    subtitle = "${videos.size} videos",
                    icon = Icons.Rounded.Movie,
                    selected = !groupByFolders,
                    onClick = { groupByFolders = false },
                    modifier = Modifier.weight(1f)
                )
                DisneyHubTile(
                    title = "Carpetas",
                    subtitle = "${folders.size} colecciones",
                    icon = Icons.Rounded.Folder,
                    selected = groupByFolders,
                    onClick = { groupByFolders = true },
                    modifier = Modifier.weight(1f)
                )
                DisneyHubTile(
                    title = "Aleatorio",
                    subtitle = "Mezcla instantánea",
                    icon = Icons.Rounded.Shuffle,
                    onClick = { if (filteredVideos.isNotEmpty()) onPlayShuffled(filteredVideos) },
                    modifier = Modifier.weight(1f)
                )
                DisneyHubTile(
                    title = "Red & DLNA",
                    subtitle = "SMB · UPnP · Streams",
                    icon = Icons.Rounded.Public,
                    onClick = onOpenNetworkTab,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // View Mode Selector Bar: Vistas previas | Iconos | Lista
        if (!groupByFolders || selectedFolder != null) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Vista:",
                        style = MaterialTheme.typography.labelLarge,
                        color = CromaColors.TextSecondary
                    )
                    TvActionButton(
                        text = "Vistas previas",
                        icon = Icons.Rounded.GridView,
                        selected = viewMode == VideoViewMode.PREVIEWS,
                        onClick = { onViewModeChange(VideoViewMode.PREVIEWS) }
                    )
                    TvActionButton(
                        text = "Iconos",
                        icon = Icons.Rounded.Apps,
                        selected = viewMode == VideoViewMode.ICONS,
                        onClick = { onViewModeChange(VideoViewMode.ICONS) }
                    )
                    TvActionButton(
                        text = "Lista",
                        icon = Icons.AutoMirrored.Rounded.ViewList,
                        selected = viewMode == VideoViewMode.LIST,
                        onClick = { onViewModeChange(VideoViewMode.LIST) }
                    )
                }

                Text(
                    text = "MKV · MP4 · AVI · TS · HEVC · AV1 · AC3 · DTS",
                    style = MaterialTheme.typography.labelMedium,
                    color = CromaColors.TextMuted
                )
            }
        }

        if (showSearchField) {
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Filtrar videos por nombre o carpeta...", color = CromaColors.TextMuted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(0.55f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CromaColors.Cyan,
                    unfocusedBorderColor = CromaColors.Divider,
                    focusedTextColor = CromaColors.TextPrimary,
                    unfocusedTextColor = CromaColors.TextPrimary
                )
            )
        }

        if (!hasStoragePermission) {
            Spacer(Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ColorBannerBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CromaColors.Cyan.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = CromaColors.Cyan,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "Permiso de almacenamiento requerido",
                                style = MaterialTheme.typography.titleMedium,
                                color = CromaColors.TextPrimary
                            )
                            Text(
                                text = "Concede acceso a videos locales y memorias USB para indexar tu biblioteca.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CromaColors.TextSecondary
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    TvActionButton(
                        text = "Conceder permiso",
                        accent = true,
                        onClick = onRequestPermission
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (isLoading && videos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = CromaColors.Cyan)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Escaneando videos locales y unidades USB...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = CromaColors.TextSecondary
                    )
                }
            }
        } else if (selectedFolder == null && groupByFolders) {
            if (folders.isEmpty()) {
                EmptyLibraryState(onOpenNetworkTab = onOpenNetworkTab, onRefresh = onRefresh)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 240.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    items(folders.size, key = { folders[it].path }) { index ->
                        val folder = folders[index]
                        FolderCard(
                            folder = folder,
                            onClick = { selectedFolder = folder }
                        )
                    }
                }
            }
        } else if (filteredVideos.isEmpty()) {
            EmptyLibraryState(onOpenNetworkTab = onOpenNetworkTab, onRefresh = onRefresh)
        } else {
            when (viewMode) {
                VideoViewMode.PREVIEWS -> {
                    val rows = remember(filteredVideos) { filteredVideos.chunked(3) }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        contentPadding = PaddingValues(bottom = 32.dp)
                    ) {
                        items(
                            count = rows.size,
                            key = { idx -> "prev_${rows[idx].first().id}" }
                        ) { rowIdx ->
                            val rowItems = rows[rowIdx]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                rowItems.forEach { video ->
                                    VideoCard(
                                        video = video,
                                        thumbnailCache = thumbnailCache,
                                        progress = null,
                                        onClick = { onPlayVideo(video, filteredVideos) },
                                        modifier = Modifier.weight(1f),
                                        width = 280.dp
                                    )
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                VideoViewMode.ICONS -> {
                    val rows = remember(filteredVideos) { filteredVideos.chunked(5) }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 32.dp)
                    ) {
                        items(
                            count = rows.size,
                            key = { idx -> "ico_${rows[idx].first().id}" }
                        ) { rowIdx ->
                            val rowItems = rows[rowIdx]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                rowItems.forEach { video ->
                                    VideoIconTile(
                                        video = video,
                                        onClick = { onPlayVideo(video, filteredVideos) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(5 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                VideoViewMode.LIST -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 32.dp)
                    ) {
                        items(filteredVideos, key = { "lst_${it.id}" }) { video ->
                            VideoListRow(
                                video = video,
                                thumbnailCache = thumbnailCache,
                                onClick = { onPlayVideo(video, filteredVideos) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private val ColorBannerBg = androidx.compose.ui.graphics.Color(0xFF162038)

@Composable
private fun DisneyHeroBanner(
    featuredVideo: VideoItem?,
    totalVideos: Int,
    totalFolders: Int,
    thumbnailCache: VideoThumbnailCache,
    onPlayFeatured: (VideoItem) -> Unit,
    onPlayShuffled: () -> Unit,
    onOpenNetwork: () -> Unit
) {
    var heroBitmap by remember(featuredVideo?.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(featuredVideo?.uri) {
        heroBitmap = featuredVideo?.let { thumbnailCache.getThumbnail(it) }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CromaColors.DisneyHubTileGradient)
            .border(1.dp, Color(0x36FFFFFF), RoundedCornerShape(14.dp))
    ) {
        val bmp = heroBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = featuredVideo?.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CromaColors.HeroLeftScrim)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CromaColors.SubtleChromaticSurface)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallBadge(text = "CROMA+", highlight = true)
                SmallBadge(text = "4K · HDR · LibVLC")
                featuredVideo?.resolutionBadge?.let { SmallBadge(text = it) }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = featuredVideo?.title ?: "Tu Cine en Casa para Android TV",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (featuredVideo != null) {
                        "${featuredVideo.folderName} · ${FormatUtils.formatTime(featuredVideo.durationMs)} · ${featuredVideo.extensionBadge}"
                    } else {
                        "$totalVideos videos · $totalFolders carpetas · Compatible con MKV, HEVC, AV1, SMB, DLNA y subtítulos"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = CromaColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (featuredVideo != null) {
                    TvActionButton(
                        text = "REPRODUCIR",
                        icon = Icons.Rounded.PlayArrow,
                        accent = true,
                        onClick = { onPlayFeatured(featuredVideo) }
                    )
                    TvActionButton(
                        text = "ALEATORIO",
                        icon = Icons.Rounded.Shuffle,
                        onClick = onPlayShuffled
                    )
                } else {
                    TvActionButton(
                        text = "EXPLORAR RED Y STREAMS",
                        icon = Icons.Rounded.Public,
                        accent = true,
                        onClick = onOpenNetwork
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderCard(
    folder: VideoFolder,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (isFocused) {
                    Modifier.border(3.dp, CromaColors.FocusBorder, RoundedCornerShape(10.dp))
                } else {
                    Modifier.border(1.dp, CromaColors.Divider, RoundedCornerShape(10.dp))
                }
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusable(interactionSource = interactionSource),
        color = if (isFocused) CromaColors.SurfaceFocused else CromaColors.Surface,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CromaColors.SubtleChromaticSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = CromaColors.Cyan,
                    modifier = Modifier.size(28.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = CromaColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${folder.count} videos · ${FormatUtils.formatTime(folder.totalDurationMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CromaColors.TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(
    onOpenNetworkTab: () -> Unit,
    onRefresh: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CromaColors.Surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CromaColors.Divider, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = CromaColors.Cyan,
                modifier = Modifier.size(52.dp)
            )
            Text(
                text = "No se encontraron videos locales",
                style = MaterialTheme.typography.headlineSmall,
                color = CromaColors.TextPrimary
            )
            Text(
                text = "Conecta una memoria USB, copia archivos a Movies/Downloads o reproduce un flujo de red (SMB, DLNA, HLS, RTSP).",
                style = MaterialTheme.typography.bodyLarge,
                color = CromaColors.TextSecondary
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvActionButton(
                    text = "Ir a Red y Streams",
                    icon = Icons.Rounded.Link,
                    accent = true,
                    onClick = onOpenNetworkTab
                )
                TvActionButton(
                    text = "Volver a escanear",
                    icon = Icons.Rounded.Refresh,
                    onClick = onRefresh
                )
            }
        }
    }
}
