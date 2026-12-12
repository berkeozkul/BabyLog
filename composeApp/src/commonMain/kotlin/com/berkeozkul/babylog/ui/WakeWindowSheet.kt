package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.live.NURSING_KEY
import com.berkeozkul.babylog.model.ShiftPlan
import com.berkeozkul.babylog.model.WakeWindowKeys
import com.berkeozkul.babylog.model.WakeWindowResult
import com.berkeozkul.babylog.model.minutesBetween
import com.berkeozkul.babylog.notify.NotificationSettingKeys
import com.berkeozkul.babylog.notify.Notifier
import com.berkeozkul.babylog.notify.NotifyCategory
import com.berkeozkul.babylog.notify.NotifyIds
import com.berkeozkul.babylog.notify.notificationPreferences
import com.berkeozkul.babylog.ui.motion.TabularNums
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/* Uyku penceresi · yeni dil: durum kartından açılan açıklama sayfası, ayarlar ekranı ve hatırlatma kuralları. */

internal val WW_LEADS = listOf(10, 15, 20, 30)
internal fun wwLead(v: Int) = if (v in WW_LEADS) v else 15

private fun hm(t: LocalDateTime) = "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"

/** "Tahmini göster" açık mı (varsayılan açık). */
internal suspend fun Repository.wakeWindowShown(): Boolean = getSetting(WakeWindowKeys.SHOW)?.toBooleanStrictOrNull() ?: true

/**
 * Uyku zamanı hatırlatması. Planlanmaz: kapalıysa, bebek uyuyorsa, emzirme sürüyorsa,
 * sessiz saatlere denk geliyorsa (ayar açıkken) ya da nöbet planında o saatte başka biri nöbetteyse (ayar açıkken).
 */
internal suspend fun scheduleWakeReminder(repo: Repository, notifier: Notifier, babyName: String, r: WakeWindowResult) {
    val prefs = repo.notificationPreferences()
    fun skip() = notifier.cancel(NotifyIds.SLEEP_WINDOW)
    if (!prefs.sleepEnabled) return skip()
    // Bebek uyuyor mu? (son uyku/uyanma kaydı açık bir uykuysa)
    val now = Repository.now()
    val lastSw = repo.eventsSince(now.date.minus(DatePeriod(days = 2)).toString())
        .filter { it.type == "SLEEP" || it.type == "WAKE" }.maxByOrNull { it.at }
    if (lastSw?.type == "SLEEP" && lastSw.detail == null) return skip()
    if (!repo.getSetting(NURSING_KEY).isNullOrBlank()) return skip()

    val lead = wwLead(prefs.sleepLeadMinutes)
    val tz = TimeZone.currentSystemDefault()
    val fireMillis = r.start.toInstant(tz).toEpochMilliseconds() - lead * 60_000L
    val fireAt = kotlinx.datetime.Instant.fromEpochMilliseconds(fireMillis).toLocalDateTime(tz)
    val quiet = repo.getSetting(WakeWindowKeys.QUIET)?.toBooleanStrictOrNull() ?: true
    if (quiet) {
        val h = fireAt.hour
        val inQuiet = if (prefs.quietStartHour > prefs.quietEndHour) h >= prefs.quietStartHour || h < prefs.quietEndHour
        else h >= prefs.quietStartHour && h < prefs.quietEndHour
        if (inQuiet) return skip()
    }
    if (repo.getSetting(WakeWindowKeys.SHIFT)?.toBooleanStrictOrNull() == true) {
        val plan = ShiftPlan.decode(repo.getSetting(ShiftPlan.KEY))
        val me = repo.getSetting("sync_display_name")?.trim()?.ifEmpty { null }
        if (plan != null && me != null) {
            val night = nightDateFor(plan.night, fireAt)
            val duty = dutyNow(plan, night, repo.nightBlocks(plan, night), fireAt)
            val onDuty = plan.names.getOrNull(duty.who)
            if (onDuty != null && !onDuty.equals(me, ignoreCase = true)) return skip()
        }
    }
    val awakeAtFire = minutesBetween(r.wakeAt, r.start) - lead
    notifier.schedule(
        NotifyIds.SLEEP_WINDOW,
        "$babyName için uyku zamanı yaklaşıyor",
        "${wwDuration(awakeAtFire)}'dır uyanık. Uyku penceresi ${hm(r.start)}'te başlıyor.",
        fireMillis,
        category = NotifyCategory.WAKE_WINDOW,
    )
}

