package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.berkeozkul.babylog.ui.motion.TabularNums
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.Event
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus

// ---------------------------------------------------------------------------- veri

private val WD_SHORT = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
private val WD_LONG = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
internal val MONTHS = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")

internal fun monthTitle(d: LocalDate) = "${MONTHS[d.monthNumber - 1]} ${d.year}"
internal fun dayTitle(d: LocalDate) = "${WD_LONG[d.dayOfWeek.ordinal]}, ${d.dayOfMonth} ${MONTHS[d.monthNumber - 1]}"
private fun shortDay(d: LocalDate) = "${WD_SHORT[d.dayOfWeek.ordinal]} ${d.dayOfMonth}"
private fun hmShort(min: Int) = "${min / 60}s ${(min % 60).toString().padStart(2, '0')}d"
private fun hhmm(at: String) = at.substringAfter('T').take(5)

private val HEALTH = setOf("TEMP", "MED", "SYMPTOM", "VACCINE")
private val FEEDS = setOf("NURSE", "FEED", "FOOD")

internal data class DaySum(val sleepMin: Int, val feeds: Int, val diapers: Int, val health: Int, val count: Int)

internal fun summarize(ev: List<Event>) = DaySum(
    ev.filter { it.type == "SLEEP" }.sumOf { parseMinutes(it.detail) },
    ev.count { it.type in FEEDS }, ev.count { it.type == "DIAPER" }, ev.count { it.type in HEALTH }, ev.size,
)

internal fun ageText(birth: LocalDate?, d: LocalDate): String? {
    birth ?: return null
    var m = (d.year - birth.year) * 12 + (d.monthNumber - birth.monthNumber)
    if (d.dayOfMonth < birth.dayOfMonth) m--
    if (m < 0) return null
    val days = d.toEpochDays() - birth.plus(DatePeriod(months = m)).toEpochDays()
    return if (m == 0) "$days gün" else "$m ay $days gün"
}

/** Kategoriler: filtre sayfası ve listeler için. */
internal val HISTORY_FILTERS = linkedMapOf(
    "Uyku" to setOf("SLEEP", "WAKE"),
    "Beslenme" to setOf("NURSE", "FEED", "FOOD", "PUMP"),
    "Bez" to setOf("DIAPER"),
    "Sağlık" to HEALTH,
    "Büyüme" to setOf("GROWTH"),
    "Notlar" to setOf("NOTE"),
)

internal const val EVERYONE = "Herkes"
internal const val ME = "Ben"

internal fun Event.inFilter(sel: Set<String>, who: String = EVERYONE, me: String? = null): Boolean {
    val whoOk = when (who) {
        EVERYONE -> true
        ME -> author == null || author == me
        else -> author == who
    }
    if (!whoOk) return false
    if (sel.size == HISTORY_FILTERS.size) return true
    val cat = HISTORY_FILTERS.entries.firstOrNull { type in it.value }?.key ?: return "Notlar" in sel
    return cat in sel
}

/** Büyüme ölçümlerini akışta gösterilecek kayda çevirir. */
internal fun growthAsEvents(growth: List<com.berkeozkul.babylog.db.Growth>, day: LocalDate): List<Event> =
    growth.filter { it.date.take(10) == day.toString() }.map { g ->
        fun f(v: Double, d: Int) = ((kotlin.math.round(v * if (d == 2) 100 else 10)).toLong()).let { if (d == 2) "${it / 100},${(it % 100).toString().padStart(2, '0')}" else "${it / 10},${it % 10}" }
        val parts = listOfNotNull(g.weightKg?.let { "${f(it, 2)} kg" }, g.heightCm?.let { "${f(it, 1)} cm" })
        val at = if (g.date.length > 10) g.date.take(16) else "${g.date.take(10)}T12:00"
        Event(-g.id, g.babyId, "GROWTH", at, parts.joinToString(" · "), null)
    }

@Composable
internal fun myAuthorName(repo: Repository): String? {
    val n by produceState<String?>(null) { value = repo.getSetting("sync_display_name")?.trim()?.ifEmpty { null } }
    return n
}

@Composable
private fun rangeEvents(repo: Repository, from: LocalDate, to: LocalDate, key: Any? = null): List<Event> {
    val ev by produceState(emptyList<Event>(), from, to, key) {
        value = repo.eventsSince("${from}T00:00").filter { it.at <= "${to}T23:59:59" }
    }
    return ev
}

// ---------------------------------------------------------------------------- Bugün: hafta şeridi

@Composable
internal fun WeekStrip(repo: Repository, today: LocalDate, selected: LocalDate, refresh: Any?, onPick: (LocalDate) -> Unit, onCalendar: () -> Unit) {
    val c = LocalBebekColors.current
    val days = (6 downTo 0).map { today.minus(it, DateTimeUnit.DAY) }
    val ev = rangeEvents(repo, days.first(), today, refresh)
    val byDay = ev.groupBy { it.at.take(10) }
    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(monthTitle(selected), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
            Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onCalendar).padding(6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(LineIcons.Calendar, null, tint = c.action, modifier = Modifier.size(16.dp))
                Text("Takvim", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            days.forEach { d ->
                val s = summarize(byDay[d.toString()].orEmpty())
                val sel = d == selected
                Column(
                    Modifier.weight(1f).heightIn(min = 76.dp).clip(RoundedCornerShape(10.dp))
                        .then(if (sel) Modifier.background(c.actionContainer).border(2.dp, c.action, RoundedCornerShape(10.dp)) else Modifier)
                        .clickable { onPick(d) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                ) {
                    Text(WD_SHORT[d.dayOfWeek.ordinal], fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.textMuted)
                    Text("${d.dayOfMonth}", fontSize = 18.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = c.textStrong)
                    Box(Modifier.width(24.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.surfaceSubtle)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth((s.sleepMin / (16f * 60)).coerceIn(0f, 1f)).background(c.sleep))
                    }
                    Box(Modifier.size(4.dp).clip(CircleShape).background(if (d == today) c.action else Color.Transparent))
                }
            }
        }
    }
}

