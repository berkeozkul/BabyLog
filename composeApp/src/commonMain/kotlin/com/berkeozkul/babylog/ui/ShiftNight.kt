package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.live.LivePush
import com.berkeozkul.babylog.model.NightBlock
import com.berkeozkul.babylog.model.NightMode
import com.berkeozkul.babylog.model.NightRule
import com.berkeozkul.babylog.model.ShiftPlan
import com.berkeozkul.babylog.model.blockProblems
import com.berkeozkul.babylog.model.currentShift
import com.berkeozkul.babylog.model.decodeBlocks
import com.berkeozkul.babylog.model.durTr
import com.berkeozkul.babylog.model.encodeBlocks
import com.berkeozkul.babylog.model.hmm
import com.berkeozkul.babylog.model.longestOff
import com.berkeozkul.babylog.model.nameDative
import com.berkeozkul.babylog.model.round30
import com.berkeozkul.babylog.model.timeDative
import com.berkeozkul.babylog.model.timeLocative
import com.berkeozkul.babylog.sync.SYNC_DISPLAY_NAME
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus

// ---------------------------------------------------------------------------
// Gece nöbeti: hesaplama yardımcıları
// ---------------------------------------------------------------------------

internal fun nightOverrideKey(d: LocalDate) = "shift_night_$d"
internal const val SHIFT_SWAP_KEY = "shift_swap"

/** Şu an hangi gecenin içindeyiz (sabah 03:00 → dünün gecesi). */
internal fun nightDateFor(rule: NightRule, now: LocalDateTime): LocalDate {
    val m = now.hour * 60 + now.minute
    return if (rule.end > 1440 && m < rule.end - 1440) now.date.minus(1, DateTimeUnit.DAY) else now.date
}

/** now'ın gece tarihine göre dakikası (ertesi sabah 1440+). */
internal fun nightMinute(night: LocalDate, now: LocalDateTime): Int =
    (now.date.toEpochDays() - night.toEpochDays()).toInt() * 1440 + now.hour * 60 + now.minute

internal suspend fun Repository.nightBlocks(plan: ShiftPlan, d: LocalDate): List<NightBlock> =
    decodeBlocks(getSetting(nightOverrideKey(d))).takeIf { it.isNotEmpty() } ?: plan.night.blocksFor(d)

internal data class Duty(val who: Int, val until: LocalDateTime, val inNight: Boolean)

/** Şu an nöbette olan: gece bloklarından, gündüzse saatlik plandan. */
internal fun dutyNow(plan: ShiftPlan, nightDate: LocalDate, blocks: List<NightBlock>, now: LocalDateTime): Duty {
    val m = nightMinute(nightDate, now)
    fun at(abs: Int) = LocalDateTime(nightDate.plus(abs / 1440, DateTimeUnit.DAY), LocalTime((abs % 1440) / 60, abs % 60))
    blocks.firstOrNull { m >= it.start && m < it.end }?.let { return Duty(it.who, at(it.end), true) }
    val (owner, next) = currentShift(plan.todayHours(), now.hour)
    var until = LocalDateTime(now.date.plus(next / 24, DateTimeUnit.DAY), LocalTime(next % 24, 0))
    val nightStart = blocks.minOfOrNull { it.start }?.let { at(it) }
    if (nightStart != null && nightStart > now && nightStart < until) until = nightStart
    return Duty(owner, until, false)
}

/** Son 7 gecedeki beslenmelerden tekrar eden saatler (~30 dk'ya yuvarlı). */
internal data class FeedGuess(val times: List<Int>, val avgGap: Int, val nights: Int)

internal suspend fun Repository.feedGuess(rule: NightRule, night: LocalDate): FeedGuess {
    val since = night.minus(8, DateTimeUnit.DAY)
    val feeds = eventsSince(since.toString()).filter { it.type == "NURSE" || it.type == "FEED" }
        .mapNotNull { runCatching { LocalDateTime.parse(it.at) }.getOrNull() }
    val perNight = (1..7).map { i ->
        val d = night.minus(i, DateTimeUnit.DAY)
        feeds.map { nightMinute(d, it) }.filter { it >= rule.start && it < rule.end }.sorted()
    }.filter { it.isNotEmpty() }
    if (perNight.size < 3) return FeedGuess(emptyList(), 0, perNight.size)
    val clusters = mutableListOf<MutableList<Int>>()
    perNight.flatten().sorted().forEach { t ->
        val last = clusters.lastOrNull()
        if (last != null && t - last.average() <= 75) last += t else clusters += mutableListOf(t)
    }
    val times = clusters.filter { it.size >= maxOf(2, perNight.size / 2) }.map { round30(it.average().toInt()) }.distinct()
    val gap = if (times.size >= 2) times.zipWithNext { a, b -> b - a }.average().toInt() else 0
    return FeedGuess(times, gap, perNight.size)
}

