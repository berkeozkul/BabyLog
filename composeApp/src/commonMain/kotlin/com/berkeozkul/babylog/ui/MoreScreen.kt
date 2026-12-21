package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

private data class MorePalette(
    val background: Color, val surface: Color, val border: Color, val text: Color,
    val muted: Color, val success: Color, val warning: Color, val button: Color,
)

private val MoreLight = MorePalette(
    BebekLightColors.background, BebekLightColors.surface, BebekLightColors.border, BebekLightColors.textStrong,
    BebekLightColors.textMuted, BebekLightColors.success, BebekLightColors.warning, BebekLightColors.surfaceSubtle,
)

@Composable
fun MoreScreen(
    modifier: Modifier = Modifier,
    onMemories: () -> Unit,
    onSounds: () -> Unit,
    onAssistant: () -> Unit,
    onFamilySync: () -> Unit,
    onDataAndBackup: () -> Unit,
    onPrivacy: () -> Unit,
    onHelp: () -> Unit,
    onNotifications: () -> Unit,
    onHomeSettings: () -> Unit,
    onBabyProfiles: () -> Unit,
    onShift: () -> Unit = {},
    onVoice: () -> Unit = {},
    onExplore: () -> Unit = {},
    repo: com.berkeozkul.babylog.data.Repository? = null,
    baby: com.berkeozkul.babylog.db.Baby? = null,
    backupIo: com.berkeozkul.babylog.data.BackupIo? = null,
    photoPicker: com.berkeozkul.babylog.photo.PhotoPicker? = null,
    onDoctor: () -> Unit = {},
    settings: Boolean = false,
    onSettings: (Boolean) -> Unit = {},
) {
    val routinesState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    com.berkeozkul.babylog.ui.motion.PageSwitch(routinesState.value && !settings, { !it }, modifier) { shown ->
        MoreInner(modifier = Modifier.fillMaxSize(), onMemories = onMemories, onSounds = onSounds, onAssistant = onAssistant, onFamilySync = onFamilySync, onDataAndBackup = onDataAndBackup, onPrivacy = onPrivacy, onHelp = onHelp, onNotifications = onNotifications, onHomeSettings = onHomeSettings, onBabyProfiles = onBabyProfiles, onShift = onShift, onVoice = onVoice, onExplore = onExplore, repo = repo, baby = baby, backupIo = backupIo, photoPicker = photoPicker, onDoctor = onDoctor, settings = settings, onSettings = onSettings, routinesState = routinesState, shownRoutines = shown)
    }
}

