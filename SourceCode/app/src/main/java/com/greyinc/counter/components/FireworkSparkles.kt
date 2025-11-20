package com.greyinc.counter.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun FireworkSparkles() {
    val spark by rememberInfiniteTransition().animateFloat(
        0f, 1f, infiniteRepeatable(tween(800), RepeatMode.Restart)
    )
    Canvas(Modifier.fillMaxSize().padding(36.dp)) {
        val c = center
        val rays = 24
        val maxR = size.minDimension / 3f
        repeat(rays) { i ->
            val a = (i / rays.toFloat()) * (Math.PI * 2).toFloat()
            val r = maxR * spark
            val p = Offset(c.x + r * kotlin.math.cos(a), c.y + r * kotlin.math.sin(a))
            drawCircle(color = Color.White.copy(alpha = 1f - spark), radius = 3f + 2f * (1f - spark), center = p)
        }
    }
}
