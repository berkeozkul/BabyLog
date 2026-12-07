package com.berkeozkul.babylog.report

import com.berkeozkul.babylog.db.Event
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ActivityAnalyticsTest {
    @Test
    fun includesEmptyDaysAndAllFeedingTypes() {
        val events = listOf(
            Event(1, 1, "NURSE", "2026-12-01T09:00", null, null),
            Event(2, 1, "FOOD", "2026-12-01T12:00", null, null),
            Event(3, 1, "SLEEP", "2026-12-03T13:00", "1 sa 20 dk", null),
        )
        val days = buildActivityDays(events, LocalDate(2026, 12, 1), 3) { detail ->
            if (detail == "1 sa 20 dk") 80 else 0
        }

        assertEquals(2, days[0].feedCount)
        assertEquals(0, days[1].sleepCount)
        assertEquals(80, days[2].sleepMin)
    }

    @Test
    fun trendComparesRecentHalfWithPreviousHalf() {
        assertEquals(100, trendPercent(listOf(2, 2, 4, 4)))
        assertEquals(-50, trendPercent(listOf(4, 4, 2, 2)))
        assertNull(trendPercent(listOf(0, 0, 2, 2)))
    }
}