/** Bugün ekranında geçmiş gün seçildiğinde çıkan "… görüntüleniyor · Bugüne dön" bandı. */
@Composable
internal fun ViewingBanner(day: LocalDate, onToday: () -> Unit) {
    val c = LocalBebekColors.current
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${WD_LONG[day.dayOfWeek.ordinal]} ${day.dayOfMonth} ${MONTHS[day.monthNumber - 1]} görüntüleniyor", fontSize = 14.sp, color = c.textStrong, modifier = Modifier.weight(1f))
        Text("Bugüne dön", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onToday).padding(horizontal = 10.dp, vertical = 12.dp))
    }
}

// ---------------------------------------------------------------------------- ortak parçalar

@Composable
internal fun SummaryRow(s: DaySum) {
    val c = LocalBebekColors.current
    Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().height(1.dp).background(c.border))
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(IntrinsicSize.Min)) {
        listOf(
            Triple("UYKU", hmShort(s.sleepMin), c.sleep to LineIcons.Sleep),
            Triple("BESLENME", "${s.feeds} kez", c.nurse to LineIcons.Nurse),
            Triple("BEZ", "${s.diapers}", c.diaper to LineIcons.Diaper),
        ).forEachIndexed { i, (label, value, ci) ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(c.border))
            Column(Modifier.weight(1f).background(c.background).padding(start = if (i == 0) 0.dp else 8.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(ci.second, null, tint = ci.first, modifier = Modifier.size(14.dp))
                    Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ci.first)
                }
                Text(value, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
    Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(1.dp).background(c.border))
}

@Composable
internal fun FlowHeader(title: String, filtered: Boolean, onFilter: () -> Unit) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
        Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onFilter).padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(BebekIcons.line("M4 6 h16M7 12 h10M10 18 h4"), null, tint = c.action, modifier = Modifier.size(16.dp))
            Text(if (filtered) "Filtre açık" else "Filtrele", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action)
        }
    }
}

private fun sleepLine(e: Event, label: Boolean): Pair<String, String> {
    val start = runCatching { LocalDateTime.parse(e.at) }.getOrNull()
    val min = parseMinutes(e.detail)
    val h = start?.hour ?: 12
    val title = if (!label) "Uyku" else if (h >= 19 || h < 6) "Gece uykusu" else if (min in 1..44) "Kısa uyku" else "Gündüz uykusu"
    if (e.detail == null || start == null || min == 0) return title to (e.detail ?: "Sürüyor")
    val end = (start.hour * 60 + start.minute + min) % (24 * 60)
    val endS = "${(end / 60).toString().padStart(2, '0')}:${(end % 60).toString().padStart(2, '0')}"
    return title to "${hhmm(e.at)} – $endS · ${if (min >= 60) "${min / 60} sa ${min % 60} dk" else "$min dk"}"
}

