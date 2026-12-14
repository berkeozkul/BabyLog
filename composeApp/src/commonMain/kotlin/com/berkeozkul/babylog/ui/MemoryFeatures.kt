package com.berkeozkul.babylog.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.db.Growth
import com.berkeozkul.babylog.db.Milestone
import com.berkeozkul.babylog.photo.PhotoPicker
import com.berkeozkul.babylog.photo.PhotoSource
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus

private val MONTHS_UP = listOf("OCAK", "ŞUBAT", "MART", "NİSAN", "MAYIS", "HAZİRAN", "TEMMUZ", "AĞUSTOS", "EYLÜL", "EKİM", "KASIM", "ARALIK")
private fun f1(v: Double) = ((kotlin.math.round(kotlin.math.abs(v) * 10)).toLong()).let { "${it / 10},${it % 10}" }
private fun f2(v: Double) = ((kotlin.math.round(v * 100)).toLong()).let { "${it / 100},${(it % 100).toString().padStart(2, '0')}" }
private fun signed(v: Double) = (if (v < 0) "−" else "+") + f1(v)
private fun hm(min: Int) = if (min >= 60) "${min / 60} sa ${(min % 60).toString().padStart(2, '0')} dk" else "$min dk"

internal fun isFirst(m: Milestone) = m.note?.startsWith("[Aylık]") != true && m.note?.startsWith("[Gündelik]") != true
internal fun plainNote(m: Milestone): String? = m.note?.removePrefix("[Aylık]")?.removePrefix("[Gündelik]")?.trim()?.ifBlank { null }

// --------------------------------------------------------------------------- Ay dönümü

internal data class MonthlyStats(
    val months: Int, val date: LocalDate,
    val weight: Pair<Double, Double>?, val height: Pair<Double, Double>?,
    val firsts: List<Milestone>, val nightAvg: Int?,
    /** Ay boyunca günlük ortalama toplam uyku (dk); kayıtlı uyku olan günlere göre. */
    val dayAvg: Int? = null,
    val prevDate: LocalDate? = null,
)

internal fun monthlyStats(birth: LocalDate, today: LocalDate, growth: List<Growth>, all: List<Milestone>, sleeps: List<Event>): MonthlyStats? {
    var months = (today.year - birth.year) * 12 + (today.monthNumber - birth.monthNumber) - if (today.dayOfMonth < birth.dayOfMonth) 1 else 0
    if (months < 1) return null
    val date = birth.plus(DatePeriod(months = months))
    val prev = birth.plus(DatePeriod(months = months - 1))
    fun at(d: LocalDate, sel: (Growth) -> Double?) = growth.filter { sel(it) != null && it.date.take(10) <= d.toString() }.maxByOrNull { it.date }?.let(sel)
    fun pair(sel: (Growth) -> Double?): Pair<Double, Double>? {
        val now = at(date, sel) ?: return null
        val inMonth = growth.any { sel(it) != null && it.date.take(10) > prev.toString() && it.date.take(10) <= date.toString() }
        val before = at(prev, sel) ?: return null
        return if (inMonth) before to now else null
    }
    val firsts = all.filter { isFirst(it) && it.date > prev.toString() && it.date <= date.toString() }.sortedBy { it.date }
    val nights = sleeps.filter { e ->
        e.at.take(10) > prev.toString() && e.at.take(10) <= date.toString() &&
            runCatching { LocalDateTime.parse(e.at).hour }.getOrDefault(12).let { it >= 19 || it < 7 }
    }
    val days = nights.map { it.at.take(10) }.distinct().size
    val nightAvg = if (days == 0) null else nights.sumOf { parseMinutes(it.detail) } / days
    val monthSleeps = sleeps.filter { e -> e.at.take(10) > prev.toString() && e.at.take(10) <= date.toString() }
    val sleepDays = monthSleeps.map { it.at.take(10) }.distinct().size
    val dayAvg = if (sleepDays == 0) null else monthSleeps.sumOf { parseMinutes(it.detail) } / sleepDays
    return MonthlyStats(months, date, pair { it.weightKg }, pair { it.heightCm }, firsts, nightAvg, dayAvg, prev)
}

