package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.Growth
import com.berkeozkul.babylog.model.GrowthMetric
import com.berkeozkul.babylog.model.Sex
import com.berkeozkul.babylog.model.whoBand
import com.berkeozkul.babylog.model.whoMedian
import com.berkeozkul.babylog.model.whoPercentile
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.DateTimeUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private val GrowthBg: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.background
private val GrowthSurface: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.surface
private val GrowthSegment: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.surfaceSubtle
private val GrowthOutline: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.border
private val GrowthInk: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.textStrong
private val GrowthMuted: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.textMuted
private val GrowthTeal: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary
private val GrowthBandOuter: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.chartBandOuter
private val GrowthWarning: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.warning

private enum class GrowthTab(val label: String, val metric: GrowthMetric, val unit: String, val noun: String, val more: String) {
    WEIGHT("Kilo", GrowthMetric.WEIGHT, "kg", "kilo", "ağır"),
    HEIGHT("Boy", GrowthMetric.HEIGHT, "cm", "boy", "uzun"),
    HEAD("Baş çevresi", GrowthMetric.HEAD, "cm", "baş çevresi", "büyük"),
}

private fun Growth.valueOf(tab: GrowthTab): Double? = when (tab) {
    GrowthTab.WEIGHT -> weightKg
    GrowthTab.HEIGHT -> heightCm
    GrowthTab.HEAD -> headCm
}

/** Bir ölçü için tek nokta: ölçüm satırı, yaş (ay), değer ve persentil. */
private class GPoint(val row: Growth, val date: LocalDate, val days: Int, val months: Float, val value: Double, val pct: Int?)

private fun growthDate(row: Growth): LocalDate? = runCatching { LocalDate.parse(row.date.take(10)) }.getOrNull()

private fun pointsFor(entries: List<Growth>, tab: GrowthTab, birth: LocalDate?, sex: Sex?): List<GPoint> =
    entries.mapNotNull { row ->
        val v = row.valueOf(tab) ?: return@mapNotNull null
        val d = growthDate(row) ?: return@mapNotNull null
        val days = birth?.daysUntil(d)?.coerceAtLeast(0) ?: return@mapNotNull null
        val m = days / 30.44f
        GPoint(row, d, days, m, v, sex?.let { whoPercentile(tab.metric, it, m, v.toFloat()) })
    }.sortedBy { it.date }

private fun fmtValue(v: Double, tab: GrowthTab): String {
    val scale = if (tab == GrowthTab.WEIGHT) 100 else 10
    val n = (v * scale).roundToInt()
    val whole = n / scale
    val frac = (abs(n) % scale).toString().padStart(if (scale == 100) 2 else 1, '0')
    return "$whole,$frac"
}

private fun fmtUnit(v: Double, tab: GrowthTab) = "${fmtValue(v, tab)} ${tab.unit}"

private fun fmtDelta(d: Double, tab: GrowthTab): String {
    val sign = if (d >= 0) "+" else "−"
    val a = abs(d)
    return if (tab == GrowthTab.WEIGHT && a < 1.0) "$sign${(a * 1000).roundToInt()} g" else "$sign${fmtUnit(a, tab)}"
}

internal fun growthNumber(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString().replace('.', ',')

private fun ageText(days: Int): String = when {
    days == 0 -> "Doğum"
    days < 30 -> "$days gün"
    days % 30 == 0 -> "${days / 30} ay"
    else -> "${days / 30} ay ${days % 30} gün"
}

private fun sinceText(d: LocalDate): String = when (val n = d.daysUntil(Repository.today())) {
    0 -> "bugün"
    1 -> "dün"
    else -> "$n gün önce"
}

/** Türkiye'de olağan çocuk sağlığı kontrolleri (ay). */
private val CHECKUP_MONTHS = listOf(1, 2, 4, 6, 9, 12, 15, 18, 24)

/** Persentil eğri çizgileri; iki çizgi aşağı inmek dikkat ister. */
private val MAJOR_LINES = listOf(3, 15, 50, 85, 97)

@Composable
fun GrowthRedesignScreen(repo: Repository, baby: Baby, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val entries by repo.growth().collectAsState(initial = emptyList())
    val sizes by repo.eventsOfType("SIZE", 60).collectAsState(initial = emptyList())
    var tab by remember { mutableStateOf(GrowthTab.WEIGHT) }
    var adding by remember { mutableStateOf(false) }
    var sizesSheet by remember { mutableStateOf(false) }
    var editRow by remember { mutableStateOf<Growth?>(null) }
    var detail by remember { mutableStateOf(false) }
    var questionAdded by remember { mutableStateOf(false) }
    val birth = remember(baby.birthDate) { runCatching { LocalDate.parse(baby.birthDate) }.getOrNull() }
    val sex = when (baby.gender) { "BOY", "M" -> Sex.BOY; "GIRL", "F" -> Sex.GIRL; else -> null }
    val latestDate = entries.mapNotNull(::growthDate).maxOrNull()
    val all = GrowthTab.entries.associateWith { pointsFor(entries, it, birth, sex) }
    val slow = weightSlowdown(all.getValue(GrowthTab.WEIGHT), sex)
    fun addQuestion() = scope.launch {
        repo.addDoctorItem("QUESTION", "${baby.name}'in kilo artışı son ölçümde yavaşladı. Takip gerekir mi?", Repository.today().toString())
        questionAdded = true
    }

    if (detail) {
        GrowthDetailPage(baby, tab, all, sex, slow, onTab = { tab = it }, onBack = { detail = false }, onAdd = { adding = true }, onEdit = { editRow = it }, modifier = modifier)
    } else LazyColumn(modifier.fillMaxSize().background(GrowthBg), contentPadding = PaddingValues(bottom = 12.dp)) {
        item {
            TabTopBar(
                repo, baby, "Büyüme",
                meta = latestDate?.let { d -> { TopBarMeta("Son ölçüm ${sinceText(d)}") } },
            )
        }
        val curDiaper = latestSize(sizes.mapNotNull { it.detail }, "Bez")
        val lastKg = entries.filter { it.weightKg != null }.maxByOrNull { it.date }?.weightKg
        val nextDiaper = curDiaper?.let { DIAPER_ORDER.getOrNull(DIAPER_ORDER.indexOf(it) + 1) }
        if (nextDiaper != null && lastKg != null && diaperNearLimit(curDiaper, lastKg)) item {
            DiaperUpgradeCard(curDiaper, nextDiaper, lastKg) { scope.launch { repo.addEvent("SIZE", "Bez · $nextDiaper") } }
        }
        if (entries.isEmpty()) {
            item { GrowthNoData(onAdd = { adding = true }) }
            return@LazyColumn
        }
        if (entries.size == 1) {
            item { StatusBanner(LineIcons.Info, "Şimdilik yalnızca doğum ölçüsü var", "İkinci ölçümden sonra büyüme grafiği açılır", tone = 1) }
            item { BirthOnlyCard(all, sex) }
            item { CheckupSchedule(birth) }
            item { PrimaryAction("Ölçüm ekle", modifier = Modifier.padding(horizontal = 20.dp), top = 14.dp) { adding = true } }
        } else {
            item {
                if (slow != null) StatusBanner(BtIcons.Uyari, "Kilo artışı yavaşladı", "Bir sonraki kontrolde doktorunuza gösterin", tone = 2)
                else {
                    val pcts = all.values.mapNotNull { it.lastOrNull()?.pct }
                    val ok = pcts.all { it in 10..90 }
                    StatusBanner(
                        LineIcons.Check,
                        if (ok) "${baby.name} yaşına göre olağan büyüyor" else "${baby.name} büyümeye devam ediyor",
                        when { pcts.isEmpty() -> "Cinsiyet eklenince yaşıtlarıyla karşılaştırırız"; ok && pcts.size == 3 -> "Üç ölçü de yaşıtlarının ortasında"; ok -> "Ölçüler yaşıtlarının ortasında"; else -> "Bir ölçü olağan aralığın kenarında; kontrolde sorabilirsiniz" },
                        tone = 0,
                    )
                }
            }
            if (slow != null) item { SlowChecklist(questionAdded, onQuestion = { addQuestion() }, onFix = { editRow = all.getValue(GrowthTab.WEIGHT).last().row }) }
            GrowthTab.entries.forEach { t ->
                val pts = all.getValue(t)
                if (pts.isNotEmpty()) item { MetricCard(t, pts) { tab = t; detail = true } }
            }
            if (slow == null) item { NextMeasureCard(birth) { adding = true } }
            item { HowToReadCard() }
        }
        item {
            GrowthSizes(
                clothes = latestSize(sizes.mapNotNull { it.detail }, "Kıyafet"),
                diaper = latestSize(sizes.mapNotNull { it.detail }, "Bez"),
                shoe = latestSize(sizes.mapNotNull { it.detail }, "Ayakkabı"),
                weightKg = entries.filter { it.weightKg != null }.maxByOrNull { it.date }?.weightKg,
                heights = entries.mapNotNull { e -> e.heightCm?.let { e.date to it } },
                onEdit = { sizesSheet = true },
            )
        }
    }

    if (adding) GrowthFormSheet(null, entries, birth, sex, onDismiss = { adding = false },
        onSave = { d, h, w, hc, pl -> scope.launch { repo.addGrowth(h, w, LocalDate.parse(d.take(10)), hc, pl); adding = false } })
    editRow?.let { r -> GrowthEditSheet(r, birth, onDismiss = { editRow = null },
        onSave = { d, h, w, hc, pl -> scope.launch { repo.updateGrowth(r.id, d, h, w, hc, pl); editRow = null } },
        onDelete = { scope.launch { repo.deleteGrowth(r.id); editRow = null } }) }
    if (sizesSheet) SizesSheet(
        clothes = latestSize(sizes.mapNotNull { it.detail }, "Kıyafet"),
        diaper = latestSize(sizes.mapNotNull { it.detail }, "Bez"),
        shoe = latestSize(sizes.mapNotNull { it.detail }, "Ayakkabı"),
        weightKg = entries.filter { it.weightKg != null }.maxByOrNull { it.date }?.weightKg,
        repo = repo,
        onDismiss = { sizesSheet = false },
    )
}

// ---------------------------------------------------------------------------- yeni tasarım parçaları

/** Son iki kilo ölçümü arasındaki artış, yaşa göre beklenenin belirgin altındaysa (önceki, son, beklenen aralık). */
private class Slowdown(val from: GPoint, val to: GPoint, val lo: Double, val hi: Double)

private fun expectedGain(sex: Sex?, m0: Float, m1: Float): Pair<Double, Double> {
    val s = sex ?: Sex.BOY
    val d = (whoMedian(GrowthMetric.WEIGHT, s, m1) - whoMedian(GrowthMetric.WEIGHT, s, m0)).toDouble()
    return d * 0.75 to d * 1.15
}

private fun weightSlowdown(points: List<GPoint>, sex: Sex?): Slowdown? {
    if (points.size < 2) return null
    val a = points[points.lastIndex - 1]; val b = points.last()
    if (b.days - a.days < 14) return null
    val (lo, hi) = expectedGain(sex, a.months, b.months)
    return if (b.value - a.value < lo * 0.8) Slowdown(a, b, lo, hi) else null
}

private fun scaleWords(tab: GrowthTab) = when (tab) {
    GrowthTab.WEIGHT -> Triple("Hafif", "Olağan", "Ağır")
    GrowthTab.HEIGHT -> Triple("Kısa", "Olağan", "Uzun")
    GrowthTab.HEAD -> Triple("Küçük", "Olağan", "Büyük")
}

private fun checkLabel(days: Int): String = when {
    days == 0 -> "Doğum"
    days < 28 -> "$days. gün"
    else -> "${(days / 30.44f).roundToInt()}. ay"
}

private fun statusWord(pct: Int?) = when { pct == null -> "—"; pct < 3 -> "Altında"; pct < 10 -> "Alt sınırda"; pct > 97 -> "Üstünde"; pct > 90 -> "Üst sınırda"; else -> "Olağan" }

@Composable
private fun StatusBanner(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, tone: Int) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val bg = when (tone) { 0 -> cs.primaryContainer; 1 -> c.surfaceSubtle; else -> c.warningContainer }
    val fg = when (tone) { 0 -> cs.onPrimaryContainer; 1 -> c.textStrong; else -> c.textStrong }
    val ic = when (tone) { 0 -> cs.primary; 1 -> cs.primary; else -> c.warning }
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(GrowthSurface), contentAlignment = Alignment.Center) { Icon(icon, null, tint = ic, modifier = Modifier.size(22.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = fg)
            Text(sub, fontSize = 14.sp, color = if (tone == 0) fg.copy(alpha = .85f) else GrowthMuted)
        }
    }
}

