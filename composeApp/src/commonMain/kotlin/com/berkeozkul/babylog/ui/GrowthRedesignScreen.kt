package com.berkeozkul.babylog.ui

import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlin.math.max
import kotlin.math.min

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
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.action
private val GrowthBandOuter: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.chartBandOuter
private val GrowthBandInner: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.chartBandInner
private val GrowthMedian: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.chartMedian
private val GrowthWarning: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.warning

private enum class GrowthTab(val label: String) { WEIGHT("Kilo"), HEIGHT("Boy"), HEAD("Baş çevresi") }

@Composable
fun GrowthRedesignScreen(repo: Repository, baby: Baby, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val entries by repo.growth().collectAsState(initial = emptyList())
    val sizes by repo.eventsOfType("SIZE", 60).collectAsState(initial = emptyList())
    var selected by remember { mutableStateOf(GrowthTab.WEIGHT) }
    var showSheet by remember { mutableStateOf(false) }
    var editRow by remember { mutableStateOf<Growth?>(null) }
    var tableOpen by remember { mutableStateOf(false) }
    val birth = remember(baby.birthDate) { runCatching { LocalDate.parse(baby.birthDate) }.getOrNull() }
    val sex = when (baby.gender) { "BOY" -> Sex.BOY; "GIRL" -> Sex.GIRL; else -> null }
    if (tableOpen) {
        GrowthTablePage(entries, birth, sex, onBack = { tableOpen = false }, onEdit = { editRow = it }, modifier = modifier)
        editRow?.let { r -> GrowthEditSheet(r, birth, onDismiss = { editRow = null },
            onSave = { d, h, w -> scope.launch { repo.updateGrowth(r.id, d, h, w); editRow = null } },
            onDelete = { scope.launch { repo.deleteGrowth(r.id); editRow = null } }) }
        return
    }
    fun ageMonths(date: String): Float? {
        val measured = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
        return birth?.daysUntil(measured)?.div(30.44f)
    }
    val metric = if (selected == GrowthTab.HEIGHT) GrowthMetric.HEIGHT else GrowthMetric.WEIGHT
    val points = entries.mapNotNull { row ->
        val age = ageMonths(row.date) ?: return@mapNotNull null
        val value = if (selected == GrowthTab.HEIGHT) row.heightCm else row.weightKg
        value?.let { age to it.toFloat() }
    }
    val latest = entries.lastOrNull()

    LazyColumn(
        modifier.fillMaxSize().background(GrowthBg),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            TabTopBar(repo, baby, "Büyüme", meta = latest?.let { l ->
                runCatching { LocalDate.parse(l.date) }.getOrNull()?.let { d -> { TopBarMeta("Son ölçüm ${trShortDate(d)}") } }
            })
        }
        if (entries.isNotEmpty()) item {
            Row(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp))
                    .background(LocalBebekColors.current.surface).border(1.dp, LocalBebekColors.current.border, RoundedCornerShape(10.dp))
                    .clickable { showSheet = true },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(BtIcons.Ekle, null, tint = GrowthInk, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ölçüm ekle", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
            }
        }
        if (entries.isEmpty()) {
            item { GrowthNoData(onAdd = { showSheet = true }) }
        } else {
            item { GrowthLatest(latest, sex, birth) }
            item { GrowthTabs(selected) { selected = it } }
            item {
                when {
                    selected == GrowthTab.HEAD -> GrowthMetricEmpty("Baş çevresi kaydı", "Baş çevresi desteği sonraki veri modeli güncellemesinde eklenecek.")
                    points.size < 4 -> GrowthMetricEmpty("${points.size} ölçüm var", "Eğilim grafiği 4 ölçümden sonra gösterilir; daha az noktayla çizgi yanıltıcı olabilir.")
                    else -> GrowthPercentileChart(points, metric, sex, baby.name)
                }
            }
            if (selected != GrowthTab.HEAD && points.size >= 4) {
                item { GrowthTrend(points, selected) }
            }
            item { GrowthMeasurements(entries, birth, onTable = { tableOpen = true }, onEdit = { editRow = it }) }
            item {
                GrowthSizes(
                    clothes = latestSize(sizes.mapNotNull { it.detail }, "Kıyafet"),
                    diaper = latestSize(sizes.mapNotNull { it.detail }, "Bez"),
                    shoe = latestSize(sizes.mapNotNull { it.detail }, "Ayakkabı"),
                    onEdit = { showSheet = true },
                )
            }
        }
    }

    editRow?.let { r -> GrowthEditSheet(r, birth, onDismiss = { editRow = null },
        onSave = { d, h, w -> scope.launch { repo.updateGrowth(r.id, d, h, w); editRow = null } },
        onDelete = { scope.launch { repo.deleteGrowth(r.id); editRow = null } }) }
    if (showSheet) {
        GrowthBottomSheet(
            onDismiss = { showSheet = false },
            onSave = { height, weight, d -> scope.launch { repo.addGrowth(height, weight, d); showSheet = false } },
            onSaveDetails = { detail -> scope.launch { repo.addEvent("SIZE", detail) } },
        )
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
private fun GrowthHeader(baby: Baby, birth: LocalDate?, showAdd: Boolean, onAdd: () -> Unit) {
    val days = birth?.daysUntil(Repository.today())?.coerceAtLeast(0)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(
                days?.let { "${baby.name} · ${it / 30} ay ${it % 30} gün" } ?: baby.name,
                fontSize = 13.sp, fontWeight = FontWeight.Medium, color = GrowthMuted,
            )
            Text("Büyüme", fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, modifier = Modifier.padding(top = 4.dp))
        }
        if (showAdd) {
            Button(
                onClick = onAdd,
                modifier = Modifier.height(44.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GrowthTeal, contentColor = LocalBebekColors.current.actionContent),
            ) { Text("Ölçüm ekle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun GrowthLatest(latest: Growth?, sex: Sex?, birth: LocalDate?) {
    val dGrowthOutline = GrowthOutline
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(IntrinsicSize.Min).drawBehind {
            drawLine(dGrowthOutline, Offset(0f, 0.5f), Offset(size.width, 0.5f), 1.dp.toPx())
            drawLine(dGrowthOutline, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
        }) {
        LatestMetric("KİLO", latest?.date, latest?.weightKg, "kg", latest, sex, birth, GrowthMetric.WEIGHT, Modifier.weight(1f))
        LatestMetric("BOY", latest?.date, latest?.heightCm, "cm", latest, sex, birth, GrowthMetric.HEIGHT, Modifier.weight(1f).growthStartDivider())
    }
}

@Composable
private fun Modifier.growthStartDivider(): Modifier = background(GrowthOutline).padding(start = 1.dp).background(GrowthBg)

@Composable
private fun LatestMetric(label: String, date: String?, value: Double?, unit: String, row: Growth?, sex: Sex?, birth: LocalDate?, metric: GrowthMetric, modifier: Modifier) {
    val age = row?.date?.let { d -> runCatching { LocalDate.parse(d) }.getOrNull() }?.let { measured -> birth?.daysUntil(measured)?.div(30.44f) }
    val percentile = if (value != null && sex != null && age != null) whoPercentile(metric, sex, age, value.toFloat()) else null
    Column(modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
        Text("$label${date?.let { " · ${trShortDateTime(it)}" }.orEmpty()}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = GrowthMuted, maxLines = 1)
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
            Text(value?.let(::growthNumber) ?: "—", fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
            if (value != null) Text(unit, fontSize = 15.sp, color = GrowthMuted, modifier = Modifier.padding(start = 4.dp, bottom = 3.dp))
        }
        Text(percentile?.let { "~$it. persentil" } ?: "Persentil hesaplanmadı", fontSize = 13.sp, color = GrowthMuted)
    }
}

private fun growthNumber(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString().replace('.', ',')

@Composable
private fun GrowthTabs(selected: GrowthTab, onSelect: (GrowthTab) -> Unit) {
    Row(Modifier.padding(horizontal = 20.dp, vertical = 20.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(GrowthSegment).padding(4.dp)) {
        GrowthTab.entries.forEach { tab ->
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(7.dp))
                    .then(if (selected == tab) Modifier.background(GrowthSurface).border(1.dp, GrowthOutline, RoundedCornerShape(7.dp)) else Modifier)
                    .clickable { onSelect(tab) },
                contentAlignment = Alignment.Center,
            ) { Text(tab.label, fontSize = 14.sp, fontWeight = if (selected == tab) FontWeight.SemiBold else FontWeight.Normal, color = if (selected == tab) GrowthInk else GrowthMuted) }
        }
    }
}

@Composable
private fun GrowthMetricEmpty(title: String, message: String) {
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().border(1.dp, GrowthOutline, RoundedCornerShape(10.dp)).padding(18.dp)) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk)
        Text(message, fontSize = 14.sp, lineHeight = 20.sp, color = GrowthMuted, modifier = Modifier.padding(top = 5.dp))
    }
}

@Composable
private fun GrowthPercentileChart(points: List<Pair<Float, Float>>, metric: GrowthMetric, sex: Sex?, babyName: String) {
    val dGrowthBandInner = GrowthBandInner
    val dGrowthBandOuter = GrowthBandOuter
    val dGrowthInk = GrowthInk
    val dGrowthMedian = GrowthMedian
    val dGrowthOutline = GrowthOutline
    val dGrowthSurface = GrowthSurface
    val dGrowthTeal = GrowthTeal
    val unit = if (metric == GrowthMetric.WEIGHT) "kg" else "cm"
    Column(Modifier.padding(horizontal = 20.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(256.dp).semantics {
                contentDescription = "$babyName için ${if (metric == GrowthMetric.WEIGHT) "kilo" else "boy"} büyüme grafiği; son değer ${growthNumber(points.last().second.toDouble())} $unit"
            },
        ) {
            val left = 38.dp.toPx()
            val right = size.width - 32.dp.toPx()
            val top = 12.dp.toPx()
            val bottom = size.height - 28.dp.toPx()
            val xMin = 0f
            val xMax = max(6f, points.maxOf { it.first } + 1f)
            var yMin = points.minOf { it.second }
            var yMax = points.maxOf { it.second }
            if (sex != null) {
                var age = xMin
                while (age <= xMax) {
                    val band = whoBand(metric, sex, age)
                    yMin = min(yMin, band.first)
                    yMax = max(yMax, band.second)
                    age += .5f
                }
            }
            val range = (yMax - yMin).takeIf { it > 0f } ?: 1f
            yMin -= range * .12f
            yMax += range * .12f
            fun x(age: Float) = left + (age - xMin) / (xMax - xMin) * (right - left)
            fun y(value: Float) = bottom - (value - yMin) / (yMax - yMin) * (bottom - top)

            repeat(5) { index ->
                val yy = top + (bottom - top) * index / 4f
                drawLine(dGrowthOutline, Offset(left, yy), Offset(right, yy), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 7f)))
            }
            if (sex != null) {
                fun bandPath(inner: Boolean): Path {
                    val result = Path()
                    var age = xMin
                    var first = true
                    while (age <= xMax) {
                        val (lo, hi) = whoBand(metric, sex, age)
                        val center = whoMedian(metric, sex, age)
                        val upper = if (inner) center + (hi - center) * .58f else hi
                        if (first) { result.moveTo(x(age), y(upper)); first = false } else result.lineTo(x(age), y(upper))
                        age += .5f
                    }
                    age = xMax
                    while (age >= xMin) {
                        val (lo, hi) = whoBand(metric, sex, age)
                        val center = whoMedian(metric, sex, age)
                        val lower = if (inner) center - (center - lo) * .58f else lo
                        result.lineTo(x(age), y(lower))
                        age -= .5f
                    }
                    result.close()
                    return result
                }
                drawPath(bandPath(false), dGrowthBandOuter)
                drawPath(bandPath(true), dGrowthBandInner)
                val median = Path()
                var age = xMin
                while (age <= xMax) {
                    val px = x(age); val py = y(whoMedian(metric, sex, age))
                    if (age == xMin) median.moveTo(px, py) else median.lineTo(px, py)
                    age += .5f
                }
                drawPath(median, dGrowthMedian, style = Stroke(1.25.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
            }
            drawLine(dGrowthOutline, Offset(left, bottom), Offset(right, bottom), 1.dp.toPx())
            val line = Path()
            points.forEachIndexed { index, point -> if (index == 0) line.moveTo(x(point.first), y(point.second)) else line.lineTo(x(point.first), y(point.second)) }
            drawPath(line, dGrowthInk, style = Stroke(2.5.dp.toPx()))
            points.forEach { point ->
                drawCircle(dGrowthSurface, 4.dp.toPx(), Offset(x(point.first), y(point.second)))
                drawCircle(dGrowthInk, 4.dp.toPx(), Offset(x(point.first), y(point.second)), style = Stroke(1.5.dp.toPx()))
            }
            val last = points.last()
            drawLine(dGrowthTeal, Offset(x(last.first), y(last.second)), Offset(x(last.first), bottom), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f)))
            drawCircle(dGrowthTeal, 6.dp.toPx(), Offset(x(last.first), y(last.second)))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
            LegendLine(GrowthInk, false, babyName)
            LegendLine(GrowthMedian, true, "DSÖ ortanca (P50)")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 7.dp)) {
            LegendBand(GrowthBandInner, "P15–P85")
            LegendBand(GrowthBandOuter, "P3–P97")
        }
    }
}

