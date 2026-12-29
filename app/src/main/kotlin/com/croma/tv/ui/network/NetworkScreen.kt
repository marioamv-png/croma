package com.croma.tv.ui.network

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Subtitles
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.croma.tv.data.VideoThumbnailCache
import com.croma.tv.model.BrowserEntry
import com.croma.tv.model.BrowserEntryType
import com.croma.tv.model.NetworkProtocol
import com.croma.tv.model.NetworkServer
import com.croma.tv.model.NetworkViewMode
import com.croma.tv.ui.components.SectionHeader
import com.croma.tv.ui.components.SmallBadge
import com.croma.tv.ui.components.TvActionButton
import com.croma.tv.ui.components.TvFocusableRow
import com.croma.tv.ui.components.TvIconButton
import com.croma.tv.ui.theme.CromaColors
import java.util.UUID

data class BuiltInDemoStream(
    val title: String,
    val subtitle: String,
    val uri: String
)

private val BUILT_IN_DEMO_STREAMS = listOf(
    BuiltInDemoStream(
        title = "Big Buck Bunny (1080p MP4)",
        subtitle = "Blender Foundation · Stream HTTP de prueba",
        uri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
    ),
    BuiltInDemoStream(
        title = "Tears of Steel (HLS Adaptativo)",
        subtitle = "Blender Foundation · Stream HLS (.m3u8)",
        uri = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8"
    ),
    BuiltInDemoStream(
        title = "Sintel (Blender Open Movie)",
        subtitle = "Stream HTTP directo para pruebas de video",
        uri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"
    )
)

