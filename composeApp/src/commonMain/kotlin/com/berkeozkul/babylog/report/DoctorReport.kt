package com.berkeozkul.babylog.report

import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.DoctorItem
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.db.Growth
import com.berkeozkul.babylog.model.GrowthMetric
import com.berkeozkul.babylog.model.Sex
import com.berkeozkul.babylog.model.VaccineStatus
import com.berkeozkul.babylog.model.vaccineStatuses
import com.berkeozkul.babylog.model.whoPercentile
import com.berkeozkul.babylog.ui.parseMinutes
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.minus
import kotlinx.datetime.periodUntil
import kotlinx.datetime.plus

enum class ReportPurpose(val label: String) { ROUTINE("Rutin kontrol"), ILLNESS("Hastalık") }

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
    val vaccinesDone: Map<String, String>, // key → tarih (aşı takvimiyle aynı kaynak)
    val doctorItems: List<DoctorItem>,
    val today: LocalDate,
    val purpose: ReportPurpose = ReportPurpose.ROUTINE,
)

private val TR_MONTHS = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
private val WD = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
internal fun d(x: LocalDate) = "${x.dayOfMonth} ${TR_MONTHS[x.monthNumber - 1]} ${x.year}"
internal fun dm(x: LocalDate) = "${x.dayOfMonth} ${TR_MONTHS[x.monthNumber - 1]}"
internal fun fmt1(v: Double) = ((kotlin.math.round(v * 10)).toLong()).let { "${it / 10},${it % 10}" }
private fun fmt2(v: Double) = ((kotlin.math.round(v * 100)).toLong()).let { "${it / 100},${(it % 100).toString().padStart(2, '0')}" }
internal fun hm(min: Int) = if (min >= 60) "${min / 60} sa ${(min % 60).toString().padStart(2, '0')} dk" else "$min dk"

private val FEED_TYPES = setOf("NURSE", "FEED", "FOOD")
private fun isNight(at: String) = at.drop(11).take(2).toIntOrNull()?.let { it >= 19 || it < 7 } ?: false
private fun isDirty(e: Event) = e.detail.orEmpty().let { it.contains("kirli", true) || it.contains("kaka", true) || it.contains("karışık", true) }
private fun isWet(e: Event) = e.detail.orEmpty().let { it.contains("ıslak", true) || it.contains("çiş", true) || it.contains("karışık", true) }

/** Bitmemiş (süresiz) ya da 90 dakikadan uzun emzirme: ortalamaya katılmaz, kullanıcıya düzeltmesi sorulur. */
fun suspiciousNursing(e: Event): Boolean = e.type == "NURSE" && parseMinutes(e.detail).let { it <= 0 || it > 90 }

fun ReportInput.growthInRange() = growth.filter { runCatching { LocalDate.parse(it.date.take(10)) }.getOrNull()?.let { d -> d in from..to } == true }
fun ReportInput.healthEvents() = events.filter { it.type == "TEMP" || it.type == "MED" || (purpose == ReportPurpose.ILLNESS && it.type == "SYMPTOM") }.sortedBy { it.at }
fun ReportInput.questions() = doctorItems.filter { it.kind == "QUESTION" && it.done == 0L }
fun ReportInput.vaccines(): List<VaccineStatus> = vaccineStatuses(LocalDate.parse(baby.birthDate.take(10)), vaccinesDone, today)
fun ReportInput.overdueVaccines() = vaccines().filter { it.overdue }
fun ReportInput.badNursing() = events.filter(::suspiciousNursing)

/** Ortalamaya katılan tam günler ve dışarıda kalanlar (neden ile). */
data class DayCoverage(val included: List<LocalDate>, val excluded: List<Pair<LocalDate, String>>)

fun ReportInput.coverage(): DayCoverage {
    val birth = LocalDate.parse(baby.birthDate.take(10))
    val byDay = events.groupBy { it.at.take(10) }
    val inc = mutableListOf<LocalDate>(); val exc = mutableListOf<Pair<LocalDate, String>>()
    var day = if (birth > from) birth else from
    while (day <= to) {
        val l = byDay[day.toString()].orEmpty()
        when {
            day >= today -> exc += day to "gün bitmedi"
            l.size < 3 || l.none { it.type == "SLEEP" } || l.none { it.type in FEED_TYPES } -> exc += day to "eksik kayıt"
            else -> inc += day
        }
        day = day.plus(1, DateTimeUnit.DAY)
    }
    return DayCoverage(inc, exc)
}

