package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.monthsUntil
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------
// Dişler: harita, kayıt, belirtiler
// ---------------------------------------------------------------------------

private data class ToothSpec(val key: String, val name: String, val from: Int, val to: Int)

private val TOOTH_TYPES = listOf("orta kesici", "yan kesici", "köpek dişi", "birinci azı", "ikinci azı")

private fun toothName(key: String): String {
    val upper = key.startsWith("u"); val left = key[2] == 'L'; val i = key.last().digitToInt()
    return "${if (left) "Sol" else "Sağ"} ${if (upper) "üst" else "alt"} ${TOOTH_TYPES[i]}"
}

/** Yaygın çıkış sırası; aralıklar ay cinsinden. */
private val ERUPTION: List<ToothSpec> = listOf(
    Triple("l_R0", 6, 10), Triple("l_L0", 6, 10),
    Triple("u_R0", 8, 12), Triple("u_L0", 8, 12),
    Triple("u_R1", 9, 13), Triple("u_L1", 9, 13),
    Triple("l_R1", 10, 16), Triple("l_L1", 10, 16),
    Triple("u_R3", 13, 19), Triple("u_L3", 13, 19), Triple("l_R3", 13, 19), Triple("l_L3", 13, 19),
    Triple("u_R2", 16, 23), Triple("u_L2", 16, 23), Triple("l_R2", 16, 23), Triple("l_L2", 16, 23),
    Triple("l_R4", 23, 33), Triple("l_L4", 23, 33), Triple("u_R4", 23, 33), Triple("u_L4", 23, 33),
).map { (k, f, t) -> ToothSpec(k, toothName(k), f, t) }

private val SYMPTOMS = listOf("Huzursuzluk", "Salya", "Uyku bozuk", "Ateş 38’in altında", "Kaşıma")

private val ORDER_GROUPS = listOf(
    "Orta kesiciler (alt)" to "6–10. ay", "Orta kesiciler (üst)" to "8–12. ay", "Yan kesiciler" to "9–16. ay",
    "Birinci azılar" to "13–19. ay", "Köpek dişleri" to "16–23. ay", "İkinci azılar" to "23–33. ay",
)