@Composable
private fun PctTrack(pct: Int, height: Int, dot: Int, ringed: Boolean) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height((dot + 6).dp)) {
        val w = maxWidth
        Row(Modifier.align(Alignment.CenterStart).fillMaxWidth().height(height.dp).clip(RoundedCornerShape((height / 2).dp))) {
            Box(Modifier.weight(10f).fillMaxHeight().background(c.border))
            Box(Modifier.weight(80f).fillMaxHeight().background(cs.primaryContainer))
            Box(Modifier.weight(10f).fillMaxHeight().background(c.border))
        }
        val x = w * (pct.coerceIn(1, 99) / 100f) - (dot / 2).dp
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = x.coerceAtLeast(0.dp)).size(dot.dp).clip(CircleShape)
                .then(if (ringed) Modifier.background(GrowthSurface).border(3.dp, GrowthInk, CircleShape) else Modifier.background(cs.primary)),
        )
    }
}

@Composable
private fun MetricCard(tab: GrowthTab, pts: List<GPoint>, onOpen: () -> Unit) {
    val last = pts.last()
    val prev = pts.getOrNull(pts.lastIndex - 1)
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GrowthSurface)
            .border(1.dp, GrowthOutline, RoundedCornerShape(14.dp)).clickable(onClick = onOpen).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(when (tab) { GrowthTab.WEIGHT -> BtIcons.Kilo; GrowthTab.HEIGHT -> BebekIcons.line(BebekIcons.Growth); GrowthTab.HEAD -> BebekIcons.line(BebekIcons.Baby) }, null, tint = GrowthInk, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(tab.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, modifier = Modifier.weight(1f))
            Icon(LineIcons.ChevronRight, null, tint = GrowthMuted, modifier = Modifier.size(18.dp))
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(fmtUnit(last.value, tab), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
            if (prev != null) Text(fmtDelta(last.value - prev.value, tab), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = LocalBebekColors.current.success, modifier = Modifier.padding(bottom = 5.dp))
        }
        val pct = last.pct
        if (pct != null) {
            Text("100 bebekten yaklaşık ${pct.coerceIn(1, 99)}’${pctSuffix(pct.coerceIn(1, 99))} ${tab.more}", fontSize = 13.sp, color = GrowthMuted)
            Box(Modifier.padding(top = 12.dp)) { PctTrack(pct, 8, 16, ringed = true) }
            val (a, b, cc) = scaleWords(tab)
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(a, b, cc).forEach { Text(it, fontSize = 11.sp, color = GrowthMuted) }
            }
        } else Text("Cinsiyet eklenince yaşıtlarıyla karşılaştırırız", fontSize = 13.sp, color = GrowthMuted)
    }
}

@Composable
private fun HowToReadCard() {
    CardBox(Modifier.padding(top = 0.dp)) {
        Text("Grafik nasıl okunur?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
        listOf(
            "Üstteki çizgi:" to " Her kontrolde ölçülen kilo. Yukarı gidiyorsa kilo alıyor.",
            "Alttaki çubuklar:" to " Aynı yaştaki bebeklere göre yeri. Nokta yeşil kısımdaysa olağan.",
            "Ne bakmalı:" to " Noktalar kontrolden kontrole aynı hizada kalıyorsa her şey yolunda.",
        ).forEachIndexed { i, (b, rest) ->
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(GrowthSegment), contentAlignment = Alignment.Center) { Text("${i + 1}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GrowthInk) }
                Text(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(b) }; append(rest) }, fontSize = 14.sp, lineHeight = 20.sp, color = GrowthInk)
            }
        }
    }
}

@Composable
private fun SlowChecklist(added: Boolean, onQuestion: () -> Unit, onFix: () -> Unit) {
    CardBox(Modifier.padding(top = 0.dp)) {
        Text("Önce şunlara bakın", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
        listOf(
            BtIcons.Kilo to "Aynı tartıyla mı ölçüldü? Ev tartısı 100–200 g şaşabilir.",
            BebekIcons.line(BebekIcons.Thermometer) to "Son günlerde hastalık ya da ateş oldu mu?",
            BebekIcons.line(BebekIcons.Diaper) to "Günlük beslenme ve ıslak bez sayısı olağan mı?",
        ).forEach { (ic, t) ->
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(ic, null, tint = GrowthInk, modifier = Modifier.size(18.dp))
                Text(t, fontSize = 14.sp, lineHeight = 20.sp, color = GrowthInk)
            }
        }
        val cs = MaterialTheme.colorScheme
        Box(
            Modifier.padding(top = 14.dp).fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).background(if (added) cs.primaryContainer else cs.primary)
                .clickable(enabled = !added, onClick = onQuestion),
            contentAlignment = Alignment.Center,
        ) { Text(if (added) "Soru eklendi" else "Doktor sorusu ekle", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (added) cs.onPrimaryContainer else cs.onPrimary) }
        SecondaryAction("Ölçümü düzelt", Modifier.padding(top = 8.dp).fillMaxWidth(), onClick = onFix)
    }
}

@Composable
private fun BirthOnlyCard(all: Map<GrowthTab, List<GPoint>>, sex: Sex?) {
    CardBox(Modifier.padding(top = 0.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(GrowthTab.WEIGHT to "Doğum kilosu", GrowthTab.HEIGHT to "Boy", GrowthTab.HEAD to "Baş").forEach { (t, l) ->
                Column(Modifier.weight(1f)) {
                    Text(l, fontSize = 13.sp, color = GrowthMuted)
                    Text(all.getValue(t).firstOrNull()?.let { fmtUnit(it.value, t) } ?: "—", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
                }
            }
        }
        val pcts = all.values.mapNotNull { it.firstOrNull()?.pct }
        if (sex != null && pcts.isNotEmpty() && pcts.all { it in 3..97 }) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val ok = LocalBebekColors.current.success
            Icon(LineIcons.Check, null, tint = ok, modifier = Modifier.size(14.dp))
            Text(if (pcts.size == 3) "Üçü de yeni doğanlar için olağan" else "Yeni doğanlar için olağan", fontSize = 13.sp, color = ok)
        }
    }
}

