package com.bebektakip.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bebektakip.app.data.Repository
import com.bebektakip.app.db.Baby
import com.bebektakip.app.db.Event
import com.bebektakip.app.model.wakeWindowForAge
import com.bebektakip.app.notify.Notifier
import com.bebektakip.app.notify.NotifyIds
import com.bebektakip.app.notify.NotificationPreferences
import com.bebektakip.app.notify.adjustForQuietHours
import com.bebektakip.app.notify.notificationPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.periodUntil
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.minutes

private val DayBackground = BebekLightColors.background
private val DaySurface = BebekLightColors.surface
private val DaySegment = BebekLightColors.surfaceSubtle
private val DayOutline = BebekLightColors.border
private val DayTrack = Color(0xFFE6E8E2)
private val DayInk = BebekLightColors.textStrong
private val DayMuted = BebekLightColors.textMuted
private val DayTeal = BebekLightColors.action
private val DayDeepTeal = BebekPrimitives.Teal700
private val DayAvatar = BebekLightColors.actionContainer
private val DaySuccess = BebekLightColors.success
private val DaySleep = BebekPrimitives.Sleep
private val DayNurse = BebekPrimitives.Nurse
private val DayFeed = BebekPrimitives.Feed
private val DayDiaper = BebekPrimitives.Diaper
private val DayHealth = BebekPrimitives.Health

private const val DAY_NURSING_KEY = "nursing_active"
private val DAY_EVENT_TYPES = setOf("WAKE", "SLEEP", "NURSE", "FEED", "FOOD", "DIAPER", "TEMP", "PUMP")
private val DAY_MONTHS = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")

private fun dayTime(at: String): String = runCatching {
    val dt = LocalDateTime.parse(at)
    "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"
}.getOrDefault("")

private fun dayAge(birthDate: String, today: LocalDate): String {
    val birth = runCatching { LocalDate.parse(birthDate) }.getOrNull() ?: return ""
    val age = birth.periodUntil(today)
    return buildList {
        if (age.years > 0) add("${age.years} yaş")
        if (age.months > 0) add("${age.months} ay")
        add("${age.days} gün")
    }.joinToString(" ")
}

private fun daySecondsBetween(start: LocalDateTime, end: LocalDateTime): Long {
    val zone = TimeZone.currentSystemDefault()
    return (end.toInstant(zone) - start.toInstant(zone)).inWholeSeconds.coerceAtLeast(0)
}

private fun dayTimer(seconds: Long): String =
    "${seconds / 3600}:${((seconds % 3600) / 60).toString().padStart(2, '0')}:${(seconds % 60).toString().padStart(2, '0')}"

private fun compactMinutes(minutes: Int): String = when {
    minutes < 60 -> "${minutes}d"
    else -> "${minutes / 60}s ${minutes % 60}d"
}

