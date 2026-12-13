package com.berkeozkul.babylog.ui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.first
import com.berkeozkul.babylog.ui.motion.LocalReduceMotion
import com.berkeozkul.babylog.ui.motion.Motion
import com.berkeozkul.babylog.ui.motion.maxShiftPx
import com.berkeozkul.babylog.ui.motion.popOnSelect
import com.berkeozkul.babylog.ui.motion.shake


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

/** İlk açılışa özel süreler (genel değerler Motion'da). */
private object ObMotion {
    const val ROCK = 1200
    const val STAGGER = Motion.STAGGER_MS
    const val PROGRESS = 400
    const val DROP = 350
    const val RING = 1200
    val Rise = 12.dp
    val Drop = 24.dp
}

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


private enum class ObRole(val label: String, val sub: String?) { MOM("Anne", null), DAD("Baba", null), OTHER("Başka biri", "Anneanne, dede, bakıcı…") }

@Composable
fun OnboardingScreen(
    repo: Repository,
    photoPicker: com.berkeozkul.babylog.photo.PhotoPicker? = null,
    notifier: com.berkeozkul.babylog.notify.Notifier? = null,
    onInvite: () -> Unit = {},
    onComplete: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val reduce = LocalReduceMotion.current
    val shift = maxShiftPx()
    var nameShake by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(0) }
    var role by remember { mutableStateOf(ObRole.MOM) }
    var myName by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<String?>(null) }
    var born by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf(Repository.today().toString()) }
    var gender by remember { mutableStateOf<String?>(null) }
    var weight by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var head by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf(false) }
    var dateError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var joining by remember { mutableStateOf(false) }
    val familyController = remember(repo) { com.berkeozkul.babylog.sync.FamilySyncController(repo) }

    // QR / davet bağlantısıyla gelindiyse doğrudan Aileye katıl'a geç, kod yazılı gelsin
    var linkCode by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(FamilyInviteLink.pendingCode) {
        FamilyInviteLink.pendingCode?.let { linkCode = it; joining = true; FamilyInviteLink.pendingCode = null }
    }
    if (joining) {
        Box(Modifier.fillMaxSize().background(OnboardingBg).windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.safeDrawing).dismissKeyboardOnTap()) {
            JoinFamilyPage(familyController, myName, "", initialCode = linkCode, onBack = { joining = false; linkCode = null }, onJoined = {
                scope.launch { repo.setSetting("onboarding_completed", "true"); onComplete() }
            })
        }
        return
    }

    fun go(to: Int) { page = to }
    fun finish(invite: Boolean) {
        if (saving) return
        saving = true
        scope.launch {
            repo.addBaby(name.trim(), birthDate.trim(), gender)
            val id = repo.babies().first().lastOrNull()?.id
            if (id != null && photo != null) BabyPhotos.set(repo, id, photo)
            fun num(v: String) = v.replace(',', '.').toDoubleOrNull()
            val w = num(weight)?.takeIf { it in 0.5..8.0 }
            val h = num(height)?.takeIf { it in 25.0..70.0 }
            val hc = num(head)?.takeIf { it in 20.0..50.0 }
            val day = runCatching { LocalDate.parse(birthDate) }.getOrNull()
            if (born && (w != null || h != null || hc != null) && day != null) repo.addGrowth(h, w, day, hc)
            repo.setSetting(com.berkeozkul.babylog.sync.SYNC_DISPLAY_NAME, myName.trim())
            repo.setSetting(com.berkeozkul.babylog.sync.SYNC_ROLE, if (role == ObRole.OTHER) "Bakıcı" else "Ebeveyn")
            repo.setSetting("onboarding_role", role.name)
            AccentStore.set(repo, AccentStore.current)
            repo.setSetting("onboarding_completed", "true")
            onComplete()
            if (invite) onInvite()
        }
    }

    Box(Modifier.fillMaxSize().background(OnboardingBg).windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.safeDrawing).dismissKeyboardOnTap()) {
        androidx.compose.animation.AnimatedContent(
            targetState = page,
            transitionSpec = { Motion.detail(this, targetState > initialState, shift, reduce) },
            label = "onboarding",
        ) { p ->
            when (p) {
                0 -> ObWelcome(reduce, onNext = { go(1) }, onCode = { if (com.berkeozkul.babylog.sync.SyncConfig.isConfigured) joining = true else go(1) })
                1 -> ObStep(1, reduce, "Size nasıl yardımcı olur?", null, onBack = { go(0) }, primary = "Devam", onPrimary = { go(2) }) {
                    listOf(
                        Triple(LineIcons.Plus, "Tek dokunuşla kayıt", "Gece yarısı, tek elle."),
                        Triple(LineIcons.Sleep, "Sıradaki uykuyu tahmin eder", "Uyanıklık süresine göre hatırlatır."),
                        Triple(LineIcons.Family, "Ailece paylaşın", "Eşiniz ve büyükler aynı kayıtları görür."),
                    ).forEachIndexed { i, (icon, t, sub) ->
                        ObRise(i + 1, reduce) {
                            Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(OnboardingTealSoft), contentAlignment = Alignment.Center) {
                                    Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(24.dp))
                                }
                                Column {
                                    Text(t, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = OnboardingInk)
                                    Text(sub, fontSize = 15.sp, lineHeight = 21.sp, color = OnboardingMuted)
                                }
                            }
                        }
                    }
                }
                2 -> ObStep(2, reduce, "Sizi tanıyalım", "Ailede kim olduğunuzu seçin.", onBack = { go(1) }, primary = "Devam", onPrimary = { go(3) }) {
                    ObRole.entries.forEachIndexed { i, r ->
                        ObRise(i, reduce) {
                            ObChoice(r.label, r.sub, role == r, icon = when (r) { ObRole.MOM -> LineIcons.Heart; ObRole.DAD -> LineIcons.Baby; else -> null }) { role = r }
                        }
                    }
                    ObLabel("Adınız")
                    OnboardingField(myName, { myName = it }, when (role) { ObRole.MOM -> "Örn. Tuğçe"; ObRole.DAD -> "Örn. Emre"; else -> "Örn. Ayşe" })
                }
                3 -> ObStep(3, reduce, "Bebeğiniz", null, onBack = { go(2) }, primary = "Devam", onPrimary = {
                    val date = runCatching { LocalDate.parse(birthDate.trim()) }.getOrNull()
                    nameError = name.isBlank()
                    dateError = when {
                        date == null -> "Tarih seçin."
                        born && date > Repository.today() -> "Doğum tarihi gelecekte olamaz."
                        !born && date < Repository.today() -> "Tahmini doğum tarihi geçmişte olamaz."
                        else -> null
                    }
                    if (nameError) nameShake++
                    if (!nameError && dateError == null) go(4)
                }) {
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(88.dp).clip(CircleShape).background(OnboardingTealSoft).clickable(enabled = photoPicker != null) {
                                photoPicker?.pick(com.berkeozkul.babylog.photo.PhotoSource.GALLERY) { p -> if (p != null) photo = p }
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            val ph = photo
                            if (ph != null) coil3.compose.AsyncImage(com.berkeozkul.babylog.photo.photoUri(ph), "Bebek fotoğrafı",
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            else Icon(LineIcons.Image, null, tint = OnboardingTeal, modifier = Modifier.size(28.dp))
                        }
                        Text("Fotoğraf · isteğe bağlı", fontSize = 13.sp, color = OnboardingMuted, modifier = Modifier.padding(top = 6.dp))
                    }
                    ObSegment(listOf(true to "Doğdu", false to "Henüz doğmadı"), born, Modifier.padding(top = 16.dp)) { born = it; dateError = null }
                    ObLabel("Adı")
                    Box(Modifier.shake(nameShake)) { OnboardingField(name, { name = it; nameError = false }, "Bebeğin adı", error = nameError) }
                    if (nameError) ObError("Bebeğin adını yazın")
                    ObLabel(if (born) "Doğum tarihi" else "Tahmini doğum tarihi")
                    BirthDateField(birthDate, future = !born, error = dateError != null) { birthDate = it; dateError = null }
                    dateError?.let { ObError(it) } ?: runCatching { LocalDate.parse(birthDate) }.getOrNull()?.let { d ->
                        val days = d.daysUntil(Repository.today())
                        val age = when { days < 0 -> "Doğuma ${-days} gün var"; days < 31 -> "$days günlük"; else -> "${days / 30} ay ${days % 30} gün" }
                        Text("$age · aşı takvimi buna göre hazırlanır", fontSize = 13.sp, color = OnboardingMuted, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                4 -> ObStep(4, reduce, "Cinsiyet ve renk", "İkisi de isteğe bağlı; sonradan değiştirebilirsiniz.", onBack = { go(3) },
                    primary = "Devam", onPrimary = { go(if (born) 5 else 6) }, secondary = "Atla", onSecondary = { go(if (born) 5 else 6) }) {
                    ObLabel("Cinsiyet")
                    ObSegment(listOf("GIRL" to "Kız", "BOY" to "Erkek", null to "Belirtme"), gender) { g ->
                        gender = g
                        if (AccentStore.current !in accentsFor(g)) AccentStore.preview(AppAccent.Green)
                    }
                    Text("Büyüme eğrileri buna göre seçilir.", fontSize = 13.sp, color = OnboardingMuted, modifier = Modifier.padding(top = 6.dp))
                    if (accentsFor(gender).size >= 2) {
                        ObLabel("Uygulama rengi")
                        AccentPicker(accentsFor(gender), AccentStore.current, Modifier.padding(top = 4.dp), showTitle = false) { AccentStore.preview(it) }
                        Text("Düğmeler, kartlar ve logo bu renkte olur.", fontSize = 13.sp, color = OnboardingMuted, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                5 -> ObStep(5, reduce, "Doğum ölçüleri", "Büyüme grafiğinin ilk noktası olur. Bilmiyorsanız atlayın.", onBack = { go(4) },
                    primary = "Devam", onPrimary = { go(6) }, secondary = "Atla", onSecondary = { weight = ""; height = ""; head = ""; go(6) }) {
                    Column(
                        Modifier.padding(top = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(OnboardingSurface)
                            .border(1.dp, OnboardingOutline, RoundedCornerShape(14.dp)),
                    ) {
                        listOf(
                            Triple("Kilo", "kg", weight to { v: String -> weight = v }),
                            Triple("Boy", "cm", height to { v: String -> height = v }),
                            Triple("Baş çevresi", "cm", head to { v: String -> head = v }),
                        ).forEachIndexed { i, (label, unit, st) ->
                            if (i > 0) Box(Modifier.padding(start = 62.dp).fillMaxWidth().height(1.dp).background(OnboardingOutline))
                            ObRise(i, reduce) { ObMeasure(if (i == 0) LineIcons.Steps else LineIcons.Ruler, label, st.first, unit, if (i == 0) "3,40" else if (i == 1) "50,0" else "—", st.second) }
                        }
                    }
                }
                6 -> ObNotify(reduce, name.trim().ifBlank { "Bebeğiniz" }, onAllow = { notifier?.requestPermission(); go(7) }, onLater = { go(7) })
                else -> ObReady(reduce, myName.trim(), name.trim(), photo, saving, onFirst = { finish(false) }, onInvite = { finish(true) })
            }
        }
    }
}

// ---------------------------------------------------------------------------- ekranlar

@Composable
private fun ObWelcome(reduce: Boolean, onNext: () -> Unit, onCode: () -> Unit) {
    val rock = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(reduce) {
        if (!reduce) rock.animateTo(0f, androidx.compose.animation.core.keyframes {
            durationMillis = ObMotion.ROCK
            0f at 0 using Motion.Emphasized
            5f at 300 using Motion.Emphasized
            -5f at 700 using Motion.Emphasized
            0f at ObMotion.ROCK
        })
    }
    val primary = OnboardingTeal
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().weight(1f).padding(top = 120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.compose.foundation.Image(
                androidx.compose.ui.graphics.vector.rememberVectorPainter(BabyLogLogo), null,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(primary),
                modifier = Modifier.size(132.dp).graphicsLayer {
                    rotationZ = rock.value
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                },
            )
            ObRise(0, reduce, delayMs = 300) {
                Text("BabyLog", fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = OnboardingInk, modifier = Modifier.padding(top = 16.dp))
            }
            Text(
                "Uykuyu, beslenmeyi ve büyümeyi\ntek elle, saniyeler içinde kaydedin.", fontSize = 17.sp, lineHeight = 25.sp, color = OnboardingMuted,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(start = 40.dp, end = 40.dp, top = 10.dp),
            )
        }
        ObBottom("Başlayalım", onNext, "Aile kodum var", onCode)
    }
}

@Composable
private fun ObNotify(reduce: Boolean, babyName: String, onAllow: () -> Unit, onLater: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().weight(1f).padding(top = 110.dp)) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp)) {
                Text("Uyku zamanını kaçırmayın", fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, color = OnboardingInk)
                Text("Uyku, beslenme ve ilaç saatlerini hatırlatalım. Gece sessiz saatlerde rahatsız etmeyiz.", fontSize = 16.sp, lineHeight = 23.sp, color = OnboardingMuted, modifier = Modifier.padding(top = 8.dp))
            }
            val state = remember { androidx.compose.animation.core.MutableTransitionState(reduce) }
            androidx.compose.runtime.LaunchedEffect(Unit) { state.targetState = true }
            val drop = with(androidx.compose.ui.platform.LocalDensity.current) { ObMotion.Drop.roundToPx() }
            androidx.compose.animation.AnimatedVisibility(
                state,
                enter = androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(ObMotion.DROP, easing = Motion.Emphasized)) { -drop } +
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(ObMotion.DROP)),
            ) {
                Row(
                    Modifier.padding(start = 24.dp, end = 24.dp, top = 30.dp).fillMaxWidth()
                        .androidxShadow().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    androidx.compose.foundation.Image(androidx.compose.ui.graphics.vector.rememberVectorPainter(BabyLogLogo), null,
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(OnboardingTeal), modifier = Modifier.size(36.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            Text("BabyLog", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF202522), modifier = Modifier.weight(1f))
                            Text("şimdi", fontSize = 13.sp, color = Color(0xFF5D655F))
                        }
                        Text("$babyName 1 sa 30 dk’dir uyanık. Uyku zamanı yaklaşıyor.", fontSize = 15.sp, lineHeight = 21.sp, color = Color(0xFF202522), modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        ObBottom("Bildirimlere izin ver", onAllow, "Daha sonra", onLater)
    }
}

private fun Modifier.androidxShadow() = this.then(Modifier.shadow(12.dp, RoundedCornerShape(18.dp), ambientColor = Color(0x14000000), spotColor = Color(0x14000000)))

@Composable
private fun ObReady(reduce: Boolean, myName: String, babyName: String, photo: String?, saving: Boolean, onFirst: () -> Unit, onInvite: () -> Unit) {
    val ring = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(reduce) {
        if (!reduce) repeat(2) { ring.snapTo(0f); ring.animateTo(1f, androidx.compose.animation.core.tween(ObMotion.RING, easing = androidx.compose.animation.core.LinearOutSlowInEasing)) }
        ring.snapTo(0f)
    }
    val ringColor = OnboardingTeal
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().weight(1f).padding(top = 150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(96.dp).drawBehind {
                    val p = ring.value
                    if (p > 0f) drawCircle(ringColor.copy(alpha = (1f - p) * 0.5f), radius = size.minDimension / 2 * (1f + 0.45f * p), style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                }.clip(CircleShape).background(OnboardingTealSoft),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(80.dp).clip(CircleShape).background(OnboardingSurface), contentAlignment = Alignment.Center) {
                    if (photo != null) coil3.compose.AsyncImage(com.berkeozkul.babylog.photo.photoUri(photo), "Bebek fotoğrafı",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Text(babyName.take(1).uppercase(), fontSize = 32.sp, fontWeight = FontWeight.SemiBold, color = OnboardingTeal)
                }
            }
            Text(if (myName.isBlank()) "Hazırız" else "Hazırız, $myName", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = OnboardingInk, modifier = Modifier.padding(top = 18.dp))
            Text(
                "${trPossessive(babyName.ifBlank { "Bebeğiniz" })} ilk kaydını ekleyin.\nEşinizi de sonra davet edebilirsiniz.",
                fontSize = 16.sp, lineHeight = 24.sp, color = OnboardingMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(start = 40.dp, end = 40.dp, top = 8.dp),
            )
        }
        ObBottom(if (saving) "Kaydediliyor…" else "İlk kaydı ekle", onFirst, "Eşimi davet et", onInvite, enabled = !saving)
    }
}