@Composable
fun NetworkScreen(
    lanDevices: List<BrowserEntry>,
    isScanningLan: Boolean,
    savedServers: List<NetworkServer>,
    remoteBrowserUri: String?,
    remoteEntries: List<BrowserEntry>,
    remoteLoading: Boolean,
    remoteError: String?,
    networkViewMode: NetworkViewMode,
    thumbnailCache: VideoThumbnailCache,
    onNetworkViewModeChange: (NetworkViewMode) -> Unit,
    onScanLan: () -> Unit,
    onBrowseRemote: (String) -> Unit,
    onNavigateRemoteBack: () -> Unit,
    onPlayRemoteEntry: (BrowserEntry) -> Unit,
    onPlayRemoteFolderShuffled: () -> Unit,
    onPlayStreamUrl: (String, String) -> Unit,
    onSaveServer: (NetworkServer) -> Unit,
    onDeleteServer: (String) -> Unit
) {
    var showOpenStreamDialog by remember { mutableStateOf(false) }
    var showAddServerDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 22.dp)
    ) {
        if (remoteBrowserUri != null) {
            val hasRemoteVideos = remoteEntries.any { it.type == BrowserEntryType.VIDEO }

            // Remote Network Directory Browser (SMB / FTP / SFTP / NFS / UPnP)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    TvActionButton(
                        text = "Atrás",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        onClick = onNavigateRemoteBack
                    )
                    SectionHeader(
                        title = "Explorador de Red",
                        subtitle = remoteBrowserUri
                    )
                }

                Spacer(Modifier.width(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasRemoteVideos) {
                        TvActionButton(
                            text = "Aleatorio",
                            icon = Icons.Rounded.Shuffle,
                            accent = true,
                            onClick = onPlayRemoteFolderShuffled
                        )
                    }
                    TvActionButton(
                        text = "Lista",
                        icon = Icons.AutoMirrored.Rounded.ViewList,
                        selected = networkViewMode == NetworkViewMode.LIST,
                        onClick = { onNetworkViewModeChange(NetworkViewMode.LIST) }
                    )
                    TvActionButton(
                        text = "Iconos con vista previa",
                        icon = Icons.Rounded.GridView,
                        selected = networkViewMode == NetworkViewMode.ICONS_PREVIEW,
                        onClick = { onNetworkViewModeChange(NetworkViewMode.ICONS_PREVIEW) }
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            when {
                remoteLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = CromaColors.Cyan)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Conectando mediante LibVLC...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = CromaColors.TextSecondary
                            )
                        }
                    }
                }
                remoteError != null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No se pudo explorar la ruta: $remoteError",
                            style = MaterialTheme.typography.bodyLarge,
                            color = CromaColors.Danger
                        )
                    }
                }
                remoteEntries.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No se encontraron archivos o carpetas en este recurso compartido.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = CromaColors.TextSecondary
                        )
                    }
                }
                else -> {
                    when (networkViewMode) {
                        NetworkViewMode.LIST -> {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 28.dp)
                            ) {
                                items(remoteEntries, key = { it.id }) { entry ->
                                    NetworkEntryListRow(
                                        entry = entry,
                                        thumbnailCache = thumbnailCache,
                                        onClick = {
                                            if (entry.type == BrowserEntryType.DIRECTORY) {
                                                onBrowseRemote(entry.pathOrUri)
                                            } else if (entry.type == BrowserEntryType.VIDEO) {
                                                onPlayRemoteEntry(entry)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        NetworkViewMode.ICONS_PREVIEW -> {
                            val rows = remember(remoteEntries) { remoteEntries.chunked(4) }
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                contentPadding = PaddingValues(bottom = 28.dp)
                            ) {
                                items(
                                    count = rows.size,
                                    key = { idx -> "net_row_${rows[idx].first().id}" }
                                ) { rowIdx ->
                                    val rowItems = rows[rowIdx]
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        rowItems.forEach { entry ->
                                            NetworkEntryPreviewCard(
                                                entry = entry,
                                                thumbnailCache = thumbnailCache,
                                                onClick = {
                                                    if (entry.type == BrowserEntryType.DIRECTORY) {
                                                        onBrowseRemote(entry.pathOrUri)
                                                    } else if (entry.type == BrowserEntryType.VIDEO) {
                                                        onPlayRemoteEntry(entry)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(4 - rowItems.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Network Hub Overview
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionHeader(
                    title = "Red y Flujos (Streams)",
                    subtitle = "SMB/Samba, UPnP/DLNA, FTP, SFTP, NFS, HTTP, HLS (.m3u8), DASH y RTSP"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionButton(
                        text = "Abrir URL / Stream",
                        icon = Icons.Rounded.Link,
                        accent = true,
                        onClick = { showOpenStreamDialog = true }
                    )
                    TvActionButton(
                        text = "Añadir servidor",
                        icon = Icons.Rounded.Add,
                        onClick = { showAddServerDialog = true }
                    )
                    TvActionButton(
                        text = if (isScanningLan) "Escaneando..." else "Buscar red LAN",
                        icon = Icons.Rounded.Radar,
                        selected = isScanningLan,
                        onClick = onScanLan
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Quick View Selector for Network Explorer & Streams
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Vista de red:",
                    style = MaterialTheme.typography.labelLarge,
                    color = CromaColors.TextSecondary
                )
                TvActionButton(
                    text = "Lista",
                    icon = Icons.AutoMirrored.Rounded.ViewList,
                    selected = networkViewMode == NetworkViewMode.LIST,
                    onClick = { onNetworkViewModeChange(NetworkViewMode.LIST) }
                )
                TvActionButton(
                    text = "Iconos con vista previa",
                    icon = Icons.Rounded.GridView,
                    selected = networkViewMode == NetworkViewMode.ICONS_PREVIEW,
                    onClick = { onNetworkViewModeChange(NetworkViewMode.ICONS_PREVIEW) }
                )
            }

            Spacer(Modifier.height(16.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // Saved Network Servers
                item(key = "sec_servers") {
                    Text(
                        text = "Servidores guardados (SMB · FTP · SFTP · NFS)",
                        style = MaterialTheme.typography.titleMedium,
                        color = CromaColors.Cyan
                    )
                }
                if (savedServers.isEmpty()) {
                    item(key = "empty_servers") {
                        Text(
                            text = "No tienes servidores guardados. Pulsa 'Añadir servidor' para conectar a tu PC, NAS o servidor FTP.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CromaColors.TextSecondary
                        )
                    }
                } else {
                    items(savedServers, key = { it.id }) { server ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TvFocusableRow(
                                title = server.name,
                                subtitle = "${server.protocol.displayName} · ${server.host}:${server.port}/${server.sharePath}",
                                icon = Icons.Rounded.Dns,
                                trailingText = "Explorar",
                                onClick = { onBrowseRemote(server.buildUri()) },
                                modifier = Modifier.weight(1f)
                            )
                            TvIconButton(
                                icon = Icons.Rounded.Delete,
                                contentDescription = "Eliminar servidor",
                                onClick = { onDeleteServer(server.id) }
                            )
                        }
                    }
                }

                // Auto-Discovered LAN Devices
                item(key = "sec_lan") {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Red local detectada (UPnP / DLNA / mDNS / SMB)",
                        style = MaterialTheme.typography.titleMedium,
                        color = CromaColors.Cyan
                    )
                }
                if (lanDevices.isEmpty()) {
                    item(key = "empty_lan") {
                        Text(
                            text = if (isScanningLan) {
                                "Buscando servidores multimedia DLNA y carpetas compartidas en tu red Wi-Fi/Ethernet..."
                            } else {
                                "Pulsa 'Buscar red LAN' para detectar servidores UPnP/DLNA y equipos Windows/NAS en la red."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = CromaColors.TextSecondary
                        )
                    }
                } else {
                    items(lanDevices, key = { it.id }) { device ->
                        TvFocusableRow(
                            title = device.name,
                            subtitle = device.subtitleHint ?: device.pathOrUri,
                            icon = Icons.Rounded.Dns,
                            trailingText = "Explorar",
                            onClick = { onBrowseRemote(device.pathOrUri) }
                        )
                    }
                }

                // Built-in Demo Streams (also follows Lista / Iconos con vista previa mode)
                item(key = "sec_demo") {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Streams de prueba integrados (listos para probar Croma)",
                        style = MaterialTheme.typography.titleMedium,
                        color = CromaColors.Cyan
                    )
                }

                val demoEntries = BUILT_IN_DEMO_STREAMS.map { demo ->
                    BrowserEntry(
                        id = "demo_${demo.uri.hashCode()}",
                        name = demo.title,
                        pathOrUri = demo.uri,
                        type = BrowserEntryType.VIDEO,
                        subtitleHint = demo.subtitle
                    )
                }

                if (networkViewMode == NetworkViewMode.ICONS_PREVIEW) {
                    item(key = "demo_grid") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            demoEntries.forEach { entry ->
                                NetworkEntryPreviewCard(
                                    entry = entry,
                                    thumbnailCache = thumbnailCache,
                                    onClick = { onPlayStreamUrl(entry.pathOrUri, entry.name) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                } else {
                    items(demoEntries, key = { it.id }) { entry ->
                        NetworkEntryListRow(
                            entry = entry,
                            thumbnailCache = thumbnailCache,
                            onClick = { onPlayStreamUrl(entry.pathOrUri, entry.name) }
                        )
                    }
                }
            }
        }
    }

    if (showOpenStreamDialog) {
        OpenStreamDialog(
            onDismiss = { showOpenStreamDialog = false },
            onConfirm = { url, title ->
                showOpenStreamDialog = false
                onPlayStreamUrl(url, title)
            }
        )
    }

    if (showAddServerDialog) {
        AddNetworkServerDialog(
            onDismiss = { showAddServerDialog = false },
            onSave = { server ->
                showAddServerDialog = false
                onSaveServer(server)
            }
        )
    }
}

@Composable
private fun NetworkEntryListRow(
    entry: BrowserEntry,
    thumbnailCache: VideoThumbnailCache,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.015f else 1f, label = "netRowScale")

    var bitmap by remember(entry.pathOrUri, entry.artworkUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(entry.pathOrUri, entry.artworkUrl) {
        if (entry.type == BrowserEntryType.VIDEO) {
            bitmap = thumbnailCache.getRemotePreview(entry.pathOrUri, entry.artworkUrl)
        }
    }

    val entryIcon = when (entry.type) {
        BrowserEntryType.DIRECTORY -> Icons.Rounded.Folder
        BrowserEntryType.SUBTITLE -> Icons.Rounded.Subtitles
        else -> Icons.Rounded.Movie
    }
    val actionLabel = when (entry.type) {
        BrowserEntryType.DIRECTORY -> "Abrir"
        BrowserEntryType.SUBTITLE -> "Subtítulo"
        else -> "Reproducir"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (isFocused) Modifier.border(2.dp, CromaColors.ChromaticGradient, RoundedCornerShape(14.dp))
                else Modifier.border(1.dp, CromaColors.Divider, RoundedCornerShape(14.dp))
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusable(interactionSource = interactionSource),
        color = if (isFocused) CromaColors.SurfaceFocused else CromaColors.Surface,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(106.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CromaColors.CardPlaceholderGradient),
                contentAlignment = Alignment.Center
            ) {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = entry.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = entryIcon,
                        contentDescription = null,
                        tint = if (entry.type == BrowserEntryType.DIRECTORY) CromaColors.Cyan else CromaColors.Cyan.copy(alpha = 0.65f),
                        modifier = Modifier.size(28.dp)
                    )
                }
                if (isFocused && entry.type == BrowserEntryType.VIDEO) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC07090F))
                            .border(1.dp, CromaColors.Cyan, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Reproducir",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = CromaColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.subtitleHint ?: entry.pathOrUri,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CromaColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            SmallBadge(
                text = actionLabel,
                highlight = isFocused
            )
        }
    }
}

@Composable
private fun NetworkEntryPreviewCard(
    entry: BrowserEntry,
    thumbnailCache: VideoThumbnailCache,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.05f else 1f, label = "netCardScale")

    var bitmap by remember(entry.pathOrUri, entry.artworkUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(entry.pathOrUri, entry.artworkUrl) {
        if (entry.type == BrowserEntryType.VIDEO) {
            bitmap = thumbnailCache.getRemotePreview(entry.pathOrUri, entry.artworkUrl)
        }
    }

    val badgeText = when (entry.type) {
        BrowserEntryType.DIRECTORY -> "CARPETA"
        BrowserEntryType.SUBTITLE -> "SUB"
        else -> {
            val ext = entry.pathOrUri.substringBefore('?').substringAfterLast('.', "")
            if (ext.length in 2..5) ext.uppercase() else "STREAM"
        }
    }

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (isFocused) Modifier.border(2.5.dp, CromaColors.ChromaticGradient, RoundedCornerShape(16.dp))
                else Modifier.border(1.dp, CromaColors.Divider, RoundedCornerShape(16.dp))
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusable(interactionSource = interactionSource),
        color = if (isFocused) CromaColors.SurfaceFocused else CromaColors.Surface,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(CromaColors.CardPlaceholderGradient)
            ) {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = entry.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (entry.type == BrowserEntryType.DIRECTORY) CromaColors.SubtleChromaticSurface
                                else CromaColors.CardPlaceholderGradient
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (entry.type) {
                                BrowserEntryType.DIRECTORY -> Icons.Rounded.Folder
                                BrowserEntryType.SUBTITLE -> Icons.Rounded.Subtitles
                                else -> Icons.Rounded.Movie
                            },
                            contentDescription = null,
                            tint = if (isFocused) Color.White else CromaColors.Cyan.copy(alpha = 0.7f),
                            modifier = Modifier.size(46.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .align(Alignment.BottomCenter)
                        .background(CromaColors.CardBottomScrim)
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    SmallBadge(
                        text = badgeText,
                        highlight = entry.type == BrowserEntryType.DIRECTORY || isFocused
                    )
                }

                if (isFocused && entry.type == BrowserEntryType.VIDEO) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC07090F))
                            .border(1.5.dp, CromaColors.Cyan, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Reproducir",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = CromaColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = entry.subtitleHint ?: if (entry.type == BrowserEntryType.DIRECTORY) "Carpeta de red" else "Video de red",
                    style = MaterialTheme.typography.labelMedium,
                    color = CromaColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun OpenStreamDialog(
    onDismiss: () -> Unit,
    onConfirm: (url: String, title: String) -> Unit
) {
    var url by remember { mutableStateOf("https://") }
    var title by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CromaColors.BackgroundElevated,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, CromaColors.ChromaticGradient, RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Abrir flujo de red (Stream)",
                    style = MaterialTheme.typography.headlineSmall,
                    color = CromaColors.TextPrimary
                )
                Text(
                    text = "Introduce una URL HTTP, HTTPS, HLS (.m3u8), DASH (.mpd), RTSP, RTMP o SMB.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CromaColors.TextSecondary
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL del video o stream") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nombre opcional") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TvActionButton(text = "Cancelar", onClick = onDismiss)
                    Spacer(Modifier.width(12.dp))
                    TvActionButton(
                        text = "Reproducir",
                        icon = Icons.Rounded.PlayArrow,
                        accent = true,
                        onClick = {
                            if (url.isNotBlank() && url.trim() != "https://") {
                                onConfirm(url.trim(), title.trim())
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddNetworkServerDialog(
    onDismiss: () -> Unit,
    onSave: (NetworkServer) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var protocol by remember { mutableStateOf(NetworkProtocol.SMB) }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf(NetworkProtocol.SMB.defaultPort.toString()) }
    var sharePath by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CromaColors.BackgroundElevated,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, CromaColors.ChromaticGradient, RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Añadir servidor de red",
                    style = MaterialTheme.typography.headlineSmall,
                    color = CromaColors.TextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        NetworkProtocol.SMB,
                        NetworkProtocol.FTP,
                        NetworkProtocol.SFTP,
                        NetworkProtocol.NFS
                    ).forEach { proto ->
                        TvActionButton(
                            text = proto.scheme.uppercase(),
                            selected = protocol == proto,
                            onClick = {
                                protocol = proto
                                port = proto.defaultPort.toString()
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre (ej. NAS Casa)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("IP o Host (ej. 192.168.1.10)") },
                        singleLine = true,
                        modifier = Modifier.weight(2f),
                        colors = dialogFieldColors()
                    )
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it.filter(Char::isDigit) },
                        label = { Text("Puerto") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = dialogFieldColors()
                    )
                }
                OutlinedTextField(
                    value = sharePath,
                    onValueChange = { sharePath = it },
                    label = { Text("Carpeta compartida (opcional, ej. Peliculas)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Usuario (opcional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = dialogFieldColors()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Contraseña") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.weight(1f),
                        colors = dialogFieldColors()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TvActionButton(text = "Cancelar", onClick = onDismiss)
                    Spacer(Modifier.width(12.dp))
                    TvActionButton(
                        text = "Guardar",
                        accent = true,
                        onClick = {
                            if (host.isNotBlank()) {
                                onSave(
                                    NetworkServer(
                                        id = UUID.randomUUID().toString(),
                                        name = name.ifBlank { "${protocol.scheme.uppercase()} $host" },
                                        protocol = protocol,
                                        host = host.trim(),
                                        port = port.toIntOrNull() ?: protocol.defaultPort,
                                        sharePath = sharePath.trim(),
                                        username = username.trim(),
                                        password = password
                                    )
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun dialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CromaColors.Cyan,
    unfocusedBorderColor = CromaColors.Divider,
    focusedLabelColor = CromaColors.Cyan,
    unfocusedLabelColor = CromaColors.TextSecondary,
    focusedTextColor = CromaColors.TextPrimary,
    unfocusedTextColor = CromaColors.TextPrimary
)
