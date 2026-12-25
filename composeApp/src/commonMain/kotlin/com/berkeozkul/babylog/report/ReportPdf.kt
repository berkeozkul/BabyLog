package com.berkeozkul.babylog.report

import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.model.GrowthMetric
import com.berkeozkul.babylog.model.whoPercentile
import com.berkeozkul.babylog.ui.m
import com.berkeozkul.babylog.ui.parseMinutes
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus

// ---------------------------------------------------------------------------
// Doktor raporu · 5 sayfa A4 ("ReportPDF" panosu). Tüm çizim burada; platformlar
// yalnızca PdfOp listesini PdfDocument (Android) / UIGraphicsPDFRenderer (iOS) ile basar.
// ---------------------------------------------------------------------------

private const val INK = 0xFF202522
private const val MUTED = 0xFF5D655F
private const val RULE = 0xFFD8DCD5
private const val GRID = 0xFFE8EBE6
private const val PRIMARY = 0xFF2E6F68
private const val SECOND = 0xFF8FBFB6
private const val FEED = 0xFFC98A3C
private const val WARN = 0xFFA15C18
private const val CARD = 0xFFF4F6F3
private const val PRIMARY_BG = 0xFFD5E7E2
private const val WARN_BG = 0xFFF7EBDD
private const val PRIMARY_SOFT = 0xFFE3EFEC

private const val M = 40f                       // kenar boşluğu
private const val R = PdfDoc.W - M
private const val CW = R - M                    // içerik genişliği
private const val FOOT_Y = 806f
private const val DISCLAIMER = "Ebeveyn kayıtlarından oluşturuldu; tıbbi teşhis değildir."

/** Türkçe ondalık virgül; gereksiz ",0" atılır. */
internal fun trNum(v: Double, digits: Int = 1): String {
    var p = 1L; repeat(digits) { p *= 10 }
    val r = kotlin.math.round(kotlin.math.abs(v) * p).toLong()
    val ip = r / p; val fp = r % p
    val sign = if (v < 0 && r != 0L) "−" else ""
    return if (digits == 0 || fp == 0L) "$sign$ip" else "$sign$ip,${fp.toString().padStart(digits, '0').trimEnd('0')}"
}
private fun signed(v: Double, digits: Int = 1) = (if (v > 0) "+" else "") + trNum(v, digits)
private fun prevDiff(v: Double) = if (kotlin.math.abs(v) < 0.05) "önceki dönemle aynı" else "önceki ${signed(v)}"
private fun signedMin(v: Int) = (if (v > 0) "+" else if (v < 0) "−" else "±") + hm(kotlin.math.abs(v))
private fun hhmm(min: Int) = "${(min / 60 % 24).toString().padStart(2, '0')}:${(min % 60).toString().padStart(2, '0')}"
private fun ldt(e: Event) = runCatching { LocalDateTime.parse(e.at.take(19)) }.getOrNull()
private fun mlOf(e: Event) = Regex("""(\d+)\s*ml""").find(e.detail.orEmpty())?.groupValues?.get(1)?.toIntOrNull() ?: 0
private fun tempOf(e: Event) = Regex("""(\d{2})[.,](\d)""").find(e.detail.orEmpty())?.let { "${it.groupValues[1]}.${it.groupValues[2]}".toDoubleOrNull() }
    ?: e.detail?.substringBefore("°")?.trim()?.replace(',', '.')?.toDoubleOrNull()
private val MONTHS_FULL = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
private fun dFull(x: LocalDate) = "${x.dayOfMonth} ${MONTHS_FULL[x.monthNumber - 1]} ${x.year}"
private fun periodText(a: LocalDate, b: LocalDate) = when {
    a.year == b.year && a.month == b.month -> "${a.dayOfMonth}–${b.dayOfMonth} ${MONTHS_FULL[b.monthNumber - 1]} ${b.year}"
    a.year == b.year -> "${a.dayOfMonth} ${MONTHS_FULL[a.monthNumber - 1]} – ${b.dayOfMonth} ${MONTHS_FULL[b.monthNumber - 1]} ${b.year}"
    else -> "${dFull(a)} – ${dFull(b)}"
}
private fun isWetE(e: Event) = e.type == "PEE" || (e.type == "DIAPER" && isWet(e))
private fun isDirtyE(e: Event) = e.type == "POOP" || (e.type == "DIAPER" && isDirty(e))
private fun isFeed(e: Event) = e.type == "NURSE" || e.type == "FEED"

/** Bir günün çıkarılmış sayıları. */
private class DayData(val date: LocalDate, val complete: Boolean, ev: List<Event>) {
    /** (başlangıç dakikası, süre) — 1 dakikadan kısa uykular atılır. */
    val sleeps = ev.filter { it.type == "SLEEP" }.mapNotNull { e -> val t = ldt(e) ?: return@mapNotNull null; val m = parseMinutes(e.detail); if (m < 1) null else (t.hour * 60 + t.minute) to m }
    val night = ev.filter { it.type == "SLEEP" && isNight(it.at) }.sumOf { parseMinutes(it.detail).takeIf { m -> m >= 1 } ?: 0 }
    val total = sleeps.sumOf { it.second }
    val dayMin = total - night
    val naps = ev.count { it.type == "SLEEP" && !isNight(it.at) && parseMinutes(it.detail) >= 1 }
    val longest = sleeps.maxOfOrNull { it.second } ?: 0
    val feeds = ev.filter(::isFeed).mapNotNull { ldt(it) }.map { it.hour * 60 + it.minute }.sorted()
    val feedCount = ev.count { isFeed(it) && !suspiciousNursing(it) } + ev.count { it.type == "NURSE" && suspiciousNursing(it) && parseMinutes(it.detail) > 0 }
    val ml = ev.filter { it.type == "FEED" }.sumOf(::mlOf)
    val wet = ev.count(::isWetE)
    val dirty = ev.count(::isDirtyE)
}

/** Grafiklerde bir sütun: 7/14 günde bir gün, 30 günde bir hafta. */
private class Bucket(val label: String, val days: List<DayData>, val ongoing: Boolean = false) {
    private val full = days.filter { it.complete }
    fun avg(f: (DayData) -> Int): Double? = if (full.isEmpty()) null else full.sumOf(f).toDouble() / full.size
    fun max(f: (DayData) -> Int): Int? = full.maxOfOrNull(f)
}

private class ReportModel(val input: ReportInput) {
    val from = input.from; val to = input.to
    val nDays = (to.toEpochDays() - from.toEpochDays()).toInt() + 1
    val cov = input.coverage()
    val inc = cov.included.toSet()
    val byDay = input.events.groupBy { it.at.take(10) }
    val days = (0 until nDays).map { from.plus(it, DateTimeUnit.DAY) }.map { DayData(it, it in inc, byDay[it.toString()].orEmpty()) }
    val full = days.filter { it.complete }
    val weekly = nDays > 14
    val buckets: List<Bucket> = if (!weekly) days.map { Bucket(dm(it.date), listOf(it), it.date >= input.today) } else days.chunked(7).map { w ->
        val a = w.first().date; val b = w.last().date
        Bucket(if (a.month == b.month) "${a.dayOfMonth}–${dm(b)}" else "${dm(a)}–${dm(b)}", w)
    }
    fun avg(f: (DayData) -> Int): Double? = if (full.isEmpty()) null else full.sumOf(f).toDouble() / full.size

