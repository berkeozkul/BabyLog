package com.berkeozkul.babylog.report

import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.DoctorItem
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.db.Growth
import com.berkeozkul.babylog.model.GrowthMetric
import com.berkeozkul.babylog.model.Sex
import com.berkeozkul.babylog.model.VACCINE_SCHEDULE
import com.berkeozkul.babylog.model.whoPercentile
import com.berkeozkul.babylog.ui.parseMinutes
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.periodUntil
import kotlinx.datetime.plus

data class ReportSections(
    val growth: Boolean = true, val feed: Boolean = true, val sleep: Boolean = true,
    val health: Boolean = true, val vaccines: Boolean = true, val questions: Boolean = true,
)

data class ReportInput(
    val baby: Baby,
    val from: LocalDate,
    val to: LocalDate,
    val events: List<Event>,          // aralıktaki tüm olaylar
    val growth: List<Growth>,         // tüm ölçümler
    val vaccinesDone: Map<String, String>, // key → tarih
    val doctorItems: List<DoctorItem>,
    val today: LocalDate,
)

private val TR_MONTHS = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
private fun d(x: LocalDate) = "${x.dayOfMonth} ${TR_MONTHS[x.monthNumber - 1]} ${x.year}"
private fun dm(x: LocalDate) = "${x.dayOfMonth} ${TR_MONTHS[x.monthNumber - 1]}"
private fun fmt1(v: Double) = ((kotlin.math.round(v * 10)).toLong()).let { "${it / 10},${it % 10}" }
private fun fmt2(v: Double) = ((kotlin.math.round(v * 100)).toLong()).let { "${it / 100},${(it % 100).toString().padStart(2, '0')}" }
private fun hm(min: Int) = if (min >= 60) "${min / 60} sa ${(min % 60).toString().padStart(2, '0')} dk" else "$min dk"

fun ReportInput.growthInRange() = growth.filter { runCatching { LocalDate.parse(it.date) }.getOrNull()?.let { d -> d in from..to } == true }
fun ReportInput.healthEvents() = events.filter { it.type == "TEMP" || it.type == "MED" }.sortedBy { it.at }
fun ReportInput.questions() = doctorItems.filter { it.kind == "QUESTION" && it.done == 0L }
fun ReportInput.overdueVaccines(): List<Pair<String, LocalDate>> {
    val birth = LocalDate.parse(baby.birthDate)
    return VACCINE_SCHEDULE.filter { it.key !in vaccinesDone }
        .map { it.name to birth.plus(DatePeriod(months = it.monthDue)) }
        .filter { it.second < today }
}

