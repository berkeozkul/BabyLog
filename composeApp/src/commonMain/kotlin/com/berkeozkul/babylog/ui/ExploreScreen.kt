package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.model.GUIDES
import com.berkeozkul.babylog.model.GUIDE_CATEGORIES
import com.berkeozkul.babylog.model.Guide
import com.berkeozkul.babylog.model.guideAgeLabel
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.monthsUntil

private const val BOOKMARK = "M6.5 3.5 h11 v17 l-5.5 -4 -5.5 4z"

/** Yer imi: kayıtlıysa içi dolu. */
private fun bookmarkIcon(filled: Boolean): androidx.compose.ui.graphics.vector.ImageVector =
    if (!filled) BebekIcons.line(BOOKMARK) else androidx.compose.ui.graphics.vector.ImageVector.Builder("bookmark-filled", 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = androidx.compose.ui.graphics.vector.addPathNodes(BOOKMARK),
            fill = androidx.compose.ui.graphics.SolidColor(Color.Black), stroke = androidx.compose.ui.graphics.SolidColor(Color.Black),
            strokeLineWidth = 1.8f, strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
        ).build()
private const val READ_KEY = "guide_read"
private const val SAVED_KEY = "guide_saved"
private val SUGGESTED = listOf("ek gıda", "gaz sancısı", "uyku düzeni", "emzirme pozisyonu")
private val HEALTH_WORDS = listOf("ateş", "ates", "öksür", "kusma", "ishal", "döküntü", "hasta")

private fun catIcon(cat: String): ImageVector = when (cat) {
    "Gelişim" -> BtIcons.Filiz
    "Bakım" -> BtIcons.Bez
    "Uyku" -> BtIcons.Uyku
    "Beslenme" -> BtIcons.Emzirme
    "Sağlık" -> BtIcons.Ates
    "Anne" -> BtIcons.Kalp
    else -> BtIcons.Kesfet
}

private fun normalize(s: String) = s.lowercase().replace('ı', 'i').replace('ğ', 'g').replace('ü', 'u').replace('ş', 's').replace('ö', 'o').replace('ç', 'c')

private fun matches(g: Guide, q: String): Boolean {
    val text = normalize(g.searchText + " " + g.category)
    return normalize(q).split(' ').filter { it.isNotBlank() }.all { w -> text.contains(w) || (w.length > 4 && text.contains(w.dropLast(2))) }
}

