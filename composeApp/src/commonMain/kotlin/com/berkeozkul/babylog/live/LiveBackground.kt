package com.berkeozkul.babylog.live

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.ui.formatMinutes
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.coroutines.flow.first
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

const val NURSING_KEY = "nursing_active"
const val NURSING_PAUSED_KEY = "nursing_paused_at"

/**
 * Kilit ekranı / bildirim düğmelerini uygulamayı açmadan uygular (emzirme duraklat/devam, taraf, bitir; uyudu/uyandı).
 * Durum ayarlarda saklanır; Bugün ekranı [tick] değişince yeniden okur.
 */
object LiveBackground {
    var tick by mutableIntStateOf(0)
        private set
    /** Bugün ekranının en son yayınladığı canlı durum (bebek adı vb. için). */
    var lastState: LiveState? = null

    val ACTIONS = setOf("nurse_pause", "nurse_left", "nurse_right", "nurse_end", "wake", "sleep")

    private fun ms(t: LocalDateTime) = t.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
    private fun secs(a: LocalDateTime, b: LocalDateTime) = ((ms(b) - ms(a)) / 1000).coerceAtLeast(0)

    suspend fun handle(repo: Repository, action: String): Boolean {
        if (action !in ACTIONS) return false
        val now = Repository.now()
        val nursing = repo.getSetting(NURSING_KEY)?.takeIf { it.isNotBlank() }?.split("|")?.takeIf { it.size == 2 }
            ?.let { p -> runCatching { LocalDateTime.parse(p[0]) }.getOrNull()?.let { it to p[1] } }
        val pausedAt = repo.getSetting(NURSING_PAUSED_KEY)?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        val name = lastState?.babyName ?: runCatching { repo.babies().first().firstOrNull()?.name }.getOrNull() ?: ""
        var state: LiveState? = lastState
        when (action) {
            "nurse_pause" -> {
                val (start, side) = nursing ?: return false
                if (pausedAt == null) {
                    repo.setSetting(NURSING_PAUSED_KEY, now.toString())
                    state = LiveState(LiveState.Kind.NURSE, name, ms(start), side = side, pausedElapsedMs = ms(now) - ms(start))
                } else {
                    // devam: duraklama süresi kadar başlangıcı ileri al
                    val shifted = kotlinx.datetime.Instant.fromEpochMilliseconds(ms(start) + (ms(now) - ms(pausedAt)))
                        .toLocalDateTime(TimeZone.currentSystemDefault())
                    repo.setSetting(NURSING_KEY, "$shifted|$side")
                    repo.setSetting(NURSING_PAUSED_KEY, "")
                    state = LiveState(LiveState.Kind.NURSE, name, ms(shifted), side = side)
                }
            }
            "nurse_left", "nurse_right" -> {
                val (start, _) = nursing ?: return false
                val side = if (action == "nurse_left") "Sol" else "Sağ"
                repo.setSetting(NURSING_KEY, "$start|$side")
                state = LiveState(LiveState.Kind.NURSE, name, ms(start), side = side, pausedElapsedMs = pausedAt?.let { ms(it) - ms(start) })
            }
            "nurse_end" -> {
                val (start, side) = nursing ?: return false
                val end = pausedAt ?: now
                repo.addEvent("NURSE", "$side · ${formatMinutes((secs(start, end) / 60).toInt().coerceAtLeast(1))}")
                repo.setSetting(NURSING_KEY, ""); repo.setSetting(NURSING_PAUSED_KEY, "")
                state = null
            }
            "sleep", "wake" -> {
                val recent = repo.eventsSince(now.date.minus(DatePeriod(days = 2)).toString())
                    .filter { it.type == "SLEEP" || it.type == "WAKE" }.maxByOrNull { it.at }
                val sleeping = recent?.takeIf { it.type == "SLEEP" && it.detail == null }
                if (action == "sleep") {
                    if (sleeping != null) return true
                    repo.addEvent("SLEEP", null)
                    state = LiveState(LiveState.Kind.SLEEP, name, ms(now))
                } else {
                    sleeping ?: return true
                    val start = runCatching { LocalDateTime.parse(sleeping.at) }.getOrNull()
                    val mins = start?.let { (secs(it, now) / 60).toInt().coerceAtLeast(1) }
                    repo.updateEventDetail(sleeping.id, mins?.let(::formatMinutes))
                    repo.addEvent("WAKE", mins?.let { "Uyku: ${formatMinutes(it)}" })
                    state = null
                }
            }
        }
        lastState = state
        runCatching { LiveStatus.update(state) }
        runCatching { LivePush.broadcast(repo, state, false) }
        tick++
        return true
    }

}