@Composable
private fun MoreInner(
    modifier: Modifier = Modifier,
    onMemories: () -> Unit,
    onSounds: () -> Unit,
    onAssistant: () -> Unit,
    onFamilySync: () -> Unit,
    onDataAndBackup: () -> Unit,
    onPrivacy: () -> Unit,
    onHelp: () -> Unit,
    onNotifications: () -> Unit,
    onHomeSettings: () -> Unit,
    onBabyProfiles: () -> Unit,
    onShift: () -> Unit = {},
    onVoice: () -> Unit = {},
    onExplore: () -> Unit = {},
    repo: com.berkeozkul.babylog.data.Repository? = null,
    baby: com.berkeozkul.babylog.db.Baby? = null,
    backupIo: com.berkeozkul.babylog.data.BackupIo? = null,
    photoPicker: com.berkeozkul.babylog.photo.PhotoPicker? = null,
    onDoctor: () -> Unit = {},
    settings: Boolean = false,
    onSettings: (Boolean) -> Unit = {},
    routinesState: androidx.compose.runtime.MutableState<Boolean>,
    shownRoutines: Boolean,
) {
    val colors = MoreLight
    val c = LocalBebekColors.current
    var feature by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var category by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    // Geri dönüşte kayarak girsin: hub için ayarlar/kategori/özellik, kategori sayfası için özellik kapanınca.
    val backMod = com.berkeozkul.babylog.ui.motion.rememberBackEnter(settings || feature != null || category != null)
    val catBackMod = com.berkeozkul.babylog.ui.motion.rememberBackEnter(feature != null)
    var cameFromFeature by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    if (settings) {
        com.berkeozkul.babylog.ui.motion.PageEnter { MoreSettingsPage(repo, baby, modifier, onBack = { onSettings(false) }, onBabyProfiles, onFamilySync, onHomeSettings, onNotifications, onVoice, onDataAndBackup, onPrivacy, onHelp) }
        return
    }
    var routines by routinesState
    if (shownRoutines && repo != null) { RoutinesPage(repo, baby?.name.orEmpty(), { routines = false }, modifier); return }
    if (repo != null) when (feature) {
        "tummy" -> { com.berkeozkul.babylog.ui.motion.PageEnter { TummyTimePage(repo, { feature = null }, modifier) }; return }
        "cry" -> { com.berkeozkul.babylog.ui.motion.PageEnter { CryPage(repo, { feature = null }, onSounds, modifier) }; return }
        "stock" -> { com.berkeozkul.babylog.ui.motion.PageEnter { StockPage(repo, { feature = null }, modifier) }; return }
        "solids" -> { com.berkeozkul.babylog.ui.motion.PageEnter { SolidsPage(repo, { feature = null }, modifier) }; return }
        "sleepplan" -> { com.berkeozkul.babylog.ui.motion.PageEnter { SleepPlanPage(repo, { feature = null }, modifier) }; return }
        "rest" -> { com.berkeozkul.babylog.ui.motion.PageEnter { ParentRestPage(repo, baby?.name.orEmpty(), { feature = null }, modifier) }; return }
        "year" -> { com.berkeozkul.babylog.ui.motion.PageEnter { YearSummaryPage(repo, baby?.name.orEmpty(), backupIo, { feature = null }, modifier) }; return }
        "caregiver" -> { com.berkeozkul.babylog.ui.motion.PageEnter { CaregiverPage(repo, baby?.name.orEmpty(), backupIo, { feature = null }, onFamilySync, modifier) }; return }
        "book" -> { com.berkeozkul.babylog.ui.motion.PageEnter { FirstYearBookPage(repo, baby?.name.orEmpty(), baby?.birthDate.orEmpty(), backupIo, { feature = null }, modifier) }; return }
        "appts" -> { com.berkeozkul.babylog.ui.motion.PageEnter { AppointmentsPage(repo, backupIo, { feature = null }, { HealthDeepLink.openDoctor = true; onDoctor() }, { HealthDeepLink.openReport = true; onDoctor() }, modifier) }; return }
        "monthly" -> { com.berkeozkul.babylog.ui.motion.PageEnter { MonthlyPhotoPage(repo, baby?.birthDate.orEmpty(), photoPicker, backupIo, { feature = null }, modifier) }; return }
        "travel" -> { com.berkeozkul.babylog.ui.motion.PageEnter { TravelPage(repo, { feature = null }, modifier) }; return }
        "dev" -> { if (baby != null) { com.berkeozkul.babylog.ui.motion.PageEnter { DevelopmentPage(repo, baby, { feature = null }, modifier, photoPicker) }; return } }
        "teeth" -> { if (baby != null) { com.berkeozkul.babylog.ui.motion.PageEnter { TeethPage(repo, baby, { feature = null }, modifier) }; return } }
        "emergency" -> { com.berkeozkul.babylog.ui.motion.PageEnter { EmergencyCardPage(repo, baby?.birthDate.orEmpty(), backupIo, baby?.name.orEmpty(), { feature = null }, modifier) }; return }
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    if (repo == null || baby == null) return
    val open: (String) -> Unit = { id ->
        scope.launch { FeatureUsage.recordOpen(repo, id) }
        val f = FeatureRegistry.byId(id)
        when {
            f?.home == FeatureHome.Health -> { HealthDeepLink.openFeature = id; onDoctor() }
            id == "memories" -> onMemories()
            id == "sounds" -> onSounds()
            id == "voice" -> onVoice()
            id == "explore" -> onExplore()
            id == "routines" -> routines = true
            id == "family" -> onFamilySync()
            id == "shift" -> onShift()
            else -> { feature = id; cameFromFeature = true }
        }
    }
    val cat = category?.let { n -> MoreCategory.entries.firstOrNull { it.name == n } }
    if (cat != null) {
        // Özellikten geri dönüşte kategori geri-kayma ile girer; hub'dan ilk açılışta ileri giriş.
        if (cameFromFeature) MoreCategoryPage(repo, baby, cat, open, { category = null }, modifier.then(catBackMod))
        else com.berkeozkul.babylog.ui.motion.PageEnter { MoreCategoryPage(repo, baby, cat, open, { category = null }, modifier) }
        return
    }
    MoreHub(repo, baby, open, { category = it.name; cameFromFeature = false }, { onSettings(true) }, onAssistant, modifier.then(backMod))
}

@Composable
private fun kotlinx.coroutines.flow.Flow<List<com.berkeozkul.babylog.db.Milestone>>.androidx_collect(): Int? {
    val v by collectAsState(initial = null)
    return v?.size
}

internal val GearIcon: ImageVector get() = BebekIcons.line(
    "M12 15a3 3 0 100-6 3 3 0 000 6zM19.4 15a1.7 1.7 0 00.3 1.8l.1.1a2 2 0 11-2.8 2.8l-.1-.1a1.7 1.7 0 00-1.8-.3 1.7 1.7 0 00-1 1.5V21a2 2 0 11-4 0v-.1a1.7 1.7 0 00-1.1-1.5 1.7 1.7 0 00-1.8.3l-.1.1a2 2 0 11-2.8-2.8l.1-.1a1.7 1.7 0 00.3-1.8 1.7 1.7 0 00-1.5-1H3a2 2 0 110-4h.1a1.7 1.7 0 001.5-1.1 1.7 1.7 0 00-.3-1.8l-.1-.1a2 2 0 112.8-2.8l.1.1a1.7 1.7 0 001.8.3H9a1.7 1.7 0 001-1.5V3a2 2 0 114 0v.1a1.7 1.7 0 001 1.5 1.7 1.7 0 001.8-.3l.1-.1a2 2 0 112.8 2.8l-.1.1a1.7 1.7 0 00-.3 1.8V9a1.7 1.7 0 001.5 1H21a2 2 0 110 4h-.1a1.7 1.7 0 00-1.5 1z"
)

@Composable
private fun MoreHeader(t: String) = Text(t, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = LocalBebekColors.current.textStrong,
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp))