internal fun trPossessive(name: String): String {
    val vowels = "aeıioöuüAEIİOÖUÜ"
    val lastV = name.lastOrNull { it in vowels }?.lowercaseChar() ?: 'e'
    val suf = when (lastV) { 'a', 'ı' -> "ın"; 'e', 'i' -> "in"; 'o', 'u' -> "un"; else -> "ün" }
    return if (name.last() in vowels) "$name’n$suf" else "$name’$suf"
}

// ---------------------------------------------------------------------------- parçalar

@Composable
private fun ObStep(
    step: Int, reduce: Boolean, title: String, subtitle: String?, onBack: () -> Unit,
    primary: String, onPrimary: () -> Unit, secondary: String? = null, onSecondary: () -> Unit = {},
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) { Icon(LineIcons.ChevronLeft, "Geri", tint = OnboardingInk, modifier = Modifier.size(22.dp)) }
            ObProgress(step, reduce, Modifier.weight(1f))
            Text("$step/5", fontSize = 13.sp, color = OnboardingMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.width(44.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Text(title, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, color = OnboardingInk, modifier = Modifier.padding(top = 28.dp))
            subtitle?.let { Text(it, fontSize = 16.sp, lineHeight = 23.sp, color = OnboardingMuted, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(8.dp))
            content()
            Spacer(Modifier.height(16.dp))
        }
        ObBottom(primary, onPrimary, secondary, onSecondary)
    }
}

