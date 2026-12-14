package com.berkeozkul.babylog.live

/** Implemented in Swift (ActivityKit is Swift-only) and registered at app start. */
interface LiveActivityHost {
    /**
     * [targetSeconds] < 0: hedef yok. [summary] boş değilse kayıt bitti: özet 5 sn gösterilip etkinlik kapanır.
     * [rows]: diğer bebeklerin süren kayıtları, "ad␟tür␟başlangıçSn␟duraklatılmışSn" satırları "␞" ile ayrılmış.
     */
    fun update(kind: String, babyName: String, startEpochSeconds: Double, windowStart: String, windowEnd: String, side: String,
               windowFromSeconds: Double, windowToSeconds: Double, note: String, pausedSeconds: Double,
               targetSeconds: Double, summary: String, rows: String)
    fun end()
}

object LiveActivityBridge {
    var host: LiveActivityHost? = null
}

actual object LiveStatus {
    actual fun update(state: LiveState?) {
        // Kilit ekranı / ana ekran widget'ları için durum (App Group).
        runCatching {
            val g = platform.Foundation.NSUserDefaults(suiteName = "group.com.berkeozkul.babylog")
            g.setObject(state?.kind?.name ?: "", forKey = "widget_kind")
            g.setDouble((state?.startEpochMs ?: 0L) / 1000.0, forKey = "widget_kind_since")
            if (state?.kind == LiveState.Kind.AWAKE) {
                g.setObject(state.windowStart.orEmpty(), forKey = "widget_next_sleep")
                g.setDouble((state.windowStartMs ?: 0L) / 1000.0, forKey = "widget_next_sleep_at")
            }
            if (state?.kind == LiveState.Kind.SLEEP) g.setDouble((state.windowEndMs ?: 0L) / 1000.0, forKey = "widget_wake_at")
        }
        val h = LiveActivityBridge.host ?: return
        if (state == null) h.end()
        else h.update(
            state.kind.name, state.babyName, state.startEpochMs / 1000.0, state.windowStart.orEmpty(), state.windowEnd.orEmpty(), state.side.orEmpty(),
            (state.windowStartMs ?: 0L) / 1000.0, (state.windowEndMs ?: 0L) / 1000.0, state.note.orEmpty(), (state.pausedElapsedMs ?: -1000L) / 1000.0,
            (state.targetMs ?: -1000L) / 1000.0, state.summary.orEmpty(),
            state.rows.joinToString("\u001E") { r ->
                listOf(r.babyName, r.kind.name, (r.startEpochMs / 1000.0).toString(), ((r.pausedElapsedMs ?: -1000L) / 1000.0).toString()).joinToString("\u001F")
            },
        )
    }
}
actual val IS_IOS: Boolean = true
