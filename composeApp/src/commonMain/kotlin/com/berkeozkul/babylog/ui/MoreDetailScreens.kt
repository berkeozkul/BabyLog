package com.berkeozkul.babylog.ui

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

private fun genderText(g: String?) = when (g) { "F", "GIRL" -> "Kız"; "M", "BOY" -> "Erkek"; else -> null }

@Composable
fun BabyProfilesScreen(repo: Repository, picker: com.berkeozkul.babylog.photo.PhotoPicker? = null, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val babies by repo.babies().collectAsState(initial = emptyList())
    val active by repo.baby().collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val c = LocalBebekColors.current
    var adding by remember { mutableStateOf(false) }

    DetailPage("Bebek profilleri", onBack, modifier, action = "Ekle", onAction = { adding = true }) {
        babies.forEach { b ->
            val birth = runCatching { LocalDate.parse(b.birthDate) }.getOrNull()
            ListRow(
                b.name,
                listOfNotNull(birth?.let { "${trLongDate(it)} ${it.year}" }, birth?.let { babyAgeText(it) }, genderText(b.gender)).joinToString(" · "),
                leading = { BabyAvatar(repo, b.id, b.name) },
                trailing = if (active?.id == b.id) "Aktif" else null,
                onClick = { scope.launch { repo.selectBaby(b.id) } },
            )
        }
        val current = active
        if (adding) BabyEditForm(null, "Yeni bebek", onCancel = { adding = false }) { name, date, gender ->
            scope.launch { repo.addBaby(name, date.toString(), gender); adding = false }
        } else if (current != null) {
            androidx.compose.runtime.key(current.id) {
                if (picker != null) Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
                    FieldLabel("Fotoğraf", top = 0)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        BabyAvatar(repo, current.id, current.name, 64)
                        Spacer(Modifier.width(14.dp))
                        Text(
                            if (BabyPhotos.path(current.id) == null) "Fotoğraf seç" else "Değiştir", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.action,
                            modifier = Modifier.clickable {
                                picker.pick(com.berkeozkul.babylog.photo.PhotoSource.GALLERY) { path -> if (path != null) scope.launch { BabyPhotos.set(repo, current.id, path) } }
                            }.padding(vertical = 10.dp),
                        )
                        if (BabyPhotos.path(current.id) != null) {
                            Spacer(Modifier.width(16.dp))
                            Text("Kaldır", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.clickable { scope.launch { BabyPhotos.set(repo, current.id, null) } }.padding(vertical = 10.dp))
                        }
                    }
                }
                BabyEditForm(current, "${current.name} · düzenle", onCancel = null) { name, date, gender ->
                    scope.launch { repo.saveBaby(name, date.toString(), gender) }
                }
            }
        }
    }
}