    // Önceki dönem (aynı uzunluk): yalnızca en az 3 olaylı, uyku ve beslenme içeren günler sayılır.
    val prevDays = input.prevEvents.groupBy { it.at.take(10) }.mapNotNull { (d, l) ->
        val date = runCatching { LocalDate.parse(d) }.getOrNull() ?: return@mapNotNull null
        if (l.size < 3 || l.none { it.type == "SLEEP" } || l.none(::isFeed)) null else DayData(date, true, l)
    }
    fun prevAvg(f: (DayData) -> Int): Double? = if (prevDays.isEmpty()) null else prevDays.sumOf(f).toDouble() / prevDays.size

    val sleepAvg = avg { it.total }; val nightAvg = avg { it.night }; val dayAvg = avg { it.dayMin }
    val napsAvg = avg { it.naps }
    val feedAvg = avg { it.feedCount }; val mlAvg = avg { it.ml }
    val wetAvg = avg { it.wet }; val dirtyAvg = avg { it.dirty }
    val longestDay = full.maxByOrNull { it.longest }
    val prevLongest = prevDays.maxOfOrNull { it.longest }

    /** Beslenmeler arası aralıklar (dk), yalnız tam günler içinde. */
    val intervals: List<Int> = run {
        val times = input.events.filter { isFeed(it) && it.at.take(10).let { d -> runCatching { LocalDate.parse(d) }.getOrNull() in inc } }
            .mapNotNull { ldt(it) }.sortedBy { it.toString() }
        times.zipWithNext { a, b -> ((b.date.toEpochDays() - a.date.toEpochDays()) * 1440 + (b.hour * 60 + b.minute) - (a.hour * 60 + a.minute)).toInt() }
            .filter { it in 15..12 * 60 }
    }
    val intervalAvg = intervals.takeIf { it.isNotEmpty() }?.average()

    /** Uyanık pencere: bir uykunun bitişinden sonrakinin başlangıcına (tam günler). */
    val awakeAvg: Double? = run {
        val segs = full.flatMap { d -> d.sleeps.map { (s, m) -> d.date.toEpochDays() * 1440L + s to m } }.sortedBy { it.first }
        segs.zipWithNext { a, b -> (b.first - (a.first + a.second)).toInt() }.filter { it in 10..6 * 60 }.takeIf { it.isNotEmpty() }?.average()
    }

    val nurse = input.events.filter { it.type == "NURSE" && !suspiciousNursing(it) }
    val nurseMinAvg = nurse.takeIf { it.isNotEmpty() }?.let { l -> l.sumOf { parseMinutes(it.detail) }.toDouble() / l.size }
    /** Beslenme türü payları: emzirmeler sol/sağ dakikalarına göre bölünür, biberon başına 1. */
    val feedShare: Triple<Double, Double, Double> = run {
        var l = 0.0; var r = 0.0
        nurse.forEach { e ->
            val d = e.detail.orEmpty()
            val sl = Regex("""Sol\s*(\d+)""").find(d)?.groupValues?.get(1)?.toDoubleOrNull()
            val sr = Regex("""Sağ\s*(\d+)""").find(d)?.groupValues?.get(1)?.toDoubleOrNull()
            if (sl != null || sr != null) { val t = (sl ?: 0.0) + (sr ?: 0.0); if (t > 0) { l += (sl ?: 0.0) / t; r += (sr ?: 0.0) / t } }
            else if (d.trimStart().startsWith("Sağ")) r += 1.0 else l += 1.0
        }
        val b = input.events.count { it.type == "FEED" }.toDouble()
        Triple(l, r, b)
    }

    val temps = input.events.filter { it.type == "TEMP" }.mapNotNull { e -> val v = tempOf(e) ?: return@mapNotNull null; ldt(e)?.let { it to v } }.sortedBy { it.first.toString() }
    val authors = input.events.mapNotNull { it.author?.trim()?.takeIf { a -> a.isNotEmpty() } }.distinct()
}

/**
 * Rapor PDF'i: 5 sayfa. [input] aralığı kullanıcının seçimidir (7, 14 veya 30 gün; 30 günde grafikler haftalık).
 */
fun buildReportPdf(input: ReportInput): PdfDoc {
    val m = ReportModel(input)
    val pages = listOf(
        page(m, 1, "Özet") { b, y -> pageSummary(b, y, m) },
        page(m, 2, "Uyku") { b, y -> pageSleep(b, y, m) },
        page(m, 3, "Beslenme ve bez") { b, y -> pageFeed(b, y, m) },
        page(m, 4, "Büyüme ve sağlık") { b, y -> pageHealth(b, y, m) },
        page(m, 5, "Notlar ve sorular") { b, y -> pageNotes(b, y, m) },
    )
    return PdfDoc(pages)
}

// ------------------------------------------------------------ sayfa iskeleti

private fun page(m: ReportModel, n: Int, title: String, body: (PdfBuilder, Float) -> Unit): List<PdfOp> {
    val b = PdfBuilder()
    val baby = m.input.baby
    val short = baby.name.trim().split(" ").let { p -> if (p.size > 1) "${p.first()} ${p.last().first()}." else p.first() }
    // Logo: küçük Nini (yuvarlak gövde + iki göz) ve uygulama adı
    b.rect(M, 34f, 16f, 16f, PRIMARY, r = 4f)
    b.dot(M + 5.2f, 41f, 2.6f, 0xFFFFFCF7); b.dot(M + 10.8f, 41f, 2.6f, 0xFFFFFCF7)
    b.dot(M + 5.2f, 41f, 1f, PRIMARY); b.dot(M + 10.8f, 41f, 1f, PRIMARY)
    b.text(M + 22f, 46f, "BabyLog · Doktor raporu", 9f, weight = 600, color = INK)
    b.text(R, 46f, "$short · ${periodText(m.from, m.to)}", 8f, color = MUTED, right = true)
    b.line(M, 58f, R, 58f, 0.8f, PRIMARY)
    b.text(M, 88f, title, 17f, weight = 600, color = INK)
    body(b, 104f)
    b.line(M, FOOT_Y - 12f, R, FOOT_Y - 12f, 0.5f, RULE)
    b.text(M, FOOT_Y, DISCLAIMER, 7f, color = MUTED)
    b.text(R, FOOT_Y, "Sayfa $n / 5", 7f, color = MUTED, right = true)
    return b.ops.toList()
}

private fun sectionLabel(b: PdfBuilder, y: Float, t: String, x: Float = M) = b.text(x, y, t.uppercase(), 7.5f, weight = 700, color = INK)