private enum class ExploreView { HOME, CATEGORY, SAVED }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    repo: Repository, baby: Baby, backupIo: BackupIo, modifier: Modifier = Modifier,
    onBack: () -> Unit, onAskAssistant: () -> Unit = {},
) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()
    val age = birth?.monthsUntil(Repository.today()) ?: 0
    val week = (birth?.daysUntil(Repository.today()) ?: 0) / 7 + 1
    var query by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    var cat by remember { mutableStateOf<String?>(null) }
    var view by remember { mutableStateOf(ExploreView.HOME) }
    var open by remember { mutableStateOf<Guide?>(null) }
    var read by remember { mutableStateOf(setOf<String>()) }
    var saved by remember { mutableStateOf(listOf<String>()) }

    LaunchedEffect(Unit) {
        read = repo.getSetting(READ_KEY).orEmpty().split(',').filter { it.isNotBlank() }.toSet()
        saved = repo.getSetting(SAVED_KEY).orEmpty().split(',').filter { it.isNotBlank() }
    }
    fun toggleSave(g: Guide) {
        saved = if (g.id in saved) saved - g.id else listOf(g.id) + saved
        scope.launch { repo.setSetting(SAVED_KEY, saved.joinToString(",")) }
    }
    fun markRead(g: Guide) {
        read = read + g.id
        scope.launch { repo.setSetting(READ_KEY, read.joinToString(",")) }
    }

    open?.let { g ->
        GuideReader(g, g.id in saved, onBack = { open = null }, modifier = modifier,
            onSave = { toggleSave(g) },
            onShare = { backupIo.shareMessage(g.title + "\n\n" + g.short + "\n\n" + g.sections.joinToString("\n\n") { s -> s.heading + "\n" + (listOf(s.text) + s.bullets.map { "• $it" }).filter { it.isNotBlank() }.joinToString("\n") }) },
            onAsk = { scope.launch { addDoctorQuestion(repo, "“${g.title}” hakkında sormak istediğim:", g.category) } },
            onDone = { markRead(g); open = null })
        return
    }

    val fits = { g: Guide -> age in g.minAgeMonths..g.maxAgeMonths }
    val sorted = remember(age) { GUIDES.sortedWith(compareBy({ if (fits(it)) 0 else 1 }, { it.minAgeMonths })) }

    if (view == ExploreView.SAVED) {
        val list = saved.mapNotNull { id -> GUIDES.firstOrNull { it.id == id } }
        DetailPage("Kaydedilenler", { view = ExploreView.HOME }, modifier, subtitle = "Keşfet") {
            if (list.isEmpty()) {
                EmptyState(BOOKMARK, "Henüz kaydedilen rehber yok",
                    "Bir rehberi okurken üstteki kitap işaretine dokunun; çevrimdışıyken de buradan açabilirsiniz.", top = 120) {
                    PrimaryAction("Rehberlere göz at", modifier = Modifier.padding(horizontal = 32.dp), top = 20.dp) { view = ExploreView.HOME }
                }
            } else GuideRows(list, read, saved) { open = it }
        }
        return
    }

    if (view == ExploreView.CATEGORY) {
        DetailPage("Tüm rehberler", { view = ExploreView.HOME }, modifier, subtitle = "${baby.name} · $age ay") {
            Text("TÜM REHBERLER · ${sorted.size} REHBER", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, color = c.textMuted,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp))
            GuideRows(sorted, read, saved) { open = it }
            Spacer(Modifier.height(12.dp))
        }
        return
    }

    val home = query.isBlank() && cat == null
    DetailPage("Keşfet", onBack, modifier, subtitle = if (home) "${baby.name} · $age ay için öneriler" else "${baby.name} · $age ay",
        action = if (home) "Kaydedilenler" else null, onAction = { view = ExploreView.SAVED }) {
        // Arama kutusu
        val active = focused || query.isNotEmpty()
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp))
                .background(c.surface).border(if (active) 2.dp else 1.dp, if (active) c.action else c.border, RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Search, null, Modifier.size(20.dp), tint = c.textMuted)
            Spacer(Modifier.width(10.dp))
            BasicTextField(query, { query = it }, singleLine = true, cursorBrush = SolidColor(c.action),
                textStyle = TextStyle(fontSize = 16.sp, color = c.textStrong),
                modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
                decorationBox = { inner -> Box { if (query.isEmpty()) Text("Rehberlerde ara", fontSize = 16.sp, color = c.textMuted); inner() } })
            if (query.isNotEmpty()) {
                Box(Modifier.size(32.dp).clip(CircleShape).clickable { query = "" }, contentAlignment = Alignment.Center) {
                    Icon(LineIcons.Close, "Temizle", Modifier.size(18.dp), tint = c.textMuted)
                }
            }
        }

        val q = query.trim()
        if (q.isNotEmpty()) {
            val list = sorted.filter { matches(it, q) }
            if (list.isEmpty()) {
                EmptyState(LineIcons.Search, "Sonuç bulunamadı", "Başka bir kelimeyle deneyin ya da sorunuzu Nini’ye sorun.", top = 60)
                Row(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(10.dp)).clickable(onClick = onAskAssistant),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    NiniOwl(20.dp, animate = false) // arama satırı ikonu
                    Text("Nini’ye sor", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(start = 8.dp))
                }
                Text("ÖNERİLEN ARAMALAR", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp))
                FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SUGGESTED.forEach { s ->
                        Text(s, fontSize = 14.sp, color = c.textStrong, modifier = Modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, c.border, RoundedCornerShape(10.dp))
                            .clickable { query = s }.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                }
            } else {
                Text("“$q” için ${list.size} sonuç", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp))
                GuideRows(list, read, saved) { open = it }
                if (HEALTH_WORDS.any { normalize(q).contains(normalize(it)) }) {
                    InfoBox("Rehberler genel bilgi verir. Bebeğinizin ateşi varsa kaydını alın; 3 aydan küçük bebekte 38 °C ve üzeri ateşte doktorunuzu arayın.")
                }
            }
            Spacer(Modifier.height(12.dp))
            return@DetailPage
        }

        // Kategori çipleri
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Chip("Hepsi", selected = cat == null) { cat = null }
            GUIDE_CATEGORIES.forEach { k -> Chip(k, selected = cat == k, icon = catIcon(k)) { cat = if (cat == k) null else k } }
        }

        val selected = cat
        if (selected != null) {
            val list = sorted.filter { it.category == selected }
            Text("${selected.uppercase()} · ${list.size} REHBER", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, color = c.textMuted,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp))
            GuideRows(list, read, saved) { open = it }
            Spacer(Modifier.height(12.dp))
            return@DetailPage
        }

        // Haftanın rehberi
        val featured = sorted.firstOrNull { fits(it) && it.id !in read } ?: sorted.first()
        FeaturedCard(featured, week, featured.id in saved, onSave = { toggleSave(featured) }) { open = featured }

        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Yaşına uygun", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
            Text("Tümü", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { view = ExploreView.CATEGORY }.padding(horizontal = 12.dp, vertical = 10.dp))
        }
        val forAge = sorted.filter { fits(it) && it.id != featured.id }
        GuideRows(forAge.take(6), read, saved) { open = it }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Row(
        Modifier.height(40.dp).clip(RoundedCornerShape(20.dp))
            .background(if (selected) c.textStrong else c.surface)
            .then(if (selected) Modifier else Modifier.border(1.dp, c.border, RoundedCornerShape(20.dp)))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(16.dp), tint = if (selected) c.background else c.textStrong)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = if (selected) c.background else c.textStrong)
    }
}

