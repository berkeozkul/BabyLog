package com.berkeozkul.babylog.live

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
    /** Uyku penceresi başlangıç/bitiş (epoch ms) — ilerleme çubuğundaki pencere kutusu için. */
    val windowStartMs: Long? = null,
    val windowEndMs: Long? = null,
    /** Ek satır, örn. "ortalama 1 sa 10 dk". */
    val note: String? = null,
    /** Emzirme duraklatıldıysa o ana kadar geçen süre (ms); sayaç durur. */
    val pausedElapsedMs: Long? = null,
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
        if (com.berkeozkul.babylog.ui.FamilyInviteLink.consume(urlOrAction)) return
        if (urlOrAction.startsWith("voice_text:")) { pending = urlOrAction; return }
        pending = urlOrAction.substringAfterLast('/').substringBefore('?').lowercase().ifBlank { null }
    }
}

/** iOS'ta true: Siri/Kısayollar metinleri ve davranışı için. */
expect val IS_IOS: Boolean
