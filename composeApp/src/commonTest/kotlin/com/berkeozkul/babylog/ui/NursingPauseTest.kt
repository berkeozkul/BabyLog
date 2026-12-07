package com.berkeozkul.babylog.ui

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

class NursingPauseTest {
    @Test
    fun resumeMovesStartForwardByPausedDuration() {
        val start = LocalDateTime.parse("2026-12-04T03:00:00")
        val pausedAt = LocalDateTime.parse("2026-12-04T03:10:00")
        val resumedAt = LocalDateTime.parse("2026-12-04T03:25:00")

        assertEquals(
            LocalDateTime.parse("2026-12-04T03:15:00"),
            resumedNursingStart(start, pausedAt, resumedAt, TimeZone.UTC),
        )
    }
}
