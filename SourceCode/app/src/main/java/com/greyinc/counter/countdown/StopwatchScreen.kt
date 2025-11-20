package com.greyinc.counter.ui.stopwatch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun StopwatchScreen(
    state: StopwatchUiState,
    onStartStop: () -> Unit,
    onLap: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    showTitle: Boolean = false
) {
    Column(
        modifier = modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showTitle) {
            Text(
                "Kronometre",
                color = Color(0xFFEDE7FF),
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
        }

        Text(
            text = formatMs(state.elapsedMs),
            fontSize = 48.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFFEDE7FF)
        )

        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onStartStop,
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF7C4DFF), Color(0xFFB388FF))
                        ),
                        CircleShape
                    )
                    .size(64.dp)
            ) {
                Icon(
                    imageVector = if (state.running) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = if (state.running) "Durdur" else "Başlat",
                    tint = Color.White
                )
            }
            Spacer(Modifier.width(16.dp))
            Button(
                onClick = onLap,
                enabled = state.running,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF222042),
                    contentColor = Color(0xFFE0D9FF)
                )
            ) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = Color(0xFFE0D9FF))
                Spacer(Modifier.width(8.dp))
                Text("Tur")
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = onReset,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF4F2CDC),
                    contentColor = Color(0xFFEDE7FF)
                )
            ) {
                Icon(Icons.Filled.Replay, contentDescription = null, tint = Color(0xFFEDE7FF))
            }
        }

        Spacer(Modifier.height(18.dp))

        if (state.laps.isNotEmpty()) {
            Text("Turlar", color = Color(0xFFBBA9FF))
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
            ) {
                itemsIndexed(state.laps) { index, ms ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Tur ${index + 1}", color = Color(0xFFEDE7FF))
                        Text(formatMs(ms), color = Color(0xFFEDE7FF), fontWeight = FontWeight.SemiBold)
                    }
                    Divider(color = Color(0x22FFFFFF))
                }
            }
        } else {
            Spacer(Modifier.height(8.dp))
            Text("Tur yok", color = Color(0x55FFFFFF))
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms / 10) // centiseconds
    val cs = total % 100
    val sec = (total / 100) % 60
    val min = (total / 6000) % 60
    val hr = (total / 360000)
    return if (hr > 0) "%02d:%02d:%02d.%02d".format(hr, min, sec, cs)
    else "%02d:%02d.%02d".format(min, sec, cs)
}
