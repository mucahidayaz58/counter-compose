// file: com/greyinc/counter/ui/countdown/CountdownViewModel.kt
package com.greyinc.counter.countdown

import android.app.Application
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.greyinc.counter.data.PrefsTimerStorage
import com.greyinc.counter.data.TimerRepositoryImpl
import com.greyinc.counter.domain.TimerRepository
import com.greyinc.counter.components.CountdownUiSync
import com.greyinc.counter.ui.countdown.CountdownUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * Zamanlayıcı ViewModel’i.
 *
 * Akış:
 *  - Uygulama ön planda: UI kendi tik döngüsüyle (16ms) geri sayımı yürütür.
 *  - Arka plana geçince: Repository foreground servisi başlatır (CountDownService),
 *    servis durum değiştikçe HomePagerScreen tarafında ACTION_SNAPSHOT yakalanır ve
 *    CountdownUiSync.deliver(remaining,total,running) çağrılır.
 *  - Burada init{} içinde CountdownUiSync.setListener(...) ile snapshot’lar dinlenir
 *    ve applySnapshot(...) ile UI anında senkronlanır.
 */
@RequiresApi(Build.VERSION_CODES.O)
class CountdownViewModel(app: Application) : AndroidViewModel(app) {

    private val repo: TimerRepository = TimerRepositoryImpl(app, PrefsTimerStorage(app))

    private val _ui = MutableStateFlow(CountdownUiState())
    val ui = _ui.asStateFlow()

    private var tickJob: Job? = null
    private var lastTick = 0L

    init {
        // Açılışta persist’ten oku ve gerekiyorsa tik’i başlat.
        restoreFromPrefs()
        maybeStartTicking()

        // Servisten gelen snapshot’ları dinle.
        CountdownUiSync.setListener { remaining, total, running ->
            applySnapshot(remaining, total, running)
        }
    }

    override fun onCleared() {
        super.onCleared()
        // Dinleyiciyi kaldır; bellek sızıntısı olmasın.
        CountdownUiSync.setListener(null)
        stopTicking()
    }

    /* ================== Servis Snapshot -> UI ================== */

    /**
     * Servis PAUSE/RESUME/RESET/STOP veya SNAPSHOT isteği sonrası
     * HomePagerScreen -> CountdownUiSync.deliver(...) ile tetiklenir.
     */
    fun applySnapshot(remainingMs: Long, totalMs: Long, running: Boolean) {
        val safeTotal = totalMs.coerceAtLeast(0L)
        val safeRem = remainingMs.coerceIn(0L, safeTotal)
        val wasRunning = _ui.value.isRunning

        _ui.value = _ui.value.copy(
            isRunning = running && safeRem > 0L,
            startDurationMs = safeTotal,
            remainingMs = safeRem
        )

        if (_ui.value.isRunning) {
            // Servis "çalışıyor" diyorsa, UI tik’i açık tut.
            maybeStartTicking()
        } else {
            // Duruyorsa UI tik’ini kapat.
            stopTicking()

            // Bitme anıysa bir kez firework yak.
            if (safeRem == 0L && wasRunning) {
                viewModelScope.launch {
                    _ui.value = _ui.value.copy(firework = true)
                    persistNow()
                    delay(1500)
                    _ui.value = _ui.value.copy(firework = false)
                }
            } else {
                persistNow()
            }
        }
    }

    /* ================== UI Etkileşimleri ================== */

    fun onToggle() {
        val u = _ui.value
        val newRunning = if (u.remainingMs == 0L) true else !u.isRunning
        val newRemaining = if (u.remainingMs == 0L) u.startDurationMs else u.remainingMs
        _ui.value = u.copy(isRunning = newRunning, remainingMs = newRemaining)
        persistNow()
        maybeStartTicking()
    }

    fun onReset() {
        val u = _ui.value
        _ui.value = u.copy(isRunning = false, remainingMs = u.startDurationMs, firework = false)
        persistNow()
        stopTicking()
    }

    fun onShowPicker(show: Boolean) {
        _ui.value = _ui.value.copy(showPicker = show)
    }

    fun onApplyDuration(h: Int, m: Int, s: Int) {
        val newMs = (h * 3600L + m * 60L + s) * 1000L
        _ui.value = _ui.value.copy(
            isRunning = false,
            startDurationMs = newMs.coerceAtLeast(0L),
            remainingMs = newMs.coerceAtLeast(0L),
            showPicker = false
        )
        persistNow()
        stopTicking()
    }

    /** Activity/ProcessLifecycle: Arka plana giderken çağır. */
    fun onAppBackground() {
        val u = _ui.value
        val endAt = if (u.isRunning) System.currentTimeMillis() + u.remainingMs else 0L
        repo.write(u.isRunning, u.startDurationMs, u.remainingMs, endAt)
        if (u.isRunning && u.remainingMs > 0L) {
            // Servisi başlat (bildirimde göster, geri sayım servisten sürsün).
            repo.startForegroundService("Geri Sayım", u.startDurationMs, u.remainingMs)
        }
    }

    /** Öne gelince çağır. */
    fun onAppForeground() {
        // Servisi durdur, UI yerel tik döngüsüyle devam etsin.
        repo.stopService()
        restoreFromPrefs()
        maybeStartTicking()
    }

    /* ================== İç tik döngüsü (UI) ================== */

    private fun maybeStartTicking() {
        if (_ui.value.isRunning) {
            if (tickJob?.isActive != true) startLoop()
        } else {
            stopTicking()
        }
    }

    private fun startLoop() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            lastTick = System.currentTimeMillis()
            while (_ui.value.isRunning && _ui.value.remainingMs > 0L) {
                val now = System.currentTimeMillis()
                val delta = now - lastTick
                lastTick = now

                val newRemaining = max(0L, _ui.value.remainingMs - delta)
                _ui.value = _ui.value.copy(remainingMs = newRemaining)

                // Yaklaşık her 1sn’de bir persist et.
                if (newRemaining % 1000L < 25L || newRemaining == 0L) {
                    persistNow()
                }
                delay(16)
            }

            if (_ui.value.remainingMs == 0L) {
                _ui.value = _ui.value.copy(isRunning = false, firework = true)
                persistNow()
                delay(1500)
                _ui.value = _ui.value.copy(firework = false)
            }
        }
    }

    private fun stopTicking() {
        tickJob?.cancel()
        tickJob = null
    }

    /* ================== Persist ================== */

    private fun restoreFromPrefs() {
        val s = repo.read()
        val total = s.totalMs.coerceAtLeast(0L)
        val remaining = s.remainingMs.coerceIn(0L, total)
        _ui.value = _ui.value.copy(
            isRunning = s.running && remaining > 0L,
            startDurationMs = total,
            remainingMs = remaining
        )
    }

    private fun persistNow() {
        val u = _ui.value
        val endAt = if (u.isRunning) System.currentTimeMillis() + u.remainingMs else 0L
        repo.write(u.isRunning, u.startDurationMs, u.remainingMs, endAt)
    }
}