/** Rapor, önizleme ve "Muayenede göster" ekranının ortak sayıları. */
data class ReportStats(
    val days: Int,
    val sleepMin: Int?, val nightMin: Int?, val daySleepMin: Int?,
    val feeds: Double?, val nurse: Double?, val nurseMin: Int?, val formula: Double?, val formulaMl: Int?,
    val diapers: Double?, val wet: Double?, val dirty: Double?,
    val excludedNursing: Int,
    val sleep7: List<Pair<LocalDate, Int?>>,   // son 7 gün, tam olmayan gün null
    val lastWeight: Pair<LocalDate, Double>?, val lastHeight: Pair<LocalDate, Double>?,
    val maxTemp: Double?,
)

fun ReportInput.stats(): ReportStats {
    val cov = coverage()
    val inc = cov.included.map { it.toString() }.toSet()
    val ev = events.filter { it.at.take(10) in inc }
    val n = cov.included.size
    fun per(x: Int) = if (n == 0) null else x.toDouble() / n
    val sleeps = ev.filter { it.type == "SLEEP" }
    val total = sleeps.sumOf { parseMinutes(it.detail) }
    val night = sleeps.filter { isNight(it.at) }.sumOf { parseMinutes(it.detail) }
    val nurse = ev.filter { it.type == "NURSE" }
    val goodNurse = nurse.filterNot(::suspiciousNursing)
    val formula = ev.filter { it.type == "FEED" }
    val ml = formula.sumOf { Regex("""(\d+)\s*ml""").find(it.detail.orEmpty())?.groupValues?.get(1)?.toIntOrNull() ?: 0 }
    val diap = ev.filter { it.type == "DIAPER" }
    val byDay = events.groupBy { it.at.take(10) }
    val last7 = (6 downTo 0).map { to.minus(it, DateTimeUnit.DAY) }.map { day ->
        day to if (day.toString() in inc) byDay[day.toString()].orEmpty().filter { it.type == "SLEEP" }.sumOf { parseMinutes(it.detail) } else null
    }
    val pts = growth.mapNotNull { g -> runCatching { LocalDate.parse(g.date.take(10)) }.getOrNull()?.let { it to g } }.filter { it.first <= to }.sortedBy { it.first }
    val temps = events.filter { it.type == "TEMP" }.mapNotNull { it.detail?.substringBefore("°")?.trim()?.replace(',', '.')?.toDoubleOrNull() }
    return ReportStats(
        days = n,
        sleepMin = per(total)?.toInt(), nightMin = per(night)?.toInt(), daySleepMin = per(total - night)?.toInt(),
        feeds = per(nurse.size + formula.size + ev.count { it.type == "FOOD" }), nurse = per(nurse.size),
        nurseMin = if (goodNurse.isEmpty()) null else goodNurse.sumOf { parseMinutes(it.detail) } / goodNurse.size,
        formula = per(formula.size), formulaMl = per(ml)?.toInt(),
        diapers = per(diap.size), wet = per(diap.count(::isWet)), dirty = per(diap.count(::isDirty)),
        excludedNursing = nurse.count(::suspiciousNursing),
        sleep7 = last7,
        lastWeight = pts.lastOrNull { it.second.weightKg != null }?.let { it.first to it.second.weightKg!! },
        lastHeight = pts.lastOrNull { it.second.heightCm != null }?.let { it.first to it.second.heightCm!! },
        maxTemp = temps.maxOrNull(),
    )
}

fun ReportInput.ageText(): String {
    val birth = LocalDate.parse(baby.birthDate.take(10))
    val age = birth.periodUntil(today)
    val months = age.years * 12 + age.months
    val days = today.toEpochDays() - birth.plus(DatePeriod(months = months)).toEpochDays()
    return "$months ay $days gün"
}

