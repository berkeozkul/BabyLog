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
private val MomInk: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.textStrong
private const val MOM_VITAMIN_KEY = "mom_vit"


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
















