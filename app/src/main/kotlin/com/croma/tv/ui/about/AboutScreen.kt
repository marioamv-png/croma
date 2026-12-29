package com.croma.tv.ui.about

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.croma.tv.ui.components.CromaLogoMark
import com.croma.tv.ui.components.SectionHeader
import com.croma.tv.ui.components.SmallBadge
import com.croma.tv.ui.components.TvFocusableRow
import com.croma.tv.ui.theme.CromaColors

@Composable
fun AboutScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 22.dp)
    ) {
        SectionHeader(
            title = "Acerca de Croma",
            subtitle = "Información de la aplicación, autoría y controles para Android TV"
        )

        Spacer(Modifier.height(20.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "hero_card") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CromaColors.Surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, CromaColors.ChromaticGradient, RoundedCornerShape(22.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CromaColors.SubtleChromaticSurface)
                            .padding(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(CromaColors.BackgroundElevated)
                                .border(1.dp, CromaColors.Divider, RoundedCornerShape(20.dp))
                                .padding(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CromaLogoMark(size = 68.dp)
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "CROMA",
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 4.sp
                                    ),
                                    color = CromaColors.TextPrimary
                                )
                                SmallBadge(text = "Versión 1.2.1", highlight = true)
                            }
                            Text(
                                text = "Reproductor de Video Avanzado para Android TV",
                                style = MaterialTheme.typography.titleMedium,
                                color = CromaColors.Cyan
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Creado por Mario Muñoz",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CromaColors.TextPrimary
                            )
                        }
                    }
                }
            }

            item(key = "credits_author") {
                TvFocusableRow(
                    title = "Autor",
                    subtitle = "Desarrollado y diseñado para Android TV",
                    icon = Icons.Rounded.Person,
                    trailingText = "Mario Muñoz",
                    selected = true,
                    onClick = {}
                )
            }

            item(key = "credits_version") {
                TvFocusableRow(
                    title = "Versión de la aplicación",
                    subtitle = "Compilación estable para Android TV (arm64-v8a · armeabi-v7a · x86_64)",
                    icon = Icons.Rounded.Info,
                    trailingText = "Versión 1.2.1",
                    onClick = {}
                )
            }

            item(key = "credits_engine") {
                TvFocusableRow(
                    title = "Motor multimedia",
                    subtitle = "Soporte nativo MKV, MP4, AVI, TS, WebM, HEVC, AV1, AC3, DTS, ASS/SRT, SMB, DLNA, HLS y RTSP",
                    icon = Icons.Rounded.HighQuality,
                    trailingText = "VideoLAN LibVLC 3.7",
                    onClick = {}
                )
            }

            item(key = "credits_controls") {
                TvFocusableRow(
                    title = "Atajos del control remoto",
                    subtitle = "◀ / ▶ en video o en la línea de tiempo: adelantar/retroceder · Mantén pulsado para acelerar · OK: pausar/reproducir · ▲ / ▼: navegar controles",
                    icon = Icons.Rounded.Gamepad,
                    trailingText = "D-Pad TV",
                    onClick = {}
                )
            }

            item(key = "credits_stack") {
                TvFocusableRow(
                    title = "Tecnología",
                    subtitle = "Kotlin · Jetpack Compose para Android TV · DataStore · MediaSession",
                    icon = Icons.Rounded.Code,
                    trailingText = "Android TV",
                    onClick = {}
                )
            }
        }
    }
}
