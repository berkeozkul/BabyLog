package com.berkeozkul.babylog.sync

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Askıya alınmayan suspend kodu eşzamanlı çalıştırır (test bağımlılığı eklemeden). */
private fun runNow(block: suspend () -> Unit) {
    var err: Throwable? = null
    block.startCoroutine(Continuation(EmptyCoroutineContext) { r -> err = r.exceptionOrNull() })
    err?.let { throw it }
}

class SyncDeltaTest {
    private fun norm(s: String) = Json.parseToJsonElement(s).jsonObject.mapValues { (_, v) ->
        (v as? kotlinx.serialization.json.JsonArray)?.sortedBy { it.toString() } ?: v
    }

    private val base = """{"events":[{"id":1,"type":"FEED"},{"id":2,"type":"SLEEP"}],"settings":[{"key":"a","value":"1"}],"exportedAt":""}"""
    private val next = """{"events":[{"id":2,"type":"SLEEP","detail":"x"},{"id":3,"type":"DIAPER"}],"settings":[{"key":"a","value":"2"}],"exportedAt":""}"""

    @Test fun patchRoundTrip() {
        val patch = diffStates(base, next)
        val applied = applyPatches(base, listOf(Json.parseToJsonElement(patch).jsonObject))!!
        assertEquals(norm(next), norm(applied))
        assertTrue(patch.length < next.length + 80)
    }

    @Test fun chainedPatches() {
        val third = """{"events":[{"id":3,"type":"DIAPER"}],"settings":[{"key":"a","value":"2"}],"exportedAt":""}"""
        val p1 = Json.parseToJsonElement(diffStates(base, next)).jsonObject
        val p2 = Json.parseToJsonElement(diffStates(next, third)).jsonObject
        assertEquals(norm(third), norm(applyPatches(base, listOf(p1, p2))!!))
    }

    @Test fun driftDetected() {
        val p = Json.parseToJsonElement(diffStates(base, next)).jsonObject
        val drifted = """{"events":[{"id":1,"type":"FEED"},{"id":2,"type":"SLEEP"},{"id":9,"type":"BATH"}],"settings":[{"key":"a","value":"1"}],"exportedAt":""}"""
        assertNull(applyPatches(drifted, listOf(p)))
    }

    @Test fun blobRefsRoundTrip() = runNow {
        val photo = "A".repeat(5000)
        val json = """{"milestones":[{"id":1,"title":"t","date":"2026-01-01","note":null,"photoPath":null,"photoData":"$photo"}],"settings":[{"key":"baby_photo_1","value":"data:$photo"}]}"""
        val store = mutableMapOf<String, String>()
        val refd = blobify(json) { b -> blobHash(b).also { store[it] = b } }
        assertTrue(refd.length < 1000)
        assertEquals(setOf(blobHash(photo)), blobRefs(refd))
        val back = resolveBlobs(refd) { store.getValue(it) }
        assertTrue(photo in back && "data:$photo" in back)
    }
}
