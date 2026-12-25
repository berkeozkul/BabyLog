package com.berkeozkul.babylog.model

/**
 * Günde birden çok kez verilen ilaç/takviyeler: 1. doz eski kayıtlarla aynı anahtarı kullanır ("dvit"),
 * sonrakiler "dvit#2", "dvit#3"... Böylece tablo ve eşitleme biçimi değişmez, eski kayıtlar 1. doz sayılır.
 */
const val CARE_MAX_TIMES = 4

fun careDoseKey(key: String, dose: Int): String = if (dose <= 1) key else "$key#$dose"
fun careBaseKey(itemKey: String): String = itemKey.substringBefore('#')
fun careDoseNo(itemKey: String): Int = itemKey.substringAfter('#', "1").toIntOrNull() ?: 1

/** "anahtar=3" satırları → günlük doz sayısı (1 olanlar yazılmaz). */
fun parseCareTimes(s: String): Map<String, Int> = s.lines().mapNotNull { l ->
    val n = l.substringAfter('=', "").trim().toIntOrNull() ?: return@mapNotNull null
    l.substringBefore('=').trim().takeIf { it.isNotEmpty() && n in 2..CARE_MAX_TIMES }?.let { it to n }
}.toMap()

fun formatCareTimes(m: Map<String, Int>): String = m.filterValues { it > 1 }.entries.joinToString("\n") { "${it.key}=${it.value}" }