@Composable
private fun LegendLine(color: Color, dashed: Boolean, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.width(18.dp).height(8.dp)) {
            drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx(), pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6f, 5f)) else null)
        }
        Text(label, fontSize = 12.sp, color = GrowthMuted, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun LegendBand(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 14.dp, height = 10.dp).background(color).border(1.dp, GrowthOutline))
        Text(label, fontSize = 12.sp, color = GrowthMuted, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun GrowthTrend(points: List<Pair<Float, Float>>, tab: GrowthTab) {
    val last = points.last().second
    val previous = points[points.lastIndex - 1].second
    val delta = last - previous
    val unit = if (tab == GrowthTab.WEIGHT) "kg" else "cm"
    Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(
            "Son iki ölçüm arasında ${if (delta >= 0) "${growthNumber(delta.toDouble())} $unit artış" else "${growthNumber((-delta).toDouble())} $unit azalış"} kaydedildi.",
            fontSize = 16.sp, lineHeight = 23.sp, color = GrowthInk,
        )
        Text("Persentiller DSÖ çocuk büyüme standartlarına göre yaklaşıktır. Yorumlamayı doktorunuzla yapın.", fontSize = 13.sp, lineHeight = 19.sp, color = GrowthMuted, modifier = Modifier.padding(top = 7.dp))
    }
}

