package com.berkeozkul.babylog.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.photo.PhotoPicker
import com.berkeozkul.babylog.photo.PhotoSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.periodUntil

// ---------------------------------------------------------------------------
// Bebek profilleri · liste ve düzenleme
// ---------------------------------------------------------------------------

private fun normGender(g: String?): String? = when (g) { "F", "GIRL" -> "F"; "M", "BOY" -> "M"; else -> null }
private fun genderLabel(g: String?) = when (normGender(g)) { "F" -> "Kız"; "M" -> "Erkek"; else -> null }

/** "5 günlük", "3 aylık", "1 yaşında". */
internal fun babyAgeAdjective(birth: LocalDate, today: LocalDate = Repository.today()): String {
    val days = birth.daysUntil(today).coerceAtLeast(0)
    val p = birth.periodUntil(today)
    val months = p.years * 12 + p.months
    return when {
        months < 1 -> "$days günlük"
        p.years < 1 -> "$months aylık"
        else -> "${p.years} yaşında"
    }
}

private sealed interface ProfileMode {
    data object List : ProfileMode
    data object New : ProfileMode
    data class Edit(val id: Long) : ProfileMode
}

@Composable
fun BabyProfilesScreen(repo: Repository, picker: PhotoPicker? = null, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val babies by repo.babies().collectAsState(initial = emptyList())
    val active by repo.baby().collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf<ProfileMode>(ProfileMode.List) }

    com.berkeozkul.babylog.ui.motion.PageSwitch(mode, { it == ProfileMode.List }, modifier) { m -> when (m) {
        ProfileMode.List -> ProfileList(repo, babies, active?.id, Modifier.fillMaxSize(), onBack, onEdit = { mode = ProfileMode.Edit(it) }, onAdd = { mode = ProfileMode.New })
        ProfileMode.New -> androidx.compose.runtime.key("new") {
            ProfileForm(repo, null, isActive = true, picker, Modifier.fillMaxSize(), onBack = { mode = ProfileMode.List }) { name, date, gender, accent, photo ->
                scope.launch {
                    repo.addBaby(name, date.toString(), gender)
                    val id = repo.baby().first { it != null && it.name == name }?.id
                    if (id != null && photo != null) BabyPhotos.set(repo, id, photo)
                    if (accent != null) AccentStore.set(repo, accent)
                    mode = ProfileMode.List
                }
            }
        }
        is ProfileMode.Edit -> {
            val baby = babies.firstOrNull { it.id == m.id }
            if (baby == null) { mode = ProfileMode.List; return@PageSwitch }
            androidx.compose.runtime.key(baby.id) {
                ProfileForm(
                    repo, baby, isActive = active?.id == baby.id, picker, Modifier.fillMaxSize(),
                    onBack = { mode = ProfileMode.List },
                    onDelete = { scope.launch { repo.deleteBaby(baby.id); BabyPhotos.set(repo, baby.id, null); mode = ProfileMode.List } },
                ) { name, date, gender, accent, photo ->
                    scope.launch {
                        repo.updateBabyById(baby.id, name, date.toString(), gender)
                        if (photo != BabyPhotos.path(baby.id)) BabyPhotos.set(repo, baby.id, photo)
                        if (accent != null && accent != AccentStore.current) AccentStore.set(repo, accent)
                    }
                }
            }
        }
    } }
}