/** KPI kartları satırı: (etiket, değer, alt satır, alt satır uyarı mı). */
private fun kpis(b: PdfBuilder, y: Float, items: List<KPI>, h: Float = 54f): Float {
    val gap = 8f
    val w = (CW - gap * (items.size - 1)) / items.size
    items.forEachIndexed { i, k ->
        val x = M + i * (w + gap)
        b.rect(x, y, w, h, 0xFFFFFFFF, fill = false, stroke = 0.6f, r = 6f)
        b.rect(x, y, w, h, RULE, fill = false, stroke = 0.6f, r = 6f)
        b.text(x + 9f, y + 14f, k.label, 7.5f, color = MUTED)
        b.text(x + 9f, y + 33f, k.value, 15f, weight = 600, color = PRIMARY)
        if (k.sub.isNotEmpty()) b.text(x + 9f, y + 46f, k.sub, 6.8f, color = if (k.warn) WARN else MUTED, weight = if (k.warn) 600 else 400)
    }
    return y + h
}
private class KPI(val label: String, val value: String, val sub: String = "", val warn: Boolean = false)

// ------------------------------------------------------------ grafik yardımcıları

private class Axis(val min: Double, val max: Double, val step: Double)
private fun niceAxis(lo: Double, hi: Double, ticks: Int = 4, zero: Boolean = true): Axis {
    var a = if (zero) 0.0 else lo; var z = hi
    if (z <= a) z = a + 1
    val raw = (z - a) / ticks
    val mag = generateSequence(1.0) { it * 10 }.takeWhile { it <= raw }.lastOrNull() ?: 0.1
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * mag }.firstOrNull { it >= raw } ?: (10 * mag)
    a = kotlin.math.floor(a / step) * step; z = kotlin.math.ceil(z / step) * step
    return Axis(a, z, step)
}

/** Izgara + y ekseni etiketleri; değer → y dönüştürücüsü döner. */
private fun grid(b: PdfBuilder, x: Float, y: Float, w: Float, h: Float, ax: Axis, digits0: Int = 0): (Double) -> Float {
    val digits = if (kotlin.math.abs(ax.step - kotlin.math.round(ax.step)) > 1e-6) maxOf(digits0, 1) else digits0
    val toY = { v: Double -> (y + h - (v - ax.min) / (ax.max - ax.min) * h).toFloat() }
    var v = ax.min
    while (v <= ax.max + 1e-6) {
        val yy = toY(v)
        b.line(x, yy, x + w, yy, 0.4f, GRID)
        b.text(x - 5f, yy + 2.5f, trNum(v, digits), 6.5f, color = MUTED, right = true)
        v += ax.step
    }
    return toY
}

/** Yığılmış çubuk grafik. series: her sütun için katman değerleri (alttan üste). */
private fun stackedBars(
    b: PdfBuilder, x: Float, y: Float, w: Float, h: Float, labels: List<String>, series: List<List<Double>?>, colors: List<Long>,
    totalLabel: (Double) -> String, digits: Int = 0, ax: Axis? = null, ongoing: List<Boolean> = emptyList(),
) {
    val maxV = series.maxOfOrNull { it?.sum() ?: 0.0 } ?: 0.0
    val axis = ax ?: niceAxis(0.0, maxV)
    val toY = grid(b, x, y, w, h, axis, digits)
    val n = labels.size.coerceAtLeast(1)
    val slot = w / n
    val bw = (slot * 0.58f).coerceAtMost(34f)
    labels.forEachIndexed { i, l ->
        val cx = x + slot * i + slot / 2
        val vals = series.getOrNull(i)
        if (vals == null) {
            b.text(cx, y + h - 4f, if (ongoing.getOrNull(i) == true) "sürüyor" else "eksik", 6f, color = MUTED, center = true)
        } else {
            var acc = 0.0
            vals.forEachIndexed { k, v ->
                if (v <= 0) return@forEachIndexed
                val y0 = toY(acc); val y1 = toY(acc + v)
                b.rect(cx - bw / 2, y1, bw, y0 - y1, colors[k % colors.size])
                acc += v
            }
            if (acc > 0) b.text(cx, toY(acc) - 3f, totalLabel(acc), 6.5f, weight = 600, color = INK, center = true)
        }
        if (n <= 16 || i % 2 == 0) b.text(cx, y + h + 10f, l, 6.3f, color = MUTED, center = true)
    }
}

/** Alan dolgulu çizgi grafik; null değerler atlanır. band: bu değerin üstü uyarı bandı. */
private fun lineChart(
    b: PdfBuilder, x: Float, y: Float, w: Float, h: Float, labels: List<String>, values: List<Double?>,
    fmt: (Double) -> String, color: Long = PRIMARY, ax: Axis? = null, digits: Int = 0,
    band: Double? = null, bandLabel: String? = null, pointColor: (Double) -> Long = { color },
) {
    val nn = values.filterNotNull()
    val axis = ax ?: niceAxis(nn.minOrNull() ?: 0.0, nn.maxOrNull() ?: 1.0, zero = false)
    if (band != null && band < axis.max) {
        val by = ((y + h - (band - axis.min) / (axis.max - axis.min) * h).toFloat()).coerceIn(y, y + h)
        b.rect(x, y, w, by - y, WARN_BG)
        b.line(x, by, x + w, by, 0.6f, WARN, dashed = true)
        bandLabel?.let { b.text(x + w - 3f, y + 9f, it, 6.5f, weight = 600, color = WARN, right = true) }
    }
    val toY = grid(b, x, y, w, h, axis, digits)
    val n = labels.size
    val step = if (n > 1) w / (n - 1) else 0f
    fun px(i: Int) = if (n > 1) x + step * i else x + w / 2
    val pts = values.mapIndexedNotNull { i, v -> v?.let { px(i) to toY(it) } }
    if (pts.size > 1) {
        b.fill(listOf(pts.first().first to y + h) + pts + listOf(pts.last().first to y + h), if (color == PRIMARY) PRIMARY_SOFT else 0x22C98A3C)
        b.poly(pts, 1.4f, color)
    }
    values.forEachIndexed { i, v ->
        if (v != null) {
            val pc = pointColor(v)
            b.dot(px(i), toY(v), 2.6f, pc); b.dot(px(i), toY(v), 1.3f, 0xFFFFFFFF)
            b.text(px(i), toY(v) - 5f, fmt(v), 6.5f, weight = 600, color = if (pc == WARN) WARN else INK, center = true)
        }
    }
    val every = if (n > 16) 2 else 1
    labels.forEachIndexed { i, l -> if (i % every == 0) b.text(px(i), y + h + 10f, l, 6.3f, color = MUTED, center = true) }
}

private fun legend(b: PdfBuilder, x: Float, y: Float, items: List<Pair<Long, String>>) {
    var cx = x
    items.forEach { (c, t) ->
        b.rect(cx, y - 5.5f, 6f, 6f, c, r = 1f)
        b.text(cx + 9f, y, t, 6.8f, color = MUTED)
        cx += 9f + approxWidth(t, 6.8f) + 12f
    }
}

