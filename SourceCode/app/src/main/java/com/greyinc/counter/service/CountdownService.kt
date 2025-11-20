// file: com/greyinc/counter/service/CountdownService.kt
package com.greyinc.counter.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.SystemClock.elapsedRealtime
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.greyinc.counter.MainActivity
import com.greyinc.counter.R
import kotlinx.coroutines.*

class CountdownService : Service() {

    companion object {
        /* ==== Aksiyonlar ==== */
        const val ACTION_START  = "com.greyinc.counter.ACTION_START"
        const val ACTION_PAUSE  = "com.greyinc.counter.ACTION_PAUSE"
        const val ACTION_RESUME = "com.greyinc.counter.ACTION_RESUME"
        const val ACTION_RESET  = "com.greyinc.counter.ACTION_RESET"
        const val ACTION_STOP   = "com.greyinc.counter.ACTION_STOP"
        const val ACTION_DISMISS_FINISH = "com.greyinc.counter.ACTION_DISMISS_FINISH"

        // App FG/BG köprüsü
        const val ACTION_APP_FOREGROUND = "com.greyinc.counter.ACTION_APP_FOREGROUND"
        const val ACTION_APP_BACKGROUND = "com.greyinc.counter.ACTION_APP_BACKGROUND"

        /* ==== Snapshot (UI senkronu) ==== */
        const val ACTION_SNAPSHOT_REQUEST = "com.greyinc.counter.ACTION_SNAPSHOT_REQUEST"
        const val ACTION_SNAPSHOT         = "com.greyinc.counter.ACTION_SNAPSHOT"

        /* ==== Ekstralar ==== */
        const val EXTRA_REMAINING_MS = "extra_remaining_ms"
        const val EXTRA_TOTAL_MS     = "extra_total_ms"
        const val EXTRA_TITLE        = "extra_title"
        const val EXTRA_RUNNING      = "extra_running"

        /* ==== Bildirim kanalları & id'ler ==== */
        private const val CHANNEL_ID_ONGOING = "counter_timer_channel"
        private const val CHANNEL_ID_FINISH  = "counter_timer_finish_channel"
        private const val NOTIF_ID_ONGOING   = 7001
        private const val NOTIF_ID_FINISH    = 7002

        fun formatHMS(ms: Long): String {
            val totalSec = (ms / 1000).toInt()
            val h = totalSec / 3600
            val m = (totalSec % 3600) / 60
            val s = totalSec % 60
            return "%02d:%02d:%02d".format(h, m, s)
        }
    }

    /* ==== Durum ==== */
    private var title: String = "Zamanlayıcı"
    private var totalMs: Long = 60_000L
    private var remainingMs: Long = 60_000L
    private var running = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var ticker: Job? = null
    private var lastTickRealtime: Long = 0L

    private var finishAlertPlayed = false
    private var appInForeground = false

    // Persist
    private val prefs by lazy { getSharedPreferences("counter_prefs", Context.MODE_PRIVATE) }

    private fun persistState(runningNow: Boolean) {
        val targetElapsed = if (runningNow) elapsedRealtime() + remainingMs else -1L
        prefs.edit()
            .putString("title", title)
            .putBoolean("running", runningNow)
            .putLong("totalMs", totalMs)
            .putLong("remainingMs", remainingMs)
            .putLong("targetElapsed", targetElapsed)
            .apply()
    }

    private fun restoreState(): Boolean {
        title = prefs.getString("title", "Zamanlayıcı") ?: "Zamanlayıcı"
        totalMs = prefs.getLong("totalMs", 60_000L)

        val savedRunning = prefs.getBoolean("running", false)
        val targetElapsed = prefs.getLong("targetElapsed", -1L)

        remainingMs = if (savedRunning && targetElapsed > 0) {
            (targetElapsed - elapsedRealtime()).coerceAtLeast(0L)
        } else {
            prefs.getLong("remainingMs", totalMs)
        }
        running = savedRunning && remainingMs > 0L
        finishAlertPlayed = false
        return running
    }

    /* ==== Service yaşam döngüsü ==== */
    override fun onCreate() {
        super.onCreate()
        createOngoingChannel()
        createFinishChannel()
    }