@Composable
private fun MoreCard(content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
        .border(1.dp, c.border, RoundedCornerShape(14.dp))) { content() }
}

@Composable
private fun MoreDivider() = Box(Modifier.fillMaxWidth().height(1.dp).background(LocalBebekColors.current.border))

@Composable
private fun MoreLinkRow(icon: ImageVector, label: String, value: String, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Row(
        Modifier.fillMaxWidth().height(52.dp).clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = c.textStrong, modifier = Modifier.size(20.dp))
        Text(label, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f), maxLines = 1)
        if (value.isNotEmpty()) Text(value, fontSize = 13.sp, color = c.textMuted, maxLines = 1)
        Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun MoreSettingsPage(
    repo: com.berkeozkul.babylog.data.Repository?, baby: com.berkeozkul.babylog.db.Baby?, modifier: Modifier, onBack: () -> Unit,
    onBabyProfiles: () -> Unit, onFamily: () -> Unit, onAppearance: () -> Unit, onNotifications: () -> Unit, onVoice: () -> Unit,
    onBackup: () -> Unit, onPrivacy: () -> Unit, onHelp: () -> Unit,
) {
    val voice = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
    androidx.compose.runtime.LaunchedEffect(repo) {
        if (repo != null) { voice.value = repo.getSetting("voice_added")?.split(",")?.count { id -> VOICE_COMMANDS.any { it.first == id } } ?: 0; Members.load(repo) }
    }
    val members = Members.all.values.count { it.name.isNotBlank() }
    DetailPage("Ayarlar", onBack, modifier) {
        MoreHeader("Uygulama")
        MoreCard {
            MoreLinkRow(LineIcons.Grid, "Görünüm", AccentStore.current.label, onAppearance)
            MoreDivider()
            MoreLinkRow(LineIcons.Bell, "Bildirimler", "", onNotifications)
            MoreDivider()
            MoreLinkRow(LineIcons.Mic, "Sesli kısayollar", voice.value?.let { "$it / ${VOICE_COMMANDS.size}" }.orEmpty(), onVoice)
        }
        MoreHeader("Veri ve destek")
        MoreCard {
            MoreLinkRow(LineIcons.Cloud, "Yedekleme", "", onBackup)
            MoreDivider()
            MoreLinkRow(LineIcons.Lock, "Gizlilik", "", onPrivacy)
            MoreDivider()
            MoreLinkRow(LineIcons.Help, "Yardım", "", onHelp)
        }
        Text("BabyLog $APP_VERSION", fontSize = 13.sp, color = LocalBebekColors.current.textMuted,
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}





