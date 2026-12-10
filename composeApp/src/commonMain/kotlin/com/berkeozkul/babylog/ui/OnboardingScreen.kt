package com.berkeozkul.babylog.ui

import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

private val OnboardingBg: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = MaterialTheme.colorScheme.background
private val OnboardingSurface: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = MaterialTheme.colorScheme.surface
private val OnboardingOutline: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = MaterialTheme.colorScheme.outline
private val OnboardingInk: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurface
private val OnboardingMuted: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val OnboardingTeal: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = MaterialTheme.colorScheme.primary
private val OnboardingTealSoft: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = MaterialTheme.colorScheme.primaryContainer

@Composable
fun OnboardingScreen(repo: Repository, onComplete: () -> Unit) {
    val scope = rememberCoroutineScope()
    var page by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf<String?>(null) }
    var birthWeight by remember { mutableStateOf("") }
    var feeding by remember { mutableStateOf("MIXED") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var joining by remember { mutableStateOf(false) }
    val familyController = remember(repo) { com.berkeozkul.babylog.sync.FamilySyncController(repo) }

    if (joining) {
        Box(Modifier.fillMaxSize().background(OnboardingBg).windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.safeDrawing).dismissKeyboardOnTap()) {
            JoinFamilyPage(familyController, "", "", onBack = { joining = false }, onJoined = {
                scope.launch { repo.setSetting("onboarding_completed", "true"); onComplete() }
            })
        }
        return
    }

    Box(Modifier.fillMaxSize().background(OnboardingBg).windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.safeDrawing).dismissKeyboardOnTap()) {
        when (page) {
            0 -> OnboardingValue(onNext = { page = 1 }, onInvite = { if (com.berkeozkul.babylog.sync.SyncConfig.isConfigured) joining = true else page = 1 })
            1 -> OnboardingProfile(
                name = name, onName = { name = it; error = null },
                birthDate = birthDate, onBirthDate = { birthDate = it; error = null },
                gender = gender, onGender = { g ->
                    gender = g
                    // Kayıtlı aksan yeni listede yoksa Yeşil'e döner.
                    if (AccentStore.current !in accentsFor(g)) AccentStore.preview(AppAccent.Green)
                },
                accent = AccentStore.current, onAccent = { AccentStore.preview(it) },
                birthWeight = birthWeight, onBirthWeight = { birthWeight = it },
                error = error, onBack = { page = 0 },
                onNext = {
                    val date = runCatching { LocalDate.parse(birthDate.trim()) }.getOrNull()
                    when {
                        name.isBlank() -> error = "Bebeğinizin adını yazın."
                        date == null -> error = "Tarihi YYYY-AA-GG biçiminde yazın."
                        date > Repository.today() -> error = "Doğum tarihi gelecekte olamaz."
                        else -> { error = null; page = 2 }
                    }
                },
            )
            else -> OnboardingPreferences(
                name = name.trim(), feeding = feeding, onFeeding = { feeding = it },
                saving = saving, onBack = { page = 1 },
                onFinish = {
                    if (!saving) scope.launch {
                        saving = true
                        repo.addBaby(name.trim(), birthDate.trim(), gender)
                        birthWeight.replace(',', '.').toDoubleOrNull()?.takeIf { it in 1.0..8.0 }?.let { repo.addGrowth(null, it) }
                        repo.setSetting("feeding_preference", feeding)
                        AccentStore.set(repo, AccentStore.current)
                        repo.setSetting("onboarding_completed", "true")
                        onComplete()
                    }
                },
            )
        }
    }
}

