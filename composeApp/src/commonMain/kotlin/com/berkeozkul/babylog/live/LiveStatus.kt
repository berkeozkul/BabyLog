package com.berkeozkul.babylog.live

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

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
    /** Süt sağmada hedef süre (ms): ilerleme çubuğu bu süreye doğru dolar. */
    val targetMs: Long? = null,
    /** Kayıt bitti: kısa özet ("Sol · 14 dk"); 5 sn gösterilip kapanır, "Geri al" düğmesi taşır. */
    val summary: String? = null,
    /** Aynı anda süren diğer bebeklerin kayıtları (satır satır gösterilir). */
    val rows: List<LiveState> = emptyList(),
) {
    enum class Kind { AWAKE, SLEEP, NURSE, PUMP }
    val paused: Boolean get() = pausedElapsedMs != null
}

/**
 * Birden fazla bebeğin süren kayıtlarını tek canlı yüzeyde toplar.
 * Ana satır (Dynamic Island) en son başlayan kayıttır; diğerleri [LiveState.rows] olur.
 * Kayıt bitince [ended] 5 sn özet gösterir; bu sürede gelen güncellemeler beklemeye alınır.
 */
object LiveHub {
    const val SUMMARY_MS = 5_000L
    private val running = linkedMapOf<String, LiveState>()
    private var summaryUntil = 0L
    private fun nowMs() = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()

    fun publish(babyName: String, state: LiveState?) {
        if (state == null) running.remove(babyName) else running[babyName] = state
        if (nowMs() < summaryUntil) return
        push()
    }

    fun current(): LiveState? {
        val primary = running.values.maxByOrNull { it.startEpochMs } ?: return null
        return primary.copy(rows = running.values.filter { it !== primary }.sortedByDescending { it.startEpochMs })
    }

    private fun push() { runCatching { LiveStatus.update(current()) } }

    fun ended(babyName: String, kind: LiveState.Kind, startEpochMs: Long, summary: String) {
        running.remove(babyName)
        summaryUntil = nowMs() + SUMMARY_MS
        runCatching { LiveStatus.update(LiveState(kind, babyName, startEpochMs, summary = summary)) }
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            kotlinx.coroutines.delay(SUMMARY_MS + 200)
            if (nowMs() >= summaryUntil) push()
        }
    }

    /** "Geri al": özet hemen kalkar, süren kayıt yeniden gösterilir. */
    fun undo(babyName: String, restored: LiveState?) {
        summaryUntil = 0L
        publish(babyName, restored)
    }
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