@Composable
internal fun FlowList(events: List<Event>, now: LocalDateTime? = null, showAuthor: Boolean = false, onClick: ((Event) -> Unit)? = null) {
    val c = LocalBebekColors.current
    val lineColor = c.border
    Box {
        Column(Modifier.drawBehind { drawLine(lineColor, Offset(87.dp.toPx(), 0f), Offset(87.dp.toPx(), size.height), 1.dp.toPx()) }) {
            events.sortedByDescending { it.at }.forEach { e ->
                val st = eventStyle(e.type)
                var (title, sub) = when (e.type) {
                    "SLEEP" -> sleepLine(e, true)
                    "GROWTH" -> "Büyüme ölçümü" to e.detail.orEmpty()
                    else -> st.label to (e.detail?.takeIf { it.isNotBlank() } ?: "")
                }
                if (e.type == "SLEEP" && e.detail == null && now != null) {
                    val st0 = runCatching { LocalDateTime.parse(e.at) }.getOrNull()
                    if (st0 != null) {
                        val m = ((now.hour * 60 + now.minute) - (st0.hour * 60 + st0.minute) + 1440) % 1440
                        title = "Uyku"; sub = "Sürüyor · ${if (m >= 60) "${m / 60} sa ${m % 60} dk" else "$m dk"}"
                    }
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).let { m -> onClick?.let { m.clickable { it(e) } } ?: m }.padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(hhmm(e.at), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.width(40.dp).padding(top = 6.dp))
                    Box(Modifier.size(32.dp).clip(CircleShape).background(c.background).border(1.dp, c.border, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(if (e.type == "GROWTH") BebekIcons.line(BebekIcons.Growth) else st.icon, null, tint = c.textStrong, modifier = Modifier.size(16.dp))
                    }
                    Column(Modifier.weight(1f).padding(top = 4.dp)) {
                        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.textStrong)
                        if (sub.isNotEmpty()) Text(sub, fontSize = 14.sp, color = c.textMuted)
                    }
                    if (showAuthor && e.author != null) MemberAvatar(e.author, 28, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------- Geçmiş: aylık takvim

@Composable
internal fun HistoryPage(repo: Repository, baby: Baby, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val today = Repository.today()
    var mode by remember { mutableStateOf("Ay") }
    var month by remember { mutableStateOf(LocalDate(today.year, today.monthNumber, 1)) }
    var dayCur by remember { mutableStateOf(today) }
    var openDay by remember { mutableStateOf<LocalDate?>(null) }
    var sheetDay by remember { mutableStateOf<LocalDate?>(null) }
    var weekStart by remember { mutableStateOf(today.minus(today.dayOfWeek.ordinal, DateTimeUnit.DAY)) }
    var metric by remember { mutableStateOf("Uyku") }
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()

    var avgCat by remember { mutableStateOf<String?>(null) }
    val backMod = com.berkeozkul.babylog.ui.motion.rememberBackEnter(openDay != null || avgCat != null, rootIsDetailPage = true)
    openDay?.let { d ->
        com.berkeozkul.babylog.ui.motion.PageEnter { DayDetailPage(repo, baby, d, onBack = { openDay = null }, onDay = { openDay = it }, modifier = modifier) }
        return
    }

    val gridStart = month.minus(month.dayOfWeek.ordinal, DateTimeUnit.DAY)
    val nextMonth = month.plus(DatePeriod(months = 1))
    val monthEnd = nextMonth.minus(1, DateTimeUnit.DAY)
    val gridEnd = monthEnd.let { it.plus(6 - it.dayOfWeek.ordinal, DateTimeUnit.DAY) }
    val weekEnd = weekStart.plus(6, DateTimeUnit.DAY)
    val from = when (mode) { "Hafta" -> weekStart.minus(7, DateTimeUnit.DAY); "Gün" -> dayCur; else -> gridStart }
    val to = when (mode) { "Hafta" -> weekEnd; "Gün" -> dayCur; else -> gridEnd }
    val ev = rangeEvents(repo, from, to)
    val byDay = ev.groupBy { it.at.take(10) }
    val (avgIn, avgOut) = if (mode == "Hafta") avgDays(byDay, weekStart, weekEnd, today, birth) else avgDays(byDay, month, monthEnd, today, birth)
    avgCat?.let { cat ->
        com.berkeozkul.babylog.ui.motion.PageEnter { AverageDetailPage(cat, avgIn, byDay, onBack = { avgCat = null }, onDay = { openDay = it }, modifier = modifier) }
        return
    }

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var stripList by remember { mutableStateOf(false) }
    var editEvent by remember { mutableStateOf<Event?>(null) }
    DetailPage("Geçmiş", onBack, modifier.then(backMod), action = "Bugün", actionPill = true, divider = false, onAction = {
        dayCur = today; month = LocalDate(today.year, today.monthNumber, 1); weekStart = today.minus(today.dayOfWeek.ordinal, DateTimeUnit.DAY)
    }) {
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(4.dp)) {
            listOf("Gün", "Hafta", "Ay").forEach { m ->
                val sel = m == mode
                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(9.dp)).background(if (sel) c.surface else Color.Transparent).clickable { mode = m }, contentAlignment = Alignment.Center) {
                    Text(m, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (sel) c.textStrong else c.textMuted)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            val (title, canNext) = when (mode) {
                "Ay" -> monthTitle(month) to (nextMonth <= today)
                "Hafta" -> (if (weekStart.monthNumber == weekEnd.monthNumber) "${weekStart.dayOfMonth}–${weekEnd.dayOfMonth} ${MONTHS[weekEnd.monthNumber - 1]}"
                    else "${weekStart.dayOfMonth} ${MONTHS[weekStart.monthNumber - 1]} – ${weekEnd.dayOfMonth} ${MONTHS[weekEnd.monthNumber - 1]}") to (weekStart.plus(7, DateTimeUnit.DAY) <= today)
                else -> dayTitle(dayCur) to (dayCur < today)
            }
            NavArrow(back = true) {
                when (mode) { "Ay" -> month = month.minus(DatePeriod(months = 1)); "Hafta" -> weekStart = weekStart.minus(7, DateTimeUnit.DAY); else -> dayCur = dayCur.minus(1, DateTimeUnit.DAY) }
            }
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            NavArrow(back = false, enabled = canNext) {
                when (mode) { "Ay" -> month = nextMonth; "Hafta" -> weekStart = weekStart.plus(7, DateTimeUnit.DAY); else -> dayCur = dayCur.plus(1, DateTimeUnit.DAY) }
            }
        }
        when (mode) {
            "Ay" -> {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        WD_SHORT.forEach { Text(it, fontSize = 12.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
                    }
                    var d = gridStart
                    while (d <= gridEnd) {
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(7) {
                                val cell = d
                                val s = summarize(byDay[cell.toString()].orEmpty())
                                val inMonth = cell.monthNumber == month.monthNumber
                                val future = cell > today
                                val sel = cell == today
                                val shade = if (s.count == 0 || future) 0f else 0.12f + 0.45f * (s.sleepMin / (16f * 60)).coerceIn(0f, 1f)
                                Box(
                                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp))
                                        .background(cs.primary.copy(alpha = shade))
                                        .then(if (sel) Modifier.border(2.dp, cs.primary, RoundedCornerShape(10.dp)) else Modifier)
                                        .alpha(if (inMonth && !future) 1f else .45f)
                                        .clickable(enabled = !future) { sheetDay = cell },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("${cell.dayOfMonth}", fontSize = 15.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, style = TabularNums,
                                        color = if (shade > .4f) cs.onPrimary else if (inMonth && !future) c.textStrong else c.textMuted)
                                    if (s.health > 0) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).size(6.dp).clip(CircleShape).background(c.warning))
                                }
                                d = d.plus(1, DateTimeUnit.DAY)
                            }
                        }
                    }
                }
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.width(28.dp).height(10.dp).clip(RoundedCornerShape(3.dp)).background(Brush.horizontalGradient(listOf(cs.primary.copy(alpha = .12f), cs.primary.copy(alpha = .57f)))))
                        Text("Daha koyu = daha çok uyku", fontSize = 12.sp, color = c.textMuted)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(c.warning))
                        Text("Sağlık kaydı", fontSize = 12.sp, color = c.textMuted)
                    }
                }
                AverageCard(avgIn, avgOut, byDay, today in month..monthEnd) { avgCat = it }
            }
            "Hafta" -> {
                WeekChart(metric, weekStart, today, byDay) { metric = it }
                WeekCompare(metric, weekStart, today, birth, byDay)
                AverageCard(avgIn, avgOut, byDay, today in weekStart..weekEnd) { avgCat = it }
            }
            else -> {
                val dev = byDay[dayCur.toString()].orEmpty()
                val now = Repository.now()
                val isToday = dayCur == today
                val nowMin = if (isToday) now.hour * 60 + now.minute else null
                val s = summarize(dev)
                val diapers = dev.filter { it.type == "DIAPER" }
                val lastFeed = dev.filter { it.type in FEEDS }.maxByOrNull { it.at }
                HomeStats(
                    sleep = if (s.sleepMin > 0) formatMinutes(s.sleepMin) else null, sleepMeta = if (isToday) "son 24 sa" else "o gün",
                    feeds = s.feeds,
                    feedMeta = lastFeed?.let { e -> if (isToday) runCatching { LocalDateTime.parse(e.at) }.getOrNull()?.let { (daySecondsBetween(it, now) / 60).toInt().let { m -> "son: ${if (m < 60) "$m dk" else "${m / 60} sa"} önce" } } else "son: ${hhmm(e.at)}" },
                    diapers = s.diapers,
                    diaperMeta = if (diapers.isEmpty()) null else "${diapers.count { isPee(it.detail) }} ıslak · ${diapers.count { isPoop(it.detail) }} kirli",
                )
                DayStripHeader(stripList) { stripList = !stripList }
                if (stripList) FlowList(dev.sortedByDescending { it.at }, now) { editEvent = it }
                else DayStripCard(stripData(dev, nowMin), nowMin, Modifier.padding(horizontal = 20.dp))
                RecentLogSection(
                    dev, now, s.sleepMin, feeds = s.feeds, diapers = s.diapers,
                    onHistory = { openDay = dayCur },
                    onEdit = { editEvent = it },
                    onDelete = { e -> scope.launch { repo.deleteEvent(e.id) } },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    editEvent?.let { e -> openDay = runCatching { LocalDate.parse(e.at.take(10)) }.getOrNull(); editEvent = null }

    sheetDay?.let { d ->
        val dev = byDay[d.toString()].orEmpty()
        val s = summarize(dev)
        DesignSheet(dayTitle(d), onDismiss = { sheetDay = null }, subtitle = ageText(birth, d)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Uyku" to (if (s.sleepMin > 0) "${s.sleepMin / 60} sa ${(s.sleepMin % 60).toString().padStart(2, '0')}" else "—"),
                    "Beslenme" to "${s.feeds} kez",
                    "Bez" to "${s.diapers}",
                ).forEach { (l, v) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(10.dp)) {
                        Text(l, fontSize = 12.sp, color = c.textMuted)
                        Text(v, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = TabularNums)
                    }
                }
            }
            val health = dev.filter { it.type in HEALTH }
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                health.sortedBy { it.at }.forEach { e ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, c.warning, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(eventStyle(e.type).icon, null, tint = c.warning, modifier = Modifier.size(18.dp))
                        Text("${hhmm(e.at)} · " + listOfNotNull(healthLabel(e.type), e.detail).joinToString(" · "), fontSize = 14.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                        Text("Sağlık", fontSize = 12.sp, color = c.textMuted)
                    }
                }
            }
            PrimaryAction("Günü aç", top = 16.dp) { dayCur = d; mode = "Gün"; sheetDay = null }
        }
    }
}

