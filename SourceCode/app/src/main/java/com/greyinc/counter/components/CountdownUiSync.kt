// file: com/greyinc/counter/sync/CountdownUiSync.kt
package com.greyinc.counter.components

/**
 * Servisten gelen SNAPSHOT'ı ViewModel'e aktarmak için basit bir köprü.
 * ViewModel yaşam döngüsünde register/unregister eder.
 */
object CountdownUiSync {
    @Volatile
    private var listener: ((remainingMs: Long, totalMs: Long, running: Boolean) -> Unit)? = null

    fun setListener(l: ((Long, Long, Boolean) -> Unit)?) {
        listener = l
    }

    fun deliver(remainingMs: Long, totalMs: Long, running: Boolean) {
        listener?.invoke(remainingMs, totalMs, running)
    }
}
