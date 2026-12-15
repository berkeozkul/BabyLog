package com.berkeozkul.babylog.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Uygulamanın her yerinden eklenen kayıtlar buradan yayınlanır; tek bir Nini onay bildirimi
 * (RecordToastHost) hangi ekrandan kaydedilirse kaydedilsin gösterilir.
 * Kendi özel onayını gösteren akışlar [quietly] ile yayını bastırır (çift bildirim olmasın).
 */
object RecordBus {
    data class Rec(val id: Long, val type: String, val detail: String?)
    private val flow = MutableSharedFlow<Rec>(extraBufferCapacity = 8)
    val records: SharedFlow<Rec> = flow
    private var quiet = 0

    fun emit(rec: Rec) { if (quiet == 0) flow.tryEmit(rec) }

    suspend fun <T> quietly(block: suspend () -> T): T { quiet++; try { return block() } finally { quiet-- } }
}
