package com.bebektakip.app.live

/** Implemented in Swift (ActivityKit is Swift-only) and registered at app start. */
interface LiveActivityHost {
    fun update(kind: String, babyName: String, startEpochSeconds: Double, windowStart: String, windowEnd: String, side: String)
    fun end()
}

object LiveActivityBridge {
    var host: LiveActivityHost? = null
}

actual object LiveStatus {
    actual fun update(state: LiveState?) {
        val h = LiveActivityBridge.host ?: return
        if (state == null) h.end()
        else h.update(state.kind.name, state.babyName, state.startEpochMs / 1000.0, state.windowStart.orEmpty(), state.windowEnd.orEmpty(), state.side.orEmpty())
    }
}
