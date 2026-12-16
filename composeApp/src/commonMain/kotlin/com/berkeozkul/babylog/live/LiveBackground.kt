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
import kotlinx.datetime.monthsUntil
import kotlinx.coroutines.flow.first
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

const val NURSING_KEY = "nursing_active"
/** Taraf süreleri: "solSn|sağSn|aktifTarafınBaşlangıcı". */
const val NURSING_SIDES_KEY = "nursing_sides"

/** Emzirmede her tarafın biriken süresi (sn) ve aktif tarafın bu bölümünün başlangıcı. */
data class NursingSides(val sol: Long, val sag: Long, val segStart: LocalDateTime) {
    fun of(side: String) = if (side == "Sol") sol else sag
    fun plus(side: String, secs: Long) = if (side == "Sol") copy(sol = sol + secs) else copy(sag = sag + secs)
    fun encode() = "$sol|$sag|$segStart"
    companion object {
        suspend fun read(repo: Repository, start: LocalDateTime): NursingSides =
            repo.getSetting(NURSING_SIDES_KEY)?.split("|")?.takeIf { it.size == 3 }?.let { p ->
                val seg = runCatching { LocalDateTime.parse(p[2]) }.getOrNull() ?: return@let null
                NursingSides(p[0].toLongOrNull() ?: 0, p[1].toLongOrNull() ?: 0, seg)
            } ?: NursingSides(0, 0, start)
    }
}

/** "Sol 8 · Sağ 5 dakika" — "dk" kullanılmaz ki toplam süre ayrıştırması bozulmasın. */
/**
 * Emzirmenin hangi memeden bittiği: "… · Sağ memeden bitti" ifadesi, yoksa kaydın başındaki taraf,
 * o da yoksa metinde geçen taraf. Bir sonraki emzirme diğer memeden önerilir.
 */
fun nurseEndSide(detail: String?): String? {
    val d = detail ?: return null
    Regex("(Sol|Sağ) memeden bitti").find(d)?.let { return it.groupValues[1] }
    val first = d.substringBefore("·").trim()
    if (first == "Sol" || first == "Sağ") return first
    return when { d.contains("Sağ") -> "Sağ"; d.contains("Sol") -> "Sol"; else -> null }
}

fun nursingSplitText(sol: Long, sag: Long): String? {
    val a = (sol / 60).toInt(); val b = (sag / 60).toInt()
    return if (a == 0 || b == 0) null else "Sol $a · Sağ $b dakika"
}
const val NURSING_PAUSED_KEY = "nursing_paused_at"
/** Süren süt sağma: "başlangıç|hedefDakika". */
const val PUMP_KEY = "pump_active"
/** Son biten kaydın geri alınması için: "tür|olayId|önceki ayar değeri|ek olayId". */
private const val UNDO_KEY = "live_undo"

/**
 * Kilit ekranı / bildirim düğmelerini uygulamayı açmadan uygular (emzirme duraklat/devam, taraf, bitir; uyudu/uyandı).
 * Durum ayarlarda saklanır; Bugün ekranı [tick] değişince yeniden okur.
 */
object LiveBackground {
    var tick by mutableIntStateOf(0)
        private set
    /** Bugün ekranının en son yayınladığı canlı durum (bebek adı vb. için). */
    var lastState: LiveState? = null

    /** Eşitlemeyle başka telefondan canlı durum geldiğinde ekranı yeniden okut. */
    fun refresh() { tick++ }

