package com.berkeozkul.babylog.ui

import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.SevereCold
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.db.MilkBag
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.TimeZone

private val MomBackground: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.background
private val MomSurface: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.surface
private val MomSubtle: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.surfaceSubtle
private val MomOutline: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.border
private val MomInk: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.textStrong
private val MomMuted: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.textMuted
private val MomTeal: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.action
private val MomTealSoft: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.actionContainer
private val MomSuccess: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.success
private val MomNurse: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.nurse
private val MomWarning: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.warning
private const val MOM_VITAMIN_KEY = "mom_vit"
private const val MOM_FRIDGE = "FRIDGE"
private const val MOM_FREEZER = "FREEZER"

private data class MomMood(val label: String, val stored: String, val curve: Int)
private val MOM_MOODS = listOf(
    MomMood("Zor", "😢", -2),
    MomMood("Yorgun", "😔", -1),
    MomMood("Dengeli", "😐", 0),
    MomMood("İyi", "🙂", 1),
    MomMood("Çok iyi", "😄", 2),
)

@Composable
fun MomRedesignScreen(repo: Repository, baby: Baby, modifier: Modifier = Modifier, notifier: com.berkeozkul.babylog.notify.Notifier? = null, backupIo: com.berkeozkul.babylog.data.BackupIo? = null) {
    val pageState = remember { mutableStateOf<String?>(null) }
    com.berkeozkul.babylog.ui.motion.PageSwitch(pageState.value, { it == null }, modifier) { shown ->
        MomRedesignInner(repo, baby, Modifier.fillMaxSize(), notifier, backupIo, pageState, shown)
    }
}

