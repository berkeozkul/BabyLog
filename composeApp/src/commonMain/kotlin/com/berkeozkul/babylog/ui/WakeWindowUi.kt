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
internal suspend fun scheduleWakeWindowReminder(repo: Repository, notifier: Notifier, babyName: String, r: WakeWindowResult) {
    val prefs = repo.notificationPreferences()
    if (!prefs.sleepEnabled) return notifier.cancel(NotifyIds.SLEEP_WINDOW)
    val fireMillis = r.start.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds() - prefs.sleepLeadMinutes * 60_000L
    val nightSkip = repo.getSetting(WakeWindowKeys.NIGHT_SKIP)?.toBooleanStrictOrNull() ?: true
    if (nightSkip && (r.start.hour >= 21 || r.start.hour < 7)) return notifier.cancel(NotifyIds.SLEEP_WINDOW)
    val awakeAtFire = minutesBetween(r.wakeAt, r.start) - prefs.sleepLeadMinutes
    notifier.schedule(
        NotifyIds.SLEEP_WINDOW,
        "$babyName için uyku zamanı yaklaşıyor",
        "${wwDuration(awakeAtFire)}'dır uyanık. Uyku penceresi ${hhmm(r.start)}'te başlıyor.",
        fireMillis,
        category = com.berkeozkul.babylog.notify.NotifyCategory.WAKE_WINDOW,
    )
}

@Composable
internal fun WakeWindowCard(
    r: WakeWindowResult,
    now: LocalDateTime,
    onSlept: () -> Unit,
    onExplain: () -> Unit,
    onSound: () -> Unit,
) {
    val c = LocalBebekColors.current
    val awake = minutesBetween(r.wakeAt, now).coerceAtLeast(0)
    val closed = now > r.end
    val toStart = minutesBetween(now, r.start)
    Column(
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, if (closed) c.warning else c.border, RoundedCornerShape(14.dp)).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (closed) "UYANIK · ${wwDuration(awake)}" else "UYANIK · ${hhmm(r.wakeAt)}'den beri",
                    fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, color = c.textMuted,
                )
                if (closed) Text("Uyku penceresi ${hhmm(r.end)}'te kapandı", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 6.dp))
                else Text("${awake / 60}:${(awake % 60).toString().padStart(2, '0')}", fontSize = 40.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            }
            if (!closed) Column(horizontalAlignment = Alignment.End) {
                Text("Uyku penceresi", fontSize = 12.sp, color = c.textMuted)
                Text("${hhmm(r.start)} – ${hhmm(r.end)}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            }
        }
        WakeTimeline(r, now)
        Text(
            if (closed) "Fazla yorgun bebekler uykuya dalmakta zorlanabilir. Işığı kısmak, sakin bir ortam ve ninni yardımcı olabilir."
            else if (toStart > 0) buildAnnotatedString {
                append("Yaklaşık ")
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = c.textStrong)) { append(wwDuration(toStart)) }
                append(" sonra uykusu gelebilir. Esneme, göz ovma gibi işaretleri de izleyin.")
            }.text else "Uyku penceresi açık. Esneme, göz ovma gibi işaretleri izleyin.",
            fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 12.dp),
        )
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryAction("Uyudu", modifier = Modifier.weight(1f), top = 0.dp, onClick = onSlept)
            Box(Modifier.weight(1f)) {
                if (closed) SecondaryAction("Uyku sesi", Modifier.fillMaxWidth(), onSound)
                else SecondaryAction("Günün planı", Modifier.fillMaxWidth(), onExplain)
            }
        }
    }
}

