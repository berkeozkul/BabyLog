package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.model.DEV_ITEMS
import com.berkeozkul.babylog.model.DevGame
import com.berkeozkul.babylog.model.DevItem
import com.berkeozkul.babylog.model.GROWTH_PHASES
import com.berkeozkul.babylog.model.ageInDays
import com.berkeozkul.babylog.model.devStageForWeek
import com.berkeozkul.babylog.photo.PhotoPicker
import com.berkeozkul.babylog.photo.PhotoSource
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus

private fun devCat(key: String) = when (key) {
    "d4", "d6", "d7", "d8", "d9", "d11", "d12", "d15", "d17", "d18" -> "Hareket"
    "d5", "d13", "d16", "d19" -> "Dil"
    "d1", "d3", "d10", "d14" -> "Sosyal"
    else -> "Zihin"
}

private fun shortDay(d: LocalDate) = "${d.dayOfMonth} ${MONTHS[d.monthNumber - 1].take(3)}"
private fun rangeText(a: LocalDate, b: LocalDate) =
    if (a.monthNumber == b.monthNumber) "${a.dayOfMonth}–${b.dayOfMonth} ${MONTHS[b.monthNumber - 1]}" else "${shortDay(a)} – ${shortDay(b)}"

/** Oyunun yaklaşık süresi: tarifte dakika geçiyorsa o, yoksa alana göre kısa bir varsayılan. */
private fun gameMinutes(g: DevGame): String {
    Regex("""(\d+)\s*(?:[–-]\s*(\d+))?\s*(?:dakika|dk)""").find(g.how)?.let { m ->
        return "${m.groupValues[2].ifEmpty { m.groupValues[1] }} dk"
    }
    return when (g.domain) { "Hareket" -> "3 dk"; "Duyular" -> "1 dk"; else -> "2 dk" }
}

@Composable
internal fun DevelopmentScreen(repo: Repository, baby: Baby, onBack: () -> Unit, modifier: Modifier, picker: PhotoPicker?) {
    val c = LocalBebekColors.current
    var mode by rememberSaveable { mutableStateOf(0) }
    DetailPage("Gelişim", onBack, modifier, divider = false) {
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(4.dp)) {
            listOf("Bu hafta", "Adımlar").forEachIndexed { i, t ->
                val sel = i == mode
                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(9.dp)).background(if (sel) c.surface else androidx.compose.ui.graphics.Color.Transparent).clickable { mode = i },
                    contentAlignment = Alignment.Center) {
                    Text(t, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (sel) c.textStrong else c.textMuted)
                }
            }
        }
        if (mode == 0) DevThisWeek(repo, baby) else DevSteps(repo, baby, picker)
        Spacer(Modifier.height(16.dp))
    }
}

// ----------------------------------------------------------------------------- Bu hafta

@Composable
private fun DevThisWeek(repo: Repository, baby: Baby) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull() ?: today
    val currentWeek = (ageInDays(birth, today) / 7 + 1).coerceIn(1, 53)
    var week by remember(currentWeek) { mutableStateOf(currentWeek) }
    var doctorOpen by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf(false) }
    val stage = devStageForWeek(week)
    val wStart = birth.plus(DatePeriod(days = (week - 1) * 7))
    val wEnd = wStart.plus(DatePeriod(days = 6))

    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        NavBtn(true, week > 1) { week-- }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$week. hafta", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(rangeText(wStart, wEnd) + if (week == currentWeek) " · bu hafta" else "", fontSize = 13.sp, color = c.textMuted)
        }
        NavBtn(false, week < 53) { week++ }
    }
    if (week != currentWeek) Text("Bu haftaya dön", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.primary, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clickable { week = currentWeek }.padding(vertical = 6.dp))

    // Atak — yalnızca atak dönemindeyse, tek satır
    val firstDay = (week - 1) * 7
    GROWTH_PHASES.firstOrNull { p -> p.startDay <= firstDay + 6 && p.endDay >= firstDay }?.let { p ->
        val a = birth.plus(DatePeriod(days = p.startDay)); val b = birth.plus(DatePeriod(days = p.endDay))
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.warningContainer).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(LineIcons.Wave, null, tint = c.warning, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                Text("Atak dönemi · ${rangeText(a, b)}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(p.body, fontSize = 13.sp, color = c.textMuted, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }

    SectionHead("Bu hafta neler oluyor?", null)
    val rows = listOf("Zihinsel" to "Zihin", "Sosyal" to "Sosyal", "Hareket" to "Hareket").mapNotNull { (d, label) ->
        stage.notes.firstOrNull { it.domain == d }?.let { Triple(d, label, it.text) }
    }
    ListCard {
        rows.forEachIndexed { i, (d, label, text) ->
            Row(Modifier.fillMaxWidth().topLine(i > 0).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(when (d) { "Zihinsel" -> LineIcons.Bulb; "Sosyal" -> LineIcons.Smile; else -> LineIcons.Move }, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(19.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted)
                }
            }
        }
    }

    val games = stage.games.take(3)
    SectionHead("Bu hafta deneyin", "${games.size} oyun")
    ListCard {
        games.forEachIndexed { i, g ->
            Row(Modifier.fillMaxWidth().topLine(i > 0).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(g.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(g.how, fontSize = 13.sp, lineHeight = 18.sp, color = c.textMuted)
                }
                Text(gameMinutes(g), fontSize = 12.sp, color = c.textMuted, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(c.surfaceSubtle).padding(horizontal = 8.dp, vertical = 3.dp))
            }
        }
    }

    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))) {
        Row(Modifier.fillMaxWidth().clickable { doctorOpen = !doctorOpen }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(LineIcons.Health, null, tint = c.warning, modifier = Modifier.size(20.dp))
            Text("Ne zaman doktora danışmalı?", fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
            Icon(LineIcons.ChevronDown, null, tint = c.textMuted, modifier = Modifier.size(18.dp).rotate(if (doctorOpen) 180f else 0f))
        }
        if (doctorOpen) Column(Modifier.padding(start = 44.dp, end = 14.dp, bottom = 12.dp)) {
            Text(stage.watch, fontSize = 14.sp, lineHeight = 20.sp, color = c.textStrong)
            Text(if (asked) "✓ Doktor listesine eklendi" else "+ Doktora sor", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.primary,
                modifier = Modifier.padding(top = 8.dp).clickable(enabled = !asked) {
                    asked = true
                    scope.launch { addDoctorQuestion(repo, "$week. hafta gelişimi: ${stage.headline} — kontrol etmemiz gereken bir şey var mı?", "Gelişim") }
                })
        }
    }
}

