package com.berkeozkul.babylog.live

import androidx.compose.runtime.mutableStateMapOf
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.sync.FamilySyncController
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.random.Random

/**
 * Remote live state: push tokens this phone got from iOS, and broadcasting this phone's
 * live state so the family's other phones can show it on their lock screens.
 */
object LivePush {
    private const val DEVICE_KEY = "sync_device_id"   // sync_ prefix: never copied into the family state
    private const val LAST_KEY = "sync_live_last"

    /** kind ("start" | "activity") → hex token, filled by the iOS side. */
    val tokens = mutableStateMapOf<String, String>()

    fun onToken(kind: String, token: String) { tokens[kind] = token }

    suspend fun deviceId(repo: Repository): String =
        repo.getSetting(DEVICE_KEY)?.takeIf { it.isNotBlank() }
            ?: List(16) { Random.nextInt(16).toString(16) }.joinToString("").also { repo.setSetting(DEVICE_KEY, it) }

    suspend fun registerAll(repo: Repository) {
        val sync = FamilySyncController(repo)
        val id = deviceId(repo)
        tokens.toMap().forEach { (kind, token) -> runCatching { sync.registerPushToken(id, token, kind) } }
    }

    /**
     * Sends [state] to the family. [initial] is the first value after the screen opens: it is only
     * remembered, so a phone that has not synced yet does not overwrite the others with stale state.
     */
    suspend fun broadcast(repo: Repository, state: LiveState?, initial: Boolean) {
        val key = state?.let { "${it.kind}|${it.babyName}|${it.startEpochMs / 60_000}|${it.side}|${it.pausedElapsedMs != null}" } ?: "none"
        if (repo.getSetting(LAST_KEY) == key) return
        repo.setSetting(LAST_KEY, key)
        if (initial) return
        val body = buildJsonObject {
            put("device_id", JsonPrimitive(deviceId(repo)))
            if (state != null) {
                put("kind", JsonPrimitive(state.kind.name))
                put("baby_name", JsonPrimitive(state.babyName))
                put("start", JsonPrimitive(state.startEpochMs / 1000.0))
                put("window_start", JsonPrimitive(state.windowStart.orEmpty()))
                put("window_end", JsonPrimitive(state.windowEnd.orEmpty()))
                put("side", JsonPrimitive(state.side.orEmpty()))
                state.windowStartMs?.let { put("window_from", JsonPrimitive(it / 1000.0)) }
                state.windowEndMs?.let { put("window_to", JsonPrimitive(it / 1000.0)) }
                put("note", JsonPrimitive(state.note.orEmpty()))
            }
        }
        runCatching { FamilySyncController(repo).broadcastLive(body) }
    }
}