@Composable
private fun CheckupSchedule(birth: LocalDate?) {
    val today = Repository.today()
    val cs = MaterialTheme.colorScheme
    data class Step(val label: String, val from: Int, val to: Int, val note: String?)
    val steps = listOf(Step("Doğum", 0, 0, null), Step("3–5. gün", 3, 5, null), Step("15. gün", 15, 15, null), Step("1. ay", 30, 30, null), Step("2., 4., 6. ay", 60, 60, "her kontrolde"))
    val age = birth?.daysUntil(today) ?: 0
    val nextIdx = steps.indexOfFirst { it.to >= age && it.from > 0 }.takeIf { it >= 0 }
    CardBox(Modifier.padding(top = 0.dp)) {
        Text("Bebekler ne zaman tartılır?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
        Text("Ölçümler aylık değil, doktor kontrollerinde yapılır. İlk haftalarda sık, sonra seyrekleşir.", fontSize = 13.sp, lineHeight = 18.sp, color = GrowthMuted, modifier = Modifier.padding(top = 2.dp))
        steps.forEachIndexed { i, s ->
            val done = i == 0 || s.to < age
            val next = i == nextIdx
            Row(Modifier.fillMaxWidth().then(if (i > 0) Modifier.topRule() else Modifier.padding(top = 8.dp)).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(24.dp).clip(CircleShape).background(if (done) cs.primary else GrowthSurface)
                        .then(if (!done) Modifier.border(if (next) 2.dp else 1.5.dp, if (next) cs.primary else GrowthOutline, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) { if (done) Icon(LineIcons.Check, null, tint = cs.onPrimary, modifier = Modifier.size(14.dp)) }
                Text(s.label, fontSize = 15.sp, fontWeight = if (next) FontWeight.SemiBold else FontWeight.Medium, color = GrowthInk, modifier = Modifier.weight(1f))
                val date = birth?.let { b -> if (s.from == s.to) trShortDate(b.plus(s.from, DateTimeUnit.DAY)) else "${b.plus(s.from, DateTimeUnit.DAY).dayOfMonth}–${trShortDate(b.plus(s.to, DateTimeUnit.DAY))}" }
                Text(
                    when { s.note != null -> s.note; next -> "Sıradaki · ${date ?: ""}"; else -> date ?: "" },
                    fontSize = 13.sp, fontWeight = if (next) FontWeight.SemiBold else FontWeight.Normal, color = if (next) cs.primary else GrowthMuted,
                )
            }
        }
    }
}

/** Ölçü detayı: sekmeler, doğumdan bugüne, çizgi, yaşıtlarına göre yeri, aylık artış. */
@Composable
private fun GrowthDetailPage(
    baby: Baby, tab: GrowthTab, all: Map<GrowthTab, List<GPoint>>, sex: Sex?, slow: Slowdown?,
    onTab: (GrowthTab) -> Unit, onBack: () -> Unit, onAdd: () -> Unit, onEdit: (Growth) -> Unit, modifier: Modifier,
) {
    val points = all.getValue(tab)
    LazyColumn(modifier.fillMaxSize().background(GrowthBg), contentPadding = PaddingValues(bottom = 12.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) { Icon(BtIcons.Geri, "Geri", tint = GrowthInk) }
                Text("Büyüme", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, modifier = Modifier.weight(1f))
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onAdd), contentAlignment = Alignment.Center) { Icon(BtIcons.Ekle, "Ölçüm ekle", tint = GrowthInk) }
            }
        }
        item { GrowthSegments(tab, onTab) }
        if (points.isEmpty()) { item { MetricEmpty(tab, onAdd) }; return@LazyColumn }
        item {
            CardBox(Modifier.padding(top = 0.dp)) {
                val showSlow = slow != null && tab == GrowthTab.WEIGHT
                val a = if (showSlow) slow!!.from else points.first(); val b = if (showSlow) slow!!.to else points.last()
                Text(if (showSlow) "Son ölçümler arası" else "Doğumdan bugüne", fontSize = 14.sp, color = GrowthMuted)
                Text(
                    buildAnnotatedString {
                        append("${fmtValue(a.value, tab)} → ${fmtUnit(b.value, tab)} ")
                        withStyle(SpanStyle(fontSize = 15.sp, color = if (showSlow) LocalBebekColors.current.warning else LocalBebekColors.current.success)) { append(fmtDelta(b.value - a.value, tab)) }
                    },
                    fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk,
                )
                if (showSlow) Text("Bu aralıkta beklenen ~${(slow!!.lo * 1000).roundToInt()}–${(slow.hi * 1000).roundToInt()} g", fontSize = 13.sp, color = GrowthMuted)
                if (points.size >= 2) Box(Modifier.padding(top = 10.dp)) { SimpleLine(points) }
                Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(1.dp).background(GrowthOutline))
                Text("Yaşıtlarına göre yeri", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
                Text("Her kontrolde aynı yaştaki bebeklerle karşılaştırma", fontSize = 13.sp, color = GrowthMuted, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp))
                points.forEachIndexed { i, p ->
                    Row(
                        Modifier.fillMaxWidth().then(if (i > 0) Modifier.topRule() else Modifier).clickable { onEdit(p.row) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(checkLabel(p.days), fontSize = 13.sp, color = GrowthMuted, modifier = Modifier.width(58.dp))
                        Box(Modifier.weight(1f)) { if (p.pct != null) PctTrack(p.pct, 6, 14, ringed = false) }
                        val w = statusWord(p.pct)
                        Text(w, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (w == "Olağan" || w == "—") GrowthInk else LocalBebekColors.current.warning, textAlign = TextAlign.End, modifier = Modifier.width(72.dp))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(start = 70.dp, end = 84.dp, top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    val (x, _, z) = scaleWords(tab)
                    listOf(x, "Ortada", z).forEach { Text(it, fontSize = 11.sp, color = GrowthMuted) }
                }
            }
        }
        if (tab == GrowthTab.WEIGHT) monthlyGains(points, sex).takeIf { it.isNotEmpty() }?.let { gains -> item { MonthlyGainCard(baby.name, gains) } }
        item { HowToReadCard() }
        item { HistoryTable(tab, points, onEdit) }
    }
}

private class Gain(val month: Int, val kg: Double, val lo: Double, val hi: Double)

/** Ölçümler arasında doğrusal ara değerle her tamamlanan ayın kilo artışı. */
private fun monthlyGains(points: List<GPoint>, sex: Sex?): List<Gain> {
    if (points.size < 2) return emptyList()
    fun at(m: Float): Double? {
        val i = points.indexOfLast { it.months <= m }.takeIf { it >= 0 } ?: return null
        val a = points[i]; val b = points.getOrNull(i + 1) ?: return if (kotlin.math.abs(a.months - m) < 0.2f) a.value else null
        return a.value + (b.value - a.value) * ((m - a.months) / (b.months - a.months))
    }
    return (1..24).mapNotNull { m ->
        val w0 = at((m - 1).toFloat()) ?: return@mapNotNull null
        val w1 = at(m.toFloat()) ?: return@mapNotNull null
        val (lo, hi) = expectedGain(sex, (m - 1).toFloat(), m.toFloat())
        Gain(m, w1 - w0, lo, hi)
    }
}

