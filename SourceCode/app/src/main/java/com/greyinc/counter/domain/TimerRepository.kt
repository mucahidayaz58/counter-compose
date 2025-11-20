package com.greyinc.counter.domain

interface TimerRepository {
    data class Snapshot(
        val running: Boolean,
        val totalMs: Long,
        val remainingMs: Long,
        val endAtMillis: Long
    )

    fun read(): Snapshot
    fun write(running: Boolean, totalMs: Long, remainingMs: Long, endAtMillis: Long)

    /** Bildirim/servisi başlat (arka plan için). running=true ve remaining>0 ise çağrılır. */
    fun startForegroundService(title: String, totalMs: Long, remainingMs: Long)

    /** Servisi durdur (öne gelince). */
    fun stopService()
}
