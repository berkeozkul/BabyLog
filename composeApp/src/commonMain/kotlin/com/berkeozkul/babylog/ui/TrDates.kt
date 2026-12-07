package com.berkeozkul.babylog.ui

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

private val TR_MONTHS_SHORT = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
private val TR_MONTHS_LONG = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")

/** "2 Ara" */
fun trShortDate(date: LocalDate): String = "${date.dayOfMonth} ${TR_MONTHS_SHORT[date.monthNumber - 1]}"

/** "4 Kasım" */
fun trLongDate(date: LocalDate): String = "${date.dayOfMonth} ${TR_MONTHS_LONG[date.monthNumber - 1]}"

/** "2 Ara 10:15" when a time is present, else "2 Ara". Falls back to the raw text. */
fun trShortDateTime(iso: String): String {
    runCatching { LocalDateTime.parse(iso) }.getOrNull()?.let {
        return "${trShortDate(it.date)} ${it.hour.toString().padStart(2, '0')}:${it.minute.toString().padStart(2, '0')}"
    }
    return runCatching { trShortDate(LocalDate.parse(iso.take(10))) }.getOrDefault(iso)
}

/**
 * Turkish ablative suffix for a clock time as it is read aloud: "13:54'ten", "02:58'den", "10:30'dan".
 */
fun trAblative(hhmm: String): String {
    val hour = hhmm.substringBefore(':').toIntOrNull() ?: return "'den"
    val minute = hhmm.substringAfter(':', "0").toIntOrNull() ?: 0
    val n = if (minute != 0) minute else hour
    val ones = listOf("'dan", "'den", "'den", "'ten", "'ten", "'ten", "'dan", "'den", "'den", "'dan")
    val tens = listOf("'dan", "'dan", "'den", "'dan", "'tan", "'den")
    return if (n % 10 != 0) ones[n % 10] else if (n == 0) "'dan" else tens[(n / 10).coerceAtMost(5)]
}
