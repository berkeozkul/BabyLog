package com.bebektakip.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.bebektakip.app.data.BackupIo
import com.bebektakip.app.data.Repository
import com.bebektakip.app.model.VACCINE_SCHEDULE
import com.bebektakip.app.notify.Notifier
import com.bebektakip.app.notify.NotifyIds
import com.bebektakip.app.notify.adjustForQuietHours
import com.bebektakip.app.notify.notificationPreferences
import com.bebektakip.app.photo.PhotoPicker
import com.bebektakip.app.sound.NoisePlayer
import com.bebektakip.app.ui.AssistantScreen
import com.bebektakip.app.ui.LineIcons
import com.bebektakip.app.ui.AppLoadingState
import com.bebektakip.app.ui.BabyProfilesScreen
import com.bebektakip.app.ui.BrandSplashScreen
import com.bebektakip.app.ui.BebekTheme
import com.bebektakip.app.ui.GrowthRedesignScreen
import com.bebektakip.app.ui.HealthScreen
import com.bebektakip.app.ui.FamilySyncScreen
import com.bebektakip.app.ui.DataAndBackupScreen
import com.bebektakip.app.ui.HelpScreen
import com.bebektakip.app.ui.HomeSettingsScreen
import com.bebektakip.app.ui.MemoriesScreen
import com.bebektakip.app.ui.MomScreen
import com.bebektakip.app.ui.MomRedesignScreen
import com.bebektakip.app.ui.MoreScreen
import com.bebektakip.app.ui.NotificationSettingsScreen
import com.bebektakip.app.ui.OnboardingScreen
import com.bebektakip.app.ui.OfflineStatusBanner
import com.bebektakip.app.ui.ProfileScreen
import com.bebektakip.app.ui.PrivacyInfoScreen
import com.bebektakip.app.ui.SoundsScreen
import com.bebektakip.app.ui.StartupErrorState
import com.bebektakip.app.ui.TodayScreen
import com.bebektakip.app.ui.TodayAdaptiveScreen
import com.bebektakip.app.sync.FamilySyncController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.catch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant

enum class Tab(val title: String) {
    TODAY("Bugün"),
    HEALTH("Sağlık"),
    MOM("Anne"),
    GROWTH("Büyüme"),
    MORE("Diğer"),
}

private val SplashBackground = androidx.compose.ui.graphics.Color(0xFF3A594A)

private enum class Overlay { NONE, PROFILE, ASSISTANT, MEMORIES, SOUNDS, FAMILY_SYNC, NOTIFICATIONS, HOME_SETTINGS, BABY_PROFILES, DATA_AND_BACKUP, PRIVACY, HELP }

