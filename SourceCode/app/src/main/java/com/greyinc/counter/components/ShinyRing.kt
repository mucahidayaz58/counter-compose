package com.greyinc.counter.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import kotlin.math.min
import kotlin.math.sin

@Composable
fun ShinyRing(progress: Float, glowWidth: Dp, baseStroke: Dp, pulseScale: Float) {
    Canvas(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
        val sizePx = min(size.width, size.height)
        val radius = sizePx * 0.36f * pulseScale
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(
            color = Color(0xFF3C2B64),
            radius = radius,
            center = center,
            style = Stroke(width = baseStroke.toPx())
        )

        val sweep = 360f * progress
        val ringBrush = Brush.sweepGradient(
            0f to Color(0xFFB388FF),
            0.3f to Color(0xFF8C6CFF),
            0.6f to Color(0xFF27E5E8),
            1f to Color(0xFFB388FF)
        )

        drawArc(
            brush = ringBrush,
            startAngle = -90f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
            style = Stroke(width = baseStroke.toPx(), cap = StrokeCap.Round)
        )

        drawContext.canvas.nativeCanvas.apply {
            val p = android.graphics.Paint().apply {
                isDither = true
                color = android.graphics.Color.argb(160, 179, 136, 255)
                maskFilter = android.graphics.BlurMaskFilter(glowWidth.toPx(), android.graphics.BlurMaskFilter.Blur.NORMAL)
            }
            drawCircle(center.x, center.y, radius + baseStroke.toPx() * 0.5f, p)
        }

        val sweepDeg = 360f * progress
        val headAngleRad = Math.toRadians((sweepDeg - 90).toDouble()).toFloat()
        val head = Offset(
            x = center.x + radius * kotlin.math.cos(headAngleRad),
            y = center.y + radius * sin(headAngleRad)
        )
        val twinkle = 4f + 2f * sin(progress * Math.PI * 6).toFloat()
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            radius = baseStroke.toPx() * 0.55f + twinkle,
            center = head
        )
    }
}