@Composable
private fun MomRedesignInner(repo: Repository, baby: Baby, modifier: Modifier, notifier: com.berkeozkul.babylog.notify.Notifier?, backupIo: com.berkeozkul.babylog.data.BackupIo?, pageState: androidx.compose.runtime.MutableState<String?>, shown: String?) {
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    val events by repo.eventsForDay(today).collectAsState(initial = emptyList())
    val care by repo.careSince(today.toString()).collectAsState(initial = emptyList())
    val bags by repo.milkBags().collectAsState(initial = emptyList())
    var lastEpds by remember { mutableStateOf<Event?>(null) }
    var lastPeriod by remember { mutableStateOf<Event?>(null) }
    var lastRecovery by remember { mutableStateOf<Event?>(null) }
    var recoverySheet by remember { mutableStateOf<String?>(null) }
    var weekMoods by remember { mutableStateOf<List<Event>>(emptyList()) }
    var showEpds by remember { mutableStateOf(false) }
    var page by pageState
    var supportSheet by remember { mutableStateOf(false) }
    when (shown) {
        "milk" -> { MilkStockPage(repo, { page = null }, modifier); return }
        "doctor" -> if (backupIo != null) { DoctorPage(repo, baby, backupIo, { page = null }, modifier, notifier, profile = DoctorProfile.Mother); return }
    }

    // Anne bölümü gizliliği: gizleyen telefon dışındakilerde bölüm kilitli görünür.
    var privateOwner by remember { mutableStateOf<String?>(null) }
    var myDevice by remember { mutableStateOf("") }
    var inFamily by remember { mutableStateOf(false) }
    var privacySheet by remember { mutableStateOf(false) }
    LaunchedEffect(com.berkeozkul.babylog.live.LiveBackground.tick, events) {
        myDevice = com.berkeozkul.babylog.live.LivePush.deviceId(repo)
        privateOwner = repo.getSetting(com.berkeozkul.babylog.sync.MOM_PRIVATE_DEVICE)?.ifBlank { null }
        inFamily = !repo.getSetting("sync_family_code").isNullOrBlank()
    }
    val lockedHere = privateOwner != null && privateOwner != myDevice
    if (privacySheet) DesignSheet("Anne bölümü kimde görünsün?", { privacySheet = false }) {
        val hidden = privateOwner == myDevice
        Text(
            "Ruh hali, uyku, iyileşme, EPDS ve regl kayıtları. Süt stoğu ve bebek kayıtları her durumda aileyle paylaşılır.",
            fontSize = 14.sp, lineHeight = 20.sp, color = LocalBebekColors.current.textMuted, modifier = Modifier.padding(top = 4.dp),
        )
        ChoiceTile("Yalnızca bu telefonda", hidden, Modifier.padding(top = 12.dp).fillMaxWidth(), 52) {
            scope.launch { repo.setSetting(com.berkeozkul.babylog.sync.MOM_PRIVATE_DEVICE, myDevice); privateOwner = myDevice; privacySheet = false }
        }
        ChoiceTile("Aileyle paylaş", !hidden, Modifier.padding(top = 8.dp).fillMaxWidth(), 52) {
            // Gizlemeyi yalnızca gizleyen telefon kaldırabilir.
            if (privateOwner != null && privateOwner != myDevice) return@ChoiceTile
            scope.launch { repo.setSetting(com.berkeozkul.babylog.sync.MOM_PRIVATE_DEVICE, ""); privateOwner = null; privacySheet = false }
        }
        NoteBox("Gizlediğinizde ailedeki diğer telefonlarda Anne bölümü kilitli görünür ve daha önce eşitlenmiş anne kayıtları oradan silinir. Bu telefondaki kayıtlarınız kalır.")
    }
    if (lockedHere) {
        Column(modifier.fillMaxSize().background(MomBackground)) {
            TabTopBar(repo, baby, "Anne", meta = { TopBarMeta("Gizli", LineIcons.Lock) })
            Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(LineIcons.Lock, null, tint = LocalBebekColors.current.textMuted, modifier = Modifier.size(36.dp))
                Text("Anne bölümü gizli", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = LocalBebekColors.current.textStrong, modifier = Modifier.padding(top = 14.dp))
                Text(
                    "Bu bölüm annenin telefonunda kişisel tutuluyor. Süt stoğuna ana sayfadaki “Süt” ve süt stoğu kartından ulaşabilirsiniz.",
                    fontSize = 15.sp, lineHeight = 22.sp, color = LocalBebekColors.current.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        return
    }

    LaunchedEffect(events) {
        lastEpds = repo.lastEventOfType("EPDS")
        lastPeriod = repo.lastEventOfType("PERIOD")
        lastRecovery = repo.lastEventOfType("RECOVERY")
        weekMoods = repo.eventsSince(today.minus(6, DateTimeUnit.DAY).toString()).filter { it.type == "MOOD" }
    }

    val currentMood = events.firstOrNull { it.type == "MOOD" }?.detail?.take(2)?.trim()
    val waterCount = events.count { it.type == "WATER" }
    val momSleep = events.firstOrNull { it.type == "MOMSLEEP" }?.detail
    val vitaminDone = care.any { it.itemKey == MOM_VITAMIN_KEY && it.date == today.toString() }
    val pumps = events.filter { it.type == "PUMP" }
    val pumpedMl = pumps.sumOf { Regex("(\\d+)\\s*ml", RegexOption.IGNORE_CASE).find(it.detail.orEmpty())?.groupValues?.get(1)?.toIntOrNull() ?: 0 }

    val moodEvent = events.firstOrNull { it.type == "MOOD" }
    var noteSheet by remember { mutableStateOf(false) }
    val weekDays = (6 downTo 0).map { i -> val d = today.minus(i, DateTimeUnit.DAY); d to moodOf(weekMoods.filter { it.at.startsWith(d.toString()) }.maxByOrNull { it.at }) }
    val hardStreak = weekDays.takeLast(3).all { it.second?.level == 1 }
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()
    val dayNo = birth?.daysUntil(today)?.plus(1)?.takeIf { it in 1..120 }
    val weekNo = birth?.daysUntil(today)?.div(7)?.plus(1)
    val checkup = birth?.plus(42, DateTimeUnit.DAY)
    fun updateMood(detail: String) = scope.launch {
        val e = moodEvent
        if (e == null) repo.addEvent("MOOD", detail) else repo.updateEventDetail(e.id, detail)
    }
    fun withTags(level: String, tags: List<String>) = (listOf(level) + tags).joinToString(" · ")

    LazyColumn(
        modifier.fillMaxSize().background(MomBackground),
        contentPadding = PaddingValues(bottom = 12.dp),
    ) {
        item {
            TabTopBar(repo, baby, "Anne", meta = {
                Box(Modifier.clip(RoundedCornerShape(8.dp)).clickable { privacySheet = true }.padding(vertical = 2.dp)) {
                    if (!inFamily || privateOwner == myDevice) TopBarMeta("Yalnızca sizde · değiştir", LineIcons.Lock)
                    else TopBarMeta("Aileyle paylaşılıyor · değiştir", LineIcons.Family)
                }
            })
        }
        item {
            val sleep = events.filter { it.type == "SLEEP" }.maxByOrNull { it.at }
            val sleepMin = sleep?.takeIf { it.detail == null }?.let { s ->
                runCatching<Long> {
                    val tz = kotlinx.datetime.TimeZone.currentSystemDefault()
                    val start = kotlinx.datetime.LocalDateTime.parse(s.at.take(19))
                    val startI = start.toInstant(tz)
                    (kotlinx.datetime.Clock.System.now() - startI).inWholeMinutes
                }.getOrNull()
            }
            if (sleepMin != null && sleepMin >= 10) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0x22000000), RoundedCornerShape(12.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NiniMascot(NiniState.TEA, 44.dp, priority = 5)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Anne dinlensin", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F2328))
                        Text("${baby.name} uyuyor. Şimdi senin molan.", fontSize = 14.sp, color = Color(0xFF6B6F76))
                    }
                }
            }
        }
        item {
            MomMoodCard(
                moodEvent,
                onSelect = { m -> updateMood(withTags(m.stored, moodTags(moodEvent))) },
                onTag = { t -> val tags = moodTags(moodEvent); val lvl = moodOf(moodEvent)?.stored ?: return@MomMoodCard; updateMood(withTags(lvl, if (t in tags) tags - t else tags + t)) },
                onNote = { noteSheet = true },
            )
        }
        if (hardStreak) item { MomSupportCard() }
        if (moodEvent != null) item { MomWeekCard(weekDays) }
        item { MomSleepCard(repo, Modifier.padding(top = 14.dp)) }
        item {
            MomShortcuts(
                listOf(
                    Triple(LineIcons.Fridge, "Süt stoğu", if (bags.isEmpty()) "Henüz poşet yok" else "${bags.size} poşet · ${bags.sumOf { it.ml }} ml"),
                    Triple(LineIcons.Calendar, "Doktor kontrolü", checkup?.let { "6. hafta · ${trShortDate(it)}" } ?: "Doğum sonrası 6. hafta"),
                    Triple(LineIcons.Family, "Destek", "Yakınlarınız ve 112"),
                ),
            ) { i -> when (i) { 0 -> page = "milk"; 1 -> page = "doctor"; 2 -> supportSheet = true } }
        }
        item { MomRecoveryCard(dayNo, lastRecovery, onUpdate = { recoverySheet = "update" }, onPeriod = { recoverySheet = "period" }) }
        item { MomEpdsShortCard(weekNo, lastEpds, onStart = { showEpds = true }) }
    }

    if (noteSheet) {
        var text by remember { mutableStateOf(moodTags(moodEvent).firstOrNull { it != "Uykusuz" && it != "Ağrı var" } ?: "") }
        DesignSheet("Not", { noteSheet = false }, subtitle = "Yalnızca sizde kalır") {
            Spacer(Modifier.height(12.dp))
            DesignInput(text, { text = it }, "Bugün nasıl geçti?")
            PrimaryAction("Kaydet") {
                val tags = moodTags(moodEvent).filter { it == "Uykusuz" || it == "Ağrı var" } + listOfNotNull(text.trim().replace(" · ", ", ").ifBlank { null })
                moodOf(moodEvent)?.let { updateMood(withTags(it.stored, tags)) }
                noteSheet = false
            }
        }
    }
    if (supportSheet) DesignSheet("Destek", { supportSheet = false }) {
        Text(
            "Zorlandığınızda bir yakınınızdan yardım istemek ya da doktorunuzla konuşmak iyi gelebilir. Kendinize zarar verme düşünceniz varsa hemen 112’yi arayın.",
            fontSize = 15.sp, lineHeight = 22.sp, color = MomInk, modifier = Modifier.padding(top = 8.dp),
        )
        val uri = androidx.compose.ui.platform.LocalUriHandler.current
        PrimaryAction("112’yi ara") { runCatching { uri.openUri("tel:112") } }
        SecondaryAction("Bir yakınıma yaz", Modifier.padding(top = 8.dp).fillMaxWidth()) { runCatching { uri.openUri("sms:") } }
    }
    if (recoverySheet == "update") RecoveryUpdateSheet(lastRecovery, { recoverySheet = null }) { d ->
        scope.launch { repo.addEvent("RECOVERY", d); lastRecovery = repo.lastEventOfType("RECOVERY"); recoverySheet = null }
    }
    when (recoverySheet) {
        "notes" -> RecoveryNotesSheet(repo) { recoverySheet = null; scope.launch { lastRecovery = repo.lastEventOfType("RECOVERY") } }
        "period" -> PeriodSheet(repo, notifier) { recoverySheet = null; scope.launch { lastPeriod = repo.lastEventOfType("PERIOD") } }
    }
    if (showEpds) {
        EpdsSheet(
            onDismiss = { showEpds = false },
            onDone = { score -> scope.launch { repo.addEvent("EPDS", score.toString()); lastEpds = repo.lastEventOfType("EPDS") } },
        )
    }
}