@Composable
private fun ProfileHeader(title: String, onBack: () -> Unit) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
            BebekIcon(BebekIcons.ChevronLeft, "Geri", size = 22.dp, tint = c.textStrong)
        }
        Spacer(Modifier.width(4.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ProfileList(
    repo: Repository,
    babies: List<Baby>,
    activeId: Long?,
    modifier: Modifier,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onAdd: () -> Unit,
) {
    val c = LocalBebekColors.current
    Column(modifier.fillMaxSize().background(c.background)) {
        ProfileHeader("Bebek profilleri", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp)) {
            babies.forEach { b ->
                val isActive = b.id == activeId
                val birth = runCatching { LocalDate.parse(b.birthDate) }.getOrNull()
                val shape = RoundedCornerShape(14.dp)
                Row(
                    Modifier.padding(bottom = 10.dp).fillMaxWidth().clip(shape).background(c.surface)
                        .border(if (isActive) 1.5.dp else 1.dp, if (isActive) c.action else c.border, shape)
                        .clickable { onEdit(b.id) }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BabyAvatar(repo, b.id, b.name, 56)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(b.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        Text(
                            listOfNotNull(birth?.let { babyAgeAdjective(it) }, birth?.let { "${trShortDate(it)} ${it.year}" }, genderLabel(b.gender)).joinToString(" · "),
                            fontSize = 14.sp, color = c.textMuted,
                        )
                        if (isActive) Row(
                            Modifier.padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).background(c.actionContainer).padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BebekIcon(BebekIcons.Check, null, size = 12.dp, tint = androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(Modifier.width(4.dp))
                            Text("Şu an gösterilen", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                    BebekIcon(BebekIcons.ChevronRight, null, size = 20.dp, tint = c.textMuted)
                }
            }
            DashedBox(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onAdd), 14) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BebekIcon(BebekIcons.Plus, null, size = 20.dp, tint = c.action)
                    Spacer(Modifier.width(8.dp))
                    Text("Bebek ekle", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.action)
                }
            }
            Text(
                "İkiz ya da kardeş ekleyebilirsiniz. Ana sayfada üstteki adı seçerek bebekler arasında geçiş yaparsınız.",
                fontSize = 13.sp, lineHeight = 19.sp, color = c.textMuted, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 14.dp),
            )
        }
    }
}

/** Kesikli çerçeveli kutu (Bebek ekle, boş fotoğraf). */
@Composable
private fun DashedBox(modifier: Modifier, radius: Int, content: @Composable () -> Unit) {
    val border = LocalBebekColors.current.border
    Box(
        modifier.clip(RoundedCornerShape(radius.dp)).drawDashedBorder(border, radius),
        contentAlignment = Alignment.Center,
    ) { content() }
}

private fun Modifier.drawDashedBorder(color: androidx.compose.ui.graphics.Color, radius: Int) = this.then(
    Modifier.drawBehind {
        val stroke = 1.5.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
            size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius.dp.toPx()),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = stroke,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            ),
        )
    },
)

