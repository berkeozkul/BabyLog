package com.berkeozkul.babylog.model

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NightRuleTest {
    private val d = LocalDate(2026, 12, 10)

    @Test fun halfSplitMatchesDesign() {
        val b = NightRule().blocksFor(d)
        assertEquals(listOf(NightBlock(1320, 1500, 0), NightBlock(1500, 1770, 1), NightBlock(1770, 1860, 0)), b)
        assertEquals(270, longestOff(b, 0, 1320, 1860))
        assertTrue(blockProblems(b, 1320, 1860).isEmpty())
    }

    @Test fun rotateCoversNight() {
        val b = NightRule(mode = NightMode.ROTATE, rotateHours = 2).blocksFor(d)
        assertEquals(1320, b.first().start); assertEquals(1860, b.last().end)
        assertTrue(blockProblems(b, 1320, 1860).isEmpty())
    }

    @Test fun encodeRoundTrip() {
        val r = NightRule(NightMode.CUSTOM, 1260, 1800, 2, false, 4, listOf(NightBlock(1260, 1500, 1), NightBlock(1500, 1800, 0)))
        assertEquals(r, NightRule.decode(r.encode()))
        val p = ShiftPlan.create(listOf("A", "B")).copy(night = r)
        assertEquals(p, ShiftPlan.decode(p.encode()))
        assertEquals(p.copy(night = NightRule()), ShiftPlan.decode(p.encode().substringBeforeLast("|")))
    }

    @Test fun turkishSuffixes() {
        assertEquals("01:00'e", timeDative(1500)); assertEquals("05:30'da", timeLocative(1770))
        assertEquals("Tuğçe'ye", nameDative("Tuğçe")); assertEquals("Zeynep'e", nameDative("Zeynep"))
    }

    @Test fun gapsAreReported() {
        assertEquals(1, blockProblems(listOf(NightBlock(1320, 1500, 0), NightBlock(1560, 1860, 1)), 1320, 1860).size)
    }
}
