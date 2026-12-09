package com.berkeozkul.babylog.model

import com.berkeozkul.babylog.db.Event
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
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
)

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
    val start = wakeAt.plusMin(center - 15 + offsetMinutes)
    return WakeWindowResult(wakeAt, age, personal, start, start.plusMin(30), mode == "personal" && personal != null)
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
