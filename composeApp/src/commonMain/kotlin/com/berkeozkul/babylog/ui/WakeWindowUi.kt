package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.model.WakeWindowKeys
import com.berkeozkul.babylog.model.WakeWindowResult
import com.berkeozkul.babylog.model.minutesBetween
import com.berkeozkul.babylog.notify.NotificationSettingKeys
import com.berkeozkul.babylog.notify.Notifier
import com.berkeozkul.babylog.notify.NotifyIds
import com.berkeozkul.babylog.notify.notificationPreferences
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

internal fun wwDuration(m: Int): String = when {
    m < 60 -> "$m dk"
    m % 60 == 0 -> "${m / 60} sa"
    else -> "${m / 60} sa ${m % 60} dk"
}

private fun hhmm(t: LocalDateTime) = "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"

/** Reads today's manual shift (−15 / 0 / +15). */
internal suspend fun Repository.wakeOffsetToday(): Int =
    getSetting(WakeWindowKeys.OFFSET)?.split("|")?.takeIf { it.size == 2 && it[0] == Repository.today().toString() }?.get(1)?.toIntOrNull() ?: 0

/** Schedules the single "sleep time approaching" reminder for this window. */
internal suspend fun scheduleWakeWindowReminder(repo: Repository, notifier: Notifier, babyName: String, r: WakeWindowResult) =
    scheduleWakeReminder(repo, notifier, babyName, r)




private fun LocalDateTime.plusMinutes(m: Int): LocalDateTime =
    kotlinx.datetime.Instant.fromEpochMilliseconds(toInstant(TimeZone.UTC).toEpochMilliseconds() + m * 60_000L)
        .toLocalDateTime(TimeZone.UTC)




/** Canlı etkinlik (ui dışı) için ofset erişimi. */
object WakeOffsetAccess { suspend fun Repository.offset(): Int = wakeOffsetToday() }
