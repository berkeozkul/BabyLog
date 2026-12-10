package com.berkeozkul.babylog.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Milestone
import com.berkeozkul.babylog.photo.photoUri
import com.berkeozkul.babylog.photo.resolvePhotoPath
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

internal val MEMORY_TINTS = listOf(Color(0xFFC9A98C), Color(0xFFC7D3CC), Color(0xFFE2D6C6), Color(0xFFD6CBD2), Color(0xFFD3D0C3), Color(0xFFCBD3D8))
internal const val FAV_KEY = "memory_favs"
internal const val COVER_KEY = "memory_cover"

internal fun memoryKindOf(m: Milestone): String = when {
    m.note?.startsWith("[Aylık]") == true -> "Aylık"
    m.note?.startsWith("[Gündelik]") == true -> "Gündelik"
    else -> "İlk kez"
}

internal fun memoryNoteOf(m: Milestone): String? = m.note?.removePrefix("[Aylık]")?.removePrefix("[Gündelik]")?.trim()?.ifBlank { null }

private fun taggedNote(kind: String, note: String?): String? =
    when (kind) { "Aylık" -> "[Aylık] ${note.orEmpty()}"; "Gündelik" -> "[Gündelik] ${note.orEmpty()}"; else -> note.orEmpty() }.trim().ifBlank { null }

/** "4 günlük", "3 haftalık", "5 aylık". */
internal fun memoryAge(birth: LocalDate?, date: LocalDate?): String? {
    if (birth == null || date == null) return null
    val d = birth.daysUntil(date)
    if (d < 0) return null
    return when {
        d < 28 -> "$d günlük"
        d < 84 -> "${d / 7} haftalık"
        else -> {
            val m = (date.year - birth.year) * 12 + (date.monthNumber - birth.monthNumber) - if (date.dayOfMonth < birth.dayOfMonth) 1 else 0
            if (m < 24) "$m aylık" else "${m / 12} yaşında"
        }
    }
}

@Composable
internal fun MemoryPhoto(m: Milestone, modifier: Modifier) {
    Box(modifier.background(MEMORY_TINTS[(m.id % MEMORY_TINTS.size).toInt()])) {
        m.photoPath?.let { AsyncImage(photoUri(it), m.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        if (m.photoPath == null) Icon(BtIcons.Ani, null, Modifier.align(Alignment.Center).size(28.dp), tint = Color(0x99202522))
    }
}

@Composable
internal fun KindBadge(kind: String) {
    val c = LocalBebekColors.current
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).background(c.actionContainer).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (kind == "Aylık") BtIcons.Takvim else BtIcons.Ilkler, null, Modifier.size(12.dp), tint = c.action)
        Text(kind, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(start = 4.dp))
    }
}