@Composable
private fun OnboardingValue(onNext: () -> Unit, onInvite: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp)) {
        Text("1 / 3", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OnboardingMuted)
        Text("Bebeğinizin gününü tek elle, birkaç saniyede kaydedin.", fontSize = 31.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, color = OnboardingInk, modifier = Modifier.padding(top = 16.dp))
        OnboardingTimeline()
        Column(Modifier.padding(top = 36.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            OnboardingBullet("Uyku, beslenme ve bez tek bir gün şeridinde")
            OnboardingBullet("Aşılar, ateş ve ilaçlar doktora hazır bir raporda")
            OnboardingBullet("Annenin kendi sağlığı için ayrı, gizli bir alan")
        }
        Spacer(Modifier.weight(1f))
        PrimaryOnboardingButton("Başlayalım", onNext)
        TextButton(onClick = onInvite, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Davet kodum var", color = OnboardingTeal, fontWeight = FontWeight.Medium) }
    }
}

@Composable
private fun OnboardingTimeline() {
    val c = LocalBebekColors.current
    val outline = OnboardingOutline
    Canvas(Modifier.fillMaxWidth().height(70.dp).padding(top = 36.dp)) {
        drawLine(outline, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 1.dp.toPx())
        drawLine(c.sleep, Offset(0f, 4.dp.toPx()), Offset(size.width * .62f, 4.dp.toPx()), 12.dp.toPx())
        listOf(.30f, .52f, .74f).forEachIndexed { index, x -> drawCircle(if (index == 1) c.feed else c.nurse, 4.dp.toPx(), Offset(size.width * x, 24.dp.toPx())) }
    }
}

@Composable
private fun OnboardingBullet(text: String) {
    Text(text, fontSize = 16.sp, lineHeight = 23.sp, color = OnboardingInk)
}

@Composable
private fun OnboardingProfile(
    name: String, onName: (String) -> Unit,
    birthDate: String, onBirthDate: (String) -> Unit,
    gender: String?, onGender: (String?) -> Unit,
    accent: AppAccent = AppAccent.Green, onAccent: (AppAccent) -> Unit = {},
    birthWeight: String, onBirthWeight: (String) -> Unit,
    error: String?, onBack: () -> Unit, onNext: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp)) {
        OnboardingStepHeader("2 / 3", onBack)
        Text("Bebeğiniz hakkında", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = OnboardingInk, modifier = Modifier.padding(top = 4.dp))
        FieldLabel("Adı")
        OnboardingField(name, onName, "Defne")
        FieldLabel("Doğum tarihi")
        BirthDateField(birthDate, onBirthDate)
        val parsed = runCatching { LocalDate.parse(birthDate) }.getOrNull()
        if (parsed != null && parsed <= Repository.today()) {
            val days = parsed.daysUntil(Repository.today())
            Text("${days / 30} ay ${days % 30} gün · yaş otomatik hesaplanır", fontSize = 13.sp, color = OnboardingMuted, modifier = Modifier.padding(top = 4.dp))
        }
        FieldLabel("Persentil hesabı için cinsiyet")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("GIRL" to "Kız", "BOY" to "Erkek", null to "Belirtme").forEach { (value, label) ->
                SelectButton(label, gender == value, Modifier.weight(1f)) { onGender(value) }
            }
        }
        // Cinsiyet girilmemişse yalnızca Yeşil vardır; satır gösterilmez.
        AccentPicker(accentsFor(gender), accent, Modifier.padding(top = 16.dp), onAccent)
        FieldLabel("Doğum kilosu (isteğe bağlı)")
        OnboardingField(birthWeight, onBirthWeight, "örn. 3,25", KeyboardType.Decimal)
        error?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.weight(1f))
        PrimaryOnboardingButton("Devam", onNext)
    }
}