private fun ShiftPlan.nursing(): Int = if (night.nurseOnlyForFeeds) roles.indexOfFirst { it.equals("Anne", true) } else -1

private fun rangesOf(blocks: List<NightBlock>, who: Int) =
    blocks.filter { it.who == who }.joinToString(" ve ") { "${hmm(it.start)}–${hmm(it.end)}" }

/** Bloklara bakıp aynı kişinin ardışık bloklarını birleştirir. */
private fun merged(blocks: List<NightBlock>): List<NightBlock> =
    blocks.sortedBy { it.start }.fold(mutableListOf()) { acc, b ->
        val l = acc.lastOrNull()
        if (l != null && l.who == b.who && l.end == b.start) acc[acc.size - 1] = l.copy(end = b.end) else acc += b
        acc
    }

// ---------------------------------------------------------------------------
// Renkler
// ---------------------------------------------------------------------------

private class ShiftPalette(val a: Color, val b: Color, val on: Color)

@Composable
private fun isDarkTheme() = LocalBebekColors.current.background == BebekDarkColors.background

/** Kişinin profilde seçtiği nöbet rengi varsa o; yoksa varsayılan (gece temasında açık tonlar). */
@Composable
private fun shiftPalette(names: List<String>): ShiftPalette {
    val dark = isDarkTheme()
    val ca = Members.colorOf(names.getOrNull(0)); val cb = Members.colorOf(names.getOrNull(1))
    return when {
        ca != null || cb != null -> ShiftPalette(ca ?: ShiftA, cb ?: ShiftB, Color.White)
        dark -> ShiftPalette(Color(0xFFD0A0C4), Color(0xFF9FAEDC), Color(0xFF0B0F10))
        else -> ShiftPalette(ShiftA, ShiftB, Color.White)
    }
}

private fun ShiftPalette.of(who: Int) = if (who == 0) a else b

/** 135° beyaz çizgiler (ikinci kişinin deseni). */
private fun Modifier.stripes(on: Boolean): Modifier = if (!on) this else drawBehind {
    clipRect {
        val step = 9.dp.toPx(); val w = 3.dp.toPx()
        var x = -size.height
        while (x < size.width + size.height) {
            drawLine(Color.White.copy(alpha = .28f), Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = w)
            x += step
        }
    }
}

// ---------------------------------------------------------------------------
// Zaman çizelgesi
// ---------------------------------------------------------------------------

@Composable
private fun NightTimeline(
    rule: NightRule,
    blocks: List<NightBlock>,
    names: List<String>,
    height: Dp,
    feeds: List<Pair<Int, String>> = emptyList(),
    nowMin: Int? = null,
    onBlock: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val c = LocalBebekColors.current
    val pal = shiftPalette(names)
    val from = minOf(1200, (minOf(rule.start, blocks.minOfOrNull { it.start } ?: rule.start) / 120) * 120)
    val to = maxOf(1920, ((maxOf(rule.end, blocks.maxOfOrNull { it.end } ?: rule.end) + 119) / 120) * 120)
    fun y(m: Int): Dp = height * ((m - from).toFloat() / (to - from))
    Box(modifier.fillMaxWidth().height(height)) {
        Canvas(Modifier.fillMaxSize()) {
            val x0 = 48.dp.toPx()
            var t = from
            while (t <= to) {
                val yy = size.height * (t - from) / (to - from)
                drawLine(c.border, Offset(x0, yy), Offset(size.width, yy), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
                t += 120
            }
        }
        var t = from
        while (t <= to) {
            Text(hmm(t), fontSize = 12.sp, color = c.textMuted, modifier = Modifier.offset(y = y(t) - 8.dp).width(44.dp))
            t += 120
        }
        blocks.forEach { b ->
            val col = pal.of(b.who)
            val h = (y(b.end) - y(b.start) - 4.dp).coerceAtLeast(14.dp)
            Row(
                Modifier.offset(y = y(b.start) + 2.dp).padding(start = 56.dp).fillMaxWidth().height(h)
                    .clip(RoundedCornerShape(10.dp)).background(col).stripes(b.who == 1)
                    .let { if (onBlock != null) it.clickable(onClick = onBlock) else it }
                    .padding(horizontal = 12.dp, vertical = if (h < 48.dp) 4.dp else 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = if (h < 48.dp) Alignment.CenterVertically else Alignment.Top,
            ) {
                val name = names.getOrElse(b.who) { "" }
                if (Members.of(name)?.photo.isNullOrBlank()) Box(Modifier.size(28.dp).clip(CircleShape).background(Color.White.copy(alpha = .9f)), contentAlignment = Alignment.Center) {
                    Text(name.take(1).uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = col)
                } else MemberAvatar(name, 24, ring = Color.White.copy(alpha = .9f))
                if (h < 48.dp) {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp)) { append(name) }
                            append("  ${hmm(b.start)} – ${hmm(b.end)} · ${durTr(b.minutes)}")
                        },
                        fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.on, maxLines = 1,
                    )
                } else Column {
                    Text(name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.on, maxLines = 1)
                    Text("${hmm(b.start)} – ${hmm(b.end)} · ${durTr(b.minutes)}", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.on.copy(alpha = .95f), maxLines = 1)
                }
            }
        }
        feeds.forEach { (m, label) ->
            Row(
                Modifier.align(Alignment.TopEnd).offset(x = (-10).dp, y = y(m) - 9.dp).clip(RoundedCornerShape(6.dp))
                    .background(c.surface).padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(BtIcons.Biberon, "Beslenme", tint = c.textStrong, modifier = Modifier.size(12.dp))
                Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            }
        }
        if (nowMin != null && nowMin in from..to) {
            Box(Modifier.offset(y = y(nowMin) - 1.dp).padding(start = 40.dp).fillMaxWidth().height(2.dp).background(c.textStrong))
            Box(Modifier.offset(x = 38.dp, y = y(nowMin) - 4.dp).size(8.dp).clip(CircleShape).background(c.textStrong))
        }
    }
}

