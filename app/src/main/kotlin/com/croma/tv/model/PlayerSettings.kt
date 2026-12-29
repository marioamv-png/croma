package com.croma.tv.model

import kotlinx.serialization.Serializable

@Serializable
enum class HwDecodingMode(val label: String, val description: String) {
    AUTOMATIC("Automático", "Usa aceleración por hardware si es compatible"),
    FULL("Aceleración completa", "Máximo rendimiento por GPU (MediaCodec)"),
    DECODING_ONLY("Solo decodificación", "Decodifica por hardware con salida por software"),
    DISABLED("Desactivado (Software)", "Decodificación 100% por CPU para formatos complejos")
}

@Serializable
enum class DeinterlaceMode(val label: String, val vlcValue: Int) {
    AUTO("Automático", -1),
    OFF("Desactivado", 0),
    ON("Activado (Yadif)", 1)
}

@Serializable
enum class AspectMode(val label: String) {
    BEST_FIT("Ajuste óptimo"),
    FIT_SCREEN("Ajustar pantalla"),
    FILL("Rellenar / Recortar"),
    RATIO_16_9("16:9 Panorámico"),
    RATIO_4_3("4:3 Clásico"),
    RATIO_21_9("21:9 Cine"),
    ORIGINAL("Tamaño original")
}

@Serializable
enum class SubtitleSize(val label: String, val vlcRelSize: Int) {
    SMALL("Pequeño", 22),
    NORMAL("Normal", 16),
    LARGE("Grande", 12),
    EXTRA_LARGE("Extra grande", 9)
}

@Serializable
enum class SubtitleColor(val label: String, val vlcColorInt: Int, val previewHex: Long) {
    WHITE("Blanco", 16777215, 0xFFFFFFFF),
    YELLOW("Amarillo", 16776960, 0xFFFFEB3B),
    CYAN("Cian", 65535, 0xFF00E5FF),
    GREEN("Verde", 65280, 0xFF69F0AE)
}

@Serializable
enum class ResumeBehavior(val label: String) {
    ALWAYS("Reanudar automáticamente"),
    ASK("Preguntar antes de reanudar"),
    NEVER("Empezar siempre desde 00:00")
}

@Serializable
enum class RepeatMode(val label: String) {
    OFF("Sin repetición"),
    ONE("Repetir video actual"),
    ALL("Repetir lista completa")
}

@Serializable
enum class VideoViewMode(val label: String) {
    PREVIEWS("Vistas previas"),
    ICONS("Iconos"),
    LIST("Lista")
}

@Serializable
enum class NetworkViewMode(val label: String) {
    LIST("Lista"),
    ICONS_PREVIEW("Iconos con vista previa")
}

@Serializable
data class CromaSettings(
    val hwDecodingMode: HwDecodingMode = HwDecodingMode.AUTOMATIC,
    val preferNdkMediaCodec: Boolean = true,
    val dropLateFrames: Boolean = true,
    val deinterlaceMode: DeinterlaceMode = DeinterlaceMode.AUTO,
    val seekStepSeconds: Int = 10,
    val resumeBehavior: ResumeBehavior = ResumeBehavior.ALWAYS,
    val saveHistory: Boolean = true,
    val autoPlayNext: Boolean = true,
    val autoLoadSubtitles: Boolean = true,
    val subtitleSize: SubtitleSize = SubtitleSize.NORMAL,
    val subtitleColor: SubtitleColor = SubtitleColor.WHITE,
    val subtitleBackground: Boolean = true,
    val subtitleEncoding: String = "UTF-8",
    val networkCachingMs: Int = 1000,
    val audioPassthrough: Boolean = false,
    val defaultAspectMode: AspectMode = AspectMode.BEST_FIT,
    val videoViewMode: VideoViewMode = VideoViewMode.PREVIEWS,
    val networkViewMode: NetworkViewMode = NetworkViewMode.ICONS_PREVIEW,
    val equalizerEnabled: Boolean = false,
    val equalizerPresetIndex: Int = 0
)
