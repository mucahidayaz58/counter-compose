// app/src/main/java/com/greyinc/counter/TimerAlarmService.kt
package com.greyinc.counter

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.annotation.RequiresApi
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.*
import kotlin.math.max

class TimerAlarmService : Service() {

    companion object {
        // Kullanıcı aksiyonları
        const val ACTION_START = "com.greyinc.counter.action.START"
        const val ACTION_PAUSE = "com.greyinc.counter.action.PAUSE"
        const val ACTION_RESUME = "com.greyinc.counter.action.RESUME"
        const val ACTION_RESET = "com.greyinc.counter.action.RESET"
        const val ACTION_STOP = "com.greyinc.counter.action.STOP"
        const val ACTION_DISMISS_FINISH = "com.greyinc.counter.action.DISMISS_FINISH"
        const val ACTION_TRY_PLAY_ONCE = "com.greyinc.counter.action.TRY_PLAY_ONCE"

        // App ön/arka plan köprüsü
        const val ACTION_APP_FOREGROUND = "com.greyinc.counter.action.APP_FG"
        const val ACTION_APP_BACKGROUND = "com.greyinc.counter.action.APP_BG"

        // Extras
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TOTAL_MS = "extra_total_ms"
        const val EXTRA_REMAINING_MS = "extra_remaining_ms"

        // Kanal/ID
        private const val CH_ONGOING = "timer_ongoing"
        private const val CH_FINISH = "timer_finish"
        private const val NOTIF_ID_ONGOING = 3001
        private const val NOTIF_ID_FINISH = 3002

        private var lastPlayEpoch = 0L
    }

    // ---- State ----
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var title: String = "Zamanlayıcı"
    private var totalMs: Long = 60_000L
    private var remainingMs: Long = 60_000L
    private var running: Boolean = false
    private var finishAlertPlayed: Boolean = false

    private var tickerJob: Job? = null
    private var ringtone: Ringtone? = null

    // *** ÖNEMLİ: App foreground mu? Bildirim üretimini bu bayrakla kontrol ediyoruz.
    private var appInForeground: Boolean = false

    private val prefs by lazy {
        getSharedPreferences("timer_service_prefs", Context.MODE_PRIVATE)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) createChannels()
        readState()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        runCatching { ringtone?.stop() }
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Tekrar çal (idempotent)
        if (intent?.action == ACTION_TRY_PLAY_ONCE) {
            tryPlayOnceSafely()
            return START_STICKY
        }

        when (intent?.action) {
            ACTION_START -> {
                title = intent.getStringExtra(EXTRA_TITLE) ?: "Zamanlayıcı"
                totalMs = intent.getLongExtra(EXTRA_TOTAL_MS, 60_000L)
                remainingMs = intent.getLongExtra(EXTRA_REMAINING_MS, totalMs).coerceAtLeast(0)
                running = true
                finishAlertPlayed = false
                persistState(running, totalMs, remainingMs, finishAlertPlayed)

                startForeground(
                    NOTIF_ID_ONGOING,
                    buildOngoingNotification(remainingMs, running = true)
                )
                startTicker()
            }

            ACTION_PAUSE -> pause()
            ACTION_RESUME -> resume()
            ACTION_RESET -> reset()

            ACTION_STOP -> {
                running = false
                tickerJob?.cancel()
                persistState(running, totalMs, remainingMs, finishAlertPlayed)
                NotificationManagerCompat.from(this).cancel(NOTIF_ID_ONGOING)
                NotificationManagerCompat.from(this).cancel(NOTIF_ID_FINISH)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }

            ACTION_DISMISS_FINISH -> {
                NotificationManagerCompat.from(this).cancel(NOTIF_ID_FINISH)
            }

            // ----- App fg/bg -----
            ACTION_APP_FOREGROUND -> {
                appInForeground = true
                // ongoing’i tamamen kaldır
                NotificationManagerCompat.from(this).cancel(NOTIF_ID_ONGOING)
                stopForeground(STOP_FOREGROUND_REMOVE)
            }

            ACTION_APP_BACKGROUND -> {
                appInForeground = false
                // Zamanlayıcı çalışıyorsa foreground bildirimi tekrar göster
                if (running) {
                    startForeground(
                        NOTIF_ID_ONGOING,
                        buildOngoingNotification(remainingMs, running = true)
                    )
                }
            }
        }