/** Anı görüntüleyici (açık tema): fotoğraf, küçük resim şeridi, not, o günün özeti ve alt işlemler. */
@Composable
internal fun MemoryViewer(
    repo: Repository,
    list: List<Milestone>,
    startId: Long,
    birth: LocalDate?,
    backupIo: BackupIo?,
    favs: Set<Long>,
    onToggleFav: (Long) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var currentId by remember { mutableStateOf(startId) }
    val m = list.firstOrNull { it.id == currentId } ?: list.firstOrNull() ?: run { onClose(); return }
    val index = list.indexOf(m)
    val date = runCatching { LocalDate.parse(m.date) }.getOrNull()
    val kind = memoryKindOf(m)
    val note = memoryNoteOf(m)
    val age = memoryAge(birth, date)
    var toast by remember { mutableStateOf<String?>(null) }
    var more by remember { mutableStateOf(false) }
    var share by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var zoom by remember { mutableStateOf(false) }
    LaunchedEffect(toast) { if (toast != null) { delay(2500); toast = null } }

    val dayEvents by remember(date) { date?.let { repo.eventsForDay(it) } ?: kotlinx.coroutines.flow.flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val growth by repo.growth().collectAsState(initial = emptyList())
    val sleepMin = dayEvents.filter { it.type == "SLEEP" }.sumOf { parseMinutes(it.detail) }
    val feeds = dayEvents.count { it.type == "NURSE" || it.type == "FEED" || it.type == "FOOD" }
    val weight = growth.filter { it.weightKg != null && it.date <= m.date }.maxByOrNull { it.date }?.weightKg
    val dateLine = listOfNotNull(date?.let { "${trLongDate(it)} ${it.year}" }, age).joinToString(" · ")

    fun update(title: String = m.title, d: String = m.date, n: String? = m.note) {
        scope.launch { repo.updateMilestone(m.id, title, d, n, m.photoPath) }
    }

    Box(modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTap(LineIcons.ChevronLeft, "Geri", onClose)
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(m.title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${index + 1} / ${list.size}", fontSize = 13.sp, color = c.textMuted)
                }
                IconTap(LineIcons.More3, "Seçenekler") { more = true }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp)) {
                MemoryPhoto(m, Modifier.fillMaxWidth().height(330.dp).clip(RoundedCornerShape(14.dp)).clickable(enabled = m.photoPath != null) { zoom = true })
                if (list.size > 1) {
                    Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        list.forEach { t ->
                            val sel = t.id == m.id
                            Box(
                                Modifier.size(44.dp)
                                    .then(if (sel) Modifier.border(2.dp, c.action, RoundedCornerShape(10.dp)).padding(4.dp) else Modifier.graphicsLayer { alpha = .85f })
                                    .clip(RoundedCornerShape(if (sel) 6.dp else 8.dp)).clickable { currentId = t.id },
                            ) { MemoryPhoto(t, Modifier.fillMaxSize()) }
                        }
                    }
                }
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (kind != "Gündelik") { KindBadge(kind); Spacer(Modifier.width(8.dp)) }
                    Text(dateLine, fontSize = 14.sp, color = c.textMuted)
                }
                note?.let { Text(it, fontSize = 16.sp, lineHeight = 24.sp, color = c.textStrong, modifier = Modifier.padding(top = 8.dp)) }
                if (sleepMin > 0 || feeds > 0 || weight != null) {
                    Text("O GÜN", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, color = c.textMuted, modifier = Modifier.padding(top = 12.dp))
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (sleepMin > 0) DayChip(BtIcons.Uyku, if (sleepMin >= 60) "${sleepMin / 60} sa uyku" else "$sleepMin dk uyku")
                        if (feeds > 0) DayChip(BtIcons.Emzirme, "$feeds beslenme")
                        weight?.let { DayChip(BtIcons.Kilo, "${trKg(it)} kg") }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Row(Modifier.fillMaxWidth().background(c.surface).windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 12.dp, vertical = 4.dp)) {
                val fav = m.id in favs
                BarAction(if (fav) BebekIcons.navSelected("M12 20 s-8 -4.7 -8 -10.5 A4.5 4.5 0 0 1 12 6.8 a4.5 4.5 0 0 1 8 2.7 C20 15.3 12 20 12 20z") else BtIcons.Kalp,
                    if (fav) "Favoride" else "Favori", if (fav) c.action else c.textStrong) { onToggleFav(m.id) }
                BarAction(BtIcons.Paylas, "Paylaş") { share = true }
                BarAction(BebekIcons.line("M12 4 v11M7 10 l5 5 5 -5M5 20 h14"), "İndir", enabled = m.photoPath != null && backupIo != null) {
                    m.photoPath?.let { p -> backupIo?.savePhotoToGallery(p) { ok -> toast = if (ok) "Galeriye kaydedildi" else "Kaydedilemedi · izinleri kontrol edin" } }
                }
                BarAction(BtIcons.Duzenle, "Düzenle") { edit = true }
            }
        }

        toast?.let {
            Text(it, color = Color.White, fontSize = 15.sp,
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(10.dp)).background(Color(0xE6202522)).padding(horizontal = 16.dp, vertical = 12.dp))
        }

        if (confirmDelete) {
            Box(Modifier.fillMaxSize().background(Color(0x73202522)).clickable(interactionSource = null, indication = null) { confirmDelete = false })
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
                    .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
            ) {
                Text("Anı silinsin mi?", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text("“${m.title}” uygulamadan kaldırılır. Telefon galerinizdeki kopya silinmez. Bu işlem geri alınamaz.",
                    fontSize = 16.sp, lineHeight = 23.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(20.dp))
                DialogButton("Vazgeç", c.textStrong, c.border) { confirmDelete = false }
                Spacer(Modifier.height(8.dp))
                DialogButton("Anıyı sil", c.error, c.error) {
                    confirmDelete = false
                    val next = list.getOrNull(index + 1) ?: list.getOrNull(index - 1)
                    scope.launch { repo.deleteMilestone(m.id) }
                    if (next == null) onClose() else currentId = next.id
                }
            }
        }
    }

    if (more) DesignSheet("Anı seçenekleri", { more = false }) {
        val monthLabel = date?.let { "${TR_MONTHS_FULL[it.monthNumber - 1]} aylık kartına ekle" } ?: "Aylık kartına ekle"
        if (m.photoPath != null && birth != null && date != null) SheetOption(BtIcons.Takvim, monthLabel) {
            val months = ((date.year - birth.year) * 12 + (date.monthNumber - birth.monthNumber) - if (date.dayOfMonth < birth.dayOfMonth) 1 else 0).coerceAtLeast(0)
            scope.launch { repo.setSetting("monthly_photo_$months", m.photoPath!!) }
            more = false; toast = "Aylık karta eklendi"
        }
        if (kind == "İlk kez") SheetOption(BtIcons.Ilkler, "İlklerden çıkar") { update(n = taggedNote("Gündelik", note)); more = false }
        else SheetOption(BtIcons.Ilkler, "İlkler zaman çizelgesinde göster") { update(n = taggedNote("İlk kez", note)); more = false }
        if (m.photoPath != null) SheetOption(BtIcons.Fotograf, "Kapak fotoğrafı yap") {
            scope.launch { repo.setSetting(COVER_KEY, m.id.toString()) }; more = false; toast = "Kapak fotoğrafı yapıldı"
        }
        SheetOption(BtIcons.Takvim, "Tarihi değiştir") { more = false; pickDate = true }
        Row(
            Modifier.padding(top = 10.dp).fillMaxWidth().height(52.dp).clickable { more = false; confirmDelete = true },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(BtIcons.Sil, null, Modifier.size(20.dp), tint = c.error)
            Text("Anıyı sil", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.error, modifier = Modifier.padding(start = 10.dp))
        }
    }

    if (share) MemoryShareSheet(m, dateLine, note, backupIo, { share = false })

    if (edit) DesignSheet("Anıyı düzenle", { edit = false }) {
        var title by remember { mutableStateOf(m.title) }
        var text by remember { mutableStateOf(note.orEmpty()) }
        var k by remember { mutableStateOf(kind) }
        FieldLabel("Başlık")
        DesignInput(title, { title = it }, "Başlık")
        FieldLabel("Tür")
        ChoiceRow(listOf("İlk kez", "Gündelik", "Aylık"), k) { k = it }
        FieldLabel("Not")
        DesignInput(text, { text = it }, "Not (isteğe bağlı)")
        PrimaryAction("Kaydet", enabled = title.isNotBlank()) { update(title = title.trim(), n = taggedNote(k, text)); edit = false }
    }

    if (pickDate) PastDatePicker(date, { pickDate = false }) { update(d = it.toString()); pickDate = false }

    if (zoom && m.photoPath != null) androidx.compose.ui.window.Dialog(
        onDismissRequest = { zoom = false },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            ZoomableImage(photoUri(m.photoPath!!), m.title, onTap = { zoom = false })
            Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp).size(44.dp).clip(CircleShape).clickable { zoom = false }, contentAlignment = Alignment.Center) {
                Icon(LineIcons.Close, "Kapat", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }
}

