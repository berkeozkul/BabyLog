package com.berkeozkul.babylog.notify

/** Yerel bildirim planlayıcı. Kimlik (id) aynı olan bildirim üzerine yazılır. */
expect class Notifier {
    fun requestPermission()
    fun schedule(id: String, title: String, body: String, atEpochMillis: Long)
    fun cancel(id: String)
}

object NotifyIds {
    const val SLEEP_WINDOW = "sleep_window"
    const val VACCINE = "vaccine_reminder"
}