private fun sexOf(b: Baby) = when (b.gender?.uppercase()) { "F", "K", "GIRL" -> Sex.GIRL; "M", "E", "BOY" -> Sex.BOY; else -> null }

fun buildDoctorReport(input: ReportInput, s: ReportSections): PdfDoc = with(input) {
    val b = PdfBuilder()
    val pad = 36f
    val right = PdfDoc.W - pad
    val width = right - pad
    val body = 10f
    val small = 8.5f
    val head = 12f
    val ink = 0xFF202522
    val muted = 0xFF5D655F
    val line = 0xFFD8DCD5
    val accent = 0xFF2E6F68
    val warn = 0xFFA15C18
    val soft = 0xFFF0EEE8
    val footerTop = PdfDoc.H - pad - 22f   // alt bilgi her zaman sayfanın içinde
    val st = stats()
    val cov = coverage()
    var y = pad
    fun room(h: Float) = y + h <= footerTop - 6f

    // ---- Başlık
    val birth = LocalDate.parse(baby.birthDate.take(10))
    val sex = when (sexOf(baby)) { Sex.GIRL -> " · Kız"; Sex.BOY -> " · Erkek"; else -> "" }
    b.text(pad, y + 20f, baby.name, 20f, bold = true, color = ink)
    b.text(pad, y + 36f, "Doğum ${d(birth)} · ${ageText()}$sex", body, color = muted)
    b.text(right, y + 20f, "${purpose.label} · Doktor raporu", body, bold = true, right = true, color = accent)
    b.text(right, y + 36f, "Dönem: ${dm(from)} – ${d(to)}", body, right = true, color = muted)
    y += 46f
    b.line(pad, y, right, y, 1.5f, ink)
    y += 12f

    // ---- 4 özet kutusu
    val boxes = listOf(
        "Uyku / gün" to (st.sleepMin?.let(::hm) ?: "—"),
        "Beslenme / gün" to (st.feeds?.let { "${fmt1(it)} kez" } ?: "—"),
        "Bez / gün" to (st.diapers?.let(::fmt1) ?: "—"),
        if (purpose == ReportPurpose.ILLNESS) "En yüksek ateş" to (st.maxTemp?.let { "${fmt1(it)} °C" } ?: "—")
        else "Son kilo" to (st.lastWeight?.let { "${fmt2(it.second)} kg" } ?: "—"),
    )
    val gap = 8f
    val bw = (width - gap * 3) / 4
    boxes.forEachIndexed { i, (l, v) ->
        val x = pad + i * (bw + gap)
        b.rect(x, y, bw, 44f, soft, r = 6f)
        b.text(x + 8f, y + 15f, l, small, color = muted)
        b.text(x + 8f, y + 34f, v, 13f, bold = true, color = ink)
    }
    y += 52f
    val covText = "Ortalamalar ${st.days} tam günden hesaplandı" +
        (if (cov.excluded.isEmpty()) "." else "; dışarıda bırakılan ${cov.excluded.size} gün: " + cov.excluded.joinToString(", ") { "${dm(it.first)} (${it.second})" } + ".")
    wrap(covText, small, width).let { if (it.size > 3) it.take(3).dropLast(1) + (it[2].take(60) + " …") else it }.forEach { l ->
        b.text(pad, y + small, l, small, color = muted); y += small * 1.4f
    }
    y += 6f

    // ---- Hastalık amacında ateş/ilaç önce
    fun section(title: String) { b.text(pad, y + head, title, head, bold = true, color = ink); y += head + 6f }
    fun healthBlock() {
        val list = healthEvents()
        if (!s.health || list.isEmpty() || !room(head + 20f)) return
        section(if (purpose == ReportPurpose.ILLNESS) "Ateş, ilaç ve belirtiler" else "Ateş ve ilaç")
        val rowH = body + 7f
        val max = ((footerTop - 6f - y - 40f) / rowH).toInt().coerceAtLeast(1)
        list.take(max).forEach { e ->
            val t = runCatching { LocalDateTime.parse(e.at) }.getOrNull()
            b.line(pad, y, right, y, 0.5f, line)
            b.text(pad, y + body + 2f, t?.let { "${dm(it.date)} ${it.hour.toString().padStart(2, '0')}:${it.minute.toString().padStart(2, '0')}" } ?: "", body, color = muted)
            val what = when (e.type) {
                "TEMP" -> "Ateş " + e.detail.orEmpty().split(" · ").let { p -> p.first() + (p.getOrNull(1)?.let { " ($it)" } ?: "") }
                "SYMPTOM" -> "Belirti: " + e.detail.orEmpty()
                else -> e.detail.orEmpty().substringBefore(" · her")
            }
            val hot = e.type == "TEMP" && (e.detail?.substringBefore("°")?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0) >= 38.0
            b.text(pad + 90f, y + body + 2f, what.take(80), body, bold = hot, color = if (hot) warn else ink)
            y += rowH
        }
        if (list.size > max) { b.text(pad, y + small + 2f, "… ve ${list.size - max} kayıt daha", small, color = muted); y += small + 6f }
        y += 8f
    }
    if (purpose == ReportPurpose.ILLNESS) healthBlock()

    // ---- 7 günlük uyku çubukları | ortalamalar tablosu
    if ((s.sleep || s.feed) && room(150f)) {
        val colW = (width - 16f) / 2
        val c2 = pad + colW + 16f
        val top = y
        var yl = y; var yr = y
        if (s.sleep) {
            b.text(pad, yl + head, "Uyku · son 7 gün", head, bold = true, color = ink); yl += head + 8f
            val chartH = 90f
            val maxMin = (st.sleep7.mapNotNull { it.second }.maxOrNull() ?: 0).coerceAtLeast(60 * 12)
            val slot = colW / 7
            st.sleep7.forEachIndexed { i, (day, m) ->
                val x = pad + i * slot + slot * 0.2f
                val bwid = slot * 0.6f
                if (m != null && m > 0) {
                    val h = chartH * m / maxMin
                    b.rect(x, yl + chartH - h, bwid, h, accent, r = 2f)
                    b.text(x + bwid / 2 + 5f, yl + chartH - h - 3f, "${(m + 30) / 60}", small, color = muted, right = true)
                } else {
                    b.rect(x, yl + chartH - 3f, bwid, 3f, line)
                }
                b.text(x + bwid / 2 + 7f, yl + chartH + small + 4f, WD[day.dayOfWeek.ordinal], small, color = if (m == null) 0xFFAAAAAA else muted, right = true)
            }
            b.line(pad, yl + chartH, pad + colW, yl + chartH, 0.5f, line)
            yl += chartH + small + 8f
            b.text(pad, yl + small, "saat/gün · gri: ortalamaya katılmayan gün", small, color = muted); yl += small + 4f
        }
        val tx = if (s.sleep) c2 else pad
        val tr = right
        b.text(tx, yr + head, "Ortalamalar (günlük)", head, bold = true, color = ink); yr += head + 6f
        val rows = buildList {
            if (s.sleep) {
                add("Uyku toplam" to (st.sleepMin?.let(::hm) ?: "—"))
                add("Gece (19–07)" to (st.nightMin?.let(::hm) ?: "—"))
                add("Gündüz" to (st.daySleepMin?.let(::hm) ?: "—"))
            }
            if (s.feed) {
                add("Beslenme" to (st.feeds?.let { "${fmt1(it)} kez" } ?: "—"))
                add("Emzirme" to (st.nurse?.let { "${fmt1(it)} kez" + (st.nurseMin?.let { m -> " · $m dk" } ?: "") } ?: "—"))
                add("Formül" to (st.formula?.let { "${fmt1(it)} kez · ${st.formulaMl ?: 0} ml" } ?: "—"))
                add("Bez" to (st.diapers?.let { "${fmt1(it)} (${fmt1(st.wet ?: 0.0)} ıslak, ${fmt1(st.dirty ?: 0.0)} kirli)" } ?: "—"))
            }
        }
        rows.forEach { (l, v) ->
            b.line(tx, yr, tr, yr, 0.5f, line)
            b.text(tx, yr + body + 3f, l, body, color = muted); b.text(tr, yr + body + 3f, v, body, bold = true, right = true, color = ink)
            yr += body + 8f
        }
        if (s.feed && st.excludedNursing > 0) {
            b.text(tx, yr + small + 2f, "${st.excludedNursing} bitmemiş/90 dk üstü emzirme süre ortalamasına katılmadı.", small, color = muted); yr += small + 6f
        }
        y = maxOf(yl, yr, top) + 10f
    }

    if (purpose == ReportPurpose.ROUTINE) healthBlock()

    // ---- Büyüme (metin)
    if (s.growth && room(head + 24f)) {
        val sx = sexOf(baby)
        val txt = buildList {
            st.lastWeight?.let { (dt, w) -> add("Kilo ${fmt2(w)} kg" + (sx?.let { " (~P${whoPercentile(GrowthMetric.WEIGHT, it, (dt.toEpochDays() - birth.toEpochDays()) / 30.44f, w.toFloat())})" } ?: "") + " · ${dm(dt)}") }
            st.lastHeight?.let { (dt, h) -> add("Boy ${fmt1(h)} cm" + (sx?.let { " (~P${whoPercentile(GrowthMetric.HEIGHT, it, (dt.toEpochDays() - birth.toEpochDays()) / 30.44f, h.toFloat())})" } ?: "") + " · ${dm(dt)}") }
        }.joinToString("   ").ifEmpty { "Ölçüm yok" }
        section("Büyüme")
        b.text(pad, y + body, txt, body, color = ink); y += body + 12f
    }

    // ---- Aşılar (gecikenler vurgulu)
    if (s.vaccines && room(head + 24f)) {
        section("Aşılar")
        val vs = vaccines()
        val done = vs.filter { it.doneDate != null }
        val over = vs.filter { it.overdue }
        val lastDone = done.maxByOrNull { it.doneDate!! }
        if (lastDone != null) { b.text(pad, y + body, "Son yapılan: ${lastDone.def.name} (${runCatching { dm(LocalDate.parse(lastDone.doneDate!!.take(10))) }.getOrDefault("")}) · toplam ${done.size} aşı", body, color = ink); y += body + 6f }
        over.take(4).forEach { v ->
            if (!room(body + 6f)) return@forEach
            b.rect(pad, y, width, body + 8f, 0xFFF6EADB, r = 3f)
            b.text(pad + 6f, y + body + 2f, "Gecikmiş: ${v.def.name} · planlanan ${dm(v.due)}, henüz yapılmadı", body, bold = true, color = warn)
            y += body + 11f
        }
        if (over.size > 4) { b.text(pad, y + small, "… ve ${over.size - 4} gecikmiş aşı daha", small, color = warn); y += small + 4f }
        if (lastDone == null && over.isEmpty()) { b.text(pad, y + body, "Kayıt yok", body, color = muted); y += body + 6f }
        y += 8f
    }

    // ---- Sorular
    val qs = questions()
    if (s.questions && qs.isNotEmpty() && room(head + 20f)) {
        section("Doktora sorularım")
        var shown = 0
        for ((i, q) in qs.withIndex()) {
            val lines = wrap("${i + 1}. ${q.text}", body, width - 8f)
            if (!room(lines.size * (body * 1.4f))) break
            lines.forEachIndexed { j, l -> b.text(pad + if (j == 0) 2f else 12f, y + body, l, body, color = ink); y += body * 1.4f }
            shown++
        }
        if (shown < qs.size) { b.text(pad, y + small, "… ve ${qs.size - shown} soru daha", small, color = muted); y += small + 4f }
    }

    // ---- Alt bilgi: sabit konumda, sayfanın içinde
    b.line(pad, footerTop, right, footerTop, 0.5f, line)
    b.text(pad, footerTop + 13f, "Ebeveyn kayıtlarından oluşturulmuştur; tıbbi değerlendirme değildir.", small, color = muted)
    b.text(right, footerTop + 13f, "BabyLog · ${d(today)}", small, color = muted, right = true)
    b.build()
}

fun reportFileName(baby: Baby, today: LocalDate) = "${baby.name}_rapor_${today.dayOfMonth}${TR_MONTHS[today.monthNumber - 1]}.pdf"