@Composable
private fun GrowthMeasurements(entries: List<Growth>, birth: LocalDate?, onTable: () -> Unit, onEdit: (Growth) -> Unit) {
    Column(Modifier.padding(top = 4.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Ölçümler", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, modifier = Modifier.weight(1f))
            Text("Tablo görünümü", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = GrowthTeal, modifier = Modifier.clickable(onClick = onTable).padding(vertical = 14.dp, horizontal = 4.dp))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            TableCell("Tarih", Modifier.weight(1.15f), header = true)
            TableCell("Yaş", Modifier.weight(.85f), header = true)
            TableCell("Kilo", Modifier.weight(.8f), header = true, end = true)
            TableCell("Boy", Modifier.weight(.8f), header = true, end = true)
        }
        if (entries.isEmpty()) {
            Text("Henüz ölçüm eklenmedi.", fontSize = 14.sp, color = GrowthMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp))
        } else {
            entries.asReversed().take(8).forEach { row ->
                val measured = runCatching { LocalDate.parse(row.date) }.getOrNull()
                val days = if (birth != null && measured != null) birth.daysUntil(measured).coerceAtLeast(0) else null
                Row(Modifier.fillMaxWidth().growthTopDivider().clickable { onEdit(row) }.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    TableCell(trShortDateTime(row.date), Modifier.weight(1.15f))
                    TableCell(days?.let { if (it < 30) "$it gün" else "${it / 30}a ${it % 30}g" } ?: "—", Modifier.weight(.85f), muted = true)
                    TableCell(row.weightKg?.let(::growthNumber) ?: "—", Modifier.weight(.8f), end = true)
                    TableCell(row.heightCm?.let(::growthNumber) ?: "—", Modifier.weight(.8f), end = true)
                }
            }
        }
    }
}

