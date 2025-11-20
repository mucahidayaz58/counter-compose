package com.greyinc.counter.widget

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll // <-- widget.updateAll(context) uzantısı için
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.greyinc.counter.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.math.max

// DataStore (widget state)
private val Context.dataStore by preferencesDataStore("countdown_widget")

private object Keys {
    val Title = stringPreferencesKey("primary_title")
    val EndTime = longPreferencesKey("primary_end_time")
}

class CountdownWidget : GlanceAppWidget() {

    @SuppressLint("RestrictedApi")
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.dataStore.data.first()
        val title = prefs[Keys.Title] ?: "Zamanlayıcı"
        val endTime = prefs[Keys.EndTime] ?: 0L
        val now = System.currentTimeMillis()
        val remaining = max(0L, endTime - now)
        val display = if (remaining > 0) formatHMS(remaining) else "Hazır"

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    Text(
                        text = title,
                        style = TextStyle(
                            color = ColorProvider(0xFFEDE7FF.toInt()),
                            fontWeight = FontWeight.Medium
                        )
                    )
                    Spacer(GlanceModifier.height(6.dp))
                    Text(
                        text = display,
                        style = TextStyle(
                            color = ColorProvider(0xFFFFFFFF.toInt()),
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(GlanceModifier.height(8.dp))
                    Row {
                        // Widget'a tıklayınca uygulamayı aç
                        Text(
                            text = "Aç",
                            style = TextStyle(color = ColorProvider(0xFFB388FF.toInt())),
                            modifier = GlanceModifier
                                .padding(4.dp)
                                .clickable(actionStartActivity(MainActivity::class.java))
                        )
                        Spacer(GlanceModifier.width(12.dp))
                        // (İstersen burada yenile/aksiyon butonları eklenebilir)
                    }
                }
            }
        }
    }

    companion object {
        /** Uygulama içinden widget'a "birincil" zamanlayıcıyı yaz. */
        fun pushState(context: Context, title: String, endTimeMillis: Long) = runBlocking(Dispatchers.IO) {
            context.dataStore.edit { prefs ->
                prefs[Keys.Title] = title
                prefs[Keys.EndTime] = endTimeMillis
            }
            // Kolay ve net: GlanceAppWidget uzantısı
            CountdownWidget().updateAll(context)
        }
    }
}

/** AppWidgetProvider (Manifest'te referans verilen sınıf) */
class CountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownWidget()
}

private fun formatHMS(ms: Long): String {
    val totalSec = (ms / 1000).toInt()
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return "%02d:%02d:%02d".format(h, m, s)
}
