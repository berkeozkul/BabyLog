package com.berkeozkul.babylog.model

import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertTrue

class DayPlanTest {
    @Test
    fun planEndsWithNightSleep() {
        val wake = LocalDateTime(2026, 12, 9, 7, 0)
        val r = computeWakeWindow(wake, 4, emptyList(), "age", 105, 0)
        val plan = projectDayPlan(r, 4)
        assertTrue(plan.last().night)
        assertTrue(plan.count { !it.night } in 2..5, "naps: $plan")
        assertTrue(plan.last().start.hour in 18..20, "bed: ${plan.last()}")
    }
}
