package com.berkeozkul.babylog

import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import com.berkeozkul.babylog.ui.dismissKeyboardOnTap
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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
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
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.model.VACCINE_SCHEDULE
import com.berkeozkul.babylog.notify.Notifier
import com.berkeozkul.babylog.notify.NotifyIds
import com.berkeozkul.babylog.notify.adjustForQuietHours
import com.berkeozkul.babylog.notify.notificationPreferences
import com.berkeozkul.babylog.photo.PhotoPicker
import com.berkeozkul.babylog.sound.NoisePlayer
import com.berkeozkul.babylog.ui.AssistantScreen
import com.berkeozkul.babylog.ui.LineIcons
import com.berkeozkul.babylog.ui.AppLoadingState
import com.berkeozkul.babylog.ui.BabyProfilesScreen
import com.berkeozkul.babylog.ui.BrandSplashScreen
import com.berkeozkul.babylog.ui.AppTheme
import com.berkeozkul.babylog.ui.GrowthRedesignScreen
import com.berkeozkul.babylog.ui.HealthScreen
import com.berkeozkul.babylog.ui.FamilySyncScreen
import com.berkeozkul.babylog.ui.DataAndBackupScreen
import com.berkeozkul.babylog.ui.HelpScreen
import com.berkeozkul.babylog.ui.WakeWindowSettingsScreen
import com.berkeozkul.babylog.ui.HomeSettingsScreen
import com.berkeozkul.babylog.ui.MemoriesScreen
import com.berkeozkul.babylog.ui.MomScreen
import com.berkeozkul.babylog.ui.MomRedesignScreen
import com.berkeozkul.babylog.ui.MoreScreen
import com.berkeozkul.babylog.ui.NotificationSettingsScreen
import com.berkeozkul.babylog.ui.OnboardingScreen
import com.berkeozkul.babylog.ui.OfflineStatusBanner
import com.berkeozkul.babylog.ui.ProfileScreen
import com.berkeozkul.babylog.ui.PrivacyInfoScreen
import com.berkeozkul.babylog.ui.SoundsScreen
import com.berkeozkul.babylog.ui.ExploreScreen
import com.berkeozkul.babylog.ui.StartupErrorState
import com.berkeozkul.babylog.ui.TodayAdaptiveScreen
import com.berkeozkul.babylog.sync.FamilySyncController
import com.berkeozkul.babylog.sync.toFamilyError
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
    TODAY("Ana sayfa"),
    HEALTH("Sağlık"),
    MOM("Anne"),
    GROWTH("Büyüme"),
    MORE("Diğer"),
}