private fun noData(b: PdfBuilder, x: Float, y: Float, w: Float, h: Float, t: String = "Bu dönemde kayıt yok") {
    b.rect(x, y, w, h, CARD, r = 6f)
    b.text(x + w / 2, y + h / 2 + 3f, t, 8f, color = MUTED, center = true)
}

// ------------------------------------------------------------ 1 · Özet

private fun pageSummary(b: PdfBuilder, y0: Float, m: ReportModel) {
    val inp = m.input
    var y = y0
    // Bebek kartı
    val birth = LocalDate.parse(inp.baby.birthDate.take(10))
    b.rect(M, y, CW, 60f, PRIMARY_BG, r = 8f)
    b.dot(M + 30f, y + 30f, 17f, PRIMARY)
    b.text(M + 30f, y + 35.5f, inp.baby.name.take(1).uppercase(), 15f, weight = 700, color = 0xFFFFFFFF, center = true)
    b.text(M + 58f, y + 22f, inp.baby.name, 12f, weight = 700, color = INK)
    val sex = when (sexOf(inp.baby)) { com.berkeozkul.babylog.model.Sex.GIRL -> " · Kız"; com.berkeozkul.babylog.model.Sex.BOY -> " · Erkek"; else -> "" }
    val ageDays = (inp.today.toEpochDays() - birth.toEpochDays()).toInt()
    val ageTxt = if (ageDays < 90) "${ageDays / 7} hafta ${ageDays % 7} gün" else inp.ageText()
    b.text(M + 58f, y + 35f, "Doğum ${dFull(birth)} · $ageTxt$sex", 8f, color = INK)
    val bw0 = inp.birthWeight()
    val firstH = inp.growth.filter { it.heightCm != null }.minByOrNull { it.date }?.heightCm
    val bl = listOfNotNull(bw0?.let { "Doğum kilosu ${trNum(it, 2)} kg" }, firstH?.let { "Boy ${trNum(it)} cm" }).joinToString(" · ")
    if (bl.isNotEmpty()) b.text(M + 58f, y + 47f, bl, 8f, color = INK)
    val appt = inp.doctorItems.filter { it.kind == "APPT" && it.done == 0L && it.date >= inp.today.toString() }.minByOrNull { it.date }
    if (appt != null) {
        val ad = runCatching { LocalDate.parse(appt.date.take(10)) }.getOrNull()
        b.text(R - 12f, y + 24f, "Kontrol: ${ad?.let { "${it.dayOfMonth} ${MONTHS_FULL[it.monthNumber - 1]}" } ?: appt.date}", 7.8f, color = MUTED, right = true)
        val dr = listOfNotNull(appt.m().doctor, appt.m().type ?: appt.text.takeIf { it.isNotBlank() }).joinToString(" · ")
        if (dr.isNotEmpty()) b.text(R - 12f, y + 36f, dr.take(40), 7.8f, color = MUTED, right = true)
    }
    y += 72f

    // 4 KPI (önceki dönemle farkı)
    val prevSleep = m.prevAvg { it.total }; val prevFeed = m.prevAvg { it.feedCount }; val prevWet = m.prevAvg { it.wet }
    val lastW = inp.growth.filter { it.weightKg != null && it.date.take(10) <= inp.to.toString() }.maxByOrNull { it.date }
    y = kpis(b, y, listOf(
        KPI("Günlük uyku", m.sleepAvg?.let { hm(it.toInt()) } ?: "—",
            m.sleepAvg?.let { s -> "ort." + (prevSleep?.let { p -> if (kotlin.math.abs(s - p) < 1) " · önceki dönemle aynı" else " · önceki dönem ${signedMin((s - p).toInt())}" } ?: "") }.orEmpty()),
        KPI("Beslenme", m.feedAvg?.let { "${trNum(it)} / gün" } ?: "—",
            listOfNotNull(m.intervalAvg?.let { "ort. aralık ${hmShort(it.toInt())}" }, prevFeed?.let { p -> m.feedAvg?.let { prevDiff(it - p) } }).joinToString(" · ")),
        KPI("Kilo", lastW?.weightKg?.let { "${trNum(it, 2)} kg" } ?: "—",
            lastW?.weightKg?.let { w -> bw0?.let { "${signed(w - it, 2)} kg doğumdan" } }.orEmpty()),
        KPI("Bez", m.wetAvg?.let { "${trNum(it)} ıslak" } ?: "—",
            m.dirtyAvg?.let { "${trNum(it)} kirli / gün" + (prevWet?.let { p -> m.wetAvg?.let { w -> " · " + prevDiff(w - p) } } ?: "") }.orEmpty(),
            warn = (m.wetAvg ?: 6.0) < 6.0),
    ), h = 58f)
    y += 18f

    // Bu dönemin özeti
    sectionLabel(b, y, if (m.nDays <= 7) "Bu haftanın özeti" else "Bu dönemin özeti"); y += 8f
    val bullets = summaryBullets(m)
    bullets.take(5).forEach { (good, t) ->
        val lines = wrap(t, 8f, CW - 36f).take(2)
        val h = 10f + lines.size * 10.5f
        b.rect(M, y, CW, h, if (good) 0xFFEEF5F3 else WARN_BG, r = 5f)
        b.dot(M + 11f, y + 10.5f, 2.6f, if (good) PRIMARY else WARN)
        lines.forEachIndexed { i, l -> b.text(M + 22f, y + 13f + i * 10.5f, l, 8f, color = INK, weight = if (!good && i == 0) 500 else 400) }
        y += h + 4f
    }
    y += 10f

    // Günlük uyku çubuğu (gece/gündüz)
    sectionLabel(b, y, if (m.weekly) "Haftalık ortalama · günlük uyku" else "Son ${m.nDays} gün · günlük uyku"); y += 14f
    val chartH = 120f
    if (m.full.isEmpty()) noData(b, M + 18f, y, CW - 18f, chartH) else
        stackedBars(b, M + 18f, y, CW - 18f, chartH, m.buckets.map { it.label },
            m.buckets.map { bk -> bk.avg { it.night }?.let { n -> listOf(n / 60.0, (bk.avg { it.dayMin } ?: 0.0) / 60.0) } },
            listOf(PRIMARY, SECOND), { trNum(it) }, ongoing = m.buckets.map { it.ongoing })
    y += chartH + 22f
    legend(b, M + 18f, y, listOf(PRIMARY to "Gece", SECOND to "Gündüz (saat)"))
    y += 22f

    // Ebeveynin soruları
    sectionLabel(b, y, "Ebeveynin soruları"); y += 14f
    val qs = inp.questions()
    if (qs.isEmpty()) { b.text(M, y, "Bu kontrol için soru eklenmedi.", 8f, color = MUTED) }
    var shown = 0
    for ((i, q) in qs.withIndex()) {
        val lines = wrap("${i + 1}. ${q.text}", 8.3f, CW - 8f)
        if (y + lines.size * 11.5f > FOOT_Y - 24f) break
        lines.forEach { l -> b.text(M + 4f, y, l, 8.3f, color = INK); y += 11.5f }
        y += 2f; shown++
    }
    if (shown < qs.size) b.text(M + 4f, y, "… ve ${qs.size - shown} soru daha (5. sayfa)", 7.5f, color = MUTED)
}