@Composable
fun TodayDayScreen(
    repo: Repository,
    baby: Baby,
    notifier: Notifier,
    modifier: Modifier = Modifier,
    onOpenProfile: () -> Unit = {},
    onOpenAssistant: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    val allEvents by repo.eventsForDay(today).collectAsState(initial = emptyList())
    val events = allEvents.filter { it.type in DAY_EVENT_TYPES }
    var selectedAnalysis by remember { mutableStateOf(false) }
    var dialogFor by remember { mutableStateOf<String?>(null) }
    var editEvent by remember { mutableStateOf<Event?>(null) }
    var deletedEvent by remember { mutableStateOf<Event?>(null) }
    var notificationPrefs by remember { mutableStateOf(NotificationPreferences()) }
    var nursing by remember { mutableStateOf<Pair<LocalDateTime, String>?>(null) }
    var lastNurseSide by remember { mutableStateOf<String?>(null) }
    var recentFoods by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }

    val lastSleepOrWake = events.firstOrNull { it.type == "SLEEP" || it.type == "WAKE" }
    val sleepingEvent = lastSleepOrWake?.takeIf { it.type == "SLEEP" && it.detail == null }
    var now by remember { mutableStateOf(Repository.now()) }

    LaunchedEffect(Unit) {
        notificationPrefs = repo.notificationPreferences()
        repo.getSetting(DAY_NURSING_KEY)?.takeIf(String::isNotBlank)?.split("|")?.let { parts ->
            if (parts.size == 2) runCatching { LocalDateTime.parse(parts[0]) }.getOrNull()?.let { nursing = it to parts[1] }
        }
    }
    LaunchedEffect(sleepingEvent?.id, nursing) {
        now = Repository.now()
        while (sleepingEvent != null || nursing != null) {
            delay(1_000)
            now = Repository.now()
        }
    }
    LaunchedEffect(dialogFor) {
        if (dialogFor == "NURSE") {
            lastNurseSide = repo.lastEventOfType("NURSE")?.detail?.substringBefore("·")?.trim()
        }
        if (dialogFor == "FOOD") {
            recentFoods = repo.eventsSince(today.minus(DatePeriod(days = 3)).toString())
                .filter { it.type == "FOOD" }
                .groupBy { it.detail?.substringBefore("·")?.trim() ?: "?" }
                .map { (name, list) -> name to list.map { it.at.take(10) }.distinct().size }
        }
    }

    fun scheduleSleepReminder() {
        if (!notificationPrefs.sleepEnabled) return notifier.cancel(NotifyIds.SLEEP_WINDOW)
        val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull() ?: return
        val window = wakeWindowForAge(birth.monthsUntil(today))
        val target = Clock.System.now().plus((window.minMinutes - notificationPrefs.sleepLeadMinutes).coerceAtLeast(1).minutes)
            .toLocalDateTime(TimeZone.currentSystemDefault())
        val adjusted = if (notificationPrefs.quietEnabled) {
            adjustForQuietHours(target, notificationPrefs.quietStartHour, notificationPrefs.quietEndHour)
        } else target
        notifier.schedule(
            NotifyIds.SLEEP_WINDOW,
            "Uyku saati yaklaşıyor",
            "${baby.name} için uyku sinyallerini izlemeye başla.",
            adjusted.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds(),
        )
    }

    fun endSleep() {
        val sleep = sleepingEvent ?: return
        scope.launch {
            val start = runCatching { LocalDateTime.parse(sleep.at) }.getOrNull()
            val elapsed = start?.let { (daySecondsBetween(it, Repository.now()) / 60).toInt().coerceAtLeast(1) }
            repo.updateEventDetail(sleep.id, elapsed?.let(::formatMinutes))
            repo.addEvent("WAKE", elapsed?.let { "Uyku: ${formatMinutes(it)}" })
            scheduleSleepReminder()
        }
    }

    fun startNursing(side: String) {
        scope.launch {
            val started = Repository.now()
            repo.setSetting(DAY_NURSING_KEY, "$started|$side")
            nursing = started to side
            dialogFor = null
        }
    }

    fun endNursing() {
        val active = nursing ?: return
        scope.launch {
            val elapsed = (daySecondsBetween(active.first, Repository.now()) / 60).toInt().coerceAtLeast(1)
            repo.addEvent("NURSE", "${active.second} · ${formatMinutes(elapsed)}")
            repo.setSetting(DAY_NURSING_KEY, "")
            nursing = null
        }
    }

    Box(modifier.fillMaxSize().background(DayBackground)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = if (selectedAnalysis) 16.dp else 88.dp),
        ) {
            item { DayTopBar(baby, today, onOpenProfile) }
            item { DaySegmented(selectedAnalysis) { selectedAnalysis = it } }

            if (selectedAnalysis) {
                item { WeekStatsSection(repo) }
            } else {
                if (sleepingEvent != null) {
                    item {
                        val start = runCatching { LocalDateTime.parse(sleepingEvent.at) }.getOrNull()
                        DayActiveTimer(
                            label = "UYUYOR",
                            start = start?.let(::dayTimeFromDate).orEmpty(),
                            elapsed = dayTimer(start?.let { daySecondsBetween(it, now) } ?: 0),
                            action = "Uyandı",
                            accent = DaySleep,
                            icon = Icons.Filled.Bedtime,
                            onAction = ::endSleep,
                            onEdit = { editEvent = sleepingEvent },
                        )
                    }
                } else nursing?.let { active ->
                    item {
                        DayActiveTimer(
                            label = "EMZİRİYOR · ${active.second.uppercase()}",
                            start = dayTimeFromDate(active.first),
                            elapsed = dayTimer(daySecondsBetween(active.first, now)),
                            action = "Bitir",
                            accent = DayNurse,
                            icon = Icons.Filled.Favorite,
                            showEdit = false,
                            onAction = ::endNursing,
                            onEdit = {},
                        )
                    }
                }

                item { DayRecentAndNext(events.firstOrNull { it.id != sleepingEvent?.id }, sleepingEvent != null) }
                item { DayMetrics(events, sleepingEvent, now) }
                item { DayActivityRail(events, now) }
                item {
                    Text("Son kayıtlar", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = DayInk, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                }
                if (events.isEmpty()) {
                    item {
                        Text("Bugün henüz kayıt yok. Aşağıdaki hızlı işlemlerle ilk kaydı ekleyin.", fontSize = 14.sp, color = DayMuted, modifier = Modifier.padding(20.dp))
                    }
                } else {
                    items(events, key = { it.id }) { event ->
                        DayRecordRow(event, event.id == sleepingEvent?.id) { editEvent = event }
                    }
                }
                item { Text("Düzenlemek için satıra dokunun.", fontSize = 14.sp, color = DayMuted, modifier = Modifier.padding(20.dp)) }
            }
        }

        if (!selectedAnalysis) {
            DayQuickDock(
                modifier = Modifier.align(Alignment.BottomCenter),
                onAction = { type ->
                    when {
                        type == "NURSE" && nursing != null -> endNursing()
                        type == "SLEEP" && sleepingEvent != null -> endSleep()
                        else -> dialogFor = type
                    }
                },
            )
        }
        deletedEvent?.let { deleted ->
            Row(
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp, vertical = 96.dp)
                    .fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(DayInk).padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Kayıt silindi", color = DaySurface, modifier = Modifier.weight(1f))
                Button(onClick = { scope.launch { repo.restoreEvent(deleted); deletedEvent = null } }, colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)) { Text("Geri al", color = DaySurface, fontWeight = FontWeight.SemiBold) }
            }
        }
    }

    dialogFor?.let { type ->
        when (type) {
            "ALL" -> AllRecordsSheet(
                onDismiss = { dialogFor = null },
                onSelect = { dialogFor = it },
            )
            "NURSE" -> NurseSheet(
                lastSide = lastNurseSide,
                onDismiss = { dialogFor = null },
                onStart = ::startNursing,
                onSaveManual = { detail -> scope.launch { repo.addEvent("NURSE", detail); dialogFor = null } },
                onSavePump = { detail -> scope.launch { repo.addEvent("PUMP", detail); dialogFor = null } },
            )
            "FOOD" -> FoodSheet(
                recentFoods = recentFoods,
                onDismiss = { dialogFor = null },
                onSave = { detail -> scope.launch { repo.addEvent("FOOD", detail); dialogFor = null } },
            )
            else -> EventBottomSheet(
                type = type,
                onDismiss = { dialogFor = null },
                onSave = { detail ->
                    scope.launch {
                        repo.addEvent(type, detail)
                        if (type == "WAKE") scheduleSleepReminder()
                        if (type == "SLEEP") notifier.cancel(NotifyIds.SLEEP_WINDOW)
                        dialogFor = null
                    }
                },
                onStartTimer = if (type == "SLEEP" && sleepingEvent == null) ({
                    scope.launch { repo.addEvent("SLEEP", null); notifier.cancel(NotifyIds.SLEEP_WINDOW); dialogFor = null }
                }) else null,
            )
        }
    }

    editEvent?.let { event ->
        EditEventSheet(
            event = event,
            onDismiss = { editEvent = null },
            onSave = { at, detail -> scope.launch { repo.updateEvent(event.id, at, detail); editEvent = null } },
            onDelete = { scope.launch { repo.deleteEvent(event.id); deletedEvent = event; editEvent = null; delay(8_000); if (deletedEvent?.id == event.id) deletedEvent = null } },
        )
    }
}