@Composable
private fun ObProgress(step: Int, reduce: Boolean, modifier: Modifier) {
    var target by remember(step) { mutableStateOf(if (reduce) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(step) { target = 1f }
    val active by androidx.compose.animation.core.animateFloatAsState(target, if (reduce) androidx.compose.animation.core.snap() else androidx.compose.animation.core.tween(ObMotion.PROGRESS, easing = Motion.Emphasized), label = "progress")
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..5).forEach { i ->
            val f = when { i < step -> 1f; i == step -> active; else -> 0f }
            Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(OnboardingOutline)) {
                Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(OnboardingTeal))
            }
        }
    }
}

/** Gecikmeli görünme: fadeIn + 12dp yukarı kayma. */
@Composable
private fun ObRise(index: Int, reduce: Boolean, delayMs: Long = index * ObMotion.STAGGER, content: @Composable () -> Unit) {
    val state = remember { androidx.compose.animation.core.MutableTransitionState(reduce) }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (!reduce) { kotlinx.coroutines.delay(delayMs); state.targetState = true } }
    val rise = with(androidx.compose.ui.platform.LocalDensity.current) { ObMotion.Rise.roundToPx() }
    androidx.compose.animation.AnimatedVisibility(
        state,
        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(Motion.ITEM_MS)) +
            androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(Motion.ITEM_MS, easing = Motion.EmphasizedDecel)) { rise },
    ) { content() }
}

