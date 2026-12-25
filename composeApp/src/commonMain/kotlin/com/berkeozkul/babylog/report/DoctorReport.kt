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
    /** Önceki eşit uzunluktaki dönemin olayları (KPI farkları için). */
    val prevEvents: List<Event> = emptyList(),
    /** Günlük takviye işaretleri: anahtar → işaretli tarihler; ad: anahtar → görünen ad. */
    val careDone: Map<String, Set<String>> = emptyMap(),
    val careNames: Map<String, String> = emptyMap(),
    /** Günde kaç defa verileceği (yoksa 1) ve dönemde işaretlenen toplam doz. */
    val careTimes: Map<String, Int> = emptyMap(),
    val careDoses: Map<String, Int> = emptyMap(),
)

internal val TR_MONTHS = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
private val WD = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
internal fun d(x: LocalDate) = "${x.dayOfMonth} ${TR_MONTHS[x.monthNumber - 1]} ${x.year}"
internal fun dm(x: LocalDate) = "${x.dayOfMonth} ${TR_MONTHS[x.monthNumber - 1]}"
internal fun fmt1(v: Double) = ((kotlin.math.round(v * 10)).toLong()).let { "${it / 10},${it % 10}" }
internal fun fmt2(v: Double) = ((kotlin.math.round(v * 100)).toLong()).let { "${it / 100},${(it % 100).toString().padStart(2, '0')}" }
internal fun hm(min: Int) = if (min >= 60) "${min / 60} sa ${(min % 60).toString().padStart(2, '0')} dk" else "$min dk"

private val FEED_TYPES = setOf("NURSE", "FEED", "FOOD")
internal fun isNight(at: String) = at.drop(11).take(2).toIntOrNull()?.let { it >= 19 || it < 7 } ?: false
internal fun isDirty(e: Event) = e.detail.orEmpty().let { it.contains("kirli", true) || it.contains("kaka", true) || it.contains("karışık", true) }
internal fun isWet(e: Event) = e.detail.orEmpty().let { it.contains("ıslak", true) || it.contains("çiş", true) || it.contains("karışık", true) }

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

internal fun sexOf(b: Baby) = when (b.gender?.uppercase()) { "F", "K", "GIRL" -> Sex.GIRL; "M", "E", "BOY" -> Sex.BOY; else -> null }

/** "14 sa 10" (tasarımdaki kısa saat biçimi). */
internal fun hmShort(min: Int) = "${min / 60} sa ${(min % 60).toString().padStart(2, '0')}"
private fun count(v: Double) = kotlin.math.round(v).toInt().toString()

/** Rapor başlığındaki yaş: "7 günlük", "2 aylık". */
fun ReportInput.ageShort(): String {
    val birth = LocalDate.parse(baby.birthDate.take(10))
    val days = (today.toEpochDays() - birth.toEpochDays()).toInt()
    val months = birth.periodUntil(today).let { it.years * 12 + it.months }
    return if (months < 1) "$days günlük" else "$months aylık"
}

/** Doğum kilosu: doğumdan sonraki ilk 3 gündeki en erken ölçüm. */
fun ReportInput.birthWeight(): Double? {
    val birth = LocalDate.parse(baby.birthDate.take(10))
    return growth.mapNotNull { g -> runCatching { LocalDate.parse(g.date.take(10)) }.getOrNull()?.let { it to g } }
        .filter { it.second.weightKg != null && (it.first.toEpochDays() - birth.toEpochDays()) in 0..3 }
        .minByOrNull { it.first }?.second?.weightKg
}

/**
 * Tek sayfa A4 (tasarım: Report2 · 300 px genişlikteki sayfa ×1,983).
 */
