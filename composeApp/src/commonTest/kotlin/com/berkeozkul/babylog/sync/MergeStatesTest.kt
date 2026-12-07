package com.berkeozkul.babylog.sync

import com.berkeozkul.babylog.data.BackupData
import com.berkeozkul.babylog.data.EventDto
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class MergeStatesTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private fun ev(id: Long, d: String) = EventDto(id, 1, "DIAPER", "2026-12-07T10:00", d)
    private fun s(vararg e: EventDto) = json.encodeToString(BackupData.serializer(), BackupData(events = e.toList()))
    private fun merged(b: String, l: String, r: String) = json.decodeFromString(BackupData.serializer(), mergeStates(b, l, r)).events

    @Test fun bothAddKeepsBoth() {
        val base = s(ev(1, "a"))
        val out = merged(base, s(ev(1, "a"), ev(2, "yerel")), s(ev(1, "a"), ev(2, "uzak")))
        assertEquals(setOf("a", "yerel", "uzak"), out.map { it.detail }.toSet())
        assertEquals(3, out.map { it.id }.toSet().size)
    }

    @Test fun localDeleteApplied() {
        val base = s(ev(1, "a"), ev(2, "b"))
        val out = merged(base, s(ev(1, "a")), s(ev(1, "a"), ev(2, "b"), ev(3, "c")))
        assertEquals(listOf("a", "c"), out.map { it.detail })
    }

    @Test fun remoteEditKeptWhenLocalUnchanged() {
        val base = s(ev(1, "a"))
        val out = merged(base, s(ev(1, "a"), ev(5, "yeni")), s(ev(1, "a2")))
        assertEquals(setOf("a2", "yeni"), out.map { it.detail }.toSet())
    }
}
