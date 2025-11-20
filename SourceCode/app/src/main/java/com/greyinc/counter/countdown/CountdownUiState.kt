package com.greyinc.counter.ui.countdown

data class CountdownUiState(
    val isRunning: Boolean = false,
    val startDurationMs: Long = 60_000L,
    val remainingMs: Long = 60_000L,
    val firework: Boolean = false,
    val showPicker: Boolean = false
) {
    val progress: Float =
        (1f - (remainingMs.toFloat() / startDurationMs.toFloat()).coerceIn(0f, 1f))
}
