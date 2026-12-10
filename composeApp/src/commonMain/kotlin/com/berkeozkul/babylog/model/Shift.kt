package com.berkeozkul.babylog.model

/**
 * Nöbet planı: her saat için kimde olduğu (0 = birinci kişi, 1 = ikinci kişi).
 * Ayarlarda saklanır, böylece aile eşitlemesiyle tüm telefonlara gider.
 */
data class ShiftPlan(
    val names: List<String>,       // ["Zeynep", "Emre"]
    val roles: List<String>,       // ["Anne", "Baba"]
    val tonight: String,           // 24 karakter, '0' / '1'
    val weekday: String,
    val weekend: String,
    val sameEveryDay: Boolean,
    val notify: Boolean,
    val night: NightRule = NightRule(),
) {
    fun forDay(isWeekend: Boolean): String = if (sameEveryDay && isWeekend) weekend else if (sameEveryDay) weekday else tonight

    fun encode(): String = listOf(names.joinToString(","), roles.joinToString(","), tonight, weekday, weekend, sameEveryDay, notify, night.encode()).joinToString("|")

    companion object {
        const val KEY = "shift_plan"
        const val NOTE_KEY = "shift_note"

        /** Varsayılan: Anne 00–02, Baba 02–07, Anne 07–22, Baba 22–24. */
        val DEFAULT: String = buildString { for (h in 0 until 24) append(if (h in 2..6 || h >= 22) '1' else '0') }

        fun create(names: List<String>, roles: List<String> = listOf("Anne", "Baba")) =
            ShiftPlan(names, roles, DEFAULT, DEFAULT, DEFAULT, true, true)

        fun decode(s: String?): ShiftPlan? {
            val p = s?.split("|") ?: return null
            if (p.size < 7) return null
            fun hours(x: String) = x.takeIf { it.length == 24 } ?: DEFAULT
            return ShiftPlan(p[0].split(","), p[1].split(","), hours(p[2]), hours(p[3]), hours(p[4]), p[5] == "true", p[6] == "true", NightRule.decode(p.getOrNull(7)))
        }
    }
}

/** Contiguous blocks of one owner: (startHour, endHour, owner). */
fun shiftBlocks(hours: String): List<Triple<Int, Int, Int>> {
    val out = mutableListOf<Triple<Int, Int, Int>>()
    var start = 0
    for (h in 1..24) {
        if (h == 24 || hours[h] != hours[start]) {
            out += Triple(start, h, hours[start] - '0')
            start = h
        }
    }
    return out
}

/** Şu anki sahip ve bir sonraki devir saati (bugün içinde yoksa ertesi günün ilk değişimi, 24+). */
fun currentShift(hours: String, hour: Int): Pair<Int, Int> {
    val owner = hours[hour] - '0'
    val next = (hour + 1 until hour + 25).firstOrNull { hours[it % 24] - '0' != owner } ?: (hour + 24)
    return owner to next
}

fun hh(h: Int) = "${(h % 24).toString().padStart(2, '0')}:00"

/** Gece nöbeti bloğu; dakikalar gecenin başladığı günün 00:00'ından sayılır (07:00 ertesi gün = 1860). */
data class NightBlock(val start: Int, val end: Int, val who: Int) {
    val minutes get() = end - start
}

enum class NightMode { HALF, ROTATE, CUSTOM }

/** Her gece için bölüşüm kuralı. first: 0/1 kişi, 2 = her gece değişsin. */
data class NightRule(
    val mode: NightMode = NightMode.HALF,
    val start: Int = 22 * 60,
    val end: Int = 31 * 60,
    val first: Int = 0,
    val nurseOnlyForFeeds: Boolean = true,
    val rotateHours: Int = 3,
    val custom: List<NightBlock> = emptyList(),
) {
    fun encode(): String = listOf(mode.name, start, end, first, nurseOnlyForFeeds, rotateHours, encodeBlocks(custom)).joinToString(";")

    fun firstFor(date: kotlinx.datetime.LocalDate): Int = if (first == 2) (date.toEpochDays() % 2).toInt().let { if (it < 0) -it else it } else first

    /** Kurala göre o gecenin blokları (override yoksa). */
    fun blocksFor(date: kotlinx.datetime.LocalDate): List<NightBlock> {
        val a = firstFor(date); val b = 1 - a
        val len = end - start
        if (len <= 0) return emptyList()
        return when (mode) {
            NightMode.HALF -> {
                val second = round30(len / 2)
                val firstLen = minOf(180, len - second)
                listOfNotNull(
                    NightBlock(start, start + firstLen, a),
                    NightBlock(start + firstLen, start + firstLen + second, b),
                    if (firstLen + second < len) NightBlock(start + firstLen + second, end, a) else null,
                )
            }
            NightMode.ROTATE -> buildList {
                var t = start; var w = a
                while (t < end) { val e = minOf(end, t + rotateHours * 60); add(NightBlock(t, e, w)); t = e; w = 1 - w }
            }
            NightMode.CUSTOM -> custom.takeIf { it.isNotEmpty() }?.map { if (first == 2 && a == 1) it.copy(who = 1 - it.who) else it }
                ?: NightRule(NightMode.HALF, start, end, first).blocksFor(date)
        }
    }

    companion object {
        fun decode(s: String?): NightRule {
            val p = s?.split(";") ?: return NightRule()
            if (p.size < 7) return NightRule()
            return runCatching {
                NightRule(NightMode.valueOf(p[0]), p[1].toInt(), p[2].toInt(), p[3].toInt(), p[4] == "true", p[5].toInt(), decodeBlocks(p[6]))
            }.getOrDefault(NightRule())
        }
    }
}