@Composable
fun App(
    repo: Repository,
    notifier: Notifier,
    noisePlayer: NoisePlayer,
    photoPicker: PhotoPicker,
    backupIo: BackupIo,
    initialTab: Tab = Tab.TODAY,
    showSplash: Boolean = true,
) {
    var showsBrandSplash by remember { mutableStateOf(showSplash) }
    var startupError by remember { mutableStateOf<String?>(null) }
    val baby by remember(repo) {
        repo.baby().catch { throwable ->
            startupError = throwable.message ?: throwable.toString()
            emit(null)
        }
    }.collectAsState(initial = null)
    var tab by remember { mutableStateOf(initialTab) }
    var overlay by remember { mutableStateOf(Overlay.NONE) }
    var notificationRevision by remember { mutableStateOf(0) }
    var onboardingDone by remember { mutableStateOf<Boolean?>(null) }
    var startupRevision by remember { mutableStateOf(0) }
    var syncError by remember { mutableStateOf(false) }
    var darkMode by remember { mutableStateOf(false) }
    val appScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (!showsBrandSplash) return@LaunchedEffect
        delay(3_200)
        showsBrandSplash = false
    }

    LaunchedEffect(repo, startupRevision) {
        val completed = repo.getSetting("onboarding_completed") == "true"
        val existingUser = repo.babies().first().isNotEmpty()
        onboardingDone = completed || existingUser
        if (existingUser && !completed) repo.setSetting("onboarding_completed", "true")
    }

    LaunchedEffect(repo) {
        darkMode = repo.getSetting("appearance_dark") == "true"
    }

    LaunchedEffect(repo) {
        val sync = FamilySyncController(repo)
        while (true) {
            runCatching { sync.syncOnce() }
                .onSuccess { syncError = false }
                .onFailure { syncError = true }
            delay(5_000)
        }
    }

    // Sıradaki aşı için bir gün önce 09:00'a hatırlatma kur
    LaunchedEffect(baby?.id, notificationRevision) {
        val b = baby ?: return@LaunchedEffect
        val prefs = repo.notificationPreferences()
        if (!prefs.vaccineEnabled) {
            notifier.cancel(NotifyIds.VACCINE)
            return@LaunchedEffect
        }
        val birth = runCatching { LocalDate.parse(b.birthDate) }.getOrNull() ?: return@LaunchedEffect
        val doneKeys = repo.vaccinesDone().first().map { it.vaccineKey }.toSet()
        val today = Repository.today()
        val next = VACCINE_SCHEDULE
            .filter { it.key !in doneKeys }
            .map { it to birth.plus(DatePeriod(months = it.monthDue)) }
            .filter { (_, due) -> due > today }
            .minByOrNull { (_, due) -> due }
        if (next != null) {
            val (vaccine, due) = next
            val remindDay = due.minus(prefs.vaccineLeadDays, DateTimeUnit.DAY)
            val planned = LocalDateTime(remindDay, LocalTime(9, 0))
            val at = (if (prefs.quietEnabled) adjustForQuietHours(planned, prefs.quietStartHour, prefs.quietEndHour) else planned)
                .toInstant(TimeZone.currentSystemDefault())
                .toEpochMilliseconds()
            notifier.requestPermission()
            notifier.schedule(
                NotifyIds.VACCINE,
                "💉 Aşı hatırlatması",
                "${b.name} için ${vaccine.name} planlanan tarih: $due",
                at
            )
        }
    }

    BebekTheme(darkOverride = darkMode) {
      // Paint the whole window, including the areas under the status and home bars.
      Box(Modifier.fillMaxSize().background(if (showsBrandSplash) SplashBackground else MaterialTheme.colorScheme.background)) {
        if (showsBrandSplash) {
            BrandSplashScreen()
            return@BebekTheme
        }

        if (startupError != null) {
            StartupErrorState(startupError ?: "Bilinmeyen hata", onRetry = {
                startupError = null
                onboardingDone = null
                startupRevision++
            })
            return@BebekTheme
        }

        if (onboardingDone == null) {
            AppLoadingState(baby?.name)
            return@BebekTheme
        }

        if (onboardingDone == false) {
            OnboardingScreen(repo) {
                onboardingDone = true
                appScope.launch { repo.setSetting("onboarding_completed", "true") }
            }
            return@BebekTheme
        }

        if (baby == null) {
            // İlk açılış: bebek profili oluşturulmadan diğer ekranların anlamı yok
            ProfileScreen(repo = repo, baby = null)
            return@BebekTheme
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                BabyLogBottomNavigation(
                    selected = if (overlay == Overlay.NONE) tab else null,
                    onSelect = {
                        overlay = Overlay.NONE
                        tab = it
                    },
                )
            }
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
            if (syncError) OfflineStatusBanner(onRetry = { syncError = false })
            val mod = Modifier.weight(1f)
            when (overlay) {
                Overlay.PROFILE -> Column(mod) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        TextButton(onClick = { overlay = Overlay.NONE }) {
                            Text("← Geri", fontWeight = FontWeight.Bold)
                        }
                    }
                    ProfileScreen(repo, baby, backupIo = backupIo)
                }

                Overlay.ASSISTANT -> Column(mod) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        TextButton(onClick = { overlay = Overlay.NONE }) {
                            Text("← Geri", fontWeight = FontWeight.Bold)
                        }
                    }
                    AssistantScreen(repo, baby!!)
                }

                Overlay.MEMORIES -> Column(mod) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        TextButton(onClick = { overlay = Overlay.NONE }) {
                            Text("← Geri", fontWeight = FontWeight.Bold)
                        }
                    }
                    MemoriesScreen(repo, photoPicker)
                }

                Overlay.SOUNDS -> Column(mod) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        TextButton(onClick = { overlay = Overlay.NONE }) {
                            Text("← Geri", fontWeight = FontWeight.Bold)
                        }
                    }
                    SoundsScreen(noisePlayer)
                }

                Overlay.FAMILY_SYNC -> Column(mod) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        TextButton(onClick = { overlay = Overlay.NONE }) {
                            Text("← Geri", fontWeight = FontWeight.Bold)
                        }
                    }
                    FamilySyncScreen(repo)
                }

                Overlay.NOTIFICATIONS -> Column(mod) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        TextButton(onClick = {
                            notificationRevision++
                            overlay = Overlay.NONE
                        }) { Text("← Geri", fontWeight = FontWeight.Bold) }
                    }
                    NotificationSettingsScreen(repo, notifier)
                }

                Overlay.HOME_SETTINGS -> Column(mod) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        TextButton(onClick = { overlay = Overlay.NONE }) { Text("← Geri", fontWeight = FontWeight.Bold) }
                    }
                    HomeSettingsScreen(repo)
                }

                Overlay.BABY_PROFILES -> Column(mod) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        TextButton(onClick = { overlay = Overlay.NONE }) { Text("← Geri", fontWeight = FontWeight.Bold) }
                    }
                    BabyProfilesScreen(repo)
                }

                Overlay.DATA_AND_BACKUP -> OverlayPage(mod, onBack = { overlay = Overlay.NONE }) {
                    DataAndBackupScreen(repo, backupIo, Modifier.weight(1f))
                }

                Overlay.PRIVACY -> OverlayPage(mod, onBack = { overlay = Overlay.NONE }) {
                    PrivacyInfoScreen(repo, Modifier.weight(1f))
                }

                Overlay.HELP -> OverlayPage(mod, onBack = { overlay = Overlay.NONE }) {
                    HelpScreen(Modifier.weight(1f))
                }

                Overlay.NONE -> when (tab) {
                    Tab.TODAY -> TodayAdaptiveScreen(
                        repo, baby!!, notifier, mod,
                        darkMode = darkMode,
                        onOpenProfile = { overlay = Overlay.PROFILE },
                        onOpenAssistant = { overlay = Overlay.ASSISTANT },
                        onOpenMemories = { overlay = Overlay.MEMORIES },
                    )
                    Tab.HEALTH -> HealthScreen(repo, baby!!, backupIo, mod)
                    Tab.MOM -> MomRedesignScreen(repo, baby!!, mod)
                    Tab.GROWTH -> GrowthRedesignScreen(repo, baby!!, mod)
                    Tab.MORE -> MoreScreen(
                        modifier = mod,
                        onMemories = { overlay = Overlay.MEMORIES },
                        onSounds = { overlay = Overlay.SOUNDS },
                        onAssistant = { overlay = Overlay.ASSISTANT },
                        onFamilySync = { overlay = Overlay.FAMILY_SYNC },
                        onDataAndBackup = { overlay = Overlay.DATA_AND_BACKUP },
                        onPrivacy = { overlay = Overlay.PRIVACY },
                        onHelp = { overlay = Overlay.HELP },
                        onNotifications = { overlay = Overlay.NOTIFICATIONS },
                        onHomeSettings = { overlay = Overlay.HOME_SETTINGS },
                        onBabyProfiles = { overlay = Overlay.BABY_PROFILES },
                        darkMode = darkMode,
                        onDarkModeChange = { enabled ->
                            darkMode = enabled
                            appScope.launch { repo.setSetting("appearance_dark", enabled.toString()) }
                        },
                    )
                }
            }
            }
        }
    }
  }
    }