@Composable
private fun MonthlyGainCard(name: String, gains: List<Gain>) {
    val cs = MaterialTheme.colorScheme
    CardBox(Modifier.padding(top = 0.dp)) {
        Text("Her ay ne kadar aldı?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
        Text("Koyu çubuk $name, açık alan yaşıtlarının olağan artışı.", fontSize = 13.sp, color = GrowthMuted, modifier = Modifier.padding(top = 2.dp))
        val max = gains.maxOf { maxOf(it.kg, it.hi) } * 1.15
        gains.forEach { g ->
            Column(Modifier.padding(top = 14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${g.month}. ay", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
                    Text("${if (g.kg >= 0) "+" else "−"}${fmtValue(kotlin.math.abs(g.kg), GrowthTab.WEIGHT)} kg", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
                }
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.padding(top = 6.dp).fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(GrowthSegment)) {
                    val w = maxWidth
                    Box(Modifier.padding(start = w * (g.lo / max).toFloat()).width(w * ((g.hi - g.lo) / max).toFloat()).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(cs.primaryContainer))
                    Box(Modifier.align(Alignment.CenterStart).width(w * (g.kg.coerceAtLeast(0.0) / max).toFloat()).height(8.dp).clip(RoundedCornerShape(4.dp)).background(cs.primary))
                }
                Text("Beklenen: ${fmtValue(g.lo, GrowthTab.WEIGHT).trimEnd('0').trimEnd(',')}–${fmtValue(g.hi, GrowthTab.WEIGHT).trimEnd('0').trimEnd(',')} kg", fontSize = 12.sp, color = GrowthMuted, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    val last = gains.last()
    Text(
        when {
            last.kg > last.hi -> "${last.month}. ay artışı olağanın biraz üstünde. Beslenme düzenli gidiyor demektir; endişe gerektirmez."
            last.kg < last.lo -> "${last.month}. ay artışı olağanın altında. Bir sonraki kontrolde doktorunuza gösterin."
            else -> "${last.month}. ay artışı yaşıtlarının olağan aralığında."
        },
        fontSize = 14.sp, lineHeight = 20.sp, color = GrowthInk,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GrowthSegment).padding(16.dp),
    )
}

/** Basit çizgi: her kontrolde ölçülen değer. */
@Composable
private fun SimpleLine(points: List<GPoint>) {
    val line = MaterialTheme.colorScheme.primary
    val dotBg = GrowthSurface
    val grid = GrowthOutline
    val reveal = com.berkeozkul.babylog.ui.motion.rememberChartReveal(points.size)
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val minV = points.minOf { it.value }; val maxV = points.maxOf { it.value }
        val span = (maxV - minV).takeIf { it > 0 } ?: 1.0
        val maxD = points.last().days.coerceAtLeast(1).toFloat()
        val pad = 8.dp.toPx()
        fun pos(p: GPoint) = Offset(pad + (size.width - 2 * pad) * (p.days / maxD), size.height - pad - (size.height - 2 * pad) * ((p.value - minV) / span).toFloat())
        repeat(3) { i -> val y = pad + (size.height - 2 * pad) * i / 2f; drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx()) }
        val gi = reveal.growIndex.takeIf { it == points.lastIndex && it > 0 && reveal.grow < 1f }
        val path = androidx.compose.ui.graphics.Path()
        points.forEachIndexed { i, p -> if (gi != null && i == gi) return@forEachIndexed; val o = pos(p); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        drawPath(com.berkeozkul.babylog.ui.motion.partialPath(path, reveal.line), line, style = Stroke(2.5.dp.toPx()))
        // Yeni ölçüm: son parça PathMeasure ile 400 ms'de uzar.
        if (gi != null) {
            val a = pos(points[gi - 1]); val b = pos(points[gi])
            val seg = androidx.compose.ui.graphics.Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y) }
            drawPath(com.berkeozkul.babylog.ui.motion.partialPath(seg, reveal.grow), line, style = Stroke(2.5.dp.toPx()))
        }
        points.forEachIndexed { i, p ->
            val a = reveal.point(i); if (a <= 0f) return@forEachIndexed
            val o0 = pos(p)
            val o = if (i == reveal.growIndex) Offset(o0.x, o0.y - 24.dp.toPx() * reveal.drop) else o0
            drawCircle(dotBg, 5.dp.toPx() * a, o); drawCircle(line.copy(alpha = a), 5.dp.toPx() * a, o, style = Stroke(2.dp.toPx()))
        }
    }
}

/** Son iki ölçüm arasında iki ya da daha çok persentil çizgisi aşağı inildiyse (üstteki çizgi, alttaki çizgi). */
private fun percentileDrop(points: List<GPoint>): Pair<Int, Int>? {
    if (points.size < 2) return null
    val prev = points[points.lastIndex - 1].pct ?: return null
    val now = points.last().pct ?: return null
    val crossed = MAJOR_LINES.filter { it in (now + 1)..prev }
    if (crossed.size < 2) return null
    return crossed.max() to crossed.min()
}

@Composable
private fun GrowthSegments(selected: GrowthTab, onSelect: (GrowthTab) -> Unit) {
    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(GrowthSegment).padding(4.dp)) {
        GrowthTab.entries.forEach { t ->
            val sel = selected == t
            Box(
                Modifier.weight(1f).height(40.dp)
                    .then(if (sel) Modifier.shadow(1.dp, RoundedCornerShape(9.dp)).background(GrowthSurface, RoundedCornerShape(9.dp)) else Modifier)
                    .clip(RoundedCornerShape(9.dp)).clickable { onSelect(t) },
                contentAlignment = Alignment.Center,
            ) { Text(t.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (sel) GrowthInk else GrowthMuted) }
        }
    }
}

@Composable
private fun CardBox(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(GrowthSurface).border(1.dp, GrowthOutline, RoundedCornerShape(14.dp)).padding(16.dp),
        content = content,
    )
}

private fun relativeLabel(pct: Int) = when {
    pct < 15 -> "Altta"
    pct > 85 -> "Üstte"
    else -> "Ortada"
}

@Composable
private fun SummaryCard(baby: Baby, tab: GrowthTab, points: List<GPoint>, sex: Sex?, onChart: () -> Unit) {
    val last = points.last()
    val prev = points[points.lastIndex - 1]
    CardBox {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("Son ölçüm", fmtUnit(last.value, tab), "${trShortDate(last.date)} · ${ageText(last.days)}", Modifier.weight(1f))
            Box(Modifier.width(1.dp).fillMaxHeight().background(GrowthOutline))
            Stat(
                "Yaşıtlarına göre", last.pct?.let(::relativeLabel) ?: "—",
                last.pct?.let { if (it in 3..97) "Olağan aralıkta" else "Aralığın dışında" } ?: "Cinsiyet gerekli",
                Modifier.weight(1f),
            )
            Box(Modifier.width(1.dp).fillMaxHeight().background(GrowthOutline))
            val gap = prev.date.daysUntil(last.date).coerceAtLeast(1)
            val delta = last.value - prev.value
            val rate = if (tab == GrowthTab.WEIGHT) " · ~${(delta * 1000 / gap).roundToInt()} g/gün" else ""
            Stat("Son ölçümden beri", fmtDelta(delta, tab), "$gap günde$rate", Modifier.weight(1f))
        }
        last.pct?.let { pct -> PercentileStrip(tab, pct, sex) }
        Text("Aylara göre ${tab.noun}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, modifier = Modifier.padding(top = 14.dp))
        Box(Modifier.padding(top = 6.dp).clickable(onClick = onChart)) {
            GrowthCurve(tab, points, sex, xMaxMonths = summaryRange(points.last()), labelPoints = true)
        }
        ChartLegend(baby.name)
        Text(
            "Noktalar renkli alanın içinde kaldıkça büyüme olağan. Önemli olan tek ölçüm değil, çizginin alanla aynı yönde ilerlemesi. Kaynak: DSÖ (WHO) standartları.",
            fontSize = 13.sp, lineHeight = 19.sp, color = GrowthMuted, modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/** İlk haftalarda eksen haftalık (noktalar üst üste binmesin), sonra aylık. */
private fun summaryRange(last: GPoint): Float =
    if (last.days < 42) ((last.days / 7) + 2) * 7 / 30.44f else ceil(last.months + 0.5f)

@Composable
private fun Stat(label: String, value: String, sub: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, fontSize = 12.sp, color = GrowthMuted, maxLines = 1)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, maxLines = 1)
        Text(sub, fontSize = 12.sp, color = GrowthMuted, maxLines = 2, lineHeight = 16.sp)
    }
}

@Composable
private fun PercentileStrip(tab: GrowthTab, pct: Int, sex: Sex?) {
    val container = MaterialTheme.colorScheme.primaryContainer
    val outline = GrowthOutline
    val ink = GrowthInk
    val surface = GrowthSurface
    Column(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(GrowthSegment).padding(14.dp)) {
        val who = if (sex == Sex.GIRL) "kız" else "erkek"
        Text(
            buildAnnotatedString {
                append("Aynı yaştaki 100 $who bebekten ")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append("yaklaşık $pct'${pctSuffix(pct)} ${tab.more}") }
                append(".")
            },
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp, color = GrowthInk,
        )
        Canvas(Modifier.padding(top = 12.dp).fillMaxWidth().height(28.dp)) {
            val h = 8.dp.toPx(); val top = 10.dp.toPx(); val w = size.width
            val r = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
            drawRoundRect(outline, Offset(0f, top), androidx.compose.ui.geometry.Size(w, h), r)
            drawRect(container, Offset(w * .03f, top), androidx.compose.ui.geometry.Size(w * .94f, h))
            val cx = w * pct / 100f
            drawCircle(surface, 9.dp.toPx(), Offset(cx, top + h / 2))
            drawCircle(ink, 7.5.dp.toPx(), Offset(cx, top + h / 2), style = Stroke(3.dp.toPx()))
        }
        Row(Modifier.fillMaxWidth()) {
            Text(if (tab == GrowthTab.WEIGHT) "Daha hafif" else "Daha küçük", fontSize = 12.sp, color = GrowthMuted, modifier = Modifier.weight(1f))
            Text("Olağan aralık", fontSize = 12.sp, color = GrowthMuted)
            Text(if (tab == GrowthTab.WEIGHT) "Daha ağır" else "Daha büyük", fontSize = 12.sp, color = GrowthMuted, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
    }
}

/** "52'sinden", "40'ından", "3'ünden" — ayrılma hâli + iyelik. */
private fun pctSuffix(n: Int): String {
    val ones = mapOf(0 to "ından", 1 to "inden", 2 to "sinden", 3 to "ünden", 4 to "ünden", 5 to "inden", 6 to "sından", 7 to "sinden", 8 to "inden", 9 to "undan")
    val tens = mapOf(1 to "undan", 2 to "sinden", 3 to "undan", 4 to "ından", 5 to "sinden", 6 to "ından", 7 to "inden", 8 to "inden", 9 to "ından")
    return if (n % 10 != 0) ones.getValue(n % 10) else tens[n / 10] ?: "ünden"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartLegend(name: String) {
    val ink = GrowthInk
    val teal = GrowthTeal
    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LegendItem("$name'${nameSuffix(name)} ölçümleri") { Box(Modifier.size(8.dp).border(2.dp, ink, CircleShape)) }
        LegendItem("Yaşıtlarının olağan aralığı") { Box(Modifier.size(width = 14.dp, height = 10.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.primaryContainer)) }
        LegendItem("Ortalama") {
            Canvas(Modifier.size(width = 14.dp, height = 10.dp)) {
                drawLine(teal, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx())))
            }
        }
    }
}