fun round30(m: Int) = ((m + 15) / 30) * 30

fun encodeBlocks(b: List<NightBlock>) = b.joinToString(",") { "${it.start}-${it.end}-${it.who}" }

fun decodeBlocks(s: String?): List<NightBlock> = s.orEmpty().split(",").mapNotNull { x ->
    val q = x.split("-"); if (q.size != 3) null else runCatching { NightBlock(q[0].toInt(), q[1].toInt(), q[2].toInt()) }.getOrNull()
}

/** "22:00" biçimi; 24 saati aşan dakikalar ertesi güne sarılır. */
fun hmm(m: Int) = "${((m / 60) % 24).toString().padStart(2, '0')}:${(m % 60).toString().padStart(2, '0')}"

/** "4,5 sa" / "3 sa" / "45 dk". */
fun durTr(m: Int): String = when {
    m < 60 -> "$m dk"
    m % 60 == 0 -> "${m / 60} sa"
    m % 30 == 0 -> "${m / 60},5 sa"
    else -> "${m / 60} sa ${m % 60} dk"
}

/** Kişinin gece içinde en uzun kesintisiz boş (uyuyabileceği) süresi. */
fun longestOff(blocks: List<NightBlock>, who: Int, start: Int, end: Int): Int {
    var best = 0; var run = 0
    var t = start
    for (b in blocks.sortedBy { it.start }) {
        if (b.start > t) run += b.start - t
        if (b.who == who) { best = maxOf(best, run); run = 0 } else run += b.minutes
        t = maxOf(t, b.end)
    }
    if (end > t) run += end - t
    return maxOf(best, run)
}

/** Blok listesindeki boşluk/çakışma/kısa blok sorunları (kullanıcıya gösterilir). */
fun blockProblems(blocks: List<NightBlock>, start: Int, end: Int): List<String> {
    val out = mutableListOf<String>()
    val s = blocks.sortedBy { it.start }
    if (s.any { it.minutes < 60 }) out += "Bir blok 1 saatten kısa."
    var t = start
    for (b in s) {
        if (b.start > t) out += "${hmm(t)} – ${hmm(b.start)} arası kimsede değil."
        if (b.start < t) out += "${hmm(b.start)} – ${hmm(minOf(t, b.end))} arası çakışıyor."
        t = maxOf(t, b.end)
    }
    if (t < end) out += "${hmm(t)} – ${hmm(end)} arası kimsede değil."
    return out.distinct()
}

/** Türkçe saat sonrası yönelme eki: "01:00'e", "05:30'a". */
fun timeDative(m: Int): String = hmm(m) + "'" + suffixFor(m, listOf("a", "e", "ye", "e", "e", "e", "ya", "ye", "e", "a"), mapOf(0 to "a", 10 to "a", 20 to "ye", 30 to "a", 40 to "a", 50 to "ye"))

/** Bulunma eki: "05:30'da", "01:00'de". */
fun timeLocative(m: Int): String = hmm(m) + "'" + suffixFor(m, listOf("da", "de", "de", "te", "te", "te", "da", "de", "de", "da"), mapOf(0 to "da", 10 to "da", 20 to "de", 30 to "da", 40 to "ta", 50 to "de"))

private fun suffixFor(m: Int, ones: List<String>, tens: Map<Int, String>): String {
    val min = m % 60
    val n = if (min != 0) min else (m / 60) % 24
    return if (n % 10 != 0) ones[n % 10] else tens[n % 100 / 10 * 10] ?: ones[0]
}

/** İsme yönelme eki: "Tuğçe'ye", "Berke'ye", "Zeynep'e", "Emre'ye". */
fun nameDative(name: String): String {
    val v = name.lowercase().lastOrNull { it in "aeıioöuü" } ?: 'e'
    val back = v in "aıou"
    val endsVowel = name.lastOrNull()?.lowercaseChar()?.let { it in "aeıioöuü" } == true
    return name + "'" + (if (endsVowel) "y" else "") + (if (back) "a" else "e")
}
