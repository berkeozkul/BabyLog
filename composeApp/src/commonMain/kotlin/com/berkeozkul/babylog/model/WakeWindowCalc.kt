package com.berkeozkul.babylog.model

import com.berkeozkul.babylog.db.Event
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.minus
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.minutes

object WakeWindowKeys {
    const val MODE = "ww_mode"          // personal | age | custom
    const val CUSTOM = "ww_custom_min"
    const val OFFSET = "ww_offset"      // "<date>|<minutes>"
    const val FAMILY = "ww_family"
    const val NIGHT_SKIP = "ww_night_skip"
    /** Ana sayfada sıradaki uykuyu göster. */
    const val SHOW = "ww_show"
    /** Sessiz saatlerde gönderme. */
    const val QUIET = "ww_quiet"
    /** Yalnızca o geceki nöbetteki kişiye gönder. */
    const val SHIFT = "ww_shift"
}

/** Personal awake stretches (minutes) from the last week's WAKE → SLEEP pairs during the day. */
data class PersonalWake(val minMinutes: Int, val maxMinutes: Int, val samples: Int, val days: Int)

data class WakeWindowResult(
    val wakeAt: LocalDateTime,
    val age: WakeWindow,
    val personal: PersonalWake?,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val usesPersonal: Boolean,
    /** Son 3 günün gündüz ortalama uyanıklığı (dk); kayıt yoksa null. */
    val recentAvg: Int? = null,
    /** Uyanmadan önceki son uykunun süresi (dk). */
    val lastSleepMin: Int? = null,
    /** Son uyku kısa olduğu için pencere kaç dakika erkene çekildi. */
    val shortSleepShift: Int = 0,
)

/** Son [days] günün gündüz WAKE → SLEEP aralıklarının ortalaması. */
fun recentAwakeAverage(events: List<Event>, until: LocalDateTime, days: Int = 3): Int? {
    val from = until.date.minus(DatePeriod(days = days))
    val sorted = events.filter { (it.type == "WAKE" || it.type == "SLEEP") && it.at.take(10) >= from.toString() }.sortedBy { it.at }
    val gaps = sorted.zipWithNext().mapNotNull { (a, b) ->
        if (a.type != "WAKE" || b.type != "SLEEP") return@mapNotNull null
        val wa = runCatching { LocalDateTime.parse(a.at) }.getOrNull() ?: return@mapNotNull null
        val sb = runCatching { LocalDateTime.parse(b.at) }.getOrNull() ?: return@mapNotNull null
        if (wa.hour !in 7..19) return@mapNotNull null
        minutesBetween(wa, sb).takeIf { it in 15..360 }
    }
    return if (gaps.isEmpty()) null else gaps.sum() / gaps.size
}

private fun LocalDateTime.plusMin(m: Int): LocalDateTime =
    toInstant(TimeZone.UTC).plus(m.minutes).toLocalDateTime(TimeZone.UTC)

fun minutesBetween(a: LocalDateTime, b: LocalDateTime): Int =
    ((b.toInstant(TimeZone.UTC) - a.toInstant(TimeZone.UTC)).inWholeMinutes).toInt()

fun personalWake(events: List<Event>): PersonalWake? {
    val sorted = events.filter { it.type == "WAKE" || it.type == "SLEEP" }.sortedBy { it.at }
    val gaps = mutableListOf<Pair<LocalDate, Int>>()
    sorted.zipWithNext().forEach { (a, b) ->
        if (a.type != "WAKE" || b.type != "SLEEP") return@forEach
        val wa = runCatching { LocalDateTime.parse(a.at) }.getOrNull() ?: return@forEach
        val sb = runCatching { LocalDateTime.parse(b.at) }.getOrNull() ?: return@forEach
        if (wa.hour !in 7..19) return@forEach
        val g = minutesBetween(wa, sb)
        if (g in 30..360) gaps += wa.date to g
    }
    val days = gaps.map { it.first }.distinct().size
    if (days < 5 || gaps.size < 5) return null
    val v = gaps.map { it.second }.sorted()
    return PersonalWake(v[(v.size * 0.25).toInt()], v[((v.size - 1) * 0.75).toInt()], v.size, days)
}

fun computeWakeWindow(
    wakeAt: LocalDateTime,
    ageMonths: Int,
    weekEvents: List<Event>,
    mode: String,
    customMinutes: Int,
    offsetMinutes: Int,
): WakeWindowResult {
    val age = wakeWindowForAge(ageMonths)
    val personal = personalWake(weekEvents)
    val ageMid = (age.minMinutes + age.maxMinutes) / 2
    val center = when {
        mode == "custom" -> customMinutes
        mode == "age" || personal == null -> ageMid
        else -> ((personal.minMinutes + personal.maxMinutes) / 2 * 0.7 + ageMid * 0.3).toInt()
    }
    // Son uyku yaşa göre olağan gündüz uykusunun %60'ından kısaysa pencereyi 10 dk erkene çek
    val lastSleep = weekEvents.filter { it.type == "SLEEP" && it.detail != null && it.at < wakeAt.toString() }.maxByOrNull { it.at }
    val lastMin = lastSleep?.detail?.let { d ->
        val h = Regex("(\\d+)\\s*sa").find(d)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val m = Regex("(\\d+)\\s*dk").find(d)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        (h * 60 + m).takeIf { it > 0 }
    }
    val shift = if (mode != "custom" && lastMin != null && lastMin < napLengthForAge(ageMonths) * 0.6) 10 else 0
    val start = wakeAt.plusMin(center - 15 + offsetMinutes - shift)
    return WakeWindowResult(
        wakeAt, age, personal, start, start.plusMin(30), mode == "personal" && personal != null,
        recentAvg = recentAwakeAverage(weekEvents, wakeAt), lastSleepMin = lastMin, shortSleepShift = shift,
    )
}

data class PlannedSleep(val start: LocalDateTime, val end: LocalDateTime?, val night: Boolean)

/** Yaşa göre ortalama gündüz uykusu (dakika). */
fun napLengthForAge(ageMonths: Int): Int = when {
    ageMonths < 3 -> 50
    ageMonths < 6 -> 75
    ageMonths < 9 -> 80
    ageMonths < 12 -> 90
    else -> 100
}

/** Günün geri kalanı için tahmini uyku planı: sıradaki pencereden gece uykusuna kadar. */
fun projectDayPlan(r: WakeWindowResult, ageMonths: Int): List<PlannedSleep> {
    val ww = minutesBetween(r.wakeAt, r.start) + 15
    val nap = napLengthForAge(ageMonths)
    val bedHour = if (ageMonths < 3) 21 else 20
    val out = mutableListOf<PlannedSleep>()
    var sleepAt = r.start.plusMin(15)
    repeat(8) {
        val bedCut = LocalDateTime(sleepAt.date, kotlinx.datetime.LocalTime(bedHour, 0))
        if (sleepAt.date != r.wakeAt.date || sleepAt.plusMin(nap + ww / 2) > bedCut) {
            val bed = when {
                sleepAt < bedCut.plusMin(-60) -> bedCut.plusMin(-30)
                sleepAt > bedCut.plusMin(30) -> bedCut.plusMin(30)
                else -> sleepAt
            }
            out += PlannedSleep(bed, null, true)
            return out
        }
        val end = sleepAt.plusMin(nap)
        out += PlannedSleep(sleepAt, end, false)
        sleepAt = end.plusMin(ww + 10 * out.size.coerceAtMost(3))
    }
    return out
}
