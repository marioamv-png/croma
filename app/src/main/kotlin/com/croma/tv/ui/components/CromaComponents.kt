package com.croma.tv.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.croma.tv.data.VideoThumbnailCache
import com.croma.tv.model.PlaybackProgress
import com.croma.tv.model.VideoItem
import com.croma.tv.ui.theme.CromaColors
import com.croma.tv.util.FormatUtils

@Composable
fun TvActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false,
    accent: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.05f else 1f, label = "btnScale")

    val containerColor by animateColorAsState(
        targetValue = when {
            isFocused && accent -> Color.White
            isFocused -> Color(0xFFF9F9F9)
            accent -> CromaColors.Sapphire
            selected -> Color(0x400063E5)
            else -> Color(0xB821283F)
        },
        label = "btnBg"
    )
    val contentColor = when {
        isFocused -> CromaColors.Background
        accent -> Color.White
        selected -> CromaColors.Cyan
        else -> CromaColors.TextPrimary
    }

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (isFocused) {
                    Modifier.border(2.5.dp, CromaColors.FocusBorder, RoundedCornerShape(8.dp))
                } else if (selected) {
                    Modifier.border(1.5.dp, CromaColors.Cyan.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                } else {
                    Modifier.border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(8.dp))
                }
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusable(interactionSource = interactionSource),
        color = containerColor,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TvIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    active: Boolean = false,
    accent: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.12f else 1f, label = "iconBtnScale")

    val bg = when {
        isFocused -> Color.White
        accent -> CromaColors.Sapphire
        active -> Color(0x4D0063E5)
        else -> Color(0xA6192035)
    }
    val tint = when {
        isFocused -> CromaColors.Background
        accent -> Color.White
        active -> CromaColors.Cyan
        else -> CromaColors.TextPrimary
    }

    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .background(bg)
            .then(
                if (isFocused) {
                    Modifier.border(2.5.dp, CromaColors.FocusBorder, CircleShape)
                } else if (active) {
                    Modifier.border(1.5.dp, CromaColors.Cyan.copy(alpha = 0.75f), CircleShape)
                } else {
                    Modifier.border(1.dp, Color(0x38FFFFFF), CircleShape)
                }
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusable(interactionSource = interactionSource),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

@Composable
fun TvFocusableRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    trailingText: String? = null,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.015f else 1f, label = "rowScale")

    val bgColor = when {
        isFocused -> CromaColors.SurfaceFocused
        selected -> Color(0x380063E5)
        else -> CromaColors.Surface
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (isFocused) {
                    Modifier.border(2.5.dp, CromaColors.FocusBorder, RoundedCornerShape(10.dp))
                } else if (selected) {
                    Modifier.border(1.5.dp, CromaColors.Cyan.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                } else {
                    Modifier.border(1.dp, CromaColors.Divider, RoundedCornerShape(10.dp))
                }
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusable(interactionSource = interactionSource),
        color = bgColor,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected || isFocused) Color(0x3300E5FF) else CromaColors.SurfaceHigh
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected || isFocused) CromaColors.Cyan else CromaColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) CromaColors.Cyan else CromaColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CromaColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!trailingText.isNullOrBlank()) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected || isFocused) CromaColors.Cyan else CromaColors.TextMuted
                )
            }
        }
    }
}

