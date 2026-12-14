package com.berkeozkul.babylog.ui

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.rotate
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.notify.NotificationPreferences
import com.berkeozkul.babylog.notify.NotificationSettingKeys
import com.berkeozkul.babylog.notify.Notifier
import com.berkeozkul.babylog.notify.notificationPreferences
import com.berkeozkul.babylog.sync.FamilySyncController
import com.berkeozkul.babylog.sync.normalizeInviteCode
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.periodUntil

// ---------------------------------------------------------------------------
// Bebek profilleri
// ---------------------------------------------------------------------------

internal fun babyAgeText(birth: LocalDate, today: LocalDate = Repository.today()): String {
    val p: DatePeriod = birth.periodUntil(today)
    val months = p.years * 12 + p.months
    return when {
        months == 0 && p.days < 7 -> "${p.days} gün"
        months == 0 -> "${p.days / 7} hafta"
        else -> "$months ay ${p.days} gün"
    }
}

// ---------------------------------------------------------------------------
// Bildirimler
// ---------------------------------------------------------------------------

@Composable
fun NotificationSettingsScreen(repo: Repository, notifier: Notifier, modifier: Modifier = Modifier, onBack: () -> Unit = {}, onWakeWindow: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    var prefs by remember { mutableStateOf(NotificationPreferences()) }
    var family by remember { mutableStateOf(true) }
    var med by remember { mutableStateOf(true) }
    var feed by remember { mutableStateOf(true) }
    var feedMin by remember { mutableStateOf(com.berkeozkul.babylog.notify.FeedReminder.DEFAULT) }
    var pickFeed by remember { mutableStateOf(false) }
    var feedNight by remember { mutableStateOf(false) }
    var milk by remember { mutableStateOf(true) }
    var editingQuiet by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        prefs = repo.notificationPreferences()
        family = repo.getSetting("family_notifications")?.toBooleanStrictOrNull() ?: true
        med = repo.getSetting("notification_med")?.toBooleanStrictOrNull() ?: true
        feed = com.berkeozkul.babylog.notify.FeedReminder.enabled(repo)
        feedMin = com.berkeozkul.babylog.notify.FeedReminder.intervalMinutes(repo)
        feedNight = repo.getSetting(com.berkeozkul.babylog.notify.FeedReminder.NIGHT)?.toBooleanStrictOrNull() ?: false
        milk = repo.getSetting("notification_milk")?.toBooleanStrictOrNull() ?: true
    }
    fun save(key: String, value: String) { notifier.requestPermission(); scope.launch { repo.setSetting(key, value) } }

    val c = LocalBebekColors.current
    DetailPage("Bildirimler", onBack, modifier) {
        SetHeader("Hatırlatıcılar")
        SetCard {
            SetRow(LineIcons.Pill, "İlaç dozu", "Kayıttaki saatlerde", sw = med) { med = it; save("notification_med", "$it") }
            SetDivider()
            SetRow(LineIcons.Calendar, "Aşı ve randevu", "${if (prefs.vaccineLeadDays == 0) "Aynı gün" else "${prefs.vaccineLeadDays} gün önce"}, 09:00", sw = prefs.vaccineEnabled) {
                prefs = prefs.copy(vaccineEnabled = it); save(NotificationSettingKeys.VACCINE, "$it")
            }
            SetDivider()
            SetRow(LineIcons.Formula, "Beslenme", "Son beslenmeden ${com.berkeozkul.babylog.notify.FeedReminder.label(feedMin)} sonra", sw = feed) {
                feed = it; save("notification_feed", "$it"); if (!it) notifier.cancel(com.berkeozkul.babylog.notify.FeedReminder.ID)
            }
            if (feed) {
                SetDivider()
                SetRow(LineIcons.Clock, "Beslenme aralığı", null, value = com.berkeozkul.babylog.notify.FeedReminder.label(feedMin), onClick = { pickFeed = true })
                SetDivider()
                SetRow(LineIcons.Moon, "Gece de hatırlat", "Sessiz saatlerde de beslenme bildirimi gelir", sw = feedNight) {
                    feedNight = it; save(com.berkeozkul.babylog.notify.FeedReminder.NIGHT, "$it")
                }
            }
            SetDivider()
            SetRow(LineIcons.Moon, "Uyku penceresi", "Uyanıklık süresine göre", value = if (prefs.sleepEnabled) "Açık" else "Kapalı", onClick = onWakeWindow)
            SetDivider()
            SetRow(LineIcons.Fridge, "Süt stoğu", "Son kullanma günü", sw = milk) { milk = it; save("notification_milk", "$it") }
        }
        SetHeader("Aile")
        SetCard {
            SetRow(LineIcons.Family, "Başkası kayıt eklediğinde", null, sw = family) { family = it; save("family_notifications", "$it") }
        }
        SetHeader("Sessiz saatler")
        SetCard {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                SetIcon(LineIcons.Clock)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("${prefs.quietStartHour.toString().padStart(2, '0')}:00 – ${prefs.quietEndHour.toString().padStart(2, '0')}:00",
                        fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text("İlaç hatırlatıcıları yine gelir", fontSize = 13.sp, color = c.textMuted)
                }
                Text("Değiştir", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                    modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(c.actionContainer).clickable { editingQuiet = true }.padding(horizontal = 14.dp, vertical = 8.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (pickFeed) {
        DesignSheet("Beslenme aralığı", { pickFeed = false }) {
            FieldLabel("Son beslenmeden sonra")
            ChoiceRow(com.berkeozkul.babylog.notify.FeedReminder.OPTIONS.map { com.berkeozkul.babylog.notify.FeedReminder.label(it) }, com.berkeozkul.babylog.notify.FeedReminder.label(feedMin)) { l ->
                feedMin = com.berkeozkul.babylog.notify.FeedReminder.OPTIONS.first { com.berkeozkul.babylog.notify.FeedReminder.label(it) == l }
                save(com.berkeozkul.babylog.notify.FeedReminder.HOURS, "$feedMin"); pickFeed = false
            }
        }
    }
    if (editingQuiet) {
        var start by remember { mutableStateOf(prefs.quietStartHour) }
        var end by remember { mutableStateOf(prefs.quietEndHour) }
        DesignSheet("Sessiz saatler", { editingQuiet = false }) {
            FieldLabel("Başlangıç")
            Stepper("${start.toString().padStart(2, '0')}:00", "", { start = (start + 23) % 24 }, { start = (start + 1) % 24 })
            FieldLabel("Bitiş")
            Stepper("${end.toString().padStart(2, '0')}:00", "", { end = (end + 23) % 24 }, { end = (end + 1) % 24 })
            PrimaryAction("Kaydet") {
                prefs = prefs.copy(quietEnabled = true, quietStartHour = start, quietEndHour = end)
                save(NotificationSettingKeys.QUIET, "true")
                save(NotificationSettingKeys.QUIET_START, "$start")
                save(NotificationSettingKeys.QUIET_END, "$end")
                editingQuiet = false
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Ana ekran ve görünüm
// ---------------------------------------------------------------------------

@Composable
fun HomeSettingsScreen(
    repo: Repository,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    gender: String? = null,
) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var bar by remember { mutableStateOf(DEFAULT_QUICK_BAR) }
    var picking by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) { bar = repo.quickBar() }
    fun saveBar(new: List<String>) { bar = new; scope.launch { repo.setQuickBar(new) } }

    var adding by remember { mutableStateOf(false) }
    var dragIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    val rowPx = with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.toPx() }
    DetailPage("Görünüm", onBack, modifier) {
        val accentOptions = accentsFor(gender)
        AppearanceHeader("Uygulama rengi")
        AppearanceCard {
            if (accentOptions.size > 1) Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                accentOptions.forEach { a ->
                    val sel = a == AccentStore.current
                    Column(
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable { scope.launch { AccentStore.set(repo, a) } }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(a.primaryContainer)
                                .border(if (sel) 2.5.dp else 1.dp, if (sel) a.primary else c.border, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (sel) Icon(LineIcons.Check, null, tint = a.primary, modifier = com.berkeozkul.babylog.ui.motion.popOn(true).size(20.dp))
                            else Box(Modifier.size(16.dp).clip(CircleShape).background(a.primary))
                        }
                        Text(a.label, fontSize = 13.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, color = c.textStrong)
                    }
                }
            } else Text("Bebek profiline cinsiyet eklediğinizde renk seçenekleri burada görünür.", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(16.dp))
        }
        AppearanceHeader("Dokunsal geri bildirim")
        AppearanceCard {
            SetRow(LineIcons.Bell, "Titreşim", "Kayıt, zamanlayıcı ve hatalarda hafif titreşim", sw = com.berkeozkul.babylog.ui.motion.HapticPrefs.enabled) {
                com.berkeozkul.babylog.ui.motion.HapticPrefs.enabled = it
                scope.launch { repo.setSetting("sync_" + com.berkeozkul.babylog.ui.motion.HapticPrefs.KEY, "$it") }
            }
            SetRow(LineIcons.Bell, "Nini animasyonları", "Kapalıyken Nini sabit durur", sw = NiniPrefs.animations) {
                NiniPrefs.animations = it; scope.launch { repo.setSetting(NiniPrefs.ANIM_KEY, "$it") }
            }
            SetRow(LineIcons.Bell, "Mevsim aksesuarları", "Atkı, şapka gibi tarihe göre süsler", sw = NiniPrefs.seasonal) {
                NiniPrefs.seasonal = it; scope.launch { repo.setSetting(NiniPrefs.SEASON_KEY, "$it") }
            }
        }
        AppearanceHeader("Hızlı ekle menüsü", "Sırala: basılı tut, sürükle")
        AppearanceCard {
            bar.forEachIndexed { i, type ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                val dragging = dragIndex == i
                Row(
                    Modifier.fillMaxWidth().height(56.dp)
                        .graphicsLayer { if (dragging) { translationY = dragOffset; shadowElevation = 8f } }
                        .zIndex(if (dragging) 1f else 0f)
                        .background(if (dragging) c.surfaceSubtle else c.surface)
                        .clickable { picking = i }.padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon18(type)
                    Text(quickBarLabel(type), fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                    Box(
                        Modifier.size(48.dp).pointerInput(bar) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { dragIndex = i; dragOffset = 0f },
                                onDragEnd = {
                                    val from = dragIndex ?: return@detectDragGesturesAfterLongPress
                                    val to = (from + (dragOffset / rowPx).let { kotlin.math.round(it).toInt() }).coerceIn(0, bar.lastIndex)
                                    if (to != from) saveBar(bar.toMutableList().also { it.add(to, it.removeAt(from)) })
                                    dragIndex = null; dragOffset = 0f
                                },
                                onDragCancel = { dragIndex = null; dragOffset = 0f },
                            ) { change, amount -> change.consume(); dragOffset += amount.y }
                        }.semantics { contentDescription = "${quickBarLabel(type)} sürükle" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(DragHandleIcon, null, tint = c.textMuted, modifier = Modifier.size(20.dp)) }
                }
            }
        }
        Row(
            Modifier.padding(start = 20.dp, top = 8.dp).heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp)).clickable { adding = true }.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(LineIcons.Plus, null, tint = c.action, modifier = Modifier.size(16.dp))
            Text("Eylem ekle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action)
        }
        AppearanceHeader("Widget")
        AppearanceCard {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text("Ana ekran widget’ı", fontSize = 15.sp, color = c.textStrong)
                Text(bar.take(3).joinToString(" · ") { quickBarLabel(it) }, fontSize = 13.sp, color = c.textMuted)
            }
        }
        FootNote("Widget’ı telefonunuzun ana ekranından ekleyin; hızlı ekle menüsünün ilk üç eylemini gösterir.")
        Spacer(Modifier.height(12.dp))
    }

    if (adding) DesignSheet("Eylem ekle", { adding = false }, subtitle = "Menüde 4 eylem olur; yeni eylem en üste gelir, sondaki çıkar.") {
        Spacer(Modifier.height(12.dp))
        ChoiceGrid(QUICK_BAR_OPTIONS.filter { it.first !in bar }.map { it.second }, null) { label ->
            val type = QUICK_BAR_OPTIONS.first { it.second == label }.first
            saveBar((listOf(type) + bar).take(4)); adding = false
        }
    }

    picking?.let { index ->
        DesignSheet("Eylem seç", { picking = null }) {
            Spacer(Modifier.height(12.dp))
            ChoiceGrid(QUICK_BAR_OPTIONS.map { it.second }, quickBarLabel(bar[index])) { label ->
                val type = QUICK_BAR_OPTIONS.first { it.second == label }.first
                val new = bar.toMutableList()
                val existing = new.indexOf(type)
                if (existing >= 0) new[existing] = new[index]
                new[index] = type
                saveBar(new)
                picking = null
            }
        }
    }
}

@Composable
private fun AppearanceHeader(t: String, meta: String? = null) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
        Text(t, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
        if (meta != null) Text(meta, fontSize = 13.sp, color = c.textMuted)
    }
}

