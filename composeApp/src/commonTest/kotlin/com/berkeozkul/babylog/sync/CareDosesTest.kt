package com.berkeozkul.babylog.sync

import com.berkeozkul.babylog.model.careBaseKey
import com.berkeozkul.babylog.model.careDoseKey
import com.berkeozkul.babylog.model.careDoseNo
import com.berkeozkul.babylog.model.formatCareTimes
import com.berkeozkul.babylog.model.parseCareTimes
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class CareDosesTest {
    private fun state(vararg c: Pair<String, String>) =
        """{"care":[${c.joinToString(",") { """{"key":"${it.first}","date":"${it.second}","babyId":1}""" }}]}"""
    private fun care(s: String) = Json.parseToJsonElement(s).jsonObject.getValue("care").jsonArray
        .map { it.jsonObject.getValue("key").jsonPrimitive.content to it.jsonObject.getValue("date").jsonPrimitive.content }.toSet()

    @Test fun keysAndTimes() {
        assertEquals("dvit", careDoseKey("dvit", 1)); assertEquals("dvit#3", careDoseKey("dvit", 3))
        assertEquals("dvit", careBaseKey("dvit#3")); assertEquals(1, careDoseNo("dvit")); assertEquals(3, careDoseNo("dvit#3"))
        assertEquals(mapOf("a" to 3), parseCareTimes(formatCareTimes(mapOf("a" to 3, "b" to 1))))
        assertEquals(emptyMap(), parseCareTimes("bozuk\n=2\na=99"))
    }

    /** İki telefon farklı günleri işaretlediğinde hiçbir gün kaybolmaz. */
    @Test fun mergeKeepsEveryDay() {
        val base = state("dvit" to "2026-12-20", "dvit" to "2026-12-21")
        val local = state("dvit" to "2026-12-20", "dvit" to "2026-12-21", "dvit" to "2026-12-22", "dvit#2" to "2026-12-22")
        val remote = state("dvit" to "2026-12-20", "dvit" to "2026-12-21", "dvit" to "2026-12-23")
        assertEquals(care(local) + care(remote), care(mergeStates(base, local, remote)))
    }

    @Test fun mergeKeepsUncheck() {
        val base = state("dvit" to "2026-12-20", "dvit" to "2026-12-21")
        assertEquals(setOf("dvit" to "2026-12-21"), care(mergeStates(base, state("dvit" to "2026-12-21"), base)))
    }

    @Test fun patchWithRepeatedKey() {
        val base = state("dvit" to "2026-12-20", "dvit" to "2026-12-21")
        val next = state("dvit" to "2026-12-21", "dvit" to "2026-12-22")
        val p = Json.parseToJsonElement(diffStates(base, next)).jsonObject
        assertEquals(care(next), care(applyPatches(base, listOf(p))!!))
    }
}