@Composable
private fun MomHeader(baby: Baby) {
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()
    val week = birth?.daysUntil(Repository.today())?.div(7)?.coerceAtLeast(0)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(week?.let { "Doğum sonrası $it. hafta" } ?: "Anne sağlığı", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MomMuted)
            Text("Sizin için", fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, color = MomInk, modifier = Modifier.padding(top = 4.dp))
        }
        Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(LineIcons.Lock, contentDescription = null, tint = MomMuted, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("Yalnızca sizde", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MomMuted)
        }
    }
}

@Composable
private fun MomMoodSection(current: String?, weekMoods: List<Event>, onSelect: (MomMood) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
        Text("Bugün nasılsınız?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MomInk)
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MOM_MOODS.forEach { mood ->
                val selected = current == mood.stored
                Column(
                    Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(10.dp)).background(if (selected) MomTealSoft else MomSurface)
                        .border(if (selected) 2.dp else 1.dp, if (selected) MomTeal else MomOutline, RoundedCornerShape(10.dp))
                        .clickable { onSelect(mood) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    BebekIcon(BebekIcons.Moods[MOM_MOODS.indexOf(mood)], size = 22.dp, tint = MomInk)
                    Spacer(Modifier.height(2.dp))
                    Text(mood.label, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = MomInk, maxLines = 1)
                }
            }
        }
        val mostCommon = weekMoods.groupBy { it.detail?.take(2)?.trim() }.maxByOrNull { it.value.size }?.key
        val label = MOM_MOODS.firstOrNull { it.stored == mostCommon }?.label
        Text(
            if (label == null) "Son 7 gün için henüz yeterli kayıt yok. Not eklemek isteğe bağlı." else "Son 7 gün: çoğunlukla “$label”. Not eklemek isteğe bağlı.",
            fontSize = 14.sp,
            color = MomMuted,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun MoodFace(curve: Int, modifier: Modifier = Modifier) {
    val dMomInk = MomInk
    Canvas(modifier) {
        val stroke = Stroke(width = 1.7.dp.toPx())
        drawCircle(dMomInk, radius = size.minDimension / 2 - 1.dp.toPx(), style = stroke)
        drawCircle(dMomInk, radius = 1.2.dp.toPx(), center = Offset(size.width * 0.37f, size.height * 0.42f))
        drawCircle(dMomInk, radius = 1.2.dp.toPx(), center = Offset(size.width * 0.63f, size.height * 0.42f))
        val y = size.height * 0.66f
        when {
            curve < 0 -> drawArc(dMomInk, 205f, 130f, false, Offset(size.width * 0.30f, y), Size(size.width * 0.40f, size.height * 0.22f), style = stroke)
            curve == 0 -> drawLine(dMomInk, Offset(size.width * 0.34f, y), Offset(size.width * 0.66f, y), strokeWidth = 1.7.dp.toPx())
            else -> drawArc(dMomInk, 25f, 130f, false, Offset(size.width * 0.30f, y - size.height * 0.15f), Size(size.width * 0.40f, size.height * 0.22f), style = stroke)
        }
    }
}

@Composable
private fun MomCareMetrics(waterMl: Int, sleep: String, vitaminDone: Boolean, onWater: () -> Unit, onVitamin: () -> Unit) {
    val dMomOutline = MomOutline
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 24.dp).fillMaxWidth().height(IntrinsicSize.Min)
            .drawBehind {
                drawLine(dMomOutline, Offset(0f, 0.5f), Offset(size.width, 0.5f), 1.dp.toPx())
                drawLine(dMomOutline, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
            },
    ) {
        val liters = "${waterMl / 1000},${(waterMl % 1000) / 100}"
        MomMetric("SU", LineIcons.Water, Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(liters, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, color = MomInk)
                Text(" / 2,5 L", fontSize = 14.sp, lineHeight = 22.sp, color = MomMuted)
            }
            Box(
                Modifier.padding(top = 8.dp).height(40.dp).clip(RoundedCornerShape(10.dp)).background(MomSurface)
                    .border(1.dp, MomOutline, RoundedCornerShape(10.dp)).clickable(onClick = onWater).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text("+ 250 ml", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MomInk) }
        }
        MomDivider()
        MomMetric("UYKU", LineIcons.Sleep, Modifier.weight(1f)) {
            Text(sleep, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, color = MomInk, maxLines = 1)
            Text("bugün", fontSize = 13.sp, color = MomMuted, modifier = Modifier.padding(top = 4.dp))
        }
        MomDivider()
        MomMetric("VİTAMİN", LineIcons.Pill, Modifier.weight(1f).clickable(onClick = onVitamin)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                if (vitaminDone) {
                    Icon(LineIcons.Check, contentDescription = null, tint = MomSuccess, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(if (vitaminDone) "Alındı" else "Bekliyor", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MomInk)
            }
            Text("Emzirme vitamini", fontSize = 13.sp, color = MomMuted, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun MomDivider() = Box(Modifier.width(1.dp).fillMaxHeight().background(MomOutline))

@Composable
private fun MomMetric(label: String, icon: ImageVector, modifier: Modifier, content: @Composable () -> Unit) {
    Column(modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MomMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MomMuted)
        }
        Spacer(Modifier.height(4.dp))
        content()
    }
}

@Composable
private fun MomEpdsCard(last: Event?, onRepeat: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MomSurface)
            .border(1.dp, MomOutline, RoundedCornerShape(14.dp)).padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Duygu durumu taraması", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MomInk, modifier = Modifier.weight(1f))
            Text("EPDS · 10 soru", fontSize = 13.sp, color = MomMuted)
        }
        Text(
            (last?.let { "Son tarama ${runCatching { trLongDate(LocalDate.parse(it.at.take(10))) }.getOrDefault(it.at.take(10))}'da yapıldı. " } ?: "") +
                "Sonuçlar yalnızca sizin cihazınızda tutulur; aile eşitlemesine dahil edilmez.",
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = MomInk,
            modifier = Modifier.padding(top = 8.dp),
        )
        Column(Modifier.padding(top = 12.dp).momTopDivider(1.dp, MomOutline).padding(top = 12.dp)) {
            Text(last?.let { "${runCatching { trLongDate(LocalDate.parse(it.at.take(10))) }.getOrDefault(it.at.take(10))} sonucu" } ?: "Henüz tarama yapılmadı", fontSize = 14.sp, color = MomMuted)
            Text(
                if (last == null) "Bu kısa tarama doğum sonrası duygu durumunuzu fark etmenize yardımcı olabilir."
                else if ((last.detail?.toIntOrNull() ?: 0) >= 10) "Puanınız, bir sağlık profesyoneliyle konuşmanın faydalı olabileceği aralıkta. Bu bir tanı değildir; birçok anne bu dönemde benzer şeyler yaşar."
                else "Puanınız düşük aralıkta. Bu bir tanı değildir; nasıl hissettiğiniz değişirse taramayı tekrarlayabilirsiniz.",
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = MomInk,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onRepeat,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MomTeal, contentColor = LocalBebekColors.current.actionContent),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(
                    if (last == null) "Taramayı başlat" else "Taramayı tekrarla",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
            Box(
                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, MomOutline, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) { Text("Destek kaynakları", fontSize = 16.sp, color = MomInk) }
        }
        Text(
            buildAnnotatedString {
                append("Kendinize zarar verme düşünceleriniz varsa şimdi ")
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("112") }
                append("'yi arayın. Bu bağlantı her zaman burada.")
            },
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = MomInk,
            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MomSubtle).padding(12.dp),
        )
    }
}

