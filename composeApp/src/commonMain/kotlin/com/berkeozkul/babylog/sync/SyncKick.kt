package com.berkeozkul.babylog.sync

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Yerel bir kayıt değişince eşitleme döngüsünü beklemeden uyandırır;
 * böylece değişiklik aileye 5 sn beklemeden, hemen gönderilir.
 */
object SyncKick {
    private val ch = Channel<Unit>(Channel.CONFLATED)
    /** Eşitleme kendi yazarken yeni tur tetiklenmesin. */
    var syncing = false

    fun kick() { if (!syncing) ch.trySend(Unit) }
    /** Başka telefondan gelen sinyal: eşitleme sürerken de kaybolmasın, tur bitince yeniden çeker. */
    fun remote() { ch.trySend(Unit) }

    /** En fazla [ms] bekler; arada yerel değişiklik olursa hemen döner. */
    suspend fun await(ms: Long) {
        withTimeoutOrNull(ms) { ch.receive() }
        kotlinx.coroutines.delay(300) // art arda yazılanları tek turda topla
        ch.tryReceive()
    }
}