/** Durum kartının "Uyanık" haline dokununca: tahmin, 3 adımlı açıklama, uykulu işaretler. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WakeWindowSheet(r: WakeWindowResult, babyName: String, ageText: String, now: LocalDateTime, onSettings: () -> Unit, onSleep: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val best = r.start.let { val m = it.hour * 60 + it.minute + 15; "${(m / 60 % 24).toString().padStart(2, '0')}:${(m % 60).toString().padStart(2, '0')}" }
    val awake = minutesBetween(r.wakeAt, now).coerceAtLeast(0)
    DesignSheet("Uyku penceresi", onDismiss) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cs.primaryContainer).padding(12.dp)) {
            Text("Sıradaki uyku", fontSize = 13.sp, color = cs.onPrimaryContainer)
            Text("${hm(r.start)} – ${hm(r.end)}", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimaryContainer, style = TabularNums)
            Text("En uygun ~$best · ${awake / 60} sa ${(awake % 60).toString().padStart(2, '0')} dk’dır uyanık", fontSize = 13.sp, color = cs.onPrimaryContainer)
        }
        Text("Nasıl hesapladık?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
        Step(1, "Yaşa göre pencere", "$ageText bebekler genelde ${r.age.minMinutes}–${r.age.maxMinutes} dk uyanık kalır.")
        Step(2, "$babyName’in son 3 günü",
            r.recentAvg?.let { "Ortalama uyanıklık $it dk; pencereyi buna göre ${if (r.usesPersonal) "ayarladık" else "karşılaştırdık"}." }
                ?: "Henüz yeterli kayıt yok; yalnızca yaşa göre aralık kullanıldı.")
        Step(3, "Son uykunun uzunluğu",
            when {
                r.lastSleepMin == null -> "Son uyku süresi kayıtlı değil; düzeltme yapılmadı."
                r.shortSleepShift > 0 -> "Son uyku kısa (${r.lastSleepMin} dk) olduğu için pencereyi ${r.shortSleepShift} dk erkene çektik."
                else -> "Son uyku ${wwDuration(r.lastSleepMin)} sürdü; düzeltme gerekmedi."
            })
        Text("Uykulu işaretler", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 18.dp))
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Göz ovuşturma", "Esneme", "Boşluğa bakma", "Huzursuzluk").forEach {
                Text(it, fontSize = 13.sp, color = c.textStrong, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(c.surfaceSubtle).padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
        Text("Tahmin bir rehberdir; bebeğinizin işaretleri her zaman önce gelir.", fontSize = 12.sp, lineHeight = 17.sp, color = c.textMuted, modifier = Modifier.padding(top = 12.dp))
        Row(Modifier.padding(top = 16.dp, bottom = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(10.dp))
                    .clickable(onClick = onSettings).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Ayarlar", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(vertical = 15.dp)) }
            Box(
                Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(cs.primary).clickable(onClick = onSleep),
                contentAlignment = Alignment.Center,
            ) { Text("Uyku başlat", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimary) }
        }
    }
}

@Composable
private fun Step(n: Int, title: String, body: String) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
            Text("$n", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
        }
        Column {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(body, fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted)
        }
    }
}

/** Ayarlar › Bildirimler › Uyku penceresi. */
@Composable
fun WakeWindowSettingsScreen(repo: Repository, notifier: Notifier, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val c = LocalBebekColors.current
    var show by remember { mutableStateOf(true) }
    var personal by remember { mutableStateOf(true) }
    var remind by remember { mutableStateOf(true) }
    var lead by remember { mutableIntStateOf(15) }
    var quiet by remember { mutableStateOf(true) }
    var shift by remember { mutableStateOf(false) }
    var quietLabel by remember { mutableStateOf("22:00 – 07:00") }
    var onDutyTonight by remember { mutableStateOf<String?>(null) }
    var babyName by remember { mutableStateOf("Bebeğin") }
    LaunchedEffect(Unit) {
        val p = repo.notificationPreferences()
        show = repo.wakeWindowShown()
        personal = (repo.getSetting(WakeWindowKeys.MODE) ?: "personal") == "personal"
        remind = p.sleepEnabled
        lead = wwLead(p.sleepLeadMinutes)
        quiet = repo.getSetting(WakeWindowKeys.QUIET)?.toBooleanStrictOrNull() ?: true
        shift = repo.getSetting(WakeWindowKeys.SHIFT)?.toBooleanStrictOrNull() ?: false
        quietLabel = "${p.quietStartHour.toString().padStart(2, '0')}:00 – ${p.quietEndHour.toString().padStart(2, '0')}:00"
        babyName = repo.baby().first()?.name ?: babyName
        ShiftPlan.decode(repo.getSetting(ShiftPlan.KEY))?.let { plan ->
            val n = Repository.now()
            val at = LocalDateTime(n.date, kotlinx.datetime.LocalTime(23, 0))
            val night = nightDateFor(plan.night, at)
            onDutyTonight = plan.names.getOrNull(dutyNow(plan, night, repo.nightBlocks(plan, night), at).who)
        }
    }
    fun save(k: String, v: String) { scope.launch { repo.setSetting(k, v) } }

    DetailPage("Uyku penceresi", onBack, modifier) {
        WwHeader("Tahmin")
        WwCard {
            WwSwitch(LineIcons.Moon, "Uyku penceresi tahmini", "Ana sayfada sıradaki uykuyu göster", show, first = true) { show = it; save(WakeWindowKeys.SHOW, "$it") }
            WwSwitch(LineIcons.Clock, "$babyName’in düzenine uyarla", "Son 3 günün kayıtlarını kullan", personal) {
                personal = it; save(WakeWindowKeys.MODE, if (it) "personal" else "age")
            }
        }
        WwHeader("Bildirim")
        WwCard {
            WwSwitch(LineIcons.Bell, "Uyku zamanı hatırlatması", null, remind, first = true) {
                remind = it; if (it) notifier.requestPermission(); save(NotificationSettingKeys.SLEEP, "$it")
            }
        }
        Text("Pencereden ne kadar önce?", fontSize = 14.sp, color = c.textStrong, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp))
        Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(4.dp)) {
            WW_LEADS.forEach { m ->
                val sel = lead == m
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(9.dp)).background(if (sel) c.surface else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { lead = m; save(NotificationSettingKeys.SLEEP_LEAD, "$m") },
                    contentAlignment = Alignment.Center,
                ) { Text("$m dk", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (sel) c.textStrong else c.textMuted) }
            }
        }
        Spacer(Modifier.height(12.dp))
        WwCard {
            WwSwitch(LineIcons.Moon, "Sessiz saatlerde gönderme", quietLabel, quiet, first = true) { quiet = it; save(WakeWindowKeys.QUIET, "$it") }
            WwSwitch(LineIcons.Family, "Nöbetteki kişiye gönder", onDutyTonight?.let { "Bu gece: $it" } ?: "Nöbet planı yok", shift) { shift = it; save(WakeWindowKeys.SHIFT, "$it") }
        }
        Text("Bebek uyurken ya da emzirme sürerken hatırlatma gönderilmez.", fontSize = 12.sp, lineHeight = 17.sp, color = c.textMuted,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp))
    }
}

@Composable
private fun WwHeader(t: String) = Text(t, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = LocalBebekColors.current.textStrong,
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp))

@Composable
private fun WwCard(content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))) { content() }
}

@Composable
private fun WwSwitch(icon: ImageVector, title: String, sub: String?, checked: Boolean, first: Boolean = false, onChange: (Boolean) -> Unit) {
    val c = LocalBebekColors.current
    if (!first) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = c.textStrong)
            if (sub != null) Text(sub, fontSize = 13.sp, color = c.textMuted)
        }
        DesignSwitch(checked, onChange)
    }
}