@Composable
private fun Modifier.momTopDivider(top: androidx.compose.ui.unit.Dp, color: Color): Modifier =
    background(color).padding(top = top).background(MomSurface)

@Composable
private fun MomPumpingSection(count: Int, ml: Int, onAdd: () -> Unit) {
    Column(Modifier.padding(top = 24.dp)) {
        Text("Emzirme ve sağım", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MomInk, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        Row(
            Modifier.fillMaxWidth().border(0.5.dp, MomOutline).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(3.dp).height(46.dp).clip(RoundedCornerShape(2.dp)).background(MomNurse))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Bugün sağım", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MomInk)
                Text("$count kez${if (ml > 0) " · toplam $ml ml" else ""}", fontSize = 14.sp, color = MomMuted)
            }
            Box(
                Modifier.height(44.dp).clip(RoundedCornerShape(10.dp)).background(MomSurface).border(1.dp, MomOutline, RoundedCornerShape(10.dp))
                    .clickable(onClick = onAdd).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Sağım ekle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MomInk) }
        }
    }
}

@Composable
private fun MomMilkHeader(bags: List<MilkBag>, onOpen: () -> Unit) {
    Row(Modifier.clickable(onClick = onOpen).padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
        Text("Süt stoğu", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MomInk, modifier = Modifier.weight(1f))
        Text("Toplam ${bags.sumOf { it.ml }} ml", fontSize = 14.sp, color = MomMuted)
        Icon(LineIcons.ChevronRight, null, tint = MomMuted, modifier = Modifier.padding(start = 6.dp).size(16.dp))
    }
}

