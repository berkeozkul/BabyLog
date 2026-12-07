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
) {
    fun forDay(isWeekend: Boolean): String = if (sameEveryDay && isWeekend) weekend else if (sameEveryDay) weekday else tonight

    fun encode(): String = listOf(names.joinToString(","), roles.joinToString(","), tonight, weekday, weekend, sameEveryDay, notify).joinToString("|")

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
            return ShiftPlan(p[0].split(","), p[1].split(","), hours(p[2]), hours(p[3]), hours(p[4]), p[5] == "true", p[6] == "true")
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