/** "Bertuğ'un", "Defne'nin", "Ali'nin": iyelik eki. */
private fun nameSuffix(name: String): String {
    val vowels = "aıoueiöü"
    val last = name.lowercase().lastOrNull { it in vowels } ?: 'e'
    val endsVowel = name.lowercase().lastOrNull()?.let { it in vowels } == true
    val v = when (last) { 'a', 'ı' -> "ı"; 'e', 'i' -> "i"; 'o', 'u' -> "u"; else -> "ü" }
    return if (endsVowel) "n$v" + "n" else "$v" + "n"
}

@Composable
private fun LegendItem(text: String, mark: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        mark()
        Text(text, fontSize = 12.sp, color = GrowthMuted)
    }
}

/**
 * Doğru ölçekli büyüme eğrisi: y ekseni değer, x ekseni ay; yeşil alan yaşıtların olağan aralığı (P3–P97),
 * kesikli çizgi ortalama (P50). Dokunulan nokta (selected) vurgulanır.
 */
@Composable
private fun GrowthCurve(
    tab: GrowthTab,
    points: List<GPoint>,
    sex: Sex?,
    xMaxMonths: Float,
    labelPoints: Boolean,
    selected: GPoint? = null,
    onSelect: ((GPoint) -> Unit)? = null,
) {
    val measurer = rememberTextMeasurer()
    val band = MaterialTheme.colorScheme.primaryContainer
    val onBand = MaterialTheme.colorScheme.onPrimaryContainer
    val teal = GrowthTeal
    val ink = GrowthInk
    val muted = GrowthMuted
    val outline = GrowthOutline
    val surface = GrowthSurface
    val visible = points.filter { it.months <= xMaxMonths + 0.01f }
    val reveal = com.berkeozkul.babylog.ui.motion.rememberChartReveal(visible.size)
    // y ölçeği: veriler ve aralık birlikte
    var lo = visible.minOfOrNull { it.value.toFloat() } ?: 0f
    var hi = visible.maxOfOrNull { it.value.toFloat() } ?: 1f
    if (sex != null) {
        for (i in 0..60) { val (l, h) = whoBand(tab.metric, sex, xMaxMonths * i / 60f); lo = minOf(lo, l); hi = maxOf(hi, h) }
    }
    val step = listOf(0.5f, 1f, 2f, 5f, 10f).first { (hi - lo) / it <= 4f }
    val yMin = floor(lo / step) * step
    val yMax = ceil(hi / step) * step
    val monthStep = when { xMaxMonths <= 6f -> 1; xMaxMonths <= 12f -> 2; else -> 4 }
    val desc = "${tab.label} eğrisi; son değer ${fmtUnit(points.last().value, tab)}"
    Canvas(
        Modifier.fillMaxWidth().height(210.dp).semantics { contentDescription = desc }.then(
            if (onSelect != null) Modifier.pointerInput(visible, xMaxMonths) {
                detectTapGestures { pos ->
                    val left = 34.dp.toPx(); val right = size.width - 30.dp.toPx()
                    val nearest = visible.minByOrNull { abs(left + it.months / xMaxMonths * (right - left) - pos.x) }
                    if (nearest != null) onSelect(nearest)
                }
            } else Modifier
        ),
    ) {
        val left = 34.dp.toPx(); val right = size.width - 30.dp.toPx()
        val top = 10.dp.toPx(); val bottom = size.height - 30.dp.toPx()
        fun x(m: Float) = left + m / xMaxMonths * (right - left)
        fun y(v: Float) = bottom - (v - yMin) / (yMax - yMin) * (bottom - top)
        val small = TextStyle(fontSize = 11.sp, color = muted)
        // yatay çizgiler + değer etiketleri
        var v = yMin
        while (v <= yMax + 0.001f) {
            drawLine(outline, Offset(left, y(v)), Offset(right, y(v)), 1.dp.toPx())
            val label = if (step < 1f) growthNumber(v.toDouble()) else v.roundToInt().toString()
            val t = measurer.measure(label, small)
            drawText(t, topLeft = Offset(left - 6.dp.toPx() - t.size.width, y(v) - t.size.height / 2))
            v += step
        }
        // ay etiketleri
        if (xMaxMonths < 1.5f) {
            val weeks = (xMaxMonths * 30.44f / 7f).toInt()
            for (w in 0..weeks) {
                val t = measurer.measure(if (w == 0) "Doğum" else "$w. hf", small)
                drawText(t, topLeft = Offset((x(w * 7 / 30.44f) - t.size.width / 2).coerceIn(0f, size.width - t.size.width), size.height - t.size.height))
            }
        } else {
            var m = 0
            while (m <= xMaxMonths) {
                val t = measurer.measure(if (m == 0) "Doğum" else "$m ay", small)
                drawText(t, topLeft = Offset((x(m.toFloat()) - t.size.width / 2).coerceIn(0f, size.width - t.size.width), size.height - t.size.height))
                m += monthStep
            }
        }
        if (sex != null) {
            // Örnekleme adımı eksen genişliğine göre; son nokta her zaman dahil (bant ve ortalama uç uca kapansın).
            val samples = (0..60).map { xMaxMonths * it / 60f }
            val area = Path()
            samples.forEachIndexed { i, a ->
                val p = Offset(x(a), y(whoBand(tab.metric, sex, a).second))
                if (i == 0) area.moveTo(p.x, p.y) else area.lineTo(p.x, p.y)
            }
            samples.asReversed().forEach { a -> area.lineTo(x(a), y(whoBand(tab.metric, sex, a).first)) }
            area.close()
            drawPath(area, band)
            val med = Path()
            samples.forEachIndexed { i, a ->
                val p = Offset(x(a), y(whoMedian(tab.metric, sex, a)))
                if (i == 0) med.moveTo(p.x, p.y) else med.lineTo(p.x, p.y)
            }
            drawPath(med, teal.copy(alpha = .7f), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))))
            val ort = measurer.measure("Ort.", TextStyle(fontSize = 10.sp, color = teal))
            drawText(ort, topLeft = Offset(right + 4.dp.toPx(), y(whoMedian(tab.metric, sex, xMaxMonths)) - ort.size.height / 2))
            val lm = xMaxMonths * .25f
            val lbl = measurer.measure("Olağan aralık", TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = onBand))
            val (bl, bh) = whoBand(tab.metric, sex, lm)
            val mid = y(whoMedian(tab.metric, sex, lm) + (bh - whoMedian(tab.metric, sex, lm)) * .55f)
            if (bh - bl > 0f) drawText(lbl, topLeft = Offset(x(lm), mid - lbl.size.height / 2))
        }
        if (visible.isNotEmpty()) {
            val line = Path()
            visible.forEachIndexed { i, p -> if (i == 0) line.moveTo(x(p.months), y(p.value.toFloat())) else line.lineTo(x(p.months), y(p.value.toFloat())) }
            drawPath(com.berkeozkul.babylog.ui.motion.partialPath(line, reveal.line), ink, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
            val lastP = visible.last()
            visible.forEachIndexed { pi, p ->
                if (reveal.point(pi) <= 0f) return@forEachIndexed
                val big = p === lastP || p === selected
                val c = Offset(x(p.months), y(p.value.toFloat()))
                if (p === selected) drawLine(ink, Offset(c.x, top), Offset(c.x, bottom), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
                drawCircle(surface, if (big) 5.dp.toPx() else 3.5.dp.toPx(), c)
                drawCircle(ink, if (big) 5.dp.toPx() else 3.5.dp.toPx(), c, style = Stroke(2.dp.toPx()))
            }
            if (labelPoints) {
                // Sondan başlayarak etiketle; birbirine 32dp'den yakın olanları atla.
                var lastX = Float.MAX_VALUE
                visible.asReversed().forEach { p ->
                    val px = x(p.months)
                    if (lastX - px < 32.dp.toPx()) return@forEach
                    val t = measurer.measure(growthNumber(((p.value * 10).roundToInt() / 10.0)), TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ink))
                    drawText(t, topLeft = Offset(px - t.size.width / 2, y(p.value.toFloat()) - 8.dp.toPx() - t.size.height))
                    lastX = px
                }
            }
        }
    }
}