private enum class Overlay { NONE, PROFILE, ASSISTANT, MEMORIES, SOUNDS, FAMILY_SYNC, NOTIFICATIONS, HOME_SETTINGS, BABY_PROFILES, DATA_AND_BACKUP, PRIVACY, HELP, WAKE_WINDOW, SHIFT, VOICE, EXPLORE, DEV }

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
    var moreSettings by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var wakeFromHome by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(com.berkeozkul.babylog.ui.FamilyInviteLink.pendingCode) {
        if (com.berkeozkul.babylog.ui.FamilyInviteLink.pendingCode != null) overlay = Overlay.FAMILY_SYNC
    }
    var notificationRevision by remember { mutableStateOf(0) }
    var onboardingDone by remember { mutableStateOf<Boolean?>(null) }
    com.berkeozkul.babylog.sound.NowPlaying.player = noisePlayer
    var startupRevision by remember { mutableStateOf(0) }
    var syncError by remember { mutableStateOf(false) }
    var syncErrorText by remember { mutableStateOf<String?>(null) }
    val appScope = rememberCoroutineScope()

    LaunchedEffect(com.berkeozkul.babylog.ui.AccentStore.ready) {
        if (!showsBrandSplash || !com.berkeozkul.babylog.ui.AccentStore.ready) return@LaunchedEffect
        delay(3_200)
        showsBrandSplash = false
    }

    LaunchedEffect(repo, startupRevision) {
        val completed = repo.getSetting("onboarding_completed") == "true"
        val existingUser = repo.babies().first().isNotEmpty()
        onboardingDone = completed || existingUser
        if (existingUser && !completed) repo.setSetting("onboarding_completed", "true")
    }

    // Seçili aksanı yükle; cinsiyet değişip aksan yeni listede yoksa Yeşil'e döner.
    LaunchedEffect(repo) { com.berkeozkul.babylog.ui.AccentStore.restore(repo); com.berkeozkul.babylog.ui.MyRole.load(repo); com.berkeozkul.babylog.ui.TravelTime.load(repo) }
    LaunchedEffect(repo, baby?.id, baby?.gender) {
        // Bebek henüz yüklenmediyse denetleme: aksi hâlde kayıtlı renk yanlışlıkla Yeşil'e döner.
        val b = baby ?: return@LaunchedEffect
        com.berkeozkul.babylog.ui.AccentStore.load(repo, b.gender)
    }

    // Bu telefonun push adreslerini (iOS canlı etkinlik) aileye kaydet
    val pushTokens = com.berkeozkul.babylog.live.LivePush.tokens.toMap()
    LaunchedEffect(repo, pushTokens) {
        if (pushTokens.isNotEmpty()) com.berkeozkul.babylog.live.LivePush.registerAll(repo)
    }

    // Saat seçicide son kullanılan mod
    LaunchedEffect(repo) {
        com.berkeozkul.babylog.ui.NiniPrefs.animations = repo.getSetting(com.berkeozkul.babylog.ui.NiniPrefs.ANIM_KEY) != "false"
        com.berkeozkul.babylog.ui.NiniPrefs.seasonal = repo.getSetting(com.berkeozkul.babylog.ui.NiniPrefs.SEASON_KEY) != "false"
        com.berkeozkul.babylog.ui.motion.HapticPrefs.enabled = repo.getSetting("sync_" + com.berkeozkul.babylog.ui.motion.HapticPrefs.KEY) != "false"
        repo.getSetting(com.berkeozkul.babylog.ui.TimePickerPrefs.KEY)?.let { s ->
            com.berkeozkul.babylog.ui.TimeMode.entries.firstOrNull { it.name == s }?.let { com.berkeozkul.babylog.ui.TimePickerPrefs.mode = it }
        }
        androidx.compose.runtime.snapshotFlow { com.berkeozkul.babylog.ui.TimePickerPrefs.mode }.collect { repo.setSetting(com.berkeozkul.babylog.ui.TimePickerPrefs.KEY, it.name) }
    }

    LaunchedEffect(repo) {
        val sync = FamilySyncController(repo)
        // Anlık: başka telefon yazınca websocket sinyali eşitleme döngüsünü hemen uyandırır.
        launch { com.berkeozkul.babylog.sync.FamilyRealtime.run({ sync.realtimeParams() }, { sync.realtimeChannel() }) { com.berkeozkul.babylog.sync.SyncKick.remote() } }
        // Yeni gelen adres (ör. sessiz push "device") da kaydedilsin.
        var registeredTokens = emptyMap<String, String>()
        var tick = 0
        while (true) {
            // Yönetici: yeni üye katıldıysa bilgi bildirimi (her ~30 sn'de bir bakılır)
            if (tick % 6 == 0 && sync.familyCode()?.isNotBlank() == true)
                runCatching { com.berkeozkul.babylog.ui.MyRole.update(repo, sync.familyInfo()) }
            if (tick++ % 6 == 0 && sync.familyCode()?.isNotBlank() == true) {
                sync.takeMemberEvents().forEachIndexed { i, text ->
                    com.berkeozkul.babylog.ui.motion.SyncStatus.welcome = text
                    notifier.schedule("member_join_" + kotlinx.datetime.Clock.System.now().toEpochMilliseconds() + "_" + i, "Aile", text,
                        kotlinx.datetime.Clock.System.now().toEpochMilliseconds() + 1_000)
                }
            }
            com.berkeozkul.babylog.ui.motion.SyncStatus.syncing = true
            runCatching { sync.syncOnce() }
                .also {
                    com.berkeozkul.babylog.ui.motion.SyncStatus.syncing = false
                    com.berkeozkul.babylog.ui.motion.SyncStatus.lastOk = it.getOrNull() == true
                    com.berkeozkul.babylog.ui.motion.SyncStatus.hasFamily = sync.familyCode()?.isNotBlank() == true
                    com.berkeozkul.babylog.ui.motion.SyncStatus.offline = com.berkeozkul.babylog.ui.motion.SyncStatus.hasFamily && it.isFailure
                }
                .onSuccess {
                    syncError = false
                    if (registeredTokens != com.berkeozkul.babylog.live.LivePush.tokens.toMap() && sync.familyCode()?.isNotBlank() == true && com.berkeozkul.babylog.live.LivePush.tokens.isNotEmpty()) {
                        com.berkeozkul.babylog.live.LivePush.registerAll(repo)
                        registeredTokens = com.berkeozkul.babylog.live.LivePush.tokens.toMap()
                    }
                }
                .onFailure { syncError = true; syncErrorText = if (it.toFamilyError() == com.berkeozkul.babylog.sync.FamilyError.QUOTA) com.berkeozkul.babylog.sync.FamilyError.QUOTA.message
                    else ((it as? com.berkeozkul.babylog.sync.FamilyException)?.let { e -> "${e.code} ${e.detail}" } ?: "${it::class.simpleName}: ${it.message}").take(220) }
            // Veri kotası: anlık kanal bağlıyken değişiklikler zaten sinyalle gelir, yoklama seyrek yapılır.
            // Sunucu kotası dolduysa 15 dk'da bir dene (yeni kayıt ya da "Tekrar dene" yine hemen tetikler).
            val quota = syncError && syncErrorText == com.berkeozkul.babylog.sync.FamilyError.QUOTA.message
            com.berkeozkul.babylog.sync.SyncKick.await(when {
                quota -> 15 * 60_000L
                com.berkeozkul.babylog.sync.FamilyRealtime.connected -> 60_000L
                else -> 20_000L
            })
        }
    }

    // Süt stoğu son kullanma hatırlatmaları
    val milkBagsForNotify by repo.milkBags().collectAsState(initial = null)
    LaunchedEffect(milkBagsForNotify, notificationRevision) {
        milkBagsForNotify?.let { com.berkeozkul.babylog.notify.MilkReminder.reschedule(repo, notifier, it) }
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
                "Aşı hatırlatması",
                "${b.name} için ${vaccine.name} planlanan tarih: $due",
                at
            )
        }
    }

    AppTheme(com.berkeozkul.babylog.ui.AccentStore.current) {
    androidx.compose.runtime.CompositionLocalProvider(com.berkeozkul.babylog.ui.motion.LocalReduceMotion provides com.berkeozkul.babylog.ui.motion.rememberReduceMotion()) {
      // Paint the whole window, including the areas under the status and home bars.
      Box(Modifier.fillMaxSize().background(if (showsBrandSplash) com.berkeozkul.babylog.ui.SplashStart else MaterialTheme.colorScheme.background)) {
        if (showsBrandSplash) {
            if (com.berkeozkul.babylog.ui.AccentStore.ready) BrandSplashScreen()
            return@CompositionLocalProvider
        }

        if (startupError != null) {
            StartupErrorState(startupError ?: "Bilinmeyen hata", onRetry = {
                startupError = null
                onboardingDone = null
                startupRevision++
            })
            return@CompositionLocalProvider
        }

        if (onboardingDone == null) {
            AppLoadingState(baby?.name, Modifier.windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.safeDrawing))
            return@CompositionLocalProvider
        }

        val appLockOn by androidx.compose.runtime.produceState<Boolean?>(null, overlay) { value = repo.getSetting("privacy_app_lock") == "true" }
        val momLockOn by androidx.compose.runtime.produceState(false, overlay) { value = repo.getSetting("privacy_mom_lock") == "true" }
        val appLocked by com.berkeozkul.babylog.security.AppLock.locked.collectAsState()
        val momUnlocked by com.berkeozkul.babylog.security.AppLock.momUnlocked.collectAsState()
        if (onboardingDone == true && appLockOn == null) {
            AppLoadingState(baby?.name, Modifier.windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.safeDrawing))
            return@CompositionLocalProvider
        }
        if (onboardingDone == true && appLockOn == true && appLocked) {
            com.berkeozkul.babylog.ui.LockGate(
                "BabyLog kilitli", "Devam etmek için kimliğinizi doğrulayın.", "Uygulamanın kilidini aç",
                Modifier.windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.safeDrawing),
            ) { com.berkeozkul.babylog.security.AppLock.locked.value = false; com.berkeozkul.babylog.security.AppLock.momUnlocked.value = true }
            return@CompositionLocalProvider
        }

        if (onboardingDone == false) {
            val obState = remember { androidx.compose.animation.core.MutableTransitionState(false) }.apply { targetState = true }
            val obReduce = com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current
            androidx.compose.animation.AnimatedVisibility(obState, enter = com.berkeozkul.babylog.ui.motion.Motion.flowEnter(com.berkeozkul.babylog.ui.motion.flowRisePx(), obReduce)) {
            OnboardingScreen(repo, photoPicker, notifier, onInvite = { overlay = Overlay.FAMILY_SYNC }) {
                onboardingDone = true
                appScope.launch { repo.setSetting("onboarding_completed", "true") }
            }
            }
            return@CompositionLocalProvider
        }

        if (baby == null) {
            // İlk açılış: bebek profili oluşturulmadan diğer ekranların anlamı yok
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.safeDrawing).dismissKeyboardOnTap()) { ProfileScreen(repo = repo, baby = null) }
            return@CompositionLocalProvider
        }
        com.berkeozkul.babylog.ui.HideKeyboardOn(overlay, tab)
        Scaffold(
            modifier = Modifier.dismissKeyboardOnTap(),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                BabyLogBottomNavigation(
                    selected = if (overlay == Overlay.NONE) tab else null,
                    onSelect = {
                        if (it != tab || overlay == Overlay.NONE) moreSettings = false
                        overlay = Overlay.NONE
                        tab = it
                    },
                )
            }
        ) { padding ->
            Column(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            if (syncError) OfflineStatusBanner(detail = syncErrorText, onRetry = { com.berkeozkul.babylog.sync.SyncKick.remote() })
            val shiftPx = com.berkeozkul.babylog.ui.motion.maxShiftPx()
            val reduceMotion = com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current
            androidx.compose.animation.AnimatedContent(
                overlay, Modifier.weight(1f).background(MaterialTheme.colorScheme.background),
                transitionSpec = { com.berkeozkul.babylog.ui.motion.Motion.detail(this, targetState.ordinal > initialState.ordinal, shiftPx, reduceMotion) },
                label = "overlay",
            ) { overlayNow ->
            androidx.compose.runtime.CompositionLocalProvider(com.berkeozkul.babylog.ui.motion.LocalInPageTransition provides transition.isRunning) {
            val mod = Modifier.fillMaxSize()
            when (overlayNow) {
                Overlay.PROFILE -> BabyProfilesScreen(repo, photoPicker, mod, onBack = { overlay = Overlay.NONE })

                Overlay.ASSISTANT -> AssistantScreen(repo, baby!!, mod, onBack = { overlay = Overlay.NONE }, picker = photoPicker)

                Overlay.MEMORIES -> MemoriesScreen(repo, photoPicker, mod, onBack = { overlay = Overlay.NONE }, birthDate = baby?.birthDate, babyName = baby?.name.orEmpty(), backupIo = backupIo)

                Overlay.EXPLORE -> ExploreScreen(repo, baby!!, backupIo, mod, onBack = { overlay = Overlay.NONE }, onAskAssistant = { overlay = Overlay.ASSISTANT })
                Overlay.DEV -> com.berkeozkul.babylog.ui.DevelopmentPage(repo, baby!!, onBack = { overlay = Overlay.EXPLORE }, modifier = mod, picker = photoPicker)
                Overlay.SOUNDS -> SoundsScreen(noisePlayer, mod, onBack = { overlay = Overlay.NONE }, repo = repo, babyName = baby?.name.orEmpty())

                Overlay.FAMILY_SYNC -> FamilySyncScreen(repo, backupIo, mod, picker = photoPicker, onBack = { overlay = Overlay.NONE })

                Overlay.NOTIFICATIONS -> NotificationSettingsScreen(repo, notifier, mod, onBack = { notificationRevision++; overlay = Overlay.NONE }, onWakeWindow = { overlay = Overlay.WAKE_WINDOW })

                Overlay.HOME_SETTINGS -> HomeSettingsScreen(repo, mod, onBack = { overlay = Overlay.NONE }, gender = baby?.gender)

                Overlay.BABY_PROFILES -> BabyProfilesScreen(repo, photoPicker, mod, onBack = { overlay = Overlay.NONE })

                Overlay.DATA_AND_BACKUP -> DataAndBackupScreen(repo, backupIo, mod, onBack = { overlay = Overlay.NONE })

                Overlay.PRIVACY -> PrivacyInfoScreen(repo, mod, onBack = { overlay = Overlay.NONE }, onExport = { overlay = Overlay.DATA_AND_BACKUP }, onWiped = { overlay = Overlay.NONE; onboardingDone = false })

                Overlay.HELP -> HelpScreen(mod, onBack = { overlay = Overlay.NONE }, onAskNini = { overlay = Overlay.ASSISTANT })
                Overlay.SHIFT -> com.berkeozkul.babylog.ui.ShiftPlanPage(repo, baby?.name.orEmpty(), onBack = { overlay = Overlay.NONE }, onInvite = { overlay = Overlay.FAMILY_SYNC }, modifier = mod)
                Overlay.VOICE -> com.berkeozkul.babylog.ui.VoiceSettingsPage(repo, baby?.name.orEmpty(), onBack = { overlay = Overlay.NONE }, modifier = mod, onOpenMic = { overlay = Overlay.NONE; tab = Tab.TODAY })
                Overlay.WAKE_WINDOW -> WakeWindowSettingsScreen(repo, notifier, mod, onBack = { overlay = if (wakeFromHome) Overlay.NONE else Overlay.NOTIFICATIONS; wakeFromHome = false })

                Overlay.NONE -> androidx.compose.runtime.CompositionLocalProvider(
                    com.berkeozkul.babylog.ui.LocalTabBarActions provides com.berkeozkul.babylog.ui.TabBarActions(
                        onBaby = { overlay = Overlay.BABY_PROFILES },
                        onNotifications = { overlay = Overlay.NOTIFICATIONS },
                        onAssistant = { overlay = Overlay.ASSISTANT },
                        onVoice = { tab = Tab.TODAY; com.berkeozkul.babylog.ui.VoiceRequest.pending = true },
                    ),
                ) { if (com.berkeozkul.babylog.ui.MyRole.viewer && baby != null) com.berkeozkul.babylog.ui.ViewerHome(repo, baby?.name.orEmpty(), { overlay = Overlay.MEMORIES }, mod) else com.berkeozkul.babylog.ui.motion.TabFade(tab, mod) { tabNow -> when (tabNow) {
                    Tab.TODAY -> TodayAdaptiveScreen(
                        repo, baby!!, notifier, mod,
                        onOpenProfile = { overlay = Overlay.PROFILE },
                        onOpenAssistant = { overlay = Overlay.ASSISTANT },
                        onOpenMemories = { overlay = Overlay.MEMORIES },
                        onOpenSounds = { overlay = Overlay.SOUNDS },
                        onOpenShift = { overlay = Overlay.SHIFT },
                        onOpenExplore = { overlay = Overlay.EXPLORE },
                        onOpenWakeSettings = { wakeFromHome = true; overlay = Overlay.WAKE_WINDOW },
                    )
                    Tab.HEALTH -> HealthScreen(repo, baby!!, backupIo, mod, notifier, photoPicker)
                    Tab.MOM -> if (momLockOn && !momUnlocked) com.berkeozkul.babylog.ui.LockGate(
                        "Anne bölümü kilitli", "Duygu durumu ve kişisel notlarınız gizli tutulur.", "Anne bölümünün kilidini aç", mod,
                    ) { com.berkeozkul.babylog.security.AppLock.momUnlocked.value = true } else MomRedesignScreen(repo, baby!!, mod, notifier, backupIo)
                    Tab.GROWTH -> GrowthRedesignScreen(repo, baby!!, mod)
                    Tab.MORE -> MoreScreen(
                        modifier = mod,
                        repo = repo, baby = baby, backupIo = backupIo, photoPicker = photoPicker, onDoctor = { tab = Tab.HEALTH },
                        settings = moreSettings, onSettings = { moreSettings = it },
                        onMemories = { overlay = Overlay.MEMORIES },
                        onSounds = { overlay = Overlay.SOUNDS },
                        onExplore = { overlay = Overlay.EXPLORE },
                        onAssistant = { overlay = Overlay.ASSISTANT },
                        onFamilySync = { overlay = Overlay.FAMILY_SYNC },
                        onDataAndBackup = { overlay = Overlay.DATA_AND_BACKUP },
                        onPrivacy = { overlay = Overlay.PRIVACY },
                        onHelp = { overlay = Overlay.HELP },
                        onNotifications = { overlay = Overlay.NOTIFICATIONS },
                        onHomeSettings = { overlay = Overlay.HOME_SETTINGS },
                        onBabyProfiles = { overlay = Overlay.BABY_PROFILES },
                        onShift = { overlay = Overlay.SHIFT },
                        onVoice = { overlay = Overlay.VOICE },
                    )
                } } }
            } }
            }
            }
        }
        com.berkeozkul.babylog.ui.RecordToastHost(repo)
        com.berkeozkul.babylog.ui.PushToTalkHost { said -> tab = Tab.TODAY; overlay = Overlay.NONE; com.berkeozkul.babylog.ui.VoiceRequest.pttText = said }
    }
  }
    }
    }


