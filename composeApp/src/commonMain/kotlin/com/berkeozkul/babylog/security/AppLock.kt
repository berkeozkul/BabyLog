package com.berkeozkul.babylog.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.time.TimeSource

/** Uygulama kilidi durumu: arka planda 1 dakikadan uzun kalınca yeniden kilitlenir. */
object AppLock {
    /** true: kilit ekranı gösterilmeli (ayar açıksa). */
    val locked = MutableStateFlow(true)
    /** Anne bölümü bu oturumda açıldı mı? */
    val momUnlocked = MutableStateFlow(false)
    private var backgroundAt: TimeSource.Monotonic.ValueTimeMark? = null
    private const val GRACE_SECONDS = 60

    fun onBackground() { backgroundAt = TimeSource.Monotonic.markNow() }

    fun onForeground() {
        val at = backgroundAt ?: return
        backgroundAt = null
        if (at.elapsedNow().inWholeSeconds >= GRACE_SECONDS) {
            locked.value = true
            momUnlocked.value = false
        }
    }
}