        return START_STICKY
    }

    // ---- Ticker ----
    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive && running) {
                delay(1000)
                if (!running) continue
                remainingMs = max(0L, remainingMs - 1000L)
                persistState(running, totalMs, remainingMs, finishAlertPlayed)

                withContext(Dispatchers.Main) {
                    // *** Sadece app arka plandayken güncelleme yayımla
                    if (!appInForeground && canPost()) {
                        NotificationManagerCompat.from(this@TimerAlarmService)
                            .notify(
                                NOTIF_ID_ONGOING,
                                buildOngoingNotification(remainingMs, running)
                            )
                    }
                }

                if (remainingMs <= 0L && !finishAlertPlayed) {
                    finishAlertPlayed = true
                    persistState(running, totalMs, remainingMs, finishAlertPlayed)
                    tryPlayOnceSafely()

                    withContext(Dispatchers.Main) {
                        NotificationManagerCompat.from(this@TimerAlarmService)
                            .notify(NOTIF_ID_FINISH, buildFinishNotification())
                    }

                    running = false
                    // ongoing’i gizle (finish dursun)
                    stopForeground(STOP_FOREGROUND_DETACH)
                    break
                }
            }
        }
    }

    private fun pause() {
        if (!running) return
        running = false
        tickerJob?.cancel()
        persistState(running, totalMs, remainingMs, finishAlertPlayed)
        if (!appInForeground && canPost()) {
            NotificationManagerCompat.from(this)
                .notify(NOTIF_ID_ONGOING, buildOngoingNotification(remainingMs, false))
        } else {
            // ön plandaysa emin olmak için kaldır
            NotificationManagerCompat.from(this).cancel(NOTIF_ID_ONGOING)
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    private fun resume() {
        if (running || remainingMs <= 0) return
        running = true
        persistState(running, totalMs, remainingMs, finishAlertPlayed)
        if (!appInForeground) {
            startForeground(NOTIF_ID_ONGOING, buildOngoingNotification(remainingMs, true))
        }
        startTicker()
    }

    private fun reset() {
        tickerJob?.cancel()
        remainingMs = totalMs
        running = false
        finishAlertPlayed = false
        persistState(running, totalMs, remainingMs, finishAlertPlayed)
        if (!appInForeground && canPost()) {
            NotificationManagerCompat.from(this)
                .notify(NOTIF_ID_ONGOING, buildOngoingNotification(remainingMs, false))
        } else {
            NotificationManagerCompat.from(this).cancel(NOTIF_ID_ONGOING)
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    // ---- Alarm (idempotent) ----
    private fun tryPlayOnceSafely() {
        val now = System.currentTimeMillis()
        if (now - lastPlayEpoch < 10_000) return
        lastPlayEpoch = now
        playAlarm()
    }

    private fun playAlarm() {
        val alarmUri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        runCatching { ringtone?.stop() }
        ringtone = RingtoneManager.getRingtone(applicationContext, alarmUri).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                audioAttributes = attrs
            }
            play()
        }
        // İstersen otomatik susma süresi ekleyebilirsin
    }

    // ---- Notifications ----
    private fun buildOngoingNotification(remaining: Long, running: Boolean): Notification {
        val mm = (remaining / 1000L) / 60L
        val ss = (remaining / 1000L) % 60L
        val timeStr = String.format("%02d:%02d", mm, ss)
        val content = if (running) "Çalışıyor • $timeStr" else "Duraklatıldı • $timeStr"

        val contentIntent = PendingIntent.getActivity(
            this, 101,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            pendingFlags()
        )

        val pauseAction = NotificationCompat.Action(
            0, if (running) "Duraklat" else "Devam",
            PendingIntent.getService(
                this, 201,
                Intent(this, TimerAlarmService::class.java)
                    .setAction(if (running) ACTION_PAUSE else ACTION_RESUME),
                pendingFlags()
            )
        )
        val resetAction = NotificationCompat.Action(
            0, "Sıfırla",
            PendingIntent.getService(
                this, 202,
                Intent(this, TimerAlarmService::class.java).setAction(ACTION_RESET),
                pendingFlags()
            )
        )
        val stopAction = NotificationCompat.Action(
            0, "Durdur",
            PendingIntent.getService(
                this, 203,
                Intent(this, TimerAlarmService::class.java).setAction(ACTION_STOP),
                pendingFlags()
            )
        )

        return NotificationCompat.Builder(this, CH_ONGOING)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(contentIntent)
            .setAutoCancel(false)
            .setOngoing(running)
            .setOnlyAlertOnce(true)
            .addAction(pauseAction)
            .addAction(resetAction)
            .addAction(stopAction)
            .build()
    }

    private fun buildFinishNotification(): Notification {
        val dismiss = PendingIntent.getService(
            this, 301,
            Intent(this, TimerAlarmService::class.java).setAction(ACTION_DISMISS_FINISH),
            pendingFlags()
        )
        val tryOnce = PendingIntent.getService(
            this, 302,
            Intent(this, TimerAlarmService::class.java).setAction(ACTION_TRY_PLAY_ONCE),
            pendingFlags()
        )
        val contentIntent = PendingIntent.getActivity(
            this, 303,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            pendingFlags()
        )

        return NotificationCompat.Builder(this, CH_FINISH)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Süre doldu")
            .setContentText("Zamanlayıcı tamamlandı")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(0, "Tekrar Çal", tryOnce)
            .addAction(0, "Kapat", dismiss)
            .build()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun createChannels() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CH_ONGOING, "Zamanlayıcı", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_FINISH, "Zamanlayıcı Bitti", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    // ---- Persist ----
    private fun persistState(running: Boolean, total: Long, remaining: Long, finishPlayed: Boolean) {
        prefs.edit()
            .putBoolean("running", running)
            .putLong("total", total)
            .putLong("remaining", remaining)
            .putBoolean("finishPlayed", finishPlayed)
            .apply()
    }

    private fun readState() {
        running = prefs.getBoolean("running", false)
        totalMs = prefs.getLong("total", 60_000L)
        remainingMs = prefs.getLong("remaining", totalMs)
        finishAlertPlayed = prefs.getBoolean("finishPlayed", false)
    }

    // ---- Utils ----
    private fun canPost(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }

    private fun pendingFlags(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        else PendingIntent.FLAG_UPDATE_CURRENT
    }
}
