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
private val MONTHS = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")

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
    val today = Repository.today()
    var mode by remember { mutableStateOf("Ay") }
    var month by remember { mutableStateOf(LocalDate(today.year, today.monthNumber, 1)) }
    var day by remember { mutableStateOf<LocalDate?>(null) }
    var weekStart by remember { mutableStateOf(today.minus(today.dayOfWeek.ordinal, DateTimeUnit.DAY)) }
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()

    var avgCat by remember { mutableStateOf<String?>(null) }
    day?.let { d ->
        DayDetailPage(repo, baby, d, onBack = { day = null }, onDay = { day = it }, modifier = modifier)
        return
    }

    val gridStart = month.minus(month.dayOfWeek.ordinal, DateTimeUnit.DAY)
    val nextMonth = month.plus(DatePeriod(months = 1))
    val gridEnd = nextMonth.minus(1, DateTimeUnit.DAY).let { it.plus(6 - it.dayOfWeek.ordinal, DateTimeUnit.DAY) }
    val from = if (mode == "Hafta") weekStart else gridStart
    val to = if (mode == "Hafta") weekStart.plus(6, DateTimeUnit.DAY) else gridEnd
    val ev = rangeEvents(repo, from, to)
    val byDay = ev.groupBy { it.at.take(10) }
    val avgRange = if (mode == "Hafta") avgDays(byDay, weekStart, to, today) else avgDays(byDay, month, nextMonth.minus(1, DateTimeUnit.DAY), today)
    avgCat?.let { cat ->
        AverageDetailPage(cat, avgRange, byDay, onBack = { avgCat = null }, onDay = { day = it }, modifier = modifier)
        return
    }

    DetailPage("Geçmiş", onBack, modifier, subtitle = baby.name, action = "Bugün", onAction = { day = today }) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)) {
            Spacer(Modifier.height(6.dp))
            ChoiceRow(listOf("Gün", "Hafta", "Ay"), mode, height = 44) { m -> if (m == "Gün") day = today else mode = m }
        }
        if (mode == "Ay") {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    NavArrow(back = true) { month = month.minus(DatePeriod(months = 1)) }
                    Text(monthTitle(month), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    NavArrow(back = false, enabled = nextMonth <= today) { month = nextMonth }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    WD_SHORT.forEach { Text(it, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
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
                            Column(
                                Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) c.actionContainer else c.action.copy(alpha = if (s.count == 0) 0f else (0.06f + 0.2f * (s.sleepMin / (16f * 60)).coerceIn(0f, 1f))))
                                    .then(if (sel) Modifier.border(2.dp, c.action, RoundedCornerShape(8.dp)) else Modifier)
                                    .alpha(if (inMonth && !future) 1f else .45f)
                                    .clickable(enabled = !future) { day = cell },
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                            ) {
                                Text("${cell.dayOfMonth}", fontSize = 15.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (inMonth) c.textStrong else c.textMuted)
                                if (s.count > 0) Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (s.feeds > 0) Dot(c.nurse)
                                    if (s.diapers > 0) Dot(c.diaper)
                                    if (s.health > 0) Dot(c.error)
                                }
                            }
                            d = d.plus(1, DateTimeUnit.DAY)
                        }
                    }
                }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.width(16.dp).height(10.dp).clip(RoundedCornerShape(2.dp)).background(c.action.copy(alpha = .28f)))
                        Text("Koyu = daha çok uyku", fontSize = 12.sp, color = c.textMuted)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(c.error))
                        Text("Sağlık kaydı", fontSize = 12.sp, color = c.textMuted)
                    }
                }
            }
            AverageCard(avgRange, byDay) { avgCat = it }
        } else {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    NavArrow(back = true) { weekStart = weekStart.minus(7, DateTimeUnit.DAY) }
                    Text("${weekStart.dayOfMonth} ${MONTHS[weekStart.monthNumber - 1]} – ${to.dayOfMonth} ${MONTHS[to.monthNumber - 1]}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    NavArrow(back = false, enabled = weekStart.plus(7, DateTimeUnit.DAY) <= today) { weekStart = weekStart.plus(7, DateTimeUnit.DAY) }
                }
            }
            Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(1.dp).background(c.border))
            (0..6).map { weekStart.plus(it, DateTimeUnit.DAY) }.filter { it <= today }.reversed().forEach { d ->
                val s = summarize(byDay[d.toString()].orEmpty())
                ListRow(
                    dayTitle(d),
                    if (s.count == 0) "Kayıt yok" else "Uyku ${hmShort(s.sleepMin)} · ${s.feeds} beslenme · ${s.diapers} bez",
                    onClick = { day = d },
                )
            }
            AverageCard(avgRange, byDay) { avgCat = it }
        }
        Spacer(Modifier.height(24.dp))
    }
}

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
    return if (a.monthNumber == b.monthNumber) "${a.dayOfMonth}–${b.dayOfMonth} ${MONTHS[b.monthNumber - 1]}"
    else "${a.dayOfMonth} ${MONTHS[a.monthNumber - 1]} – ${b.dayOfMonth} ${MONTHS[b.monthNumber - 1]}"
}