/** Otomatik "özet" maddeleri: (olumlu mu, metin). Dikkat maddeleri "Dikkat:" ile başlar. */
private fun summaryBullets(m: ReportModel): List<Pair<Boolean, String>> {
    val out = mutableListOf<Pair<Boolean, String>>()
    val inp = m.input
    m.longestDay?.takeIf { it.longest > 0 }?.let { d ->
        val prev = m.prevLongest
        if (prev != null && d.longest > prev + 10) out += true to "Gece uykusu düzenleniyor: en uzun kesintisiz uyku ${hm(d.longest)} (önceki dönem ${hm(prev)})."
        else if (prev != null && d.longest < prev - 30) out += false to "Dikkat: en uzun kesintisiz uyku kısaldı: ${hm(d.longest)} (önceki dönem ${hm(prev)})."
        else out += true to "En uzun kesintisiz uyku ${hm(d.longest)} (${dm(d.date)})."
    }
    // Süt miktarı: dönemin ilk ve son yarısı
    val mlDays = m.full.filter { it.ml > 0 }
    if (mlDays.size >= 4) {
        val h = mlDays.size / 2
        val a = mlDays.take(h).map { it.ml }.average(); val z = mlDays.drop(h).map { it.ml }.average()
        val pct = if (a > 0) (z - a) / a * 100 else 0.0
        when {
            pct >= 10 -> out += true to "Süt miktarı artıyor: günlük ${a.toInt()} → ${z.toInt()} ml (+%${pct.toInt()})."
            pct <= -15 -> out += false to "Dikkat: süt miktarı azalıyor: günlük ${a.toInt()} → ${z.toInt()} ml (−%${(-pct).toInt()})."
            else -> out += true to "Süt miktarı dengeli: günde ortalama ${mlDays.map { it.ml }.average().toInt()} ml."
        }
    }
    // Ateş
    m.temps.filter { it.second >= 38.0 }.groupBy { it.first.date }.forEach { (d, l) ->
        val mx = l.maxOf { it.second }
        val next = m.temps.filter { it.first.date == d.plus(1, DateTimeUnit.DAY) }
        val tail = when { l.size == 1 && next.isNotEmpty() && next.all { it.second < 37.5 } -> " · tek ölçüm, ertesi gün normal"; l.size > 1 -> " · ${l.size} ölçüm"; else -> "" }
        out += false to "Dikkat: ${d.dayOfMonth} ${MONTHS_FULL[d.monthNumber - 1]}’ta ${trNum(mx)} °C ateş$tail."
    }
    m.wetAvg?.let { if (it < 6.0) out += false to "Dikkat: ıslak bez günde ortalama ${trNum(it)} (6’nın altında)." }
    inp.overdueVaccines().takeIf { it.isNotEmpty() }?.let { out += false to "Dikkat: gecikmiş aşı: ${it.joinToString(", ") { v -> v.def.name }}." }
    // Tekrarlayan gece uyanması: son 3 gecede 01–04 arası başlayan uyku
    val wakes = m.days.takeLast(3).count { d -> d.sleeps.any { (s, _) -> s in 60..240 } }
    if (wakes == 3) out += false to "Dikkat: son 3 gece 01:00–04:00 arasında uyanıp yeniden uyuma tekrarlıyor."
    if (m.cov.excluded.any { it.second == "eksik kayıt" }) out += false to "Dikkat: ${m.cov.excluded.count { it.second == "eksik kayıt" }} günde kayıt eksik; bu günler ortalamalara katılmadı."
    if (out.isEmpty()) out += true to "Bu dönemde belirgin bir değişiklik görülmedi."
    return out.sortedBy { !it.first }
}

// ------------------------------------------------------------ 2 · Uyku

private fun pageSleep(b: PdfBuilder, y0: Float, m: ReportModel) {
    var y = y0
    val nightWin = m.full.flatMap { d -> d.sleeps.filter { (s, _) -> s >= 19 * 60 } }.takeIf { it.isNotEmpty() }?.let { l ->
        val st = l.map { it.first }.average().toInt()
        val en = m.full.flatMap { d -> d.sleeps.filter { (s, len) -> s < 12 * 60 && s + len in 4 * 60..10 * 60 }.map { it.first + it.second } }.takeIf { it.isNotEmpty() }?.average()?.toInt()
        "ort. ${hhmm(st)}" + (en?.let { "–${hhmm(it)}" } ?: "")
    } ?: "ort."
    y = kpis(b, y, listOf(
        KPI("Gece uykusu", m.nightAvg?.let { hm(it.toInt()) } ?: "—", nightWin),
        KPI("Gündüz", m.dayAvg?.let { hm(it.toInt()) } ?: "—", m.napsAvg?.let { "${trNum(it)} şekerleme" }.orEmpty()),
        KPI("En uzun", m.longestDay?.let { hm(it.longest) } ?: "—", m.longestDay?.let { "${dm(it.date)} gecesi" }.orEmpty()),
        KPI("Uyanık pencere", m.awakeAvg?.let { hm(it.toInt()) } ?: "—", "ort."),
    ))
    y += 22f

    // 24 saatlik gün şeridi
    sectionLabel(b, y, "Günlük dağılım · 24 saat"); y += 10f
    val n = m.days.size
    val rowH = (230f / n).coerceIn(6f, 14f)
    val x0 = M + 34f; val w = CW - 34f
    m.days.forEachIndexed { i, d ->
        val ry = y + i * rowH
        b.text(M, ry + rowH * 0.72f, dm(d.date), (rowH * 0.62f).coerceAtMost(7f), color = if (d.complete) MUTED else 0xFFAAB0AA)
        b.rect(x0, ry + rowH * 0.18f, w, rowH * 0.64f, 0xFFF2F3EF, r = 1.5f)
        d.sleeps.forEach { (s, len) ->
            val a = s.coerceAtMost(1440); val z = (s + len).coerceAtMost(1440)
            b.rect(x0 + w * a / 1440f, ry + rowH * 0.18f, (w * (z - a) / 1440f).coerceAtLeast(1f), rowH * 0.64f, PRIMARY, r = 1.5f)
        }
        d.feeds.forEach { t -> b.rect(x0 + w * t / 1440f - 0.7f, ry + rowH * 0.12f, 1.4f, rowH * 0.76f, FEED) }
    }
    y += n * rowH + 4f
    listOf(0, 6, 12, 18, 24).forEach { h -> b.text(x0 + w * h / 24f, y + 7f, h.toString().padStart(2, '0'), 6.5f, color = MUTED, center = true) }
    y += 18f
    legend(b, x0, y, listOf(PRIMARY to "uyku", FEED to "beslenme"))
    y += 24f

    // Gece / gündüz yığılmış çubuk
    sectionLabel(b, y, "Gece ve gündüz uykusu (saat)" + if (m.weekly) " · haftalık ortalama" else ""); y += 14f
    val ch = 112f
    if (m.full.isEmpty()) noData(b, M + 18f, y, CW - 18f, ch) else
        stackedBars(b, M + 18f, y, CW - 18f, ch, m.buckets.map { it.label },
            m.buckets.map { bk -> bk.avg { it.night }?.let { listOf(it / 60.0, (bk.avg { d -> d.dayMin } ?: 0.0) / 60.0) } },
            listOf(PRIMARY, SECOND), { trNum(it) }, ongoing = m.buckets.map { it.ongoing })
    y += ch + 20f
    legend(b, M + 18f, y, listOf(PRIMARY to "Gece", SECOND to "Gündüz"))
    y += 24f

    // En uzun kesintisiz uyku
    sectionLabel(b, y, "En uzun kesintisiz uyku (saat)"); y += 14f
    val lh = (FOOT_Y - 40f - y).coerceIn(60f, 110f)
    val vals = m.buckets.map { bk -> bk.max { it.longest }?.takeIf { it > 0 }?.let { it / 60.0 } }
    if (vals.all { it == null }) noData(b, M + 18f, y, CW - 18f, lh) else
        lineChart(b, M + 18f, y, CW - 18f, lh, m.buckets.map { it.label }, vals, { trNum(it) }, digits = 1)
}

