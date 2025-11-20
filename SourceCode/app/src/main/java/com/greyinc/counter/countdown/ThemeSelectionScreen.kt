package com.greyinc.counter.ui.home

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greyinc.counter.data.CountdownStyle
import com.greyinc.counter.ui.countdown.CountdownUiState
import com.greyinc.counter.util.formatTime
import kotlin.math.min

/* ------------------ Tema Seçim Ekranı ------------------ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSelectionScreen(
    selected: CountdownStyle,
    onBack: () -> Unit,
    onSelect: (CountdownStyle) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tema Seç") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Geri") }
                }
            )
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ThemeCard(
                    title = "Vortex (Neon Holographic)",
                    subtitle = "Spiral arka plan, holografik progress",
                    selected = selected == CountdownStyle.VORTEX,
                    preview = { VortexPreview() },
                    onClick = { onSelect(CountdownStyle.VORTEX) }
                )
            }
            item {
                ThemeCard(
                    title = "Aurora + Glass",
                    subtitle = "Aurora degrade, cam efektli progress",
                    selected = selected == CountdownStyle.AURORA_GLASS,
                    preview = { AuroraGlassPreview() },
                    onClick = { onSelect(CountdownStyle.AURORA_GLASS) }
                )
            }
            item {
                ThemeCard(
                    title = "Minimal Neon",
                    subtitle = "Sade, kontrastlı, neon vurgulu",
                    selected = selected == CountdownStyle.MINIMAL_NEON,
                    preview = { MinimalNeonPreview() },
                    onClick = { onSelect(CountdownStyle.MINIMAL_NEON) }
                )
            }
            // --- YENİ: Karbon/Izgara
            item {
                ThemeCard(
                    title = "Karbon / Izgara",
                    subtitle = "Koyu karbon taban, ince ızgara parıltıları",
                    selected = selected == CountdownStyle.CARBON_GRID,
                    preview = { CarbonGridPreview() },
                    onClick = { onSelect(CountdownStyle.CARBON_GRID) }
                )
            }
            // --- YENİ: Günbatımı
            item {
                ThemeCard(
                    title = "Günbatımı",
                    subtitle = "Sıcak tonlar, yumuşak güneş lekesi",
                    selected = selected == CountdownStyle.SUNSET,
                    preview = { SunsetPreview() },
                    onClick = { onSelect(CountdownStyle.SUNSET) }
                )
            }
        }
    }
}

@Composable
private fun ThemeCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    preview: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0x1518181E))
            .border(1.dp, Color.White.copy(0.08f), RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, fontSize = 13.sp, color = Color(0xFFB7B7C2))
            }
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF76EFFF))
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0A0A14))
                .border(1.dp, Color.White.copy(0.06f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            preview()
        }
    }
}

/* ------------------ Önizleme kutuları ------------------ */

@Composable
fun VortexPreview() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().blur(6.dp, BlurredEdgeTreatment.Unbounded)) {
            val cx = size.width / 2; val cy = size.height * 0.6f
            val r = min(size.width, size.height) * 0.8f
            repeat(4) { k ->
                drawArc(
                    color = listOf(
                        Color(0xFF72E9FF),
                        Color(0xFF7C4DFF),
                        Color(0xFFFF86D5)
                    )[k % 3].copy(0.35f),
                    startAngle = -30f + 30f * k, sweepAngle = 220f, useCenter = false,
                    topLeft = Offset(cx - r / 2, cy - r / 2),
                    size = androidx.compose.ui.geometry.Size(r, r),
                    style = Stroke(width = 2f)
                )
            }
        }
        Text("VORTEX", color = Color(0xFFEDE7FF), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun AuroraGlassPreview() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(Color(0xFF7C4DFF), Color.Transparent)), alpha = 0.35f)
        }
        Box(
            Modifier
                .size(90.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(0.10f))
                .border(1.dp, Color.White.copy(0.15f), RoundedCornerShape(999.dp))
        )
        Text("AURORA", color = Color(0xFFEDE7FF), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun MinimalNeonPreview() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(90.dp)) {
            drawArc(
                brush = Brush.sweepGradient(
                    0f to Color(0xFF00E5FF), 1f to Color(0xFFFF6FD3)
                ),
                startAngle = -90f, sweepAngle = 260f, useCenter = false,
                size = this.size, style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Text("NEON", color = Color(0xFFEDE7FF), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

/* ---- YENİ: Karbon/Izgara ve Günbatımı önizlemeleri ---- */

@Composable
private fun CarbonGridPreview() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            // koyu karbon taban
            drawRect(Brush.linearGradient(listOf(Color(0xFF0C0F13), Color(0xFF0B0D11))))
            // grid
            val step = size.minDimension / 18f
            val gridColor = Color.White.copy(alpha = 0.05f)
            for (x in 0..(size.width / step).toInt()) {
                drawLine(gridColor, Offset(x * step, 0f), Offset(x * step, size.height), 1f)
            }
            for (y in 0..(size.height / step).toInt()) {
                drawLine(gridColor, Offset(0f, y * step), Offset(size.width, y * step), 1f)
            }
            // parıltı bandı
            drawRect(
                brush = Brush.linearGradient(
                    0f to Color.Transparent,
                    0.5f to Color.White.copy(alpha = 0.06f),
                    1f to Color.Transparent
                ),
                topLeft = Offset(0f, size.height * 0.3f),
                size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.4f)
            )
        }
        Text("KARBON", color = Color(0xFFEDE7FF), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SunsetPreview() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            // günbatımı degrade
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(
                        Color(0xFF1B0B20),
                        Color(0xFF331A2D),
                        Color(0xFF4A2732),
                        Color(0xFF6E2F2E)
                    )
                )
            )
            // güneş lekesi
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFFB36B).copy(alpha = 0.45f), Color.Transparent)
                ),
                radius = size.minDimension * 0.45f,
                center = Offset(size.width * 0.35f, size.height * 0.4f)
            )
        }
        Text("GÜNBATIMI", color = Color(0xFFEDE7FF), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}