private fun dayTimeFromDate(dateTime: LocalDateTime): String =
    "${dateTime.hour.toString().padStart(2, '0')}:${dateTime.minute.toString().padStart(2, '0')}"

@Composable
private fun DayTopBar(baby: Baby, today: LocalDate, onOpenProfile: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().border(0.5.dp, DayOutline).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(DayAvatar), contentAlignment = Alignment.Center) {
            Text(baby.name.take(1).uppercase(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = DayDeepTeal)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(onClick = onOpenProfile)) {
                Text(baby.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = DayInk)
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Bebek değiştir", tint = DayInk, modifier = Modifier.size(18.dp))
            }
            Text(
                "${dayAge(baby.birthDate, today)} · ${today.dayOfMonth} ${DAY_MONTHS[today.monthNumber - 1]}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = DayMuted,
            )
        }
        Icon(Icons.Filled.Sync, contentDescription = null, tint = DaySuccess, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text("Eşitlendi", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = DaySuccess)
    }
}

@Composable
private fun DaySegmented(analysis: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 16.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(DaySegment).padding(4.dp),
    ) {
        listOf(false to "Bugün", true to "Analiz").forEach { (value, label) ->
            val selected = value == analysis
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(6.dp))
                    .background(if (selected) DaySurface else Color.Transparent)
                    .then(if (selected) Modifier.border(1.dp, DayOutline, RoundedCornerShape(6.dp)) else Modifier)
                    .clickable { onChange(value) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = if (selected) DayInk else DayMuted)
            }
        }
    }
}