@Composable
private fun FeaturedCard(g: Guide, week: Int, saved: Boolean, onSave: () -> Unit, onOpen: () -> Unit) {
    val c = LocalBebekColors.current
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable(onClick = onOpen),
    ) {
        Box(Modifier.fillMaxWidth().height(120.dp).background(c.actionContainer)) {
            Text("BU HAFTA · $week. HAFTA", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, color = c.action,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 12.dp).clip(RoundedCornerShape(6.dp)).background(c.surface).padding(horizontal = 8.dp, vertical = 3.dp))
            Icon(BtIcons.Filiz, null, Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 14.dp).size(56.dp), tint = c.action)
            Box(Modifier.align(Alignment.TopStart).padding(top = 1.dp, start = 3.dp).size(44.dp).clip(CircleShape).clickable(onClick = onSave), contentAlignment = Alignment.Center) {
                Icon(bookmarkIcon(saved), if (saved) "Kaydedildi" else "Kaydet", Modifier.size(22.dp), tint = c.action)
            }
        }
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
            Text(g.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, lineHeight = 23.sp)
            Text(g.short, fontSize = 14.sp, color = c.textMuted, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${g.minutes} dk okuma · ${g.category}", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.weight(1f))
                Text("Oku", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.action)
            }
        }
    }
}

@Composable
private fun GuideRows(list: List<Guide>, read: Set<String>, saved: List<String>, onOpen: (Guide) -> Unit) {
    val c = LocalBebekColors.current
    if (list.isNotEmpty()) RowDivider()
    list.forEach { g ->
        Row(Modifier.fillMaxWidth().clickable { onOpen(g) }.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
                Icon(catIcon(g.category), null, Modifier.size(22.dp), tint = c.textStrong)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
                Text(g.title, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, color = c.textStrong)
                Text("${g.category} · ${g.minutes} dk okuma", fontSize = 13.sp, color = c.textMuted)
            }
            when {
                g.id in read -> Text("Okundu", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.success, modifier = Modifier.padding(end = 6.dp))
                g.id in saved -> Icon(bookmarkIcon(true), "Kaydedildi", Modifier.padding(end = 6.dp).size(18.dp), tint = c.action)
            }
            Icon(LineIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.textMuted)
        }
        RowDivider()
    }
}