@Composable
private fun WakeTimeline(r: WakeWindowResult, now: LocalDateTime) {
    val c = LocalBebekColors.current
    val spanEnd = maxOf(minutesBetween(r.wakeAt, r.end) + 25, minutesBetween(r.wakeAt, now) + 10)
    val ticks = buildList {
        add(0)
        var m = 60 - r.wakeAt.minute
        while (m < spanEnd - 35) { if (m > 35) add(m); m += 60 }
        add(spanEnd)
    }
    val nowM = minutesBetween(r.wakeAt, now).coerceIn(0, spanEnd)
    val ws = minutesBetween(r.wakeAt, r.start); val we = minutesBetween(r.wakeAt, r.end)
    val track = c.surfaceSubtle; val fill = c.textMuted.copy(alpha = 0.35f); val band = c.action.copy(alpha = 0.25f)
    val bandEdge = c.action; val dot = c.textStrong
    Column(Modifier.padding(top = 14.dp)) {
        Canvas(Modifier.fillMaxWidth().height(14.dp)) {
            val k = size.width / spanEnd
            val h = 8.dp.toPx(); val y = (size.height - h) / 2
            drawRoundRect(track, Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
            drawRoundRect(fill, Offset(0f, y), Size(nowM * k, h), CornerRadius(h / 2))
            drawRect(band, Offset(ws * k, y), Size((we - ws) * k, h))
            drawRect(bandEdge, Offset(ws * k, y - 2), Size(2.dp.toPx(), h + 4))
            drawRect(bandEdge, Offset(we * k - 2.dp.toPx(), y - 2), Size(2.dp.toPx(), h + 4))
            drawCircle(dot, 5.dp.toPx(), Offset(nowM * k, size.height / 2))
        }
        Box(Modifier.fillMaxWidth().padding(top = 4.dp).height(16.dp)) {
            ticks.forEachIndexed { i, m ->
                val lt = r.wakeAt.plusMinutes(m)
                val label = hhmm(lt)
                Text(
                    label, fontSize = 11.sp, color = c.textMuted,
                    modifier = Modifier.align(
                        when (i) { 0 -> Alignment.CenterStart; ticks.lastIndex -> Alignment.CenterEnd; else -> Alignment.Center }
                    ).let { mod -> if (i in 1 until ticks.lastIndex) mod.layoutFraction(m.toFloat() / spanEnd) else mod },
                )
            }
        }
    }
}

/** Positions a centred child at [fraction] of the parent's width. */
private fun Modifier.layoutFraction(fraction: Float) = this.layout { measurable, constraints ->
    val p = measurable.measure(constraints.copy(minWidth = 0))
    layout(constraints.maxWidth, p.height) { p.place(((constraints.maxWidth * fraction) - p.width / 2f).toInt(), 0) }
}

private fun LocalDateTime.plusMinutes(m: Int): LocalDateTime =
    kotlinx.datetime.Instant.fromEpochMilliseconds(toInstant(TimeZone.UTC).toEpochMilliseconds() + m * 60_000L)
        .toLocalDateTime(TimeZone.UTC)

@Composable
internal fun WakeWindowExplainSheet(
    r: WakeWindowResult,
    babyName: String,
    ageMonths: Int,
    offset: Int,
    onOffset: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalBebekColors.current
    DesignSheet("Uyku planı", onDismiss) {
        Text(
            buildAnnotatedString {
                append("$babyName ")
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = c.textStrong)) { append(hhmm(r.wakeAt)) }
                append("'de uyandı. Bir sonraki uykuya kadar uyanık kalma süresini iki kaynaktan tahmin ediyoruz:")
            },
            fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 12.dp),
        )
        Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, c.border, RoundedCornerShape(10.dp))) {
            ExplainRow("Yaşına göre yaygın aralık", "$ageMonths aylık bebekler için", r.age.label)
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            ExplainRow(
                "$babyName'in son 7 günü",
                r.personal?.let { "Gündüz · ${it.samples} kayıt" } ?: "En az 5 günlük uyku kaydı gerekir",
                r.personal?.let { "${wwDuration(it.minMinutes)} – ${wwDuration(it.maxMinutes)}" } ?: "—",
            )
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            ExplainRow("Bugünkü pencere", if (r.usesPersonal) "Kişisel veriye ağırlık verilir" else "Yaşa göre aralık kullanılır", "${hhmm(r.start)} – ${hhmm(r.end)}", strong = true)
        }
        val plan = com.berkeozkul.babylog.model.projectDayPlan(r, ageMonths)
        FieldLabel("Günün uyku planı")
        Column(Modifier.padding(top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, c.border, RoundedCornerShape(10.dp))) {
            plan.forEachIndexed { i, p ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                ExplainRow(
                    if (p.night) "Gece uykusu" else "${i + 1}. şekerleme",
                    if (p.night) "Yatış rutinine ~30 dk önce başlayın" else "~${wwDuration(com.berkeozkul.babylog.model.minutesBetween(p.start, p.end!!))}",
                    if (p.night) hhmm(p.start) else "${hhmm(p.start)} – ${hhmm(p.end!!)}",
                    strong = i == 0 || p.night,
                )
            }
        }
        if (ageMonths < 2) NoteBox("İlk 6–8 haftada gece-gündüz ritmi henüz oturmamıştır; plan çok esnektir. Bebeğinizin işaretlerini öne alın.")
        NoteBox("Bu bir tahmindir. Bebeğiniz daha erken yorgun görünüyorsa beklemenize gerek yok; tahmin, kaydettiğiniz uykularla her gün güncellenir.")
        FieldLabel("Bugün için ayarla")
        val opts = listOf(-15 to "15 dk erken", 0 to "Önerilen", 15 to "15 dk geç")
        ChoiceRow(opts.map { it.second }, opts.first { it.first == offset }.second, height = 44) { l -> onOffset(opts.first { it.second == l }.first) }
        PrimaryAction("Tamam", onClick = onDismiss)
    }
}

