package com.berkeozkul.babylog.live

/** Implemented in Swift (ActivityKit is Swift-only) and registered at app start. */
interface LiveActivityHost {
    fun update(kind: String, babyName: String, startEpochSeconds: Double, windowStart: String, windowEnd: String, side: String,
               windowFromSeconds: Double, windowToSeconds: Double, note: String, pausedSeconds: Double)
    fun end()
}

object LiveActivityBridge {
    var host: LiveActivityHost? = null
}

actual object LiveStatus {
    actual fun update(state: LiveState?) {
        val h = LiveActivityBridge.host ?: return
        if (state == null) h.end()
        else h.update(
            state.kind.name, state.babyName, state.startEpochMs / 1000.0, state.windowStart.orEmpty(), state.windowEnd.orEmpty(), state.side.orEmpty(),
            (state.windowStartMs ?: 0L) / 1000.0, (state.windowEndMs ?: 0L) / 1000.0, state.note.orEmpty(), (state.pausedElapsedMs ?: -1000L) / 1000.0,
        )
    }
}
actual val IS_IOS: Boolean = true