@Composable
private fun InfoBox(text: String) {
    val c = LocalBebekColors.current
    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 32.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle).padding(12.dp)) {
        Icon(LineIcons.Warning, null, Modifier.padding(top = 1.dp).size(18.dp), tint = c.warning)
        Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = c.textStrong, modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
private fun EmptyState(icon: Any, title: String, body: String, top: Int = 48, extra: @Composable ColumnScope.() -> Unit = {}) {
    val c = LocalBebekColors.current
    Column(Modifier.fillMaxWidth().padding(top = top.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape), contentAlignment = Alignment.Center) {
            Icon(if (icon is ImageVector) icon else BebekIcons.line(icon as String), null, Modifier.size(28.dp), tint = c.textMuted)
        }
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp, start = 32.dp, end = 32.dp))
        Text(body, fontSize = 16.sp, lineHeight = 24.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 8.dp))
        Column(Modifier.fillMaxWidth(), content = extra)
    }
}

@Composable
private fun GuideReader(
    g: Guide, saved: Boolean, onBack: () -> Unit, modifier: Modifier,
    onSave: () -> Unit, onShare: () -> Unit, onAsk: () -> Unit, onDone: () -> Unit,
) {
    val c = LocalBebekColors.current
    val scroll = rememberScrollState()
    val progress by remember { derivedStateOf { if (scroll.maxValue <= 0) 1f else scroll.value.toFloat() / scroll.maxValue } }
    var asked by remember(g.id) { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(c.background)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(LineIcons.ChevronLeft, "Geri", onBack)
            Spacer(Modifier.weight(1f))
            NiniMascot(if (progress >= 0.99f) NiniState.IDLE else NiniState.READING, 32.dp, progress = progress)
            IconBtn(bookmarkIcon(saved), if (saved) "Kaydedildi" else "Kaydet", onSave, if (saved) c.action else c.textStrong)
            IconBtn(BtIcons.Paylas, "Paylaş", onShare)
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(c.surfaceSubtle)) {
            Box(Modifier.fillMaxWidth(progress).height(3.dp).background(c.action))
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 20.dp)) {
            Text("${g.category.uppercase()} · ${guideAgeLabel(g)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, color = c.action, modifier = Modifier.padding(top = 16.dp))
            Text(g.title, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 6.dp))
            Text("${g.minutes} dk okuma · Genel bilgilendirme", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append("Kısaca: "); pop(); append(g.short)
                },
                fontSize = 15.sp, lineHeight = 22.5.sp, color = c.textStrong,
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle).padding(horizontal = 14.dp, vertical = 12.dp),
            )
            g.sections.forEach { s ->
                Text(s.heading, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 20.dp, bottom = 6.dp))
                if (s.text.isNotBlank()) Text(s.text, fontSize = 16.sp, lineHeight = 25.sp, color = c.textStrong)
                s.bullets.forEach { b ->
                    Row(Modifier.padding(vertical = 6.dp)) {
                        Icon(LineIcons.Check, null, Modifier.padding(top = 3.dp).size(18.dp), tint = c.action)
                        Text(b, fontSize = 16.sp, lineHeight = 23.sp, color = c.textStrong, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
            g.warn?.let { w ->
                Column(Modifier.padding(top = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.5.dp, c.warning, RoundedCornerShape(14.dp)).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(LineIcons.Warning, null, Modifier.size(18.dp), tint = c.warning)
                        Text("Doktorunuzu arayın", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.warning, modifier = Modifier.padding(start = 8.dp))
                    }
                    Text(w, fontSize = 15.sp, lineHeight = 22.5.sp, color = c.textStrong, modifier = Modifier.padding(top = 6.dp))
                }
            }
            Text("Genel bilgilendirme amaçlıdır; tıbbi tavsiye yerine geçmez.", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(vertical = 24.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        Row(Modifier.fillMaxWidth().background(c.background).padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.height(48.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(10.dp))
                    .clickable { if (!asked) { asked = true; onAsk() } }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (asked) LineIcons.Check else BtIcons.Doktor, null, Modifier.size(18.dp), tint = c.textStrong)
                Text(if (asked) "Eklendi" else "Doktora sor", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(start = 8.dp))
            }
            Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp)).background(c.action).clickable(onClick = onDone), contentAlignment = Alignment.Center) {
                Text("Okudum", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.actionContent)
            }
        }
    }
}

@Composable
private fun IconBtn(icon: ImageVector, desc: String, onClick: () -> Unit, tint: Color = LocalBebekColors.current.textStrong) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, Modifier.size(22.dp), tint = tint)
    }
}
