package com.greyinc.counter.ui.stopwatch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.max

class StopwatchViewModel : ViewModel() {

    private val _ui = MutableStateFlow(StopwatchUiState())
    val ui = _ui.asStateFlow()

    private var tickJob: Job? = null
    private var lastTs = 0L

    fun onStartStop() {
        val u = _ui.value
        if (u.running) {
            _ui.value = u.copy(running = false)
            tickJob?.cancel()
        } else {
            _ui.value = u.copy(running = true)
            startLoop()
        }
    }

    fun onLap() {
        val u = _ui.value
        if (u.running) _ui.value = u.copy(laps = u.laps + u.elapsedMs)
    }

    fun onReset() {
        _ui.value = StopwatchUiState()
        tickJob?.cancel()
    }

    private fun startLoop() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            lastTs = System.currentTimeMillis()
            while (_ui.value.running) {
                val now = System.currentTimeMillis()
                val delta = now - lastTs
                lastTs = now
                _ui.value = _ui.value.copy(elapsedMs = max(0L, _ui.value.elapsedMs + delta))
                delay(16)
            }
        }
    }
}
