package com.berkeozkul.babylog.ui

import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.togetherWith
import com.berkeozkul.babylog.ui.motion.pressScale
import com.berkeozkul.babylog.ui.motion.dropIn
import com.berkeozkul.babylog.ui.motion.breathe
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.defaultMinSize

import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.selected
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.withStyle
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.live.LiveBackground
import com.berkeozkul.babylog.live.NURSING_PAUSED_KEY
import com.berkeozkul.babylog.voice.rememberSpeechInput
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.model.wakeWindowForAge
import com.berkeozkul.babylog.model.WakeWindowKeys
import com.berkeozkul.babylog.model.WakeWindowResult
import com.berkeozkul.babylog.model.computeWakeWindow
import com.berkeozkul.babylog.model.minutesBetween
import com.berkeozkul.babylog.notify.Notifier
import com.berkeozkul.babylog.notify.NotifyIds
import com.berkeozkul.babylog.notify.NotificationPreferences
import com.berkeozkul.babylog.notify.adjustForQuietHours
import com.berkeozkul.babylog.notify.notificationPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.berkeozkul.babylog.live.DeepLinks
import com.berkeozkul.babylog.live.LiveState
import com.berkeozkul.babylog.live.LiveStatus
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.plus
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.periodUntil
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.plus as plusInstant
import kotlin.time.Duration.Companion.minutes

private val DayBackground: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.background
internal val DaySurface: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.surface
private val DaySegment: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.surfaceSubtle
private val DayOutline: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.border
internal val DayInk: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.textStrong
private val DayMuted: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.textMuted
private val DayTeal: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.action
private val DaySleep: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.sleep
private val DayNurse: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.nurse
private val DayFeed: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.feed
private val DayDiaper: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.diaper
private val DayHealth: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.health

private const val DAY_NURSING_KEY = "nursing_active"

/** Widget'ın boş durumu ("İlk kaydı ekleyin") hızlı ekle menüsünü açar. */
internal object QuickAddRequest { var tick by mutableStateOf(0) }
private fun medDetail(d: com.berkeozkul.babylog.model.MedDose) =
    listOfNotNull(d.name, d.dose.ifBlank { null }, "her ${d.intervalHours} sa", if (d.remind) null else "sessiz").joinToString(" · ")
private val FAB_TYPES = listOf("TEMP", "MED", "GROWTH", "PUMP", "FOOD", "NOTE")
private val DAY_EVENT_TYPES = setOf("WAKE", "SLEEP", "NURSE", "FEED", "FOOD", "DIAPER", "TEMP", "PUMP", "MED", "SYMPTOM", "NOTE", "GROWTH", "MEMORY")


private fun dayAge(birthDate: String, today: LocalDate): String {
    val birth = runCatching { LocalDate.parse(birthDate) }.getOrNull() ?: return ""
    val age = birth.periodUntil(today)
    return buildList {
        if (age.years > 0) add("${age.years} yaş")
        if (age.months > 0) add("${age.months} ay")
        add("${age.days} gün")
    }.joinToString(" ")
}

internal fun daySecondsBetween(start: LocalDateTime, end: LocalDateTime): Long {
    val zone = TimeZone.currentSystemDefault()
    return (end.toInstant(zone) - start.toInstant(zone)).inWholeSeconds.coerceAtLeast(0)
}

private fun dayTimer(seconds: Long): String =
    "${seconds / 3600}:${((seconds % 3600) / 60).toString().padStart(2, '0')}:${(seconds % 60).toString().padStart(2, '0')}"