    override fun onDestroy() {
        ticker?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                title = intent.getStringExtra(EXTRA_TITLE) ?: "Zamanlayıcı"
                totalMs = intent.getLongExtra(EXTRA_TOTAL_MS, 60_000L).coerceAtLeast(0L)
                remainingMs = intent.getLongExtra(EXTRA_REMAINING_MS, totalMs).coerceAtLeast(0L)
                running = true
                finishAlertPlayed = false
                persistState(true)

                if (!appInForeground) {
                    startForeground(NOTIF_ID_ONGOING, buildOngoingNotification(remainingMs, true))
                }
                sendSnapshot()
                startTicker()
            }
            ACTION_PAUSE -> { pause();  sendSnapshot() }
            ACTION_RESUME -> { resume(); sendSnapshot() }
            ACTION_RESET -> { reset();  sendSnapshot() }
            ACTION_STOP  -> { stopAll();sendSnapshot() }

            ACTION_DISMISS_FINISH -> {
                NotificationManagerCompat.from(this).cancel(NOTIF_ID_FINISH)
            }

            ACTION_APP_FOREGROUND -> {
                appInForeground = true
                NotificationManagerCompat.from(this).cancel(NOTIF_ID_ONGOING)
                stopForeground(STOP_FOREGROUND_REMOVE)
                sendSnapshot()
            }
            ACTION_APP_BACKGROUND -> {
                appInForeground = false
                startForeground(NOTIF_ID_ONGOING, buildOngoingNotification(remainingMs, running))
                sendSnapshot()
            }

            ACTION_SNAPSHOT_REQUEST -> {
                sendSnapshot()
            }

