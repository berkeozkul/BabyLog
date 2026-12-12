package com.berkeozkul.babylog.notify

import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.MilkBag
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant

/** Süt stoğu: her poşet için son kullanma gününden önce 09:00'da tek hatırlatma. */
object MilkReminder {
    private const val SCHEDULED = "milk_notified_ids"

    suspend fun reschedule(repo: Repository, notifier: Notifier, bags: List<MilkBag>) {
        val old = repo.getSetting(SCHEDULED)?.split(",")?.filter { it.isNotBlank() }.orEmpty()
        old.forEach { notifier.cancel(it) }
        val on = repo.getSetting("notification_milk")?.toBooleanStrictOrNull() ?: true
        if (!on) { repo.setSetting(SCHEDULED, ""); return }
        val tz = TimeZone.currentSystemDefault()
        val nowMs = Repository.now().toInstant(tz).toEpochMilliseconds()
        val ids = mutableListOf<String>()
        bags.forEach { b ->
            val stored = runCatching { LocalDate.parse(b.storedAt.take(10)) }.getOrNull() ?: return@forEach
            val freezer = b.location == "FREEZER"
            val expiry = stored.plus(DatePeriod(days = if (freezer) 180 else 4))
            val remindDay = expiry.minus(DatePeriod(days = if (freezer) 7 else 1))
            val ms = LocalDateTime(remindDay, LocalTime(9, 0)).toInstant(tz).toEpochMilliseconds()
            if (ms <= nowMs) return@forEach
            val id = "milk_${b.id}"
            notifier.schedule(
                id, "Süt poşetinin süresi doluyor",
                "${b.ml} ml · ${if (freezer) "dondurucu" else "buzdolabı"} · son kullanma ${expiry.dayOfMonth}.${expiry.monthNumber.toString().padStart(2, '0')}. Önce bunu kullanın.",
                ms,
            )
            ids += id
        }
        repo.setSetting(SCHEDULED, ids.joinToString(","))
    }
}
