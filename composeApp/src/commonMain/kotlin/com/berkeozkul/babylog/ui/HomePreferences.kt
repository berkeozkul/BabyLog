package com.berkeozkul.babylog.ui

import com.berkeozkul.babylog.data.Repository

enum class HomeSection(val key: String, val title: String, val subtitle: String) {
    SUMMARY("summary", "Gün özeti", "Uyku, beslenme ve bez sayıları"),
    TIMELINE("timeline", "Zaman çizelgesi", "Günün 24 saatlik akışı"),
    POOP("poop", "Kaka takibi", "Son kaka kaydından geçen süre"),
    QUICK_ACTIONS("quick_actions", "Hızlı kayıtlar", "Uyku, mama ve bez düğmeleri"),
    NEXT_SLEEP("next_sleep", "Uyku önerisi", "Sonraki tahmini uyku zamanı"),
    RECORDS("records", "Kayıt listesi", "Bugünün ayrıntılı kayıtları"),
}

private const val HOME_SECTIONS_KEY = "home_visible_sections"

fun parseHomeSections(value: String?): Set<HomeSection> {
    if (value == null) return HomeSection.entries.toSet()
    val keys = value.split(',').filter { it.isNotBlank() }.toSet()
    return HomeSection.entries.filterTo(mutableSetOf()) { it.key in keys }
}

fun encodeHomeSections(sections: Set<HomeSection>): String =
    HomeSection.entries.filter { it in sections }.joinToString(",") { it.key }

suspend fun Repository.homeSections(): Set<HomeSection> = parseHomeSections(getSetting(HOME_SECTIONS_KEY))

suspend fun Repository.setHomeSections(sections: Set<HomeSection>) =
    setSetting(HOME_SECTIONS_KEY, encodeHomeSections(sections))

/** Types the Today quick bar can hold, with their labels. */
val QUICK_BAR_OPTIONS = listOf(
    "NURSE" to "Emzirme", "FEED" to "Formül", "DIAPER" to "Bez", "FOOD" to "Ek gıda",
    "SLEEP" to "Uyudu", "WAKE" to "Uyandı", "PUMP" to "Sağım", "TEMP" to "Ateş", "MED" to "İlaç",
    "PEE" to "Çiş", "POOP" to "Kaka", "VOICE" to "Sesle",
)
val DEFAULT_QUICK_BAR = listOf("NURSE", "FEED", "DIAPER", "FOOD")
private const val QUICK_BAR_KEY = "home_quick_bar"

suspend fun Repository.quickBar(): List<String> =
    getSetting(QUICK_BAR_KEY)?.split(',')?.filter { t -> QUICK_BAR_OPTIONS.any { it.first == t } }?.takeIf { it.size == 4 }
        ?: DEFAULT_QUICK_BAR

suspend fun Repository.setQuickBar(types: List<String>) = setSetting(QUICK_BAR_KEY, types.joinToString(","))

fun quickBarLabel(type: String): String = QUICK_BAR_OPTIONS.firstOrNull { it.first == type }?.second ?: type
