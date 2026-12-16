package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextAlign
import kotlinx.datetime.daysUntil
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Milestone
import com.berkeozkul.babylog.photo.PhotoPicker
import com.berkeozkul.babylog.photo.PhotoSource
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

private fun memoryKind(m: Milestone): String = memoryKindOf(m)
private fun memoryNote(m: Milestone): String? = memoryNoteOf(m)

private val MONTHS_LONG = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")

@Composable
fun MemoriesScreen(
    repo: Repository,
    picker: PhotoPicker,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    birthDate: String? = null,
    babyName: String = "",
    backupIo: com.berkeozkul.babylog.data.BackupIo? = null,
) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val all by repo.milestones().collectAsState(initial = emptyList())
    var filter by remember { mutableStateOf(MemoriesOpenFilter.pending?.also { MemoriesOpenFilter.pending = null } ?: "Tümü") }
    var adding by remember { mutableStateOf(false) }
    var addingNoPhoto by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<Long?>(null) }
    var viewList by remember { mutableStateOf<List<Milestone>>(emptyList()) }
    val birth = birthDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    var addingFirst by remember { mutableStateOf<String?>(null) }
    var story by remember { mutableStateOf(false) }
    val growth by repo.growth().collectAsState(initial = emptyList())
    var sleeps by remember { mutableStateOf<List<com.berkeozkul.babylog.db.Event>>(emptyList()) }
    var monthPhoto by remember { mutableStateOf<String?>(null) }
    var favs by remember { mutableStateOf(setOf<Long>()) }
    var cover by remember { mutableStateOf<Long?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        sleeps = repo.eventsSince(Repository.today().minus(62, kotlinx.datetime.DateTimeUnit.DAY).toString()).filter { it.type == "SLEEP" }
        favs = repo.getSetting(FAV_KEY).orEmpty().split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()
    }
    androidx.compose.runtime.LaunchedEffect(viewing) { cover = repo.getSetting(COVER_KEY)?.toLongOrNull() }
    val stats = birth?.let { monthlyStats(it, Repository.today(), growth, all, sleeps) }
    androidx.compose.runtime.LaunchedEffect(stats?.months, viewing) {
        stats?.let { st -> monthPhoto = repo.getSetting("monthly_photo_${st.months}")?.ifBlank { null } }
    }
    val savedMonthly = stats != null && all.any { it.note?.startsWith("[Aylık]") == true && it.date == stats.date.toString() }
    fun toggleFav(id: Long) {
        favs = if (id in favs) favs - id else favs + id
        scope.launch { repo.setSetting(FAV_KEY, favs.joinToString(",")) }
    }

    if (addingFirst != null) AddFirstSheet(picker, addingFirst!!.ifEmpty { null }, onDismiss = { addingFirst = null }) { title, date, note, photo, tooth ->
        scope.launch {
            repo.addMilestone(title, date.toString(), note.ifBlank { null }, photo)
            if (tooth) repo.setTooth("l_R0", true)
            addingFirst = null
        }
    }
    val backMod = com.berkeozkul.babylog.ui.motion.rememberBackEnter((story && stats != null && backupIo != null) || viewing != null || filter == "İlkler", rootIsDetailPage = true)
    if (story && stats != null && backupIo != null) {
        StoryPreviewPage(babyName, stats, monthPhoto, backupIo, onBack = { story = false }, modifier = modifier,
            photos = monthPhotos(stats, all, favs, monthPhoto))
        return
    }
    viewing?.let { id ->
        val live = viewList.mapNotNull { v -> all.firstOrNull { it.id == v.id } }.ifEmpty { all }
        MemoryViewer(repo, live, id, birth, backupIo, favs, ::toggleFav, onClose = { viewing = null }, modifier = modifier)
        return
    }
    fun open(m: Milestone, list: List<Milestone>) { viewList = list; viewing = m.id }
    if (filter == "İlkler") {
        com.berkeozkul.babylog.ui.motion.PageEnter { FirstsPage(babyName, all, onBack = { filter = "Tümü" }, onAdd = { addingFirst = it ?: "" }, onOpen = { m -> open(m, all.filter { memoryKind(it) == "İlk kez" }) }, modifier = modifier) }
        return
    }
    val shown = when (filter) {
        "Favoriler" -> all.filter { it.id in favs }
        "Aylık" -> all.filter { memoryKind(it) == "Aylık" }
        else -> all
    }
    @Suppress("NAME_SHADOWING") val modifier = modifier.then(backMod)

    if (all.isEmpty()) {
        DetailPage("Anılar", onBack, modifier, subtitle = babyName.ifBlank { null }) {
            Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 110.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(BtIcons.Fotograf, null, Modifier.size(28.dp), tint = c.textMuted)
                }
                Text("İlk anıyı ekleyin", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
                Text("Fotoğraf ve kısa bir not ekleyin; tarih ve bebeğin yaşı otomatik yazılır. Ay dönümlerinde bunlardan bir kart hazırlarız.",
                    fontSize = 16.sp, lineHeight = 24.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                PrimaryAction("Fotoğraf ekle", top = 20.dp) { adding = true }
            }
            Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).clickable { addingNoPhoto = true; adding = true }, contentAlignment = Alignment.Center) {
                Text("Fotoğrafsız not ekle", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.action)
            }
        }
    } else Column(modifier.fillMaxSize().background(c.background)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Icon(LineIcons.ChevronLeft, "Geri", Modifier.size(22.dp), tint = c.textStrong)
            }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text("Anılar", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(listOf(babyName, "${all.size} anı").filter { it.isNotBlank() }.joinToString(" · "), fontSize = 13.sp, color = c.textMuted)
            }
            Row(
                Modifier.padding(end = 12.dp).height(40.dp).clip(RoundedCornerShape(20.dp)).background(c.action).clickable { addingNoPhoto = false; adding = true }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(BtIcons.Ekle, null, Modifier.size(18.dp), tint = c.actionContent)
                Text("Ekle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.actionContent, modifier = Modifier.padding(start = 6.dp))
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Tümü", "İlkler", "Favoriler", "Aylık").forEach { f ->
                    val sel = filter == f
                    Row(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(10.dp)).background(if (sel) c.actionContainer else c.surface)
                            .border(if (sel) 2.dp else 1.dp, if (sel) c.action else c.border, RoundedCornerShape(10.dp)).clickable { filter = f },
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (sel) Icon(LineIcons.Check, null, com.berkeozkul.babylog.ui.motion.popOn(true).padding(end = 4.dp).size(14.dp), tint = c.textStrong)
                        Text(f, fontSize = 15.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, color = c.textStrong, maxLines = 1)
                    }
                }
            }
            if (filter == "Aylık" && stats != null) {
                Spacer(Modifier.height(16.dp))
                MonthlyCard(
                    babyName, stats, monthPhoto,
                    onPickPhoto = { picker.pick(PhotoSource.GALLERY) { p -> if (p != null) { monthPhoto = p; scope.launch { repo.setSetting("monthly_photo_${stats.months}", p) } } } },
                    onPreview = { story = true },
                    onSave = {
                        if (!savedMonthly) scope.launch { repo.addMilestone("$babyName ${stats.months} aylık oldu", stats.date.toString(), "[Aylık]", monthPhoto) }
                    },
                    saved = savedMonthly,
                )
                if (stats.height == null) FootNote("Boy ölçümü bu ay girilmediyse ilgili kutu “Ölçüm yok” olarak görünür.")
            }
            if (shown.isEmpty()) {
                EmptyLayout(EmptySection.MEMORIES, if (filter == "Favoriler") "Henüz favori anı yok" else "Henüz anı yok",
                    if (filter == "Favoriler") "Bir anıyı açıp kalbe dokunduğunuzda burada toplanır." else "İlk gülüş, ilk banyo ya da sıradan bir gün; ilk anıyı ekleyin.",
                    if (filter == "Favoriler") null else "Anı ekle") { addingFirst = "" }
            }
            // Takvim ayına göre grupla: "Aralık 2026"
            val groups = shown.groupBy { m -> runCatching { LocalDate.parse(m.date) }.getOrNull()?.let { it.year * 100 + it.monthNumber } ?: 0 }
            groups.forEach { (key, items) ->
                val dates = items.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
                val weeks = if (birth != null && dates.isNotEmpty()) {
                    val a = (birth.daysUntil(dates.min()) / 7).coerceAtLeast(0); val b = (birth.daysUntil(dates.max()) / 7 + 1).coerceAtLeast(1)
                    "$a–$b. hafta"
                } else ""
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp), verticalAlignment = Alignment.Bottom) {
                    Text(if (key == 0) "Tarihsiz" else "${MONTHS_LONG[key % 100 - 1]} ${key / 100}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                    Text(weeks, fontSize = 13.sp, color = c.textMuted)
                }
                val hero = items.firstOrNull { it.id == cover } ?: items.firstOrNull { it.photoPath != null } ?: items.first()
                val rest = items.filter { it.id != hero.id }
                val heroDate = runCatching { LocalDate.parse(hero.date) }.getOrNull()
                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable { open(hero, shown) }.padding(10.dp),
                ) {
                    MemoryPhoto(hero, Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(10.dp)))
                    Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(hero.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (hero.id in favs) Icon(BtIcons.Kalp, "Favori", Modifier.padding(start = 8.dp).size(18.dp), tint = c.action)
                            Icon(LineIcons.ChevronRight, null, Modifier.padding(start = 8.dp).size(18.dp), tint = c.textMuted)
                        }
                        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (memoryKind(hero) != "Gündelik") { KindBadge(memoryKind(hero)); Spacer(Modifier.width(8.dp)) }
                            Text(listOfNotNull(heroDate?.let { trShortDate(it) }, memoryAge(birth, heroDate)).joinToString(" · "), fontSize = 13.sp, color = c.textMuted)
                        }
                    }
                }
                rest.chunked(2).forEach { pair ->
                    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        pair.forEach { m ->
                            val d = runCatching { LocalDate.parse(m.date) }.getOrNull()
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { open(m, shown) }) {
                                MemoryPhoto(m, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp)))
                                Text(m.title, fontSize = 15.sp, lineHeight = 19.5.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                                Text(listOfNotNull(d?.let { trShortDate(it) }, memoryAge(birth, d)).joinToString(" · "), fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
                                if (memoryKind(m) != "Gündelik") Box(Modifier.padding(top = 4.dp)) { KindBadge(memoryKind(m)) }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            FootNote("Fotoğraflar cihazda saklanır; yedeğe dahil etmek isteğe bağlıdır.", top = 24)
            Spacer(Modifier.height(16.dp))
        }
    }

    if (adding) AddMemorySheet(picker, askPhoto = !addingNoPhoto, onDismiss = { adding = false }) { title, date, kind, note, photo ->
        val tagged = when (kind) { "Aylık" -> "[Aylık] $note"; "Gündelik" -> "[Gündelik] $note"; else -> note }.trim().ifBlank { null }
        scope.launch { repo.addMilestone(title, date.toString(), tagged, photo); adding = false }
    }
}

