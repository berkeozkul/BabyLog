package com.bebektakip.app.model

import com.bebektakip.app.db.Event
import com.bebektakip.app.ui.parseMinutes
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
data class MedDose(val name: String, val dose: String, val at: LocalDateTime, val intervalHours: Int) {
    val nextAt: LocalDateTime get() = at.plusMinutes(intervalHours * 60)
}

fun parseMedDose(e: Event): MedDose? {
    if (e.type != "MED") return null
    val parts = e.detail?.split("·")?.map { it.trim() } ?: return null
    val hours = parts.firstNotNullOfOrNull { Regex("""her (\d+) sa""").find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: return null
    val at = runCatching { LocalDateTime.parse(e.at) }.getOrNull() ?: return null
    return MedDose(parts.first(), parts.getOrNull(1).orEmpty(), at, hours)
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

data class Insight(val title: String, val body: String, val kind: String)

fun patternInsights(events: List<Event>, today: LocalDate): List<Insight> {
    val out = mutableListOf<Insight>()
    val parsed = events.mapNotNull { e -> runCatching { LocalDateTime.parse(e.at) }.getOrNull()?.let { e to it } }

    // Tekrarlayan gece uyanması: son 3 gecenin her birinde 00–06 arası, birbirine 45 dk yakın uyanış
    val nights = (1..3).map { today.minus(DatePeriod(days = it - 1)) }
    val nightWakes = nights.map { d ->
        parsed.filter { (e, t) -> e.type == "WAKE" && t.date == d && t.hour in 0..5 }.map { it.second.hour * 60 + it.second.minute }
    }
    if (nightWakes.all { it.isNotEmpty() }) {
        val first = nightWakes.first()
        val common = first.firstOrNull { m -> nightWakes.drop(1).all { day -> day.any { kotlin.math.abs(it - m) <= 45 } } }
        if (common != null) {
            val avg = (listOf(common) + nightWakes.drop(1).map { day -> day.minBy { kotlin.math.abs(it - common) } }).average().toInt()
            val hh = (avg / 60).toString().padStart(2, '0'); val mm = (avg % 60 / 15 * 15).toString().padStart(2, '0')
            out += Insight(
                "Son 3 gecedir $hh:$mm civarı uyanıyor",
                "Bu saatten biraz önce bez kontrolü ya da oda sıcaklığına bakmayı deneyebilirsiniz.",
                "sleep",
            )
        }
    }

    // Gündüz uykusu bu hafta vs geçen hafta
    fun daySleep(from: LocalDate, to: LocalDate) = parsed
        .filter { (e, t) -> e.type == "SLEEP" && t.date >= from && t.date <= to && t.hour in 7..19 }
        .sumOf { parseMinutes(it.first.detail) }
    val thisWeek = daySleep(today.minus(DatePeriod(days = 6)), today)
    val lastWeek = daySleep(today.minus(DatePeriod(days = 13)), today.minus(DatePeriod(days = 7)))
    if (lastWeek >= 300 && thisWeek < lastWeek * 0.8) {
        val pct = ((1 - thisWeek.toDouble() / lastWeek) * 100).toInt()
        out += Insight(
            "Gündüz uykusu bu hafta %$pct azaldı",
            "Uyku düzenindeki geçici değişiklikler gelişim dönemlerinde sık görülür. Uyku penceresini kaçırmamaya çalışın.",
            "sleep",
        )
    }

    // Beslenme sıklığı: son 3 gün vs önceki 4 gün
    fun feeds(from: LocalDate, to: LocalDate) = parsed.count { (e, t) -> e.type in setOf("NURSE", "FEED") && t.date >= from && t.date <= to }
    val recent = feeds(today.minus(DatePeriod(days = 2)), today) / 3.0
    val before = feeds(today.minus(DatePeriod(days = 6)), today.minus(DatePeriod(days = 3))) / 4.0
    if (before >= 4 && recent >= before * 1.25) {
        out += Insight(
            "Son günlerde daha sık besleniyor",
            "Günde ortalama ${before.toInt()} yerine ${recent.toInt()} beslenme. Büyüme ataklarında bu sık görülür ve birkaç gün sürer.",
            "nurse",
        )
    }

    // Bez: bugün belirgin az ıslak bez
    val wetToday = parsed.count { (e, t) -> e.type == "DIAPER" && t.date == today }
    val wetAvg = parsed.count { (e, t) -> e.type == "DIAPER" && t.date < today && t.date >= today.minus(DatePeriod(days = 7)) } / 7.0
    val nowHour = parsed.maxOfOrNull { it.second }?.hour ?: 0
    if (wetAvg >= 5 && nowHour >= 18 && wetToday < wetAvg * 0.5) {
        out += Insight(
            "Bugün bez sayısı her zamankinden az",
            "Bugün $wetToday bez, haftalık ortalama ${wetAvg.toInt()}. Kayıt eksik değilse sıvı alımını takip edin; 6 saatten uzun ıslak bez olmazsa doktorunuza danışın.",
            "diaper",
        )
    }
    return out
}

// ---------------------------------------------------------------------------
// 6 · Büyüme atağı ve gelişim dönemleri takvimi
// ---------------------------------------------------------------------------

data class GrowthPhase(val startWeek: Int, val endWeek: Int, val title: String, val body: String, val growthSpurt: Boolean)

val GROWTH_PHASES = listOf(
    GrowthPhase(1, 3, "İlk büyüme atağı", "Sık beslenme isteği ve huzursuzluk normal olabilir; genelde 2–3 gün sürer.", true),
    GrowthPhase(5, 6, "Duyuların keskinleşmesi", "Çevresini daha çok fark eder; daha fazla ağlama ve kucak isteği görülebilir.", false),
    GrowthPhase(6, 7, "6. hafta büyüme atağı", "Beslenme sıklığı artabilir, uykular kısalabilir.", true),
    GrowthPhase(8, 9, "Örüntüleri fark etme", "Elleriyle, seslerle ilgilenmeye başlar; kısa süreli huysuzluk olabilir.", false),
    GrowthPhase(12, 13, "3. ay büyüme atağı", "Gece beslenmeleri yeniden artabilir.", true),
    GrowthPhase(15, 19, "4. ay uyku değişimi", "Uyku döngüsü yetişkine benzemeye başlar; gece uyanmaları artabilir.", false),
    GrowthPhase(23, 26, "6. ay büyüme atağı", "Ek gıdaya geçiş dönemiyle örtüşür; iştah ve uyku dalgalanabilir.", true),
    GrowthPhase(34, 37, "Ayrılık kaygısı", "Sizden ayrılınca huzursuzlanabilir; bu sağlıklı bağlanmanın işaretidir.", false),
    GrowthPhase(39, 40, "9. ay büyüme atağı", "Hareketlilik arttıkça iştah ve uyku değişebilir.", true),
    GrowthPhase(44, 47, "Emekleme ve ayağa kalkma", "Yeni beceriler gece uyanmalarına yol açabilir.", false),
    GrowthPhase(51, 55, "1 yaş dönemi", "İlk adımlar ve kelimeler; gündüz uykusu azalmaya başlayabilir.", false),
)

data class PhaseStatus(val phase: GrowthPhase, val current: Boolean, val startsInDays: Int)

/** Current phase (if any) and the next one, by the baby's age in days. */
fun growthPhaseStatus(birth: LocalDate, today: LocalDate): List<PhaseStatus> {
    val ageDays = today.toEpochDays() - birth.toEpochDays()
    val current = GROWTH_PHASES.filter { ageDays in it.startWeek * 7..(it.endWeek * 7 + 6) }.map { PhaseStatus(it, true, 0) }
    val next = GROWTH_PHASES.firstOrNull { it.startWeek * 7 > ageDays }?.let { PhaseStatus(it, false, it.startWeek * 7 - ageDays) }
    return current + listOfNotNull(next)
}

fun phaseStartDate(birth: LocalDate, p: GrowthPhase): LocalDate = birth.plus(DatePeriod(days = p.startWeek * 7))
