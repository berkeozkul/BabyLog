package com.bebektakip.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.periodUntil
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.minutes

private val QUICK_TYPES = listOf("WAKE", "SLEEP", "NURSE", "FEED", "FOOD", "DIAPER")

/** Bugün listesinde gösterilen bebek kayıtları (anne kayıtları Anne sekmesinde). */
private val BABY_LIST_TYPES = setOf("WAKE", "SLEEP", "NURSE", "FEED", "FOOD", "DIAPER", "TEMP", "PUMP")

private const val NURSING_KEY = "nursing_active"

private fun timeOf(at: String): String = runCatching {
    val dt = LocalDateTime.parse(at)
    "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"
}.getOrDefault("")

private fun hhmm(dt: LocalDateTime): String =
    "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"

private fun ageText(birthDate: String, today: LocalDate): String? {
    val birth = runCatching { LocalDate.parse(birthDate) }.getOrNull() ?: return null
    val age = birth.periodUntil(today)
    return buildList {
        if (age.years > 0) add("${age.years} yaş")
        if (age.months > 0) add("${age.months} ay")
        add("${age.days} gün")
    }.joinToString(" ")
}

private val TR_MONTHS = listOf(
    "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
    "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
)

private fun minutesBetween(start: LocalDateTime, end: LocalDateTime): Int {
    val tz = TimeZone.currentSystemDefault()
    return ((end.toInstant(tz) - start.toInstant(tz)).inWholeMinutes).toInt()
}