@Composable
private fun Modifier.growthTopDivider(): Modifier = background(GrowthOutline).padding(top = 1.dp).background(GrowthBg)

@Composable
private fun TableCell(text: String, modifier: Modifier, header: Boolean = false, muted: Boolean = false, end: Boolean = false) {
    Text(
        text,
        fontSize = if (header) 12.sp else 14.sp,
        fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
        color = if (header || muted) GrowthMuted else GrowthInk,
        modifier = modifier,
        textAlign = if (end) androidx.compose.ui.text.style.TextAlign.End else androidx.compose.ui.text.style.TextAlign.Start,
        maxLines = 1,
    )
}

@Composable
private fun GrowthSizes(clothes: String?, diaper: String?, shoe: String?, onEdit: () -> Unit = {}) {
    val dGrowthOutline = GrowthOutline
    Column(Modifier.padding(top = 24.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Bedenler", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
            Text("Güncelle", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = GrowthTeal, modifier = Modifier.clickable(onClick = onEdit).padding(vertical = 12.dp, horizontal = 4.dp))
        }
        Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(IntrinsicSize.Min).drawBehind {
            drawLine(dGrowthOutline, Offset(0f, 0.5f), Offset(size.width, 0.5f), 1.dp.toPx())
            drawLine(dGrowthOutline, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
        }) {
            SizeMetric("KIYAFET", clothes ?: "—", if (clothes == null) "Kayıt yok" else "Güncel", Modifier.weight(1f))
            SizeMetric("BEZ", diaper?.let { "$it numara" } ?: "—", if (diaper == null) "Kayıt yok" else "Güncel", Modifier.weight(1f).growthStartDivider(), warning = diaper == "3")
            SizeMetric("AYAKKABI", shoe ?: "—", if (shoe == null) "Gerekmiyor" else "Güncel", Modifier.weight(1f).growthStartDivider())
        }
    }
}