/** Seçim onayı: Motion.popOnSelect ile 0.4 → 1.15 → 1. */
@Composable
private fun ObPop(selected: Boolean, checkbox: Boolean = false) {
    val shape = if (checkbox) RoundedCornerShape(6.dp) else CircleShape
    if (selected) Box(
        Modifier.size(24.dp).popOnSelect(true).clip(shape).background(OnboardingTeal),
        contentAlignment = Alignment.Center,
    ) { Icon(LineIcons.Check, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
    else Box(Modifier.size(24.dp).clip(shape).border(2.dp, OnboardingOutline, shape))
}

@Composable
private fun ObChoice(title: String, sub: String?, selected: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector?, onClick: () -> Unit) {
    Row(
        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (selected) OnboardingTealSoft else OnboardingSurface)
            .border(if (selected) 2.dp else 1.dp, if (selected) OnboardingTeal else OnboardingOutline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = OnboardingInk, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = OnboardingInk)
            sub?.let { Text(it, fontSize = 14.sp, color = OnboardingMuted) }
        }
        ObPop(selected)
    }
}

@Composable
private fun <T> ObSegment(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier.padding(top = 8.dp), onSelect: (T) -> Unit) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(LocalBebekColors.current.surfaceSubtle).padding(4.dp)) {
        options.forEach { (v, label) ->
            val sel = v == selected
            Box(
                Modifier.weight(1f).height(44.dp).then(if (sel) Modifier.shadow(1.dp, RoundedCornerShape(9.dp)) else Modifier).clip(RoundedCornerShape(9.dp))
                    .background(if (sel) OnboardingSurface else Color.Transparent).clickable { onSelect(v) },
                contentAlignment = Alignment.Center,
            ) { Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (sel) OnboardingInk else OnboardingMuted) }
        }
    }
}