private data class StatCell(val label: String, val value: String, val sub: String)

private fun cells(s: MonthlyStats) = listOf(
    StatCell("ALDIĞI KILO", s.weight?.let { "${signed(it.second - it.first)} kg" } ?: "Ölçüm yok", s.weight?.let { "${f2(it.first)} → ${f2(it.second)}" } ?: ""),
    StatCell("BOY", s.height?.let { "${signed(it.second - it.first)} cm" } ?: "Ölçüm yok", s.height?.let { "${f1(it.first)} → ${f1(it.second)}" } ?: ""),
    StatCell("İLKLER", "${s.firsts.size}", s.firsts.joinToString(" · ") { it.title }.let { t -> t.replaceFirstChar { it } }.lowercaseAfterFirst()),
    StatCell("UYKU", s.nightAvg?.let { hm(it) } ?: "—", "gece ortalaması"),
)

private fun String.lowercaseAfterFirst(): String =
    split(" · ").mapIndexed { i, x -> if (i == 0) x else x.replaceFirstChar { it.lowercase() } }.joinToString(" · ")

@Composable
internal fun MonthlyCard(
    babyName: String, s: MonthlyStats, photo: String?, onPickPhoto: () -> Unit, onPreview: () -> Unit, onSave: () -> Unit, saved: Boolean,
) {
    val c = LocalBebekColors.current
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(LineIcons.Calendar, null, tint = c.action, modifier = Modifier.size(16.dp))
            Text("AY DÖNÜMÜ · ${s.date.dayOfMonth} ${MONTHS_UP[s.date.monthNumber - 1]}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .26.sp, color = c.action)
        }
        Text("$babyName ${s.months} aylık oldu", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
        Box(
            Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFDDD3D9), Color(0xFFD6CBD2), Color(0xFFCFC4CB))))
                .then(if (photo == null) Modifier.dashed(c.border).clickable(onClick = onPickPhoto) else Modifier.clickable(onClick = onPickPhoto)),
            contentAlignment = Alignment.Center,
        ) {
            if (photo != null) AsyncImage(com.berkeozkul.babylog.photo.photoUri(photo!!), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(LineIcons.Image, null, tint = Color(0xFF5D655F), modifier = Modifier.size(20.dp))
                Text("Bu ayın fotoğrafını ekleyin", fontSize = 15.sp, color = Color(0xFF5D655F))
            }
        }
        val cs = cells(s)
        Column(
            Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.border).border(1.dp, c.border, RoundedCornerShape(10.dp)),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            cs.chunked(2).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    row.forEach { cell ->
                        Column(Modifier.weight(1f).fillMaxHeight().background(c.surface).padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(cell.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted)
                            Text(cell.value, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = if (cell.value == "Ölçüm yok") c.textMuted else c.textStrong)
                            if (cell.sub.isNotEmpty()) Text(cell.sub, fontSize = 12.sp, color = c.textMuted, maxLines = 1)
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryAction("Önizle ve paylaş", modifier = Modifier.weight(1f), top = 0.dp, onClick = onPreview)
            SecondaryAction(if (saved) "Kaydedildi" else "Kaydet", onClick = onSave)
        }
    }
}

private fun Modifier.dashed(color: Color) = drawBehind {
    drawRoundRect(color, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))), cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()))
}

private data class StoryTheme(val name: String, val bg: Color, val fg: Color)
private val STORY_THEMES = listOf(
    StoryTheme("Yeşil", Color(0xFF3A594A), Color(0xFFF3EEE5)),
    StoryTheme("Krem", Color(0xFFF3EEE5), Color(0xFF202522)),
    StoryTheme("Gece", Color(0xFF0B0F10), Color(0xFFE7ECE8)),
)

