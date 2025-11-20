// file: com/greyinc/counter/service/StopwatchService.kt
package com.greyinc.counter.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.greyinc.counter.R
import com.greyinc.counter.MainActivity

/**
 * Basit bir kronometre foreground servisi.
 * - Uygulama arka plandayken çalışan kronometre için sürekli bildirim gösterir.
 * - Bildirimde kronometre (usesChronometer) yer alır ve kaldığı süreden itibaren akar.
 *
 * Kullanım:
 *   StopwatchService.start(context, title = "Kronometre", elapsedMs = state.elapsedMs)
 *   StopwatchService.stop(context)
 */
class StopwatchService : Service() {

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Kronometre"
                val elapsed = intent.getLongExtra(EXTRA_ELAPSED_MS, 0L).coerceAtLeast(0L)
                val notif = buildChronoNotification(title = title, elapsedMs = elapsed)
                // Foreground zorunlu (API 26+)
                startForeground(NOTIF_ID, notif)
            }
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            else -> {
                // No-op; service zaten foreground'da ise dokunma
            }
        }
        // Service öldürülürse yeniden yaratılmasına gerek yok
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // region Notification

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            val ch = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW // sessiz, sürekli
            ).apply {
                description = "Kronometre için sürekli bildirim"
                setShowBadge(false)
            }
            mgr?.createNotificationChannel(ch)
        }
    }

    private fun buildChronoNotification(title: String, elapsedMs: Long): Notification {
        // Chronometer’ın doğru akması için base = now - elapsed
        val baseWhen = System.currentTimeMillis() - elapsedMs

        val tapIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this, 1001, tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or pendingImmutable()
        )

        // Hızlı "Durdur" action’u
        val stopIntent = Intent(this, StopwatchService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(
            this, 1002, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or pendingImmutable()
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_timer) // kendi ikonunuz; yoksa app icon'a düşer
            .setContentTitle(title)
            .setContentText("Çalışıyor")
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setWhen(baseWhen)                // kronometre tabanı
            .setUsesChronometer(true)         // kronometreyi göster
            .addAction(
                NotificationCompat.Action(
                    0, "Durdur", stopPi
                )
            )
            .build()
    }

    private fun pendingImmutable(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0

    // endregion

    companion object {
        // Dış API (start/stop) — Activity/VM gibi yerlerden kolay çağrı için
        fun start(ctx: Context, title: String = "Kronometre", elapsedMs: Long = 0L) {
            val i = Intent(ctx, StopwatchService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ELAPSED_MS, elapsedMs)
            }
            // API 26+ uyumlu başlatma
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            val i = Intent(ctx, StopwatchService::class.java).apply { action = ACTION_STOP }
            ctx.startService(i)
        }

        // Intent/Notification sabitleri
        const val ACTION_START = "com.greyinc.counter.stopwatch.START"
        const val ACTION_STOP  = "com.greyinc.counter.stopwatch.STOP"

        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_ELAPSED_MS = "extra_elapsed_ms"

        private const val CHANNEL_ID   = "stopwatch_channel"
        private const val CHANNEL_NAME = "Kronometre"
        private const val NOTIF_ID     = 2028
    }
}