fun buildDoctorReport(input: ReportInput, s: ReportSections): PdfDoc = with(input) {
    val k = PdfDoc.W / 300f
    val b = PdfBuilder()
    val pad = 16f * k
    val right = PdfDoc.W - pad
    val width = right - pad
    val ink = 0xFF1E2422
    val grey = 0xFF555555
    val muted = 0xFF666666
    val rule = 0xFFDDDDDD
    val boxBg = 0xFFF2F4F2
    val accent = 0xFF2E6F68
    val light = 0xFFBFD6D0
    val warn = 0xFFA15C18
    val txt = 6.5f * k
    val titleS = 7.5f * k
    val tiny = 5.5f * k
    val st = stats()
    val cov = coverage()
    val birth = LocalDate.parse(baby.birthDate.take(10))
    fun base(top: Float, size: Float) = top + size * 0.82f
    var y = pad
    val footerMax = PdfDoc.H - pad - (tiny * 2.6f + 4f * k)
    fun room(h: Float) = y + h <= footerMax - 14f * k

    // ---- Başlık
    val sex = when (sexOf(baby)) { Sex.GIRL -> "Kız · "; Sex.BOY -> "Erkek · "; else -> "" }
    b.text(pad, base(y, 13f * k), baby.name, 13f * k, bold = true, color = ink)
    b.text(pad, base(y + 13f * k * 1.2f, txt), "${sex}doğum ${d(birth)} · ${ageShort()}", txt, color = grey)
    val period = if (from.year == to.year && from.month == to.month) "${from.dayOfMonth}–${d(to)}" else "${dm(from)} – ${d(to)}"
    b.text(right, base(y + 13f * k * 1.2f - txt * 1.25f, txt), if (purpose == ReportPurpose.ILLNESS) "Hastalık raporu" else "Rutin kontrol raporu", txt, color = grey, right = true)
    b.text(right, base(y + 13f * k * 1.2f, txt), period, txt, bold = true, color = ink, right = true)
    y += 13f * k * 1.2f + txt * 1.25f + 5f * k
    b.line(pad, y, right, y, 1.5f * k, ink)
    y += 8f * k

    // ---- Özet kutuları
    val sx = sexOf(baby)
    fun pct(m: GrowthMetric, dt: LocalDate, v: Double) = sx?.let { "P${whoPercentile(m, it, (dt.toEpochDays() - birth.toEpochDays()) / 30.44f, v.toFloat())}" }
    val bw0 = birthWeight()
    val boxes = buildList {
        if (s.growth) {
            add(Triple("Kilo", st.lastWeight?.let { "${fmt2(it.second)} kg" } ?: "—",
                st.lastWeight?.let { (dt, w) -> listOfNotNull(pct(GrowthMetric.WEIGHT, dt, w), bw0?.let { "doğumda ${fmt2(it)}" }).joinToString(" · ") }.orEmpty()))
            add(Triple("Boy", st.lastHeight?.let { "${fmt1(it.second)} cm" } ?: "—",
                st.lastHeight?.let { (dt, h) -> pct(GrowthMetric.HEIGHT, dt, h) }.orEmpty()))
        }
        add(Triple("Uyku/gün", st.sleepMin?.let(::hmShort) ?: "—", "${st.days} tam gün"))
        add(Triple("Beslenme/gün", st.feeds?.let { "${count(it)} kez" } ?: "—",
            st.feeds?.takeIf { it > 0 }?.let { "ara ~${hmShort((24 * 60 / it).toInt())}" }.orEmpty()))
        if (purpose == ReportPurpose.ILLNESS) st.maxTemp?.let { add(Triple("En yüksek ateş", "${fmt1(it)} °C", "")) }
    }.take(4)
    val gap = 5f * k
    val bw = (width - gap * (boxes.size - 1)) / boxes.size
    val bh = (6f + 6f * 1.25f + 10f * 1.25f + 5.5f * 1.25f + 6f) * k
    boxes.forEachIndexed { i, (l, v, sub) ->
        val x = pad + i * (bw + gap)
        b.rect(x, y, bw, bh, boxBg, r = 5f * k)
        var ty = y + 6f * k
        b.text(x + 7f * k, base(ty, 6f * k), l, 6f * k, color = muted); ty += 6f * k * 1.25f
        b.text(x + 7f * k, base(ty, 10f * k), v, 10f * k, bold = true, color = ink); ty += 10f * k * 1.25f
        if (sub.isNotEmpty()) b.text(x + 7f * k, base(ty, tiny), sub, tiny, color = muted)
    }
    y += bh

    fun sectionTitle(t: String, mt: Float) { y += mt * k; b.text(pad, base(y, titleS), t, titleS, bold = true, color = ink); y += titleS * 1.3f }
    fun row(x0: Float, x1: Float, l: String, r: String, color: Long = ink, last: Boolean = false): Float {
        val h = txt * 1.25f + 5f * k
        b.text(x0, base(y + 2.5f * k, txt), l, txt, color = color)
        b.text(x1, base(y + 2.5f * k, txt), r, txt, bold = true, color = color, right = true)
        if (!last) b.line(x0, y + h, x1, y + h, 0.5f * k, rule)
        return h
    }

    // ---- Ateş, belirti ve ilaç
    fun healthBlock(mt: Float) {
        val list = healthEvents()
        if (!s.health || list.isEmpty() || !room(titleS * 2 + txt * 2)) return
        sectionTitle("Ateş, belirti ve ilaç", mt)
        val rowH = txt * 1.25f + 5f * k
        val max = ((footerMax - 14f * k - y - 120f * k) / rowH).toInt().coerceIn(1, 8)
        list.takeLast(max).forEach { e ->
            val t = runCatching { LocalDateTime.parse(e.at) }.getOrNull()
            val whenTxt = t?.let { "${dm(it.date)} ${it.hour.toString().padStart(2, '0')}:${it.minute.toString().padStart(2, '0')}" }.orEmpty()
            val parts = e.detail.orEmpty().split(" · ")
            val (l, r) = when (e.type) {
                "TEMP" -> "$whenTxt · Ateş" to parts.joinToString(" ")
                "SYMPTOM" -> "$whenTxt · Belirti" to e.detail.orEmpty()
                else -> "$whenTxt · ${parts.first()}" to parts.drop(1).firstOrNull { !it.startsWith("her") }.orEmpty()
            }
            val hot = e.type == "TEMP" && (e.detail?.substringBefore("°")?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0) >= 38.0
            y += row(pad, right, l, r.take(50), if (hot) warn else ink)
        }
    }
    if (purpose == ReportPurpose.ILLNESS) healthBlock(9f)

    // ---- Günlük uyku çubukları | Ortalamalar
    if ((s.sleep || s.feed) && room(70f * k)) {
        y += 9f * k
        val colGap = 10f * k
        val colW = (width - colGap) / 2
        val top = y
        var yl = top
        if (s.sleep) {
            b.text(pad, base(yl, titleS), "Günlük uyku (saat)", titleS, bold = true, color = ink); yl += titleS * 1.3f + 4f * k
            val chartH = 34f * k
            val days = (6 downTo 0).map { to.minus(it, DateTimeUnit.DAY) }
            val included = cov.included.toSet()
            val byDay = events.groupBy { it.at.take(10) }
            val mins = days.map { dd -> byDay[dd.toString()].orEmpty().filter { it.type == "SLEEP" }.sumOf { parseMinutes(it.detail) } }
            val maxMin = (mins.maxOrNull() ?: 0).coerceAtLeast(60)
            val barGap = 3f * k
            val barW = (colW - barGap * 6) / 7
            days.forEachIndexed { i, dd ->
                val m = mins[i]
                val h = if (m <= 0) 2f * k else chartH * m / maxMin
                b.rect(pad + i * (barW + barGap), yl + chartH - h, barW, h, if (dd in included) accent else light, r = 1f * k)
            }
            yl += chartH + 2f * k
            b.text(pad, base(yl, tiny), "Açık renk: eksik kayıtlı gün", tiny, color = muted); yl += tiny * 1.3f
        }
        val tx = if (s.sleep) pad + colW + colGap else pad
        y = top
        b.text(tx, base(y, titleS), "Ortalamalar", titleS, bold = true, color = ink); y += titleS * 1.3f
        val rows = buildList {
            if (s.sleep) {
                add("Gece uykusu" to (st.nightMin?.let(::hmShort) ?: "—"))
                add("Gündüz uykusu" to (st.daySleepMin?.let(::hmShort) ?: "—"))
            }
            if (s.feed) {
                add("Emzirme" to (st.nurse?.let { "${count(it)} kez" + (st.nurseMin?.let { m -> " · $m dk" } ?: "") } ?: "—"))
                add("Formül" to (st.formula?.let { "${count(it)} kez · ${st.formulaMl ?: 0} ml" } ?: "—"))
                add("Bez" to (st.diapers?.let { "${count(it)} (${count(st.wet ?: 0.0)} ıslak, ${count(st.dirty ?: 0.0)} kirli)" } ?: "—"))
            }
        }
        rows.forEach { (l, v) -> y += row(tx, right, l, v) }
        y = maxOf(y, yl)
    }

    if (purpose == ReportPurpose.ROUTINE) healthBlock(9f)

    // ---- Aşılar
    if (s.vaccines && room(titleS * 2 + txt * 2)) {
        sectionTitle("Aşılar", 8f)
        val vs = vaccines()
        val done = vs.filter { it.doneDate != null }.sortedBy { it.doneDate }.takeLast(2)
        val pending = vs.filter { it.doneDate == null && it.def.mandatory }.sortedBy { it.due }
        val shown = done.map { it to false } + (pending.filter { it.overdue }.take(3) + pending.filterNot { it.overdue }.take(1)).map { it to true }
        if (shown.isEmpty()) { b.text(pad, base(y + 2.5f * k, txt), "Kayıt yok", txt, color = muted); y += txt * 1.25f + 5f * k }
        shown.forEachIndexed { i, (v, open) ->
            if (!room(txt * 1.5f)) return@forEachIndexed
            val name = v.def.name.replace(" — ", " · ")
            val r = if (!open) "Yapıldı " + runCatching { dm(LocalDate.parse(v.doneDate!!.take(10))) }.getOrDefault("")
                else if (v.overdue) "Gecikti · planlanan ${dm(v.due)}" else "Planlanan ${dm(v.due)}"
            y += row(pad, right, name, r, if (open) warn else ink, last = i == shown.lastIndex)
        }
    }

    // ---- Sorular
    val qs = questions()
    if (s.questions && qs.isNotEmpty() && room(titleS * 2 + txt * 2)) {
        sectionTitle("Doktora sorularım", 8f)
        y += 2f * k
        var shownQ = 0
        for ((i, q) in qs.withIndex()) {
            val lines = wrap("${i + 1}. ${q.text}", txt, width)
            if (!room(lines.size * txt * 1.4f)) break
            lines.forEach { l -> b.text(pad, base(y, txt), l, txt, color = 0xFF444444); y += txt * 1.4f }
            shownQ++
        }
        if (shownQ < qs.size) { b.text(pad, base(y, tiny), "… ve ${qs.size - shownQ} soru daha", tiny, color = muted); y += tiny * 1.4f }
    }

    // ---- Alt bilgi: içeriğin altında, ama her zaman sayfanın içinde
    val fy = minOf(y + 14f * k, footerMax)
    b.line(pad, fy, right, fy, 0.5f * k, 0xFFCCCCCC)
    val foot = "Ebeveyn kayıtlarından oluşturulmuştur; tıbbi değerlendirme değildir" +
        (if (cov.excluded.isNotEmpty()) " · ${cov.excluded.size} günde kayıt eksik, ortalamalara katılmadı" else "") +
        " · BabyLog · ${d(today)}"
    wrap(foot, tiny, width).take(2).forEachIndexed { i, l -> b.text(pad, base(fy + 4f * k + i * tiny * 1.3f, tiny), l, tiny, color = 0xFF777777) }
    b.build()
}


fun reportFileName(baby: Baby, today: LocalDate) = "${baby.name}_rapor_${today.dayOfMonth}${TR_MONTHS[today.monthNumber - 1]}.pdf"