@Composable
private fun SingleCard(tab: GrowthTab, p: GPoint, sex: Sex?) {
    CardBox {
        val title = if (p.days > 0) "İlk ölçüm" else when (tab) { GrowthTab.WEIGHT -> "Doğum kilosu"; GrowthTab.HEIGHT -> "Doğum boyu"; GrowthTab.HEAD -> "Doğumda baş çevresi" }
        Text(title,
            fontSize = 12.sp, color = GrowthMuted)
        Text(
            buildAnnotatedString {
                append(fmtUnit(p.value, tab))
                p.pct?.let { withStyle(SpanStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = GrowthMuted)) { append(" · P$it") } }
            },
            fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk,
        )
        Box(Modifier.padding(top = 12.dp)) { GrowthCurve(tab, listOf(p), sex, xMaxMonths = 4f, labelPoints = false) }
        Text(
            buildAnnotatedString {
                append("Eğrinin çizilmesi için ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("en az iki ölçüm") }
                append(" gerekiyor. İlk kontrolden sonra ölçüm ekleyin.")
            },
            fontSize = 14.sp, lineHeight = 20.sp, color = GrowthInk, modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun MetricEmpty(tab: GrowthTab, onAdd: () -> Unit) {
    CardBox {
        Text("Henüz ${tab.noun} ölçümü yok", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
        Text("Kontrolde ölçülen ${tab.noun} değerini eklediğinizde yaşıtlarıyla karşılaştırırız.", fontSize = 14.sp, lineHeight = 20.sp, color = GrowthMuted, modifier = Modifier.padding(top = 4.dp))
        Text("Ölçüm ekle", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = GrowthTeal, modifier = Modifier.padding(top = 6.dp).clickable(onClick = onAdd).padding(vertical = 10.dp))
    }
}

@Composable
private fun NextMeasureCard(birth: LocalDate?, onAdd: () -> Unit) {
    val today = Repository.today()
    val next = birth?.let { b -> CHECKUP_MONTHS.firstOrNull { b.plus(DatePeriod(months = it)) >= today } }
    val title = next?.let { "Sıradaki ölçüm: $it. ay kontrolü" } ?: "Sıradaki ölçüm: doktor kontrolü"
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cs.primaryContainer)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(GrowthSurface), contentAlignment = Alignment.Center) {
            Icon(BtIcons.Takvim, null, tint = cs.primary, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimaryContainer)
            Text("Kilo, boy ve baş çevresi birlikte", fontSize = 14.sp, color = cs.onPrimaryContainer.copy(alpha = .85f))
        }
        Box(
            Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).background(cs.primary).clickable(onClick = onAdd).padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Ekle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimary) }
    }
}

@Composable
private fun DropWarning(tab: GrowthTab, drop: Pair<Int, Int>, added: Boolean, onQuestion: () -> Unit, onFix: () -> Unit) {
    val warn = GrowthWarning
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GrowthSurface)
            .border(1.5.dp, warn, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(BtIcons.Uyari, null, tint = warn, modifier = Modifier.size(20.dp))
            Text("Eğri iki çizgi aşağı indi", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
        }
        Text(
            "${tab.label} son iki ölçümde P${drop.first}'${pctAblative(drop.first)} P${drop.second}'${pctGenitive(drop.second)} altına geçti. Tek ölçüm yanıltıcı olabilir; tartı farkı da sebep olabilir. Bir sonraki kontrolde doktorunuza gösterin.",
            fontSize = 14.sp, lineHeight = 20.sp, color = GrowthInk, modifier = Modifier.padding(top = 8.dp),
        )
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val cs = MaterialTheme.colorScheme
            Box(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(if (added) cs.primaryContainer else cs.primary)
                    .clickable(enabled = !added, onClick = onQuestion).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text(if (added) "Soru eklendi" else "Doktor sorusu ekle", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (added) cs.onPrimaryContainer else cs.onPrimary) }
            Box(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(GrowthSurface).border(1.dp, GrowthOutline, RoundedCornerShape(10.dp))
                    .clickable(onClick = onFix).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Ölçümü düzelt", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk) }
        }
    }
}

private fun pctAblative(n: Int) = when (n) { 3 -> "ten"; 15 -> "ten"; 50 -> "den"; 85 -> "ten"; 97 -> "den"; else -> "den" }
private fun pctGenitive(n: Int) = when (n) { 3 -> "ün"; 15 -> "in"; 50 -> "nin"; 85 -> "in"; 97 -> "nin"; else -> "in" }