@Composable
private fun SleepShareCard(plan: ShiftPlan, blocks: List<NightBlock>) {
    val c = LocalBebekColors.current
    val pal = shiftPalette(plan.names)
    val a = longestOff(blocks, 0, plan.night.start, plan.night.end)
    val b = longestOff(blocks, 1, plan.night.start, plan.night.end)
    val balanced = kotlin.math.abs(a - b) <= 60
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Uyku payı", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.textStrong)
            Text(if (balanced) "Dengeli" else "Dengesiz", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (balanced) c.success else c.warning)
        }
        Row(Modifier.padding(top = 8.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))) {
            if (a > 0) Box(Modifier.weight(a.toFloat()).height(8.dp).background(pal.a))
            if (b > 0) Box(Modifier.weight(b.toFloat()).height(8.dp).background(pal.b).stripes(true))
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${plan.names.getOrElse(0) { "" }} kesintisiz ${durTr(a)} uyur", fontSize = 13.sp, color = c.textMuted)
            Text("${plan.names.getOrElse(1) { "" }} ${durTr(b)}", fontSize = 13.sp, color = c.textMuted)
        }
    }
}

@Composable
private fun Avatar(name: String, color: Color, size: Int = 32, textColor: Color = Color.White) {
    if (!Members.of(name)?.photo.isNullOrBlank()) return MemberAvatar(name, size - 8, ring = color)
    Box(Modifier.size(size.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
    }
}

@Composable
private fun ShiftNote(text: String, icon: ImageVector = BtIcons.Bilgi, tint: Color? = null) {
    val c = LocalBebekColors.current
    Row(
        Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = tint ?: c.textMuted, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = tint ?: c.textStrong)
    }
}

/** Seçili: 2dp teal kenar, tonlu zemin, onay işareti. */
@Composable
private fun SelChip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Row(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(if (selected) c.actionContainer else c.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.action else c.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) { Icon(LineIcons.Check, null, tint = c.action, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = c.textStrong, maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** Saat seçici; 12:00'den küçük saatler ertesi sabah sayılır. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NightTimeDialog(initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val st = rememberTimePickerState((initial / 60) % 24, initial % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val m = st.hour * 60 + st.minute
                onPick(if (m < 12 * 60) m + 1440 else m)
            }) { Text("Tamam") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
        text = { TimePicker(st) },
    )
}

// ---------------------------------------------------------------------------
// Sayfa
// ---------------------------------------------------------------------------

private enum class NightTab(val label: String) { TONIGHT("Bu gece"), TOMORROW("Yarın"), WEEKEND("Hafta sonu") }