// ------------------------------------------------------------ 3 · Beslenme ve bez

private fun pageFeed(b: PdfBuilder, y0: Float, m: ReportModel) {
    var y = y0
    y = kpis(b, y, listOf(
        KPI("Beslenme sayısı", m.feedAvg?.let { "${trNum(it)} / gün" } ?: "—", "toplam ${m.full.sumOf { it.feedCount }}"),
        KPI("Emzirme süresi", m.nurseMinAvg?.let { hm(it.toInt()) } ?: "—", "ort. seans"),
        KPI("Süt (biberon)", m.mlAvg?.takeIf { it > 0 }?.let { "${it.toInt()} ml" } ?: "—", "ort. / gün"),
        KPI("Islak bez", m.wetAvg?.let { "${trNum(it)} / gün" } ?: "—",
            m.wetAvg?.let { if (it >= 6) "yeterli hidrasyon işareti" else "Dikkat: 6’nın altında" }.orEmpty(), warn = (m.wetAvg ?: 6.0) < 6.0),
    ))
    y += 22f

    // Süt ml çizgisi
    sectionLabel(b, y, "Günlük süt miktarı (ml)" + if (m.weekly) " · haftalık ortalama" else ""); y += 14f
    val mlVals = m.buckets.map { bk -> bk.avg { it.ml }?.takeIf { it > 0 } }
    if (mlVals.all { it == null }) noData(b, M + 22f, y, CW - 22f, 104f, "Bu dönemde biberon (ml) kaydı yok") else
        lineChart(b, M + 22f, y, CW - 22f, 104f, m.buckets.map { it.label }, mlVals, { it.toInt().toString() })
    y += 104f + 30f

    // Beslenme türü halkası | Bez yığılmış çubuk
    val colW = (CW - 24f) / 2
    sectionLabel(b, y, "Beslenme türü"); sectionLabel(b, y, "Bez · ıslak / kirli", M + colW + 24f)
    y += 14f
    val (l, r, bt) = m.feedShare
    val tot = l + r + bt
    val cx = M + 46f; val cy = y + 48f
    if (tot <= 0) noData(b, M, y, colW, 96f) else {
        var start = -90f
        listOf(l to PRIMARY, r to SECOND, bt to FEED).forEach { (v, c) ->
            val sw = (v / tot * 360).toFloat()
            b.arc(cx, cy, 34f, start, sw, 12f, c); start += sw
        }
        val pcts = listOf(l, r, bt).map { kotlin.math.round(it / tot * 100).toInt() }
        listOf("Sol", "Sağ", "Biberon (süt)").forEachIndexed { i, t ->
            val ly = y + 32f + i * 15f
            b.rect(M + 100f, ly - 6f, 7f, 7f, listOf(PRIMARY, SECOND, FEED)[i], r = 1f)
            b.text(M + 112f, ly, t, 8f, color = INK)
            b.text(M + colW, ly, "%${pcts[i]}", 8f, weight = 600, color = INK, right = true)
        }
    }
    val dx = M + colW + 24f + 14f
    if (m.full.isEmpty()) noData(b, dx - 14f, y, colW, 96f) else
        stackedBars(b, dx, y, colW - 14f, 92f, m.buckets.map { it.label },
            m.buckets.map { bk -> bk.avg { it.wet }?.let { listOf(it, bk.avg { d -> d.dirty } ?: 0.0) } },
            listOf(PRIMARY, FEED), { trNum(it) }, ongoing = m.buckets.map { it.ongoing })
    y += 92f + 20f
    legend(b, dx, y, listOf(PRIMARY to "Islak", FEED to "Kirli (adet" + (if (m.weekly) ", gün ort.)" else ")")))
    y += 26f

    // Beslenme aralıkları histogramı
    sectionLabel(b, y, "Beslenme aralıkları"); y += 12f
    val bins = listOf("<2 sa" to (0 until 120), "2–3" to (120 until 180), "3–4" to (180 until 240), "4–5" to (240 until 300), ">5" to (300..100000))
    val counts = bins.map { (_, rg) -> m.intervals.count { it in rg } }
    val hh = 64f
    if (m.intervals.isEmpty()) noData(b, M, y, CW, hh) else {
        val mx = counts.max().coerceAtLeast(1)
        val bw = CW / bins.size
        counts.forEachIndexed { i, c ->
            val h = hh * c / mx
            b.rect(M + i * bw + 1f, y + hh - h, bw - 2f, h.coerceAtLeast(1.5f), if (i == counts.indexOf(mx)) PRIMARY else SECOND, r = 2f)
            if (c > 0) b.text(M + i * bw + bw / 2, y + hh - h - 3f, c.toString(), 7f, weight = 600, color = INK, center = true)
            b.text(M + i * bw + bw / 2, y + hh + 10f, bins[i].first + if (i in 1..3) " sa" else "", 7f, color = MUTED, center = true)
        }
        y += hh + 24f
        val top = bins[counts.indexOf(mx)].first
        val long = counts.last()
        val nightLong = m.intervals.size
        b.text(M, y, "En sık aralık $top${if (top.contains("–")) " saat" else ""}." + if (long > 0) " 5 saatten uzun aralık $long kez." else "", 8f, color = INK)
        if (nightLong < 3) b.text(M, y + 11f, "Aralık sayısı az; yorum için daha fazla kayıt gerekir.", 7.5f, color = MUTED)
    }
}

// ------------------------------------------------------------ 4 · Büyüme ve sağlık