@Composable
private fun ThreeMeasures(entries: List<Growth>, birth: LocalDate?, sex: Sex?, onOpen: (GrowthTab) -> Unit) {
    Column {
        Text("Üç ölçü bir arada", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp))
        GrowthTab.entries.forEach { t ->
            val last = pointsFor(entries, t, birth, sex).lastOrNull()
            Row(
                Modifier.fillMaxWidth().topRule().clickable { onOpen(t) }.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(GrowthSegment), contentAlignment = Alignment.Center) {
                    Icon(when (t) { GrowthTab.WEIGHT -> BtIcons.Kilo; GrowthTab.HEIGHT -> BebekIcons.line(BebekIcons.Growth); GrowthTab.HEAD -> BebekIcons.line(BebekIcons.Baby) }, null, tint = GrowthInk, modifier = Modifier.size(18.dp))
                }
                Text(t.label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = GrowthInk, modifier = Modifier.weight(1f))
                Text(last?.let { fmtUnit(it.value, t) } ?: "—", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
                Text(last?.pct?.let { "P$it" } ?: "", fontSize = 13.sp, color = GrowthMuted, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                Icon(LineIcons.ChevronRight, null, tint = GrowthMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun Modifier.topRule(): Modifier {
    val o = GrowthOutline
    return drawBehind { drawLine(o, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
}

@Composable
private fun HistoryTable(tab: GrowthTab, points: List<GPoint>, onEdit: (Growth) -> Unit) {
    Column {
        Text("Ölçüm geçmişi", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            HeadCell("Tarih · yaş", 1.3f, false); HeadCell(tab.label, 1f, true); HeadCell("Değişim", .9f, true); HeadCell("Pers.", .6f, true)
        }
        val rows = points.asReversed()
        rows.forEachIndexed { i, p ->
            val older = rows.getOrNull(i + 1)
            Row(
                Modifier.fillMaxWidth().topRule().clickable { onEdit(p.row) }.padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1.3f)) {
                    Text(trShortDate(p.date), fontSize = 15.sp, fontWeight = FontWeight.Medium, color = GrowthInk)
                    Text(ageText(p.days), fontSize = 12.sp, color = GrowthMuted)
                }
                Text(fmtUnit(p.value, tab), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                Text(older?.let { fmtDelta(p.value - it.value, tab) } ?: "—", fontSize = 13.sp, color = GrowthMuted, textAlign = TextAlign.End, modifier = Modifier.weight(.9f))
                Text(p.pct?.let { "P$it" } ?: "—", fontSize = 13.sp, color = GrowthInk, textAlign = TextAlign.End, modifier = Modifier.weight(.6f))
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.HeadCell(text: String, w: Float, end: Boolean) {
    Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = GrowthMuted, textAlign = if (end) TextAlign.End else TextAlign.Start, modifier = Modifier.weight(w), maxLines = 1)
}

/** Eğri detayı: dönem seçimi, dokununca değer, ölçüm geçmişi. */
@Composable
private fun GrowthCurvePage(
    baby: Baby, tab: GrowthTab, points: List<GPoint>, sex: Sex?, birth: LocalDate?,
    onBack: () -> Unit, onAdd: () -> Unit, onEdit: (Growth) -> Unit, modifier: Modifier,
) {
    val lastM = points.last().months
    var range by remember(tab) { mutableStateOf(listOf(6, 12, 24).firstOrNull { lastM <= it } ?: 24) }
    var selected by remember(tab) { mutableStateOf<GPoint?>(points.lastOrNull()) }
    LazyColumn(modifier.fillMaxSize().background(GrowthBg), contentPadding = PaddingValues(bottom = 12.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) { Icon(BtIcons.Geri, "Geri", tint = GrowthInk) }
                Text("${tab.label} eğrisi", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, modifier = Modifier.weight(1f))
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onAdd), contentAlignment = Alignment.Center) { Icon(BtIcons.Ekle, "Ölçüm ekle", tint = GrowthInk) }
            }
        }
        item {
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(6, 12, 24).forEach { r ->
                    val sel = r == range
                    val cs = MaterialTheme.colorScheme
                    Box(
                        Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (sel) cs.primaryContainer else GrowthSurface)
                            .border(1.dp, if (sel) cs.primary else GrowthOutline, RoundedCornerShape(18.dp)).clickable { range = r }.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("0–$r ay", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (sel) cs.onPrimaryContainer else GrowthInk) }
                }
            }
        }
        item {
            CardBox(Modifier) {
                val s = selected?.takeIf { it.months <= range }
                Box(Modifier.fillMaxWidth().height(46.dp)) {
                    if (s != null) Column(
                        Modifier.clip(RoundedCornerShape(10.dp)).background(GrowthInk).padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(fmtUnit(s.value, tab), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = GrowthBg)
                        Text("${trShortDate(s.date)} · ${ageText(s.days)}${s.pct?.let { " · P$it" } ?: ""}", fontSize = 12.sp, color = GrowthBg)
                    }
                }
                GrowthCurve(tab, points, sex, xMaxMonths = range.toFloat(), labelPoints = false, selected = s) { selected = it }
                ChartLegend(baby.name)
            }
        }
        item { HistoryTable(tab, points, onEdit) }
    }
}

private val PLACES = listOf("Doktorda", "Evde", "Eczanede")

/** Ölçüm ekle / düzenle: tarih, kilo, boy, baş çevresi, nerede ölçüldü; anlık persentil özeti. */
@Composable
private fun GrowthFormSheet(
    row: Growth?, entries: List<Growth>, birth: LocalDate?, sex: Sex?,
    onDismiss: () -> Unit, onSave: (String, Double?, Double?, Double?, String?) -> Unit, onDelete: (() -> Unit)? = null,
) {
    fun num(d: Double?) = d?.let(::growthNumber) ?: ""
    val key = row?.id ?: -1L
    var date by remember(key) { mutableStateOf(row?.let(::growthDate) ?: Repository.today()) }
    var weight by remember(key) { mutableStateOf(num(row?.weightKg)) }
    var height by remember(key) { mutableStateOf(num(row?.heightCm)) }
    var head by remember(key) { mutableStateOf(num(row?.headCm)) }
    var place by remember(key) { mutableStateOf(row?.place) }
    var pick by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    fun parse(s: String) = s.replace(',', '.').trim().toDoubleOrNull()
    val today = Repository.today()
    DesignSheet(if (row == null) "Yeni ölçüm" else "Ölçümü düzenle", onDismiss) {
        FieldLabel("Tarih", top = 16)
        UnitField(null, {}, "${trLongDate(date)} ${date.year}${if (date == today) " · bugün" else ""}", trailingIcon = true, onClick = { pick = true })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) { FieldLabel("Kilo", top = 16); UnitField(weight, { weight = it }, "kg") }
            Column(Modifier.weight(1f)) { FieldLabel("Boy", top = 16); UnitField(height, { height = it }, "cm") }
        }
        FieldLabel("Baş çevresi", top = 16)
        UnitField(head, { head = it }, "cm")
        FieldLabel("Nerede ölçüldü", top = 16)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PLACES.forEach { p ->
                val sel = place == p
                val cs = MaterialTheme.colorScheme
                Row(
                    Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(if (sel) cs.primaryContainer else GrowthSurface)
                        .border(if (sel) 2.dp else 1.dp, if (sel) cs.primary else GrowthOutline, RoundedCornerShape(10.dp))
                        .clickable { place = if (sel) null else p }.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (sel) Icon(LineIcons.Check, null, tint = cs.onPrimaryContainer, modifier = com.berkeozkul.babylog.ui.motion.popOn(true).size(16.dp))
                    Text(p, fontSize = 15.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, color = if (sel) cs.onPrimaryContainer else GrowthInk)
                }
            }
        }
        // Anlık özet: kilo öncelikli
        val w = parse(weight); val h = parse(height); val hc = parse(head)
        val days = birth?.daysUntil(date)?.coerceAtLeast(0)
        val summary = run {
            val (tab, v) = when { w != null -> GrowthTab.WEIGHT to w; h != null -> GrowthTab.HEIGHT to h; hc != null -> GrowthTab.HEAD to hc; else -> return@run null }
            if (days == null) return@run null
            val pct = sex?.let { whoPercentile(tab.metric, it, days / 30.44f, v.toFloat()) }
            val prev = entries.filter { it.id != row?.id && (growthDate(it) ?: return@filter false) < date }.mapNotNull { e -> e.valueOf(tab)?.let { growthDate(e)!! to it } }.maxByOrNull { it.first }
            buildAnnotatedString {
                append("Bu değerle ${tab.noun} ")
                if (pct != null) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("P$pct") }
                if (prev != null) { append(if (pct != null) ", son ölçümden beri " else "son ölçümden beri "); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(fmtDelta(v - prev.second, tab)) } }
                append(".")
                if (pct != null) append(if (pct in 3..97) " Değer yaşına göre olağan aralıkta." else " Değer olağan aralığın dışında; ölçümü kontrol edin.")
            }.takeIf { pct != null || prev != null }
        }
        if (summary != null) Text(
            summary, fontSize = 13.sp, lineHeight = 19.sp, color = GrowthInk,
            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(GrowthSegment).padding(12.dp),
        )
        // Doğum kilosuna göre %10'dan fazla kayıp: kullanıcıyı uyar
        val bw = birth?.let { b -> entries.filter { it.id != row?.id && it.weightKg != null }.mapNotNull { e -> growthDate(e)?.let { it to e.weightKg!! } }
            .filter { it.first >= b && b.daysUntil(it.first) <= 3 }.minByOrNull { it.first }?.second }
        val loss = if (w != null && bw != null && bw > 0 && date > (birth ?: date)) (bw - w) / bw else null
        if (loss != null && loss > 0.10) {
            val pct = (loss * 1000).toInt().let { "${it / 10},${it % 10}" }
            NoteBox("Bu değer doğum kilosundan (${growthNumber(bw!!)} kg) %$pct daha az. Yenidoğanlarda %10'u aşan kayıp doktor değerlendirmesi gerektirir; ölçümü kontrol edin ve doktorunuza danışın.", warning = true)
        }
        FootNote("Bilmediğiniz alanı boş bırakabilirsiniz.", top = 8)
        PrimaryAction("Kaydet", enabled = w != null || h != null || hc != null) {
            onSave(date.toString() + (row?.date?.drop(10) ?: ""), h, w, hc, place)
        }
        if (onDelete != null) SecondaryAction(if (confirm) "Silmek için tekrar dokunun" else "Ölçümü sil", modifier = Modifier.padding(top = 8.dp)) {
            if (confirm) onDelete() else confirm = true
        }
    }
    if (pick) PastDatePicker(date, { pick = false }) { date = it }
}

/** Ölçümü düzenle (akıştan da açılır). */
@Composable
internal fun GrowthEditSheet(row: Growth, birth: LocalDate?, onDismiss: () -> Unit, onSave: (String, Double?, Double?, Double?, String?) -> Unit, onDelete: () -> Unit) {
    GrowthFormSheet(row, emptyList(), birth, null, onDismiss, onSave, onDelete)
}

/** Birim sonda olan sayı alanı; odakta 2dp ana renk çerçeve. value null ise salt okunur (tarih). */
@Composable
private fun UnitField(value: String?, onChange: (String) -> Unit, unit: String, trailingIcon: Boolean = false, onClick: (() -> Unit)? = null) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
            .border(if (focused) 2.dp else 1.dp, if (focused) cs.primary else c.border, RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (value == null) Text(unit, fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
        else BasicTextField(
            value, { v -> onChange(v.filter { it.isDigit() || it == ',' || it == '.' }) }, singleLine = true,
            interactionSource = interaction,
            textStyle = TextStyle(fontSize = 16.sp, color = c.textStrong),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            cursorBrush = SolidColor(cs.primary), modifier = Modifier.weight(1f),
        )
        if (value != null) Text(unit, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = cs.primary)
        if (trailingIcon) Icon(BtIcons.Takvim, null, tint = cs.primary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun GrowthNoData(onAdd: () -> Unit) {
    val dGrowthBandOuter = GrowthBandOuter
    val dGrowthOutline = GrowthOutline
    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            drawLine(dGrowthOutline, Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx())
            drawLine(dGrowthOutline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            drawRect(dGrowthBandOuter, topLeft = Offset(1f, size.height * .30f), size = androidx.compose.ui.geometry.Size(size.width - 1f, size.height * .50f))
        }
        Text("Henüz ölçüm yok", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, modifier = Modifier.padding(top = 24.dp))
        Text(
            "Doğum kilosu ve boyuyla başlayın. Kontrollerde ölçülen değerleri eklediğinizde DSÖ persentilleriyle karşılaştırırız.",
            fontSize = 16.sp, lineHeight = 23.sp, color = GrowthMuted, modifier = Modifier.padding(top = 8.dp),
        )
        Button(
            onClick = onAdd, modifier = Modifier.padding(top = 20.dp).fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = GrowthTeal, contentColor = LocalBebekColors.current.actionContent),
        ) { Text("Doğum ölçülerini ekle", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        Box(Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onAdd), contentAlignment = Alignment.Center) {
            Text("Bugünkü ölçümü ekle", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = GrowthTeal)
        }
    }
}


private fun latestSize(details: List<String>, kind: String): String? =
    details.firstOrNull { it.startsWith("$kind · ") }?.substringAfter("·")?.trim()

@Composable
private fun Modifier.growthStartDivider(): Modifier = background(GrowthOutline).padding(start = 1.dp).background(GrowthBg)

/** Bedenler · son ölçüme göre: kıyafet, bez, ayakkabı satırları + geçiş tahmini. */
@Composable
private fun GrowthSizes(clothes: String?, diaper: String?, shoe: String?, weightKg: Double?, heights: List<Pair<String, Double>>, onEdit: () -> Unit = {}) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val kg = weightKg?.let { "Kilosu ${kgText(it)} kg" }
    Column(Modifier.padding(bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Bedenler", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, modifier = Modifier.weight(1f))
            Text("Son ölçüme göre", fontSize = 13.sp, color = GrowthMuted)
        }
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(16.dp))) {
            SizeRow(LineIcons.Ruler, "Kıyafet", clothes?.let { "$it${CLOTHES_RANGE[it]?.let { r -> " · $r" }.orEmpty()}" } ?: "Seçilmedi",
                listOfNotNull(kg, clothes?.let { CLOTHES_CM[it] }?.let { "$it cm’ye kadar uyar" }).joinToString(" · ").ifBlank { "Dokunup seçin" },
                muted = clothes == null, first = true, onClick = onEdit)
            SizeRow(LineIcons.Diaper, "Bez", diaper?.let { d -> "${diaperName(d)}${DIAPER_KG[d]?.let { (lo, hi) -> " · ${kgText(lo)}–${kgText(hi)} kg" } ?: (if (d == "YD") " · 3 kg altı" else "")}" } ?: "Seçilmedi",
                listOfNotNull(kg, diaperPosition(diaper, weightKg)).joinToString(" · ").ifBlank { "Dokunup seçin" },
                muted = diaper == null, onClick = onEdit)
            val noShoe = shoe == null || shoe == SHOE_NONE
            SizeRow(LineIcons.Ruler, "Ayakkabı", if (noShoe) SHOE_NONE else "$shoe numara", if (noShoe) "Yürümeye başlayınca önerilir" else "Ayak büyüdükçe güncelleyin",
                muted = noShoe, onClick = onEdit)
            clothesForecast(clothes, heights)?.let { (weeks, next) ->
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                Row(Modifier.fillMaxWidth().background(cs.primaryContainer).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(LineIcons.Info, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(16.dp))
                    Text(androidx.compose.ui.text.buildAnnotatedString {
                        append("Bu hızla ")
                        pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append(weeks); pop()
                        append(" içinde $next kıyafetlere geçer.")
                    }, fontSize = 14.sp, color = cs.onPrimaryContainer, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SizeRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, meta: String, muted: Boolean, first: Boolean = false, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    if (!first) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (muted) GrowthMuted else GrowthInk, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 13.sp, color = GrowthMuted)
            Text(value, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (muted) GrowthMuted else GrowthInk)
            Text(meta, fontSize = 12.sp, color = GrowthMuted)
        }
        Icon(LineIcons.ChevronRight, null, tint = GrowthMuted, modifier = Modifier.size(16.dp))
    }
}

/** Bez kilo sınırına yaklaştı: "Bez numarasını büyütme zamanı" + tek dokunuşla bir üst numara. */
@Composable
private fun DiaperUpgradeCard(current: String, next: String, kg: Double, onUpgrade: () -> Unit) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.5.dp, cs.primary, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(LineIcons.Diaper, null, tint = GrowthInk, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text("Bez numarasını büyütme zamanı", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
            Text("${kgText(kg)} kg · ${diaperName(current).lowercase()}nın üst sınırına yakın", fontSize = 14.sp, color = GrowthMuted)
        }
        Box(Modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).background(cs.primary).clickable(onClick = onUpgrade).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text("$next yap", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimary)
        }
    }
}