@Composable
internal fun ShiftPlanPage(repo: Repository, babyName: String, onBack: () -> Unit, onInvite: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var plan by remember { mutableStateOf<ShiftPlan?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(NightTab.TONIGHT) }
    var blocks by remember { mutableStateOf(emptyList<NightBlock>()) }
    var overridden by remember { mutableStateOf(false) }
    var guess by remember { mutableStateOf(FeedGuess(emptyList(), 0, 0)) }
    var editingPlan by remember { mutableStateOf(false) }
    var how by remember { mutableStateOf(false) }
    var editNight by remember { mutableStateOf(false) }
    var composeSwap by remember { mutableStateOf(false) }
    var swap by remember { mutableStateOf<List<String>?>(null) }
    var me by remember { mutableStateOf(-1) }
    var myDevice by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    var swapOpen by remember { mutableStateOf(false) }
    val now = Repository.now()

    LaunchedEffect(Unit) {
        Members.load(repo)
        plan = ShiftPlan.decode(repo.getSetting(ShiftPlan.KEY)); loaded = true
        myDevice = LivePush.deviceId(repo)
    }
    val p = plan
    val tonight = p?.let { nightDateFor(it.night, now) } ?: Repository.today()
    val date = when (tab) {
        NightTab.TONIGHT -> tonight
        NightTab.TOMORROW -> tonight.plus(1, DateTimeUnit.DAY)
        NightTab.WEEKEND -> {
            var d = tonight.plus(1, DateTimeUnit.DAY)
            while (d.dayOfWeek != DayOfWeek.SATURDAY) d = d.plus(1, DateTimeUnit.DAY)
            d
        }
    }
    LaunchedEffect(p, date, tick) {
        val pl = p ?: return@LaunchedEffect
        val o = decodeBlocks(repo.getSetting(nightOverrideKey(date)))
        overridden = o.isNotEmpty()
        blocks = o.ifEmpty { pl.night.blocksFor(date) }
        guess = repo.feedGuess(pl.night, tonight)
        val myName = repo.getSetting(SYNC_DISPLAY_NAME).orEmpty().trim()
        me = pl.names.indexOfFirst { it.isNotBlank() && it.equals(myName, true) }
        swap = repo.getSetting(SHIFT_SWAP_KEY)?.split("|")?.takeIf {
            it.size >= 6 && it[5] == "sent" && it[2] != myDevice && runCatching { LocalDate.parse(it[0]) >= tonight }.getOrDefault(false)
        }
    }
    fun savePlan(np: ShiftPlan) { plan = np; scope.launch { repo.setSetting(ShiftPlan.KEY, np.encode()); tick++ } }

    if (loaded && p == null) {
        DetailPage("Nöbet planı", onBack, modifier, subtitle = babyName) {
            Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 110.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(BtIcons.Nobet, null, tint = c.textMuted, modifier = Modifier.size(28.dp))
                }
                Text("Henüz nöbet planı yok", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
                Text(
                    "Geceyi bölüşün: kimin hangi saatlerde kalkacağını belirleyin, herkes bir uzun blok uyusun.",
                    fontSize = 16.sp, lineHeight = 24.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
                )
                Spacer(Modifier.height(20.dp))
                PrimaryAction("Plan oluştur", top = 0.dp) { naming = true }
                Text(
                    buildAnnotatedString {
                        append("Plan için ailede en az 2 kişi olmalı · ")
                        withStyle(SpanStyle(color = c.action, fontWeight = FontWeight.Bold)) { append("Kişi davet et") }
                    },
                    fontSize = 14.sp, color = c.textMuted, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp).clickable(onClick = onInvite),
                )
            }
        }
    } else if (p != null && editingPlan) {
        PlanEditorPage(p, onBack = { editingPlan = false }, modifier = modifier) { rule ->
            editingPlan = false
            savePlan(p.copy(night = rule))
        }
    } else if (p != null) {
        val dark = isDarkTheme()
        val nowMin = if (date == tonight) nightMinute(tonight, now) else null
        val duty = dutyNow(p, tonight, if (date == tonight) blocks else emptyList(), now)
        val nursing = p.nursing()
        val feeds = guess.times.map { m ->
            val owner = blocks.firstOrNull { m >= it.start && m < it.end }?.who
            m to if (nursing >= 0 && owner != null && owner != nursing) "~${hmm(m)} ${p.names.getOrElse(owner) { "" }} uyandırır" else "~${hmm(m)}"
        }
        Column(modifier.fillMaxSize().background(c.background)) {
            // Başlık
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                    BebekIcon(BebekIcons.ChevronLeft, "Geri", size = 22.dp, tint = c.textStrong)
                }
                Column(Modifier.weight(1f)) {
                    Text("Nöbet planı", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(
                        if (dark) "Bu gece · ${hmm(p.night.start)} – ${hmm(p.night.end)}" else "$babyName · ${p.names.joinToString(" ve ")}",
                        fontSize = 13.sp, color = c.textMuted,
                    )
                }
                if (!dark) Row(
                    Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(10.dp))
                        .clickable { editingPlan = true }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(BtIcons.Duzenle, null, tint = c.textStrong, modifier = Modifier.size(16.dp))
                    Text("Planı değiştir", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                swap?.let { s -> SwapBanner(p, s) { composeSwap = false; swapOpen = true } }
                if (dark) {
                    NightNowCard(p, duty, feeds.map { it.first }, nursing, nowMin)
                    NightTimeline(p.night, blocks, p.names, 300.dp, nowMin = nowMin, onBlock = { editNight = true }, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp))
                } else {
                    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NightTab.entries.forEach { t -> SelChip(t.label, tab == t, Modifier.weight(1f)) { tab = t } }
                    }
                    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            if (date == tonight) {
                                Text(if (duty.inNight) "ŞU AN NÖBETTE" else "ŞU AN", fontSize = 13.sp, color = c.textMuted)
                                Text(
                                    buildAnnotatedString {
                                        append(p.names.getOrElse(duty.who) { "" })
                                        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = c.textMuted, fontSize = 15.sp)) {
                                            append(" · ${timeDative(duty.until.hour * 60 + duty.until.minute)} kadar")
                                        }
                                    },
                                    fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
                                )
                            } else {
                                Text("İLK NÖBET", fontSize = 13.sp, color = c.textMuted)
                                Text(
                                    buildAnnotatedString {
                                        append(p.names.getOrElse(blocks.firstOrNull()?.who ?: 0) { "" })
                                        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = c.textMuted, fontSize = 15.sp)) {
                                            append(" · ${dayLabel(date, tonight)}")
                                        }
                                    },
                                    fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
                                )
                            }
                        }
                        Text(
                            buildAnnotatedString {
                                append("Gece aralığı\n")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = c.textStrong)) { append("${hmm(p.night.start)} – ${hmm(p.night.end)}") }
                            },
                            fontSize = 13.sp, lineHeight = 18.sp, color = c.textMuted, textAlign = TextAlign.End,
                        )
                    }
                    NightTimeline(
                        p.night, blocks, p.names, 330.dp, feeds = feeds, nowMin = nowMin, onBlock = { editNight = true },
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
                    )
                }
                SleepShareCard(p, blocks)
                if (!dark) Row(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).clip(RoundedCornerShape(8.dp)).clickable { how = true }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(BtIcons.Bilgi, null, tint = c.action, modifier = Modifier.size(16.dp))
                    Text("Bu plan nasıl hesaplandı?", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action)
                }
                Spacer(Modifier.height(28.dp))
            }
        }
        if (how) HowSheet(p, blocks, guess, babyName, overridden) { how = false }
        if (editNight) TonightSheet(
            p, date, blocks, onDismiss = { editNight = false },
            onSwap = { editNight = false; composeSwap = true },
        ) { nb ->
            editNight = false
            scope.launch {
                val same = encodeBlocks(merged(nb)) == encodeBlocks(merged(p.night.blocksFor(date)))
                repo.setSetting(nightOverrideKey(date), if (same) "" else encodeBlocks(merged(nb))); tick++
            }
        }
        if (composeSwap) SwapComposeSheet(p, date, blocks, me, onDismiss = { composeSwap = false }) { from, note, proposed ->
            composeSwap = false
            scope.launch {
                repo.setSetting(SHIFT_SWAP_KEY, listOf(date.toString(), from.toString(), myDevice, note.replace("|", " "), encodeBlocks(proposed), "sent").joinToString("|"))
            }
        }
        val s = swap
        if (s != null && swapOpen) SwapRequestSheet(p, s, onDismiss = { swapOpen = false }) { accept ->
            swapOpen = false
            scope.launch {
                if (accept) repo.setSetting(nightOverrideKey(LocalDate.parse(s[0])), s[4])
                repo.setSetting(SHIFT_SWAP_KEY, s.toMutableList().also { it[5] = if (accept) "ok" else "no" }.joinToString("|"))
                tick++
            }
        }
    }
    if (naming) ShiftNamesSheet(plan?.names ?: listOf("", ""), onDismiss = { naming = false }) { names ->
        naming = false
        savePlan(plan?.copy(names = names) ?: ShiftPlan.create(names))
    }
}