@Composable
private fun DayActiveTimer(
    label: String,
    start: String,
    elapsed: String,
    action: String,
    accent: Color,
    icon: ImageVector,
    showEdit: Boolean = true,
    onAction: () -> Unit,
    onEdit: () -> Unit,
) {
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(DaySurface)
            .border(1.dp, DayOutline, RoundedCornerShape(14.dp)).padding(16.dp)
            .semantics { contentDescription = "$label, $start saatinden beri, süre $elapsed" },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("$label · ${start}'ten beri", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = accent, letterSpacing = 0.25.sp)
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
            Text(elapsed, fontSize = 36.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, color = DayInk, modifier = Modifier.weight(1f))
            Text("Aktif zamanlayıcı", fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.End, color = DayMuted)
        }
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onAction,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DayTeal, contentColor = Color.White),
            ) { Text(action, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            if (showEdit) {
                Button(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).height(48.dp).border(1.dp, DayOutline, RoundedCornerShape(10.dp)),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = DayInk),
                ) { Text("Başlangıcı düzelt", fontSize = 15.sp, fontWeight = FontWeight.Medium) }
            }
        }
    }
}

@Composable
private fun DayRecentAndNext(event: Event?, sleeping: Boolean) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text("SON KAYIT", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = DayMuted, modifier = Modifier.width(72.dp))
            Text(
                if (event == null) "Henüz kayıt yok" else "${dayEventStyle(event.type).label} ${dayTime(event.at)}${event.detail?.let { " · $it" }.orEmpty()}",
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = DayInk,
                modifier = Modifier.weight(1f),
            )
        }
        Row(verticalAlignment = Alignment.Top) {
            Text("SIRADA", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = DayMuted, modifier = Modifier.width(72.dp))
            Text(
                if (sleeping) "Muhtemelen beslenme, uyandıktan sonra." else "Muhtemelen uyku veya beslenme. Bebeğinizin sinyallerini izleyin.",
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = DayInk,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DayMetrics(events: List<Event>, sleepingEvent: Event?, now: LocalDateTime) {
    var sleepMinutes = events.filter { it.type == "SLEEP" }.sumOf { parseMinutes(it.detail) }
    sleepingEvent?.let { event ->
        runCatching { LocalDateTime.parse(event.at) }.getOrNull()?.let { sleepMinutes += (daySecondsBetween(it, now) / 60).toInt() }
    }
    val feedCount = events.count { it.type == "FEED" || it.type == "NURSE" }
    val nurseCount = events.count { it.type == "NURSE" }
    val ml = events.filter { it.type == "FEED" }.sumOf {
        Regex("(\\d+)\\s*ml", RegexOption.IGNORE_CASE).find(it.detail.orEmpty())?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }
    val diaperCount = events.count { it.type == "DIAPER" }
    val wet = events.count { it.type == "DIAPER" && (it.detail?.contains("Islak", true) == true || it.detail?.contains("Karışık", true) == true) }
    val dirty = events.count { it.type == "DIAPER" && (it.detail?.contains("Kaka", true) == true || it.detail?.contains("Kirli", true) == true || it.detail?.contains("Karışık", true) == true) }

    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().border(top = 1.dp, bottom = 1.dp, color = DayOutline)) {
        DayMetric("UYKU", if (sleepMinutes > 0) compactMinutes(sleepMinutes) else "—", "bugünkü toplam", Icons.Filled.Bedtime, DaySleep, Modifier.weight(1f))
        DayMetric("BESLENME", "$feedCount kez", "$nurseCount emzirme${if (ml > 0) " · $ml ml" else ""}", Icons.Filled.Favorite, DayNurse, Modifier.weight(1f).border(start = 1.dp, end = 1.dp, color = DayOutline))
        DayMetric("BEZ", "$diaperCount", "$wet ıslak · $dirty kirli", Icons.Filled.BabyChangingStation, DayDiaper, Modifier.weight(1f))
    }
}

@Composable
private fun DayMetric(label: String, value: String, meta: String, icon: ImageVector, accent: Color, modifier: Modifier) {
    Column(modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = accent, maxLines = 1)
        }
        Text(value, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = DayInk, maxLines = 1)
        Text(meta, fontSize = 12.sp, lineHeight = 16.sp, color = DayMuted, maxLines = 1)
    }
}