/** Ortalamaya giren günler: bugüne kadar, en az bir kaydı olan günler (artan sırada). */
private fun avgDays(byDay: Map<String, List<Event>>, from: LocalDate, to: LocalDate, today: LocalDate): List<LocalDate> {
    val out = mutableListOf<LocalDate>()
    var d = from
    while (d <= to && d <= today) { if (byDay[d.toString()].orEmpty().isNotEmpty()) out += d; d = d.plus(1, DateTimeUnit.DAY) }
    return out
}

@Composable
private fun AverageCard(days: List<LocalDate>, byDay: Map<String, List<Event>>, onOpen: (String) -> Unit) {
    val c = LocalBebekColors.current
    if (days.isEmpty()) return
    val n = days.size.toDouble()
    val ev = days.flatMap { byDay[it.toString()].orEmpty() }
    val sleeps = ev.filter { it.type == "SLEEP" }
    val night = sleeps.filter { isNight(it.at) }.sumOf { parseMinutes(it.detail) }
    val dayS = sleeps.filterNot { isNight(it.at) }
    val nurse = ev.filter { it.type == "NURSE" }
    val feed = ev.filter { it.type == "FEED" }
    val food = ev.count { it.type == "FOOD" }
    val diapers = ev.filter { it.type == "DIAPER" }
    @Composable
    fun Block(color: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String, cat: String, rows: List<Pair<String, String>>) {
        Column(Modifier.fillMaxWidth().drawBehind { drawLine(c.border, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }.clickable { onOpen(cat) }.padding(vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.textStrong)
                Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.padding(start = 4.dp).size(16.dp))
            }
            Column(Modifier.padding(start = 26.dp, top = 2.dp)) {
                rows.forEach { (l, r) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(l, fontSize = 14.sp, color = c.textMuted, modifier = Modifier.weight(1f))
                        Text(r, fontSize = 14.sp, color = c.textStrong)
                    }
                }
            }
        }
    }
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp),
    ) {
        Text("Günlük ortalama", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
        Text("${rangeLabel(days)} · ${days.size} günün ortalaması · bir gün = 00:00–24:00", fontSize = 13.sp, color = c.textMuted)
        Spacer(Modifier.height(8.dp))
        Block(c.sleep, LineIcons.Moon, "Uyku", hmLong(((night + dayS.sumOf { parseMinutes(it.detail) }) / n).toInt()), "Uyku", listOf(
            "Gece (19:00–07:00)" to hmLong((night / n).toInt()),
            "Gündüz · ${one(dayS.size / n).removeSuffix(",0")} uyku" to hmLong((dayS.sumOf { parseMinutes(it.detail) } / n).toInt()),
        ))
        val nurseAvg = nurse.map { parseMinutes(it.detail) }.filter { it > 0 }.let { if (it.isEmpty()) null else it.sum() / it.size }
        Block(c.nurse, LineIcons.Nurse, "Beslenme", "${one((nurse.size + feed.size + food) / n)} kez", "Beslenme", listOfNotNull(
            ("Emzirme · ${one(nurse.size / n)} kez" to (nurseAvg?.let { "ort. $it dk" } ?: "")).takeIf { nurse.isNotEmpty() },
            ("Formül · ${one(feed.size / n)} kez" to "toplam ${(feed.sumOf { ml(it.detail) } / n).toInt()} ml/gün").takeIf { feed.isNotEmpty() },
            ("Ek gıda · ${one(food / n)} kez" to "").takeIf { food > 0 },
        ))
        Block(c.diaper, LineIcons.Diaper, "Bez", "${one(diapers.size / n)} değişim", "Bez", listOf(
            "Çiş" to one(diapers.count { isPee(it.detail) } / n),
            "Kaka" to one(diapers.count { isPoop(it.detail) } / n),
        ))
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
        Spacer(Modifier.height(24.dp))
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
            Spacer(Modifier.height(24.dp))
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
    if (pick) {
        val st = rememberTimePickerState(time.hour, time.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pick = false },
            confirmButton = { TextButton(onClick = { time = LocalTime(st.hour, st.minute); pick = false }) { Text("Tamam") } },
            dismissButton = { TextButton(onClick = { pick = false }) { Text("Vazgeç") } },
            text = { TimePicker(st) },
        )
    }
}