@Composable
private fun AppearanceCard(content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
        .border(1.dp, c.border, RoundedCornerShape(14.dp))) { content() }
}

private val DragHandleIcon: androidx.compose.ui.graphics.vector.ImageVector get() = BebekIcons.line("M4 9h16M4 15h16")

@Composable
private fun Icon18(type: String) {
    val icon = when (type) {
        "NURSE" -> BebekIcons.Nurse; "FEED" -> BebekIcons.Formula; "DIAPER" -> BebekIcons.Diaper; "FOOD" -> BebekIcons.Food
        "SLEEP" -> BebekIcons.Sleep; "WAKE" -> BebekIcons.Wake; "PUMP" -> BebekIcons.Pump; "TEMP" -> BebekIcons.Thermometer
        else -> BebekIcons.Pill
    }
    BebekIcon(icon, null, size = 18.dp, tint = LocalBebekColors.current.textStrong)
}

// ---------------------------------------------------------------------------
// Yedekleme ve geri yükleme
// ---------------------------------------------------------------------------

@Composable
fun DataAndBackupScreen(repo: Repository, backupIo: BackupIo, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var confirmImport by remember { mutableStateOf<String?>(null) }
    var lastBackup by remember { mutableStateOf<String?>(null) }
    var autoBackup by remember { mutableStateOf(false) }
    var photos by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        lastBackup = repo.getSetting("last_backup_at")
        autoBackup = repo.getSetting("backup_auto")?.toBooleanStrictOrNull() ?: false
        photos = repo.getSetting("backup_photos")?.toBooleanStrictOrNull() ?: true
    }
    fun backup() = scope.launch {
        val json = repo.exportJson()
        backupIo.shareBackup("babylog-yedek-${Repository.today()}.json", json)
        val at = Repository.now().toString().take(16)
        repo.setSetting("last_backup_at", at); lastBackup = at
    }

    DetailPage("Yedekleme", onBack, modifier) {
        val last = lastBackup?.let { runCatching { kotlinx.datetime.LocalDateTime.parse(it) }.getOrNull() }
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface)
                .border(1.dp, c.border, RoundedCornerShape(16.dp)).padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(if (last == null) c.warningContainer else c.actionContainer), contentAlignment = Alignment.Center) {
                    Icon(if (last == null) LineIcons.Warning else LineIcons.Cloud, null, tint = if (last == null) c.warning else c.action, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(if (last == null) "Henüz yedek yok" else "Verileriniz güvende", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(last?.let { "Son yedek: ${trShortDate(it.date)} ${sheetTime(it)}" } ?: "Telefon değişirse kayıtlarınız kaybolmasın",
                        fontSize = 13.sp, color = c.textMuted)
                }
            }
            PrimaryAction("Şimdi yedekle") { backup() }
        }
        SetHeader("Otomatik")
        SetCard {
            SetRow(LineIcons.Moon, "Her gece yedekle", "Şarjdayken ve Wi-Fi’dayken", sw = autoBackup) { autoBackup = it; scope.launch { repo.setSetting("backup_auto", "$it") } }
            SetDivider()
            SetRow(LineIcons.Image, "Fotoğrafları dahil et", null, sw = photos) { photos = it; scope.launch { repo.setSetting("backup_photos", "$it") } }
        }
        SetHeader("Geri yükle")
        SetCard {
            SetRow(LineIcons.Sync, "Yedekten geri yükle", "Mevcut kayıtlar silinmez", onClick = {
                backupIo.pickBackup { content -> if (content != null) confirmImport = content else message = "İçe alma iptal edildi." }
            })
            SetDivider()
            SetRow(LineIcons.Upload, "Dosyaya aktar", null, value = ".json", onClick = { backup() })
        }
        message?.let { Text(it, fontSize = 14.sp, color = c.action, modifier = Modifier.padding(20.dp)) }
        FootNote("Yedek dosyası parola ile şifrelenmez; paylaşırken güvenli bir konum seçin.")
    }

    confirmImport?.let { content ->
        AlertDialog(
            onDismissRequest = { confirmImport = null },
            containerColor = c.surface,
            title = { Text("Geri yüklensin mi?", color = c.textStrong) },
            text = { Text("Yedekteki kayıtlar bu cihazdakilerle birleştirilir; mevcut kayıtlar silinmez.", color = c.textMuted) },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = null
                    scope.launch {
                        message = repo.importJson(content).fold(
                            onSuccess = { "Geri yüklendi ($it kayıt)" },
                            onFailure = { "Dosya okunamadı — geçerli bir yedek mi?" },
                        )
                    }
                }) { Text("Birleştir ve geri yükle", color = c.action, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { confirmImport = null }) { Text("Vazgeç", color = c.textMuted) } },
        )
    }
}

