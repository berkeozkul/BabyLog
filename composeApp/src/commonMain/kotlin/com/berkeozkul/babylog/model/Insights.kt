package com.berkeozkul.babylog.model

import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.ui.parseMinutes
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.minutes

private fun LocalDateTime.plusMinutes(m: Int): LocalDateTime =
    toInstant(TimeZone.UTC).plus(m.minutes).toLocalDateTime(TimeZone.UTC)

// ---------------------------------------------------------------------------
// 7 · İlaç zamanlayıcısı
// ---------------------------------------------------------------------------

/** A MED record ("Parasetamol · 2,5 ml · her 6 sa") and when the next dose may be given. */
data class MedDose(val name: String, val dose: String, val at: LocalDateTime, val intervalHours: Int, val remind: Boolean = true) {
    val nextAt: LocalDateTime get() = at.plusMinutes(intervalHours * 60)
}

fun parseMedDose(e: Event): MedDose? {
    if (e.type != "MED") return null
    val parts = e.detail?.split("·")?.map { it.trim() } ?: return null
    val hours = parts.firstNotNullOfOrNull { Regex("""her (\d+) sa""").find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: return null
    val at = runCatching { LocalDateTime.parse(e.at) }.getOrNull() ?: return null
    return MedDose(parts.first(), parts.getOrNull(1).orEmpty(), at, hours, parts.none { it == "sessiz" })
}

/** Latest dose per medicine whose next dose is still ahead or overdue by less than 12 hours. */
fun activeMedDoses(meds: List<Event>, now: LocalDateTime): List<MedDose> =
    meds.mapNotNull(::parseMedDose)
        .groupBy { it.name.lowercase() }
        .map { (_, list) -> list.maxBy { it.at } }
        .filter { minutesBetween(it.nextAt, now) < 12 * 60 }
        .sortedBy { it.nextAt }

// ---------------------------------------------------------------------------
// 5 · Örüntü uyarıları
// ---------------------------------------------------------------------------

/** id: gizleme anahtarı · short: "gizlendi" bildiriminde görünen kısa ad · icon: sleep | day | feed | diaper */
data class Insight(val id: String, val title: String, val body: String, val icon: String, val short: String)

/** Kaç farklı günde kayıt var (örüntü için en az 5 gerekir). */
fun recordedDays(events: List<Event>): Int = events.map { it.at.take(10) }.distinct().size

private fun hhmm(min: Int): String {
    val m = ((min % 1440) + 1440) % 1440
    return "${(m / 60).toString().padStart(2, '0')}:${(m % 60).toString().padStart(2, '0')}"
}

private fun fmtMin(min: Int): String = when {
    min < 60 -> "$min dk"
    min % 60 == 0 -> "${min / 60} sa"
    else -> "${min / 60} sa ${min % 60} dk"
}

fun patternInsights(events: List<Event>, today: LocalDate, ageMonths: Int): List<Insight> {
    val out = mutableListOf<Insight>()
    val parsed = events.mapNotNull { e -> runCatching { LocalDateTime.parse(e.at) }.getOrNull()?.let { e to it } }

    // Tekrarlayan gece uyanması: son 3 gecenin her birinde 00–06 arası, birbirine 45 dk yakın uyanış
    val nights = (0..2).map { today.minus(DatePeriod(days = it)) }
    val nightWakes = nights.map { d ->
        parsed.filter { (e, t) -> e.type == "WAKE" && t.date == d && t.hour in 0..5 }.map { it.second.hour * 60 + it.second.minute }
    }
    if (nightWakes.all { it.isNotEmpty() }) {
        val common = nightWakes.first().firstOrNull { m -> nightWakes.drop(1).all { day -> day.any { kotlin.math.abs(it - m) <= 45 } } }
        if (common != null) {
            val picks = listOf(common) + nightWakes.drop(1).map { day -> day.minBy { kotlin.math.abs(it - common) } }
            val around = (picks.average().toInt() + 15) / 30 * 30
            out += Insight(
                "night_wake", "Son 3 gecedir ${hhmm(around)} civarı uyanıyor",
                "Uyanma saati ${hhmm(picks.min() / 10 * 10)} – ${hhmm((picks.max() + 9) / 10 * 10)} arasında. Doktor sorularınıza ekleyebilirsiniz.",
                "sleep", "${hhmm(around)} uyanması",
            )
        }
    }

    // Gündüz uykusu: bu hafta vs geçen hafta (günlük ortalama)
    fun daySleep(from: LocalDate, to: LocalDate) = parsed
        .filter { (e, t) -> e.type == "SLEEP" && t.date >= from && t.date <= to && t.hour in 7..19 }
        .sumOf { parseMinutes(it.first.detail) } / 7
    val thisWeek = daySleep(today.minus(DatePeriod(days = 6)), today)
    val lastWeek = daySleep(today.minus(DatePeriod(days = 13)), today.minus(DatePeriod(days = 7)))
    if (lastWeek >= 45 && thisWeek < lastWeek * 0.85) {
        val pct = ((1 - thisWeek.toDouble() / lastWeek) * 100).toInt()
        out += Insight(
            "day_sleep", "Gündüz uykusu bu hafta %$pct azaldı",
            "Günlük ortalama ${fmtMin(lastWeek)} → ${fmtMin(thisWeek)}.",
            "day", "gündüz uykusu",
        )
    }

    // Beslenme sıklığı: son 3 gün vs önceki 4 gün (günlük)
    fun feeds(from: LocalDate, to: LocalDate) = parsed.count { (e, t) -> e.type in setOf("NURSE", "FEED") && t.date >= from && t.date <= to }
    val recent = feeds(today.minus(DatePeriod(days = 2)), today) / 3.0
    val before = feeds(today.minus(DatePeriod(days = 6)), today.minus(DatePeriod(days = 3))) / 4.0
    if (before >= 4 && recent >= before * 1.2) {
        val r = kotlin.math.round(recent).toInt(); val b = kotlin.math.round(before).toInt()
        out += Insight(
            "feed_up", "Son günlerde daha sık besleniyor",
            "Günde $b → $r kez." + if (ageMonths > 0) " $ageMonths. ay civarı büyüme atağıyla ilişkili olabilir." else " Büyüme atağıyla ilişkili olabilir.",
            "feed", "sık beslenme",
        )
    }

    // Bez: akşam olmasına rağmen belirgin az bez
    val wetToday = parsed.count { (e, t) -> e.type == "DIAPER" && t.date == today }
    val wetAvg = parsed.count { (e, t) -> e.type == "DIAPER" && t.date < today && t.date >= today.minus(DatePeriod(days = 7)) } / 7.0
    val lastHour = parsed.filter { it.second.date == today }.maxOfOrNull { it.second }?.hour ?: 0
    if (wetAvg >= 5 && lastHour >= 18 && wetToday < wetAvg * 0.5) {
        out += Insight(
            "diaper_low", "Bugün bez sayısı her zamankinden az",
            "Bugün $wetToday, haftalık ortalama ${wetAvg.toInt()}. Kayıt eksik değilse sıvı alımını takip edin.",
            "diaper", "az bez",
        )
    }
    return out
}

// ---------------------------------------------------------------------------
// 6 · Büyüme atağı ve gelişim dönemleri takvimi
// ---------------------------------------------------------------------------

/** Gün cinsinden aralık; [label] takvimdeki üst başlık ("6. HAFTA", "4. AY"). */
data class GrowthPhase(val startDay: Int, val endDay: Int, val label: String, val title: String, val body: String, val cardBody: String = body)

val GROWTH_PHASES = listOf(
    GrowthPhase(7, 10, "7–10. GÜN", "1. hafta atağı", "Sık beslenme, kısa uykular."),
    GrowthPhase(14, 24, "2–3. HAFTA", "Büyüme atağı", "İştah artar, daha huysuz olabilir."),
    GrowthPhase(39, 46, "6. HAFTA", "Büyüme atağı", "Daha sık emme ve kucak isteği."),
    GrowthPhase(84, 95, "3. AY", "Büyüme atağı", "Kısa süreli beslenme artışı.",
        "Bu dönemde kısa süreli beslenme artışı olabilir. Her bebek farklıdır."),
    GrowthPhase(120, 148, "4. AY", "Uyku düzeni değişimi", "Gece uyanmaları artabilir; birkaç hafta sürebilir.",
        "Bu dönemde gece uyanmaları artabilir ve birkaç hafta sürebilir. Her bebek farklıdır."),
    GrowthPhase(175, 190, "6. AY", "Büyüme atağı", "Ek gıdaya geçişle aynı döneme denk gelebilir.",
        "Bu dönemde iştah artabilir; ek gıdaya geçişle aynı döneme denk gelebilir. Her bebek farklıdır."),
    GrowthPhase(265, 285, "9. AY", "Hareket dönemi", "Emekleme, ayakta durma denemeleri.",
        "Emekleme ve ayakta durma denemeleri uykuyu etkileyebilir. Her bebek farklıdır."),
    GrowthPhase(355, 375, "12. AY", "Büyüme atağı", "İlk adımlar civarı.",
        "İlk adımlar civarı iştah ve uyku dalgalanabilir. Her bebek farklıdır."),
)

enum class PhaseWhen { PAST, NOW, NEXT }

fun phaseWhen(p: GrowthPhase, ageDays: Int) = when {
    ageDays > p.endDay -> PhaseWhen.PAST
    ageDays >= p.startDay -> PhaseWhen.NOW
    else -> PhaseWhen.NEXT
}

fun ageInDays(birth: LocalDate, today: LocalDate) = today.toEpochDays() - birth.toEpochDays()

/** Bugün kartı: şu anki dönem, yoksa 14 gün içinde başlayacak olan. */
fun currentOrSoonPhase(birth: LocalDate, today: LocalDate): GrowthPhase? {
    val d = ageInDays(birth, today)
    return GROWTH_PHASES.firstOrNull { d in it.startDay..it.endDay }
        ?: GROWTH_PHASES.firstOrNull { it.startDay > d && it.startDay - d <= 14 }
}

fun phaseStart(birth: LocalDate, p: GrowthPhase): LocalDate = birth.plus(DatePeriod(days = p.startDay))
fun phaseEnd(birth: LocalDate, p: GrowthPhase): LocalDate = birth.plus(DatePeriod(days = p.endDay))
