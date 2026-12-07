package com.berkeozkul.babylog.report

import com.berkeozkul.babylog.db.Event
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class DoctorReportTest {
    @Test
    fun csvEscapesCommaQuoteAndNewline() {
        assertEquals("\"ates, \"\"gece\"\"\nizlendi\"", csvCell("ates, \"gece\"\nizlendi"))
    }

    @Test
    fun reportContainsReadableEventRows() {
        val report = buildDoctorReportText(
            babyName = "Ada",
            from = "2026-12-01",
            to = "2026-12-02",
            events = listOf(Event(1, 1, "TEMP", "2026-12-02T09:30", "38.2 C", null)),
        )

        assertContains(report.csv, "Ada")
        assertContains(report.csv, "Ates")
        assertContains(report.lines.joinToString("\n"), "09:30")
    }
}
