package com.berkeozkul.babylog.notify

import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class NotificationPreferencesTest {
    @Test
    fun lateNotificationMovesToNextQuietEnd() {
        val target = LocalDateTime.parse("2026-12-02T23:15")
        assertEquals(
            LocalDateTime.parse("2026-12-03T07:00"),
            adjustForQuietHours(target, 22, 7),
        )
    }

    @Test
    fun earlyNotificationMovesToSameMorning() {
        val target = LocalDateTime.parse("2026-12-02T05:15")
        assertEquals(
            LocalDateTime.parse("2026-12-02T07:00"),
            adjustForQuietHours(target, 22, 7),
        )
    }

    @Test
    fun daytimeNotificationIsUnchanged() {
        val target = LocalDateTime.parse("2026-12-02T14:30")
        assertEquals(target, adjustForQuietHours(target, 22, 7))
    }
}