private fun specOf(key: String) = ERUPTION.first { it.key == key }
private fun parseDate(s: String?) = s?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
private fun longTrDate(d: LocalDate) = "${d.dayOfMonth} ${TR_MONTHS_LONG[d.monthNumber - 1]} ${d.year}"
private val TR_MONTHS_LONG = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TeethPage(repo: Repository, baby: Baby, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val done by repo.teeth().collectAsState(initial = emptyList())
    val doneMap = done.associate { it.toothKey to it.date }
    val birth = parseDate(baby.birthDate)
    val today = Repository.today()
    fun ageAt(d: LocalDate) = birth?.monthsUntil(d)?.coerceAtLeast(0) ?: 0

    // Belirti günlüğü: ayar anahtarı "teeth_sym_<bebek>_<tarih>" → virgüllü liste
    val symLog = remember(baby.id) { mutableStateMapOf<String, String>() }
    val toothSym = remember(baby.id) { mutableStateMapOf<String, String>() }
    LaunchedEffect(baby.id, done.size) {
        symLog.clear(); toothSym.clear()
        repo.settingsWithPrefix("teeth_sym_${baby.id}_").forEach { (k, v) -> symLog[k.substringAfterLast('_')] = v }
        repo.settingsWithPrefix("tooth_sym_${baby.id}_").forEach { (k, v) -> toothSym[k.removePrefix("tooth_sym_${baby.id}_")] = v }
    }
    suspend fun saveSymptoms(date: LocalDate, list: List<String>) {
        val v = list.joinToString(","); repo.setSetting("teeth_sym_${baby.id}_$date", v)
        if (v.isEmpty()) symLog.remove(date.toString()) else symLog[date.toString()] = v
    }

    var recordKey by remember { mutableStateOf<String?>(null) }
    var celebrate by remember { mutableStateOf<String?>(null) }
    var detailKey by remember { mutableStateOf<String?>(null) }
    var teethingOpen by remember { mutableStateOf(false) }

    val next = ERUPTION.firstOrNull { it.key !in doneMap }
    val ordered = done.mapNotNull { d -> parseDate(d.date)?.let { d.toothKey to it } }.sortedBy { it.second }
    val recentDays = (0..2).map { today.minus(DatePeriod(days = it)) }
    val streak = recentDays.takeWhile { !symLog[it.toString()].isNullOrEmpty() }.size

    if (teethingOpen) {
        TeethingPage(next, symLog, today, streak, onBack = { teethingOpen = false }) { list -> scope.launch { saveSymptoms(today, list) } }
        return
    }

    DetailPage("Dişler", onBack, modifier, action = "+ Diş", onAction = { recordKey = next?.key ?: ERUPTION.first().key }) {
        if (done.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TeethMap(emptyMap(), next?.key, Modifier.width(240.dp).height(200.dp)) { recordKey = it }
                Text("Henüz diş yok", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
                Text("İlk diş genelde 6–10. ayda çıkar; bazı bebeklerde 1 yaşa kadar beklemek olağandır.",
                    fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                PrimaryAction("İlk dişi kaydet", modifier = Modifier.padding(top = 4.dp)) { recordKey = ERUPTION.first().key }
            }
            SectionTitle("Dişler genelde hangi sırayla çıkar?")
            Column(Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(16.dp))) {
                ORDER_GROUPS.forEachIndexed { i, (n, r) ->
                    if (i > 0) RowDivider()
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)) {
                        Text(n, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                        Text(r, fontSize = 14.sp, color = c.textMuted)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        } else {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp).clip(RoundedCornerShape(20.dp))
                .background(c.surface).border(1.dp, c.border, RoundedCornerShape(20.dp)).padding(16.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${done.size}", fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
                        modifier = Modifier.then(com.berkeozkul.babylog.ui.motion.celebrateModifier(celebrate, c.action)))
                    Text(" / 20 diş", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(bottom = 6.dp))
                    Spacer(Modifier.weight(1f))
                    ordered.firstOrNull()?.let { Text("ilk diş ${ageAt(it.second)}. ayda", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(bottom = 6.dp)) }
                }
                TeethMap(doneMap, next?.key, Modifier.fillMaxWidth().height(230.dp).padding(top = 8.dp)) { k ->
                    if (k in doneMap) detailKey = k else recordKey = k
                }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Legend("Çıktı", 0); Legend("Sıradaki", 1); Legend("Henüz yok", 2)
                }
            }
            if (streak > 0) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp).clip(RoundedCornerShape(16.dp))
                    .background(c.warningContainer).clickable { teethingOpen = true }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Diş çıkarma dönemi", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        Text("$streak gündür diş belirtisi var", fontSize = 13.sp, color = c.textMuted)
                    }
                    BebekIcon(BebekIcons.ChevronRight, null, size = 18.dp, tint = c.textMuted)
                }
            }
            next?.let { n ->
                Text(
                    "Sıradaki büyük olasılıkla ${n.name.lowercase()}. Genelde ${n.from}–${n.to}. ayda çıkar. Haritada bir dişe dokunarak tarih girin.",
                    fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            Text("Belirti ekle", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.action,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).clickable { teethingOpen = true })
            SectionTitle("Çıkış sırası")
            Column(Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(16.dp))) {
                ordered.withIndex().reversed().forEachIndexed { i, (idx, p) ->
                    if (i > 0) RowDivider()
                    Row(Modifier.fillMaxWidth().clickable { detailKey = p.first }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(28.dp).clip(CircleShape).background(c.actionContainer), contentAlignment = Alignment.Center) {
                            Text("${idx + 1}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        }
                        Text(toothName(p.first), fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f).padding(start = 12.dp))
                        Text("${trShortDate(p.second)} · ${ageAt(p.second)} ay", fontSize = 13.sp, color = c.textMuted)
                    }
                }
            }
            FootNote("Diş çıkarma zamanları bebekten bebeğe çok değişir; aralıklar yalnızca yaygın dönemleri gösterir.")
            Spacer(Modifier.height(16.dp))
        }
    }

    recordKey?.let { key ->
        val spec = specOf(key)
        var day by remember(key) { mutableStateOf<LocalDate?>(today) }
        var choice by remember(key) { mutableStateOf("Bugün") }
        var picking by remember(key) { mutableStateOf(false) }
        val syms = remember(key) { mutableStateMapOf<String, Boolean>() }
        DesignSheet("Diş çıktı", { recordKey = null }, subtitle = "${spec.name} · Genelde ${spec.from}–${spec.to}. ayda çıkar") {
            FieldLabel("Ne zaman fark ettiniz?")
            ChoiceRow(listOf("Bugün", "Dün", "Tarih seç"), choice) {
                choice = it
                when (it) { "Bugün" -> day = today; "Dün" -> day = today.minus(DatePeriod(days = 1)); else -> picking = true }
            }
            if (choice == "Tarih seç") day?.let { Text(longTrDate(it), fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp)) }
            FieldLabel("Belirtiler · isteğe bağlı")
            SymptomChips(syms)
            PrimaryAction("Kaydet", enabled = day != null) {
                val d = day ?: return@PrimaryAction
                scope.launch {
                    repo.setToothDate(key, d.toString())
                    celebrate = key + d
                    val list = SYMPTOMS.filter { syms[it] == true }
                    if (list.isNotEmpty()) {
                        repo.setSetting("tooth_sym_${baby.id}_$key", list.joinToString(","))
                        val prev = symLog[d.toString()]?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
                        saveSymptoms(d, (prev + list).distinct())
                    }
                    recordKey = null
                }
            }
        }
        if (picking) PastDatePicker(day, { picking = false }) { day = it; picking = false }
    }

    detailKey?.let { key ->
        val spec = specOf(key)
        val d = parseDate(doneMap[key])
        var picking by remember(key) { mutableStateOf(false) }
        DesignSheet(spec.name, { detailKey = null }) {
            if (d != null) {
                val age = ageAt(d)
                val idx = ordered.indexOfFirst { it.first == key } + 1
                val timing = when { age < spec.from -> "yaygın aralıktan erken"; age > spec.to -> "yaygın aralıktan geç"; else -> "olağan zamanında" }
                Text("${longTrDate(d)} · $age ay", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.textStrong)
                Text("$idx. diş · $timing", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
                toothSym[key]?.takeIf { it.isNotBlank() }?.let { s ->
                    val days = (0..14).map { d.minus(DatePeriod(days = it)) }.takeWhile { !symLog[it.toString()].isNullOrEmpty() }.size
                    Text("Belirtiler: ${s.replace(",", ", ")}${if (days > 0) " · $days gün" else ""}", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
                }
            }
            SecondaryAction("Tarihi düzenle", Modifier.padding(top = 18.dp)) { picking = true }
            Text("Kaydı sil", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.warning,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clickable {
                    scope.launch { repo.setTooth(key, false); repo.setSetting("tooth_sym_${baby.id}_$key", ""); detailKey = null }
                }.padding(vertical = 12.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        if (picking) PastDatePicker(d, { picking = false }) { nd -> picking = false; scope.launch { repo.setToothDate(key, nd.toString()) } }
    }
}

@Composable
private fun SectionTitle(t: String) {
    Text(t, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = LocalBebekColors.current.textStrong,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp))
}

@Composable
private fun Legend(label: String, kind: Int) {
    val c = LocalBebekColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(12.dp)) {
            val r = CornerRadius(3.dp.toPx())
            when (kind) {
                0 -> drawRoundRect(c.action, cornerRadius = r)
                1 -> drawRoundRect(c.action, cornerRadius = r, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f))))
                else -> drawRoundRect(c.border, cornerRadius = r, style = Stroke(1.dp.toPx()))
            }
        }
        Text(label, fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(start = 6.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SymptomChips(sel: MutableMap<String, Boolean>) {
    val c = LocalBebekColors.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SYMPTOMS.forEach { s ->
            val on = sel[s] == true
            Text(s, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.textStrong,
                modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) c.actionContainer else c.surface)
                    .border(1.dp, if (on) c.action else c.border, RoundedCornerShape(20.dp))
                    .clickable { sel[s] = !on }.padding(horizontal = 14.dp, vertical = 9.dp))
        }
    }
}