    /**
     * Ekran açık olmasa da (sessiz push / arka plan eşitleme) diğer telefondan gelen
     * değişikliğe göre kilit ekranı kartını günceller: uyku, emzirme, süt sağma ya da kapat.
     */
    suspend fun recompute(repo: Repository) {
        runCatching {
            val name = lastState?.babyName ?: repo.babies().first().firstOrNull()?.name ?: ""
            val now = Repository.now()
            val sleeping = repo.eventsSince(now.date.minus(DatePeriod(days = 2)).toString())
                .filter { it.type == "SLEEP" || it.type == "WAKE" }.maxByOrNull { it.at }
                ?.takeIf { it.type == "SLEEP" && it.detail == null }
            val nursing = repo.getSetting(NURSING_KEY)?.takeIf { it.isNotBlank() }?.split("|")?.takeIf { it.size == 2 }
                ?.let { p -> runCatching { LocalDateTime.parse(p[0]) }.getOrNull()?.let { it to p[1] } }
            val pausedAt = repo.getSetting(NURSING_PAUSED_KEY)?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
            val pump = repo.getSetting(PUMP_KEY)?.takeIf { it.isNotBlank() }?.split("|")?.takeIf { it.size == 2 }
                ?.let { p -> runCatching { LocalDateTime.parse(p[0]) }.getOrNull()?.let { t -> p[1].toIntOrNull()?.let { t to it } } }
            val state = when {
                sleeping != null -> runCatching { LocalDateTime.parse(sleeping.at) }.getOrNull()?.let { LiveState(LiveState.Kind.SLEEP, name, ms(it)) }
                nursing != null -> {
                    val sd = NursingSides.read(repo, nursing.first)
                    LiveState(
                        LiveState.Kind.NURSE, name, ms(nursing.first), side = nursing.second,
                        pausedElapsedMs = pausedAt?.let { ms(it) - ms(nursing.first) },
                        note = "sides:${sd.sol}|${sd.sag}|${ms(sd.segStart)}",
                    )
                }
                pump != null -> LiveState(LiveState.Kind.PUMP, name, ms(pump.first), targetMs = pump.second * 60_000L, note = "Hedef ${formatMinutes(pump.second)}")
                // Uyku az önce bittiyse "uyanık" kartı; aksi halde mevcut uyanık kartı korunur.
                lastState?.kind == LiveState.Kind.SLEEP -> repo.lastEventOfType("WAKE")?.let { w ->
                    runCatching { LocalDateTime.parse(w.at) }.getOrNull()?.let { awakeState(repo, name, it) }
                }
                lastState?.kind == LiveState.Kind.AWAKE -> lastState
                else -> null
            }
            if (state?.kind == lastState?.kind && state?.startEpochMs == lastState?.startEpochMs && state?.side == lastState?.side &&
                state?.pausedElapsedMs == lastState?.pausedElapsedMs && state?.note == lastState?.note) return@runCatching
            lastState = state
            tick++
            LiveHub.publish(name, state)
        }
    }

    val ACTIONS = setOf("nurse_pause", "nurse_left", "nurse_right", "nurse_end", "wake", "sleep", "live_undo", "feed")

    private fun ms(t: LocalDateTime) = t.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
    private fun secs(a: LocalDateTime, b: LocalDateTime) = ((ms(b) - ms(a)) / 1000).coerceAtLeast(0)

    /** Uyanış anından hesaplanan uyanıklık penceresiyle "uyanık" kartı. */
    suspend fun awakeState(repo: Repository, name: String, wakeAt: LocalDateTime): LiveState? = runCatching {
        val baby = repo.baby().first() ?: return@runCatching null
        val age = runCatching { kotlinx.datetime.LocalDate.parse(baby.birthDate.take(10)).let { b -> b.monthsUntil(wakeAt.date) } }.getOrDefault(0)
        val r = com.berkeozkul.babylog.model.computeWakeWindow(
            wakeAt, age, repo.eventsSince(wakeAt.date.minus(DatePeriod(days = 7)).toString()),
            repo.getSetting(com.berkeozkul.babylog.model.WakeWindowKeys.MODE) ?: "personal",
            repo.getSetting(com.berkeozkul.babylog.model.WakeWindowKeys.CUSTOM)?.toIntOrNull() ?: 105,
            with(com.berkeozkul.babylog.ui.WakeOffsetAccess) { repo.offset() },
        )
        fun hm(t: LocalDateTime) = "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
        LiveState(LiveState.Kind.AWAKE, name.ifEmpty { baby.name }, ms(r.wakeAt), hm(r.start), hm(r.end), windowStartMs = ms(r.start), windowEndMs = ms(r.end))
    }.getOrNull()

