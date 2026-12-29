package com.croma.tv.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Disney+ inspired Smart TV Midnight Sapphire palette for Croma TV.
 */
object CromaColors {
    // Deep Disney+ Midnight Sapphire Canvas
    val Background = Color(0xFF0E111B)
    val BackgroundMid = Color(0xFF131724)
    val BackgroundElevated = Color(0xFF1A1F30)
    val Surface = Color(0xFF1C2234)
    val SurfaceHigh = Color(0xFF252D44)
    val SurfaceFocused = Color(0xFF2D3856)
    val PanelBackdrop = Color(0xF00E121E)

    // Signature Disney+ Electric Sapphire & Ice Glow Accents
    val Sapphire = Color(0xFF0063E5)
    val SapphireBright = Color(0xFF1F80E0)
    val Cyan = Color(0xFF4CC9F0)       // luminous sky highlight for active badges/icons
    val Violet = Color(0xFF0063E5)     // primary Disney+ electric blue accent
    val Magenta = Color(0xFF38BDF8)    // luminous ice-blue tail for smooth sapphire gradients
    val Amber = Color(0xFFFFC107)
    val Emerald = Color(0xFF10B981)
    val Danger = Color(0xFFFF5252)

    // Signature Crisp White Focus Ring & High-Contrast TV Text
    val FocusBorder = Color(0xFFF9F9F9)
    val TextPrimary = Color(0xFFF9F9F9)
    val TextSecondary = Color(0xFFC2CADB)
    val TextMuted = Color(0xFF838FA8)
    val Divider = Color(0x26FFFFFF)

    // Disney+ Hero & Canvas Gradients
    val DisneyBackdropGradient = Brush.radialGradient(
        colors = listOf(Color(0xFF1D2C54), Color(0xFF131724), Color(0xFF0C0F18)),
        radius = 1500f
    )

    val DisneyHubTileGradient = Brush.verticalGradient(
        colors = listOf(Color(0xFF28314D), Color(0xFF1B2135))
    )

    val DisneyHubTileFocusedGradient = Brush.verticalGradient(
        colors = listOf(Color(0xFF1F58B8), Color(0xFF142E66))
    )

    // Luminous Sapphire + White Gradient (used for progress bars & signature accents)
    val ChromaticGradient = Brush.linearGradient(
        colors = listOf(Sapphire, SapphireBright, Cyan)
    )

    val SubtleChromaticSurface = Brush.linearGradient(
        colors = listOf(
            Color(0x400063E5),
            Color(0x2E1F80E0),
            Color(0x244CC9F0)
        )
    )

    val CardPlaceholderGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF1E263C), Color(0xFF131829))
    )

    val CardBottomScrim = Brush.verticalGradient(
        colors = listOf(Color.Transparent, Color(0xE60B0E17))
    )

    val HeroLeftScrim = Brush.horizontalGradient(
        colors = listOf(Color(0xF50E111B), Color(0xCC0E111B), Color(0x330E111B))
    )
}
