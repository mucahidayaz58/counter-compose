package com.greyinc.counter.ui.stopwatch

data class StopwatchUiState(
    val running: Boolean = false,
    val elapsedMs: Long = 0L,
    val laps: List<Long> = emptyList()
)