// ---------------------------------------------------------------------------
// Gizlilik ve kilit
// ---------------------------------------------------------------------------

@Composable
fun PrivacyInfoScreen(repo: Repository, modifier: Modifier = Modifier, onBack: () -> Unit = {}, onExport: () -> Unit = {}, onWiped: () -> Unit = {}) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var momLock by remember { mutableStateOf(false) }
    var appLock by remember { mutableStateOf(false) }
    var assistantAccess by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }
    var lockMsg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        momLock = repo.getSetting("privacy_mom_lock")?.toBooleanStrictOrNull() ?: false
        appLock = repo.getSetting("privacy_app_lock")?.toBooleanStrictOrNull() ?: false
        assistantAccess = repo.getSetting("privacy_assistant_access")?.toBooleanStrictOrNull() ?: true
    }
    fun save(key: String, value: Boolean) { scope.launch { repo.setSetting(key, value.toString()) } }
    /** Kilit ayarını değiştirmeden önce kimlik doğrulaması ister. */
    fun toggleLock(key: String, value: Boolean, apply: (Boolean) -> Unit) {
        scope.launch {
            val bio = com.berkeozkul.babylog.security.Biometric
            if (!bio.available()) {
                lockMsg = "Bu cihazda ekran kilidi (Face ID, parmak izi veya şifre) tanımlı değil. Önce cihaz ayarlarından bir kilit ekleyin."
                return@launch
            }
            if (bio.authenticate(if (value) "Kilidi açmak için doğrulayın" else "Kilidi kapatmak için doğrulayın")) {
                apply(value); save(key, value); lockMsg = null
                if (value) { com.berkeozkul.babylog.security.AppLock.locked.value = false; com.berkeozkul.babylog.security.AppLock.momUnlocked.value = true }
            } else lockMsg = "Doğrulama tamamlanmadı; ayar değişmedi."
        }
    }
    DetailPage("Gizlilik", onBack, modifier) {
        SetHeader("Kilit")
        SetCard {
            SetRow(LineIcons.Lock, "Uygulamayı kilitle", "Face ID / parmak izi", sw = appLock) { v -> toggleLock("privacy_app_lock", v) { appLock = it } }
            SetDivider()
            SetRow(LineIcons.Heart, "Yalnızca Anne bölümünü kilitle", null, sw = momLock) { v -> toggleLock("privacy_mom_lock", v) { momLock = it } }
        }
        lockMsg?.let { Text(it, fontSize = 13.sp, lineHeight = 18.sp, color = c.error, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) }
        SetHeader("Nini")
        SetCard {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                NiniOwl(32.dp, animate = false)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Nini kayıtlarımı kullansın", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text("Kapalıyken yalnızca sorunuz gider", fontSize = 13.sp, color = c.textMuted)
                }
                DesignSwitch(assistantAccess) { assistantAccess = it; save("privacy_assistant_access", it) }
            }
        }
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surfaceSubtle).padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(LineIcons.Info, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
            Text("Anne bölümündeki ruh hali ve EPDS kayıtları aileyle hiçbir zaman paylaşılmaz.", fontSize = 13.sp, lineHeight = 18.sp,
                color = c.textMuted, modifier = Modifier.padding(start = 10.dp))
        }
        SetHeader("Verilerim")
        SetCard {
            SetRow(LineIcons.Upload, "Tüm verileri dışa aktar", "PDF ya da dosya", onClick = onExport)
            SetDivider()
            Row(Modifier.fillMaxWidth().clickable { confirmDelete = true }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.error.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                    Icon(LineIcons.Trash, null, tint = c.error, modifier = Modifier.size(18.dp))
                }
                Text("Hesabı ve tüm verileri sil", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.error, modifier = Modifier.padding(start = 12.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = c.surface,
            title = { Text("Tüm veriler silinsin mi?", color = c.textStrong) },
            text = { Text("Bu cihazdaki bütün bebek, kayıt, fotoğraf bağlantısı ve ayarlar silinir, aileden ayrılırsınız ve uygulama ilk kurulumdan başlar. Geri alınamaz; önce yedek almanızı öneririz.", color = c.textMuted) },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Vazgeç", color = c.textMuted) } },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        runCatching { com.berkeozkul.babylog.sync.FamilySyncController(repo).leave() }
                        runCatching { com.berkeozkul.babylog.live.LiveStatus.update(null) }
                        repo.wipeAll()
                        onWiped()
                    }
                }) { Text("Sil", color = c.error) }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Yardım