@Composable
private fun BabyLogBottomNavigation(selected: Tab?, onSelect: (Tab) -> Unit) {
    val colors = com.berkeozkul.babylog.ui.LocalBebekColors.current
    Column(Modifier.fillMaxWidth().background(colors.background).navigationBarsPadding()) {
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
        // Gösterge çizgisi seçili sekmeye kayar; sekme değişiminde titreşim yok.
        val reduceNav = com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current
        Box(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 4.dp)) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
            val slot = maxWidth / Tab.entries.size
            val idx = selected?.let { Tab.entries.indexOf(it) } ?: -1
            val x by androidx.compose.animation.core.animateDpAsState(
                slot * idx.coerceAtLeast(0) + (slot - 32.dp) / 2,
                if (reduceNav) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 500f), label = "navInd",
            )
            if (idx >= 0) Spacer(
                Modifier.offset(x = x).width(32.dp).height(3.dp)
                    .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)).background(colors.action)
            )
        }
        Row(Modifier.fillMaxSize()) {
            Tab.entries.forEach { item ->
                val isSelected = selected == item
                val color = when {
                    !isSelected -> colors.textMuted
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                }
                val icon = when (item) {
                    Tab.TODAY -> com.berkeozkul.babylog.ui.BebekIcons.Today
                    Tab.HEALTH -> com.berkeozkul.babylog.ui.BebekIcons.Health
                    Tab.MOM -> com.berkeozkul.babylog.ui.BebekIcons.Mom
                    Tab.GROWTH -> com.berkeozkul.babylog.ui.BebekIcons.Growth
                    Tab.MORE -> com.berkeozkul.babylog.ui.BebekIcons.More
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .semantics { this.selected = isSelected }
                        .clickable(role = Role.Tab) { onSelect(item) },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        // Seçilen ikon dolu varyanta geçer ve yaylı 1→1.15→1 büyür.
                        val navScale = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }
                        androidx.compose.runtime.LaunchedEffect(isSelected) {
                            if (isSelected && !reduceNav) { navScale.animateTo(1.15f, androidx.compose.animation.core.tween(110)); navScale.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 400f)) }
                        }
                        androidx.compose.material3.Icon(
                            if (isSelected) com.berkeozkul.babylog.ui.BebekIcons.navSelected(icon) else com.berkeozkul.babylog.ui.BebekIcons.line(icon, 1.75f),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp).graphicsLayer { scaleX = navScale.value; scaleY = navScale.value },
                            tint = color,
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
}