@Composable
private fun OverlayPage(
    modifier: Modifier,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            TextButton(onClick = onBack) { Text("← Geri", fontWeight = FontWeight.Bold) }
        }
        content()
    }
}

@Composable
private fun BabyLogBottomNavigation(selected: Tab?, onSelect: (Tab) -> Unit) {
    val colors = com.bebektakip.app.ui.LocalBebekColors.current
    val dark = colors == com.bebektakip.app.ui.BebekDarkColors
    Column(Modifier.fillMaxWidth().background(colors.background).navigationBarsPadding()) {
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
        Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 4.dp)) {
            Tab.entries.forEach { item ->
                val isSelected = selected == item
                val color = when {
                    !isSelected -> colors.textMuted
                    dark -> colors.textStrong
                    else -> com.bebektakip.app.ui.BebekPrimitives.Teal700
                }
                val icon = when (item) {
                    Tab.TODAY -> com.bebektakip.app.ui.BebekIcons.Today
                    Tab.HEALTH -> com.bebektakip.app.ui.BebekIcons.Health
                    Tab.MOM -> com.bebektakip.app.ui.BebekIcons.Mom
                    Tab.GROWTH -> com.bebektakip.app.ui.BebekIcons.Growth
                    Tab.MORE -> com.bebektakip.app.ui.BebekIcons.More
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .semantics { this.selected = isSelected }
                        .clickable(role = Role.Tab) { onSelect(item) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Spacer(
                            Modifier
                                .align(Alignment.TopCenter)
                                .width(32.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                                .background(colors.action)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        com.bebektakip.app.ui.BebekIcon(
                            icon,
                            size = 24.dp,
                            tint = color,
                            strokeWidth = if (isSelected) 2.25f else 1.5f,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            item.title,
                            color = color,
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