private fun Modifier.border(top: androidx.compose.ui.unit.Dp = 0.dp, bottom: androidx.compose.ui.unit.Dp = 0.dp, start: androidx.compose.ui.unit.Dp = 0.dp, end: androidx.compose.ui.unit.Dp = 0.dp, color: Color): Modifier =
    this.then(Modifier.background(color).padding(start = start, top = top, end = end, bottom = bottom).background(DayBackground))

@Composable
private fun DayActivityRail(events: List<Event>, now: LocalDateTime) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Gün şeridi", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = DayInk, modifier = Modifier.weight(1f))
            Text("Liste olarak gör", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = DayTeal, modifier = Modifier.height(44.dp).padding(top = 12.dp))
        }
        Row(Modifier.padding(top = 8.dp)) {
            Column(Modifier.width(60.dp)) {
                listOf("Uyku", "Beslenme", "Bez", "Sağlık").forEach { label ->
                    Box(Modifier.height(28.dp), contentAlignment = Alignment.CenterStart) { Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = DayMuted) }
                }
            }
            Canvas(Modifier.weight(1f).height(112.dp).semantics { contentDescription = "Bugünün uyku, beslenme, bez ve sağlık kayıtlarını gösteren 24 saatlik gün şeridi" }) {
                val rowHeight = size.height / 4f
                fun x(minute: Int) = minute.coerceIn(0, 1440) / 1440f * size.width
                repeat(4) { row -> drawLine(DayTrack, Offset(0f, (row + 1) * rowHeight), Offset(size.width, (row + 1) * rowHeight), 1f) }
                events.filter { it.type == "SLEEP" }.forEach { event ->
                    val start = dayMinute(event.at) ?: return@forEach
                    val duration = if (event.detail == null) (daySecondsBetween(LocalDateTime.parse(event.at), now) / 60).toInt() else parseMinutes(event.detail)
                    drawRoundRect(DaySleep, Offset(x(start), 8f), Size((x(start + duration) - x(start)).coerceAtLeast(4f), 12f), CornerRadius(3f))
                    if (event.detail == null) {
                        val segmentStart = x(start)
                        val segmentEnd = x(start + duration)
                        var lineX = segmentStart
                        while (lineX < segmentEnd) {
                            drawLine(DaySurface, Offset(lineX, 19f), Offset((lineX + 7f).coerceAtMost(segmentEnd), 8f), 2f)
                            lineX += 10f
                        }
                    }
                }
                events.forEach { event ->
                    val minute = dayMinute(event.at) ?: return@forEach
                    val centerX = x(minute)
                    when (event.type) {
                        "NURSE" -> drawCircle(DayNurse, 4f, Offset(centerX, rowHeight + rowHeight / 2))
                        "FEED" -> drawRect(DayFeed, Offset(centerX - 4f, rowHeight + rowHeight / 2 - 4f), Size(8f, 8f))
                        "DIAPER" -> {
                            val y = rowHeight * 2 + rowHeight / 2
                            val triangle = Path().apply { moveTo(centerX, y - 5f); lineTo(centerX - 5f, y + 4f); lineTo(centerX + 5f, y + 4f); close() }
                            drawPath(triangle, DayDiaper)
                        }
                        "TEMP" -> drawRect(DayHealth, Offset(centerX - 4f, rowHeight * 3 + rowHeight / 2 - 4f), Size(8f, 8f), style = Stroke(1.5f))
                    }
                }
                val nowX = x(now.hour * 60 + now.minute)
                drawLine(DayInk, Offset(nowX, -4f), Offset(nowX, size.height), 2f)
            }
        }
        Row(Modifier.padding(start = 60.dp, top = 4.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("00", "06", "12", "18", "24").forEach { Text(it, fontSize = 12.sp, color = DayMuted) }
        }
        Text("Dolu çubuk: uyku · çizgili: süren uyku · nokta: emzirme · kare: formül · üçgen: bez.", fontSize = 13.sp, lineHeight = 19.sp, color = DayMuted, modifier = Modifier.padding(top = 8.dp))
    }
}

