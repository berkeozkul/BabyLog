package com.bebektakip.app.ui

import com.bebektakip.app.data.Repository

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