@Composable
fun TodayScreen(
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
    val events = allEvents.filter { it.type in BABY_LIST_TYPES }
    var dialogFor by remember { mutableStateOf<String?>(null) }
    var editEvent by remember { mutableStateOf<Event?>(null) }
    var weekMode by remember { mutableStateOf(false) }
    var notificationPrefs by remember { mutableStateOf(NotificationPreferences()) }
    var visibleSections by remember { mutableStateOf(HomeSection.entries.toSet()) }

    LaunchedEffect(Unit) {
        notificationPrefs = repo.notificationPreferences()
        visibleSections = repo.homeSections()
    }

    // Kronometre: günün son uyku/uyanma kaydı SLEEP ise bebek hâlâ uyuyor demektir
    val lastSleepOrWake = events.firstOrNull { it.type == "SLEEP" || it.type == "WAKE" }
    val sleepingEvent: Event? = lastSleepOrWake?.takeIf { it.type == "SLEEP" && it.detail == null }

    // Emzirme kronometresi (uygulama kapansa da settings'te yaşar)
    var nursing by remember { mutableStateOf<Pair<LocalDateTime, String>?>(null) }
    var lastNurseSide by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        repo.getSetting(NURSING_KEY)?.takeIf { it.isNotBlank() }?.split("|")?.let { parts ->
            if (parts.size == 2) {
                runCatching { LocalDateTime.parse(parts[0]) }.getOrNull()?.let { start ->
                    nursing = start to parts[1]
                }
            }
        }
    }
    LaunchedEffect(dialogFor) {
        if (dialogFor == "NURSE") {
            lastNurseSide = repo.lastEventOfType("NURSE")
                ?.detail?.substringBefore("·")?.trim()
                ?.takeIf { it == "Sol" || it == "Sağ" }
        }
    }

    // Kaka takibi: son kakadan bu yana geçen süre
    var lastPoopAt by remember { mutableStateOf<String?>(null) }
    var poopLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(allEvents) {
        lastPoopAt = repo.lastPoop()?.at
        poopLoaded = true
    }

    // 3 gün kuralı: son 3 günde denenen besinler ve kaçıncı günde oldukları
    var recentFoods by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    LaunchedEffect(dialogFor) {
        if (dialogFor == "FOOD") {
            val since = today.minus(kotlinx.datetime.DatePeriod(days = 3))
            recentFoods = repo.eventsSince(since.toString())
                .filter { it.type == "FOOD" }
                .groupBy { it.detail?.substringBefore("·")?.trim() ?: "?" }
                .map { (name, list) -> name to list.map { it.at.take(10) }.distinct().size }
                .sortedByDescending { it.second }
        }
    }

    // Uyuyorken / emzirirken sayaç her 30 sn'de tazelensin
    var nowTick by remember { mutableStateOf(Repository.now()) }
    LaunchedEffect(sleepingEvent?.id, nursing) {
        while (sleepingEvent != null || nursing != null) {
            delay(30_000)
            nowTick = Repository.now()
        }
    }

    // Uyanma kaydından sonra, uyanıklık penceresi dolduğunda hatırlatma kur
    fun scheduleSleepReminder() {
        if (!notificationPrefs.sleepEnabled) {
            notifier.cancel(NotifyIds.SLEEP_WINDOW)
            return
        }
        val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull() ?: return
        val window = wakeWindowForAge(birth.monthsUntil(today))
        val targetInstant = Clock.System.now().plus(
            (window.minMinutes - notificationPrefs.sleepLeadMinutes).coerceAtLeast(1).minutes
        )
        val targetLocal = targetInstant.toLocalDateTime(TimeZone.currentSystemDefault())
        val adjusted = if (notificationPrefs.quietEnabled) {
            adjustForQuietHours(targetLocal, notificationPrefs.quietStartHour, notificationPrefs.quietEndHour)
        } else targetLocal
        notifier.schedule(
            NotifyIds.SLEEP_WINDOW,
            "😴 Uyku saati yaklaşıyor",
            "${baby.name} ${window.label.substringBefore(" –")} kadar uyanık kaldı. Uyku sinyallerini izlemeye başla.",
            adjusted.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
        )
    }

    fun endSleep() {
        val se = sleepingEvent ?: return
        scope.launch {
            val start = runCatching { LocalDateTime.parse(se.at) }.getOrNull()
            val mins = start?.let { minutesBetween(it, Repository.now()) }?.coerceAtLeast(1)
            if (mins != null) {
                repo.updateEventDetail(se.id, formatMinutes(mins))
                repo.addEvent("WAKE", "Uyku: ${formatMinutes(mins)}")
            } else {
                repo.addEvent("WAKE", null)
            }
            scheduleSleepReminder()
        }
    }

    fun startNursing(side: String) {
        scope.launch {
            val now = Repository.now()
            repo.setSetting(NURSING_KEY, "$now|$side")
            nursing = now to side
            dialogFor = null
        }
    }

    fun endNursing() {
        val (start, side) = nursing ?: return
        scope.launch {
            val mins = minutesBetween(start, Repository.now()).coerceAtLeast(1)
            repo.addEvent("NURSE", "$side · ${formatMinutes(mins)}")
            repo.setSetting(NURSING_KEY, "")
            nursing = null
        }
    }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ---- Gün başlığı ----
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            baby.name,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        val dateText = "${today.dayOfMonth} ${TR_MONTHS[today.monthNumber - 1]}"
                        val age = ageText(baby.birthDate, today)
                        Text(
                            if (age != null) "$dateText · $age" else dateText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClick = onOpenAssistant),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.AutoAwesome, contentDescription = "Asistan", tint = MaterialTheme.colorScheme.primary) }
                    Spacer(Modifier.size(8.dp))
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClick = onOpenProfile),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.AccountCircle, contentDescription = "Profil", tint = MaterialTheme.colorScheme.primary) }
                }
            }
        }

        // ---- Bugün / Son 7 gün geçişi ----
        item {
            Row(
                Modifier
                    .padding(horizontal = 16.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp)
            ) {
                listOf(false to "Bugün", true to "Analiz").forEach { (mode, label) ->
                    val selected = weekMode == mode
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                            .clickable { weekMode = mode }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (weekMode) {
            item { WeekStatsSection(repo) }
        } else {
            // ---- Günün özeti şeridi ----
            if (HomeSection.SUMMARY in visibleSections) item {
                val feedCount = events.count { it.type == "FEED" || it.type == "NURSE" }
                val diaperCount = events.count { it.type == "DIAPER" }
                var sleepMin = events.filter { it.type == "SLEEP" }.sumOf { parseMinutes(it.detail) }
                sleepingEvent?.let { se ->
                    runCatching { LocalDateTime.parse(se.at) }.getOrNull()?.let { start ->
                        sleepMin += minutesBetween(start, nowTick).coerceAtLeast(0)
                    }
                }
                Row(
                    Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryChip(Icons.Filled.Bedtime, if (sleepMin > 0) formatMinutes(sleepMin) else "—",
                        BebekColors.SleepBg, BebekColors.SleepFg, Modifier.weight(1f))
                    SummaryChip(Icons.Filled.LocalDrink, "$feedCount", BebekColors.FeedBg, BebekColors.FeedFg, Modifier.weight(1f))
                    SummaryChip(Icons.Filled.BabyChangingStation, "$diaperCount", BebekColors.DiaperBg, BebekColors.DiaperFg, Modifier.weight(1f))
                }
            }

            // ---- 24 saatlik zaman çizelgesi ----
            if (HomeSection.TIMELINE in visibleSections) item {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    DayTimeline(events, nowTick)
                }
            }

            // ---- Kaka takibi ----
            if (poopLoaded && HomeSection.POOP in visibleSections) {
                item {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        PoopCard(lastPoopAt, nowTick)
                    }
                }
            }

            // ---- Uyuyor kartı (kronometre) ----
            if (sleepingEvent != null) {
                item {
                    val start = runCatching { LocalDateTime.parse(sleepingEvent.at) }.getOrNull()
                    val elapsed = start?.let { minutesBetween(it, nowTick).coerceAtLeast(0) } ?: 0
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        LiveCard(
                            icon = Icons.Filled.Bedtime,
                            title = "${baby.name} uyuyor",
                            subtitle = "${start?.let { hhmm(it) } ?: ""} · ${formatMinutes(elapsed)} oldu",
                            buttonText = "Uyandı",
                            gradient = HeaderGradient,
                            buttonColor = BebekColors.LilacDeep,
                            onStop = { endSleep() }
                        )
                    }
                }
            }

            // ---- Emziriyor kartı (kronometre) ----
            nursing?.let { (start, side) ->
                item {
                    val elapsed = minutesBetween(start, nowTick).coerceAtLeast(0)
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        LiveCard(
                            icon = Icons.Filled.Favorite,
                            title = "Emziriyor ($side)",
                            subtitle = "${hhmm(start)} · ${formatMinutes(elapsed)} oldu",
                            buttonText = "Bitir",
                            gradient = Brush.linearGradient(
                                listOf(BebekColors.NurseFg, Color(0xFFE28BB4))
                            ),
                            buttonColor = BebekColors.NurseFg,
                            onStop = { endNursing() }
                        )
                    }
                }
            }

            // ---- Hızlı kayıt: renkli kartlar ----
            if (HomeSection.QUICK_ACTIONS in visibleSections) item {
                Column(
                    Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QUICK_TYPES.chunked(2).forEach { rowTypes ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowTypes.forEach { type ->
                                val style = eventStyle(type)
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(style.bg)
                                        .clickable {
                                            when {
                                                type == "WAKE" && sleepingEvent != null -> endSleep()
                                                type == "NURSE" && nursing != null -> endNursing()
                                                else -> dialogFor = type
                                            }
                                        }
                                        .padding(vertical = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(style.icon, contentDescription = null, tint = style.fg, modifier = Modifier.size(28.dp))
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            style.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = style.fg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ---- Sonraki uyku önerisi ----
            if (sleepingEvent == null && HomeSection.NEXT_SLEEP in visibleSections) {
                item {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        NextSleepCard(baby, events.firstOrNull { it.type == "WAKE" }?.at, today)
                    }
                }
            }

            // ---- Günün kayıtları ----
            if (HomeSection.RECORDS in visibleSections) {
                item {
                    Text(
                        "Bugünün kayıtları",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
                if (events.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Filled.ChildCare,
                            title = "Bugün henüz kayıt yok",
                            message = "Yukarıdaki hızlı işlemlerden uyku, beslenme veya bez kaydı ekleyebilirsiniz.",
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
                items(events, key = { it.id }) { event ->
                val style = eventStyle(event.type)
                Card(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clickable { editEvent = event },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(style.bg),
                            contentAlignment = Alignment.Center
                        ) { Icon(style.icon, contentDescription = null, tint = style.fg, modifier = Modifier.size(21.dp)) }
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                style.label + if (event.id == sleepingEvent?.id) " · devam ediyor" else "",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val detail = event.detail
                            if (!detail.isNullOrBlank()) {
                                Text(
                                    detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                timeOf(event.at),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(onClick = { scope.launch { repo.deleteEvent(event.id) } }) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = "Sil",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                }
            }
            item {
                Text(
                    "Bir kayda dokunarak saatini ve detayını düzenleyebilirsin.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
    }

    dialogFor?.let { type ->
        if (type == "NURSE") {
            NurseSheet(
                lastSide = lastNurseSide,
                onDismiss = { dialogFor = null },
                onStart = { side -> startNursing(side) },
                onSaveManual = { detail ->
                    scope.launch {
                        repo.addEvent("NURSE", detail)
                        dialogFor = null
                    }
                },
                onSavePump = { detail ->
                    scope.launch {
                        repo.addEvent("PUMP", detail)
                        dialogFor = null
                    }
                }
            )
        } else if (type == "FOOD") {
            FoodSheet(
                recentFoods = recentFoods,
                onDismiss = { dialogFor = null },
                onSave = { detail ->
                    scope.launch {
                        repo.addEvent("FOOD", detail)
                        dialogFor = null
                    }
                }
            )
        } else {
            EventBottomSheet(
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
                onStartTimer = if (type == "SLEEP" && sleepingEvent == null) {
                    {
                        scope.launch {
                            repo.addEvent("SLEEP", null)
                            notifier.cancel(NotifyIds.SLEEP_WINDOW)
                            dialogFor = null
                        }
                    }
                } else null
            )
        }
    }

    editEvent?.let { event ->
        EditEventSheet(
            event = event,
            onDismiss = { editEvent = null },
            onSave = { at, detail ->
                scope.launch {
                    repo.updateEvent(event.id, at, detail)
                    editEvent = null
                }
            },
            onDelete = { scope.launch { repo.deleteEvent(event.id); editEvent = null } },
        )
    }
}

private fun minuteOfDay(at: String): Int? = runCatching {
    val dt = LocalDateTime.parse(at)
    dt.hour * 60 + dt.minute
}.getOrNull()

/** Günün olaylarını 24 saatlik yatay şerit üzerinde gösterir. */
@Composable
private fun DayTimeline(events: List<Event>, now: LocalDateTime) {
    val sleepColor = BebekColors.SleepFg
    val feedColor = BebekColors.FeedFg
    val nurseColor = BebekColors.NurseFg
    val diaperColor = BebekColors.DiaperFg
    val foodColor = BebekColors.WakeFg
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
    val nowColor = MaterialTheme.colorScheme.primary

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Günün akışı", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

            androidx.compose.foundation.Canvas(
                Modifier.fillMaxWidth().height(52.dp)
            ) {
                val w = size.width
                val h = size.height
                val trackTop = h * 0.30f
                val trackH = h * 0.40f
                fun x(min: Int) = (min / 1440f) * w

                // Zemin şeridi
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(0f, trackTop),
                    size = androidx.compose.ui.geometry.Size(w, trackH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2)
                )
                // 6 saatlik kılavuz çizgileri (0-6-12-18-24)
                for (hh in 0..24 step 6) {
                    val gx = x(hh * 60).coerceIn(1f, w - 1f)
                    drawLine(gridColor, Offset(gx, trackTop - 4f), Offset(gx, trackTop + trackH + 4f), strokeWidth = 2f)
                }

                // Uyku blokları
                events.filter { it.type == "SLEEP" }.forEach { e ->
                    val start = minuteOfDay(e.at) ?: return@forEach
                    val dur = if (e.detail == null)
                        minutesBetween(LocalDateTime.parse(e.at), now).coerceAtLeast(1)
                    else parseMinutes(e.detail).coerceAtLeast(5)
                    val end = (start + dur).coerceAtMost(1440)
                    drawRoundRect(
                        color = sleepColor.copy(alpha = 0.55f),
                        topLeft = Offset(x(start), trackTop),
                        size = androidx.compose.ui.geometry.Size((x(end) - x(start)).coerceAtLeast(3f), trackH),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2)
                    )
                }

                // Nokta olaylar
                events.forEach { e ->
                    val c = when (e.type) {
                        "FEED" -> feedColor
                        "NURSE" -> nurseColor
                        "DIAPER" -> diaperColor
                        "FOOD" -> foodColor
                        else -> null
                    } ?: return@forEach
                    val m = minuteOfDay(e.at) ?: return@forEach
                    val cx = x(m).coerceIn(6f, w - 6f)
                    drawCircle(androidx.compose.ui.graphics.Color.White, radius = 9f, center = Offset(cx, trackTop + trackH / 2))
                    drawCircle(c, radius = 6f, center = Offset(cx, trackTop + trackH / 2))
                }

                // "Şimdi" çizgisi
                val nowX = x(now.hour * 60 + now.minute).coerceIn(1f, w - 1f)
                drawLine(nowColor, Offset(nowX, 0f), Offset(nowX, h), strokeWidth = 3f)
                drawCircle(nowColor, radius = 5f, center = Offset(nowX, 2f))
            }

            // Saat etiketleri
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("00", "06", "12", "18", "24").forEach {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Açıklama
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot("🌙 Uyku", sleepColor)
                LegendDot("🍼 Mama", feedColor)
                LegendDot("🧷 Bez", diaperColor)
            }
        }
    }
}

/** Son kakadan bu yana geçen süre + uzun aralıkta nazik kabızlık uyarısı. */
@Composable
private fun PoopCard(lastPoopAt: String?, now: LocalDateTime) {
    val lastDt = lastPoopAt?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
    val mins = lastDt?.let { minutesBetween(it, now).coerceAtLeast(0) }
    val hours = mins?.let { it / 60 }
    // 48 saatten uzun → nazik uyarı (anne sütüyle beslenende normal olabilir)
    val warn = hours != null && hours >= 48

    val bg = if (warn) Color(0xFFFDEEDD) else BebekColors.DiaperBg
    val fg = if (warn) Color(0xFFC2772E) else BebekColors.DiaperFg

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = bg),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.BabyChangingStation,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.size(12.dp))
            Column {
                val text = when {
                    mins == null -> "Henüz kaka kaydı yok"
                    hours!! < 1 -> "Son kaka az önce"
                    hours < 24 -> "Son kaka $hours saat önce"
                    else -> "Son kaka ${hours / 24} gün ${hours % 24} saat önce"
                }
                Text(
                    text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = fg
                )
                if (warn) {
                    Text(
                        "Anne sütüyle beslenen bebeklerde birkaç gün kaka olmaması normal olabilir. " +
                            "Bebek huzursuzsa, karnı şiş/sertse ya da kaka sert/kanlıysa doktoruna danış.",
                        style = MaterialTheme.typography.bodySmall,
                        color = fg.copy(alpha = 0.9f)
                    )
                } else if (mins != null) {
                    Text(
                        "Bez kaydında 💩 Kaka seçince buradan takip edilir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = fg.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.size(4.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SummaryChip(
    icon: ImageVector,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(6.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
private fun LiveCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    buttonText: String,
    gradient: Brush,
    buttonColor: Color,
    onStop: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(gradient)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp)) }
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
            Button(
                onClick = onStop,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = buttonColor
                )
            ) {
                Text(buttonText, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Son "Uyandı" kaydına ve bebeğin ayına göre bir sonraki uyku için
 * önerilen zaman aralığını gösterir (uyanıklık penceresi yaklaşımı).
 */
@Composable
private fun NextSleepCard(baby: Baby, lastWakeAt: String?, today: LocalDate) {
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull() ?: return
    val wakeTime = lastWakeAt?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }

    val ageMonths = birth.monthsUntil(today)
    val window = wakeWindowForAge(ageMonths)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(46.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Schedule, contentDescription = null, tint = BebekColors.SleepFg, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.size(12.dp))
            Column {
                if (wakeTime == null) {
                    Text(
                        "Uyku penceresi: ${window.label}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        "$ageMonths aylık bebekler genelde bu kadar uyanık kalır. Uyanınca ☀️ Uyandı'ya dokun, sonraki uykuyu hesaplayalım.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                } else {
                    val tz = TimeZone.currentSystemDefault()
                    val wakeInstant = wakeTime.toInstant(tz)
                    val from = wakeInstant.plus(window.minMinutes.minutes).toLocalDateTime(tz)
                    val to = wakeInstant.plus(window.maxMinutes.minutes).toLocalDateTime(tz)
                    Text(
                        "Sonraki uyku: ${hhmm(from)} – ${hhmm(to)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        "Son uyanma ${hhmm(wakeTime)} · $ageMonths aylık için pencere ${window.label}. Bebeğin uyku sinyalleri önce gelir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}