private val TR_MONTHS_FULL = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")

private fun trKg(v: Double): String {
    val r = kotlin.math.round(v * 100).toLong()
    val s = "${r / 100},${(r % 100).toString().padStart(2, '0')}".trimEnd('0').trimEnd(',')
    return s
}

@Composable
private fun IconTap(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, Modifier.size(22.dp), tint = LocalBebekColors.current.textStrong)
    }
}

@Composable
private fun DayChip(icon: ImageVector, text: String) {
    val c = LocalBebekColors.current
    Row(Modifier.clip(RoundedCornerShape(8.dp)).background(c.surfaceSubtle).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = c.textStrong)
        Text(text, fontSize = 13.sp, color = c.textStrong, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun RowScope.BarAction(icon: ImageVector, label: String, tint: Color = LocalBebekColors.current.textStrong, enabled: Boolean = true, onClick: () -> Unit) {
    val col = if (enabled) tint else LocalBebekColors.current.textMuted.copy(alpha = .5f)
    Column(
        Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(10.dp)).clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = col)
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = col, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun SheetOption(icon: ImageVector, text: String, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), tint = c.textMuted)
            Text(text, fontSize = 16.sp, color = c.textStrong, modifier = Modifier.padding(start = 12.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
    }
}

@Composable
private fun DialogButton(text: String, fg: Color, border: Color, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).border(1.dp, border, RoundedCornerShape(10.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = fg)
    }
}