/** İki ark üzerinde 20 süt dişi; dokunulan dişin anahtarı döner. */
@Composable
private fun TeethMap(doneMap: Map<String, String>, nextKey: String?, modifier: Modifier, onTap: (String) -> Unit) {
    val c = LocalBebekColors.current
    fun layout(w: Float, h: Float): List<Pair<String, Offset>> = buildList {
        for (upper in listOf(true, false)) for (side in listOf("L", "R")) for (i in 0..4) {
            // 0 = ön orta, 4 = en arka. Açı merkezden yanlara 0..~80°.
            val a = (8 + i * 18.0) * PI / 180 * (if (side == "L") -1 else 1)
            val rx = w * 0.40f; val ry = h * 0.36f
            val x = w / 2 + (rx * sin(a)).toFloat()
            val cy = if (upper) h * 0.47f else h * 0.53f
            val y = if (upper) cy - (ry * cos(a)).toFloat() else cy + (ry * cos(a)).toFloat()
            // Ekranda "sol" bebeğin sağıdır; burada sade kalmak için bebeğin sol tarafını ekranın soluna çiziyoruz.
            add("${if (upper) "u" else "l"}_$side$i" to Offset(x, y))
        }
    }
    Canvas(modifier.pointerInput(doneMap, nextKey) {
        detectTapGestures { p ->
            layout(size.width.toFloat(), size.height.toFloat()).minByOrNull { (it.second - p).getDistance() }
                ?.takeIf { (it.second - p).getDistance() < 28.dp.toPx() }?.let { onTap(it.first) }
        }
    }) {
        val tw = 18.dp.toPx(); val th = 22.dp.toPx(); val r = CornerRadius(6.dp.toPx())
        layout(size.width, size.height).forEach { (k, o) ->
            val big = k.last().digitToInt() >= 3
            val s = if (big) Size(tw * 1.25f, th * 0.95f) else Size(tw, th)
            val tl = Offset(o.x - s.width / 2, o.y - s.height / 2)
            when {
                k in doneMap -> drawRoundRect(c.action, tl, s, r)
                k == nextKey -> drawRoundRect(c.action, tl, s, r, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
                else -> { drawRoundRect(c.surfaceSubtle, tl, s, r); drawRoundRect(c.border, tl, s, r, style = Stroke(1.dp.toPx())) }
            }
        }
        drawLine(c.border, Offset(size.width * 0.3f, size.height / 2), Offset(size.width * 0.7f, size.height / 2), 1.dp.toPx())
    }
}

@Composable
private fun TeethingPage(
    next: ToothSpec?, symLog: Map<String, String>, today: LocalDate, streak: Int,
    onBack: () -> Unit, onSaveToday: (List<String>) -> Unit,
) {
    val c = LocalBebekColors.current
    var editing by remember { mutableStateOf(false) }
    DetailPage("Diş çıkarma dönemi", onBack) {
        Column(Modifier.fillMaxWidth().padding(20.dp).clip(RoundedCornerShape(20.dp)).background(c.warningContainer).padding(16.dp)) {
            Text(if (streak > 0) "$streak gündür diş belirtisi var" else "Bugün belirti girilmedi", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            next?.let { Text("${it.name} yakında çıkabilir. Bu dönem birkaç gün sürebilir.", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp)) }
        }
        SectionTitle("Belirti günlüğü")
        val days = (0..13).map { today.minus(DatePeriod(days = it)) }.filter { !symLog[it.toString()].isNullOrEmpty() }
        Column(Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(16.dp))) {
            if (days.isEmpty()) Text("Henüz kayıt yok", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(16.dp))
            days.forEachIndexed { i, d ->
                if (i > 0) RowDivider()
                val label = when (d) { today -> "Bugün"; today.minus(DatePeriod(days = 1)) -> "Dün"; else -> trShortDate(d) }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(label, fontSize = 14.sp, color = c.textMuted, modifier = Modifier.width(64.dp))
                    Text(symLog[d.toString()]!!.split(",").joinToString(" · "), fontSize = 15.sp, color = c.textStrong)
                }
            }
        }
        SecondaryAction("Bugünü güncelle", Modifier.padding(horizontal = 20.dp).padding(top = 12.dp)) { editing = true }
        SectionTitle("Rahatlatmak için")
        listOf(
            "Soğutulmuş (dondurulmamış) diş kaşıyıcı",
            "Temiz parmakla diş etine hafif masaj",
            "Ağrı kesiciyi doktorunuza danışarak verin",
        ).forEach { t ->
            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                BebekIcon(BebekIcons.Check, null, size = 16.dp, tint = c.action)
                Text(t, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.padding(start = 10.dp))
            }
        }
        NoteBox("Diş çıkarma yüksek ateş yapmaz. 38 °C ve üzeri ateş, ishal ya da beslenmeyi reddetme varsa doktorunuza danışın.",
            warning = true, modifier = Modifier.padding(horizontal = 20.dp).padding(top = 12.dp))
        Spacer(Modifier.height(12.dp))
    }
    if (editing) {
        val sel = remember { mutableStateMapOf<String, Boolean>().apply { symLog[today.toString()]?.split(",")?.forEach { put(it, true) } } }
        DesignSheet("Bugünkü belirtiler", { editing = false }) {
            SymptomChips(sel)
            PrimaryAction("Kaydet") { onSaveToday(SYMPTOMS.filter { sel[it] == true }); editing = false }
        }
    }
}