fun buildDoctorReport(input: ReportInput, s: ReportSections): PdfDoc = with(input) {
    val b = PdfBuilder()
    val k = 1.8f                       // tasarımdaki önizleme ölçeği (330 px → 595 pt)
    val pad = 18 * k
    val right = PdfDoc.W - pad
    val body = 7.5f * k
    val head = 8.5f * k
    val muted = 0xFF666666
    var y = pad

    // Başlık
    val birth = LocalDate.parse(baby.birthDate)
    val age = birth.periodUntil(today)
    val days = (today.toEpochDays() - birth.plus(DatePeriod(months = age.years * 12 + age.months)).toEpochDays())
    val sex = when (baby.gender?.uppercase()) { "F", "K", "GIRL" -> " · Kız"; "M", "E", "BOY" -> " · Erkek"; else -> "" }
    b.text(pad, y + 14 * k, baby.name, 14 * k, bold = true)
    b.text(pad, y + 14 * k + body * 1.35f, "Doğum ${d(birth)} · ${age.years * 12 + age.months} ay $days gün$sex", body)
    b.text(right, y + 14 * k, "Rapor dönemi", body, right = true)
    b.text(right, y + 14 * k + body * 1.35f, "${dm(from)} – ${d(to)}", body, bold = true, right = true)
    y += 14 * k + body * 1.35f + 6 * k
    b.line(pad, y, right, y, 1.5f * k, 0xFF202522)
    y += 8 * k

    // İki sütun: büyüme | ortalamalar
    val colW = (right - pad - 10 * k) / 2
    val c2 = pad + colW + 10 * k
    var yl = y; var yr = y
    if (s.growth) {
        b.text(pad, yl + head, "Büyüme", head, bold = true); yl += head + 4 * k
        val pts = growth.mapNotNull { g -> runCatching { LocalDate.parse(g.date) }.getOrNull()?.let { it to g } }.sortedBy { it.first }
        val ws = pts.mapNotNull { (dt, g) -> g.weightKg?.let { dt to it } }
        if (ws.size >= 2) {
            val ch = 56 * k
            val minX = ws.first().first.toEpochDays().toFloat(); val maxX = ws.last().first.toEpochDays().toFloat()
            val minY = ws.minOf { it.second }.toFloat(); val maxY = ws.maxOf { it.second }.toFloat()
            fun px(x: LocalDate) = pad + (x.toEpochDays() - minX) / (maxX - minX).coerceAtLeast(1f) * colW
            fun py(v: Double) = yl + ch - ((v.toFloat() - minY) / (maxY - minY).coerceAtLeast(0.1f)) * (ch - 6 * k) - 3 * k
            b.line(pad, yl + ch, pad + colW, yl + ch, 0.5f * k)
            b.ops += PdfOp.Poly(ws.map { px(it.first) to py(it.second) }, 1.2f * k, 0xFF2E6F68)
            ws.forEach { b.ops += PdfOp.Dot(px(it.first), py(it.second), 1.6f * k, 0xFF2E6F68) }
            yl += ch + 4 * k
        }
        val last = pts.lastOrNull()?.second
        val sexE = when (baby.gender?.uppercase()) { "F", "K", "GIRL" -> Sex.GIRL; "M", "E", "BOY" -> Sex.BOY; else -> null }
        val lastDate = pts.lastOrNull()?.first
        val ageM = lastDate?.let { (it.toEpochDays() - birth.toEpochDays()) / 30.44f } ?: 0f
        val txt = buildList {
            last?.weightKg?.let { w -> add("Kilo ${fmt2(w)} kg" + (sexE?.let { " (~P${whoPercentile(GrowthMetric.WEIGHT, it, ageM, w.toFloat())})" } ?: "")) }
            last?.heightCm?.let { h -> add("Boy ${fmt1(h)} cm" + (sexE?.let { " (~P${whoPercentile(GrowthMetric.HEIGHT, it, ageM, h.toFloat())})" } ?: "")) }
        }.joinToString(" · ").ifEmpty { "Ölçüm yok" }
        val note = if (growthInRange().isEmpty() && lastDate != null) " · son ölçüm ${dm(lastDate)}" else ""
        wrap(txt + note, body, colW).forEach { b.text(pad, yl + body, it, body); yl += body * 1.35f }
    }
    if (s.feed || s.sleep) {
        b.text(c2, yr + head, "Ortalamalar (günlük)", head, bold = true); yr += head + 3 * k
        val nDays = (events.map { it.at.take(10) }.distinct().size).coerceAtLeast(1)
        val rows = mutableListOf<Pair<String, String>>()
        if (s.sleep) {
            val sleeps = events.filter { it.type == "SLEEP" }
            val total = sleeps.sumOf { parseMinutes(it.detail) } / nDays
            val night = sleeps.filter { e -> runCatching { LocalDateTime.parse(e.at).hour }.getOrDefault(12).let { it >= 19 || it < 7 } }.sumOf { parseMinutes(it.detail) } / nDays
            rows += "Uyku toplam" to hm(total); rows += "Gece uykusu" to hm(night)
        }
        if (s.feed) {
            val nurse = events.filter { it.type == "NURSE" }; val formula = events.filter { it.type == "FEED" }
            val diaper = events.filter { it.type == "DIAPER" }
            val nurseMin = if (nurse.isEmpty()) 0 else nurse.sumOf { parseMinutes(it.detail) } / nurse.size
            val ml = formula.sumOf { Regex("""(\d+)\s*ml""").find(it.detail.orEmpty())?.groupValues?.get(1)?.toIntOrNull() ?: 0 } / nDays
            rows += "Beslenme" to "${fmt1((nurse.size + formula.size).toDouble() / nDays)} kez"
            rows += "Emzirme" to "${fmt1(nurse.size.toDouble() / nDays)} kez · $nurseMin dk"
            rows += "Formül" to "${fmt1(formula.size.toDouble() / nDays)} kez · $ml ml"
            val dirty = diaper.count { it.detail.orEmpty().contains("kirli", true) || it.detail.orEmpty().contains("kaka", true) }
            rows += "Bez" to "${fmt1(diaper.size.toDouble() / nDays)} (${fmt1(dirty.toDouble() / nDays)} kirli)"
        }
        rows.forEach { (l, v) ->
            b.line(c2, yr, right, yr, 0.5f * k)
            b.text(c2, yr + 2 * k + body, l, body); b.text(right, yr + 2 * k + body, v, body, bold = true, right = true)
            yr += 4 * k + body
        }
    }
    y = maxOf(yl, yr) + 8 * k

    fun section(title: String) { b.text(pad, y + head, title, head, bold = true); y += head + 2 * k }
    if (s.health && healthEvents().isNotEmpty()) {
        section("Ateş ve ilaç")
        healthEvents().take(10).forEach { e ->
            val t = runCatching { LocalDateTime.parse(e.at) }.getOrNull()
            b.line(pad, y, right, y, 0.5f * k)
            b.text(pad, y + 2 * k + body, t?.let { "${dm(it.date)} ${it.hour.toString().padStart(2, '0')}:${it.minute.toString().padStart(2, '0')}" } ?: "", body)
            val what = if (e.type == "TEMP") "Ateş ${e.detail.orEmpty().replace(" · ", " (").let { if (it.contains("(")) "$it)" else it }}" else e.detail.orEmpty().substringBefore(" · her")
            b.text(pad + 70 * k, y + 2 * k + body, what, body)
            y += 4 * k + body
        }
        y += 4 * k
    }
    if (s.vaccines) {
        section("Aşılar")
        val done = VACCINE_SCHEDULE.filter { it.key in vaccinesDone }
        val lastDone = done.maxByOrNull { vaccinesDone[it.key].orEmpty() }
        val over = overdueVaccines()
        val txt = buildString {
            if (lastDone != null) append("Son yapılan: ${lastDone.name} (${runCatching { dm(LocalDate.parse(vaccinesDone[lastDone.key]!!)) }.getOrDefault("")})")
            if (over.isNotEmpty()) {
                if (isNotEmpty()) append(" · ")
                append(over.joinToString(", ") { it.first } + " planlanan ${dm(over.first().second)}, henüz yapılmadı")
            }
            if (isEmpty()) append("Kayıt yok")
        }
        wrap(txt, body, right - pad).forEach { b.text(pad, y + body, it, body, bold = over.isNotEmpty() && it.contains("henüz")); y += body * 1.35f }
        y += 4 * k
    }
    if (s.questions && questions().isNotEmpty()) {
        section("Doktora sorular")
        questions().forEachIndexed { i, q ->
            wrap("${i + 1}. ${q.text}", body, right - pad - 12 * k).forEachIndexed { j, l -> b.text(pad + if (j == 0) 4 * k else 12 * k, y + body, l, body); y += body * 1.35f }
        }
        y += 4 * k
    }
    y += 6 * k
    b.line(pad, y, right, y, 0.5f * k)
    b.text(pad, y + 4 * k + body, "Ebeveyn kayıtlarından oluşturulmuştur; tıbbi değerlendirme değildir. BabyLog · ${d(today)}", body, color = muted)
    b.build()
}

fun reportFileName(baby: Baby, today: LocalDate) = "${baby.name}_rapor_${today.dayOfMonth}${TR_MONTHS[today.monthNumber - 1]}.pdf"

