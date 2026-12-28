package com.croma.tv.ui.browser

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.croma.tv.model.BrowserEntry
import com.croma.tv.model.BrowserEntryType
import com.croma.tv.ui.components.SectionHeader
import com.croma.tv.ui.components.TvActionButton
import com.croma.tv.ui.components.TvFocusableRow
import com.croma.tv.ui.theme.CromaColors
import com.croma.tv.util.FormatUtils
import java.io.File

@Composable
fun FileBrowserScreen(
    currentPath: String?,
    entries: List<BrowserEntry>,
    favoriteFolders: List<String>,
    isLoading: Boolean,
    onOpenPath: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onPlayFile: (BrowserEntry) -> Unit,
    onPlayFolderShuffled: () -> Unit,
    onToggleFavoriteFolder: (String) -> Unit
) {
    val isCurrentFavorite = currentPath != null && currentPath in favoriteFolders
    val hasVideosInFolder = entries.any { it.type == BrowserEntryType.VIDEO }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 22.dp)
    ) {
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
                if (currentPath != null) {
                    TvActionButton(
                        text = "Atrás",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        onClick = onNavigateUp
                    )
                }
                SectionHeader(
                    title = currentPath?.let { File(it).name.ifBlank { it } } ?: "Explorador de Archivos",
                    subtitle = currentPath ?: "Almacenamiento interno, tarjetas SD y unidades USB"
                )
            }

            if (currentPath != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasVideosInFolder) {
                        TvActionButton(
                            text = "Aleatorio",
                            icon = Icons.Rounded.Shuffle,
                            accent = true,
                            onClick = onPlayFolderShuffled
                        )
                    }
                    TvActionButton(
                        text = if (isCurrentFavorite) "En favoritos" else "Fijar carpeta",
                        icon = if (isCurrentFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        selected = isCurrentFavorite,
                        onClick = { onToggleFavoriteFolder(currentPath) }
                    )
                }
            }
        }

        if (currentPath == null && favoriteFolders.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Carpetas favoritas",
                style = MaterialTheme.typography.titleMedium,
                color = CromaColors.Cyan
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(favoriteFolders, key = { it }) { favPath ->
                    TvActionButton(
                        text = File(favPath).name.ifBlank { favPath },
                        icon = Icons.Rounded.Star,
                        selected = true,
                        onClick = { onOpenPath(favPath) }
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CromaColors.Cyan)
            }
        } else if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Esta carpeta no contiene videos, subtítulos ni subcarpetas accesibles.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = CromaColors.TextSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(entries, key = { it.id }) { entry ->
                    val icon = when (entry.type) {
                        BrowserEntryType.STORAGE_ROOT -> {
                            if (entry.name.contains("externa", ignoreCase = true)) Icons.Rounded.Usb
                            else Icons.Rounded.Storage
                        }
                        BrowserEntryType.DIRECTORY -> Icons.Rounded.Folder
                        BrowserEntryType.VIDEO -> Icons.Rounded.Movie
                        BrowserEntryType.SUBTITLE -> Icons.Rounded.Subtitles
                        BrowserEntryType.NETWORK_SERVER -> Icons.Rounded.Storage
                    }
                    val subtitle = when (entry.type) {
                        BrowserEntryType.STORAGE_ROOT -> entry.subtitleHint
                        BrowserEntryType.DIRECTORY -> entry.childCount?.let { "$it elementos" } ?: "Carpeta"
                        BrowserEntryType.VIDEO -> buildString {
                            append(FormatUtils.formatFileSize(entry.sizeBytes))
                            entry.subtitleHint?.let { append(" · $it") }
                        }
                        BrowserEntryType.SUBTITLE -> "Archivo de subtítulos · ${FormatUtils.formatFileSize(entry.sizeBytes)}"
                        BrowserEntryType.NETWORK_SERVER -> entry.subtitleHint
                    }
                    val trailing = when (entry.type) {
                        BrowserEntryType.VIDEO -> "Reproducir"
                        BrowserEntryType.DIRECTORY, BrowserEntryType.STORAGE_ROOT -> "Abrir"
                        BrowserEntryType.SUBTITLE -> "Subtítulo"
                        BrowserEntryType.NETWORK_SERVER -> "Conectar"
                    }

                    TvFocusableRow(
                        title = entry.name,
                        subtitle = subtitle,
                        icon = icon,
                        trailingText = trailing,
                        onClick = {
                            when (entry.type) {
                                BrowserEntryType.STORAGE_ROOT,
                                BrowserEntryType.DIRECTORY -> onOpenPath(entry.pathOrUri)
                                BrowserEntryType.VIDEO -> onPlayFile(entry)
                                BrowserEntryType.SUBTITLE,
                                BrowserEntryType.NETWORK_SERVER -> Unit
                            }
                        }
                    )
                }
            }
        }
    }
}