private fun pageHealth(b: PdfBuilder, y0: Float, m: ReportModel) {
    val inp = m.input
    var y = y0
    val birth = LocalDate.parse(inp.baby.birthDate.take(10))
    val sx = sexOf(inp.baby)
    val pts = inp.growth.mapNotNull { g -> runCatching { LocalDate.parse(g.date.take(10)) }.getOrNull()?.let { it to g } }.filter { it.first <= inp.to }.sortedBy { it.first }
    fun ageM(d: LocalDate) = (d.toEpochDays() - birth.toEpochDays()) / 30.44f
    fun pct(metric: GrowthMetric, d: LocalDate, v: Double) = sx?.let { "%${whoPercentile(metric, it, ageM(d), v.toFloat())}" }
    val w = pts.lastOrNull { it.second.weightKg != null }; val h = pts.lastOrNull { it.second.heightCm != null }; val hc = pts.lastOrNull { it.second.headCm != null }
    val bw0 = inp.birthWeight()
    val gain = if (w != null && bw0 != null && w.first > birth) ((w.second.weightKg!! - bw0) * 1000 / (w.first.toEpochDays() - birth.toEpochDays())) else null
    y = kpis(b, y, listOf(
        KPI("Kilo", w?.let { "${trNum(it.second.weightKg!!, 2)} kg" } ?: "—", w?.let { pct(GrowthMetric.WEIGHT, it.first, it.second.weightKg!!)?.let { p -> "$p persentil civarı" } }.orEmpty()),
        KPI("Boy", h?.let { "${trNum(it.second.heightCm!!)} cm" } ?: "—", h?.let { pct(GrowthMetric.HEIGHT, it.first, it.second.heightCm!!)?.let { p -> "$p persentil" } }.orEmpty()),
        KPI("Baş çevresi", hc?.let { "${trNum(it.second.headCm!!)} cm" } ?: "—", hc?.let { runCatching { pct(GrowthMetric.HEAD, it.first, it.second.headCm!!) }.getOrNull()?.let { p -> "$p persentil" } }.orEmpty()),
        KPI("Günlük artış", gain?.let { "${it.toInt()} g" } ?: "—", "doğumdan beri ort."),
    ))
    y += 22f

    // Kilo çizgisi (kontrollere göre)
    sectionLabel(b, y, "Kilo · kontrollere göre (kg)"); y += 14f
    val wp = pts.filter { it.second.weightKg != null }
    val ch = 96f
    if (wp.size < 2) noData(b, M + 18f, y, CW - 18f, ch, "Grafik için en az 2 kilo ölçümü gerekir") else {
        fun lab(d: LocalDate): String { val dd = (d.toEpochDays() - birth.toEpochDays()).toInt(); return when { dd <= 0 -> "Doğum"; dd < 14 -> "$dd. gün"; dd < 60 -> "${dd / 7}. hf"; else -> "${(dd / 30.44).toInt()}. ay" } }
        val vals = wp.takeLast(10)
        lineChart(b, M + 18f, y, CW - 18f, ch, vals.map { lab(it.first) }, vals.map { it.second.weightKg }, { trNum(it, 2) }, digits = 0)
    }
    y += ch + 20f
    // İlk günlerdeki kayıp (%)
    if (bw0 != null) {
        val early = wp.filter { (it.first.toEpochDays() - birth.toEpochDays()) in 1..14 }
        val low = early.minByOrNull { it.second.weightKg!! }
        if (low != null && low.second.weightKg!! < bw0) {
            val loss = (bw0 - low.second.weightKg!!) / bw0 * 100
            val back = wp.firstOrNull { it.first > low.first && it.second.weightKg!! >= bw0 }
            val txt = "${low.first.toEpochDays() - birth.toEpochDays()}. günde %${trNum(loss)} kayıp" +
                (back?.let { ", ${it.first.toEpochDays() - birth.toEpochDays()}. günde doğum kilosuna dönüş." } ?: ".")
            b.text(M, y, (if (loss >= 10) "Dikkat: " else "") + txt, 7.8f, color = if (loss >= 10) WARN else INK, weight = if (loss >= 10) 600 else 400)
            y += 12f
        }
    }
    y += 12f

    // Ateş
    sectionLabel(b, y, "Ateş ölçümleri (°C)"); y += 14f
    val th = 84f
    if (m.temps.isEmpty()) noData(b, M + 22f, y, CW - 22f, th, "Bu dönemde ateş ölçümü yok") else {
        val t = m.temps.takeLast(14)
        val ax = niceAxis(minOf(36.0, t.minOf { it.second }), maxOf(39.0, t.maxOf { it.second }), ticks = 3, zero = false).let { Axis(it.min, it.max, 1.5) }
        lineChart(b, M + 22f, y, CW - 22f, th, t.map { dm(it.first.date) }, t.map { it.second }, { trNum(it) }, ax = ax, digits = 1,
            band = 38.0, bandLabel = "38 °C üstü", pointColor = { if (it >= 38.0) WARN else PRIMARY })
    }
    y += th + 28f

    // Aşılar | İlaç ve vitamin
    val colW = (CW - 24f) / 2
    val x2 = M + colW + 24f
    sectionLabel(b, y, "Aşılar"); sectionLabel(b, y, "İlaç ve vitamin", x2)
    y += 8f
    val vs = inp.vaccines()
    val done = vs.filter { it.doneDate != null }.sortedBy { it.doneDate }.takeLast(4)
    val overdue = vs.filter { it.overdue }.take(3)
    val next = vs.filter { it.doneDate == null && !it.overdue && it.def.mandatory }.sortedBy { it.due }.take(2)
    val vRows = done.map { Triple(it.def.name, "Yapıldı · " + runCatching { dm(LocalDate.parse(it.doneDate!!.take(10))) }.getOrDefault(""), PRIMARY) } +
        overdue.map { Triple(it.def.name, "Gecikti · ${dm(it.due)}", WARN) } +
        next.map { Triple(it.def.name, "Planlı · ${dm(it.due)}", MUTED) }
    var yl = y
    if (vRows.isEmpty()) { b.text(M, yl + 14f, "Aşı kaydı yok", 8f, color = MUTED); yl += 20f }
    vRows.take(8).forEach { (n, s, c) ->
        b.text(M, yl + 13f, n.take(30), 7.8f, color = INK)
        b.text(M + colW, yl + 13f, s, 7.8f, weight = 600, color = c, right = true)
        b.line(M, yl + 19f, M + colW, yl + 19f, 0.4f, GRID); yl += 19f
    }
    // İlaçlar: dönemdeki MED kayıtları ada göre + günlük takviyeler
    val meds = inp.events.filter { it.type == "MED" }.groupBy { it.detail.orEmpty().substringBefore(" · ").trim().ifEmpty { "İlaç" } }
    val careRows = inp.careNames.map { (k, name) ->
        val n = inp.careDone[k].orEmpty().count { d -> runCatching { LocalDate.parse(d) }.getOrNull()?.let { it in inp.from..inp.to } == true }
        Triple(name, if (n == 0) "Bu dönemde işaret yok" else (inp.careTimes[k] ?: 1).let { t -> if (t > 1) "${inp.careDoses[k] ?: 0}/${m.nDays * t} doz" else "$n/${m.nDays} gün" }, if (n == 0) MUTED else PRIMARY)
    }
    val medRows = meds.map { (n, l) ->
        val last = l.maxOf { it.at }.let { runCatching { dm(LocalDate.parse(it.take(10))) }.getOrDefault("") }
        Triple(n, "${l.size} kez · $last", FEED)
    }
    var yr = y
    val rows = careRows + medRows
    if (rows.isEmpty()) b.text(x2, yr + 14f, "Bu dönemde ilaç kaydı yok", 8f, color = MUTED)
    rows.take(8).forEach { (n, s, c) ->
        b.text(x2, yr + 13f, n.take(30), 7.8f, color = INK)
        b.text(R, yr + 13f, s, 7.8f, weight = 600, color = c, right = true)
        b.line(x2, yr + 19f, R, yr + 19f, 0.4f, GRID); yr += 19f
    }
}