@Composable
private fun MemoryDialog(m: Milestone, onClose: () -> Unit, onDelete: () -> Unit) {
    val c = LocalBebekColors.current
        AlertDialog(
            onDismissRequest = onClose,
            containerColor = c.surface,
            title = { Text(m.title, color = c.textStrong) },
            text = { Text(listOfNotNull(runCatching { LocalDate.parse(m.date) }.getOrNull()?.let { "${trLongDate(it)} ${it.year}" }, memoryNote(m)).joinToString("\n"), color = c.textMuted) },
            confirmButton = { TextButton(onClick = onClose) { Text("Kapat", color = c.action) } },
            dismissButton = { TextButton(onClick = onDelete) { Text("Anıyı sil", color = c.error) } },
        )
}

@Composable
private fun AddMemorySheet(
    picker: PhotoPicker,
    askPhoto: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (String, LocalDate, String, String, String?) -> Unit,
) {
    val c = LocalBebekColors.current
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(Repository.today()) }
    var kind by remember { mutableStateOf("İlk kez") }
    var note by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    DesignSheet("Anı ekle", onDismiss) {
        if (askPhoto) Box(
            Modifier.padding(top = 16.dp).fillMaxWidth().height(140.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFD7CCD6))
                .clickable { picker.pick(PhotoSource.GALLERY) { if (it != null) photo = it } },
        ) {
            photo?.let { AsyncImage(com.berkeozkul.babylog.photo.photoUri(it), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            Text(
                if (photo == null) "Fotoğraf seç" else "Değiştir", fontSize = 12.sp, color = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x99000000)).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        FieldLabel("Başlık")
        DesignInput(title, { title = it }, "Örn. İlk kahkaha", focused = true)
        FieldLabel("Tarih")
        TimeField(if (date == Repository.today()) "Bugün · ${trShortDate(date)}" else "${trLongDate(date)} ${date.year}") { picking = true }
        FieldLabel("Tür")
        ChoiceRow(listOf("İlk kez", "Gündelik", "Aylık"), kind) { kind = it }
        FieldLabel("Not")
        DesignInput(note, { note = it }, "Not (isteğe bağlı)")
        PrimaryAction("Anıyı kaydet", enabled = title.isNotBlank()) { onSave(title.trim(), date, kind, note, photo) }
    }
    if (picking) PastDatePicker(date, { picking = false }) { date = it }
}
