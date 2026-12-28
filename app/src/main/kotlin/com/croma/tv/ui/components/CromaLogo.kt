package com.croma.tv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.croma.tv.ui.theme.CromaColors

@Composable
fun CromaLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val strokeWidth = this.size.minDimension * 0.14f
        val radius = (this.size.minDimension - strokeWidth) / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    CromaColors.Cyan,
                    CromaColors.Violet,
                    CromaColors.Magenta,
                    CromaColors.Cyan
                ),
                center = center
            ),
            radius = radius,
            center = center,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        val triLeft = center.x - radius * 0.28f
        val triRight = center.x + radius * 0.44f
        val triHalfHeight = radius * 0.44f
        val triangle = Path().apply {
            moveTo(triLeft, center.y - triHalfHeight)
            lineTo(triRight, center.y)
            lineTo(triLeft, center.y + triHalfHeight)
            close()
        }
        drawPath(
            path = triangle,
            brush = Brush.linearGradient(
                colors = listOf(Color.White, Color(0xFFB3F7FF))
            )
        )
    }
}

@Composable
fun CromaBrandHeader(
    expanded: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CromaLogoMark(size = 34.dp)
        if (expanded) {
            Text(
                text = "CROMA",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.sp
                ),
                color = CromaColors.TextPrimary
            )
        }
    }
}