// ------------------------------------------------------------ 5 · Notlar ve sorular

private fun pageNotes(b: PdfBuilder, y0: Float, m: ReportModel) {
    val inp = m.input
    var y = y0
    sectionLabel(b, y, "Semptomlar ve notlar"); y += 8f
    val notes = inp.events.filter { it.type in setOf("SYMPTOM", "NOTE", "TEMP", "MED") && !it.detail.isNullOrBlank() }
        .filter { it.type != "TEMP" || (tempOf(it) ?: 0.0) >= 38.0 }.sortedByDescending { it.at }
    if (notes.isEmpty()) { b.text(M, y + 14f, "Bu dönemde semptom veya not kaydı yok.", 8f, color = MUTED); y += 24f }
    var shown = 0
    for (e in notes) {
        val t = ldt(e)
        val whenTxt = t?.let { "${dm(it.date)} ${hhmm(it.hour * 60 + it.minute)}" }.orEmpty()
        val label = when (e.type) { "TEMP" -> "Ateş ${e.detail}"; "MED" -> "İlaç: ${e.detail}"; else -> e.detail.orEmpty() }
        val lines = wrap(label, 8f, CW - 150f).take(3)
        val rh = 8f + lines.size * 10.5f
        if (y + rh > 470f) break
        b.text(M, y + 12f, whenTxt, 7.8f, weight = 600, color = if (e.type == "TEMP") WARN else INK)
        lines.forEachIndexed { i, l -> b.text(M + 78f, y + 12f + i * 10.5f, l, 8f, color = if (e.type == "TEMP") WARN else INK) }
        b.text(R, y + 12f, e.author?.takeIf { it.isNotBlank() } ?: "—", 7.8f, color = MUTED, right = true)
        b.line(M, y + rh + 2f, R, y + rh + 2f, 0.4f, GRID)
        y += rh + 4f; shown++
    }
    if (shown < notes.size) { b.text(M, y + 10f, "… ve ${notes.size - shown} kayıt daha", 7.5f, color = MUTED); y += 14f }
    y += 18f

    // Nini'nin gözlemleri
    sectionLabel(b, y, "Nini’nin gözlemleri"); y += 8f
    val obs = niniObservations(m)
    val boxH = 18f + obs.size * 13f
    b.rect(M, y, CW, boxH, RULE, fill = false, stroke = 0.6f, r = 6f)
    // Nini: gövde + gözler
    b.rect(M + 12f, y + boxH / 2 - 13f, 26f, 26f, PRIMARY, r = 11f)
    b.dot(M + 20f, y + boxH / 2 - 3f, 4.5f, 0xFFFFFCF7); b.dot(M + 30f, y + boxH / 2 - 3f, 4.5f, 0xFFFFFCF7)
    b.dot(M + 20f, y + boxH / 2 - 3f, 1.8f, PRIMARY); b.dot(M + 30f, y + boxH / 2 - 3f, 1.8f, PRIMARY)
    obs.forEachIndexed { i, t ->
        b.dot(M + 56f, y + 15f + i * 13f, 1.4f, INK)
        b.text(M + 62f, y + 18f + i * 13f, t, 7.8f, color = INK)
    }
    y += boxH + 22f

    // Doktorun notları: çizgili boş alan
    sectionLabel(b, y, "Doktorun notları"); y += 8f
    val dh = (FOOT_Y - 90f - y).coerceIn(80f, 190f)
    b.rect(M, y, CW, dh, 0xFFA9B0A9, fill = false, stroke = 0.6f, r = 4f, dashed = true)
    var ly = y + 22f
    while (ly < y + dh - 6f) { b.line(M + 8f, ly, R - 8f, ly, 0.4f, GRID); ly += 20f }
    y += dh + 22f

    // Veri kapsamı
    sectionLabel(b, y, "Veri kapsamı"); y += 13f
    val who = if (m.authors.isEmpty()) "" else " · ${m.authors.size} kişi (${m.authors.joinToString(", ")})"
    val excl = m.cov.excluded.count { it.second == "eksik kayıt" }
    val cov = "${inp.events.size} kayıt$who · ${m.full.size}/${m.nDays} tam gün" +
        (if (excl > 0) " · $excl eksik gün" else "") +
        " · 1 dakikadan kısa uyku kayıtları ve eksik günler ortalamalara katılmadı." +
        (if (m.weekly) " Grafikler haftalık ortalamadır." else "")
    wrap(cov, 7.8f, CW).take(3).forEach { b.text(M, y, it, 7.8f, color = MUTED); y += 10.5f }
}

private fun niniObservations(m: ReportModel): List<String> {
    val out = mutableListOf<String>()
    // Geç beslenme → gece uyanması
    val nights = m.days.zipWithNext()
    val withLate = nights.filter { (a, _) -> a.feeds.lastOrNull()?.let { it >= 22 * 60 } == true }
    val early = nights.filter { (a, _) -> a.feeds.lastOrNull()?.let { it < 22 * 60 + 30 } == true }
    val wakeEarly = early.count { (_, b) -> b.sleeps.any { (s, _) -> s in 60..240 } }
    if (early.size >= 3 && wakeEarly * 2 >= early.size) out += "Son beslenme 22:30’dan önceyse 01:00–04:00 arası uyanma $wakeEarly/${early.size} gece görüldü."
    else withLate.count { (_, b) -> b.sleeps.any { (s, _) -> s in 60..240 } }.takeIf { withLate.size >= 3 && it > 0 }?.let { out += "Son beslenme 22:00 sonrasındaysa 01:00–04:00 arası uyanma $it/${withLate.size} gece görüldü." }
    // Ateş sonrası uyku
    m.temps.filter { it.second >= 38.0 }.map { it.first.date }.distinct().firstOrNull()?.let { d ->
        val next = m.days.firstOrNull { it.date == d.plus(1, DateTimeUnit.DAY) && it.complete }
        val avg = m.sleepAvg
        if (next != null && avg != null) {
            out += if (next.total < avg - 30) "Ateş gecesinden sonra uyku süresi ${hm((avg - next.total).toInt())} kısaldı." else "Ateş gecesinden sonra uyku süresi belirgin değişmedi."
        }
    }
    m.intervalAvg?.let { out += "Beslenmeler arası ortalama ${hm(it.toInt())}; en uzun aralık ${hm(m.intervals.max())}." }
    out += "Kayıt bütünlüğü: ${m.full.size}/${m.nDays} gün eksiksiz."
    return out.take(4)
}