@Composable
private fun OnboardingPreferences(
    name: String, feeding: String, onFeeding: (String) -> Unit,
    saving: Boolean, onBack: () -> Unit, onFinish: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp)) {
        OnboardingStepHeader("3 / 3", onBack)
        Text("Nasıl besleniyor?", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = OnboardingInk, modifier = Modifier.padding(top = 4.dp))
        Text("Hızlı kayıt düğmelerini buna göre sıralarız. Sonra değiştirebilirsiniz.", fontSize = 15.sp, lineHeight = 22.sp, color = OnboardingMuted, modifier = Modifier.padding(top = 8.dp))
        Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FeedingButton("Yalnızca anne sütü", feeding == "BREAST") { onFeeding("BREAST") }
            FeedingButton("Anne sütü ve formül", feeding == "MIXED") { onFeeding("MIXED") }
            FeedingButton("Yalnızca formül", feeding == "FORMULA") { onFeeding("FORMULA") }
        }
        Text("Bildirim izni şimdi istenmez; ilk hatırlatıcıyı kurduğunuzda sorarız.", fontSize = 14.sp, lineHeight = 20.sp, color = OnboardingMuted, modifier = Modifier.padding(top = 16.dp))
        Spacer(Modifier.weight(1f))
        PrimaryOnboardingButton(if (saving) "Kaydediliyor…" else "${name.ifBlank { "Bebeğiniz" }}'in gününe başla", onFinish, enabled = !saving)
    }
}

@Composable
private fun OnboardingStepHeader(step: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clickable(onClick = onBack), contentAlignment = Alignment.Center) { Icon(LineIcons.ChevronLeft, "Geri", tint = OnboardingInk) }
        Text(step, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OnboardingMuted)
    }
}

@Composable
private fun FieldLabel(text: String) { Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = OnboardingMuted, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)) }

@Composable
private fun OnboardingField(value: String, onValue: (String) -> Unit, placeholder: String, keyboard: KeyboardType = KeyboardType.Text) {
    OutlinedTextField(
        value = value, onValueChange = onValue, modifier = Modifier.fillMaxWidth().height(56.dp), singleLine = true,
        placeholder = { Text(placeholder, color = OnboardingMuted) }, keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done, keyboardType = keyboard),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = OnboardingSurface,
            unfocusedContainerColor = OnboardingSurface,
            focusedBorderColor = OnboardingTeal,
            unfocusedBorderColor = OnboardingOutline,
            focusedTextColor = OnboardingInk,
            unfocusedTextColor = OnboardingInk,
            cursorColor = OnboardingTeal,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthDateField(value: String, onValue: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val parsed = runCatching { LocalDate.parse(value) }.getOrNull()
    Row(
        Modifier.fillMaxWidth().height(56.dp).background(OnboardingSurface, RoundedCornerShape(10.dp))
            .border(1.dp, OnboardingOutline, RoundedCornerShape(10.dp)).clickable { open = true }.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            parsed?.let { "${trLongDate(it)} ${it.year}" } ?: "Tarih seçin",
            fontSize = 16.sp,
            color = if (parsed == null) OnboardingMuted else OnboardingInk,
            modifier = Modifier.weight(1f),
        )
        Icon(LineIcons.Calendar, contentDescription = null, tint = OnboardingMuted, modifier = Modifier.size(20.dp))
    }
    if (open) {
        val today = Repository.today()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (parsed ?: today).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    utcTimeMillis <= today.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onValue(Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date.toString())
                    }
                    open = false
                }) { Text("Tamam", color = OnboardingTeal, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Vazgeç", color = OnboardingMuted) } },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun SelectButton(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(48.dp).background(if (selected) OnboardingTealSoft else OnboardingSurface, RoundedCornerShape(10.dp))
            .border(if (selected) 2.dp else 1.dp, if (selected) OnboardingTeal else OnboardingOutline, RoundedCornerShape(10.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = OnboardingInk) }
}

@Composable
private fun FeedingButton(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).background(if (selected) OnboardingTealSoft else OnboardingSurface, RoundedCornerShape(10.dp))
            .border(if (selected) 2.dp else 1.dp, if (selected) OnboardingTeal else OnboardingOutline, RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, fontSize = 16.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = OnboardingInk, modifier = Modifier.weight(1f))
        if (selected) Icon(LineIcons.Check, null, tint = OnboardingTeal, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun PrimaryOnboardingButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = OnboardingTeal, contentColor = Color.White),
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}