@Composable
private fun SizeMetric(label: String, value: String, meta: String, modifier: Modifier, warning: Boolean = false) {
    Column(modifier.padding(10.dp)) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = GrowthMuted, maxLines = 1)
        Text(value, fontSize = if (value.length > 8) 15.sp else 17.sp, fontWeight = FontWeight.SemiBold, color = GrowthInk, modifier = Modifier.padding(top = 3.dp), maxLines = 1)
        Text(if (warning) "Sınıra yakın" else meta, fontSize = 12.sp, color = if (warning) GrowthWarning else GrowthMuted, modifier = Modifier.padding(top = 2.dp), maxLines = 1)
    }
}


private fun ageLabel(birth: LocalDate?, date: String): String {
    val measured = runCatching { LocalDate.parse(date) }.getOrNull() ?: return "—"
    val days = birth?.daysUntil(measured)?.coerceAtLeast(0) ?: return "—"
    return if (days < 30) "$days gün" else "${days / 30} ay ${days % 30} gün"
}

/** Tüm ölçümler: tarih, yaş, kilo, boy ve persentil; satıra dokununca düzenlenir. */
@Composable
private fun GrowthTablePage(entries: List<Growth>, birth: LocalDate?, sex: Sex?, onBack: () -> Unit, onEdit: (Growth) -> Unit, modifier: Modifier) {
    val c = LocalBebekColors.current
    DetailPage("Ölçüm tablosu", onBack, modifier, subtitle = "${entries.size} ölçüm · düzenlemek için dokunun") {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
            TableCell("Tarih", Modifier.weight(1f), header = true)
            TableCell("Yaş", Modifier.weight(1.1f), header = true)
            TableCell("Kilo", Modifier.weight(.9f), header = true, end = true)
            TableCell("Boy", Modifier.weight(.9f), header = true, end = true)
        }
        entries.asReversed().forEach { row ->
            val measured = runCatching { LocalDate.parse(row.date) }.getOrNull()
            val age = if (birth != null && measured != null) birth.daysUntil(measured).coerceAtLeast(0) / 30.44f else null
            fun pct(metric: GrowthMetric, v: Double?) = if (v == null || age == null || sex == null) null
                else runCatching { com.berkeozkul.babylog.model.whoPercentile(metric, sex, age, v.toFloat()) }.getOrNull()
            Column(Modifier.fillMaxWidth().growthTopDivider().clickable { onEdit(row) }.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Row {
                    TableCell(trShortDateTime(row.date), Modifier.weight(1f))
                    TableCell(ageLabel(birth, row.date), Modifier.weight(1.1f), muted = true)
                    TableCell(row.weightKg?.let { "${growthNumber(it)} kg" } ?: "—", Modifier.weight(.9f), end = true)
                    TableCell(row.heightCm?.let { "${growthNumber(it)} cm" } ?: "—", Modifier.weight(.9f), end = true)
                }
                val pw = pct(GrowthMetric.WEIGHT, row.weightKg); val ph = pct(GrowthMetric.HEIGHT, row.heightCm)
                if (pw != null || ph != null) Row(Modifier.padding(top = 2.dp)) {
                    Spacer(Modifier.weight(2.1f))
                    TableCell(pw?.let { "~$it. p" } ?: "", Modifier.weight(.9f), muted = true, end = true)
                    TableCell(ph?.let { "~$it. p" } ?: "", Modifier.weight(.9f), muted = true, end = true)
                }
            }
        }
        FootNote("Persentiller DSÖ büyüme eğrilerine göre yaklaşıktır.")
    }
}