    suspend fun handle(repo: Repository, action: String): Boolean {
        if (action !in ACTIONS) return false
        val now = Repository.now()
        val nursing = repo.getSetting(NURSING_KEY)?.takeIf { it.isNotBlank() }?.split("|")?.takeIf { it.size == 2 }
            ?.let { p -> runCatching { LocalDateTime.parse(p[0]) }.getOrNull()?.let { it to p[1] } }
        val pausedAt = repo.getSetting(NURSING_PAUSED_KEY)?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        val name = lastState?.babyName ?: runCatching { repo.babies().first().firstOrNull()?.name }.getOrNull() ?: ""
        var state: LiveState? = lastState
        var summary: Pair<LiveState.Kind, String>? = null
        var summaryStart = 0L
        when (action) {
            "live_undo" -> {
                val u = repo.getSetting(UNDO_KEY)?.split("|")?.takeIf { it.size == 4 } ?: return false
                repo.setSetting(UNDO_KEY, "")
                u[1].toLongOrNull()?.let { repo.deleteEvent(it) }
                when (u[0]) {
                    "NURSE" -> {
                        val p = u[2].split("~")
                        repo.setSetting(NURSING_KEY, p.joinToString("|"))
                        state = runCatching { LocalDateTime.parse(p[0]) }.getOrNull()?.let { LiveState(LiveState.Kind.NURSE, name, ms(it), side = p.getOrNull(1)) }
                    }
                    "SLEEP" -> {
                        u[3].toLongOrNull()?.let { repo.updateEventDetail(it, null) }
                        state = runCatching { LocalDateTime.parse(u[2]) }.getOrNull()?.let { LiveState(LiveState.Kind.SLEEP, name, ms(it)) }
                    }
                }
                lastState = state
                tick++
                LiveHub.undo(name, state)
                runCatching { LivePush.broadcast(repo, state, false) }
                return true
            }
            "feed" -> {
                // Kilit ekranı "Süt": son miktarla tek dokunuş kayıt; kart olduğu gibi kalır.
                val ml = Regex("(\\d+)\\s*ml").find(repo.lastEventOfType("FEED")?.detail ?: "")?.groupValues?.get(1)
                repo.addEvent("FEED", ml?.let { "$it ml" })
            }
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
                    val sd = NursingSides.read(repo, start)
                    val seg = kotlinx.datetime.Instant.fromEpochMilliseconds(ms(sd.segStart) + (ms(now) - ms(pausedAt))).toLocalDateTime(TimeZone.currentSystemDefault())
                    repo.setSetting(NURSING_SIDES_KEY, sd.copy(segStart = seg).encode())
                    state = LiveState(LiveState.Kind.NURSE, name, ms(shifted), side = side)
                }
            }
            "nurse_left", "nurse_right" -> {
                val (start, cur) = nursing ?: return false
                val side = if (action == "nurse_left") "Sol" else "Sağ"
                if (side != cur) {
                    val sd = NursingSides.read(repo, start)
                    val segEnd = pausedAt ?: now
                    repo.setSetting(NURSING_SIDES_KEY, sd.plus(cur, secs(sd.segStart, segEnd)).copy(segStart = segEnd).encode())
                }
                repo.setSetting(NURSING_KEY, "$start|$side")
                state = LiveState(LiveState.Kind.NURSE, name, ms(start), side = side, pausedElapsedMs = pausedAt?.let { ms(it) - ms(start) })
            }
            "nurse_end" -> {
                val (start, side) = nursing ?: return false
                val end = pausedAt ?: now
                // 1 dakikadan kısa emzirme kaydedilmez
                if (secs(start, end) < 60) {
                    repo.setSetting(NURSING_KEY, ""); repo.setSetting(NURSING_PAUSED_KEY, ""); repo.setSetting(NURSING_SIDES_KEY, "")
                    lastState = null; LiveHub.publish(name, null); tick++
                    return true
                }
                val sd = NursingSides.read(repo, start).let { it.plus(side, secs(it.segStart, end)) }
                repo.setSetting(NURSING_SIDES_KEY, "")
                val detail = "$side · ${formatMinutes((secs(start, end) / 60).toInt().coerceAtLeast(1))}" +
                    (nursingSplitText(sd.sol, sd.sag)?.let { " · $it" } ?: "") + " · $side memeden bitti"
                repo.addEvent("NURSE", detail)
                val id = repo.lastEventOfType("NURSE")?.id
                repo.setSetting(UNDO_KEY, "NURSE|${id ?: ""}|$start~$side|")
                repo.setSetting(NURSING_KEY, ""); repo.setSetting(NURSING_PAUSED_KEY, "")
                state = null
                summary = LiveState.Kind.NURSE to "Emzirme bitti · $detail"; summaryStart = ms(start)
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
                    // 1 dakikadan kısa uyku sayılmaz: kayıt silinir
                    if (start != null && secs(start, now) < 60) {
                        repo.deleteEvent(sleeping.id)
                        lastState = null; LiveHub.publish(name, null); tick++
                        return true
                    }
                    val mins = start?.let { (secs(it, now) / 60).toInt().coerceAtLeast(1) }
                    repo.updateEventDetail(sleeping.id, mins?.let(::formatMinutes))
                    repo.addEvent("WAKE", mins?.let { "Uyku: ${formatMinutes(it)}" })
                    val wakeId = repo.lastEventOfType("WAKE")?.id
                    repo.setSetting(UNDO_KEY, "SLEEP|${wakeId ?: ""}|${sleeping.at}|${sleeping.id}")
                    // Uyku bitti: kart "uyanık" durumuna döner (özetle kapanmaz).
                    state = awakeState(repo, name, now)
                }
            }
        }
        lastState = state
        // Ekran hemen güncellensin; kilit ekranı ve diğer cihazlara bildirim (ağ) arkadan gelir.
        tick++
        val sm = summary
        if (sm != null) LiveHub.ended(name, sm.first, summaryStart, sm.second) else LiveHub.publish(name, state)
        runCatching { LivePush.broadcast(repo, state, false) }
        return true
    }

}
