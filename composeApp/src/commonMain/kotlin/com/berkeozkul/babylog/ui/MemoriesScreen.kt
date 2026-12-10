package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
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

private val TILE_TINTS = listOf(Color(0xFFD9D2C3), Color(0xFFC9D6CE), Color(0xFFD7CCD6), Color(0xFFC5D0DB), Color(0xFFD5D1C2))

private fun memoryKind(m: Milestone): String = when {
    m.note?.startsWith("[Aylık]") == true -> "Aylık"
    m.note?.startsWith("[Gündelik]") == true -> "Gündelik"
    else -> "İlk kez"
}

private fun memoryNote(m: Milestone): String? = m.note?.removePrefix("[Aylık]")?.removePrefix("[Gündelik]")?.trim()?.ifBlank { null }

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
    var filter by remember { mutableStateOf("Tümü") }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Milestone?>(null) }
    val birth = birthDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    var addingFirst by remember { mutableStateOf<String?>(null) }
    var story by remember { mutableStateOf(false) }
    val growth by repo.growth().collectAsState(initial = emptyList())
    var sleeps by remember { mutableStateOf<List<com.berkeozkul.babylog.db.Event>>(emptyList()) }
    var monthPhoto by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        sleeps = repo.eventsSince(Repository.today().minus(62, kotlinx.datetime.DateTimeUnit.DAY).toString()).filter { it.type == "SLEEP" }
    }
    val stats = birth?.let { monthlyStats(it, Repository.today(), growth, all, sleeps) }
    androidx.compose.runtime.LaunchedEffect(stats?.months) {
        stats?.let { st -> monthPhoto = repo.getSetting("monthly_photo_${st.months}")?.ifBlank { null } }
    }
    val savedMonthly = stats != null && all.any { it.note?.startsWith("[Aylık]") == true && it.date == stats.date.toString() }

    if (addingFirst != null) AddFirstSheet(picker, addingFirst!!.ifEmpty { null }, onDismiss = { addingFirst = null }) { title, date, note, photo, tooth ->
        scope.launch {
            repo.addMilestone(title, date.toString(), note.ifBlank { null }, photo)
            if (tooth) repo.setTooth("l_R0", true)
            addingFirst = null
        }
    }
    if (story && stats != null && backupIo != null) {
        StoryPreviewPage(babyName, stats, monthPhoto, backupIo, onBack = { story = false }, modifier = modifier)
        return
    }
    if (filter == "İlkler") {
        FirstsPage(babyName, all, onBack = { filter = "Tümü" }, onAdd = { addingFirst = it ?: "" }, onOpen = { deleting = it }, modifier = modifier)
        deleting?.let { m -> MemoryViewer(m, memoryKind(m), memoryNote(m), backupIo, { deleting = null }) { scope.launch { repo.deleteMilestone(m.id) }; deleting = null } }
        return
    }
    val shown = when (filter) {
        "İlkler" -> all.filter { memoryKind(it) == "İlk kez" }
        "Aylık" -> all.filter { memoryKind(it) == "Aylık" }
        else -> all
    }

    DetailPage("Anılar", onBack, modifier, subtitle = "${all.size} anı", action = "Ekle", onAction = { adding = true }) {
        Row(Modifier.padding(20.dp)) { ChoiceRow(listOf("Tümü", "İlkler", "Aylık"), filter, height = 40) { filter = it } }
        if (filter == "Aylık" && stats != null) {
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
            Spacer(Modifier.height(16.dp))
        }
        if (all.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                BebekIcon(BebekIcons.Image, null, size = 28.dp, tint = c.textMuted)
                Text("İlk anınızı saklayın", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 12.dp))
                Text("İlk gülümseme, diş veya adım… Ekle'ye dokunarak fotoğraflı bir anı ekleyin.", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
            }
        }
        // Group by baby's age in months
        val groups = shown.groupBy { m ->
            val d = runCatching { LocalDate.parse(m.date) }.getOrNull()
            if (birth != null && d != null) {
                val months = (d.year - birth.year) * 12 + (d.monthNumber - birth.monthNumber) - if (d.dayOfMonth < birth.dayOfMonth) 1 else 0
                "${months.coerceAtLeast(0)}. ay"
            } else d?.let { "${it.year}" } ?: ""
        }
        groups.forEach { (label, items) ->
            Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { m ->
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(4.dp))
                                    .background(TILE_TINTS[(m.id % TILE_TINTS.size).toInt()])
                                    .clickable { deleting = m },
                            ) {
                                m.photoPath?.let { AsyncImage(com.berkeozkul.babylog.photo.photoUri(it), m.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                                val hasPhoto = m.photoPath != null
                                Box(
                                    Modifier.align(Alignment.BottomStart).fillMaxWidth().then(
                                        if (hasPhoto) Modifier.background(
                                            androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color(0xB3000000)))
                                        ) else Modifier,
                                    ).padding(start = 8.dp, end = 8.dp, top = 18.dp, bottom = 6.dp),
                                ) {
                                    Text(
                                        m.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp,
                                        color = if (hasPhoto) Color.White else Color(0xFF202522), maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        val firsts = all.filter { memoryKind(it) == "İlk kez" }
        if (firsts.isNotEmpty() && filter != "Aylık") {
            Text("İlkler", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 4.dp))
            RowDivider()
            firsts.forEach { m ->
                val d = runCatching { LocalDate.parse(m.date) }.getOrNull()
                ListRow(m.title, memoryNote(m), icon = BebekIcons.Heart, trailing = d?.let { trShortDate(it) }, onClick = { deleting = m })
            }
        }
        FootNote("Fotoğraflar cihazda saklanır; yedeğe dahil etmek isteğe bağlıdır.")
    }

    if (adding) AddMemorySheet(picker, onDismiss = { adding = false }) { title, date, kind, note, photo ->
        val tagged = when (kind) { "Aylık" -> "[Aylık] $note"; "Gündelik" -> "[Gündelik] $note"; else -> note }.trim().ifBlank { null }
        scope.launch { repo.addMilestone(title, date.toString(), tagged, photo); adding = false }
    }
    deleting?.let { m -> MemoryViewer(m, memoryKind(m), memoryNote(m), backupIo, { deleting = null }) { scope.launch { repo.deleteMilestone(m.id) }; deleting = null } }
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
        Box(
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
