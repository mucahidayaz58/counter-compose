package com.greyinc.counter.components

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Geri sayımın >0'dan <=0'a geçişini oturum bazında tam 1 kez yakalamak için "tek atımlık kapı".
 */
object CompletionGate {
    private var sessionId: String? = null
    private var lastRemaining: Long = Long.MAX_VALUE
    private val fired = AtomicBoolean(false)

    /** Yeni bir geri sayım oturumu başlatın (örn. süre uygulandığında). */
    fun startSession(id: String) {
        sessionId = id
        lastRemaining = Long.MAX_VALUE
        fired.set(false)
    }

    /** Reset/sıfırla gibi durumlarda kapıyı temizleyin. */
    fun reset() {
        sessionId = null
        lastRemaining = Long.MAX_VALUE
        fired.set(false)
    }

    /**
     * Her tikte çağırın. >0'dan <=0'a geçişi bu oturum içinde ilk kez görürse TRUE döner.
     */
    fun onTick(remainingMs: Long): Boolean {
        val shouldFire = !fired.get() && lastRemaining > 0 && remainingMs <= 0
        lastRemaining = remainingMs
        if (shouldFire) fired.set(true)
        return shouldFire
    }
}
