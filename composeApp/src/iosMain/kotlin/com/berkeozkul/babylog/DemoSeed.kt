package com.berkeozkul.babylog

import com.berkeozkul.babylog.data.Repository
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.*
import platform.Foundation.NSProcessInfo

/**
 * Screenshot mode for CI: launch with `-demoSeed light|dark` to fill sample data,
 * and `-demoTab HEALTH` to open a given tab without the splash.
 */
internal object DemoArgs {
    private val args: List<String> =
        NSProcessInfo.processInfo.arguments.map { it.toString() }

    private fun value(key: String) = args.indexOf(key).takeIf { it >= 0 }?.let { args.getOrNull(it + 1) }

    val seed: String? get() = value("-demoSeed")
    val tab: Tab? get() = value("-demoTab")?.let { name -> Tab.entries.firstOrNull { it.name == name } }
}

internal fun seedDemo(repo: Repository, dark: Boolean) = runBlocking {
    if (repo.getSetting("demo_seeded") == "true") return@runBlocking
    repo.setSetting("demo_seeded", "true")
    val today = Repository.today()
    repo.setSetting("onboarding_completed", "true")
    if (dark) repo.setSetting("appearance_dark", "true")
    repo.addBaby("Defne", today.minus(DatePeriod(months = 4, days = 12)).toString(), "F")
    suspend fun ev(type: String, h: Int, m: Int, detail: String?) {
        repo.addEvent(type, detail)
        val e = repo.lastEventOfType(type)!!
        repo.updateEvent(e.id, LocalDateTime(today, LocalTime(h, m)).toString(), detail)
    }
    ev("SLEEP", 0, 0, "Uyku: 6 sa 10 dk")
    ev("WAKE", 6, 10, "Uyku: 6 sa 10 dk")
    ev("NURSE", 6, 30, "Sol · 12 dk")
    ev("SLEEP", 9, 15, "Uyku: 1 sa 10 dk")
    ev("FEED", 12, 0, "120 ml")
    ev("NURSE", 13, 20, "Sol 12 dk · Sağ 8 dk")
    ev("DIAPER", 13, 30, "Islak + kirli")
    ev("TEMP", 11, 40, "38,6 °C")
    repo.addGrowth(49.5, 3.1)
    repo.addMilkBag(120, "FRIDGE")
    repo.addMilkBag(150, "FREEZER")
    repo.addEvent("SLEEP", null)
    val s = repo.lastEventOfType("SLEEP")!!
    val tz = TimeZone.currentSystemDefault()
    val start = Repository.now().toInstant(tz).minus(38, DateTimeUnit.MINUTE).toLocalDateTime(tz)
    repo.updateEvent(s.id, start.toString(), null)
}
