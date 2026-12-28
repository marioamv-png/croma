package com.croma.tv.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object CromaColors {
    val Background = Color(0xFF07090F)
    val BackgroundElevated = Color(0xFF0E121E)
    val Surface = Color(0xFF131828)
    val SurfaceHigh = Color(0xFF1C2338)
    val SurfaceFocused = Color(0xFF252F4B)
    val PanelBackdrop = Color(0xE80A0D17)

    val Cyan = Color(0xFF00E5FF)
    val Violet = Color(0xFF7C4DFF)
    val Magenta = Color(0xFFFF2E93)
    val Amber = Color(0xFFFFC107)
    val Emerald = Color(0xFF00E676)
    val Danger = Color(0xFFFF5252)

    val TextPrimary = Color(0xFFF5F8FF)
    val TextSecondary = Color(0xFFA2AFCB)
    val TextMuted = Color(0xFF6B7794)
    val Divider = Color(0x26FFFFFF)

    val ChromaticGradient = Brush.linearGradient(
        colors = listOf(Cyan, Violet, Magenta)
    )

    val SubtleChromaticSurface = Brush.linearGradient(
        colors = listOf(
            Color(0x2600E5FF),
            Color(0x247C4DFF),
            Color(0x1FFF2E93)
        )
    )

    val CardPlaceholderGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF131A2D), Color(0xFF1B1531))
    )

    val CardBottomScrim = Brush.verticalGradient(
        colors = listOf(Color.Transparent, Color(0xD907090F))
    )
}