@Composable
fun VideoCard(
    video: VideoItem,
    thumbnailCache: VideoThumbnailCache,
    progress: PlaybackProgress?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 250.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.05f else 1f, label = "cardScale")

    var bitmap by remember(video.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(video.uri) {
        bitmap = thumbnailCache.getThumbnail(video)
    }

    Surface(
        modifier = modifier
            .width(width)
            .scale(scale)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (isFocused) {
                    Modifier.border(3.dp, CromaColors.FocusBorder, RoundedCornerShape(10.dp))
                } else {
                    Modifier.border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(10.dp))
                }
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusable(interactionSource = interactionSource),
        color = if (isFocused) CromaColors.SurfaceFocused else CromaColors.Surface,
        shape = RoundedCornerShape(10.dp)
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
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = CromaColors.Cyan.copy(alpha = 0.45f),
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                // Bottom gradient scrim for readable badges
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .align(Alignment.BottomCenter)
                        .background(CromaColors.CardBottomScrim)
                )

                // Top-left format / resolution badge
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    video.resolutionBadge?.let { res ->
                        SmallBadge(text = res, highlight = res == "4K")
                    }
                    SmallBadge(text = video.extensionBadge)
                    if (video.externalSubtitleUri != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xCC0A0E1A))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Subtitles,
                                contentDescription = "Subtítulos",
                                tint = CromaColors.Cyan,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                // Focused center play icon
                if (isFocused) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC07090F))
                            .border(1.5.dp, CromaColors.Cyan, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Reproducir",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Bottom-right duration
                val durationLabel = when {
                    video.durationMs > 0L -> FormatUtils.formatTime(video.durationMs)
                    progress != null && progress.durationMs > 0L -> FormatUtils.formatTime(progress.durationMs)
                    else -> null
                }
                if (durationLabel != null) {
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xC2000000))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                // Resume progress bar at very bottom of thumbnail
                if (progress != null && progress.progressFraction > 0.01f && !progress.isCompleted) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .align(Alignment.BottomStart)
                            .background(Color(0x55FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.progressFraction)
                                .height(4.dp)
                                .background(CromaColors.ChromaticGradient)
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
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = CromaColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                val meta = buildString {
                    append(video.folderName)
                    if (video.sizeBytes > 0L) {
                        append(" · ")
                        append(FormatUtils.formatFileSize(video.sizeBytes))
                    }
                    if (progress != null && progress.positionMs > 0L && !progress.isCompleted) {
                        append(" · ")
                        append(FormatUtils.formatTime(progress.positionMs))
                    }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CromaColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun VideoIconTile(
    video: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.06f else 1f, label = "iconTileScale")

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (isFocused) {
                    Modifier.border(3.dp, CromaColors.FocusBorder, RoundedCornerShape(10.dp))
                } else {
                    Modifier.border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(10.dp))
                }
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusable(interactionSource = interactionSource),
        color = if (isFocused) CromaColors.SurfaceFocused else CromaColors.Surface,
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(CromaColors.SubtleChromaticSurface)
                    .border(
                        width = 1.dp,
                        color = if (isFocused) CromaColors.Cyan else CromaColors.Divider,
                        shape = RoundedCornerShape(18.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFocused) Icons.Rounded.PlayArrow else Icons.Rounded.Movie,
                    contentDescription = video.title,
                    tint = if (isFocused) Color.White else CromaColors.Cyan,
                    modifier = Modifier.size(34.dp)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                video.resolutionBadge?.let { res ->
                    SmallBadge(text = res, highlight = res == "4K")
                }
                SmallBadge(text = video.extensionBadge)
            }

            Text(
                text = video.title,
                style = MaterialTheme.typography.titleMedium,
                color = CromaColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            val footer = buildString {
                if (video.durationMs > 0L) append(FormatUtils.formatTime(video.durationMs))
                if (video.sizeBytes > 0L) {
                    if (isNotEmpty()) append(" · ")
                    append(FormatUtils.formatFileSize(video.sizeBytes))
                }
            }.ifBlank { video.folderName }

            Text(
                text = footer,
                style = MaterialTheme.typography.labelMedium,
                color = CromaColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VideoListRow(
    video: VideoItem,
    thumbnailCache: VideoThumbnailCache,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.015f else 1f, label = "listRowScale")

    var bitmap by remember(video.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(video.uri) {
        bitmap = thumbnailCache.getThumbnail(video)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (isFocused) {
                    Modifier.border(2.5.dp, CromaColors.FocusBorder, RoundedCornerShape(10.dp))
                } else {
                    Modifier.border(1.dp, CromaColors.Divider, RoundedCornerShape(10.dp))
                }
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusable(interactionSource = interactionSource),
        color = if (isFocused) CromaColors.SurfaceFocused else CromaColors.Surface,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Compact 16:9 mini preview on left
            Box(
                modifier = Modifier
                    .width(116.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CromaColors.CardPlaceholderGradient),
                contentAlignment = Alignment.Center
            ) {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = CromaColors.Cyan.copy(alpha = 0.55f),
                        modifier = Modifier.size(28.dp)
                    )
                }
                if (isFocused) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC07090F))
                            .border(1.dp, CromaColors.Cyan, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Reproducir",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = CromaColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val details = buildString {
                    append(video.folderName)
                    if (video.sizeBytes > 0L) append(" · ${FormatUtils.formatFileSize(video.sizeBytes)}")
                    if (video.externalSubtitleUri != null) append(" · Subtítulos")
                }
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CromaColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                video.resolutionBadge?.let { res ->
                    SmallBadge(text = res, highlight = res == "4K")
                }
                SmallBadge(text = video.extensionBadge)
                if (video.durationMs > 0L) {
                    Text(
                        text = FormatUtils.formatTime(video.durationMs),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isFocused) CromaColors.Cyan else CromaColors.TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun DisneyHubTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.06f else 1f, label = "hubScale")

    Box(
        modifier = modifier
            .height(84.dp)
            .scale(scale)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isFocused || selected) CromaColors.DisneyHubTileFocusedGradient
                else CromaColors.DisneyHubTileGradient
            )
            .border(
                width = if (isFocused) 3.dp else 1.dp,
                color = if (isFocused) CromaColors.FocusBorder else if (selected) CromaColors.Cyan else Color(0x36FFFFFF),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusable(interactionSource = interactionSource)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isFocused) Color.White else CromaColors.Cyan,
                modifier = Modifier.size(28.dp)
            )
            Column {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isFocused) Color(0xFFE2EEFF) else CromaColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SmallBadge(
    text: String,
    highlight: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (highlight) CromaColors.Violet else Color(0xCC0B101D),
        border = BorderStroke(
            width = 1.dp,
            color = if (highlight) CromaColors.Cyan else Color(0x33FFFFFF)
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (highlight) Color.White else CromaColors.Cyan,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = CromaColors.TextPrimary
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = CromaColors.TextSecondary
            )
        }
    }
}
