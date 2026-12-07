package com.berkeozkul.babylog.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class HomePreferencesTest {
    @Test
    fun missingPreferenceShowsEverySection() {
        assertEquals(HomeSection.entries.toSet(), parseHomeSections(null))
    }

    @Test
    fun preferencesRoundTripInStableOrder() {
        val selected = setOf(HomeSection.RECORDS, HomeSection.SUMMARY, HomeSection.NEXT_SLEEP)
        assertEquals(selected, parseHomeSections(encodeHomeSections(selected)))
        assertEquals("summary,next_sleep,records", encodeHomeSections(selected))
    }

    @Test
    fun unknownKeysAreIgnored() {
        assertEquals(setOf(HomeSection.SUMMARY), parseHomeSections("summary,old_removed_card"))
    }
}
