package com.croma.tv.ui.playlists

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.croma.tv.model.VideoItem
import com.croma.tv.model.VideoPlaylist
import com.croma.tv.ui.components.SectionHeader
import com.croma.tv.ui.components.TvActionButton
import com.croma.tv.ui.components.TvFocusableRow
import com.croma.tv.ui.components.TvIconButton
import com.croma.tv.ui.theme.CromaColors

@Composable
fun PlaylistsScreen(
    playlists: List<VideoPlaylist>,
    allLocalVideos: List<VideoItem>,
    onCreatePlaylist: (String, List<VideoItem>) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onPlayPlaylist: (VideoPlaylist) -> Unit,
    onPlayPlaylistShuffled: (VideoPlaylist) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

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
            SectionHeader(
                title = "Listas de Reproducción",
                subtitle = "Organiza y reproduce tus listas personalizadas de video"
            )
            TvActionButton(
                text = "Nueva lista",
                icon = Icons.Rounded.Add,
                accent = true,
                onClick = { showCreateDialog = true }
            )
        }

        Spacer(Modifier.height(18.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "pl_header") {
                Text(
                    text = "Tus listas (${playlists.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = CromaColors.Cyan
                )
            }
            if (playlists.isEmpty()) {
                item(key = "pl_empty") {
                    Text(
                        text = "Aún no has creado listas. Pulsa 'Nueva lista' para agrupar películas, capítulos o streams.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CromaColors.TextSecondary
                    )
                }
            } else {
                items(playlists, key = { it.id }) { playlist ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TvFocusableRow(
                            title = playlist.name,
                            subtitle = "${playlist.items.size} videos",
                            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            trailingText = "Reproducir",
                            onClick = {
                                if (playlist.items.isNotEmpty()) onPlayPlaylist(playlist)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TvIconButton(
                            icon = Icons.Rounded.Shuffle,
                            contentDescription = "Reproducir lista aleatoria",
                            onClick = {
                                if (playlist.items.isNotEmpty()) onPlayPlaylistShuffled(playlist)
                            }
                        )
                        TvIconButton(
                            icon = Icons.Rounded.Delete,
                            contentDescription = "Eliminar lista",
                            onClick = { onDeletePlaylist(playlist.id) }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            availableVideos = allLocalVideos,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, selected ->
                showCreateDialog = false
                onCreatePlaylist(name, selected)
            }
        )
    }
}

@Composable
private fun CreatePlaylistDialog(
    availableVideos: List<VideoItem>,
    onDismiss: () -> Unit,
    onCreate: (String, List<VideoItem>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedUris by remember { mutableStateOf(setOf<String>()) }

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
                    text = "Crear lista de reproducción",
                    style = MaterialTheme.typography.headlineSmall,
                    color = CromaColors.TextPrimary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre de la lista (ej. Películas 4K)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CromaColors.Cyan,
                        unfocusedBorderColor = CromaColors.Divider,
                        focusedTextColor = CromaColors.TextPrimary,
                        unfocusedTextColor = CromaColors.TextPrimary
                    )
                )

                if (availableVideos.isNotEmpty()) {
                    Text(
                        text = "Selecciona videos (${selectedUris.size} elegidos)",
                        style = MaterialTheme.typography.labelLarge,
                        color = CromaColors.Cyan
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableVideos.take(40), key = { it.uri }) { video ->
                            val isSelected = video.uri in selectedUris
                            TvFocusableRow(
                                title = video.title,
                                subtitle = video.folderName,
                                icon = Icons.Rounded.Movie,
                                trailingText = if (isSelected) "Incluido" else "Añadir",
                                selected = isSelected,
                                onClick = {
                                    selectedUris = if (isSelected) {
                                        selectedUris - video.uri
                                    } else {
                                        selectedUris + video.uri
                                    }
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TvActionButton(text = "Cancelar", onClick = onDismiss)
                    Spacer(Modifier.width(12.dp))
                    TvActionButton(
                        text = "Crear",
                        icon = Icons.Rounded.PlayArrow,
                        accent = true,
                        onClick = {
                            if (name.isNotBlank()) {
                                val chosen = availableVideos.filter { it.uri in selectedUris }
                                onCreate(name.trim(), chosen)
                            }
                        }
                    )
                }
            }
        }
    }
}
