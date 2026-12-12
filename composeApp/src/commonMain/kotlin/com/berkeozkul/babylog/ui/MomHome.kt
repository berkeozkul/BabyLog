package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.db.Event
import kotlinx.datetime.LocalDate

// ---------------------------------------------------------------------------
// Anne · yeniden tasarım parçaları
// ---------------------------------------------------------------------------

/** Ruh hali ölçeği. [stored] eski kayıtlarla uyumlu kalır. */
internal data class MoodLevel(val label: String, val stored: String, val level: Int)

internal val MOOD_LEVELS = listOf(
    MoodLevel("Çok zor", "😢", 1),
    MoodLevel("Yorgun", "😔", 2),
    MoodLevel("İdare eder", "😐", 3),
    MoodLevel("İyi", "🙂", 4),
    MoodLevel("Çok iyi", "😄", 5),
)

internal fun moodOf(e: Event?): MoodLevel? = e?.detail?.let { d -> MOOD_LEVELS.firstOrNull { d.startsWith(it.stored) } }
internal fun moodTags(e: Event?): List<String> = e?.detail?.split(" · ")?.drop(1).orEmpty()

@Composable
internal fun MomCard(modifier: Modifier = Modifier, border: Color? = null, borderWidth: Float = 1f, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalBebekColors.current
    Column(
        modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(borderWidth.dp, border ?: c.border, RoundedCornerShape(14.dp)).padding(16.dp),
        content = content,
    )
}

@Composable
private fun CardHead(icon: ImageVector?, title: String, meta: String?) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = c.textStrong, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
        if (meta != null) Text(meta, fontSize = 13.sp, color = c.textMuted)
    }
}