@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TodayDayScreen(
    repo: Repository,
    baby: Baby,
    notifier: Notifier,
    modifier: Modifier = Modifier,
    onOpenProfile: () -> Unit = {},
    onOpenAssistant: () -> Unit = {},
    onOpenMemories: () -> Unit = {},
    onOpenSounds: () -> Unit = {},
    onOpenShift: () -> Unit = {},
    onOpenExplore: () -> Unit = {},
    onOpenWakeSettings: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val haptics = com.berkeozkul.babylog.ui.motion.rememberHaptics()
    val today = Repository.today()
    val allEvents by repo.eventsForDay(today).collectAsState(initial = emptyList())
    val events = allEvents.filter { it.type in DAY_EVENT_TYPES }
    var selectedAnalysis by remember { mutableStateOf(false) }
    var dialogFor by remember { mutableStateOf<String?>(null) }
    var quickBarTypes by remember { mutableStateOf(DEFAULT_QUICK_BAR) }
    LaunchedEffect(repo) { quickBarTypes = repo.quickBar() }
    var editEvent by remember { mutableStateOf<Event?>(null) }
    var editGrowth by remember { mutableStateOf<com.berkeozkul.babylog.db.Growth?>(null) }
    var deletedEvent by remember { mutableStateOf<Event?>(null) }
    var notificationPrefs by remember { mutableStateOf(NotificationPreferences()) }
    var nursing by remember { mutableStateOf<Pair<LocalDateTime, String>?>(null) }
    var nursingPausedAt by remember { mutableStateOf<LocalDateTime?>(null) }
    var pump by remember { mutableStateOf<Pair<LocalDateTime, Int>?>(null) }
    var pumpDoneMin by remember { mutableStateOf<Int?>(null) }
    var lastNurseSide by remember { mutableStateOf<String?>(null) }
    var recentFoods by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }

    // Gece yarısını geçen uyku da sürsün: dünün kayıtlarına da bak.
    val yesterdayEvents by repo.eventsForDay(today.minus(DatePeriod(days = 1))).collectAsState(initial = emptyList())
    val lastSleepOrWake = (allEvents + yesterdayEvents).filter { it.type == "SLEEP" || it.type == "WAKE" }.maxByOrNull { it.at }
    val sleepingEvent = lastSleepOrWake?.takeIf { it.type == "SLEEP" && it.detail == null }
    // Nini önerisi: son süt ve miktarı. Üçüncü alan: 2 saati geçtiyse + yanında balon.
    var lastFeed by remember { mutableStateOf<Event?>(null) }
    var lastNurseAt by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(allEvents.size) { lastFeed = repo.lastEventOfType("FEED"); lastNurseAt = repo.lastEventOfType("NURSE")?.at }
    val feedSuggestion: Triple<String, Int, Boolean>? = lastFeed?.let { e ->
        val ml = Regex("(\\d+)\\s*ml").find(e.detail ?: "")?.groupValues?.get(1)?.toIntOrNull() ?: return@let null
        val at = runCatching { LocalDateTime.parse(e.at) }.getOrNull() ?: return@let null
        // Son beslenme emzirmeyse onu say: emzirdikten hemen sonra "süt zamanı" denmesin.
        val nurseAt = lastNurseAt?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        val lastAny = if (nurseAt != null && nurseAt > at) nurseAt else at
        val mins = (daySecondsBetween(lastAny, Repository.now()) / 60).toInt().coerceAtLeast(0)
        val ago = if (mins >= 60) "${mins / 60} sa ${mins % 60} dk" else "$mins dk"
        val what = if (lastAny == nurseAt) "son beslenme" else "son süt"
        Triple("Nini öneriyor · $what $ago önce", ml, mins >= 120 && nursing == null)
    }
    var now by remember { mutableStateOf(Repository.now()) }
    val wakeEvent = lastSleepOrWake?.takeIf { it.type == "WAKE" }
    var wakeResult by remember { mutableStateOf<WakeWindowResult?>(null) }
    var wakeOffset by remember { mutableStateOf(0) }
    var explainWake by remember { mutableStateOf(false) }
    var wwShow by remember { mutableStateOf(true) }
    var stripList by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { stripList = repo.getSetting("home_strip_list") == "true" }
    LaunchedEffect(explainWake, LiveBackground.tick) { wwShow = repo.wakeWindowShown() }
    var switchingBaby by remember { mutableStateOf(false) }
    val ageMonths = runCatching { LocalDate.parse(baby.birthDate).monthsUntil(today) }.getOrDefault(0)

    suspend fun loadWakeWindow(): WakeWindowResult? {
        val wakeAt = wakeEvent?.let { runCatching { LocalDateTime.parse(it.at) }.getOrNull() } ?: return null
        wakeOffset = repo.wakeOffsetToday()
        return computeWakeWindow(
            wakeAt, ageMonths, repo.eventsSince(today.minus(DatePeriod(days = 7)).toString()),
            repo.getSetting(WakeWindowKeys.MODE) ?: "personal",
            repo.getSetting(WakeWindowKeys.CUSTOM)?.toIntOrNull() ?: 105, wakeOffset,
        )
    }
    LaunchedEffect(wakeEvent?.id, wakeEvent?.at) {
        wakeResult = loadWakeWindow()
        while (wakeResult != null) { now = Repository.now(); delay(30_000) }
    }

    LaunchedEffect(Unit) { notificationPrefs = repo.notificationPreferences() }
    // Emzirme durumu ayarlarda; kilit ekranından yapılan değişikliklerde (tick) yeniden oku.
    LaunchedEffect(LiveBackground.tick) {
        nursing = repo.getSetting(DAY_NURSING_KEY)?.takeIf(String::isNotBlank)?.split("|")?.takeIf { it.size == 2 }?.let { parts ->
            runCatching { LocalDateTime.parse(parts[0]) }.getOrNull()?.let { it to parts[1] }
        }
        nursingPausedAt = repo.getSetting(NURSING_PAUSED_KEY)?.takeIf(String::isNotBlank)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        pump = repo.getSetting(com.berkeozkul.babylog.live.PUMP_KEY)?.takeIf(String::isNotBlank)?.split("|")?.takeIf { it.size == 2 }?.let { p ->
            runCatching { LocalDateTime.parse(p[0]) }.getOrNull()?.let { it to (p[1].toIntOrNull() ?: 15) }
        }
    }
    LaunchedEffect(sleepingEvent?.id, nursing, pump) {
        now = Repository.now()
        while (sleepingEvent != null || nursing != null || pump != null) {
            delay(1_000)
            now = Repository.now()
        }
    }
    LaunchedEffect(dialogFor) {
        if (dialogFor == "NURSE") {
            lastNurseSide = com.berkeozkul.babylog.live.nurseEndSide(repo.lastEventOfType("NURSE")?.detail)
        }
        if (dialogFor == "FOOD") {
            recentFoods = repo.eventsSince(today.minus(DatePeriod(days = 3)).toString())
                .filter { it.type == "FOOD" }
                .groupBy { it.detail?.substringBefore("·")?.trim() ?: "?" }
                .map { (name, list) -> name to list.map { it.at.take(10) }.distinct().size }
        }
    }

    fun scheduleSleepReminder() {
        scope.launch {
            val r = loadWakeWindow() ?: return@launch
            wakeResult = r
            scheduleWakeWindowReminder(repo, notifier, baby.name, r)
        }
    }

    fun endSleep() {
        sleepingEvent ?: return
        // Kilit ekranıyla aynı yol: 5 sn özet + "Geri al" canlı etkinlikte görünür.
        scope.launch { LiveBackground.handle(repo, "wake"); scheduleSleepReminder() }
    }

    fun startPump(targetMin: Int) {
        scope.launch {
            val started = Repository.now()
            repo.setSetting(com.berkeozkul.babylog.live.PUMP_KEY, "$started|$targetMin")
            pump = started to targetMin
            dialogFor = null
        }
    }

    /** Sağma bitti: süreyi tut, ml girişi için Sağım sayfasını aç. */
    fun endPump() {
        val p = pump ?: return
        scope.launch {
            pumpDoneMin = (daySecondsBetween(p.first, Repository.now()) / 60).toInt().coerceAtLeast(1)
            repo.setSetting(com.berkeozkul.babylog.live.PUMP_KEY, "")
            pump = null
            dialogFor = "PUMP"
        }
    }

    var editNursingStart by remember { mutableStateOf(false) }
    /** Süren emzirmenin başlangıç saatini değiştirir; taraf süreleri henüz bölünmediyse onları da kaydırır. */
    fun setNursingStart(newStart: LocalDateTime) {
        val cur = nursing ?: return
        scope.launch {
            repo.setSetting(DAY_NURSING_KEY, "$newStart|${cur.second}")
            val sides = com.berkeozkul.babylog.live.NursingSides.read(repo, cur.first)
            val tz = TimeZone.currentSystemDefault()
            val deltaSec = (cur.first.toInstant(tz).toEpochMilliseconds() - newStart.toInstant(tz).toEpochMilliseconds()) / 1000
            val updated = if (sides.segStart == cur.first || (sides.sol == 0L && sides.sag == 0L)) {
                // Taraf değişmemiş: süren taraf yeni başlangıçtan saysın.
                sides.copy(segStart = newStart)
            } else {
                // Taraf değişmiş: kayan süre ilk memeye eklenir/çıkarılır (genelde şu ankinin tersi).
                val first = if (cur.second == "Sol") "Sağ" else "Sol"
                val firstSec = (sides.of(first) + deltaSec).coerceAtLeast(0)
                if (first == "Sol") sides.copy(sol = firstSec) else sides.copy(sag = firstSec)
            }
            repo.setSetting(com.berkeozkul.babylog.live.NURSING_SIDES_KEY, updated.encode())
            nursing = newStart to cur.second
            LiveBackground.refresh()
        }
    }
    fun startNursing(side: String) {
        scope.launch {
            val started = Repository.now()
            repo.setSetting(DAY_NURSING_KEY, "$started|$side")
            repo.setSetting(NURSING_PAUSED_KEY, "")
            repo.setSetting(com.berkeozkul.babylog.live.NURSING_SIDES_KEY, com.berkeozkul.babylog.live.NursingSides(0, 0, started).encode())
            notifier.cancel(NotifyIds.SLEEP_WINDOW)
            nursingPausedAt = null
            nursing = started to side
            dialogFor = null
        }
    }

    // Ekranı anında güncelle; kayıt ve kilit ekranı arkadan gelir.
    var showFeedAlarm by remember { mutableStateOf(false) }
    fun endNursing() { nursing = null; nursingPausedAt = null; showFeedAlarm = true; scope.launch { LiveBackground.handle(repo, "nurse_end") } }
    fun switchNursingSide(side: String) { nursing = nursing?.let { it.first to side }; scope.launch { LiveBackground.handle(repo, if (side == "Sol") "nurse_left" else "nurse_right") } }
    fun toggleNursingPause() { scope.launch { LiveBackground.handle(repo, "nurse_pause") } }

    // Yeni özellikler: ilaç sayacı, fark ettiklerimiz, gelişim dönemi
    val medEvents by remember(repo) { repo.eventsOfType("MED", 40) }.collectAsState(initial = emptyList())
    var medSkips by remember { mutableStateOf(emptySet<String>()) }
    var earlyDose by remember { mutableStateOf<com.berkeozkul.babylog.model.MedDose?>(null) }
    val medDoses = com.berkeozkul.babylog.model.activeMedDoses(medEvents, now).filter { "${it.name}|${it.at}" !in medSkips }
    var insights by remember { mutableStateOf(emptyList<com.berkeozkul.babylog.model.Insight>()) }
    var insightDays by remember { mutableStateOf(5) }
    var hiddenInsight by remember { mutableStateOf<com.berkeozkul.babylog.model.Insight?>(null) }
    var showPhases by remember { mutableStateOf(false) }
    var showDev by remember { mutableStateOf(false) }
    val birth = remember(baby.birthDate) { runCatching { LocalDate.parse(baby.birthDate) }.getOrNull() }
    LaunchedEffect(allEvents.size, hiddenInsight) {
        val recent = repo.eventsSince(today.minus(DatePeriod(days = 14)).toString())
        insightDays = com.berkeozkul.babylog.model.recordedDays(recent)
        insights = com.berkeozkul.babylog.model.patternInsights(recent, today, ageMonths).filter { ins ->
            val hid = repo.getSetting("insight_hide_${ins.id}")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            hid == null || hid < today.minus(DatePeriod(days = 7))
        }
        medSkips = repo.getSetting("med_skips")?.split("\n")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
    }
    // Beslenme hatırlatması: her beslenme kaydında / emzirme bitince yeniden planlanır
    LaunchedEffect(allEvents.size, nursing) {
        com.berkeozkul.babylog.notify.FeedReminder.reschedule(repo, notifier, baby.name)
    }
    // Sonraki doz hatırlatması
    LaunchedEffect(medEvents.firstOrNull()?.id) {
        if (repo.getSetting("notification_med")?.toBooleanStrictOrNull() == false) return@LaunchedEffect
        com.berkeozkul.babylog.model.activeMedDoses(medEvents, Repository.now()).forEach { d ->
            val id = "med_${d.name.lowercase().filter { it.isLetterOrDigit() }}"
            if (!d.remind || d.nextAt <= Repository.now()) return@forEach
            notifier.schedule(
                id, "${d.name.substringBefore(" ")} sonraki doz zamanı",
                "${baby.name} · son doz ${sheetTime(d.at)}${if (d.dose.isNotBlank()) " (${d.dose})" else ""}. Aralık ${d.intervalHours} saat doldu.",
                d.nextAt.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds(),
                category = com.berkeozkul.babylog.notify.NotifyCategory.MED,
                payload = medDetail(d),
            )
        }
    }
    fun giveDose(d: com.berkeozkul.babylog.model.MedDose) {
        scope.launch { repo.addEvent("MED", medDetail(d)) }
    }

    // Nöbet planı + devir teslim
    var shiftPlan by remember { mutableStateOf<com.berkeozkul.babylog.model.ShiftPlan?>(null) }
    var handover by remember { mutableStateOf(false) }
    var handoverEvents by remember { mutableStateOf(emptyList<Event>()) }
    var shiftNight by remember { mutableStateOf(emptyList<com.berkeozkul.babylog.model.NightBlock>()) }
    LaunchedEffect(allEvents.size, now.hour) {
        Members.load(repo)
        shiftPlan = com.berkeozkul.babylog.model.ShiftPlan.decode(repo.getSetting(com.berkeozkul.babylog.model.ShiftPlan.KEY))
        shiftNight = shiftPlan?.let { repo.nightBlocks(it, nightDateFor(it.night, Repository.now())) }.orEmpty()
    }
    LaunchedEffect(shiftPlan, shiftNight, now.hour) {
        val p = shiftPlan ?: return@LaunchedEffect notifier.cancel("shift_handover")
        if (!p.notify) return@LaunchedEffect notifier.cancel("shift_handover")
        val n = Repository.now()
        val duty = dutyNow(p, nightDateFor(p.night, n), shiftNight, n)
        val owner = duty.who
        val at = duty.until.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds() - 10 * 60_000L
        val to = p.names.getOrElse(1 - owner) { "" }
        notifier.schedule(
            "shift_handover", "Nöbet 10 dk sonra $to'da",
            "${p.names.getOrElse(owner) { "" }}'ten devir: özeti görmek için dokunun.", at,
        )
    }
    LaunchedEffect(handover) {
        if (handover) handoverEvents = repo.eventsSince(today.minus(DatePeriod(days = 1)).toString()).sortedByDescending { it.at }
    }

    // Kilit ekranı / Dynamic Island / Android canlı bildirim
    val awakeLive = sleepingEvent == null && nursing == null && wakeResult != null &&
        minutesBetween(wakeResult!!.wakeAt, now) < 8 * 60
    var liveInitial by remember { mutableStateOf(true) }
    var avgSleepMin by remember { mutableStateOf(0) }
    LaunchedEffect(sleepingEvent?.id) {
        val sleeps = repo.eventsSince(today.minus(DatePeriod(days = 7)).toString())
            .filter { it.type == "SLEEP" }.map { parseMinutes(it.detail) }.filter { it > 0 }
        avgSleepMin = if (sleeps.isEmpty()) 0 else sleeps.average().toInt()
    }
    // Android bildirimindeki ilerleme çubuğu canlı sayaç değil; dakikada bir tazele
    var liveState by remember { mutableStateOf<LiveState?>(null) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); liveState?.let { com.berkeozkul.babylog.live.LiveHub.publish(it.babyName, it) } } }
    LaunchedEffect(sleepingEvent?.id, nursing, nursingPausedAt, pump, wakeResult, awakeLive, baby.name, avgSleepMin) {
        fun ms(t: LocalDateTime) = t.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
        fun hm(t: LocalDateTime) = "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
        val state = when {
            sleepingEvent != null -> runCatching { LocalDateTime.parse(sleepingEvent.at) }.getOrNull()?.let {
                LiveState(
                    LiveState.Kind.SLEEP, baby.name, ms(it),
                    note = if (avgSleepMin > 0) "ortalama ${formatMinutes(avgSleepMin)}" else null,
                    windowEndMs = if (avgSleepMin > 0) ms(it) + avgSleepMin * 60_000L else null,
                )
            }
            nursing != null -> {
                // Kilit ekranı kartındaki taraf kutuları için: "sides:solSn|sağSn|segmentBaşıMs"
                val sides = com.berkeozkul.babylog.live.NursingSides.read(repo, nursing!!.first)
                LiveState(
                    LiveState.Kind.NURSE, baby.name, ms(nursing!!.first), side = nursing!!.second,
                    pausedElapsedMs = nursingPausedAt?.let { ms(it) - ms(nursing!!.first) },
                    note = "sides:${sides.sol}|${sides.sag}|${ms(sides.segStart)}",
                )
            }
            pump != null -> LiveState(
                LiveState.Kind.PUMP, baby.name, ms(pump!!.first), targetMs = pump!!.second * 60_000L,
                note = "Hedef ${formatMinutes(pump!!.second)}",
            )
            awakeLive -> wakeResult!!.let {
                LiveState(
                    LiveState.Kind.AWAKE, baby.name, ms(it.wakeAt), hm(it.start), hm(it.end),
                    windowStartMs = ms(it.start), windowEndMs = ms(it.end),
                )
            }
            else -> null
        }
        liveState = state
        LiveBackground.lastState = state
        com.berkeozkul.babylog.live.LiveHub.publish(baby.name, state)
        // İlk değerler yüklenirken (olaylar henüz gelmemişken) yayın yapma
        if (allEvents.isEmpty() && state == null) return@LaunchedEffect
        com.berkeozkul.babylog.live.LivePush.broadcast(repo, state, liveInitial)
        liveInitial = false
    }
    // Sesle kayıt sonrası onay / hata bildirimi: (metin, kalın kısım, düğme, eylem)
    data class VoiceToast(val bold: String, val rest: String, val action: String, val nini: NiniState = NiniState.NOD, val undo: (() -> Unit)? = null, val run: () -> Unit)
    var voiceToast by remember { mutableStateOf<VoiceToast?>(null) }
    fun showVoice(t: VoiceToast) { voiceToast = t; scope.launch { delay(8_000); if (voiceToast == t) voiceToast = null } }
    suspend fun addAndConfirm(type: String, detail: String?, label: String) {
        val first = repo.lastEventOfType(type) == null
        // Bu ekran kendi (daha zengin) Nini onayını gösterir; genel bildirim susar.
        com.berkeozkul.babylog.data.RecordBus.quietly { repo.addEvent(type, detail) }
        haptics.record()
        val added = repo.lastEventOfType(type)
        val d = detail.orEmpty().lowercase()
        var extra = ""
        val ns = when {
            first -> NiniState.CELEBRATE
            type == "TEMP" -> {
                val v = Regex("""\d+[.,]\d""").find(d)?.value?.replace(',', '.')?.toDoubleOrNull()
                if (v != null && v >= 38.0) NiniState.RETREAT else NiniState.CALM
            }
            type == "FOOD" -> NiniState.SPOON
            type == "VACCINE" -> NiniState.BRAVE
            type == "MED" -> NiniState.NOD
            type == "SYMPTOM" && ("diş" in d) -> NiniState.TEETHING
            type == "SYMPTOM" && ("gaz" in d || "huzursuz" in d || "kolik" in d) -> { extra = " · Keşfet'te sakinleştirme önerileri var"; NiniState.ROCK }
            type == "DIAPER" || type == "PEE" || type == "POOP" -> {
                val today = Repository.today().toString()
                val n = repo.eventsOfType(type, 60).first().count { e -> e.at.startsWith(today) }
                extra = " · bugün $n."; NiniState.DIAPER
            }
            else -> NiniState.NOD
        }
        val nowMs = Clock.System.now().toEpochMilliseconds()
        val prevFoods = if (type == "FOOD") repo.eventsOfType("FOOD", 300).first().count { e -> e.detail == detail } else 0
        val undo = { scope.launch { added?.let { repo.deleteEvent(it.id) }; voiceToast = null }; Unit }
        if (type == "FOOD" && !detail.isNullOrBlank() && prevFoods <= 1) {
            showVoice(VoiceToast(label, " · yeni besin", "3 gün izle", NiniState.SPOON, undo) {
                (1..3).forEach { i -> notifier.schedule("allergy_${added?.id}_$i", "Alerji takibi · $i. gün", "${baby.name}: $detail sonrası kızarıklık, kusma, ishal var mı?", nowMs + i * 86_400_000L) }
                voiceToast = null
            }); return
        }
        if (type == "VACCINE") {
            showVoice(VoiceToast(label, " · aşı sonrası", "Ateş hatırlat", NiniState.BRAVE, undo) {
                listOf(6, 12, 24).forEach { h -> notifier.schedule("vacfever_${added?.id}_$h", "Aşı sonrası ateş ölçümü", "${baby.name} için ateşi ölçmeyi unutmayın.", nowMs + h * 3_600_000L) }
                voiceToast = null
            }); return
        }
        showVoice(VoiceToast(label, " · ${sheetTime(Repository.now())}$extra", "Geri al", ns) { scope.launch { added?.let { repo.deleteEvent(it.id) }; voiceToast = null } })
    }
    var voiceOpen by remember { mutableStateOf(false) }
    var voiceDenied: () -> Boolean = { false }
    var voiceStage by remember { mutableStateOf(VoiceStage.IDLE) }
    var voiceSaid by remember { mutableStateOf("") }
    var voiceParse by remember { mutableStateOf<VoiceParse?>(null) }
    var voiceEdit by remember { mutableStateOf<Int?>(null) }
    val speech = rememberSpeechInput { text ->
        if (voiceOpen) {
            if (text.isNullOrBlank()) voiceStage = if (voiceDenied()) VoiceStage.NO_PERMISSION else { voiceSaid = ""; voiceParse = VoiceParse(emptyList(), false); VoiceStage.RESULT }
            else scope.launch { voiceSaid = text; voiceParse = smartVoiceParse(repo, text); voiceStage = VoiceStage.RESULT }
        } else if (text != null) DeepLinks.pending = "voice_text:$text"
        else showVoice(VoiceToast("", "Ses anlaşılamadı · mikrofon/konuşma izni açık mı?", "Tamam") { voiceToast = null })
    }
    voiceDenied = { speech.denied }
    fun openVoice() { voiceOpen = true; voiceParse = null; voiceSaid = ""; voiceStage = VoiceStage.LISTENING; speech.start() }
    /** Anlaşılan kayıtları kaydeder; 8 sn "Geri al". Tek eylem (uyudu, emzirme başlat…) mevcut akıştan geçer. */
    fun saveVoice(recs: List<VoiceRecord>) {
        val action = recs.firstOrNull { it.action != null }?.action
        if (action != null) DeepLinks.pending = action
        val plain = recs.filter { it.action == null && it.options.isEmpty() }
        if (plain.isEmpty()) return
        scope.launch {
            val ids = mutableListOf<Long>()
            val tz = kotlinx.datetime.TimeZone.currentSystemDefault()
            fun atOf(r: VoiceRecord) = kotlinx.datetime.Instant.fromEpochMilliseconds(Repository.now().toInstant(tz).toEpochMilliseconds() - r.minutesAgo * 60_000L).toLocalDateTime(tz)
            plain.forEach { r ->
                // Saatli uyku: o saatte başlat / o saatte bitir.
                if (r.type == "SLEEP" && r.detail == null) {
                    val open = repo.eventsSince(today.minus(DatePeriod(days = 2)).toString()).filter { it.type == "SLEEP" || it.type == "WAKE" }.maxByOrNull { it.at }
                    if (open?.type == "SLEEP" && open.detail == null) return@forEach
                    EventClock.set(atOf(r)); repo.addEvent("SLEEP", null)
                    repo.lastEventOfType("SLEEP")?.let { ids += it.id }
                    notifier.cancel(NotifyIds.SLEEP_WINDOW); LiveBackground.refresh()
                    return@forEach
                }
                if (r.type == "WAKE") {
                    val open = repo.eventsSince(today.minus(DatePeriod(days = 2)).toString()).filter { it.type == "SLEEP" || it.type == "WAKE" }.maxByOrNull { it.at }
                        ?.takeIf { it.type == "SLEEP" && it.detail == null }
                    val end = atOf(r)
                    val start = open?.let { runCatching { LocalDateTime.parse(it.at) }.getOrNull() }
                    val mins = start?.let { ((end.toInstant(tz).toEpochMilliseconds() - it.toInstant(tz).toEpochMilliseconds()) / 60_000).toInt() }?.takeIf { it > 0 }
                    if (open != null && mins != null) repo.updateEventDetail(open.id, formatMinutes(mins))
                    EventClock.set(end); repo.addEvent("WAKE", mins?.let { "Uyku: ${formatMinutes(it)}" })
                    repo.lastEventOfType("WAKE")?.let { ids += it.id }
                    LiveBackground.refresh(); scheduleSleepReminder()
                    return@forEach
                }
                if (r.minutesAgo > 0) EventClock.set(kotlinx.datetime.Instant.fromEpochMilliseconds(Repository.now().toInstant(tz).toEpochMilliseconds() - r.minutesAgo * 60_000L).toLocalDateTime(tz))
                com.berkeozkul.babylog.data.RecordBus.quietly { repo.addEvent(r.type, r.detail) }
                repo.lastEventOfType(r.type)?.let { ids += it.id }
            }
            haptics.record()
            showVoice(VoiceToast(if (ids.size == 1) "Kayıt eklendi" else "${ids.size} kayıt eklendi", " · ${plain.joinToString(", ") { it.title }}", "Geri al") {
                scope.launch { ids.forEach { repo.deleteEvent(it) }; voiceToast = null }
            })
        }
    }
    // Bas-konuş: belirsiz değilse doğrudan kaydet, belirsizse paneli sonuçla aç.
    LaunchedEffect(VoiceRequest.pttText) {
        val said = VoiceRequest.pttText ?: return@LaunchedEffect
        VoiceRequest.pttText = null
        val p = smartVoiceParse(repo, said)
        if (p.records.isEmpty()) { scope.launch { haptics.error() }; showVoice(VoiceToast("", "“$said” anlaşılamadı", "Tekrar") { openVoice(); voiceToast = null }); return@LaunchedEffect }
        if (p.records.any { it.options.isNotEmpty() }) { voiceSaid = said; voiceParse = p; voiceStage = VoiceStage.RESULT; voiceOpen = true }
        else saveVoice(p.records)
    }
    LaunchedEffect(VoiceRequest.pending) { if (VoiceRequest.pending) { VoiceRequest.pending = false; openVoice() } }
    // Hızlı satır: son formül miktarı ve son emzirme tarafı (bugünle sınırlı değil)
    val quickRecent by produceState<Pair<Int?, String?>>(null to null, events.size) {
        val ev = repo.eventsSince(today.minus(DatePeriod(days = 30)).toString()).sortedByDescending { it.at }
        val ml = ev.firstOrNull { it.type == "FEED" }?.detail?.let { Regex("(\\d+)\\s*ml").find(it)?.groupValues?.get(1)?.toIntOrNull() }
        val side = com.berkeozkul.babylog.live.nurseEndSide(ev.firstOrNull { it.type == "NURSE" }?.detail)
        value = ml to side
    }
    val pendingLink = DeepLinks.pending
    LaunchedEffect(pendingLink) {
        val link = pendingLink ?: return@LaunchedEffect
        DeepLinks.pending = null
        val action = if (link.startsWith("voice_text:")) {
            val said = link.removePrefix("voice_text:")
            // Siri / kısayol: yapay zekâ (varsa) birden çok kaydı ve saati anlar.
            val p = smartVoiceParse(repo, said)
            if (p.records.isNotEmpty() && p.records.none { it.options.isNotEmpty() } && (p.records.size > 1 || p.records[0].action == null)) {
                saveVoice(p.records); return@LaunchedEffect
            }
            p.records.firstOrNull()?.action ?: parseVoiceCommand(said) ?: run {
                showVoice(VoiceToast("", "“$said” anlaşılamadı · örn. “kaka yaptı”, “120 ml mama”", "Tamam") { voiceToast = null })
                return@LaunchedEffect
            }
        } else link
        when (action) {
            "sleep" -> if (sleepingEvent == null) { repo.addEvent("SLEEP", null); notifier.cancel(NotifyIds.SLEEP_WINDOW) }
            "wake" -> endSleep()
            "edit_sleep" -> sleepingEvent?.let { editEvent = it }
            "nurse_end" -> endNursing()
            "nurse_pause" -> toggleNursingPause()
            "nurse_left" -> switchNursingSide("Sol")
            "nurse_right" -> switchNursingSide("Sağ")
            "pump_end" -> endPump()
            "quick" -> QuickAddRequest.tick++
            "handover" -> if (shiftPlan != null) handover = true
            "listen" -> openVoice()
            "voice_nurse_left", "voice_nurse_right" -> {
                val side = if (action.endsWith("left")) "Sol" else "Sağ"
                if (nursing != null) showVoice(VoiceToast("", "Emzirme zaten sürüyor · “Emzirme bitti” mi demek istediniz?", "Bitir") { endNursing(); voiceToast = null })
                else {
                    startNursing(side)
                    showVoice(VoiceToast("$side emzirme başladı", " · ${sheetTime(Repository.now())}", "Geri al") {
                        scope.launch { repo.setSetting(DAY_NURSING_KEY, ""); nursing = null; voiceToast = null }
                    })
                }
            }
            "voice_nurse_end" -> if (nursing == null) showVoice(VoiceToast("", "Şu an süren bir emzirme yok", "Başlat") { dialogFor = "NURSE"; voiceToast = null })
                else { endNursing(); showVoice(VoiceToast("Emzirme bitti", " · ${sheetTime(Repository.now())}", "Tamam") { voiceToast = null }) }
            "voice_sleep" -> if (sleepingEvent != null) showVoice(VoiceToast("", "${baby.name} zaten uyuyor · “Uyandı” mı demek istediniz?", "Uyandı") { endSleep(); voiceToast = null })
                else { addAndConfirm("SLEEP", null, "Uyku başladı"); notifier.cancel(NotifyIds.SLEEP_WINDOW) }
            "voice_wake" -> if (sleepingEvent == null) showVoice(VoiceToast("", "${baby.name} zaten uyanık · “Bebek uyudu” mu demek istediniz?", "Uyudu") { scope.launch { repo.addEvent("SLEEP", null) }; voiceToast = null })
                else { endSleep(); showVoice(VoiceToast("Uyandı", " · ${sheetTime(Repository.now())}", "Tamam") { voiceToast = null }) }
            "voice_diaper_wet", "voice_pee" -> addAndConfirm("DIAPER", "Çiş", "Bez · çiş")
            "voice_diaper_dirty", "voice_poop" -> addAndConfirm("DIAPER", "Kaka", "Bez · kaka")
            "voice_diaper_both" -> addAndConfirm("DIAPER", "Çiş + kaka", "Bez · çiş + kaka")
            "voice_diaper_dry" -> addAndConfirm("DIAPER", "Kuru", "Bez · kuru")
            "voice_feed" -> showVoice(VoiceToast("", "Mama miktarı anlaşılamadı · uygulamada tamamlayın", "Aç") { dialogFor = "FEED"; voiceToast = null })
            else -> if (action.startsWith("voice_temp_")) {
                val d = action.removePrefix("voice_temp_").toDoubleOrNull()
                if (d == null) dialogFor = "TEMP"
                else {
                    val txt = ((d * 10).toInt() / 10.0).toString().replace('.', ',')
                    addAndConfirm("TEMP", "$txt °C", "Ateş $txt °C")
                }
            } else if (action.startsWith("voice_feed_")) {
                val ml = action.removePrefix("voice_feed_").toIntOrNull()
                if (ml == null || ml <= 0) showVoice(VoiceToast("", "Mama miktarı anlaşılamadı · uygulamada tamamlayın", "Aç") { dialogFor = "FEED"; voiceToast = null })
                else addAndConfirm("FEED", "$ml ml", "Mama $ml ml")
            } else action.uppercase().takeIf { it in DAY_EVENT_TYPES }?.let { dialogFor = it }
        }
    }

    var showHistory by remember { mutableStateOf(false) }
    var showFamily by remember { mutableStateOf(false) }
    var showMilk by remember { mutableStateOf(false) }
    var leftover by remember { mutableStateOf<MilkUse?>(null) }
    var milkEditing by remember { mutableStateOf(false) }
    var openSleep by remember { mutableStateOf<Event?>(null) }
    var rawEditId by remember { mutableStateOf<Long?>(null) }
    var milkDetail by remember { mutableStateOf<Pair<Event, MilkUse>?>(null) }
    val milkBags by repo.milkBags().collectAsState(initial = emptyList())
    var viewDay by remember { mutableStateOf<LocalDate?>(null) }
    var viewFilter by remember { mutableStateOf(HISTORY_FILTERS.keys.toSet()) }
    var viewFilterOpen by remember { mutableStateOf(false) }
    var viewWho by remember { mutableStateOf(EVERYONE) }
    var pastType by remember { mutableStateOf<String?>(null) }
    val growthAll by repo.growth().collectAsState(initial = emptyList())
    val me = myAuthorName(repo)
    var addToPast by remember { mutableStateOf(false) }
    var pastTick by remember { mutableStateOf(0) }
    val pastEvents by produceState(emptyList<Event>(), viewDay, pastTick) {
        value = viewDay?.let { d -> repo.eventsSince("${d}T00:00").filter { it.at <= "${d}T23:59:59" } }.orEmpty()
    }
    if (showFeedAlarm) FeedAlarmSheet(repo, notifier) { showFeedAlarm = false }
    val backMod = com.berkeozkul.babylog.ui.motion.rememberBackEnter(showMilk || showFamily || showHistory || showDev || (showPhases && birth != null))
    if (showMilk) {
        com.berkeozkul.babylog.ui.motion.PageEnter { MilkStockPage(repo, onBack = { showMilk = false }, modifier = modifier) }
        return
    }
    if (showFamily) {
        com.berkeozkul.babylog.ui.motion.PageEnter { FamilyActivityScreen(repo, onBack = { showFamily = false }, modifier = modifier) }
        return
    }
    if (showHistory) {
        com.berkeozkul.babylog.ui.motion.PageEnter { HistoryPage(repo, baby, onBack = { showHistory = false }, modifier = modifier) }
        return
    }
    viewDay?.let { vd ->
        if (addToPast) AddToDaySheet(vd, pastType, onDismiss = { addToPast = false; pastType = null }) { type, time, detail ->
            EventClock.set(kotlinx.datetime.LocalDateTime(vd, time))
            scope.launch { repo.addEvent(type, detail); pastTick++ }
            addToPast = false
        }
    }
    if (viewFilterOpen) HistoryFilterSheet(
        viewFilter, viewWho, (pastEvents + events).mapNotNull { it.author }.distinct(), me, { viewFilterOpen = false },
    ) { f, w -> viewFilter = f; viewWho = w; viewFilterOpen = false }

    if (showDev) {
        com.berkeozkul.babylog.ui.motion.PageEnter { DevelopmentPage(repo, baby, onBack = { showDev = false }, modifier = modifier) }
        return
    }
    if (showPhases && birth != null) {
        com.berkeozkul.babylog.ui.motion.PageEnter { GrowthPhasesPage(birth, baby.name, onBack = { showPhases = false }, modifier = modifier) }
        return
    }

    Box(modifier.then(backMod).fillMaxSize().background(DayBackground)) {
        // Aşağı çekince eşitle: göstergede Nini, çekme oranıyla büyür; bitince ✓.
        val ptr = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
        var refreshing by remember { mutableStateOf(false) }
        var refreshedOk by remember { mutableStateOf(false) }
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                scope.launch {
                    com.berkeozkul.babylog.sync.SyncKick.kick()
                    delay(400)
                    var waited = 0
                    while (com.berkeozkul.babylog.ui.motion.SyncStatus.syncing && waited < 8_000) { delay(100); waited += 100 }
                    refreshedOk = com.berkeozkul.babylog.ui.motion.SyncStatus.lastOk
                    delay(600); refreshing = false; delay(400); refreshedOk = false
                }
            },
            state = ptr,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                val f = if (refreshing) 1f else ptr.distanceFraction.coerceIn(0f, 1.2f)
                if (f > 0f || refreshing) Box(
                    // Üst bardaki Nini zaten "düşünüyor"a geçer; gösterge bardan aşağıda, Nini'siz.
                    Modifier.align(Alignment.TopCenter).padding(top = 76.dp)
                        .graphicsLayer { scaleX = 0.4f + 0.6f * f.coerceAtMost(1f); scaleY = scaleX; alpha = f.coerceAtMost(1f) }
                        .size(44.dp).clip(CircleShape).background(DaySurface).border(1.dp, DayOutline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.animation.Crossfade(refreshedOk, label = "ptrOk") { ok ->
                        if (ok) androidx.compose.material3.Icon(LineIcons.Check, "Eşitlendi", tint = androidx.compose.material3.MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        else if (refreshing) androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), color = androidx.compose.material3.MaterialTheme.colorScheme.primary, strokeWidth = 2.dp)
                        else androidx.compose.material3.CircularProgressIndicator(progress = { f.coerceAtMost(1f) }, modifier = Modifier.size(20.dp), color = androidx.compose.material3.MaterialTheme.colorScheme.primary, strokeWidth = 2.dp)
                    }
                }
            },
        ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = if (selectedAnalysis) 12.dp else 80.dp),
        ) {
            item { TabTopBar(repo, baby, title = null, modifier = Modifier.padding(bottom = 12.dp), extra = listOf(TopBarAction(LineIcons.Clock, "Geçmiş") { showHistory = true }), onBaby = { switchingBaby = true }) }
            viewDay?.let { vd ->
                item { ViewingBanner(vd) { viewDay = null } }
                item { SummaryRow(summarize(pastEvents)) }
                val pastAll = pastEvents + growthAsEvents(growthAll, vd)
                item { FlowHeader("Günün akışı", viewFilter.size != HISTORY_FILTERS.size || viewWho != EVERYONE) { viewFilterOpen = true } }
                item { FlowList(pastAll.filter { it.inFilter(viewFilter, viewWho, me) }, showAuthor = pastAll.any { it.author != null }) { e ->
                    if (e.type == "GROWTH") editGrowth = growthAll.firstOrNull { it.id == -e.id }
                } }
                if (pastAll.isEmpty()) item {
                    Text("Bu gün için kayıt yok", color = DayMuted, fontSize = 15.sp, modifier = Modifier.padding(20.dp))
                }
                item { SecondaryAction("Bu güne kayıt ekle", modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { addToPast = true } }
                return@LazyColumn
            }
            shiftPlan?.let { p -> item { ShiftStrip(p, now, shiftNight) { handover = true } } }
            item { PartnerShiftRequestCard(repo) }
            item { MonthlyBanner(repo, baby.name, baby.birthDate, onOpenMemories, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) }
            item { NightActivityCard(repo, events.size, { showFamily = true }, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) }
            item {
                // Gece nöbeti desteği: 22–06 arası ve gece en az 2 kayıt varsa tek cümle.
                val h = now.hour
                val nightCount = (allEvents + yesterdayEvents).count { e ->
                    val t = runCatching { LocalDateTime.parse(e.at) }.getOrNull() ?: return@count false
                    (t.date == today && t.hour < 6) || (t.date == today.minus(DatePeriod(days = 1)) && t.hour >= 22) || (t.date == today && t.hour >= 22)
                }
                if ((h >= 22 || h < 6) && nightCount >= 2) Row(
                    Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(DaySurface).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NiniMascot(NiniState.NIGHT, 40.dp, priority = 5)
                    Text("Saat ${now.hour.toString().padStart(2, '0')}:${now.minute.toString().padStart(2, '0')}. Uzun bir gece oldu, iyi gidiyorsun.", fontSize = 14.sp, color = DayInk)
                }
            }
            val emptyDay = events.isEmpty() && sleepingEvent == null && nursing == null && pump == null && !selectedAnalysis
            item { NowPlayingBar(onOpen = onOpenSounds) }

            if (selectedAnalysis) {
                item { DaySegmented(selectedAnalysis) { selectedAnalysis = it } }
                item { AnalysisSection(repo) }
            } else {
                // Üstteki tek durum kartı
                item {
                    val heroKey = when {
                        sleepingEvent != null && nursing == null -> "sleep"
                        nursing != null -> "nurse"
                        pump != null -> "pump"
                        emptyDay -> "welcome"
                        wakeResult != null && minutesBetween(wakeResult!!.wakeAt, now) < 8 * 60 -> "awake"
                        else -> "none"
                    }
                    val reduceHero = com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current
                    // Durum değişimi: kart yumuşakça yer değiştirir (450 ms).
                    androidx.compose.animation.AnimatedContent(
                        heroKey,
                        transitionSpec = {
                            val ms = if (reduceHero) 0 else com.berkeozkul.babylog.ui.motion.Alive.STATUS_COLOR_MS
                            (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(ms)) + androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(ms), initialScale = 0.97f))
                                .togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(ms / 2)))
                                .using(androidx.compose.animation.SizeTransform(clip = false))
                        },
                        label = "hero",
                    ) { k ->
                    when {
                        k == "sleep" && sleepingEvent != null -> {
                            val start = runCatching { LocalDateTime.parse(sleepingEvent.at) }.getOrNull()
                            HeroSleeping(
                                elapsed = dayTimer(start?.let { daySecondsBetween(it, now) } ?: 0),
                                since = start?.let(::dayTimeFromDate).orEmpty(),
                                usual = if (avgSleepMin > 0) formatMinutes(avgSleepMin) else null,
                                onWake = ::endSleep,
                                tea = start != null && daySecondsBetween(start, now) >= 600,
                                onEdit = { editEvent = sleepingEvent },
                            )
                        }
                        k == "nurse" && nursing != null -> {
                            val active = nursing!!
                            val sides by produceState<com.berkeozkul.babylog.live.NursingSides?>(null, active, nursingPausedAt, com.berkeozkul.babylog.live.LiveBackground.tick) {
                                value = com.berkeozkul.babylog.live.NursingSides.read(repo, active.first)
                            }
                            val endAt = nursingPausedAt ?: now
                            fun sideSecs(sd: String): Long? = sides?.let { x -> x.of(sd) + if (sd == active.second) daySecondsBetween(x.segStart, endAt) else 0L }
                            HeroNursing(
                                startHm = dayTimeFromDate(active.first), side = active.second,
                                otherElapsed = sideSecs(if (active.second == "Sol") "Sağ" else "Sol")?.takeIf { it > 0 }?.let { dayTimer(it) },
                                activeElapsed = sideSecs(active.second)?.let { dayTimer(it) },
                                elapsed = dayTimer(daySecondsBetween(active.first, nursingPausedAt ?: now)),
                                paused = nursingPausedAt != null,
                                onSwitch = { switchNursingSide(if (active.second == "Sol") "Sağ" else "Sol") },
                                onPause = ::toggleNursingPause, onEnd = ::endNursing,
                                onEdit = { editNursingStart = true },
                            )
                            // Uykuda emzirme: uyku sürmeye devam eder, altında kısa uyku satırı
                            sleepingEvent?.let { se ->
                                val start = runCatching { LocalDateTime.parse(se.at) }.getOrNull()
                                SleepStrip(dayTimer(start?.let { daySecondsBetween(it, now) } ?: 0), start?.let(::dayTimeFromDate).orEmpty(), ::endSleep)
                            }
                        }
                        k == "pump" && pump != null -> HeroPump(dayTimer(daySecondsBetween(pump!!.first, now)), formatMinutes(pump!!.second), ::endPump)
                        k == "welcome" -> HeroWelcome(baby.name, onSleep = { dialogFor = "SLEEP" }, onNurse = { dialogFor = "NURSE" }, onDiaper = { dialogFor = "DIAPER" })
                        k == "awake" && wakeResult != null -> {
                            val r = wakeResult!!
                            val awake = minutesBetween(r.wakeAt, now).coerceAtLeast(0)
                            val lo = minutesBetween(r.wakeAt, r.start); val hi = minutesBetween(r.wakeAt, r.end)
                            fun h(m: Int) = if (m % 60 == 0) "${m / 60}" else ((m / 6) / 10.0).toString().replace('.', ',').removeSuffix(",0")
                            val total = (hi * 1.1f).coerceAtLeast(1f)
                            HeroAwake(
                                elapsed = "${awake / 60}:${(awake % 60).toString().padStart(2, '0')}",
                                windowLabel = if (hi > 0 && wwShow) "${h(lo)}–${h(hi)} sa" else null,
                                wakeHm = dayTimeFromDate(r.wakeAt), nextHm = if (wwShow) dayTimeFromDate(r.start) else null,
                                onClick = { explainWake = true },
                                progress = awake / total, windowFrom = lo / total,
                                onSleep = { scope.launch { repo.addEvent("SLEEP", null); notifier.cancel(NotifyIds.SLEEP_WINDOW) } },
                            )
                        }
                        else -> {}
                    }
                    }
                }
                item {
                    val (lastMl, lastSide) = quickRecent
                    val startSide = if (lastSide == "Sol") "Sağ" else "Sol"
                    QuickStartRow(
                        running = setOfNotNull(sleepingEvent?.let { QuickKind.SLEEP }, nursing?.let { QuickKind.NURSE }),
                        nurseSide = if (lastSide == null) null else startSide,
                        lastMl = lastMl,
                        stockMl = milkBags.sumOf { it.ml },
                        onTap = { k ->
                            when (k) {
                                // Sürüyorsa dokunuş bitirir; değilse uyku/emzirme sayfası açılır (doğrudan kayıt eklemez).
                                QuickKind.SLEEP -> if (sleepingEvent != null) endSleep() else dialogFor = "SLEEP"
                                QuickKind.NURSE -> if (nursing != null) endNursing() else dialogFor = "NURSE"
                                QuickKind.FORMULA -> dialogFor = "FEED"
                                QuickKind.DIAPER -> dialogFor = "DIAPER"
                            }
                        },
                        onLong = { k ->
                            when (k) {
                                QuickKind.SLEEP -> dialogFor = "SLEEP"
                                QuickKind.NURSE -> dialogFor = "NURSE"
                                QuickKind.FORMULA -> dialogFor = "FEED"
                                QuickKind.DIAPER -> {}
                            }
                        },
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
                    )
                }
                // Üç özet kutusu
                item {
                    var sleepMin = events.filter { it.type == "SLEEP" }.sumOf { parseMinutes(it.detail) }
                    sleepingEvent?.let { ev -> runCatching { LocalDateTime.parse(ev.at) }.getOrNull()?.let { sleepMin += (daySecondsBetween(it, now) / 60).toInt() } }
                    val feedsList = events.filter { it.type == "FEED" || it.type == "NURSE" }
                    val diaperList = events.filter { it.type == "DIAPER" }
                    val wet = diaperList.count { it.detail.orEmpty().contains("Çiş") }
                    val dirty = diaperList.count { it.detail.orEmpty().contains("aka") }
                    HomeStats(
                        sleep = if (sleepMin > 0) formatMinutes(sleepMin) else null, sleepMeta = "bugün",
                        feeds = feedsList.size,
                        feedMeta = feedsList.maxByOrNull { it.at }?.let { e ->
                            val t = runCatching { LocalDateTime.parse(e.at) }.getOrNull() ?: return@let null
                            val m = minutesBetween(t, now).coerceAtLeast(0)
                            val side = if (e.type == "NURSE") e.detail?.substringBefore("·")?.trim()?.takeIf { it == "Sol" || it == "Sağ" } else null
                            "son: ${side?.let { "$it · " } ?: ""}${if (m < 60) "$m dk" else "${m / 60} sa"} önce"
                        },
                        diapers = diaperList.size,
                        diaperMeta = if (diaperList.isEmpty()) null else "$wet ıslak · $dirty kirli",
                    )
                }
                item { FeedAlarmStrip(repo, notifier, Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)) }
                item { HomeMilkCard(repo, onOpen = { showMilk = true }, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)) }

                medDoses.forEach { d ->
                    item(key = "med_${d.name}") {
                        MedTimerCard(d, now, onGiven = { giveDose(d) }, onSkip = {
                            scope.launch {
                                val next = medSkips + "${d.name}|${d.at}"
                                repo.setSetting("med_skips", next.toList().takeLast(20).joinToString("\n")); medSkips = next
                            }
                        })
                    }
                }
                if (insightDays < PATTERN_DAYS) item { PatternProgressRow(insightDays) }
                else item {
                    InsightsCard(insights, insightDays, onAsk = { ins ->
                        scope.launch {
                            addDoctorQuestion(repo, "${ins.title} — normal mi?", when (ins.icon) { "sleep", "day" -> "Uyku"; "feed" -> "Beslenme"; else -> "Gelişim" }, "Fark ettiklerimiz — ${ins.body}")
                            showVoice(VoiceToast("Doktora sorulacaklara eklendi", "", "Tamam") { voiceToast = null })
                        }
                    }) { ins ->
                        scope.launch {
                            repo.setSetting("insight_hide_${ins.id}", today.toString())
                            hiddenInsight = ins
                            delay(6_000)
                            if (hiddenInsight == ins) hiddenInsight = null
                        }
                    }
                }
                birth?.let { b ->
                    item { WeekPager(b, today, com.berkeozkul.babylog.model.currentOrSoonPhase(b, today), onDev = { showDev = true }, onPhase = { showPhases = true }) }
                }
                item { DayStripHeader(stripList) { stripList = !stripList; scope.launch { repo.setSetting("home_strip_list", "$stripList") } } }
                item {
                    val nowMin = now.hour * 60 + now.minute
                    if (stripList) FlowList(events.sortedByDescending { it.at }, now) { editEvent = it }
                    else DayStripCard(stripData(events, nowMin), nowMin, Modifier.padding(horizontal = 20.dp))
                }
                item {
                    val todayAll = events + growthAsEvents(growthAll, today)
                    var sleepMin = events.filter { it.type == "SLEEP" }.sumOf { parseMinutes(it.detail) }
                    sleepingEvent?.let { ev -> runCatching { LocalDateTime.parse(ev.at) }.getOrNull()?.let { sleepMin += (daySecondsBetween(it, now) / 60).toInt() } }
                    Column {
                        RecentLogSection(
                            todayAll, now, sleepMin,
                            feeds = events.count { it.type == "FEED" || it.type == "NURSE" },
                            diapers = events.count { it.type == "DIAPER" },
                            onHistory = { showHistory = true },
                            onEdit = { e -> if (e.type != "GROWTH") editEvent = e else editGrowth = growthAll.firstOrNull { it.id == -e.id } },
                            onDelete = { e -> scope.launch { repo.deleteEvent(e.id); deletedEvent = e; delay(8_000); if (deletedEvent?.id == e.id) deletedEvent = null } },
                            activeSleepId = sleepingEvent?.id,
                            onAdd = { dialogFor = "ALL" },
                        )
                    }
                }
                item { StreakCard(repo, events.size, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) }
            }
        }
        }

        if (!selectedAnalysis) {
            val sleepStart = sleepingEvent?.let { runCatching { LocalDateTime.parse(it.at) }.getOrNull() }
            DayQuickFab(
                repo = repo,
                types = FAB_TYPES,
                sleepStart = sleepStart,
                suggestion = feedSuggestion?.takeIf { it.third }?.let { (sub, ml, _) -> QuickSuggestion(sub.removePrefix("Nini öneriyor · ").replaceFirstChar { it.uppercase() }, "Süt zamanı mı?") { scope.launch { addAndConfirm("FEED", "$ml ml", "Mama $ml ml") } } },
                onAction = { type ->
                    if (type == "VOICE") { openVoice(); return@DayQuickFab }
                    if (viewDay != null && type != "MORE" && type != "ALL") { pastType = if (type == "PEE" || type == "POOP") "DIAPER" else if (type == "WAKE") "SLEEP" else type; addToPast = true; return@DayQuickFab }
                    when {
                        type == "PEE" -> scope.launch { addAndConfirm("DIAPER", "Çiş", "Bez · çiş") }
                        type == "POOP" -> scope.launch { addAndConfirm("DIAPER", "Kaka", "Bez · kaka") }
                        type == "WAKE" && sleepingEvent != null -> endSleep()
                        type == "NURSE" && nursing != null -> endNursing()
                        type == "SLEEP" && sleepingEvent != null -> endSleep()
                        else -> dialogFor = type
                    }
                },
            )
        }
        if (dialogFor == "FEED") {
            MilkFeedSheet(repo, quickRecent.first, onDismiss = { dialogFor = null }) { use -> dialogFor = null; leftover = use }
        }
        leftover?.let { use -> LeftoverSheet(use) { keep -> leftover = null; scope.launch { resolveLeftover(repo, use, keep) } } }
        if (switchingBaby) BabySwitcherSheet(repo, baby, sleepingEvent?.let { e ->
            runCatching { LocalDateTime.parse(e.at) }.getOrNull()?.let { "uyuyor ${dayTimer(daySecondsBetween(it, now)).substringBeforeLast(':')}" }
        }, onDismiss = { switchingBaby = false }, onManage = { switchingBaby = false; onOpenProfile() })
        if (explainWake) wakeResult?.let { r ->
            WakeWindowSheet(
                r, baby.name, dayAge(baby.birthDate, today), now,
                onSettings = { explainWake = false; onOpenWakeSettings() },
                onSleep = { explainWake = false; scope.launch { repo.addEvent("SLEEP", null); notifier.cancel(NotifyIds.SLEEP_WINDOW) } },
                onDismiss = { explainWake = false },
            )
        }
        if (handover) shiftPlan?.let { p ->
            HandoverSheet(repo, p, handoverEvents, shiftNight) { handover = false }
        }
        if (speech.listening && !voiceOpen) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable { speech.stop() })
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).background(DaySurface)
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(DayInk), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(LineIcons.Mic, null, tint = DaySurface, modifier = Modifier.size(28.dp))
                }
                Text("Dinliyorum…", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = DayInk, modifier = Modifier.padding(top = 16.dp))
                Text(
                    speech.partial.ifBlank { "Örn. “kaka yaptı”, “120 ml mama”, “sol emzirme”, “uyudu”, “ateş 38,2”" },
                    fontSize = 15.sp, lineHeight = 21.sp, color = DayMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    "Bitti", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = DayInk,
                    modifier = Modifier.padding(top = 20.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, DayOutline, RoundedCornerShape(10.dp))
                        .clickable { speech.stop() }.padding(horizontal = 32.dp, vertical = 12.dp),
                )
            }
        }
        if (voiceOpen) VoiceSheet(
            stage = voiceStage, partial = speech.partial, level = speech.level, said = voiceSaid,
            records = voiceParse?.records.orEmpty(), now = now,
            onDismiss = { speech.cancel(); voiceOpen = false },
            onMic = { voiceStage = VoiceStage.LISTENING; speech.start() },
            onCancel = { speech.cancel(); voiceOpen = false },
            onDone = { speech.stop() },
            onRetry = { voiceParse = null; voiceSaid = ""; voiceStage = VoiceStage.LISTENING; speech.start() },
            onSave = { val recs = voiceParse?.records.orEmpty(); voiceOpen = false; saveVoice(recs) },
            onEdit = { voiceEdit = it },
            onChoose = { i, o ->
                voiceParse = voiceParse?.let { p -> VoiceParse(p.records.mapIndexed { j, x -> if (j == i) x.resolve(o) else x }, false) }
            },
            onManual = { voiceOpen = false; dialogFor = "ALL" },
        )
        voiceEdit?.let { i ->
            val r = voiceParse?.records?.getOrNull(i)
            if (r == null) voiceEdit = null else {
                var text by remember(i) { mutableStateOf(r.detail.orEmpty()) }
                DesignSheet(r.title, { voiceEdit = null }, subtitle = "Kaydı düzenleyin") {
                    Spacer(Modifier.height(12.dp))
                    DesignInput(text, { text = it }, "Ayrıntı")
                    PrimaryAction("Tamam") {
                        voiceParse = voiceParse?.let { p -> VoiceParse(p.records.mapIndexed { j, x -> if (j == i) x.copy(detail = text.trim().ifEmpty { null }, sub = text.trim()) else x }, p.ambiguous) }
                        voiceEdit = null
                    }
                }
            }
        }
        if (editNursingStart) nursing?.let { n ->
            TimePickerSheet("Emzirme başlangıcı", n.first, onDismiss = { editNursingStart = false },
                onConfirm = { setNursingStart(it); editNursingStart = false })
        }
        GreetingOverlay(repo, baby.name)
        voiceToast?.let { t ->
            Column(Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(DayInk)) {
            Row(
                Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (t.bold.isNotEmpty()) NiniMascot(t.nini, 24.dp, priority = 7, fallback = { androidx.compose.material3.Icon(LineIcons.Check, null, tint = DaySurface, modifier = Modifier.size(18.dp)) })
                else androidx.compose.material3.Icon(LineIcons.Info, null, tint = DaySurface, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(t.bold) }
                        append(t.rest)
                    },
                    color = DaySurface, fontSize = 15.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f),
                )
                t.undo?.let { u ->
                    Text("Geri al", color = DaySurface.copy(alpha = 0.8f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { u() }.padding(horizontal = 10.dp, vertical = 14.dp))
                }
                Text(
                    t.action, color = Color(0xFF9FD3C9), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { t.run() }.padding(horizontal = 14.dp, vertical = 14.dp),
                )
            }
            com.berkeozkul.babylog.ui.motion.CountdownBar(t, Color(0xFF9FD3C9), durationMs = 8_000L)
            }
        }
        hiddenInsight?.let { ins ->
            Column(Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(DayInk)) {
            Row(
                Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.Icon(LineIcons.Check, null, tint = DaySurface, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("“${ins.short}” gizlendi", color = DaySurface, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text(
                    "Geri al", color = Color(0xFF9FD3C9), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        scope.launch { repo.setSetting("insight_hide_${ins.id}", ""); hiddenInsight = null }
                    }.padding(horizontal = 14.dp, vertical = 14.dp),
                )
            }
            com.berkeozkul.babylog.ui.motion.CountdownBar(ins, Color(0xFF9FD3C9), durationMs = 6_000L)
            }
        }
        deletedEvent?.let { deleted ->
            Column(Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(DayInk)) {
            Row(
                Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.Icon(LineIcons.Check, null, tint = DaySurface, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("${eventStyle(deleted.type).label} kaydı silindi", color = DaySurface, fontSize = 15.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
                Text(
                    "Geri al", color = Color(0xFF9FD3C9), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { scope.launch { com.berkeozkul.babylog.ui.motion.UndoHighlight.key = "${deleted.type}|${deleted.at}"; repo.restoreEvent(deleted); deletedEvent = null } }.padding(horizontal = 14.dp, vertical = 14.dp),
                )
            }
            com.berkeozkul.babylog.ui.motion.CountdownBar(deleted.id, Color(0xFF9FD3C9), durationMs = 8_000L)
            }
        }
    }

    dialogFor?.takeIf { it != "FEED" }?.let { type ->
        when (type) {
            "ALL" -> AllRecordsSheet(
                onDismiss = { dialogFor = null },
                onSelect = { t ->
                    when {
                        t == "SLEEP" && sleepingEvent != null -> { dialogFor = null; endSleep() }
                        t == "NURSE" && nursing != null -> { dialogFor = null; endNursing() }
                        else -> dialogFor = t
                    }
                },
                suggestion = feedSuggestion?.let { (sub, ml, _) -> QuickSuggestion(sub, "Süt · $ml ml") { dialogFor = null; scope.launch { addAndConfirm("FEED", "$ml ml", "Mama $ml ml") } } },
                onVoice = { dialogFor = null; openVoice() },
            )
            "NURSE" -> NurseSheet(
                lastSide = lastNurseSide,
                babyName = baby.name,
                onDismiss = { dialogFor = null },
                onStart = ::startNursing,
                onSaveManual = { detail -> scope.launch { repo.addEvent("NURSE", detail); dialogFor = null } },
                onSavePump = { detail -> scope.launch { repo.addEvent("PUMP", detail); dialogFor = null } },
            )
            "GROWTH" -> GrowthBottomSheet(
                birthWeightKg = growthAll.filter { it.weightKg != null && it.date.take(10) >= baby.birthDate.take(10) }.minByOrNull { it.date }
                    ?.takeIf { g -> runCatching { kotlinx.datetime.LocalDate.parse(g.date.take(10)).toEpochDays() - kotlinx.datetime.LocalDate.parse(baby.birthDate.take(10)).toEpochDays() <= 3 }.getOrDefault(false) }?.weightKg,
                onDismiss = { dialogFor = null },
                onSave = { h, w, d -> scope.launch { repo.addGrowth(h, w, d); dialogFor = null } },
            )
            "MEMORY" -> { dialogFor = null; onOpenMemories() }
            "PUMP" -> PumpSheet(
                repo, scope,
                onDismiss = { dialogFor = null; pumpDoneMin = null },
                durationMin = pumpDoneMin,
                onStartTimer = if (pump == null && pumpDoneMin == null) ::startPump else null,
            )
            "FOOD" -> FoodSheet(
                recentFoods = recentFoods,
                onDismiss = { dialogFor = null },
                onSave = { detail -> scope.launch { repo.addEvent("FOOD", detail); dialogFor = null } },
            )
            else -> EventBottomSheet(
                type = type,
                onDismiss = { dialogFor = null; pumpDoneMin = null },
                onSave = { detail ->
                    dialogFor = null // sayfa hemen kapanır; kayıt arkada yazılır
                    scope.launch {
                        val d = if (type == "PUMP" && pumpDoneMin != null) listOfNotNull(detail, formatMinutes(pumpDoneMin!!)).joinToString(" · ") else detail
                        pumpDoneMin = null
                        repo.addEvent(type, d)
                        if (type == "WAKE") scheduleSleepReminder()
                        if (type == "SLEEP") notifier.cancel(NotifyIds.SLEEP_WINDOW)
                        dialogFor = null
                    }
                },
                onStartTimer = if (type == "SLEEP" && sleepingEvent == null) ({
                    scope.launch { repo.addEvent("SLEEP", null); notifier.cancel(NotifyIds.SLEEP_WINDOW); dialogFor = null }
                }) else null,
                onStartPump = if (type == "PUMP" && pump == null && pumpDoneMin == null) ::startPump else null,
            )
        }
    }

    editGrowth?.let { r ->
        GrowthEditSheet(r, birth, onDismiss = { editGrowth = null },
            onSave = { d, h, w, hc, pl -> scope.launch { repo.updateGrowth(r.id, d, h, w, hc, pl); editGrowth = null } },
            onDelete = { scope.launch { repo.deleteGrowth(r.id); editGrowth = null } })
    }
    openSleep?.let { ev ->
        val start = runCatching { LocalDateTime.parse(ev.at) }.getOrNull() ?: Repository.now()
        val active = ev.id == sleepingEvent?.id
        var pickEnd by remember(ev.id) { mutableStateOf(false) }
        DesignSheet(if (active) "Uyku sürüyor" else "Bitmemiş uyku", { openSleep = null },
            subtitle = "${dayTimeFromDate(start)}’te başladı" + if (active) " · ${formatMinutes((daySecondsBetween(start, now) / 60).toInt())}" else "") {
            if (active) PrimaryAction("Uyandı · şimdi bitir", top = 12.dp) { openSleep = null; endSleep() }
            SecondaryAction(if (active) "Uyanma saatini seç" else "Bitiş saatini gir", Modifier.padding(top = if (active) 8.dp else 12.dp)) { pickEnd = true }
            SecondaryAction("Başlangıcı düzenle", Modifier.padding(top = 8.dp)) { openSleep = null; rawEditId = ev.id; editEvent = ev }
            SecondaryAction("Sil", Modifier.padding(top = 8.dp)) {
                openSleep = null
                scope.launch { repo.deleteEvent(ev.id); deletedEvent = ev; delay(8_000); if (deletedEvent?.id == ev.id) deletedEvent = null }
            }
        }
        if (pickEnd) {
            val defEnd = if (active) Repository.now() else minOf(Repository.now(), start.toInstant(TimeZone.currentSystemDefault()).plusInstant(1, kotlinx.datetime.DateTimeUnit.HOUR, TimeZone.currentSystemDefault()).toLocalDateTime(TimeZone.currentSystemDefault()))
            TimeRangeSheet("Uyku saatleri", start, defEnd, { pickEnd = false }) { s, e ->
                pickEnd = false; openSleep = null
                scope.launch {
                    val mins = (daySecondsBetween(s, e) / 60).toInt().coerceAtLeast(1)
                    repo.updateEvent(ev.id, s.toString(), formatMinutes(mins))
                    EventClock.set(e)
                    repo.addEvent("WAKE", "Uyku: ${formatMinutes(mins)}")
                    if (active) { com.berkeozkul.babylog.live.LiveBackground.lastState = null; com.berkeozkul.babylog.live.LiveHub.publish(baby.name, null); scheduleSleepReminder() }
                }
            }
        }
    }
    milkDetail?.let { (ev, use) ->
        MilkFeedDetailSheet(ev, use, onDismiss = { milkDetail = null }, onEdit = { milkDetail = null; milkEditing = true; editEvent = ev }, onStock = { milkDetail = null; showMilk = true })
    }
    editEvent?.let { event ->
        if (event.type == "SLEEP" && event.detail == null && event.id != rawEditId) { LaunchedEffect(event.id) { openSleep = event; editEvent = null }; return@let }
        var checked by remember(event.id) { mutableStateOf(event.type != "FEED" || milkEditing) }
        if (!checked) LaunchedEffect(event.id) {
            val use = readMilkLog(repo).firstOrNull { it.eventId == event.id }
            if (use != null) { milkDetail = event to use; editEvent = null } else checked = true
        }
        if (checked) EditEventSheet(
            event = event,
            onDismiss = { editEvent = null; milkEditing = false },
            onSave = { at, detail -> scope.launch { repo.updateEvent(event.id, at, detail); editEvent = null; milkEditing = false } },
            onDelete = { scope.launch { repo.deleteEvent(event.id); deletedEvent = event; editEvent = null; delay(8_000); if (deletedEvent?.id == event.id) deletedEvent = null } },
        )
    }
}

private fun dayTimeFromDate(dateTime: LocalDateTime): String =
    "${dateTime.hour.toString().padStart(2, '0')}:${dateTime.minute.toString().padStart(2, '0')}"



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
private fun Modifier.border(top: androidx.compose.ui.unit.Dp = 0.dp, bottom: androidx.compose.ui.unit.Dp = 0.dp, start: androidx.compose.ui.unit.Dp = 0.dp, end: androidx.compose.ui.unit.Dp = 0.dp, color: Color): Modifier =
    this.then(Modifier.background(color).padding(start = start, top = top, end = end, bottom = bottom).background(DayBackground))



private data class DayEventStyle(val label: String, val icon: ImageVector, val color: Color)

@Composable
private fun dayEventStyle(type: String): DayEventStyle = when (type) {
    "PEE" -> DayEventStyle("Çiş", LineIcons.Water, DayDiaper)
    "POOP" -> DayEventStyle("Kaka", BtIcons.BezKirli, DayDiaper)
    "VOICE" -> DayEventStyle("Sesle", LineIcons.Mic, DayInk)
    "SLEEP" -> DayEventStyle("Uyku", LineIcons.Sleep, DaySleep)
    "WAKE" -> DayEventStyle("Uyandı", BtIcons.Uyandi, DaySleep)
    "NURSE" -> DayEventStyle("Emzirme", LineIcons.Nurse, DayNurse)
    "FEED" -> DayEventStyle("Süt", LineIcons.Formula, DayFeed)
    "DIAPER" -> DayEventStyle("Bez", LineIcons.Diaper, DayDiaper)
    "FOOD" -> DayEventStyle("Ek gıda", LineIcons.Food, DayFeed)
    "TEMP" -> DayEventStyle("Ateş", LineIcons.Thermometer, DayHealth)
    "PUMP" -> DayEventStyle("Sağım", LineIcons.Pump, DayNurse)
    else -> DayEventStyle(type, LineIcons.More3, DayMuted)
}








/** Hızlı ekle: sürüklenebilir tek düğme. Dokun: menü açılır; sürükle: taşı, kenara yapışır. */
@Composable
private fun DayQuickFab(repo: Repository, types: List<String>, sleepStart: LocalDateTime?, suggestion: QuickSuggestion? = null, onAction: (String) -> Unit) {
    // Uyku sayacı kendi saatiyle ilerler (ekranın genel saati uyurken durabiliyor).
    var tickNow by remember { mutableStateOf(Repository.now()) }
    LaunchedEffect(sleepStart) { while (sleepStart != null) { tickNow = Repository.now(); delay(15_000) } }
    val sleepingFor = sleepStart?.let { (daySecondsBetween(it, tickNow) / 60).toInt() }
    val scope = rememberCoroutineScope()
    val density = androidx.compose.ui.platform.LocalDensity.current
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(QuickAddRequest.tick) { if (QuickAddRequest.tick > 0) onAction("ALL") }
    var hop by remember { mutableIntStateOf(0) }
    var tipHidden by remember { mutableStateOf(true) }
    LaunchedEffect(suggestion != null) {
        // Günde en çok birkaç kez: kapatılınca 3 saat görünmez.
        val last = repo.getSetting("nini_tip_closed")?.toLongOrNull() ?: 0L
        tipHidden = kotlinx.datetime.Clock.System.now().toEpochMilliseconds() - last < 3 * 3600_000L
    }
    var right by remember { mutableStateOf(true) }
    var yFrac by remember { mutableStateOf(0.82f) }
    var hint by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        repo.getSetting("fab_pos")?.split('|')?.let { p -> right = p.getOrNull(0) != "L"; p.getOrNull(1)?.toFloatOrNull()?.let { yFrac = it } }
        hint = repo.getSetting("fab_hint_seen") == null
    }
    val sleeping = sleepingFor != null
    // Uyku, emzirme, formül ve bez Bugün'deki hızlı satırda; FAB yalnız diğerlerini açar.
    val items = types
    fun label(t: String) = when (t) { "TEMP" -> "Ateş"; "MED" -> "İlaç"; "GROWTH" -> "Ölçüm"; "PUMP" -> "Süt sağma"; "FOOD" -> "Ek gıda"; "NOTE" -> "Not"; "ALL" -> "Tümü"; else -> quickBarLabel(t) }
    @Composable fun icon(t: String) = when (t) { "ALL" -> BtIcons.Tumu; "MED" -> LineIcons.Pill; "SLEEP" -> LineIcons.Moon; else -> dayEventStyle(t).icon }
    @Composable fun color(t: String) = when (t) { "ALL" -> DayMuted; "MED" -> DayHealth; else -> dayEventStyle(t).color }

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val fab = 56.dp; val m = 20.dp
        // Menü kapanırken de çizili kalır: ters animasyon bitince kaldırılır.
        var rendered by remember { mutableStateOf(false) }
        LaunchedEffect(open) {
            if (open) rendered = true
            else if (rendered) { kotlinx.coroutines.delay(items.size * 18L + 200); rendered = false }
        }
        val wPx = with(density) { maxWidth.toPx() }; val hPx = with(density) { maxHeight.toPx() }
        val fabPx = with(density) { fab.toPx() }; val mPx = with(density) { m.toPx() }
        val minY = with(density) { 120.dp.toPx() }; val maxY = hPx - fabPx - mPx
        val targetX = if (right) wPx - fabPx - mPx else mPx
        val targetY = (yFrac * hPx).coerceIn(minY, maxY.coerceAtLeast(minY))
        val ax = remember { androidx.compose.animation.core.Animatable(targetX) }
        val ay = remember { androidx.compose.animation.core.Animatable(targetY) }
        LaunchedEffect(targetX, targetY, dragging) {
            if (!dragging) {
                launch { ax.animateTo(targetX, androidx.compose.animation.core.spring(0.8f, 500f)) }
                launch { ay.animateTo(targetY, androidx.compose.animation.core.spring(0.8f, 500f)) }
            }
        }
        val reduceMotion = com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current
        val rot by androidx.compose.animation.core.animateFloatAsState(if (open) 45f else 0f, com.berkeozkul.babylog.ui.motion.Motion.tween(reduceMotion, com.berkeozkul.babylog.ui.motion.Motion.DIAL_MS))
        val press by androidx.compose.animation.core.animateFloatAsState(if (dragging) 1.08f else 1f)

        if (rendered) {
            val scrimA = remember { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(open) { scrimA.animateTo(if (open) 1f else 0f, com.berkeozkul.babylog.ui.motion.Motion.tween(reduceMotion, com.berkeozkul.babylog.ui.motion.Motion.Medium, if (open) com.berkeozkul.babylog.ui.motion.Motion.Emphasized else com.berkeozkul.babylog.ui.motion.Motion.EmphasizedAccel)) }
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = scrimA.value }.background(DayBackground.copy(alpha = 0.85f))
                .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { open = false })
            val up = ay.value > hPx / 2
            val rowH = with(density) { 52.dp.toPx() }
            val n = items.size
            items.forEachIndexed { k, t ->
                val idx = if (up) n - 1 - k else k
                val rowY = if (up) ay.value - (n - k) * rowH - with(density) { 6.dp.toPx() } + (fabPx - with(density) { 44.dp.toPx() }) / 2
                           else ay.value + fabPx + with(density) { 6.dp.toPx() } + k * rowH
                val anim = remember(t) { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(t, open) {
                    if (open) { if (!reduceMotion) kotlinx.coroutines.delay(idx * com.berkeozkul.babylog.ui.motion.Motion.DIAL_STAGGER_MS); anim.animateTo(1f, com.berkeozkul.babylog.ui.motion.Motion.tween(reduceMotion, com.berkeozkul.babylog.ui.motion.Motion.DIAL_MS)) }
                    else { if (!reduceMotion) kotlinx.coroutines.delay((n - 1 - idx) * 20L); anim.animateTo(0f, com.berkeozkul.babylog.ui.motion.Motion.tween(reduceMotion, com.berkeozkul.babylog.ui.motion.Motion.Short, com.berkeozkul.babylog.ui.motion.Motion.EmphasizedAccel)) }
                }
                val fromY = ay.value - rowY
                val primary = t == "WAKE"
                Row(
                    Modifier
                        .offset { IntOffset(0, rowY.toInt()) }
                        .fillMaxWidth()
                        .padding(horizontal = m + 4.dp)
                        .graphicsLayer {
                            alpha = anim.value
                            if (!reduceMotion) {
                                translationY = fromY * (1 - anim.value) * 0.25f
                                val sc = 0.6f + 0.4f * anim.value; scaleX = sc; scaleY = sc
                            }
                        },
                    horizontalArrangement = if (right) Arrangement.End else Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val labelBox = @Composable {
                        Text(
                            label(t) + if (primary && sleepingFor != null) " · ${sleepingFor / 60}:${(sleepingFor % 60).toString().padStart(2, '0')}" else "",
                            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = DayInk, maxLines = 1,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(DaySurface).border(1.dp, DayOutline, RoundedCornerShape(10.dp))
                                .clickable(enabled = open) { open = false; onAction(t) }.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                    val btn = @Composable {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(if (primary) DayTeal else DaySurface)
                                .border(if (primary) 0.dp else 1.dp, DayOutline, CircleShape).clickable(enabled = open) { open = false; onAction(t) }
                                .semantics { contentDescription = label(t) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon(t), null, tint = if (primary) LocalBebekColors.current.actionContent else DayInk, modifier = Modifier.size(20.dp))
                            Box(Modifier.align(Alignment.TopEnd).offset((-6).dp, 6.dp).size(8.dp).clip(CircleShape).background(color(t))
                                .border(1.5.dp, if (primary) DayTeal else DaySurface, CircleShape))
                        }
                    }
                    if (right) { labelBox(); Spacer(Modifier.width(10.dp)); btn() } else { btn(); Spacer(Modifier.width(10.dp)); labelBox() }
                }
            }
        }

        Box(
            Modifier
                .offset { IntOffset(ax.value.toInt(), ay.value.toInt()) }
                .size(fab)
                .graphicsLayer { scaleX = press; scaleY = press }
                .shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(DayTeal)
                .semantics { contentDescription = if (open) "Hızlı ekle menüsünü kapat" else "Hızlı ekle" }
                .pointerInput(Unit) {
                    var px = 0f; var py = 0f
                    detectDragGestures(
                        onDragStart = { px = ax.value; py = ay.value; dragging = true; open = false; hint = false },
                        onDrag = { ch, d ->
                            ch.consume()
                            px = (px + d.x).coerceIn(mPx, wPx - fabPx - mPx)
                            py = (py + d.y).coerceIn(minY, maxY)
                            scope.launch { ax.snapTo(px); ay.snapTo(py) }
                        },
                        onDragEnd = {
                            right = ax.value + fabPx / 2 > wPx / 2
                            yFrac = ay.value / hPx
                            dragging = false
                            scope.launch { repo.setSetting("fab_pos", "${if (right) "R" else "L"}|$yFrac"); repo.setSetting("fab_hint_seen", "1") }
                        },
                        onDragCancel = { dragging = false },
                    )
                }
                .clickable {
                    hop++
                    scope.launch { if (!reduceMotion) delay(120); onAction("ALL") }
                    if (hint) { hint = false; scope.launch { repo.setSetting("fab_hint_seen", "1") } }
                }
                .pushToTalk(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(LineIcons.Plus, null, tint = LocalBebekColors.current.actionContent, modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = rot })
        }
        // Nini +'nın üstünde: yavaşça süzülür (2.8 sn ±4 dp); basınca zıplar.
        val bobT = androidx.compose.animation.core.rememberInfiniteTransition(label = "bob")
        val bobV by bobT.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(2800, easing = androidx.compose.animation.core.LinearEasing)), label = "b")
        val bob: Float? = if (reduceMotion) null else bobV
        val hopA = remember { androidx.compose.animation.core.Animatable(0f) }
        LaunchedEffect(hop) { if (hop > 0 && !reduceMotion) { hopA.snapTo(0f); hopA.animateTo(1f, tween(400)) } }
        if (!dragging) Box(
            Modifier.offset { IntOffset((ax.value + (fabPx - 34.dp.toPx()) / 2).toInt(), (ay.value - 24.dp.toPx()).toInt()) }
                .size(34.dp)
                .graphicsLayer {
                    val b = bob ?: 0f
                    val h = hopA.value
                    val hs = kotlin.math.sin(h * kotlin.math.PI).toFloat()
                    translationY = -4.dp.toPx() * kotlin.math.sin(b * 2 * kotlin.math.PI).toFloat().let { (it + 1f) / 2f } - 8.dp.toPx() * hs
                    rotationZ = -6f * hs
                }
                .clearAndSetSemantics {},
        ) { NiniOwl(34.dp, NiniMood.HAPPY, animate = false) }
        if (suggestion != null && !tipHidden && !sleeping) {
            val pop = remember { androidx.compose.animation.core.Animatable(if (reduceMotion) 1f else 0f) }
            LaunchedEffect(Unit) { pop.animateTo(1f, tween(320)) }
            val bw = 190.dp
            Column(
                Modifier.offset {
                    val x = if (right) ax.value - 12.dp.toPx() - bw.toPx() else ax.value + fabPx + 12.dp.toPx()
                    IntOffset(x.toInt(), (ay.value + fabPx - 14.dp.toPx()).toInt())
                }.layout { m, c -> val pl = m.measure(c); layout(pl.width, pl.height) { pl.place(0, -pl.height) } }
                    .width(bw)
                    .graphicsLayer { alpha = pop.value; val sc = 0.9f + 0.1f * pop.value; scaleX = sc; scaleY = sc; translationY = 8.dp.toPx() * (1 - pop.value) }
                    .shadow(6.dp, RoundedCornerShape(16.dp, 16.dp, if (right) 4.dp else 16.dp, if (right) 16.dp else 4.dp))
                    .background(DaySurface, RoundedCornerShape(16.dp, 16.dp, if (right) 4.dp else 16.dp, if (right) 16.dp else 4.dp))
                    .border(1.dp, DayOutline, RoundedCornerShape(16.dp, 16.dp, if (right) 4.dp else 16.dp, if (right) 16.dp else 4.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(suggestion.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DayInk)
                Text(suggestion.sub, fontSize = 12.sp, color = DayMuted, modifier = Modifier.padding(top = 2.dp))
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(18.dp)).background(DayTeal)
                            .clickable { tipHidden = true; suggestion.save() },
                        contentAlignment = Alignment.Center,
                    ) { Text("Kaydet", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LocalBebekColors.current.actionContent) }
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).border(1.dp, DayOutline, CircleShape)
                            .clickable { tipHidden = true; scope.launch { repo.setSetting("nini_tip_closed", kotlinx.datetime.Clock.System.now().toEpochMilliseconds().toString()) } }
                            .semantics { contentDescription = "Öneriyi kapat" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(LineIcons.Close, null, tint = DayInk, modifier = Modifier.size(16.dp)) }
                }
            }
        }
        if (sleeping && !open) {
            val mins = sleepingFor ?: 0
            Row(
                Modifier.offset { IntOffset(if (right) (ax.value - with(density) { 18.dp.toPx() }).toInt() else (ax.value + fabPx - with(density) { 34.dp.toPx() }).toInt(), (ay.value - with(density) { 8.dp.toPx() }).toInt()) }
                    .clip(RoundedCornerShape(10.dp)).background(DaySleep).border(2.dp, DayBackground, RoundedCornerShape(10.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(LineIcons.Moon, null, tint = Color.White, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(3.dp))
                Text("${mins / 60}:${(mins % 60).toString().padStart(2, '0')}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

internal enum class QuickKind { SLEEP, NURSE, FORMULA, DIAPER }

/** Durum kartının altındaki dört hızlı başlatma kutusu. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun QuickStartRow(
    running: Set<QuickKind>,
    nurseSide: String?,          // önerilen taraf; kayıt yoksa null
    lastMl: Int?,
    stockMl: Long = 0,
    onTap: (QuickKind) -> Unit,
    onLong: (QuickKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val haptics = com.berkeozkul.babylog.ui.motion.rememberHaptics()
    var success by remember { mutableStateOf<QuickKind?>(null) }
    val night = com.berkeozkul.babylog.ui.motion.isNightHours(Repository.now().hour)
    LaunchedEffect(success) { if (success != null) { delay(com.berkeozkul.babylog.ui.motion.Alive.SUCCESS_HOLD_MS); success = null } }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        QuickKind.entries.forEach { k ->
            val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val name = when (k) { QuickKind.SLEEP -> "Uyku"; QuickKind.NURSE -> "Emzirme"; QuickKind.FORMULA -> "Süt"; QuickKind.DIAPER -> "Bez" }
            val icon = when (k) {
                QuickKind.SLEEP -> BtIcons.Uyku
                QuickKind.NURSE -> if (nurseSide == "Sağ") BtIcons.EmzirmeSag else BtIcons.EmzirmeSol
                QuickKind.FORMULA -> BtIcons.Biberon
                QuickKind.DIAPER -> BtIcons.Bez
            }
            val isRunning = k in running
            // Gece (22–06): başlatmak için 600 ms basılı tutulur; yanlışlıkla dokunma kayıt açmaz.
            // Dokunuş artık sayfa açtığı için gece basılı tutma gerekmez: her zaman aynı davranış.
            val hold = false
            val hint = if (isRunning) "Sürüyor" else if (hold) "Basılı tutun" else when (k) {
                QuickKind.SLEEP -> "Başlat"
                QuickKind.NURSE -> if (nurseSide == "Sağ") "Sağdan başla" else "Soldan başla"
                QuickKind.FORMULA -> if (stockMl > 0) "Stok ${mlText(stockMl)}" else lastMl?.let { "$it ml" } ?: "Kaydet"
                QuickKind.DIAPER -> "Kaydet"
            }
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier.weight(1f).heightIn(min = 72.dp)
                    .pressScale(src)
                    .clip(shape)
                    .background(if (isRunning) cs.primaryContainer else DaySurface)
                    .border(if (isRunning) 2.dp else 1.dp, if (isRunning) cs.primary else DayOutline, shape)
                    .then(if (hold) Modifier.let { with(com.berkeozkul.babylog.ui.motion.AliveMods) { it.hold(cs.primary) { onTap(k) } } } else Modifier.combinedClickable(
                        interactionSource = src, indication = androidx.compose.material3.ripple(),
                        onClickLabel = hint,
                        onLongClick = null,
                    ) {
                        // Süren uyku/emzirme bitirilirken ✓ ve hafif titreşim; diğer durumlarda sayfa açılır.
                        if (isRunning) { success = k; haptics.timer() }
                        onTap(k)
                    })
                    .semantics(mergeDescendants = true) {
                        contentDescription = "$name, ${hint.lowercase()}"
                        if (isRunning) stateDescription = "sürüyor"
                    }
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                androidx.compose.animation.Crossfade(success == k, label = "quickOk") { ok ->
                    Icon(if (ok) LineIcons.Check else icon, null, tint = cs.primary, modifier = Modifier.size(22.dp))
                }
                Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = DayInk, maxLines = 1, modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics { })
                Text(hint, fontSize = 10.sp, color = cs.onSurfaceVariant, maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
            }
        }
    }
}


/** Uyku sürerken emzirme kartının altında: uyku süresi ve "Uyandı". */
@Composable
private fun SleepStrip(elapsed: String, since: String, onWake: () -> Unit) {
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(DaySurface)
            .border(1.dp, DayOutline, RoundedCornerShape(14.dp)).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(LineIcons.Moon, null, tint = cs.primary, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text("Uyuyor · $elapsed", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = DayInk, style = com.berkeozkul.babylog.ui.motion.TabularNums)
            Text("$since’den beri · emzirme uykuyu bölmez", fontSize = 12.sp, color = cs.onSurfaceVariant)
        }
        Box(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onWake).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text("Uyandı", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = cs.primary)
        }
    }
}