private fun diaperName(d: String) = if (d == "YD") "Yenidoğan" else "$d numara"

private fun diaperPosition(d: String?, kg: Double?): String? {
    val (lo, hi) = DIAPER_KG[d] ?: return null
    kg ?: return null
    val f = (kg - lo) / (hi - lo)
    return when { f < 0 -> "aralığın altında"; f < 0.34 -> "aralığın başında"; f < 0.8 -> "aralığın ortasında"; f <= 1 -> "aralığın sonuna yakın"; else -> "aralığın üstünde" }
}

/** Son iki boy ölçümünün hızıyla kıyafetin cm sınırına kaç haftada ulaşılır (yalnızca 8 hafta içindeyse). */
private fun clothesForecast(clothes: String?, heights: List<Pair<String, Double>>): Pair<String, String>? {
    val limit = CLOTHES_CM[clothes] ?: return null
    val next = CLOTHES.getOrNull(CLOTHES.indexOf(clothes) + 1) ?: return null
    val pts = heights.sortedBy { it.first }.takeLast(2).takeIf { it.size == 2 } ?: return null
    val days = runCatching { LocalDate.parse(pts[0].first.take(10)).daysUntil(LocalDate.parse(pts[1].first.take(10))) }.getOrNull()?.takeIf { it > 0 } ?: return null
    val perDay = (pts[1].second - pts[0].second) / days
    if (perDay <= 0) return null
    val weeks = ((limit - pts[1].second) / perDay / 7).takeIf { it in 0.0..8.0 } ?: return null
    val w = weeks.toInt().coerceAtLeast(1)
    return (if (w <= 1) "1–2 hafta" else "$w–${w + 1} hafta") to next
}

// ---------------------------------------------------------------------------- Bedenler

private val CLOTHES = listOf("Prematüre", "Yenidoğan", "0–3 ay", "3–6 ay", "6–9 ay", "9–12 ay", "12–18 ay", "18–24 ay")
/** Etiketteki yaklaşık en uzun boy (cm). Markaya göre değişir. */
private val CLOTHES_CM = mapOf("Prematüre" to 50, "Yenidoğan" to 56, "0–3 ay" to 62, "3–6 ay" to 68, "6–9 ay" to 74, "9–12 ay" to 80, "12–18 ay" to 86, "18–24 ay" to 92)
private val CLOTHES_RANGE = mapOf("Yenidoğan" to "0–1 ay")
private val DIAPER_ORDER = listOf("YD", "1", "2", "3", "4", "5", "6")
private val CLOTHES_TAG = mapOf(
    "0–3 ay" to "62 cm etiket", "3–6 ay" to "68 cm etiket", "6–9 ay" to "74 cm etiket",
    "9–12 ay" to "80 cm etiket", "12–18 ay" to "86 cm etiket", "18–24 ay" to "92 cm etiket",
)
/** Bez numaralarının yaygın kilo aralıkları (kg). Markaya göre değişir. */
private val DIAPER_KG = mapOf("1" to (2.0 to 5.0), "2" to (3.0 to 6.0), "3" to (4.0 to 9.0), "4" to (7.0 to 18.0), "5" to (11.0 to 25.0), "6" to (16.0 to 30.0))
private const val SHOE_NONE = "Henüz gerekmiyor"

private fun diaperNearLimit(diaper: String?, kg: Double?): Boolean {
    val r = DIAPER_KG[diaper] ?: return false
    return kg != null && kg >= r.second - (r.second - r.first) * 0.2
}
/** Kiloya uyan en küçük numara (aralığın son %20'sinde değilse). */
private fun suggestedDiaper(kg: Double?): String? {
    kg ?: return null
    if (kg < 3.0) return "YD"
    return DIAPER_ORDER.drop(1).firstOrNull { d -> DIAPER_KG[d]?.let { (lo, hi) -> kg >= lo && kg < hi - (hi - lo) * 0.2 } == true }
}
private fun kgText(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString().replace('.', ',')

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SizesSheet(clothes: String?, diaper: String?, shoe: String?, weightKg: Double?, repo: Repository, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val c = LocalBebekColors.current
    var cl by remember { mutableStateOf(clothes) }
    var di by remember { mutableStateOf(diaper) }
    var sh by remember { mutableStateOf(shoe ?: SHOE_NONE) }
    var remind by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { remind = repo.getSetting("diaper_size_remind") == "1" }
    DesignSheet("Bedenleri güncelle", onDismiss) {
        FieldLabel("Kıyafet")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CLOTHES.forEach { o -> SizeChip(o, cl == o) { cl = o } }
        }
        FieldLabel("Bez numarası")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DIAPER_ORDER.forEach { d ->
                val sel = di == d
                Column(
                    Modifier.width(72.dp).height(52.dp).clip(RoundedCornerShape(12.dp)).background(if (sel) c.actionContainer else c.surface)
                        .border(if (sel) 2.dp else 1.dp, if (sel) c.action else c.border, RoundedCornerShape(12.dp)).clickable { di = d },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Text(d, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(DIAPER_KG[d]?.let { (lo, hi) -> "${kgText(lo)}–${kgText(hi)} kg" } ?: "<3 kg", fontSize = 11.sp, color = c.textMuted)
                }
            }
        }
        val sug = suggestedDiaper(weightKg)
        if (sug != null && weightKg != null) {
            Text(androidx.compose.ui.text.buildAnnotatedString {
                append("Öneri: ${kgText(weightKg)} kg için ")
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append(diaperName(sug).lowercase()); pop()
                append(". Markadan markaya değişir; sızdırma ya da iz bırakma olursa bir üst numaraya geçin.")
            }, fontSize = 13.sp, lineHeight = 19.sp, color = c.textStrong,
                modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(12.dp))
        }
        FieldLabel("Ayakkabı")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf(SHOE_NONE) + (16..23).map { it.toString() }).forEach { o -> SizeChip(o, sh == o) { sh = o } }
        }
        FieldLabel("Hatırlatma")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Bez değişimi yaklaşınca haber ver", fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
            DesignSwitch(remind) { remind = it }
        }
        PrimaryAction("Kaydet") {
            scope.launch {
                if (cl != null && cl != clothes) repo.addEvent("SIZE", "Kıyafet · $cl")
                if (di != null && di != diaper) repo.addEvent("SIZE", "Bez · $di")
                if (sh != (shoe ?: SHOE_NONE)) repo.addEvent("SIZE", "Ayakkabı · $sh")
                repo.setSetting("diaper_size_remind", if (remind) "1" else "0")
                onDismiss()
            }
        }
    }
}

@Composable
private fun SizeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.textStrong,
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (selected) c.actionContainer else c.surface)
            .border(1.dp, if (selected) c.action else c.border, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp))
}