private fun healthLabel(t: String) = when (t) { "TEMP" -> "Ateş"; "MED" -> "İlaç"; "SYMPTOM" -> "Belirti"; "VACCINE" -> "Aşı"; else -> null }

private val WEEK_METRICS = listOf("Uyku", "Beslenme", "Bez", "Anne uykusu")

/** Bir gün için seçili ölçüt: (gece, gündüz). Uyku/anne uykusu dakika, diğerleri adet. */
private fun metricOf(metric: String, l: List<Event>): Pair<Int, Int> {
    fun split(f: (Event) -> Boolean, v: (Event) -> Int) = l.filter(f).partition { isNight(it.at) }.let { (n, d) -> n.sumOf(v) to d.sumOf(v) }
    return when (metric) {
        "Uyku" -> split({ it.type == "SLEEP" }) { parseMinutes(it.detail) }
        "Beslenme" -> split({ it.type in FEEDS }) { 1 }
        "Bez" -> split({ it.type == "DIAPER" }) { 1 }
        else -> split({ it.type == "MOMSLEEP" }) { momSleepMinutes(it.detail) }
    }
}

private fun metricText(metric: String, v: Double) = if (metric == "Uyku" || metric == "Anne uykusu") hmShort(v.toInt()) else one(v)

@Composable
private fun WeekChart(metric: String, weekStart: LocalDate, today: LocalDate, byDay: Map<String, List<Event>>, onMetric: (String) -> Unit) {
    val c = LocalBebekColors.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WEEK_METRICS.forEach { m ->
            val sel = m == metric
            Box(Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (sel) cs.primaryContainer else c.surface)
                .border(1.dp, if (sel) cs.primary else c.border, RoundedCornerShape(18.dp)).clickable { onMetric(m) }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text(m, fontSize = 14.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, color = if (sel) cs.onPrimaryContainer else c.textStrong)
            }
        }
    }
    val time = metric == "Uyku" || metric == "Anne uykusu"
    val days = (0..6).map { weekStart.plus(it, DateTimeUnit.DAY) }
    val vals = days.map { if (it > today) 0 to 0 else metricOf(metric, byDay[it.toString()].orEmpty()) }
    val maxV = vals.maxOf { it.first + it.second }.coerceAtLeast(1)
    val night = cs.primary; val dayCol = cs.primaryContainer
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(14.dp)) {
        Text("$metric · ${if (time) "saat" else "kez"}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).height(190.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            vals.forEachIndexed { i, (n, d) ->
                val day = days[i]
                val tot = n + d
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (tot > 0) Text(if (time) "${(tot + 30) / 60}" else "$tot", fontSize = 11.sp, color = c.textMuted, style = TabularNums)
                    if (tot > 0) Column(Modifier.width(24.dp).height((142f * tot / maxV).dp.coerceAtLeast(4.dp)).clip(RoundedCornerShape(6.dp)).alpha(if (day == today) .55f else 1f)) {
                        if (d > 0) Box(Modifier.fillMaxWidth().weight(d.toFloat()).background(dayCol))
                        if (n > 0) Box(Modifier.fillMaxWidth().weight(n.toFloat()).background(night))
                    }
                    Text(WD_SHORT[day.dayOfWeek.ordinal], fontSize = 12.sp, color = if (day == today) c.textStrong else c.textMuted, fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(night to "Gece", dayCol to "Gündüz").forEach { (col, l) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(col)); Text(l, fontSize = 12.sp, color = c.textMuted)
                }
            }
            if (today in days) Text("${WD_SHORT[today.dayOfWeek.ordinal]}: devam ediyor", fontSize = 12.sp, color = c.textMuted)
        }
    }
}