@Composable
private fun ObMeasure(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, unit: String, hint: String, onValue: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(OnboardingTealSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = OnboardingTeal, modifier = Modifier.size(18.dp))
        }
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = OnboardingInk, modifier = Modifier.weight(1f).padding(start = 12.dp))
        Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterEnd) {
            if (value.isEmpty()) Text(hint, fontSize = 17.sp, color = OnboardingMuted)
            androidx.compose.foundation.text.BasicTextField(
                value, { v -> onValue(v.filter { it.isDigit() || it == ',' || it == '.' }.take(5)) }, singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = OnboardingInk, textAlign = androidx.compose.ui.text.style.TextAlign.End),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(OnboardingTeal), modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(unit, fontSize = 15.sp, color = OnboardingMuted, modifier = Modifier.padding(start = 6.dp).width(26.dp))
    }
}

@Composable
private fun ObLabel(text: String) = Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = OnboardingInk, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))

@Composable
private fun ObError(text: String) {
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(LineIcons.Warning, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
        Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun ObBottom(primary: String, onPrimary: () -> Unit, secondary: String?, onSecondary: () -> Unit, enabled: Boolean = true) {
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 16.dp)) {
        PrimaryOnboardingButton(primary, onPrimary, enabled)
        if (secondary != null) TextButton(onClick = onSecondary, modifier = Modifier.padding(top = 6.dp).fillMaxWidth().height(48.dp)) {
            Text(secondary, fontSize = 15.sp, color = OnboardingTeal, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun OnboardingField(value: String, onValue: (String) -> Unit, placeholder: String, keyboard: KeyboardType = KeyboardType.Text, error: Boolean = false) {
    OutlinedTextField(
        value = value, onValueChange = onValue, modifier = Modifier.fillMaxWidth().height(56.dp), singleLine = true, isError = error,
        placeholder = { Text(placeholder, color = OnboardingMuted) }, keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done, keyboardType = keyboard),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = OnboardingSurface, unfocusedContainerColor = OnboardingSurface, errorContainerColor = OnboardingSurface,
            focusedBorderColor = OnboardingTeal, unfocusedBorderColor = OnboardingOutline,
            focusedTextColor = OnboardingInk, unfocusedTextColor = OnboardingInk, cursorColor = OnboardingTeal,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthDateField(value: String, future: Boolean = false, error: Boolean = false, onValue: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val parsed = runCatching { LocalDate.parse(value) }.getOrNull()
    Row(
        Modifier.fillMaxWidth().height(56.dp).background(OnboardingSurface, RoundedCornerShape(10.dp))
            .border(1.dp, if (error) MaterialTheme.colorScheme.error else OnboardingOutline, RoundedCornerShape(10.dp)).clickable { open = true }.padding(horizontal = 16.dp),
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
                    if (future) utcTimeMillis >= today.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds() else utcTimeMillis <= today.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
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
private fun PrimaryOnboardingButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = OnboardingTeal, contentColor = Color.White),
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}
