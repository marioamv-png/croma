package com.croma.tv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CromaDarkScheme = darkColorScheme(
    primary = CromaColors.Cyan,
    onPrimary = CromaColors.Background,
    secondary = CromaColors.Violet,
    onSecondary = CromaColors.TextPrimary,
    tertiary = CromaColors.Magenta,
    onTertiary = CromaColors.TextPrimary,
    background = CromaColors.Background,
    onBackground = CromaColors.TextPrimary,
    surface = CromaColors.Surface,
    onSurface = CromaColors.TextPrimary,
    surfaceVariant = CromaColors.SurfaceHigh,
    onSurfaceVariant = CromaColors.TextSecondary,
    error = CromaColors.Danger,
    onError = CromaColors.TextPrimary
)

@Composable
fun CromaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CromaDarkScheme,
        typography = CromaTypography,
        content = content
    )
}