private fun dayMinute(at: String): Int? = runCatching {
    val dt = LocalDateTime.parse(at)
    dt.hour * 60 + dt.minute
}.getOrNull()

private data class DayEventStyle(val label: String, val icon: ImageVector, val color: Color)

private fun dayEventStyle(type: String): DayEventStyle = when (type) {
    "SLEEP" -> DayEventStyle("Uyku", Icons.Filled.Bedtime, DaySleep)
    "WAKE" -> DayEventStyle("Uyandı", Icons.Filled.Bedtime, DaySleep)
    "NURSE" -> DayEventStyle("Emzirme", Icons.Filled.Favorite, DayNurse)
    "FEED" -> DayEventStyle("Formül", Icons.Filled.LocalDrink, DayFeed)
    "DIAPER" -> DayEventStyle("Bez", Icons.Filled.BabyChangingStation, DayDiaper)
    "FOOD" -> DayEventStyle("Ek gıda", Icons.Filled.Restaurant, DayFeed)
    "TEMP" -> DayEventStyle("Ateş", Icons.Filled.Favorite, DayHealth)
    "PUMP" -> DayEventStyle("Sağım", Icons.Filled.LocalDrink, DayNurse)
    else -> DayEventStyle(type, Icons.Filled.MoreHoriz, DayMuted)
}

@Composable
private fun DayRecordRow(event: Event, active: Boolean, onClick: () -> Unit) {
    val style = dayEventStyle(event.type)
    Row(
        Modifier.fillMaxWidth().border(0.5.dp, DayOutline).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(dayTime(event.at), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = DayInk, modifier = Modifier.padding(start = 20.dp).width(44.dp))
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(DaySurface).border(1.dp, DayOutline, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(style.icon, contentDescription = null, tint = DayInk, modifier = Modifier.size(18.dp))
            Box(Modifier.align(Alignment.BottomEnd).size(8.dp).clip(CircleShape).background(style.color).border(1.dp, DayBackground, CircleShape))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
            Text(if (active) "${style.label} başladı" else style.label, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = DayInk)
            Text(
                when {
                    active -> "Sürüyor"
                    !event.detail.isNullOrBlank() -> event.detail
                    else -> "Kayıt detayı yok"
                },
                fontSize = 14.sp,
                color = DayMuted,
            )
        }
        IconButton(onClick = onClick) { Icon(Icons.Filled.MoreHoriz, contentDescription = "${style.label} kaydı seçenekleri", tint = DayMuted) }
    }
}

@Composable
private fun DayQuickDock(modifier: Modifier = Modifier, onAction: (String) -> Unit) {
    val actions = listOf(
        Triple("NURSE", "Emzirme", Icons.Filled.Favorite),
        Triple("FEED", "Formül", Icons.Filled.LocalDrink),
        Triple("DIAPER", "Bez", Icons.Filled.BabyChangingStation),
        Triple("FOOD", "Ek gıda", Icons.Filled.Restaurant),
    )
    Row(
        modifier.fillMaxWidth().background(DaySurface).border(1.dp, DayOutline).padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        actions.forEach { (type, label, icon) ->
            Column(
                Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, DayOutline, RoundedCornerShape(10.dp))
                    .clickable { onAction(type) }.padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, contentDescription = null, tint = DayInk, modifier = Modifier.size(22.dp))
                Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = DayInk, maxLines = 1)
            }
        }
        Box(
            Modifier.width(48.dp).height(56.dp).clip(RoundedCornerShape(10.dp)).background(DaySegment)
                .border(1.dp, DayOutline, RoundedCornerShape(10.dp)).clickable { onAction("ALL") },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Tüm kayıt türleri", tint = DayInk)
        }
    }
}




