package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.notify.Notifier
import com.berkeozkul.babylog.notify.NotifyCategory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock

/** "sync_" öneki: yalnızca bu telefonda tutulur, aileye eşitlenmez (alarm kişiseldir). */
private const val FEED_ALARM_KEY = "sync_feed_alarm_at"
private const val FEED_ALARM_ID = "feed_alarm"

/** Ana sayfadaki şeridin anında güncellenmesi için. */
internal val feedAlarmVersion = MutableStateFlow(0)

private val ALARM_CHOICES = listOf(60, 90, 120, 150, 180, 240)

private fun durText(min: Int): String = when {
    min % 60 == 0 -> "${min / 60} sa"
    min > 60 -> "${min / 60},5 sa"
    else -> "$min dk"
}

internal suspend fun setFeedAlarm(repo: Repository, notifier: Notifier, minutes: Int) {
    val at = Clock.System.now().toEpochMilliseconds() + minutes * 60_000L
    notifier.schedule(
        FEED_ALARM_ID, "Beslenme vakti", "Kurduğunuz ${durText(minutes)} doldu. Bebeği besleme zamanı.",
        at, NotifyCategory.FEED_ALARM, null,
    )
    repo.setSetting(FEED_ALARM_KEY, at.toString())
    feedAlarmVersion.value++
}

internal suspend fun cancelFeedAlarm(repo: Repository, notifier: Notifier) {
    notifier.cancel(FEED_ALARM_ID)
    repo.setSetting(FEED_ALARM_KEY, "")
    feedAlarmVersion.value++
}

/** Emzirme bitince: "Bir sonraki beslenme için alarm kurayım mı?" */
@Composable
internal fun FeedAlarmSheet(repo: Repository, notifier: Notifier, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var custom by remember { mutableStateOf(false) }
    var customMin by remember { mutableStateOf(150) }
    DesignSheet("Sonraki beslenme alarmı", onDismiss, subtitle = "Süre dolunca telefon alarm sesiyle bildirir") {
        Text("Kaç saat sonra?", fontSize = 14.sp, color = LocalBebekColors.current.textMuted, modifier = Modifier.padding(top = 4.dp))
        ALARM_CHOICES.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { m ->
                    ChoiceTile(durText(m), false, Modifier.weight(1f), 52) {
                        scope.launch { setFeedAlarm(repo, notifier, m); onDismiss() }
                    }
                }
            }
        }
        ChoiceTile("Başka süre…", custom, Modifier.padding(top = 8.dp).fillMaxWidth(), 48) { custom = !custom }
        if (custom) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceTile("−15 dk", false, Modifier.weight(1f), 48) { customMin = (customMin - 15).coerceAtLeast(15) }
                Text(
                    "${customMin / 60} sa ${customMin % 60} dk", fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    color = LocalBebekColors.current.textStrong, modifier = Modifier.weight(1.2f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                ChoiceTile("+15 dk", false, Modifier.weight(1f), 48) { customMin = (customMin + 15).coerceAtMost(12 * 60) }
            }
            ChoiceTile("Alarmı kur", true, Modifier.padding(top = 8.dp).fillMaxWidth(), 52) {
                scope.launch { setFeedAlarm(repo, notifier, customMin); onDismiss() }
            }
        }
        ChoiceTile("Alarm kurma", false, Modifier.padding(top = 12.dp).fillMaxWidth(), 48) { onDismiss() }
    }
}

/** Ana sayfada geri sayım şeridi; alarm yoksa hiçbir şey göstermez. */
@Composable
internal fun FeedAlarmStrip(repo: Repository, notifier: Notifier, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var at by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    val version by feedAlarmVersion.collectAsState()
    LaunchedEffect(version) { at = repo.getSetting(FEED_ALARM_KEY)?.toLongOrNull() ?: 0L }
    LaunchedEffect(at) {
        while (at > 0) { now = Clock.System.now().toEpochMilliseconds(); delay(1000) }
    }
    if (at <= 0) return
    val left = at - now
    val due = left <= 0
    Column(
        modifier.fillMaxWidth().background(if (due) c.warningContainer else c.surfaceSubtle, RoundedCornerShape(16.dp)).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (due) "Beslenme vakti geldi" else "Sonraki beslenmeye", fontSize = 13.sp, color = c.textMuted)
                val s = (left.coerceAtLeast(0) / 1000)
                Text(
                    if (due) "Alarm çaldı" else "${s / 3600}:${((s % 3600) / 60).toString().padStart(2, '0')}:${(s % 60).toString().padStart(2, '0')}",
                    fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
                )
            }
            Text(
                if (due) "Kapat" else "İptal", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                modifier = Modifier.clickable { scope.launch { cancelFeedAlarm(repo, notifier) } }.padding(8.dp),
            )
        }
    }
}