@Composable
private fun WeekCompare(metric: String, weekStart: LocalDate, today: LocalDate, birth: LocalDate?, byDay: Map<String, List<Event>>) {
    val c = LocalBebekColors.current
    fun avg(from: LocalDate, f: (List<Event>) -> Int): Double? {
        val (ok, _) = avgDays(byDay, from, from.plus(6, DateTimeUnit.DAY), today, birth)
        if (ok.isEmpty()) return null
        return ok.sumOf { f(byDay[it.toString()].orEmpty()) }.toDouble() / ok.size
    }
    val time = metric == "Uyku" || metric == "Anne uykusu"
    // Uykuda tasarım gibi gece uykusunu karşılaştır; diğerlerinde günlük toplamı.
    val f: (List<Event>) -> Int = { l -> metricOf(metric, l).let { if (metric == "Uyku") it.first else it.first + it.second } }
    val label = when (metric) { "Uyku" -> "Gece uykusu"; "Anne uykusu" -> "Anne uykusu"; "Beslenme" -> "Günlük beslenme"; else -> "Günlük bez" }
    val cur = avg(weekStart, f); val prev = avg(weekStart.minus(7, DateTimeUnit.DAY), f)
    val text = androidx.compose.ui.text.buildAnnotatedString {
        when {
            cur == null -> append("Bu hafta karşılaştırma için yeterli kaydı olan tamamlanmış gün yok.")
            prev == null -> append("Geçen hafta karşılaştırma için yeterli kayıt yok.")
            else -> {
                val diff = cur - prev
                append("$label geçen haftaya göre ")
                with(this) { pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
                    val amt = if (time) hm(kotlin.math.abs(diff).toInt()) else one(kotlin.math.abs(diff))
                    append(if (kotlin.math.abs(diff) < (if (time) 5.0 else 0.05)) "aynı kaldı" else "$amt ${if (diff > 0) "arttı" else "azaldı"}")
                    pop()
                }
                append(".")
            }
        }
    }
    Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = c.textStrong, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surfaceSubtle).padding(horizontal = 14.dp, vertical = 12.dp))
}

private fun hm(min: Int) = if (min >= 60) "${min / 60} sa ${min % 60} dk" else "$min dk"

@Composable
private fun Dot(color: Color) = Box(Modifier.size(4.dp).clip(CircleShape).background(color))

@Composable
private fun NavArrow(back: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(if (back) LineIcons.ChevronLeft else LineIcons.ChevronRight, null, tint = if (enabled) c.textStrong else c.textMuted.copy(alpha = .4f), modifier = Modifier.size(20.dp))
    }
}