/** Ölçümü düzenle: tarih, kilo, boy; sil. */
@Composable
internal fun GrowthEditSheet(row: Growth, birth: LocalDate?, onDismiss: () -> Unit, onSave: (String, Double?, Double?) -> Unit, onDelete: () -> Unit) {
    fun num(d: Double?) = d?.let(::growthNumber) ?: ""
    var date by remember(row.id) { mutableStateOf(runCatching { LocalDate.parse(row.date.take(10)) }.getOrNull() ?: Repository.today()) }
    var weight by remember(row.id) { mutableStateOf(num(row.weightKg)) }
    var height by remember(row.id) { mutableStateOf(num(row.heightCm)) }
    var pick by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    fun parse(s: String) = s.replace(',', '.').trim().toDoubleOrNull()
    DesignSheet("Ölçümü düzenle", onDismiss, subtitle = ageLabel(birth, date.toString())) {
        FieldLabel("Tarih")
        TimeField(trLongDate(date) + " " + date.year) { pick = true }
        FieldLabel("Kilo (kg)")
        DecimalInput(weight, { weight = it }, "örn. 3,45")
        FieldLabel("Boy (cm)")
        DecimalInput(height, { height = it }, "örn. 50,5")
        PrimaryAction("Kaydet", enabled = parse(weight) != null || parse(height) != null) {
            onSave(date.toString() + row.date.drop(10), parse(height), parse(weight))
        }
        SecondaryAction(if (confirm) "Silmek için tekrar dokunun" else "Ölçümü sil", modifier = Modifier.padding(top = 8.dp)) {
            if (confirm) onDelete() else confirm = true
        }
    }
    if (pick) PastDatePicker(date, { pick = false }) { date = it }
}

@Composable
private fun DecimalInput(value: String, onChange: (String) -> Unit, placeholder: String) {
    val c = LocalBebekColors.current
    Box(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Text(placeholder, fontSize = 16.sp, color = c.textMuted)
        androidx.compose.foundation.text.BasicTextField(
            value, { v -> onChange(v.filter { it.isDigit() || it == ',' || it == '.' }) }, singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, color = c.textStrong),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(c.action), modifier = Modifier.fillMaxWidth(),
        )
    }
}
