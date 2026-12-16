package com.berkeozkul.babylog.ui

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

private val TR_MONTHS_SHORT = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
private val TR_MONTHS_LONG = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")

/** "2 Ara" */
fun trShortDate(date: LocalDate): String = "${date.dayOfMonth} ${TR_MONTHS_SHORT[date.monthNumber - 1]}"

/** "4 Kasım" */
fun trLongDate(date: LocalDate): String = "${date.dayOfMonth} ${TR_MONTHS_LONG[date.monthNumber - 1]}"