@Composable
private fun MoodBars(level: Int, on: Color, off: Color) {
    Row(Modifier.height(18.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        (1..5).forEach { i ->
            Box(Modifier.width(4.dp).height((1 + 3 * i).dp).clip(RoundedCornerShape(2.dp)).background(if (i <= level) on else off))
        }
    }
}

@Composable
internal fun MomMoodCard(today: Event?, onSelect: (MoodLevel) -> Unit, onTag: (String) -> Unit, onNote: () -> Unit) {
    val c = LocalBebekColors.current
    val onCont = MaterialTheme.colorScheme.onPrimaryContainer
    val current = moodOf(today)
    MomCard {
        if (current == null) {
            Text("Bugün nasılsınız?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text("Tek dokunuş yeter. Bu bilgi yalnızca sizde kalır.", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
        } else {
            CardHead(LineIcons.Check, "Bugün: ${current.label}", today?.at?.drop(11)?.take(5))
        }
        Row(Modifier.padding(top = if (current == null) 14.dp else 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MOOD_LEVELS.forEach { m ->
                val sel = m == current
                Column(
                    Modifier.weight(1f).heightIn(min = 76.dp).clip(RoundedCornerShape(12.dp)).background(if (sel) c.actionContainer else c.surface)
                        .border(if (sel) 2.dp else 1.dp, if (sel) c.action else c.border, RoundedCornerShape(12.dp)).clickable { onSelect(m) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                ) {
                    MoodBars(m.level, if (sel) c.action else c.textStrong, c.border)
                    Text(m.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (sel) onCont else c.textStrong, maxLines = 1)
                }
            }
        }
        if (current != null) {
            val tags = moodTags(today)
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Uykusuz", "Ağrı var").forEach { t ->
                    val on = t in tags
                    Text(
                        t, fontSize = 13.sp, color = if (on) onCont else c.textStrong,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) c.actionContainer else Color.Transparent)
                            .border(1.dp, if (on) c.action else c.border, RoundedCornerShape(14.dp)).clickable { onTag(t) }.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                val note = tags.firstOrNull { it != "Uykusuz" && it != "Ağrı var" }
                Text(
                    if (note != null) "Not ✓" else "+ Not", fontSize = 13.sp, color = c.textStrong,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable(onClick = onNote).padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
internal fun MomWeekCard(days: List<Pair<LocalDate, MoodLevel?>>) {
    val c = LocalBebekColors.current
    val wd = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
    MomCard {
        CardHead(LineIcons.Calendar, "Son 7 gün", "ruh hali")
        Row(Modifier.padding(top = 14.dp).fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            days.forEachIndexed { i, (d, m) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val h = m?.level?.let { 6 + it * 9 } ?: 4
                    Box(Modifier.fillMaxWidth().height(h.dp).clip(RoundedCornerShape(6.dp)).background(if (m == null) c.surfaceSubtle else if (i == days.lastIndex) c.action else c.actionContainer))
                    Text(wd[d.dayOfWeek.ordinal], fontSize = 11.sp, color = c.textMuted)
                }
            }
        }
        val vals = days.mapNotNull { it.second?.level }
        val text = when {
            vals.size < 3 -> "Birkaç gün kaydettiğinizde eğilim burada görünür."
            else -> {
                val first = vals.take(vals.size / 2).average(); val last = vals.drop(vals.size / 2).average()
                when { last - first >= 0.5 -> "Hafta başına göre biraz daha iyi."; first - last >= 0.5 -> "Hafta başına göre biraz daha zor geçiyor."; else -> "Hafta boyunca benzer." }
            }
        }
        Text(text, fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
internal fun MomSupportCard() {
    val c = LocalBebekColors.current
    val uri = LocalUriHandler.current
    MomCard(border = c.action, borderWidth = 1.5f) {
        Text("Son günler zor geçiyor gibi", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
        Text(
            "Üç gündür \"Çok zor\" seçtiniz. Doğum sonrası bu çok yaygın ve yalnız değilsiniz. Bir yakınınızla ya da doktorunuzla konuşmak iyi gelebilir.",
            fontSize = 14.sp, lineHeight = 21.sp, color = c.textStrong, modifier = Modifier.padding(top = 8.dp),
        )
        PrimaryAction("Bir yakınıma yaz", top = 12.dp) { runCatching { uri.openUri("sms:") } }
        SecondaryAction("Doktorumu ara", Modifier.padding(top = 8.dp).fillMaxWidth()) { runCatching { uri.openUri("tel:") } }
        Text("Kendinize zarar verme düşünceniz varsa hemen 112’yi arayın.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
internal fun MomShortcuts(items: List<Triple<ImageVector, String, String>>, onClick: (Int) -> Unit) {
    val c = LocalBebekColors.current
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)),
    ) {
        items.forEachIndexed { i, (icon, title, sub) ->
            if (i > 0) Box(Modifier.padding(start = 62.dp).fillMaxWidth().height(1.dp).background(c.border))
            Row(Modifier.fillMaxWidth().clickable { onClick(i) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.actionContainer), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = c.action, modifier = Modifier.size(18.dp))
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(sub, fontSize = 13.sp, color = c.textMuted)
                }
                Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** İyileşme maddeleri: (ad, seçenekler, iyi sayılan seçenekler). */
internal val RECOVERY_ITEMS = listOf(
    Triple("Kanama", listOf("Azalıyor", "Aynı", "Artıyor"), setOf("Azalıyor")),
    Triple("Dikiş / ağrı", listOf("Yok", "Hafif", "Belirgin"), setOf("Yok", "Hafif")),
    Triple("Göğüs", listOf("Rahat", "Hassas", "Ağrılı"), setOf("Rahat")),
)

internal fun recoveryStatus(detail: String?): Map<String, String> =
    detail.orEmpty().split("; ").mapNotNull { p -> p.split(": ").takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()

@Composable
internal fun MomRecoveryCard(dayNo: Int?, last: Event?, onUpdate: () -> Unit, onPeriod: () -> Unit) {
    val c = LocalBebekColors.current
    val st = recoveryStatus(last?.detail)
    MomCard {
        CardHead(LineIcons.Heart, "Doğum sonrası iyileşme", dayNo?.let { "$it. gün" })
        RECOVERY_ITEMS.forEachIndexed { i, (name, _, good) ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Row(Modifier.fillMaxWidth().padding(top = if (i == 0) 8.dp else 0.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                val v = st[name]
                if (v == null) Text("—", fontSize = 14.sp, color = c.textMuted)
                else {
                    val col = if (v in good) c.success else c.warning
                    Icon(if (v in good) LineIcons.Check else BebekIcons.line(BebekIcons.Warning), null, tint = col, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(v, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = col)
                }
            }
        }
        Box(
            Modifier.padding(top = 8.dp).fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, c.border, RoundedCornerShape(12.dp)).clickable(onClick = onUpdate),
            contentAlignment = Alignment.Center,
        ) { Text("Bugünü güncelle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong) }
        Text(
            "Regl takibi", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
            modifier = Modifier.padding(top = 4.dp).heightIn(min = 40.dp).clickable(onClick = onPeriod).padding(vertical = 10.dp),
        )
    }
}

@Composable
internal fun RecoveryUpdateSheet(last: Event?, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val init = recoveryStatus(last?.detail)
    var sel by remember { mutableStateOf(init) }
    DesignSheet("Bugün nasıl?", onDismiss, subtitle = "Doğum sonrası iyileşme") {
        RECOVERY_ITEMS.forEach { (name, opts, _) ->
            FieldLabel(name)
            ChoiceRow(opts, sel[name]) { v -> sel = sel + (name to v) }
        }
        PrimaryAction("Kaydet", enabled = sel.isNotEmpty()) {
            onSave(RECOVERY_ITEMS.mapNotNull { (n, _, _) -> sel[n]?.let { "$n: $it" } }.joinToString("; "))
        }
        FootNote("Kanama artıyor, ateş ya da şiddetli ağrı varsa doktorunuza başvurun.", top = 12)
    }
}

@Composable
internal fun MomEpdsShortCard(week: Int?, last: Event?, onStart: () -> Unit) {
    val c = LocalBebekColors.current
    MomCard {
        CardHead(LineIcons.Smile, "Duygu durum testi (EPDS)", week?.let { "$it. hafta" })
        val score = last?.detail?.toIntOrNull()
        Text(
            if (last == null || score == null) "10 kısa soru, 3 dakika. Doğum sonrası duygularınızı fark etmenize yardımcı olur; tanı koymaz."
            else "Son test ${runCatching { trLongDate(LocalDate.parse(last.at.take(10))) }.getOrDefault("")}: " +
                if (score >= 10) "bir sağlık profesyoneliyle konuşmanın faydalı olabileceği aralıkta. Bu bir tanı değildir." else "düşük aralıkta. Nasıl hissettiğiniz değişirse tekrarlayabilirsiniz.",
            fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp),
        )
        SecondaryAction(if (last == null) "Teste başla" else "Testi tekrarla", Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 44.dp), onClick = onStart)
        Text(
            buildAnnotatedString {
                append("Kendinize zarar verme düşünceleriniz varsa hemen ")
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("112") }
                append("’yi arayın.")
            },
            fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp),
        )
    }
}