            else -> {
                // Servis sistem tarafından yeniden başlatıldı: son durumu yükle
                val wasRunning = restoreState()
                if (!appInForeground) {
                    startForeground(NOTIF_ID_ONGOING, buildOngoingNotification(remainingMs, running))
                }
                if (wasRunning) startTicker() else updateOngoing()
                sendSnapshot()
            }
        }
        return START_STICKY
    }

    /* ==== Sayaç döngüsü ==== */
    private fun startTicker() {
        running = true
        lastTickRealtime = elapsedRealtime()
        ticker?.cancel()
        ticker = scope.launch {
            while (running && remainingMs > 0L) {
                val now = elapsedRealtime()
                val delta = (now - lastTickRealtime).coerceAtLeast(0L)
                lastTickRealtime = now
                remainingMs = (remainingMs - delta).coerceAtLeast(0L)

                // Arka plandayken bildirim metnini ~1 sn civarı güncelle
                if (!appInForeground && (remainingMs % 1000L < 25L || remainingMs == 0L)) {
                    updateOngoing()
                }
                delay(16) // ~60 FPS; düşük güç modlarında sistem kendisi kısar
            }

            if (remainingMs == 0L && !finishAlertPlayed) {
                running = false
                finishAlertPlayed = true
                persistState(false)

                NotificationManagerCompat.from(this@CountdownService).cancel(NOTIF_ID_ONGOING)
                stopForeground(STOP_FOREGROUND_DETACH)
                triggerFinishAlert()
                sendSnapshot()
            }
        }
        persistState(true)
    }

    /* ==== Durum geçişleri ==== */
    private fun pause() {
        if (!running) return
        running = false
        ticker?.cancel()
        persistState(false)

        if (!appInForeground) {
            startForeground(NOTIF_ID_ONGOING, buildOngoingNotification(remainingMs, false))
            updateOngoing()
        } else {
            NotificationManagerCompat.from(this).cancel(NOTIF_ID_ONGOING)
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    private fun resume() {
        if (running || remainingMs <= 0L) return
        running = true
        finishAlertPlayed = false
        persistState(true)

        if (!appInForeground) {
            startForeground(NOTIF_ID_ONGOING, buildOngoingNotification(remainingMs, true))
            updateOngoing()
        }
        startTicker()
    }

    private fun reset() {
        running = false
        ticker?.cancel()
        remainingMs = totalMs
        finishAlertPlayed = false
        persistState(false)

        if (!appInForeground) {
            startForeground(NOTIF_ID_ONGOING, buildOngoingNotification(remainingMs, false))
            updateOngoing()
        } else {
            NotificationManagerCompat.from(this).cancel(NOTIF_ID_ONGOING)
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    private fun stopAll() {
        running = false
        ticker?.cancel()
        persistState(false)

        NotificationManagerCompat.from(this).cancel(NOTIF_ID_ONGOING)
        NotificationManagerCompat.from(this).cancel(NOTIF_ID_FINISH)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /* ==== UI ile anlık durum paylaş ==== */
    private fun sendSnapshot() {
        val i = Intent(ACTION_SNAPSHOT)
            .setPackage(packageName) // yalnızca kendi uygulamana gider
            .putExtra(EXTRA_REMAINING_MS, remainingMs)
            .putExtra(EXTRA_TOTAL_MS, totalMs)
            .putExtra(EXTRA_RUNNING, running)
        try { sendBroadcast(i) } catch (_: Throwable) {}
    }

    /* ====================== Bildirimler ====================== */

    private fun buildOngoingNotification(leftMs: Long, isRunning: Boolean): Notification {
        val openPI = PendingIntent.getActivity(
            this, 100,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun actionPI(reqCode: Int, action: String): PendingIntent {
            val i = Intent(this, CountdownService::class.java).setAction(action)
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    this, reqCode, i,
                    PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                PendingIntent.getService(
                    this, reqCode, i,
                    PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }

        val pauseResumePI = actionPI(101, if (isRunning) ACTION_PAUSE else ACTION_RESUME)
        val resetPI       = actionPI(102, ACTION_RESET)
        val stopPI        = actionPI(103, ACTION_STOP)

        val text = if (isRunning) "Kalan: ${formatHMS(leftMs)}"
        else "Duraklatıldı • ${formatHMS(leftMs)}"

        return NotificationCompat.Builder(this, CHANNEL_ID_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openPI)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .addAction(0, if (isRunning) "Duraklat" else "Sürdür", pauseResumePI)
            .addAction(0, "Sıfırla", resetPI)
            .addAction(0, "Kapat", stopPI)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateOngoing() {
        if (appInForeground || !canPost()) return
        if (ActivityCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(this)
            .notify(NOTIF_ID_ONGOING, buildOngoingNotification(remainingMs, running))
    }

    private fun buildFinishNotification(): Notification {
        val openPI = PendingIntent.getActivity(
            this, 201,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dismissPI = PendingIntent.getService(
            this, 202,
            Intent(this, CountdownService::class.java).setAction(ACTION_DISMISS_FINISH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID_FINISH)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(title)
            .setContentText("Süre tamamlandı")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Süre tamamlandı"))
            .setContentIntent(openPI)
            .setAutoCancel(true)
            .addAction(0, "Alarmı kapat", dismissPI)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
    }

    private fun createOngoingChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID_ONGOING,
                "Geri Sayım",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Geri sayım bildirimi"
                setShowBadge(false)
                setSound(null, null)
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(ch)
        }
    }

    private fun createFinishChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val soundUri: Uri =
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val ch = NotificationChannel(
                CHANNEL_ID_FINISH,
                "Geri Sayım Bitiş",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Süre tamamlandığında sesli uyarı"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 150, 300)
                setSound(soundUri, attrs)
            }
            mgr.createNotificationChannel(ch)
        }
    }

    private fun triggerFinishAlert() {
        vibrateOnce()
        if (canPost()) {
            if (ActivityCompat.checkSelfPermission(
                    this, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) return
            NotificationManagerCompat.from(this)
                .notify(NOTIF_ID_FINISH, buildFinishNotification())
        }
    }

    private fun vibrateOnce() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                (getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.vibrate(200)
            }
        } catch (_: Throwable) { }
    }

    private fun canPost(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true

    /**
     * Uygulama task'ı swipe ile atıldığında davranış:
     * Çalışıyorsa foreground’da devam eder; değilse kendini kapatır.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        appInForeground = false
        if (running) {
            startForeground(NOTIF_ID_ONGOING, buildOngoingNotification(remainingMs, true))
        } else {
            NotificationManagerCompat.from(this).cancel(NOTIF_ID_ONGOING)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        sendSnapshot()
    }
}