private fun hmLong(min: Int) = "${min / 60} sa ${(min % 60).toString().padStart(2, '0')} dk"
private fun one(v: Double) = ((kotlin.math.round(v * 10)).toLong()).let { "${it / 10},${it % 10}" }
private fun isNight(at: String) = at.drop(11).take(2).toIntOrNull()?.let { it >= 19 || it < 7 } ?: false
private fun ml(detail: String?) = detail?.let { Regex("""(\d+)\s*ml""").find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: 0
private fun isPee(d: String?) = d != null && listOf("Islak", "Çiş", "Karışık").any { d.contains(it, true) }
private fun isPoop(d: String?) = d != null && listOf("Kaka", "Kirli", "Karışık").any { d.contains(it, true) }
private fun rangeLabel(days: List<LocalDate>): String {
    val a = days.first(); val b = days.last()
    return if (a.monthNumber == b.monthNumber) "${a.dayOfMonth}–${b.dayOfMonth} ${MONTHS[b.monthNumber - 1].take(3)}"
    else "${a.dayOfMonth} ${MONTHS[a.monthNumber - 1].take(3)} – ${b.dayOfMonth} ${MONTHS[b.monthNumber - 1].take(3)}"
}

/** Ortalamaya giren günler: tamamlanmış (bugünden önce) ve yeterli kaydı olan (≥3 kayıt, uyku ve beslenme içeren) günler; ikinci liste dışarıda kalan eksik günler. */
private fun avgDays(byDay: Map<String, List<Event>>, from: LocalDate, to: LocalDate, today: LocalDate, birth: LocalDate? = null): Pair<List<LocalDate>, List<LocalDate>> {
    val ok = mutableListOf<LocalDate>(); val miss = mutableListOf<LocalDate>()
    var d = if (birth != null && birth > from) birth else from
    while (d <= to && d < today) {
        val l = byDay[d.toString()].orEmpty()
        if (l.size >= 3 && l.any { it.type == "SLEEP" } && l.any { it.type in FEEDS }) ok += d else miss += d
        d = d.plus(1, DateTimeUnit.DAY)
    }
    return ok to miss
}

@Composable
private fun AverageCard(days: List<LocalDate>, missing: List<LocalDate>, byDay: Map<String, List<Event>>, includesToday: Boolean, onOpen: (String) -> Unit) {
    val c = LocalBebekColors.current
    if (days.isEmpty()) {
        if (missing.isNotEmpty()) Text("Ortalama için yeterli kaydı olan tamamlanmış gün yok (${missing.size} gün eksik).", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp))
        return
    }
    val n = days.size.toDouble()
    val ev = days.flatMap { byDay[it.toString()].orEmpty() }
    val sleeps = ev.filter { it.type == "SLEEP" }
    val sleepTot = sleeps.sumOf { parseMinutes(it.detail) }
    val night = sleeps.filter { isNight(it.at) }.sumOf { parseMinutes(it.detail) }
    val feeds = ev.filter { it.type in FEEDS }.sortedBy { it.at }
    val gaps = days.flatMap { d -> byDay[d.toString()].orEmpty().filter { it.type in FEEDS }.mapNotNull { runCatching { LocalDateTime.parse(it.at) }.getOrNull() }.sorted()
        .zipWithNext { x, y -> (y.hour * 60 + y.minute) - (x.hour * 60 + x.minute) } }.filter { it > 0 }
    val diapers = ev.filter { it.type == "DIAPER" }
    @Composable
    fun Line(icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, label: String, value: String, suffix: String?, cat: String) {
        Row(Modifier.fillMaxWidth().drawBehind { drawLine(c.border, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }.clickable { onOpen(cat) }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
            Text(label, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.padding(start = 8.dp).weight(1f))
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = TabularNums)
            if (suffix != null) Text(" · $suffix", fontSize = 12.sp, color = c.textMuted)
        }
    }
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Günlük ortalama", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
            Text("${rangeLabel(days)} · ${days.size} tam gün", fontSize = 12.sp, color = c.textMuted)
        }
        Line(LineIcons.Moon, c.sleep, "Uyku", hmLong((sleepTot / n).toInt()), "gece ${(night / n).toInt() / 60} sa ${((night / n).toInt() % 60).toString().padStart(2, '0')}", "Uyku")
        Line(LineIcons.Nurse, c.nurse, "Beslenme", "${one(feeds.size / n)} kez", gaps.takeIf { it.isNotEmpty() }?.let { g -> g.average().toInt().let { "${it / 60} sa ${(it % 60).toString().padStart(2, '0')} dk ara" } }, "Beslenme")
        Line(LineIcons.Diaper, c.diaper, "Bez", one(diapers.size / n), "${one(diapers.count { isPee(it.detail) } / n).removeSuffix(",0")} ıslak", "Bez")
        if (includesToday) Text("Bugün henüz bitmediği için ortalamaya katılmadı.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
        if (missing.isNotEmpty()) Text("Kaydı eksik ${missing.size} gün dışarıda: " + missing.joinToString(", ") { "${it.dayOfMonth} ${MONTHS[it.monthNumber - 1].take(3)}" } + ".", fontSize = 12.sp, lineHeight = 16.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Ortalamaya dokununca: kategori için günlük çubuk grafik ve tablo. */
@Composable
private fun AverageDetailPage(cat: String, days: List<LocalDate>, byDay: Map<String, List<Event>>, onBack: () -> Unit, onDay: (LocalDate) -> Unit, modifier: Modifier) {
    val c = LocalBebekColors.current
    val subs = when (cat) { "Uyku" -> listOf("Hepsi", "Gece", "Gündüz"); "Beslenme" -> listOf("Hepsi", "Emzirme", "Formül", "Ek gıda"); else -> listOf("Hepsi", "Çiş", "Kaka") }
    var sub by remember(cat) { mutableStateOf("Hepsi") }
    val color = when (cat) { "Uyku" -> c.sleep; "Beslenme" -> c.nurse; else -> c.diaper }
    fun pick(e: Event): Boolean = when (cat) {
        "Uyku" -> e.type == "SLEEP" && when (sub) { "Gece" -> isNight(e.at); "Gündüz" -> !isNight(e.at); else -> true }
        "Beslenme" -> when (sub) { "Emzirme" -> e.type == "NURSE"; "Formül" -> e.type == "FEED"; "Ek gıda" -> e.type == "FOOD"; else -> e.type in FEEDS }
        else -> e.type == "DIAPER" && when (sub) { "Çiş" -> isPee(e.detail); "Kaka" -> isPoop(e.detail); else -> true }
    }
    val vals = days.map { d -> byDay[d.toString()].orEmpty().filter(::pick).let { l -> if (cat == "Uyku") l.sumOf { parseMinutes(it.detail) } else l.size } }
    val total = vals.sum()
    val avg = if (days.isEmpty()) 0.0 else total.toDouble() / days.size
    DetailPage("$cat · günlük", onBack, modifier, subtitle = if (days.isEmpty()) null else rangeLabel(days)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                subs.forEach { o ->
                    val sel = o == sub
                    Box(
                        Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (sel) c.actionContainer else c.surface)
                            .border(if (sel) 2.dp else 1.dp, if (sel) c.action else c.border, RoundedCornerShape(10.dp))
                            .clickable { sub = o },
                        contentAlignment = Alignment.Center,
                    ) { Text(o, fontSize = 14.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, color = c.textStrong, maxLines = 1) }
                }
            }
            Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.Bottom) {
                Text(if (cat == "Uyku") hmLong(avg.toInt()) else one(avg), fontSize = 32.sp, fontWeight = FontWeight.Bold, color = c.textStrong)
                Spacer(Modifier.width(8.dp))
                Text(
                    when (cat) { "Uyku" -> "gün ortalaması · toplam ${hmLong(total)}"; "Beslenme" -> "kez/gün ortalama · toplam $total beslenme"; else -> "değişim/gün · toplam $total" },
                    fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            val maxV = (vals.maxOrNull() ?: 0).coerceAtLeast(1)
            Row(Modifier.fillMaxWidth().height(140.dp).padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                days.forEachIndexed { i, d ->
                    Column(Modifier.weight(1f).fillMaxHeight().clickable { onDay(d) }, verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (cat == "Uyku") "${vals[i] / 60}" else "${vals[i]}", fontSize = 11.sp, color = c.textMuted)
                        Box(Modifier.fillMaxWidth().fillMaxHeight((vals[i].toFloat() / maxV).coerceIn(0.02f, 0.85f)).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(color))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                days.forEach { Text("${it.dayOfMonth}", fontSize = 11.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
            }
        }
        val head = when (cat) { "Uyku" -> listOf("Gün", "Toplam", "Gece · Gündüz"); "Beslenme" -> listOf("Gün", "Toplam", "Emz · Form · Ek", "Formül"); else -> listOf("Gün", "Toplam", "Çiş · Kaka") }
        @Composable
        fun TRow(cells: List<String>, bold: Boolean, onClick: (() -> Unit)?) {
            Row(
                Modifier.fillMaxWidth().drawBehind { drawLine(c.border, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                    .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                cells.forEachIndexed { i, t ->
                    Text(t, fontSize = if (bold) 12.sp else 14.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (bold) c.textMuted else c.textStrong, textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
                        modifier = Modifier.weight(if (i == 0) 1.3f else 1f))
                }
            }
        }
        TRow(head, true, null)
        days.forEach { d ->
            val l = byDay[d.toString()].orEmpty()
            val label = "${d.dayOfMonth} ${MONTHS[d.monthNumber - 1].take(3)} ${WD_SHORT[d.dayOfWeek.ordinal]}"
            val cells = when (cat) {
                "Uyku" -> { val sl = l.filter { it.type == "SLEEP" }; val nt = sl.filter { isNight(it.at) }.sumOf { parseMinutes(it.detail) }; val dt = sl.filterNot { isNight(it.at) }.sumOf { parseMinutes(it.detail) }
                    listOf(label, hmShort(nt + dt), "${hmShort(nt)} · ${hmShort(dt)}") }
                "Beslenme" -> { val a = l.count { it.type == "NURSE" }; val b = l.count { it.type == "FEED" }; val f = l.count { it.type == "FOOD" }
                    listOf(label, "${a + b + f}", "$a · $b · $f", "${l.filter { it.type == "FEED" }.sumOf { ml(it.detail) }} ml") }
                else -> { val dd = l.filter { it.type == "DIAPER" }; listOf(label, "${dd.size}", "${dd.count { isPee(it.detail) }} · ${dd.count { isPoop(it.detail) }}") }
            }
            TRow(cells, false) { onDay(d) }
        }
        FootNote(when (cat) {
            "Beslenme" -> "Her emzirme ya da biberon ayrı bir beslenme sayılır. Aynı oturumda iki taraf tek beslenmedir. Bir güne dokununca o günün akışı açılır."
            "Uyku" -> "Gece uykusu 19:00–07:00 arasında başlayan uykulardır. Bir güne dokununca o günün akışı açılır."
            else -> "Çiş + kaka içeren bez iki sütunda da sayılır. Bir güne dokununca o günün akışı açılır."
        })
        Spacer(Modifier.height(12.dp))
    }
}

// ---------------------------------------------------------------------------- Geçmiş gün detayı

@Composable
internal fun DayDetailPage(repo: Repository, baby: Baby, day: LocalDate, onBack: () -> Unit, onDay: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val today = Repository.today()
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()
    var tick by remember { mutableStateOf(0) }
    val ev = rangeEvents(repo, day, day, tick)
    var filter by remember { mutableStateOf(HISTORY_FILTERS.keys.toSet()) }
    var who by remember { mutableStateOf(EVERYONE) }
    var showFilter by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    val growth by repo.growth().collectAsState(initial = emptyList())
    var editGrowth by remember { mutableStateOf<com.berkeozkul.babylog.db.Growth?>(null) }
    val me = myAuthorName(repo)
    val all = ev + growthAsEvents(growth, day)
    val shown = all.filter { it.inFilter(filter, who, me) }
    val scope = rememberCoroutineScope()

    DetailPage(dayTitle(day), onBack, modifier, subtitle = ageText(birth, day), bottom = if (all.isEmpty()) null else ({
        SecondaryAction("Bu güne kayıt ekle") { adding = true }
    })) {
        val prev = day.minus(1, DateTimeUnit.DAY); val next = day.plus(1, DateTimeUnit.DAY)
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp)) {
            DayNav("‹ ", shortDay(prev), "") { onDay(prev) }
            Spacer(Modifier.weight(1f))
            if (next <= today) DayNav("", shortDay(next), " ›") { onDay(next) }
        }
        if (all.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 90.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(LineIcons.Calendar, null, tint = c.textMuted, modifier = Modifier.size(28.dp))
                }
                Text("Bu gün için kayıt yok", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
                Text(
                    "Unutulan bir şey varsa sonradan ekleyebilirsiniz; saatini istediğiniz gibi ayarlayın.",
                    fontSize = 16.sp, lineHeight = 24.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
                )
                PrimaryAction("Kayıt ekle", top = 20.dp) { adding = true }
            }
        } else {
            SummaryRow(summarize(ev))
            DayBar(ev)
            FlowHeader("Günün akışı · ${shown.size} kayıt", filter.size != HISTORY_FILTERS.size || who != EVERYONE) { showFilter = true }
            FlowList(shown, showAuthor = all.any { it.author != null }) { e ->
                if (e.type == "GROWTH") editGrowth = growth.firstOrNull { it.id == -e.id }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    editGrowth?.let { r ->
        GrowthEditSheet(r, birth, onDismiss = { editGrowth = null },
            onSave = { d, h, w, hc, pl -> scope.launch { repo.updateGrowth(r.id, d, h, w, hc, pl); editGrowth = null } },
            onDelete = { scope.launch { repo.deleteGrowth(r.id); editGrowth = null } })
    }
    if (showFilter) HistoryFilterSheet(filter, who, all.mapNotNull { it.author }.distinct(), me, onDismiss = { showFilter = false }) { f, w -> filter = f; who = w; showFilter = false }
    if (adding) AddToDaySheet(day, onDismiss = { adding = false }) { type, time, detail ->
        com.berkeozkul.babylog.ui.EventClock.set(LocalDateTime(day, time))
        scope.launch { repo.addEvent(type, detail); tick++ }
        adding = false
    }
}

@Composable
private fun DayNav(pre: String, label: String, post: String, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Text("$pre$label$post", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
        modifier = Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 13.dp))
}

/** 24 saatlik şerit: uyku blokları ve beslenme noktaları. */
@Composable
private fun DayBar(ev: List<Event>) {
    val c = LocalBebekColors.current
    val sleep = c.sleep; val feed = c.nurse; val line = c.border
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
        Text("24 SAAT", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted)
        Canvas(Modifier.padding(top = 6.dp).fillMaxWidth().height(22.dp)) {
            val w = size.width
            fun x(min: Int) = w * min / (24f * 60)
            ev.filter { it.type == "SLEEP" }.forEach { e ->
                val t = runCatching { LocalDateTime.parse(e.at) }.getOrNull() ?: return@forEach
                val s = t.hour * 60 + t.minute
                val len = parseMinutes(e.detail).coerceAtLeast(10)
                val end = s + len
                drawRoundRect(sleep, Offset(x(s), 5.dp.toPx()), Size(x(minOf(end, 1440)) - x(s), 12.dp.toPx()), CornerRadius(3.dp.toPx()))
            }
            ev.filter { it.type in FEEDS }.forEach { e ->
                val t = runCatching { LocalDateTime.parse(e.at) }.getOrNull() ?: return@forEach
                drawCircle(feed, 4.dp.toPx(), Offset(x(t.hour * 60 + t.minute), 11.dp.toPx()))
            }
            drawLine(line, Offset(0f, size.height - .5f), Offset(w, size.height - .5f), 1.dp.toPx())
        }
        Row(Modifier.fillMaxWidth().padding(top = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("00", "06", "12", "18", "24").forEach { Text(it, fontSize = 12.sp, color = c.textMuted) }
        }
    }
}

// ---------------------------------------------------------------------------- Filtre + kayıt ekleme

@Composable
internal fun HistoryFilterSheet(
    initial: Set<String>, initialWho: String, authors: List<String>, me: String?,
    onDismiss: () -> Unit, onApply: (Set<String>, String) -> Unit,
) {
    val c = LocalBebekColors.current
    var sel by remember { mutableStateOf(initial) }
    var who by remember { mutableStateOf(initialWho) }
    DesignSheet("Filtrele", onDismiss) {
        FieldLabel("Gösterilecek kayıtlar", top = 16)
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HISTORY_FILTERS.keys.forEach { k -> ChoiceTile(k, k in sel, height = 44) { sel = if (k in sel) sel - k else sel + k } }
        }
        FieldLabel("Kim ekledi", top = 16)
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf(EVERYONE, ME) + authors.filter { it != me }).forEach { k -> ChoiceTile(k, who == k, height = 44) { who = k } }
        }
        Text("Filtre yalnızca bu listeyi etkiler; özetler tüm kayıtları sayar.", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 12.dp))
        Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryAction("Temizle", modifier = Modifier.weight(1f)) { sel = HISTORY_FILTERS.keys.toSet(); who = EVERYONE }
            PrimaryAction("Uygula", enabled = sel.isNotEmpty(), modifier = Modifier.weight(1f)) { onApply(sel, who) }
        }
    }
}

