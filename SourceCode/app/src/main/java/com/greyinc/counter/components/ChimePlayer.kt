package com.greyinc.counter.components

import android.content.Context
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.atomic.AtomicReference

/**
 * Tek örnekli zil/titreşim oynatıcı. Arka arkaya çağrılsa bile bir defa çalar (önce stop() der).
 */
object ChimePlayer {
    private val current: AtomicReference<Ringtone?> = AtomicReference(null)

    fun playOnce(context: Context, vibrate: Boolean = true) {
        stop() // olası eski sesi kes
        val uri: Uri? =
            runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) }.getOrNull()
                ?: runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) }.getOrNull()
                ?: runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) }.getOrNull()

        if (uri != null) {
            val r = runCatching { RingtoneManager.getRingtone(context, uri) }.getOrNull()
            if (r != null) {
                current.set(r)
                runCatching { r.play() }
            }
        }
        if (vibrate) vibrateOnce(context)
    }

    fun stop() {
        current.getAndSet(null)?.let { runCatching { it.stop() } }
    }

    private fun vibrateOnce(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(220, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator?
                v?.vibrate(200)
            }
        } catch (_: Throwable) { /* izin/cihaz kısıtı: sessiz geç */ }
    }
}
