package com.greyinc.counter.data

import android.content.Context
import android.content.Intent
import android.os.Build
import com.greyinc.counter.domain.TimerRepository
import com.greyinc.counter.service.CountdownService

class TimerRepositoryImpl(
    private val appContext: Context,
    private val storage: PrefsTimerStorage
) : TimerRepository {

    override fun read(): TimerRepository.Snapshot {
        val q = storage.read()
        val now = System.currentTimeMillis()
        val effectiveRemaining =
            if (q.running && q.endAt > 0L) (q.endAt - now).coerceAtLeast(0L) else q.remaining
        return TimerRepository.Snapshot(q.running, q.total, effectiveRemaining, q.endAt)
    }

    override fun write(running: Boolean, totalMs: Long, remainingMs: Long, endAtMillis: Long) {
        storage.write(running, totalMs, remainingMs, endAtMillis)
    }

    override fun startForegroundService(title: String, totalMs: Long, remainingMs: Long) {
        val intent = Intent(appContext, CountdownService::class.java).apply {
            action = CountdownService.ACTION_START
            putExtra(CountdownService.EXTRA_TITLE, title)
            putExtra(CountdownService.EXTRA_TOTAL_MS, totalMs)
            putExtra(CountdownService.EXTRA_REMAINING_MS, remainingMs)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.startForegroundService(intent)
        } else {
            appContext.startService(intent)
        }
    }

    override fun stopService() {
        appContext.startService(
            Intent(appContext, CountdownService::class.java)
                .setAction(CountdownService.ACTION_STOP)
        )
    }
}