// ---------------------------------------------------------------------------

/** Geri bildirimin gideceği e-posta. Boşsa e-posta uygulaması alıcısız açılır. */
internal const val SUPPORT_EMAIL = ""
internal const val APP_VERSION = "0.1.0"

private val HELP_FAQ = listOf(
    "Kayıt nasıl eklenir?" to "Bugün ekranındaki hızlı kayıt düğmelerine dokunun ya da mikrofonla sesle kaydedin.",
    "Yanlış kaydı nasıl düzeltirim?" to "Kayda dokunun ve Düzenle’yi seçin. Silmek için sola kaydırın.",
    "Eşimle nasıl paylaşırım?" to "Diğer › Aile bölümünden aile kodu oluşturun; eşiniz kodu girince kayıtlar ikinizde de görünür.",
    "Verilerim nerede saklanıyor?" to "Kayıtlar telefonunuzda saklanır. Aile paylaşımını açarsanız yalnızca aile üyeleriyle eşitlenir. Yedeği Diğer › Veri ve yedek bölümünden alabilirsiniz.",
)

@Composable
fun HelpScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}, onAskNini: () -> Unit = {}) {
    val c = LocalBebekColors.current
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    var query by remember { mutableStateOf("") }
    var openQ by remember { mutableStateOf<String?>(null) }
    var form by remember { mutableStateOf<String?>(null) } // "feedback" | "bug"
    val faq = HELP_FAQ.filter { query.isBlank() || it.first.contains(query, true) || it.second.contains(query, true) }
    DetailPage("Yardım", onBack, modifier) {
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp))
                .background(c.surface).border(1.dp, c.border, RoundedCornerShape(24.dp)).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Search, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
            Box(Modifier.weight(1f).padding(start = 8.dp)) {
                if (query.isEmpty()) Text("Ne arıyorsunuz?", fontSize = 15.sp, color = c.textMuted)
                androidx.compose.foundation.text.BasicTextField(query, { query = it }, singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, color = c.textStrong),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(c.action), modifier = Modifier.fillMaxWidth())
            }
        }
        if (query.isBlank()) {
            HelpCaps("Bize ulaşın")
            HelpCard {
                HelpRow(BtIcons.Asistan, "Nini’ye sor", "Uygulamayla ilgili her şey", onAskNini, nini = true)
                HelpDivider()
                HelpRow(LineIcons.Chat, "Geri bildirim gönder", "Öneri ya da beğendiğiniz bir şey", { form = "feedback" })
                HelpDivider()
                HelpRow(LineIcons.Warning, "Sorun bildir", "Bir şey çalışmıyorsa", { form = "bug" })
            }
        }
        HelpCaps("Sık sorulanlar")
        HelpCard {
            if (faq.isEmpty()) Text("Sonuç bulunamadı", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(16.dp))
            faq.forEachIndexed { i, (q, a) ->
                if (i > 0) HelpDivider()
                val open = openQ == q
                Column(Modifier.fillMaxWidth().clickable { openQ = if (open) null else q }.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(q, fontSize = 15.sp, fontWeight = if (open) FontWeight.SemiBold else FontWeight.Normal, color = c.textStrong, modifier = Modifier.weight(1f))
                        Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp).rotate(if (open) 90f else 0f))
                    }
                    if (open) Text(a, fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        if (query.isBlank()) {
            Text("BabyLog tıbbi tavsiye vermez. Acil durumda 112.", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp))
            Text("Sürüm $APP_VERSION", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp))
        }
    }
    form?.let { kind ->
        var rating by remember(kind) { mutableStateOf<String?>(null) }
        var text by remember(kind) { mutableStateOf("") }
        DesignSheet(if (kind == "bug") "Sorun bildir" else "Geri bildirim", { form = null }, subtitle = "Her mesajı okuyoruz") {
            if (kind == "feedback") {
                FieldLabel("Uygulamayı kullanmak nasıl?")
                ChoiceRow(listOf("Zor", "İdare eder", "Kolay"), rating) { rating = it }
            }
            FieldLabel(if (kind == "bug") "Ne oldu?" else "Bize ne söylemek istersiniz?")
            androidx.compose.foundation.text.BasicTextField(
                text, { text = it },
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, color = c.textStrong),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(c.action),
                modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(10.dp)).padding(12.dp),
            )
            PrimaryAction("Gönder", enabled = text.isNotBlank()) {
                val subject = if (kind == "bug") "BabyLog sorun bildirimi" else "BabyLog geri bildirim"
                val body = buildString {
                    rating?.let { append("Kullanım: $it\n\n") }
                    append(text.trim()); append("\n\nSürüm $APP_VERSION")
                }
                fun enc(v: String) = v.encodeToByteArray().joinToString("") { b ->
                    val ch = (b.toInt() and 0xFF).toChar()
                    if (ch.isLetterOrDigit() && ch.code < 128 || ch in "-_.~") ch.toString() else "%" + (b.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0')
                }
                runCatching { uri.openUri("mailto:$SUPPORT_EMAIL?subject=${enc(subject)}&body=${enc(body)}") }
                form = null
            }
            FootNote("Gönder’e basınca e-posta uygulamanız hazır mesajla açılır. Ekran görüntüsünü oradan ekleyebilirsiniz.")
        }
    }
}

