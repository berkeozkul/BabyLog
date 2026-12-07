package com.berkeozkul.babylog.notify

import com.berkeozkul.babylog.data.Repository
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus

data class NotificationPreferences(
    val sleepEnabled: Boolean = true,
    val vaccineEnabled: Boolean = true,
    val sleepLeadMinutes: Int = 0,
    val vaccineLeadDays: Int = 1,
    val quietEnabled: Boolean = true,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
)

object NotificationSettingKeys {
    const val SLEEP = "notification_sleep"
    const val VACCINE = "notification_vaccine"
    const val SLEEP_LEAD = "notification_sleep_lead"
    const val VACCINE_LEAD = "notification_vaccine_lead"
    const val QUIET = "notification_quiet"
    const val QUIET_START = "notification_quiet_start"
    const val QUIET_END = "notification_quiet_end"
}

suspend fun Repository.notificationPreferences() = NotificationPreferences(
    sleepEnabled = getSetting(NotificationSettingKeys.SLEEP)?.toBooleanStrictOrNull() ?: true,
    vaccineEnabled = getSetting(NotificationSettingKeys.VACCINE)?.toBooleanStrictOrNull() ?: true,
    sleepLeadMinutes = getSetting(NotificationSettingKeys.SLEEP_LEAD)?.toIntOrNull()?.coerceIn(0, 60) ?: 0,
    vaccineLeadDays = getSetting(NotificationSettingKeys.VACCINE_LEAD)?.toIntOrNull()?.coerceIn(0, 7) ?: 1,
    quietEnabled = getSetting(NotificationSettingKeys.QUIET)?.toBooleanStrictOrNull() ?: true,
    quietStartHour = getSetting(NotificationSettingKeys.QUIET_START)?.toIntOrNull()?.coerceIn(0, 23) ?: 22,
    quietEndHour = getSetting(NotificationSettingKeys.QUIET_END)?.toIntOrNull()?.coerceIn(0, 23) ?: 7,
)

fun adjustForQuietHours(target: LocalDateTime, startHour: Int, endHour: Int): LocalDateTime {
    val hour = target.hour
    val crossesMidnight = startHour > endHour
    val isQuiet = if (crossesMidnight) hour >= startHour || hour < endHour
    else hour >= startHour && hour < endHour
    if (!isQuiet) return target
    val date = if (crossesMidnight && hour >= startHour) target.date.plus(DatePeriod(days = 1)) else target.date
    return LocalDateTime(date, LocalTime(endHour, 0))
}