private fun dayLabel(d: LocalDate, tonight: LocalDate): String {
    val days = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
    return if (d == tonight.plus(1, DateTimeUnit.DAY)) "yarın gece" else "${days[d.dayOfWeek.ordinal]} gecesi"
}

@Composable
private fun SwapBanner(p: ShiftPlan, s: List<String>, onOpen: () -> Unit) {
    val c = LocalBebekColors.current
    val from = s[1].toIntOrNull() ?: 0
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.actionContainer)
            .clickable(onClick = onOpen).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(BtIcons.Devir, null, tint = c.action, modifier = Modifier.size(20.dp))
        Text("${p.names.getOrElse(from) { "" }} nöbet değişmek istiyor", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
        Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun NightNowCard(p: ShiftPlan, duty: Duty, feeds: List<Int>, nursing: Int, nowMin: Int?) {
    val c = LocalBebekColors.current
    val pal = shiftPalette(p.names)
    val left = nowMin?.let { n ->
        val until = (duty.until.hour * 60 + duty.until.minute).let { if (it < n % 1440) it + 1440 else it } + (n / 1440) * 1440
        (until - n).coerceAtLeast(0)
    } ?: 0
    val untilMin = duty.until.hour * 60 + duty.until.minute
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(if (duty.inNight) "ŞU AN NÖBETTE" else "ŞU AN", fontSize = 13.sp, color = c.textMuted)
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(p.names.getOrElse(duty.who) { "" }, pal.of(duty.who), textColor = pal.on)
            Column(Modifier.weight(1f)) {
                Text(p.names.getOrElse(duty.who) { "" }, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(
                    "${timeLocative(untilMin)} ${nameDative(p.names.getOrElse(1 - duty.who) { "" })} geçer · ${hm2(left)}",
                    fontSize = 14.sp, color = c.textMuted,
                )
            }
        }
        val next = nowMin?.let { n -> feeds.firstOrNull { it > n } }
        if (next != null) {
            val tail = if (nursing >= 0 && nursing != duty.who) " · ${p.names.getOrElse(nursing) { "" }} yalnızca bunun için uyanır." else "."
            Text("Sonraki beslenme ~${hmm(next)}$tail", fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

private fun hm2(m: Int) = if (m >= 60) "${m / 60} sa ${m % 60} dk" else "$m dk"

// ---------------------------------------------------------------------------
// Nasıl hesaplandı?
// ---------------------------------------------------------------------------

@Composable
private fun HowSheet(p: ShiftPlan, blocks: List<NightBlock>, g: FeedGuess, babyName: String, overridden: Boolean, onDismiss: () -> Unit) {
    val c = LocalBebekColors.current
    val r = p.night
    val nursing = p.nursing()
    DesignSheet("Plan nasıl hesaplandı?", onDismiss) {
        @Composable fun row(icon: ImageVector, title: String, body: String) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(body, fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted)
                }
            }
            RowDivider()
        }
        row(BtIcons.Saat, "Gece aralığı", "${hmm(r.start)} – ${hmm(r.end)} (sizin seçiminiz)")
        row(
            BtIcons.Nobet, "Plan türü",
            when (r.mode) {
                NightMode.HALF -> "Yarı yarıya · ilk blok en fazla 3 saat"
                NightMode.ROTATE -> "Sırayla · ${r.rotateHours} saatlik bloklar"
                NightMode.CUSTOM -> "Ben ayarlayayım · kendi bloklarınız"
            } + if (overridden) "\nBu gece için elle düzenlendi." else "",
        )
        row(
            BtIcons.Biberon, "Beslenmeler",
            when {
                g.times.isEmpty() -> "Henüz yeterli gece kaydı yok (${g.nights}/3 gece). Beslenmeleri kaydettikçe saatler burada görünür."
                g.avgGap > 0 -> "$babyName son 7 gecede ~${durTr(round30(g.avgGap))} arayla uyandı: ${g.times.joinToString(", ") { "~" + hmm(it) }}"
                else -> "$babyName son 7 gecede genelde ${g.times.joinToString(", ") { "~" + hmm(it) }} civarı uyandı"
            },
        )
        if (nursing >= 0) row(
            BtIcons.Emzirme, "Emzirme",
            "${p.names.getOrElse(1 - nursing) { "" }} nöbetteyken ${p.names.getOrElse(nursing) { "" }} yalnızca beslenme için uyandırılır",
        )
        val a = longestOff(blocks, 0, r.start, r.end); val b = longestOff(blocks, 1, r.start, r.end)
        row(BtIcons.Uyku, "Sonuç", "${p.names.getOrElse(0) { "" }} ${durTr(a)}, ${p.names.getOrElse(1) { "" }} ${durTr(b)} kesintisiz uyuyabilir")
        ShiftNote("Beslenme saatleri son gecelerin kayıtlarından tahmin edilir. Siz değiştirmedikçe aynı bölüşüm kuralı kalır.")
        PrimaryAction("Anladım", onClick = onDismiss)
    }
}

// ---------------------------------------------------------------------------
// Planı değiştir
// ---------------------------------------------------------------------------

@Composable
private fun PlanEditorPage(p: ShiftPlan, onBack: () -> Unit, modifier: Modifier, onSave: (NightRule) -> Unit) {
    val c = LocalBebekColors.current
    var rule by remember { mutableStateOf(p.night) }
    var pick by remember { mutableStateOf<String?>(null) }
    var custom by remember { mutableStateOf(p.night.custom.ifEmpty { NightRule(NightMode.HALF, p.night.start, p.night.end, 0).blocksFor(Repository.today()) }) }
    val effective = if (rule.mode == NightMode.CUSTOM) rule.copy(custom = merged(custom)) else rule
    val preview = effective.blocksFor(Repository.today())
    val problems = if (rule.mode == NightMode.CUSTOM) blockProblems(custom, rule.start, rule.end) else emptyList()
    val valid = rule.end - rule.start >= 120 && problems.isEmpty()
    DetailPage(
        "Planı değiştir", onBack, modifier, subtitle = "Her gece için",
        bottom = {
            Text(
                if (!valid) problems.firstOrNull() ?: "Gece en az 2 saat olmalı."
                else "Önizleme: " + listOf(0, 1).joinToString(" · ") { "${p.names.getOrElse(it) { "" }} ${rangesOf(preview, it).ifEmpty { "—" }}" },
                fontSize = 13.sp, lineHeight = 18.sp, color = if (valid) c.textMuted else c.error, modifier = Modifier.padding(bottom = 8.dp),
            )
            PrimaryAction("Planı kaydet", enabled = valid, top = 0.dp) { onSave(effective) }
        },
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            FieldLabel("1 · Bölüşüm", top = 16)
            listOf(
                Triple(NightMode.HALF, "Yarı yarıya", "Gece ikiye bölünür, herkes bir uzun blok uyur"),
                Triple(NightMode.ROTATE, "Sırayla", "2 / 3 / 4 saatlik bloklarla dönüşümlü"),
                Triple(NightMode.CUSTOM, "Ben ayarlayayım", "Blokları kendiniz çizin"),
            ).forEachIndexed { i, (m, t, s) ->
                val sel = rule.mode == m
                Column(
                    Modifier.padding(top = if (i == 0) 2.dp else 8.dp).fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (sel) c.actionContainer else c.surface)
                        .border(if (sel) 2.dp else 1.dp, if (sel) c.action else c.border, RoundedCornerShape(10.dp))
                        .clickable { rule = rule.copy(mode = m) }.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(t, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(s, fontSize = 13.sp, color = c.textMuted)
                }
                if (sel && m == NightMode.ROTATE) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4).forEach { h -> SelChip("$h saat", rule.rotateHours == h, Modifier.weight(1f)) { rule = rule.copy(rotateHours = h) } }
                }
                if (sel && m == NightMode.CUSTOM) BlockEditor(p, custom, rule.end) { custom = it }
            }
            FieldLabel("2 · Gece aralığı", top = 16)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("start" to "Başlangıç", "end" to "Bitiş").forEach { (k, label) ->
                    Row(
                        Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                            .border(1.dp, c.border, RoundedCornerShape(10.dp)).clickable { pick = k }.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(hmm(if (k == "start") rule.start else rule.end), fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.action)
                    }
                }
            }
            FieldLabel("3 · İlk nöbet", top = 16)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(p.names.getOrElse(0) { "" }, p.names.getOrElse(1) { "" }, "Her gece değişsin").forEachIndexed { i, t ->
                    SelChip(t, rule.first == i, Modifier.weight(1f)) { rule = rule.copy(first = i) }
                }
            }
            Row(Modifier.padding(top = 14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Emziren ebeveyni yalnızca beslenmede uyandır", fontSize = 16.sp, color = c.textStrong)
                    Text("Diğeri bebeği getirip götürür, bezini değiştirir", fontSize = 13.sp, color = c.textMuted)
                }
                DesignSwitch(rule.nurseOnlyForFeeds) { rule = rule.copy(nurseOnlyForFeeds = it) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    pick?.let { k ->
        NightTimeDialog(if (k == "start") rule.start else rule.end, onDismiss = { pick = null }) { m ->
            pick = null
            rule = if (k == "start") rule.copy(start = if (m >= 1440) m - 1440 else m) else rule.copy(end = if (m < rule.start) m + 1440 else m)
            if (rule.end <= rule.start) rule = rule.copy(end = rule.end + 1440)
        }
    }
}

/** Blok satırları: avatar (dokun → kişi değişir), başlangıç–bitiş. Uzun bas → sil. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BlockEditor(p: ShiftPlan, blocks: List<NightBlock>, nightEnd: Int, onChange: (List<NightBlock>) -> Unit) {
    val c = LocalBebekColors.current
    val pal = shiftPalette(p.names)
    var pick by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    Column {
        blocks.forEachIndexed { i, b ->
            Row(
                Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = { if (blocks.size > 1) onChange(blocks.filterIndexed { j, _ -> j != i }) })
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.clip(CircleShape).clickable { onChange(blocks.mapIndexed { j, x -> if (j == i) x.copy(who = 1 - x.who) else x }) }) {
                    Avatar(p.names.getOrElse(b.who) { "" }, pal.of(b.who), textColor = pal.on)
                }
                Text(p.names.getOrElse(b.who) { "" }, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                @Composable fun field(m: Int, isStart: Boolean) = Text(
                    hmm(m), fontSize = 15.sp, color = c.textStrong,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(8.dp))
                        .clickable { pick = i to isStart }.padding(horizontal = 10.dp, vertical = 8.dp),
                )
                field(b.start, true)
                Text("–", color = c.textMuted)
                field(b.end, false)
            }
            RowDivider()
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                    val last = blocks.maxByOrNull { it.end }
                    val s = last?.end ?: (nightEnd - 60)
                    val e = if (s + 60 <= nightEnd) maxOf(s + 60, minOf(nightEnd, s + 120)) else s + 60
                    onChange(blocks + NightBlock(s, e, 1 - (last?.who ?: 1)))
                }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(BtIcons.Ekle, null, tint = c.action, modifier = Modifier.size(16.dp))
                Text("Blok ekle", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.action)
            }
        }
    }
    pick?.let { (i, isStart) ->
        val b = blocks[i]
        NightTimeDialog(if (isStart) b.start else b.end, onDismiss = { pick = null }) { m ->
            pick = null
            onChange(blocks.mapIndexed { j, x -> if (j != i) x else if (isStart) x.copy(start = m) else x.copy(end = m) }.sortedBy { it.start })
        }
    }
}

// ---------------------------------------------------------------------------
// Yalnız bu gece
// ---------------------------------------------------------------------------

@Composable
private fun TonightSheet(p: ShiftPlan, date: LocalDate, initial: List<NightBlock>, onDismiss: () -> Unit, onSwap: () -> Unit, onSave: (List<NightBlock>) -> Unit) {
    val c = LocalBebekColors.current
    var blocks by remember { mutableStateOf(initial) }
    val problems = blockProblems(blocks, p.night.start, p.night.end)
    DesignSheet(if (date == nightDateFor(p.night, Repository.now())) "Bu geceyi düzenle" else "Bu geceyi düzenle · ${date.dayOfMonth}.${date.monthNumber}", onDismiss) {
        Text("Sadece bu gece değişir; plan aynı kalır.", fontSize = 14.sp, color = c.textMuted)
        BlockEditor(p, blocks, p.night.end) { blocks = it }
        Row(
            Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onSwap).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(BtIcons.Devir, null, tint = c.action, modifier = Modifier.size(16.dp))
            Text("Nöbet değiş", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.action)
        }
        if (problems.isEmpty()) ShiftNote("Bloklar en az 1 saat olmalı. Boşluk ya da çakışma kalırsa burada gösterilir. Bir bloğu silmek için üzerine uzun basın.")
        else ShiftNote(problems.joinToString("\n"), BtIcons.Uyari, c.warning)
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryAction("Vazgeç", onClick = onDismiss)
            PrimaryAction("Kaydet", enabled = problems.isEmpty(), modifier = Modifier.weight(1f), top = 0.dp) { onSave(blocks) }
        }
    }
}

// ---------------------------------------------------------------------------
// Nöbet değiş isteği
// ---------------------------------------------------------------------------

@Composable
private fun SwapComposeSheet(p: ShiftPlan, date: LocalDate, blocks: List<NightBlock>, me: Int, onDismiss: () -> Unit, onSend: (Int, String, List<NightBlock>) -> Unit) {
    val c = LocalBebekColors.current
    var from by remember { mutableStateOf(me.takeIf { it >= 0 }) }
    var note by remember { mutableStateOf("") }
    val proposed = merged(blocks.map { it.copy(who = 1 - it.who) })
    DesignSheet("Nöbet değiş isteği", onDismiss, subtitle = "Diğer ebeveynin telefonuna gider") {
        if (me < 0) {
            FieldLabel("İsteyen", top = 4)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 1).forEach { i -> SelChip(p.names.getOrElse(i) { "" }, from == i, Modifier.weight(1f)) { from = i } }
            }
        }
        FieldLabel("Not", top = 16)
        DesignInput(note, { note = it }, "Örn. Yarın erken toplantım var")
        FieldLabel("Önerilen yeni plan", top = 16)
        NightTimeline(p.night, proposed, p.names, 170.dp, modifier = Modifier.padding(top = 8.dp))
        PrimaryAction("İsteği gönder", enabled = from != null) { onSend(from!!, note.trim(), proposed) }
    }
}

@Composable
private fun SwapRequestSheet(p: ShiftPlan, s: List<String>, onDismiss: () -> Unit, onAnswer: (Boolean) -> Unit) {
    val c = LocalBebekColors.current
    val pal = shiftPalette(p.names)
    val from = s[1].toIntOrNull() ?: 0
    val date = runCatching { LocalDate.parse(s[0]) }.getOrNull() ?: Repository.today()
    val proposed = decodeBlocks(s[4])
    val original = merged(proposed.map { it.copy(who = 1 - it.who) })
    DesignSheet("Nöbet değiş isteği", onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(p.names.getOrElse(from) { "" }, pal.of(from), textColor = pal.on)
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(p.names.getOrElse(from) { "" }) }
                    append(" ${rangesOf(original, from)} nöbetini sizinle değişmek istiyor")
                    if (date != nightDateFor(p.night, Repository.now())) append(" (${date.dayOfMonth}.${date.monthNumber} gecesi)")
                    append(".")
                },
                fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong, modifier = Modifier.weight(1f),
            )
        }
        if (s[3].isNotBlank()) {
            FieldLabel("Not", top = 16)
            Text(s[3], fontSize = 15.sp, color = c.textStrong, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle).padding(horizontal = 14.dp, vertical = 12.dp))
        }
        FieldLabel("Önerilen yeni plan", top = 16)
        NightTimeline(p.night, proposed, p.names, 170.dp, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryAction("Reddet") { onAnswer(false) }
            PrimaryAction("Kabul et", modifier = Modifier.weight(1f), top = 0.dp) { onAnswer(true) }
        }
    }
}
