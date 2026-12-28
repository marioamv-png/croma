package com.croma.tv.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.croma.tv.model.AspectMode
import com.croma.tv.model.CromaSettings
import com.croma.tv.model.DeinterlaceMode
import com.croma.tv.model.HwDecodingMode
import com.croma.tv.model.ResumeBehavior
import com.croma.tv.model.SubtitleColor
import com.croma.tv.model.SubtitleSize
import com.croma.tv.ui.components.SectionHeader
import com.croma.tv.ui.components.TvFocusableRow
import com.croma.tv.ui.theme.CromaColors

private val SEEK_STEPS = listOf(5, 10, 15, 30)
private val CACHE_PRESETS = listOf(300, 1000, 1500, 3000, 5000)
private val SUBTITLE_ENCODINGS = listOf("UTF-8", "Windows-1252", "ISO-8859-1", "ISO-8859-15")

@Composable
fun SettingsScreen(
    settings: CromaSettings,
    onUpdateSettings: ((CromaSettings) -> CromaSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 22.dp)
    ) {
        SectionHeader(
            title = "Ajustes de Croma",
            subtitle = "Configuración avanzada del motor LibVLC, video, subtítulos y red para Android TV"
        )

        Spacer(Modifier.height(18.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "sec_video") {
                Text("Video y Decodificación", style = MaterialTheme.typography.titleMedium, color = CromaColors.Cyan)
            }

            item(key = "hw_decode") {
                TvFocusableRow(
                    title = "Aceleración por hardware (MediaCodec)",
                    subtitle = settings.hwDecodingMode.description,
                    icon = Icons.Rounded.Memory,
                    trailingText = settings.hwDecodingMode.label,
                    onClick = {
                        val list = HwDecodingMode.entries
                        val next = list[(list.indexOf(settings.hwDecodingMode) + 1) % list.size]
                        onUpdateSettings { it.copy(hwDecodingMode = next) }
                    }
                )
            }

            item(key = "ndk_codec") {
                TvFocusableRow(
                    title = "Priorizar decodificador NDK (Zero-Copy 4K/HEVC/AV1)",
                    subtitle = "Reduce latencia y uso de memoria usando MediaCodec NDK nativo antes de software",
                    icon = Icons.Rounded.Memory,
                    trailingText = if (settings.preferNdkMediaCodec) "Activado" else "Desactivado",
                    selected = settings.preferNdkMediaCodec,
                    onClick = {
                        onUpdateSettings { it.copy(preferNdkMediaCodec = !it.preferNdkMediaCodec) }
                    }
                )
            }

            item(key = "drop_late") {
                TvFocusableRow(
                    title = "Modo alto rendimiento (saltar fotogramas tardíos)",
                    subtitle = "Evita desincronización de audio en videos 4K o de alto bitrate en TV Box",
                    icon = Icons.Rounded.Tune,
                    trailingText = if (settings.dropLateFrames) "Activado" else "Desactivado",
                    selected = settings.dropLateFrames,
                    onClick = {
                        onUpdateSettings { it.copy(dropLateFrames = !it.dropLateFrames) }
                    }
                )
            }

            item(key = "deinterlace") {
                TvFocusableRow(
                    title = "Desentrelazado (Deinterlacing)",
                    subtitle = "Elimina líneas de entrelazado en grabaciones de TV / DVD (Yadif)",
                    icon = Icons.Rounded.Tune,
                    trailingText = settings.deinterlaceMode.label,
                    onClick = {
                        val list = DeinterlaceMode.entries
                        val next = list[(list.indexOf(settings.deinterlaceMode) + 1) % list.size]
                        onUpdateSettings { it.copy(deinterlaceMode = next) }
                    }
                )
            }

            item(key = "default_aspect") {
                TvFocusableRow(
                    title = "Relación de aspecto predeterminada",
                    subtitle = "Modo inicial al abrir cualquier video",
                    icon = Icons.Rounded.AspectRatio,
                    trailingText = settings.defaultAspectMode.label,
                    onClick = {
                        val list = AspectMode.entries
                        val next = list[(list.indexOf(settings.defaultAspectMode) + 1) % list.size]
                        onUpdateSettings { it.copy(defaultAspectMode = next) }
                    }
                )
            }

            item(key = "sec_playback") {
                Spacer(Modifier.height(6.dp))
                Text("Reproducción y Control Remoto", style = MaterialTheme.typography.titleMedium, color = CromaColors.Cyan)
            }

            item(key = "seek_step") {
                TvFocusableRow(
                    title = "Salto rápido con D-pad Izquierda / Derecha",
                    subtitle = "Segundos que avanza o retrocede cada pulsación",
                    icon = Icons.Rounded.FastForward,
                    trailingText = "${settings.seekStepSeconds} seg",
                    onClick = {
                        val idx = SEEK_STEPS.indexOf(settings.seekStepSeconds).coerceAtLeast(0)
                        val next = SEEK_STEPS[(idx + 1) % SEEK_STEPS.size]
                        onUpdateSettings { it.copy(seekStepSeconds = next) }
                    }
                )
            }

            item(key = "save_history") {
                TvFocusableRow(
                    title = "Guardar historial de reproducción",
                    subtitle = "Guarda automáticamente los videos vistos, streams recientes y la posición para reanudar",
                    icon = Icons.Rounded.History,
                    trailingText = if (settings.saveHistory) "Activado" else "Desactivado",
                    selected = settings.saveHistory,
                    onClick = {
                        onUpdateSettings { it.copy(saveHistory = !it.saveHistory) }
                    }
                )
            }

            item(key = "resume_mode") {
                TvFocusableRow(
                    title = "Reanudar videos vistos parcialmente",
                    subtitle = "Comportamiento al abrir un video con progreso guardado",
                    icon = Icons.Rounded.PlayCircle,
                    trailingText = settings.resumeBehavior.label,
                    onClick = {
                        val list = ResumeBehavior.entries
                        val next = list[(list.indexOf(settings.resumeBehavior) + 1) % list.size]
                        onUpdateSettings { it.copy(resumeBehavior = next) }
                    }
                )
            }

            item(key = "auto_next") {
                TvFocusableRow(
                    title = "Reproducción automática del siguiente video",
                    subtitle = "Continúa automáticamente con el siguiente archivo de la carpeta o lista",
                    icon = Icons.Rounded.SkipNext,
                    trailingText = if (settings.autoPlayNext) "Activado" else "Desactivado",
                    selected = settings.autoPlayNext,
                    onClick = {
                        onUpdateSettings { it.copy(autoPlayNext = !it.autoPlayNext) }
                    }
                )
            }

            item(key = "sec_subs") {
                Spacer(Modifier.height(6.dp))
                Text("Subtítulos (SRT · ASS · VTT · PGS)", style = MaterialTheme.typography.titleMedium, color = CromaColors.Cyan)
            }

            item(key = "sub_autoload") {
                TvFocusableRow(
                    title = "Cargar subtítulos automáticamente",
                    subtitle = "Detecta archivos .srt/.ass/.vtt con el mismo nombre del video",
                    icon = Icons.Rounded.Subtitles,
                    trailingText = if (settings.autoLoadSubtitles) "Activado" else "Desactivado",
                    selected = settings.autoLoadSubtitles,
                    onClick = {
                        onUpdateSettings { it.copy(autoLoadSubtitles = !it.autoLoadSubtitles) }
                    }
                )
            }

            item(key = "sub_size") {
                TvFocusableRow(
                    title = "Tamaño de fuente de subtítulos",
                    subtitle = "Ajusta la legibilidad para pantallas de TV",
                    icon = Icons.Rounded.Subtitles,
                    trailingText = settings.subtitleSize.label,
                    onClick = {
                        val list = SubtitleSize.entries
                        val next = list[(list.indexOf(settings.subtitleSize) + 1) % list.size]
                        onUpdateSettings { it.copy(subtitleSize = next) }
                    }
                )
            }

            item(key = "sub_color") {
                TvFocusableRow(
                    title = "Color de texto de subtítulos",
                    subtitle = "Color renderizado por FreeType en LibVLC",
                    icon = Icons.Rounded.Subtitles,
                    trailingText = settings.subtitleColor.label,
                    onClick = {
                        val list = SubtitleColor.entries
                        val next = list[(list.indexOf(settings.subtitleColor) + 1) % list.size]
                        onUpdateSettings { it.copy(subtitleColor = next) }
                    }
                )
            }

            item(key = "sub_bg") {
                TvFocusableRow(
                    title = "Fondo semitransparente en subtítulos",
                    subtitle = "Mejora el contraste sobre escenas muy luminosas",
                    icon = Icons.Rounded.Subtitles,
                    trailingText = if (settings.subtitleBackground) "Activado" else "Desactivado",
                    selected = settings.subtitleBackground,
                    onClick = {
                        onUpdateSettings { it.copy(subtitleBackground = !it.subtitleBackground) }
                    }
                )
            }

            item(key = "sub_encoding") {
                TvFocusableRow(
                    title = "Codificación de caracteres",
                    subtitle = "Útil para acentos y ñ en archivos .srt antiguos",
                    icon = Icons.Rounded.Subtitles,
                    trailingText = settings.subtitleEncoding,
                    onClick = {
                        val idx = SUBTITLE_ENCODINGS.indexOf(settings.subtitleEncoding).coerceAtLeast(0)
                        val next = SUBTITLE_ENCODINGS[(idx + 1) % SUBTITLE_ENCODINGS.size]
                        onUpdateSettings { it.copy(subtitleEncoding = next) }
                    }
                )
            }

            item(key = "sec_network_audio") {
                Spacer(Modifier.height(6.dp))
                Text("Red y Audio HDMI", style = MaterialTheme.typography.titleMedium, color = CromaColors.Cyan)
            }

            item(key = "net_cache") {
                TvFocusableRow(
                    title = "Búfer / Caché de red",
                    subtitle = "Aumenta el caché para flujos 4K o Wi-Fi inestable",
                    icon = Icons.Rounded.NetworkCheck,
                    trailingText = "${settings.networkCachingMs} ms",
                    onClick = {
                        val idx = CACHE_PRESETS.indexOf(settings.networkCachingMs).coerceAtLeast(0)
                        val next = CACHE_PRESETS[(idx + 1) % CACHE_PRESETS.size]
                        onUpdateSettings { it.copy(networkCachingMs = next) }
                    }
                )
            }

            item(key = "passthrough") {
                TvFocusableRow(
                    title = "Passthrough de audio digital (HDMI / S/PDIF)",
                    subtitle = "Envía AC3 / EAC3 / DTS directo a tu barra de sonido o receptor AV",
                    icon = Icons.Rounded.Speaker,
                    trailingText = if (settings.audioPassthrough) "Activado" else "Desactivado",
                    selected = settings.audioPassthrough,
                    onClick = {
                        onUpdateSettings { it.copy(audioPassthrough = !it.audioPassthrough) }
                    }
                )
            }

            item(key = "reset") {
                Spacer(Modifier.height(8.dp))
                TvFocusableRow(
                    title = "Restablecer configuración predeterminada",
                    subtitle = "Vuelve todos los ajustes de Croma a sus valores originales",
                    icon = Icons.Rounded.Restore,
                    trailingText = "Restablecer",
                    onClick = {
                        onUpdateSettings { CromaSettings() }
                    }
                )
            }
        }
    }
}
