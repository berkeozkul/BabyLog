package com.berkeozkul.babylog.notify

import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.live.NURSING_KEY
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/** Beslenme hatırlatması: son beslenmeden seçilen süre sonra tek bildirim. */
object FeedReminder {
    const val ID = "feed_due"
    const val ENABLED = "notification_feed"
    const val NIGHT = "notification_feed_night"
    const val HOURS = "notification_feed_minutes"
    val OPTIONS = listOf(120, 150, 180, 210, 240)
    const val DEFAULT = 180

    fun label(min: Int) = if (min % 60 == 0) "${min / 60} sa" else "${min / 60},5 sa"

    suspend fun intervalMinutes(repo: Repository) = repo.getSetting(HOURS)?.toIntOrNull()?.takeIf { it in OPTIONS } ?: DEFAULT
    suspend fun enabled(repo: Repository) = repo.getSetting(ENABLED)?.toBooleanStrictOrNull() ?: true

    private fun hm(t: LocalDateTime) = "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"

    /**
     * Planlanmaz: kapalıysa, emzirme sürüyorsa, hiç beslenme kaydı yoksa, zaman geçmişse
     * ya da sessiz saatlere denk geliyorsa (sessiz saatler açıkken).
     */
    suspend fun reschedule(repo: Repository, notifier: Notifier, babyName: String) {
        fun skip() = notifier.cancel(ID)
        if (!enabled(repo)) return skip()
        if (!repo.getSetting(NURSING_KEY).isNullOrBlank()) return skip()
        val now = Repository.now()
        val last = repo.eventsSince(now.date.minus(DatePeriod(days = 2)).toString())
            .filter { it.type == "NURSE" || it.type == "FEED" }.maxByOrNull { it.at } ?: return skip()
        val at = runCatching { LocalDateTime.parse(last.at) }.getOrNull() ?: return skip()
        val interval = intervalMinutes(repo)
        val tz = TimeZone.currentSystemDefault()
        val fireMs = at.toInstant(tz).toEpochMilliseconds() + interval * 60_000L
        if (fireMs <= now.toInstant(tz).toEpochMilliseconds()) return skip()
        val prefs = repo.notificationPreferences()
        if (prefs.quietEnabled && repo.getSetting(NIGHT)?.toBooleanStrictOrNull() != true) {
            val h = kotlinx.datetime.Instant.fromEpochMilliseconds(fireMs).toLocalDateTime(tz).hour
            val inQuiet = if (prefs.quietStartHour > prefs.quietEndHour) h >= prefs.quietStartHour || h < prefs.quietEndHour
            else h >= prefs.quietStartHour && h < prefs.quietEndHour
            if (inQuiet) return skip()
        }
        val nurse = last.type == "NURSE"
        val what = if (nurse) "Emzirme" else "Beslenme"
        val side = if (nurse) last.detail?.substringBefore("·")?.trim()?.takeIf { it.isNotEmpty() }?.let { " ($it)" }.orEmpty() else ""
        notifier.schedule(
            ID, "$babyName için $what vakti",
            "Son ${what.lowercase()} ${hm(at)}$side · ${label(interval)} geçti.",
            fireMs, category = NotifyCategory.FEED,
        )
    }
}

