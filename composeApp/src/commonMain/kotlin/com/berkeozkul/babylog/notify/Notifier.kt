package com.berkeozkul.babylog.notify

import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.live.LiveBackground

/** Yerel bildirim planlayıcı. Kimlik (id) aynı olan bildirim üzerine yazılır. */
expect class Notifier {
    fun requestPermission()
    /** [category]: bildirimdeki düğmeler ([NotifyCategory]); [payload]: düğmenin işlemi için ek veri (ör. ilaç kaydı). */
    fun schedule(id: String, title: String, body: String, atEpochMillis: Long, category: String? = null, payload: String? = null)
    fun cancel(id: String)
}

object NotifyIds {
    const val SLEEP_WINDOW = "sleep_window"
    const val VACCINE = "vaccine_reminder"
}

/** Bildirim düğmeleri. iOS: UNNotificationCategory, Android: Notification.Action. */
object NotifyCategory {
    const val WAKE_WINDOW = "wake_window"
    const val MED = "med_dose"
    const val FEED = "feed_due"
    /** Kullanıcının kurduğu "sonraki beslenme" alarmı: alarm sesiyle çalar. */
    const val FEED_ALARM = "feed_alarm"
    const val SNOOZE_MS = 15 * 60_000L

    data class Button(val id: String, val title: String)

    fun buttons(category: String?): List<Button> = when (category) {
        WAKE_WINDOW -> listOf(Button("slept", "Uyuttum"), Button("snooze", "15 dk sonra"))
        MED -> listOf(Button("given", "Verildi"), Button("snooze", "Ertele"))
        FEED -> listOf(Button("nurse_left", "Sol başlat"), Button("nurse_right", "Sağ başlat"), Button("snooze", "15 dk sonra"))
        FEED_ALARM -> listOf(Button("snooze", "15 dk sonra"))
        else -> emptyList()
    }

    /**
     * Düğme işlemi (uygulama açılmadan). "snooze" için yeniden planlamayı platform yapar;
     * burada yalnızca kayıt işleri var.
     */
    suspend fun handle(repo: Repository, category: String?, button: String, payload: String?) {
        when (category to button) {
            WAKE_WINDOW to "slept" -> LiveBackground.handle(repo, "sleep")
            FEED to "nurse_left", FEED to "nurse_right" -> LiveBackground.handle(repo, button)
            MED to "given" -> if (!payload.isNullOrBlank()) repo.addEvent("MED", payload)
        }
    }
}
