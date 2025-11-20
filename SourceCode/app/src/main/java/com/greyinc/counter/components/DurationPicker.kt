package com.greyinc.counter.ui.components

import android.widget.NumberPicker
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun DurationPickerContent(
    initialMillis: Long,
    onCancel: () -> Unit,
    onConfirm: (h: Int, m: Int, s: Int) -> Unit
) {
    val initTotalSec = (initialMillis / 1000).toInt()
    var hours by remember { mutableIntStateOf((initTotalSec / 3600).coerceIn(0, 23)) }
    var minutes by remember { mutableIntStateOf(((initTotalSec % 3600) / 60).coerceIn(0, 59)) }
    var seconds by remember { mutableIntStateOf((initTotalSec % 60).coerceIn(0, 59)) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(20.dp)
    ) {
        Text(
            text = "Süreyi Ayarla",
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(12.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DurationPickerColumn("Saat", hours, 0..23) { hours = it }
            Spacer(Modifier.width(12.dp))
            DurationPickerColumn("Dakika", minutes, 0..59) { minutes = it }
            Spacer(Modifier.width(12.dp))
            DurationPickerColumn("Saniye", seconds, 0..59) { seconds = it }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "Önizleme: " + "%02d:%02d:%02d".format(hours, minutes, seconds),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(18.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text("Vazgeç") }
            Spacer(Modifier.width(12.dp))
            Button(onClick = { onConfirm(hours, minutes, seconds) }) { Text("Uygula") }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/**
 * RowScope uzantısı; weight doğru çalışır.
 * onChange en sonda, böylece trailing lambda ile çağırabiliriz.
 */
@Composable
private fun RowScope.DurationPickerColumn(
    label: String,
    value: Int,
    range: IntRange,
    modifier: Modifier = Modifier,
    onChange: (Int) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.weight(1f)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(6.dp))

        AndroidView(
            modifier = Modifier
                .height(160.dp)
                .fillMaxWidth(),
            factory = { ctx ->
                NumberPicker(ctx).apply {
                    minValue = range.first
                    maxValue = range.last
                    this.value = value
                    wrapSelectorWheel = true
                    descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
                    setOnValueChangedListener { _, _, newVal -> onChange(newVal) }
                }
            },
            update = { picker ->
                if (picker.value != value) picker.value = value
            }
        )
    }
}