@Composable
private fun MomMilkRow(bag: MilkBag, today: LocalDate, onRemove: () -> Unit) {
    val stored = runCatching { LocalDate.parse(bag.storedAt.take(10)) }.getOrNull()
    val limit = if (bag.location == MOM_FREEZER) 180 else 4
    val expiry = stored?.plus(kotlinx.datetime.DatePeriod(days = limit))
    val daysLeft = expiry?.let { today.daysUntil(it) }
    val status = when {
        daysLeft == null -> "Uygun"
        daysLeft < 0 -> "Süresi doldu"
        daysLeft == 0 -> "Bugün kullan"
        bag.location == MOM_FRIDGE -> "$daysLeft gün kaldı"
        else -> "Uygun"
    }
    val statusColor = when {
        daysLeft != null && daysLeft <= 0 -> MomWarning
        bag.location == MOM_FRIDGE -> MomSuccess
        else -> MomMuted
    }
    Row(
        Modifier.fillMaxWidth().border(0.5.dp, MomOutline).clickable(onClick = onRemove).height(52.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (bag.location == MOM_FREEZER) LineIcons.Freezer else BebekIcons.line(BebekIcons.Fridge), contentDescription = null, tint = MomMuted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(if (bag.location == MOM_FREEZER) "Dondurucu" else "Buzdolabı", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MomMuted, modifier = Modifier.width(72.dp))
        Text("${bag.ml} ml · ${trShortDateTime(bag.storedAt)}", fontSize = 15.sp, color = MomInk, modifier = Modifier.weight(1f), style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"))
        Text(status, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = statusColor, modifier = Modifier.border(1.dp, statusColor, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp))
    }
}

@Composable
private fun MomRecoverySection(lastPeriod: Event?, lastRecovery: Event?, onNotes: () -> Unit, onPeriod: () -> Unit) {
    Column(Modifier.padding(top = 24.dp)) {
        Text("İyileşme ve döngü", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MomInk, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        MomRecoveryRow("Doğum sonrası iyileşme notları", lastRecovery?.let { "Son: ${trShortDateTime(it.at.take(10))}" } ?: "Not ekle", onNotes)
        MomRecoveryRow("Adet döngüsü", lastPeriod?.let { "Son: ${trShortDateTime(it.at.take(10))}" } ?: "Henüz kayıt yok", onPeriod)
    }
}

@Composable
private fun MomRecoveryRow(title: String, meta: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().border(0.5.dp, MomOutline).clickable(onClick = onClick).padding(horizontal = 20.dp).height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 16.sp, color = MomInk, modifier = Modifier.weight(1f))
        Text(meta, fontSize = 14.sp, color = MomMuted)
    }
}