private val ADD_TYPES = listOf("Uyku" to "SLEEP", "Emzirme" to "NURSE", "Formül" to "FEED", "Bez" to "DIAPER", "Ek gıda" to "FOOD", "Ateş" to "TEMP", "İlaç" to "MED", "Not" to "NOTE")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddToDaySheet(day: LocalDate, initialType: String? = null, onDismiss: () -> Unit, onSave: (type: String, time: LocalTime, detail: String?) -> Unit) {
    var type by remember { mutableStateOf(ADD_TYPES.firstOrNull { it.second == initialType }?.first ?: "Bez") }
    var time by remember { mutableStateOf(LocalTime(12, 0)) }
    var detail by remember { mutableStateOf("") }
    var pick by remember { mutableStateOf(false) }
    DesignSheet("Kayıt ekle", onDismiss, subtitle = dayTitle(day)) {
        FieldLabel("Ne oldu?", top = 16)
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ADD_TYPES.forEach { (l, _) -> ChoiceTile(l, type == l, height = 44) { type = l } }
        }
        FieldLabel("Saat", top = 16)
        TimeField("${day.dayOfMonth} ${MONTHS[day.monthNumber - 1]} · ${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}") { pick = true }
        if (type == "Bez") DiaperPicker(null) { detail = it ?: "" } else {
            FieldLabel(if (type == "Uyku") "Süre (ör. 1 sa 20 dk)" else "Ayrıntı (isteğe bağlı)", top = 16)
            DesignInput(detail, { detail = it }, when (type) { "Uyku" -> "1 sa 20 dk"; "Formül" -> "120 ml"; "Ateş" -> "37,8 °C"; else -> "" })
        }
        PrimaryAction("Kaydet", top = 20.dp) {
            onSave(ADD_TYPES.first { it.first == type }.second, time, detail.trim().ifBlank { if (type == "Uyku") "1 sa" else null })
        }
    }
    if (pick) TimePickerSheet("Saat", LocalDateTime(day, time), { pick = false }, { time = it.time; pick = false }, dayPicker = false,
        quickChips = day == com.berkeozkul.babylog.data.Repository.today())
}