/** Ayın fotoğrafları: önce favoriler, sonra en yeniler; en fazla 3. */
internal fun monthPhotos(s: MonthlyStats, all: List<Milestone>, favs: Set<Long>, cover: String?): List<String> {
    val from = (s.prevDate ?: s.date).toString(); val to = s.date.toString()
    val inMonth = all.filter { it.photoPath != null && it.date > from && it.date <= to }
        .sortedWith(compareByDescending<Milestone> { it.id in favs }.thenByDescending { it.date })
        .mapNotNull { it.photoPath }
    return (listOfNotNull(cover) + inMonth).distinct().take(3)
}

/**
 * Aylık anı kartı: 4:5, PNG olarak tam 1080×1350 piksel çıkar.
 * İçerik ayrı bir yoğunlukta (270dp = 1080px) çizilir, ekranda ölçeklenip gösterilir.
 */
@Composable
internal fun StoryPreviewPage(babyName: String, s: MonthlyStats, photo: String?, backupIo: BackupIo, onBack: () -> Unit, modifier: Modifier = Modifier, photos: List<String> = listOfNotNull(photo)) {
    val scope = rememberCoroutineScope()
    var theme by remember { mutableStateOf(STORY_THEMES[0]) }
    var hideHealth by remember { mutableStateOf(false) }
    val layer = rememberGraphicsLayer()
    DetailPage("Aylık anı kartı", onBack, modifier, subtitle = "4:5 · 1080×1350 PNG", bottom = {
        PrimaryAction("Paylaş") {
            scope.launch { backupIo.shareImage("${babyName}_${s.months}_ay.png", layer.toImageBitmap()) }
        }
    }) {
        Box(Modifier.fillMaxWidth().padding(top = 20.dp), contentAlignment = Alignment.TopCenter) {
            val shownW = 280.dp; val shownH = 350.dp
            Box(
                Modifier.size(shownW, shownH).shadow(12.dp, RoundedCornerShape(16.dp))
                    .androidx_layout_card(shownW, shownH)
                    .drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) },
            ) {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(4f, 1f)) {
                    MonthlyShareCard(babyName, s, photos, theme, hideHealth)
                }
            }
        }
        Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp)) {
            ChoiceRow(STORY_THEMES.map { it.name }, theme.name, height = 44) { n -> theme = STORY_THEMES.first { it.name == n } }
        }
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(LocalBebekColors.current.surface)
                .border(1.dp, LocalBebekColors.current.border, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Kilo ve sağlık bilgisini gizle", fontSize = 15.sp, color = LocalBebekColors.current.textStrong)
                Text("Paylaşılan görselde kilo değişimi görünmez", fontSize = 12.sp, color = LocalBebekColors.current.textMuted)
            }
            DesignSwitch(hideHealth) { hideHealth = it }
        }
    }
}

/** Kartın içeriğini 1080×1350 px'te ölçüp ekrandaki boyuta küçülterek yerleştirir. */
private fun Modifier.androidx_layout_card(w: androidx.compose.ui.unit.Dp, h: androidx.compose.ui.unit.Dp): Modifier = this.layout { m, _ ->
    val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(1080, 1350))
    val ww = w.roundToPx(); val hh = h.roundToPx()
    layout(ww, hh) {
        p.placeWithLayer(0, 0) {
            scaleX = ww / 1080f; scaleY = hh / 1350f
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
        }
    }
}