@Composable
private fun HelpCaps(t: String) = Text(t, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LocalBebekColors.current.textMuted,
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp))

@Composable
private fun HelpCard(content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
        .border(1.dp, c.border, RoundedCornerShape(14.dp))) { content() }
}

@Composable
private fun HelpDivider() = Box(Modifier.fillMaxWidth().height(1.dp).background(LocalBebekColors.current.border))

@Composable
private fun HelpRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit, nini: Boolean = false) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (nini) NiniOwl(28.dp, animate = false) else Icon(icon, null, tint = c.textStrong, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(sub, fontSize = 13.sp, color = c.textMuted)
        }
        Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
    }
}

// ---------------------------------------------------------------------------
// Ayar sayfaları ortak parçaları
// ---------------------------------------------------------------------------

@Composable
internal fun SetHeader(t: String) = Text(t, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LocalBebekColors.current.textMuted,
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp))

@Composable
internal fun SetCard(content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
        .border(1.dp, c.border, RoundedCornerShape(14.dp))) { content() }
}

@Composable
internal fun SetDivider() = Box(Modifier.padding(start = 62.dp).fillMaxWidth().height(1.dp).background(LocalBebekColors.current.border))

@Composable
internal fun SetIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val c = LocalBebekColors.current
    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.actionContainer), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = c.action, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun SetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String?,
    value: String? = null, sw: Boolean? = null, onClick: (() -> Unit)? = null, onSwitch: (Boolean) -> Unit = {},
) {
    val c = LocalBebekColors.current
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = if (sw != null) 8.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SetIcon(icon)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            if (sub != null) Text(sub, fontSize = 13.sp, color = c.textMuted)
        }
        if (value != null) Text(value, fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(end = 4.dp))
        if (sw != null) DesignSwitch(sw, onSwitch) else if (onClick != null) Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
    }
}
