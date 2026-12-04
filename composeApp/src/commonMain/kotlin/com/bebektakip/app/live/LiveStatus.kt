package com.bebektakip.app.live

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What the lock screen / Dynamic Island should show right now. */
data class LiveState(
    val kind: Kind,
    val babyName: String,
    /** Epoch ms the running clock counts from (wake time, sleep start, nursing start). */
    val startEpochMs: Long,
    val windowStart: String? = null,
    val windowEnd: String? = null,
    val side: String? = null,
) {
    enum class Kind { AWAKE, SLEEP, NURSE }
}

/** Platform live surface: iOS Live Activity + Dynamic Island, Android ongoing notification. null clears it. */
expect object LiveStatus {
    fun update(state: LiveState?)
}

/** Actions coming from a live surface or widget ("sleep", "wake", "nurse_end", "nurse", "diaper", ...). */
object DeepLinks {
    var pending by mutableStateOf<String?>(null)

    /** Accepts "babylog://add/sleep" style URLs or a bare action. */
    fun handle(urlOrAction: String) {
        pending = urlOrAction.substringAfterLast('/').substringBefore('?').lowercase().ifBlank { null }
    }
}