/** 270×337.5 "dp" (yoğunluk 4 → 1080×1350 px). */
@Composable
private fun MonthlyShareCard(babyName: String, s: MonthlyStats, photos: List<String>, theme: StoryTheme, hideHealth: Boolean) {
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(theme.bg)) {
        Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (photos.isEmpty()) Box(Modifier.fillMaxSize().background(Color(0xFFD6CBD2)), contentAlignment = Alignment.Center) {
                Icon(LineIcons.Image, null, tint = Color(0xFF5D655F), modifier = Modifier.size(28.dp))
            } else photos.forEachIndexed { i, ph ->
                Box(Modifier.weight(if (i == 0 && photos.size == 3) 1.4f else 1f).fillMaxHeight().background(Color(0xFFD6CBD2))) {
                    AsyncImage(com.berkeozkul.babylog.photo.photoUri(ph), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("${s.date.dayOfMonth} ${MONTHS_UP[s.date.monthNumber - 1]} ${s.date.year}", fontSize = 9.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold, color = theme.fg.copy(alpha = .8f))
            Text("$babyName ${s.months} aylık oldu", fontSize = 20.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold, color = theme.fg, modifier = Modifier.padding(top = 2.dp))
            val stats = listOfNotNull(
                if (hideHealth) null else ("KİLO" to (s.weight?.let { "${signed(it.second - it.first)} kg" } ?: "—")),
                "GÜNLÜK UYKU" to (s.dayAvg?.let { hm(it) } ?: "—"),
                "İLKLER" to "${s.firsts.size}",
            )
            Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                stats.forEach { (l, v) ->
                    Column(Modifier.weight(1f)) {
                        Text(l, fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = theme.fg.copy(alpha = .75f))
                        Text(v, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = theme.fg)
                    }
                }
            }
            if (s.firsts.isNotEmpty()) {
                Text("BU AYIN İLKLERİ", fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = theme.fg.copy(alpha = .75f), modifier = Modifier.padding(top = 10.dp))
                s.firsts.take(4).forEach { f -> Text("• ${f.title}", fontSize = 11.sp, color = theme.fg, maxLines = 1) }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.padding(start = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(LineIcons.Baby, null, tint = theme.fg.copy(alpha = .85f), modifier = Modifier.size(12.dp))
            Text("BabyLog", fontSize = 9.sp, color = theme.fg.copy(alpha = .85f))
        }
    }
}

// --------------------------------------------------------------------------- İlkler

internal val FIRST_PRESETS = listOf("İlk gülüş", "İlk diş", "İlk kelime", "İlk adım")
private val MONTHS_LONG_UP = MONTHS_UP

@Composable
internal fun FirstsPage(babyName: String, all: List<Milestone>, onBack: () -> Unit, onAdd: (String?) -> Unit, onOpen: (Milestone) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val firsts = all.filter(::isFirst).sortedByDescending { it.date }
    if (firsts.isEmpty()) {
        DetailPage("İlkler", onBack, modifier, subtitle = babyName) {
            EmptyLayout(EmptySection.MEMORIES, "İlk anlar burada birikecek", "İlk gülüş, ilk diş, ilk adım… Tarihini ve isterseniz bir fotoğrafını ekleyin.",
                "İlk ekle", Modifier.padding(top = 60.dp)) { onAdd(null) }
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            FlowRow(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                FIRST_PRESETS.forEach { p ->
                    Text(p, fontSize = 14.sp, color = c.textStrong, modifier = Modifier.clip(RoundedCornerShape(14.dp)).border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable { onAdd(p) }.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
        }
        return
    }
    DetailPage("İlkler", onBack, modifier, subtitle = "$babyName · ${firsts.size} ilk", action = "Ekle", onAction = { onAdd(null) }) {
        firsts.groupBy { it.date.take(7) }.forEach { (ym, items) ->
            val y = ym.take(4); val m = ym.drop(5).toIntOrNull() ?: 1
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${MONTHS_LONG_UP[m - 1]} $y", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .5.sp, color = c.textMuted)
                Box(Modifier.weight(1f).height(1.dp).background(c.border))
            }
            items.forEach { f ->
                Row(Modifier.padding(horizontal = 20.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.width(14.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (f.title.contains("adım", ignoreCase = true)) Box(Modifier.padding(top = 8.dp).requiredSize(28.dp)) { NiniMascot(NiniState.WALK, 28.dp) }
                        else Box(Modifier.padding(top = 18.dp).size(12.dp).clip(RoundedCornerShape(6.dp)).background(c.action))
                        Box(Modifier.weight(1f).width(2.dp).background(c.border))
                    }
                    // İlk açılışta kart arkadan öne döner (rotationY 180→0, 600 ms) ve tek halka yayar.
                    val reduceFlip = com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current
                    val flip = remember(f.id) { androidx.compose.animation.core.Animatable(if (reduceFlip) 0f else 180f) }
                    LaunchedEffect(f.id) { if (flip.value != 0f) flip.animateTo(0f, androidx.compose.animation.core.tween(com.berkeozkul.babylog.ui.motion.Alive.FLIP_MS, easing = com.berkeozkul.babylog.ui.motion.Motion.Emphasized)) }
                    Column(
                        Modifier.weight(1f).padding(vertical = 6.dp)
                            .graphicsLayer { rotationY = flip.value; cameraDistance = 12f * density; alpha = if (flip.value > 90f) 0f else 1f }
                            .then(com.berkeozkul.babylog.ui.motion.celebrateModifier(f.id, c.action))
                            .clip(RoundedCornerShape(14.dp)).background(c.surface)
                            .border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable { onOpen(f) }.padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(f.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                            runCatching { LocalDate.parse(f.date) }.getOrNull()?.let { Text(trShortDate(it), fontSize = 13.sp, color = c.textMuted) }
                        }
                        plainNote(f)?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp)) }
                        f.photoPath?.let {
                            AsyncImage(com.berkeozkul.babylog.photo.photoUri(it), f.title, contentScale = ContentScale.Crop,
                                modifier = Modifier.padding(top = 10.dp).fillMaxWidth().height(140.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFD9CFC0)))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
internal fun AddFirstSheet(picker: PhotoPicker, preset: String?, onDismiss: () -> Unit, onSave: (title: String, date: LocalDate, note: String, photo: String?, tooth: Boolean) -> Unit) {
    val c = LocalBebekColors.current
    var kind by remember { mutableStateOf(preset ?: "İlk gülüş") }
    var custom by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(Repository.today()) }
    var note by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<String?>(null) }
    var tooth by remember { mutableStateOf(true) }
    var picking by remember { mutableStateOf(false) }
    DesignSheet("İlk ekle", onDismiss) {
        FieldLabel("Ne oldu?", top = 16)
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (FIRST_PRESETS + "Diğer").forEach { k -> ChoiceTile(k, kind == k, height = 44) { kind = k } }
        }
        if (kind == "Diğer") {
            Spacer(Modifier.height(8.dp))
            DesignInput(custom, { custom = it }, "Örn. İlk kahkaha", focused = true)
        }
        FieldLabel("Tarih", top = 16)
        TimeField("${trLongDate(date)} ${date.year}") { picking = true }
        FieldLabel("Fotoğraf (isteğe bağlı)", top = 16)
        Box(
            Modifier.padding(top = 6.dp).fillMaxWidth().height(if (photo == null) 96.dp else 160.dp).clip(RoundedCornerShape(10.dp))
                .dashed(c.border).clickable { picker.pick(PhotoSource.GALLERY) { if (it != null) photo = it } },
            contentAlignment = Alignment.Center,
        ) {
            if (photo != null) AsyncImage(com.berkeozkul.babylog.photo.photoUri(photo!!), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(LineIcons.Image, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
                Text("Fotoğraf seç", fontSize = 15.sp, color = c.textMuted)
            }
        }
        FieldLabel("Not", top = 16)
        DesignInput(note, { note = it }, "Not (isteğe bağlı)")
        if (kind == "İlk diş") {
            Row(Modifier.padding(top = 12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Diş takibine de işle", fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                DesignSwitch(tooth) { tooth = it }
            }
        }
        val title = if (kind == "Diğer") custom.trim() else kind
        PrimaryAction("Kaydet", enabled = title.isNotBlank()) {
            onSave(title, date, note.trim(), photo, kind == "İlk diş" && tooth)
        }
    }
    if (picking) PastDatePicker(date, { picking = false }) { date = it; picking = false }
}