@Composable
private fun ExplainRow(title: String, sub: String, value: String, strong: Boolean = false) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Medium, color = c.textStrong)
            Text(sub, fontSize = 13.sp, color = c.textMuted)
        }
        Spacer(Modifier.width(8.dp))
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (strong) c.action else c.textStrong)
    }
}

@Composable
fun WakeWindowSettingsScreen(repo: Repository, notifier: Notifier, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(true) }
    var lead by remember { mutableIntStateOf(0) }
    var family by remember { mutableStateOf(false) }
    var night by remember { mutableStateOf(true) }
    var mode by remember { mutableStateOf("personal") }
    var custom by remember { mutableIntStateOf(105) }
    LaunchedEffect(Unit) {
        val p = repo.notificationPreferences()
        enabled = p.sleepEnabled; lead = p.sleepLeadMinutes
        family = repo.getSetting(WakeWindowKeys.FAMILY)?.toBooleanStrictOrNull() ?: false
        night = repo.getSetting(WakeWindowKeys.NIGHT_SKIP)?.toBooleanStrictOrNull() ?: true
        mode = repo.getSetting(WakeWindowKeys.MODE) ?: "personal"
        custom = repo.getSetting(WakeWindowKeys.CUSTOM)?.toIntOrNull() ?: 105
    }
    fun save(k: String, v: String) { scope.launch { repo.setSetting(k, v) } }

    DetailPage("Uyku penceresi", onBack, modifier) {
        SectionCaps("Bildirim", top = 20)
        SwitchRow("Uyku zamanı hatırlatması", "“Uyandı” kaydında otomatik kurulur", enabled) {
            enabled = it; notifier.requestPermission(); save(NotificationSettingKeys.SLEEP, "$it")
        }
        if (enabled) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                FieldLabel("Ne zaman haber verelim?", top = 8)
                val opts = listOf(30 to "30 dk önce", 15 to "15 dk önce", 0 to "Pencere başında")
                ChoiceRow(opts.map { it.second }, (opts.firstOrNull { it.first == lead } ?: opts.last()).second, height = 44) { l ->
                    lead = opts.first { it.second == l }.first; save(NotificationSettingKeys.SLEEP_LEAD, "$lead")
                }
            }
            Spacer(Modifier.height(8.dp))
            SwitchRow("Aileye de gönder", "Aile eşitlemesindeki kişiler", family) { family = it; save(WakeWindowKeys.FAMILY, "$it") }
            SwitchRow("Gece uyanmalarında gönderme", "21:00 – 07:00 arası", night) { night = it; save(WakeWindowKeys.NIGHT_SKIP, "$it") }
        }
        SectionCaps("Hesaplama")
        Column(Modifier.padding(horizontal = 20.dp)) {
            val opts = listOf("personal" to "Kişisel + yaş", "age" to "Yalnızca yaş", "custom" to "Kendi sürem")
            ChoiceRow(opts.map { it.second }, opts.first { it.first == mode }.second, height = 44) { l ->
                mode = opts.first { it.second == l }.first; save(WakeWindowKeys.MODE, mode)
            }
            if (mode == "custom") {
                FieldLabel("Uyanık kalma süresi")
                Stepper(wwDuration(custom), "", { custom = (custom - 15).coerceAtLeast(30); save(WakeWindowKeys.CUSTOM, "$custom") }, { custom = (custom + 15).coerceAtMost(360); save(WakeWindowKeys.CUSTOM, "$custom") })
            }
        }
        FootNote("Kişisel hesap en az 5 günlük uyku kaydıyla başlar; o zamana kadar yaşa göre aralık kullanılır.")
    }
}
