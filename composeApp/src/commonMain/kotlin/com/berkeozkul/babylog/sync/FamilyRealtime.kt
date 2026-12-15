package com.berkeozkul.babylog.sync

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Supabase Realtime (Broadcast) ile anlık eşitleme: bir telefon buluta yazınca kanala "changed" yollar,
 * ailedeki diğer telefonlar beklemeden çeker. Veri kanaldan geçmez; yalnızca "değişti" sinyali.
 * Kanal adı ailenin eşitlenen rastgele anahtarıdır ([CHANNEL_KEY]); davet kodu değişse de sabit kalır.
 */
object FamilyRealtime {
    const val CHANNEL_KEY = "family_channel"
    private val outbox = Channel<Unit>(Channel.CONFLATED)
    private val json = Json { ignoreUnknownKeys = true }
    /** Websocket şu an bağlı mı (bağlı değilse 4 sn'lik yoklama yine çalışır). */
    var connected = false
        private set

    /** Buluta yazıldıktan sonra çağrılır: diğer telefonlara haber verir. */
    fun notifyChanged() { outbox.trySend(Unit) }

    /** Bağlantıyı açık tutar, kopunca artan beklemeyle yeniden bağlanır. [onRemoteChange] her sinyalde çağrılır. */
    suspend fun run(params: suspend () -> Triple<String, String, String>?, channelName: suspend () -> String?, onRemoteChange: () -> Unit) {
        val http = HttpClient { install(WebSockets) }
        var backoff = 2_000L
        while (true) {
            val p = params(); val ch = channelName()
            if (p == null || ch.isNullOrBlank()) { connected = false; delay(5_000); continue }
            val (url, key, token) = p
            val wss = url.removeSuffix("/").replaceFirst("https://", "wss://").replaceFirst("http://", "ws://") +
                "/realtime/v1/websocket?apikey=$key&vsn=1.0.0"
            val topic = "realtime:bl-$ch"
            runCatching {
                http.webSocket(wss) {
                    var ref = 0
                    suspend fun out(event: String, t: String, payload: JsonObject) =
                        send(Frame.Text(buildJsonObject { put("topic", t); put("event", event); put("payload", payload); put("ref", (++ref).toString()) }.toString()))
                    out("phx_join", topic, buildJsonObject {
                        put("config", buildJsonObject {
                            put("broadcast", buildJsonObject { put("self", false); put("ack", false) })
                            put("presence", buildJsonObject { put("key", "") })
                            put("private", false)
                        })
                        put("access_token", token)
                    })
                    connected = true; backoff = 2_000L
                    // Bağlanınca bir kez çek: kopukken kaçan değişiklikler gelsin.
                    onRemoteChange()
                    coroutineScope {
                        launch { while (isActive) { delay(25_000); out("heartbeat", "phoenix", JsonObject(emptyMap())) } }
                        launch {
                            for (u in outbox) out("broadcast", topic, buildJsonObject {
                                put("type", "broadcast"); put("event", "changed"); put("payload", JsonObject(emptyMap()))
                            })
                        }
                        for (frame in incoming) {
                            val text = (frame as? Frame.Text)?.readText() ?: continue
                            val o = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: continue
                            when (o["event"]?.jsonPrimitive?.contentOrNull) {
                                "broadcast" -> onRemoteChange()
                                "phx_error", "phx_close" -> break
                            }
                        }
                        coroutineContext[kotlinx.coroutines.Job]?.cancelChildren()
                    }
                }
            }
            connected = false
            delay(backoff); backoff = (backoff * 2).coerceAtMost(60_000L)
        }
    }

    private fun kotlinx.coroutines.Job.cancelChildren() = children.forEach { it.cancel() }
}