@Composable
private fun ProfileForm(
    repo: Repository,
    baby: Baby?,
    isActive: Boolean,
    picker: PhotoPicker?,
    modifier: Modifier,
    onBack: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (String, LocalDate, String?, AppAccent?, String?) -> Unit,
) {
    val c = LocalBebekColors.current
    val initialDate = baby?.birthDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val initialAccent = if (isActive && baby != null) AccentStore.current else AppAccent.Green
    val initialPhoto = baby?.let { BabyPhotos.path(it.id) }

    var savedName by remember { mutableStateOf(baby?.name ?: "") }
    var savedDate by remember { mutableStateOf(initialDate) }
    var savedGender by remember { mutableStateOf(normGender(baby?.gender)) }
    var savedAccent by remember { mutableStateOf(initialAccent) }
    var savedPhoto by remember { mutableStateOf(initialPhoto) }

    var name by remember { mutableStateOf(savedName) }
    var date by remember { mutableStateOf(savedDate) }
    var gender by remember { mutableStateOf(savedGender) }
    var accent by remember { mutableStateOf(savedAccent) }
    var photo by remember { mutableStateOf(savedPhoto) }
    var showErrors by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val options = accentsFor(gender)
    if (accent !in options) accent = AppAccent.Green
    val changed = baby == null || name.trim() != savedName || date != savedDate || gender != savedGender || photo != savedPhoto || (isActive && accent != savedAccent)

    fun submit() {
        if (name.isBlank() || date == null) { showErrors = true; return }
        onSave(name.trim(), date!!, gender, if (isActive) accent else null, photo)
        savedName = name.trim(); savedDate = date; savedGender = gender; savedAccent = accent; savedPhoto = photo
    }

    Box(modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize()) {
            ProfileHeader(if (baby == null) "Yeni bebek" else "Profili düzenle", onBack)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 96.dp)) {
                // Fotoğraf
                Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val pick = { picker?.pick(PhotoSource.GALLERY) { p -> if (p != null) photo = p } ; Unit }
                    Box(Modifier.size(112.dp).clickable(enabled = picker != null, onClick = pick)) {
                        val p = photo
                        if (p != null) {
                            coil3.compose.AsyncImage(
                                com.berkeozkul.babylog.photo.photoUri(p), baby?.name,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.size(112.dp).clip(CircleShape),
                            )
                        } else if (baby != null) {
                            Box(Modifier.size(112.dp).clip(CircleShape).background(c.actionContainer), contentAlignment = Alignment.Center) {
                                Text(baby.name.take(1).uppercase(), fontSize = 44.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            }
                        } else {
                            DashedBox(Modifier.size(112.dp).background(c.surface, CircleShape), 56) {
                                BebekIcon(BebekIcons.Baby, null, size = 36.dp, tint = c.textMuted)
                            }
                        }
                        if (picker != null) Box(
                            Modifier.align(Alignment.BottomEnd).padding(bottom = 4.dp).size(36.dp).clip(CircleShape)
                                .background(c.background).padding(3.dp).clip(CircleShape).background(c.action),
                            contentAlignment = Alignment.Center,
                        ) { BebekIcon(BebekIcons.Image, null, size = 16.dp, tint = c.actionContent) }
                    }
                    if (picker != null) Text(
                        if (baby == null && photo == null) "Fotoğraf ekle" else "Fotoğrafı değiştir",
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                        modifier = Modifier.padding(top = 8.dp).heightIn(min = 40.dp).clickable(onClick = pick).padding(vertical = 10.dp),
                    )
                }

                // Ad
                FormLabel("Ad")
                val nameError = showErrors && name.isBlank()
                Box(
                    Modifier.padding(top = 8.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(c.surface)
                        .border(1.5.dp, if (nameError) c.warning else c.border, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (name.isEmpty()) Text("Bebeğin adı", fontSize = 16.sp, color = c.textMuted)
                    BasicTextField(
                        name, { name = it }, singleLine = true,
                        textStyle = TextStyle(fontSize = 16.sp, color = c.textStrong),
                        cursorBrush = SolidColor(c.action), modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (nameError) ErrorLine("Ad boş bırakılamaz")

                // Doğum tarihi
                FormLabel("Doğum tarihi")
                val dateError = showErrors && date == null
                Row(
                    Modifier.padding(top = 8.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(c.surface)
                        .border(1.5.dp, if (dateError) c.warning else c.border, RoundedCornerShape(12.dp))
                        .clickable { picking = true }.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(date?.let { "${trLongDate(it)} ${it.year}" } ?: "Tarih seçin", fontSize = 16.sp, color = if (date != null) c.textStrong else c.textMuted, modifier = Modifier.weight(1f))
                    BebekIcon(BebekIcons.Calendar, null, size = 20.dp, tint = c.textMuted)
                }
                date?.let { Hint("${babyAgeAdjective(it)} · aşı takvimi bu tarihe göre hesaplanır") }
                if (dateError) ErrorLine("Doğum tarihini seçin")

                // Cinsiyet
                Text(
                    buildAnnotatedString {
                        append("Cinsiyet ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = c.textMuted)) { append("· isteğe bağlı") }
                    },
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 20.dp),
                )
                Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(4.dp)) {
                    listOf("Kız" to "F", "Erkek" to "M", "Belirtme" to null).forEach { (label, value) ->
                        val sel = gender == value
                        Box(
                            Modifier.weight(1f).height(44.dp)
                                .let { if (sel) it.shadow(1.dp, RoundedCornerShape(9.dp)) else it }
                                .clip(RoundedCornerShape(9.dp)).background(if (sel) c.surface else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable { gender = value },
                            contentAlignment = Alignment.Center,
                        ) { Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (sel) c.textStrong else c.textMuted) }
                    }
                }
                Hint("Büyüme eğrileri cinsiyete göre seçilir.")

                // Uygulama rengi (yalnızca gösterilen bebek için; renk uygulamanın tamamına uygulanır)
                if (isActive) {
                    FormLabel("Uygulama rengi")
                    if (options.size > 1) {
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            options.forEach { a -> AccentChoice(a, a == accent) { accent = a } }
                        }
                    } else Text("Cinsiyet belirtilmediğinde yeşil kullanılır.", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
                }

                // Sil
                if (onDelete != null) {
                    Box(Modifier.padding(top = 28.dp).fillMaxWidth().height(1.dp).background(c.border))
                    Row(
                        Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 48.dp).clickable { confirmDelete = true },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BebekIcon(BebekIcons.Trash, null, size = 18.dp, tint = c.warning)
                        Spacer(Modifier.width(8.dp))
                        Text("Profili sil", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.warning)
                    }
                }
            }
        }

        // Alt sabit buton
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(c.background)) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Box(Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp)) {
                if (changed) PrimaryAction(if (baby == null) "Bebeği ekle" else "Değişiklikleri kaydet", top = 0.dp) { submit() }
                else SecondaryAction("Kaydedildi", Modifier.fillMaxWidth()) {}
            }
        }
    }

    if (picking) PastDatePicker(date, { picking = false }) { date = it }

    if (confirmDelete && baby != null && onDelete != null) {
        DesignSheet("${baby.name} silinsin mi?", { confirmDelete = false }) {
            Text(
                buildAnnotatedString {
                    append("${baby.name} adlı bebeğin tüm uyku, beslenme, sağlık ve büyüme kayıtları ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("bu cihazdan ve aile üyelerinin cihazlarından") }
                    append(" silinir. Bu işlem geri alınamaz.")
                },
                fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong,
            )
            Text(
                "Silmeden önce kayıtları Sağlık bölümündeki rapordan PDF olarak indirebilirsiniz.",
                fontSize = 13.sp, color = c.textStrong,
                modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(12.dp),
            )
            Box(
                Modifier.padding(top = 16.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(c.warning)
                    .clickable { confirmDelete = false; onDelete() },
                contentAlignment = Alignment.Center,
            ) { Text("Profili kalıcı olarak sil", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color.White) }
            SecondaryAction("Vazgeç", Modifier.padding(top = 8.dp).fillMaxWidth()) { confirmDelete = false }
        }
    }
}

@Composable
private fun FormLabel(text: String) {
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = LocalBebekColors.current.textStrong, modifier = Modifier.padding(top = 20.dp))
}

@Composable
private fun Hint(text: String) {
    Text(text, fontSize = 13.sp, color = LocalBebekColors.current.textMuted, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun ErrorLine(text: String) {
    val c = LocalBebekColors.current
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        BebekIcon(BebekIcons.Warning, null, size = 14.dp, tint = c.warning)
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 13.sp, color = c.warning)
    }
}

@Composable
private fun AccentChoice(a: AppAccent, selected: Boolean, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Column(
        Modifier.widthIn(min = 56.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(a.primaryContainer)
                .border(if (selected) 2.5.dp else 1.dp, if (selected) a.primary else c.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) BebekIcon(BebekIcons.Check, null, modifier = com.berkeozkul.babylog.ui.motion.popIn(), size = 18.dp, tint = a.primary)
            else Box(Modifier.size(16.dp).clip(CircleShape).background(a.primary))
        }
        Text(a.label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = c.textStrong)
    }
}