// ----------------------------------------------------------------------------- Adımlar

private data class StepGroup(val key: String, val title: String, val items: List<DevItem>)

@Composable
private fun DevSteps(repo: Repository, baby: Baby, picker: PhotoPicker?) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val done by repo.devDone().collectAsState(initial = emptyList())
    val doneMap = done.associate { it.itemKey to it.date }
    val today = Repository.today()
    val age = runCatching { LocalDate.parse(baby.birthDate).monthsUntil(today) }.getOrNull()?.coerceAtLeast(0) ?: 0
    var cat by rememberSaveable { mutableStateOf("Hepsi") }
    var open by remember { mutableStateOf(setOf("now")) }
    var sheet by remember { mutableStateOf<DevItem?>(null) }

    Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Hepsi", "Hareket", "Dil", "Sosyal", "Zihin").forEach { k ->
            val sel = k == cat
            Box(Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (sel) cs.primaryContainer else c.surface)
                .border(1.dp, if (sel) cs.primary else c.border, RoundedCornerShape(18.dp)).clickable { cat = k }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text(k, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (sel) cs.onPrimaryContainer else c.textStrong)
            }
        }
    }
    val items = DEV_ITEMS.filter { cat == "Hepsi" || devCat(it.key) == cat }
    fun span(l: List<DevItem>) = if (l.isEmpty()) "" else "${l.minOf { it.monthFrom }}–${l.maxOf { it.monthTo }} ay"
    val nowL = items.filter { it.monthFrom <= age }
    val soonL = items.filter { it.monthFrom in (age + 1)..(age + 3) }
    val laterL = items.filter { it.monthFrom > age + 3 }
    val curWindow = nowL.filter { it.monthTo >= age }.ifEmpty { nowL }
    val groups = listOfNotNull(
        StepGroup("now", "Şimdi · ${span(curWindow)}", nowL).takeIf { nowL.isNotEmpty() },
        StepGroup("soon", "Yakında · ${span(soonL)}", soonL).takeIf { soonL.isNotEmpty() },
        StepGroup("later", "İleride · ${span(laterL)}", laterL).takeIf { laterL.isNotEmpty() },
    )
    groups.forEach { g ->
        val isOpen = g.key in open
        val isNow = g.key == "now"
        val doneN = g.items.count { it.key in doneMap }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(if (isNow) 1.5.dp else 1.dp, if (isNow) cs.primary else c.border, RoundedCornerShape(14.dp))) {
            Row(Modifier.fillMaxWidth().clickable { open = if (isOpen) open - g.key else open + g.key }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(28.dp).clip(CircleShape).border(if (isNow) 2.5.dp else 2.dp, if (isNow) cs.primary else c.border, CircleShape))
                Column(Modifier.weight(1f)) {
                    Text(g.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    val summary = if (isOpen) "" else " · " + g.items.take(2).joinToString(", ") { it.text.replaceFirstChar { ch -> ch.lowercase() } } + if (g.items.size > 2) "…" else ""
                    Text("$doneN / ${g.items.size} yaptı$summary", fontSize = 13.sp, color = c.textMuted, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                Icon(LineIcons.ChevronDown, null, tint = c.textMuted, modifier = Modifier.size(18.dp).rotate(if (isOpen) 180f else 0f))
            }
            if (isOpen) Column(Modifier.topLine(true)) {
                g.items.forEachIndexed { i, item ->
                    val d = doneMap[item.key]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    val isDone = item.key in doneMap
                    Row(Modifier.fillMaxWidth().topLine(i > 0).clickable { sheet = item }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(if (isDone) cs.primary else c.surface)
                            .then(if (isDone) Modifier else Modifier.border(2.dp, c.border, RoundedCornerShape(8.dp))), contentAlignment = Alignment.Center) {
                            if (isDone) Icon(LineIcons.Check, null, tint = cs.onPrimary, modifier = Modifier.size(16.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(item.text, fontSize = 15.sp, fontWeight = if (isDone) FontWeight.Medium else FontWeight.SemiBold, color = c.textStrong)
                            Text(if (isDone) "Yaptı" + (d?.let { " · ${shortDay(it)}" } ?: "") else "Genelde ${item.monthFrom}–${item.monthTo} ay", fontSize = 13.sp, color = c.textMuted)
                        }
                    }
                }
            }
        }
    }
    Text("Her bebek kendi hızında gelişir. Aralıklar yol gösterir, sınav değildir.", fontSize = 12.sp, lineHeight = 17.sp, color = c.textMuted,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp))

    sheet?.let { item -> StepSheet(repo, item, doneMap[item.key], picker) { sheet = null } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepSheet(repo: Repository, item: DevItem, doneDate: String?, picker: PhotoPicker?, onClose: () -> Unit) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    val yesterday = today.minus(1, DateTimeUnit.DAY)
    var date by remember { mutableStateOf(doneDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today) }
    var pick by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<String?>(null) }
    DesignSheet(item.text, onDismiss = onClose) {
        Text("Ne zaman fark ettiniz?", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetChip("Bugün", date == today) { date = today }
            SheetChip("Dün", date == yesterday) { date = yesterday }
            SheetChip(if (date != today && date != yesterday) shortDay(date) else "Tarih seç", date != today && date != yesterday) { pick = true }
        }
        Row(Modifier.padding(top = 16.dp)) {
            Text("Not ya da fotoğraf", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(" · isteğe bağlı", fontSize = 14.sp, color = c.textMuted)
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(12.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(10.dp)) {
                if (note.isEmpty()) Text("Örn. babasına bakınca güldü", fontSize = 14.sp, color = c.textMuted)
                BasicTextField(note, { note = it }, textStyle = TextStyle(fontSize = 14.sp, color = c.textStrong), modifier = Modifier.fillMaxWidth(),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(cs.primary))
            }
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(if (photo != null) cs.primaryContainer else c.surface)
                .drawBehind { if (photo == null) drawRoundRect(c.border, cornerRadius = CornerRadius(12.dp.toPx()), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))) }
                .clickable(enabled = picker != null) { picker?.pick(PhotoSource.GALLERY) { if (it != null) photo = it } },
                contentAlignment = Alignment.Center) {
                Icon(if (photo != null) LineIcons.Check else LineIcons.Image, if (photo != null) "Fotoğraf eklendi" else "Fotoğraf ekle", tint = cs.primary, modifier = Modifier.size(22.dp))
            }
        }
        Text("“İlkler” zaman çizelgesine de eklenir.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp))
        PrimaryAction("Kaydet") {
            scope.launch {
                repo.setDevDate(item.key, date.toString())
                repo.addMilestone(item.text, date.toString(), note.trim().ifBlank { null }, photo)
            }
            onClose()
        }
        if (doneDate != null) Text("İşareti kaldır", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(10.dp)).clickable { scope.launch { repo.setDev(item.key, false) }; onClose() }.padding(12.dp))
    }
    if (pick) PastDatePicker(date, onDismiss = { pick = false }) { date = it; pick = false }
}

// ----------------------------------------------------------------------------- küçük parçalar

@Composable
private fun NavBtn(back: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(if (back) LineIcons.ChevronLeft else LineIcons.ChevronRight, null, tint = if (enabled) c.textStrong else c.border, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SectionHead(title: String, meta: String?) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
        if (meta != null) Text(meta, fontSize = 13.sp, color = c.textMuted)
    }
}

@Composable
private fun ListCard(content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))) { content() }
}

@Composable
private fun Modifier.topLine(show: Boolean): Modifier {
    if (!show) return this
    val col = LocalBebekColors.current.border
    return this.drawBehind { drawLine(col, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1.dp.toPx()) }
}
