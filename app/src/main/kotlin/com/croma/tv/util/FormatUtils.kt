package com.croma.tv.util

import java.util.Locale
import kotlin.math.abs

object FormatUtils {

    fun formatTime(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val totalSec = ms / 1000L
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatSignedDelayMs(delayMs: Long): String {
        val sign = when {
            delayMs > 0L -> "+"
            delayMs < 0L -> "-"
            else -> ""
        }
        return "$sign${abs(delayMs)} ms"
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatSpeed(rate: Float): String {
        return String.format(Locale.US, "%.2fx", rate).replace(".00x", "x").replace("0x", "x")
    }
}