@Composable
private fun BabyEditForm(
    baby: Baby?,
    title: String,
    onCancel: (() -> Unit)?,
    onSave: (String, LocalDate, String?) -> Unit,
) {
    val c = LocalBebekColors.current
    var name by remember { mutableStateOf(baby?.name ?: "") }
    var date by remember { mutableStateOf(baby?.birthDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }) }
    var gender by remember { mutableStateOf(baby?.gender) }
    var picking by remember { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
        FieldLabel("Ad", top = 14)
        DesignInput(name, { name = it }, "Bebeğin adı")
        FieldLabel("Doğum tarihi")
        TimeField(date?.let { "${trLongDate(it)} ${it.year}" } ?: "Tarih seçin") { picking = true }
        FieldLabel("Cinsiyet (isteğe bağlı)")
        ChoiceRow(listOf("Kız", "Erkek"), genderText(gender)) { gender = if (it == "Kız") "F" else "M" }
        val changed = baby == null || name != baby.name || date.toString() != baby.birthDate || gender != baby.gender
        if (onCancel != null) {
            CancelSaveRow("Profili oluştur", onCancel, enabled = name.isNotBlank() && date != null) { onSave(name.trim(), date!!, gender) }
        } else if (changed) {
            PrimaryAction("Değişiklikleri kaydet", enabled = name.isNotBlank() && date != null) { onSave(name.trim(), date!!, gender) }
        }
    }
    if (picking) PastDatePicker(date, { picking = false }) { date = it }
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
    var feed by remember { mutableStateOf(false) }
    var milk by remember { mutableStateOf(true) }
    var editingQuiet by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        prefs = repo.notificationPreferences()
        family = repo.getSetting("family_notifications")?.toBooleanStrictOrNull() ?: true
        med = repo.getSetting("notification_med")?.toBooleanStrictOrNull() ?: true
        feed = repo.getSetting("notification_feed")?.toBooleanStrictOrNull() ?: false
        milk = repo.getSetting("notification_milk")?.toBooleanStrictOrNull() ?: true
    }
    fun save(key: String, value: String) { notifier.requestPermission(); scope.launch { repo.setSetting(key, value) } }

    DetailPage("Bildirimler", onBack, modifier) {
        SectionCaps("Hatırlatıcılar", top = 20)
        SwitchRow("İlaç dozu", "Kayıtta belirttiğiniz aralıkta", med) { med = it; save("notification_med", "$it") }
        SwitchRow("Aşı ve randevu", "${if (prefs.vaccineLeadDays == 0) "Aynı gün" else "${prefs.vaccineLeadDays} gün önce"}, 09:00", prefs.vaccineEnabled) {
            prefs = prefs.copy(vaccineEnabled = it); save(NotificationSettingKeys.VACCINE, "$it")
        }
        ListRow("Uyku penceresi", if (prefs.sleepEnabled) "Açık · hesaplama ve bildirim" else "Kapalı", onClick = onWakeWindow)
        SwitchRow("Beslenme aralığı", "Son beslenmeden 3 sa sonra", feed) { feed = it; save("notification_feed", "$it") }
        SwitchRow("Süt stoğu", "Son kullanma günü", milk) { milk = it; save("notification_milk", "$it") }
        SectionCaps("Aile")
        SwitchRow("Başkası kayıt eklediğinde", "Aile üyeleri kayıt ekleyince", family) { family = it; save("family_notifications", "$it") }
        SectionCaps("Sessiz saatler")
        ListRow(
            "${prefs.quietStartHour.toString().padStart(2, '0')}:00 – ${prefs.quietEndHour.toString().padStart(2, '0')}:00",
            "İlaç hatırlatıcıları yine de gelir",
            chevron = false,
            end = {
                Text("Değiştir", fontSize = 14.sp, color = LocalBebekColors.current.action, modifier = Modifier.clickable { editingQuiet = true })
            },
        )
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

    DetailPage("Görünüm", onBack, modifier) {
        SectionCaps("Hızlı kayıt çubuğu · 4 eylem", top = 20)
        bar.forEachIndexed { i, type ->
            ListRow(
                quickBarLabel(type),
                leading = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.width(18.dp))
                        Icon18(type)
                    }
                },
                chevron = false,
                end = {
                    Row {
                        if (i > 0) TextButton(onClick = { saveBar(bar.toMutableList().also { it.add(i - 1, it.removeAt(i)) }) }) { Text("↑", color = c.textMuted, fontSize = 16.sp) }
                        if (i < bar.lastIndex) TextButton(onClick = { saveBar(bar.toMutableList().also { it.add(i + 1, it.removeAt(i)) }) }) { Text("↓", color = c.textMuted, fontSize = 16.sp) }
                    }
                },
                onClick = { picking = i },
            )
        }
        FootNote("Bir eyleme dokunarak değiştirin, oklarla sıralayın. Zamanlayıcı aktifken bitirme eylemi panelde kalır.", top = 10)
        SectionCaps("Görünüm", top = 4)
        val accentOptions = accentsFor(gender)
        if (accentOptions.size > 1) {
            var savedNote by remember { mutableStateOf(false) }
            AccentPicker(accentOptions, AccentStore.current, Modifier.padding(horizontal = 20.dp)) { a -> scope.launch { AccentStore.set(repo, a); savedNote = true } }
            FootNote(
                if (savedNote) "✓ Kaydedildi. Uygulama, açılış ekranı ve ana ekran simgesi bu renge geçti."
                else "Seçtiğiniz renk hemen uygulanır ve kaydedilir; ayrıca kaydetmeniz gerekmez. Ana ekran simgesi de bu renge geçer.",
                top = 8,
            )
        } else FootNote("Bebek profiline cinsiyet eklediğinizde uygulama rengi seçenekleri burada görünür.", top = 0)
        SectionCaps("Widget")
        ListRow("Ana ekran widget'ı", "Telefonunuzun ana ekranından ekleyin", trailing = bar.take(3).joinToString(", ") { quickBarLabel(it) }, chevron = false)
        Spacer(Modifier.height(24.dp))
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

    DetailPage("Yedekleme ve geri yükleme", onBack, modifier) {
        Column(
            Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surface)
                .border(1.dp, c.border, RoundedCornerShape(10.dp)).padding(16.dp),
        ) {
            val last = lastBackup?.let { runCatching { kotlinx.datetime.LocalDateTime.parse(it) }.getOrNull() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BebekIcon(if (last == null) BebekIcons.Warning else BebekIcons.Check, null, size = 16.dp, tint = if (last == null) c.warning else c.success)
                Spacer(Modifier.width(8.dp))
                Text(if (last == null) "HENÜZ YEDEK YOK" else "SON YEDEK", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (last == null) c.warning else c.success)
            }
            Text(
                last?.let { "${trShortDate(it.date)} ${sheetTime(it)}" } ?: "Telefon değişir veya bozulursa kayıtlarınız kaybolmasın.",
                fontSize = 15.sp, color = c.textStrong, modifier = Modifier.padding(top = 6.dp),
            )
            PrimaryAction("Şimdi yedekle") { backup() }
        }
        SectionCaps("Ayarlar", top = 4)
        SwitchRow("Otomatik yedekle", "Her gece, şarjdayken ve Wi-Fi'dayken", autoBackup) { autoBackup = it; scope.launch { repo.setSetting("backup_auto", "$it") } }
        SwitchRow("Fotoğrafları dahil et", "Anı fotoğrafları yedeğe eklenir", photos) { photos = it; scope.launch { repo.setSetting("backup_photos", "$it") } }
        SectionCaps("Geri yükle")
        ListRow("Yedekten geri yükle", "Mevcut kayıtlarla birleştirilir, silinmez", onClick = {
            backupIo.pickBackup { content -> if (content != null) confirmImport = content else message = "İçe alma iptal edildi." }
        })
        ListRow("Dosyaya aktar (.json)", onClick = { backup() })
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
    DetailPage("Gizlilik ve kilit", onBack, modifier) {
        SectionCaps("Kilit", top = 20)
        SwitchRow("Anne bölümünü kilitle", "Açarken yüz / parmak izi ya da cihaz şifresi istenir", momLock) { v -> toggleLock("privacy_mom_lock", v) { momLock = it } }
        SwitchRow("Uygulamayı kilitle", "Açılışta ve 1 dakikadan uzun arka planda kalınca", appLock) { v -> toggleLock("privacy_app_lock", v) { appLock = it } }
        lockMsg?.let { Text(it, fontSize = 13.sp, lineHeight = 18.sp, color = c.error, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) }
        SectionCaps("Paylaşım")
        SwitchRow("Asistan kayıtlarımı kullansın", "Kapalıyken asistana yalnız sorunuz gider", assistantAccess) { assistantAccess = it; save("privacy_assistant_access", it) }
        SectionCaps("Verilerim")
        ListRow("Tüm verileri dışa aktar", onClick = onExport)
        ListRow("Anne duygu durumu ve EPDS", "Aile eşitlemesine hiçbir zaman dahil edilmez", chevron = false)
        Text(
            "Hesabı ve tüm verileri sil", fontSize = 16.sp, color = c.error, fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 20.dp, top = 24.dp).clickable { confirmDelete = true },
        )
        FootNote("Bebek ve anne kayıtları bu cihazdaki uygulama veritabanında tutulur.", top = 8)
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

@Composable
fun HelpScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    DetailPage("Yardım ve geri bildirim", onBack, modifier) {
        SectionCaps("Sık sorulanlar", top = 20)
        ListRow("Kayıt nasıl eklenir?", "Bugün ekranının altındaki hızlı kayıt çubuğunu veya + düğmesini kullanın.", chevron = false)
        ListRow("Yanlış bir kaydı nasıl düzeltirim?", "Gün şeridinde veya listede kayda dokunun, Düzenle'yi seçin.", chevron = false)
        ListRow("Verilerimi nasıl korurum?", "Yedekleme ve geri yükleme ekranından düzenli yedek alın.", chevron = false)
        ListRow("Sağlık bilgileri", "Bilgiler genel bilgilendirme amaçlıdır; acil durumda 112'yi arayın.", chevron = false)
        FootNote("BabyLog tıbbi tavsiye vermez.")
    }
}