/** "Nasıl paylaşalım?" — yalnızca fotoğraf, tarihli kart (4:5) veya hikâye (9:16). */
@Composable
private fun MemoryShareSheet(m: Milestone, dateLine: String, note: String?, backupIo: BackupIo?, onDismiss: () -> Unit) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var choice by remember { mutableStateOf(if (m.photoPath != null) 0 else 1) }
    val cardLayer = rememberGraphicsLayer()
    val storyLayer = rememberGraphicsLayer()
    DesignSheet("Nasıl paylaşalım?", onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MemoryPhoto(m, Modifier.width(56.dp).height(70.dp).clip(RoundedCornerShape(8.dp)))
            Text("${m.title}\n$dateLine", fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(start = 12.dp))
        }
        val opts = buildList {
            if (m.photoPath != null) add(Triple(0, "Yalnızca fotoğraf", "Orijinal kalite"))
            add(Triple(1, "Tarihli kart", "Fotoğraf + yaş + not · 4:5"))
            add(Triple(2, "Hikâye", "9:16 · Instagram, WhatsApp durum"))
        }
        opts.forEach { (id, title, sub) ->
            val sel = choice == id
            Row(
                Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (sel) c.actionContainer else c.surface)
                    .border(if (sel) 2.dp else 1.dp, if (sel) c.action else c.border, RoundedCornerShape(10.dp))
                    .clickable { choice = id }.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(when (id) { 0 -> BtIcons.Fotograf; 1 -> BtIcons.Ani; else -> BtIcons.Paylas }, null, Modifier.size(20.dp), tint = c.textStrong)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(sub, fontSize = 13.sp, color = c.textMuted)
                }
            }
        }
        PrimaryAction("Paylaş", enabled = backupIo != null) {
            val io = backupIo ?: return@PrimaryAction
            when (choice) {
                0 -> m.photoPath?.let { io.sharePhoto(resolvePhotoPath(it)) }
                1 -> scope.launch { io.shareImage("ani_${m.id}.png", cardLayer.toImageBitmap()) }
                else -> scope.launch { io.shareImage("ani_${m.id}_hikaye.png", storyLayer.toImageBitmap()) }
            }
            onDismiss()
        }
        // Paylaşılacak görseller ekran dışında çizilir.
        Box(Modifier.requiredSize(0.dp)) {
            Box(Modifier.offset(x = 4000.dp).requiredSize(320.dp, 400.dp).drawWithContent { cardLayer.record { this@drawWithContent.drawContent() }; drawLayer(cardLayer) }) {
                ShareCard(m, dateLine, note, story = false)
            }
            Box(Modifier.offset(x = 4000.dp).requiredSize(270.dp, 480.dp).drawWithContent { storyLayer.record { this@drawWithContent.drawContent() }; drawLayer(storyLayer) }) {
                ShareCard(m, dateLine, note, story = true)
            }
        }
    }
}

@Composable
private fun ShareCard(m: Milestone, dateLine: String, note: String?, story: Boolean) {
    Column(Modifier.fillMaxSize().background(Color(0xFFFFFCF7))) {
        MemoryPhoto(m, Modifier.fillMaxWidth().weight(if (story) 1.4f else 2.2f))
        Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 18.dp, vertical = 14.dp)) {
            Text(dateLine.uppercase(), fontSize = 11.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
            Text(m.title, fontSize = if (story) 24.sp else 20.sp, lineHeight = if (story) 28.sp else 24.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF202522), modifier = Modifier.padding(top = 4.dp))
            note?.let { Text(it, fontSize = 13.sp, lineHeight = 18.sp, color = Color(0xFF5D655F), maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp)) }
            Spacer(Modifier.weight(1f))
            Text("BabyLog", fontSize = 11.sp, color = Color(0xFF5D655F))
        }
    }
}

/** İki parmakla büyütme/kaydırma, çift dokunuşla 1x ↔ 2.5x. */
@Composable
private fun ZoomableImage(url: String, description: String, onTap: () -> Unit) {
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val shownScale by animateFloatAsState(scale)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        fun clamp(o: Offset, s: Float) = Offset(
            o.x.coerceIn(-(w * (s - 1) / 2), w * (s - 1) / 2),
            o.y.coerceIn(-(h * (s - 1) / 2), h * (s - 1) / 2),
        )
        AsyncImage(
            url, description, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { p ->
                            if (scale > 1.1f) { scale = 1f; offset = Offset.Zero }
                            else { scale = 2.5f; offset = clamp(Offset((w / 2 - p.x) * 1.5f, (h / 2 - p.y) * 1.5f), 2.5f) }
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val s = (scale * zoom).coerceIn(1f, 6f)
                        scale = s
                        offset = if (s == 1f) Offset.Zero else clamp(offset + pan, s)
                    }
                }
                .graphicsLayer { scaleX = shownScale; scaleY = shownScale; translationX = offset.x; translationY = offset.y },
        )
    }
}
