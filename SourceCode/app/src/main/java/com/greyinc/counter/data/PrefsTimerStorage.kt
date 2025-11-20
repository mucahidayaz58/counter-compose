package com.greyinc.counter.data

import android.content.Context

class PrefsTimerStorage(context: Context) {
    private val prefs = context.getSharedPreferences("counter_prefs", Context.MODE_PRIVATE)

    fun read(): Quad {
        val running = prefs.getBoolean("running", false)
        val total = prefs.getLong("totalMs", 60_000L)
        val remaining = prefs.getLong("remainingMs", total)
        val endAt = prefs.getLong("endAtMillis", 0L)
        return Quad(running, total, remaining, endAt)
    }

    fun write(running: Boolean, total: Long, remaining: Long, endAt: Long) {
        prefs.edit()
            .putBoolean("running", running)
            .putLong("totalMs", total)
            .putLong("remainingMs", remaining)
            .putLong("endAtMillis", endAt)
            .apply()
    }

    data class Quad(val running: Boolean, val total: Long, val remaining: Long, val endAt: Long)
}
