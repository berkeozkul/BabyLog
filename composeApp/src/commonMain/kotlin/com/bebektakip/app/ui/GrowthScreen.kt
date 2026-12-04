package com.bebektakip.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bebektakip.app.data.Repository
import com.bebektakip.app.db.Baby
import com.bebektakip.app.model.GrowthMetric
import com.bebektakip.app.model.Sex
import com.bebektakip.app.model.whoBand
import com.bebektakip.app.model.whoMedian
import com.bebektakip.app.model.whoPercentile
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlin.math.max
import kotlin.math.min

private fun sexOf(baby: Baby): Sex? = when (baby.gender) {
    "BOY" -> Sex.BOY
    "GIRL" -> Sex.GIRL
    else -> null
}

@Composable
fun GrowthScreen(repo: Repository, baby: Baby, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val entries by repo.growth().collectAsState(initial = emptyList())
    var showDialog by remember { mutableStateOf(false) }

    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()
    val sex = sexOf(baby)

    fun ageAt(dateStr: String): Float? {
        val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return null
        val b = birth ?: return null
        return b.daysUntil(date) / 30.44f
    }

    val weightPoints = entries.mapNotNull { g ->
        val age = ageAt(g.date) ?: return@mapNotNull null
        g.weightKg?.let { age to it.toFloat() }
    }
    val heightPoints = entries.mapNotNull { g ->
        val age = ageAt(g.date) ?: return@mapNotNull null
        g.heightCm?.let { age to it.toFloat() }
    }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(HeaderGradient)
                ) {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
                        Text(
                            "Büyüme",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        val latest = entries.lastOrNull()
                        Text(
                            if (latest != null) {
                                buildList {
                                    latest.heightCm?.let { add("Boy ${trim(it)} cm") }
                                    latest.weightKg?.let { add("Kilo ${trim(it)} kg") }
                                }.joinToString(" · ") + "  (son ölçüm ${latest.date})"
                            } else "İlk ölçümü ekleyerek başla",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // ---- Beden takibi ----
            item { SizeCard(repo) }

            if (sex == null && entries.isNotEmpty()) {
                item {
                    Card(
                        Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Text(
                            "Profilde cinsiyet seçildiğinde grafiklere DSÖ persentil bandı eklenir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (weightPoints.isNotEmpty()) {
                item {
                    ChartCard(
                        title = "Kilo (kg)",
                        icon = Icons.Filled.MonitorWeight,
                        points = weightPoints,
                        metric = GrowthMetric.WEIGHT,
                        sex = sex,
                        color = BebekColors.SleepFg,
                        bg = BebekColors.SleepBg
                    )
                }
            }
            if (heightPoints.isNotEmpty()) {
                item {
                    ChartCard(
                        title = "Boy (cm)",
                        icon = Icons.Filled.Straighten,
                        points = heightPoints,
                        metric = GrowthMetric.HEIGHT,
                        sex = sex,
                        color = BebekColors.DiaperFg,
                        bg = BebekColors.DiaperBg
                    )
                }
            }

            if (entries.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.MonitorWeight,
                        title = "İlk ölçümü ekleyin",
                        message = "Boy ve kilo kayıtları burada gelişim grafiğine dönüşür. Sağ alttaki + düğmesiyle başlayın.",
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            } else {
                item {
                    Text(
                        "Ölçümler",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
            items(entries.reversed(), key = { it.id }) { g ->
                Card(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(BebekColors.WakeBg),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.MonitorWeight, contentDescription = null, tint = BebekColors.FeedFg) }
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                g.date,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val age = ageAt(g.date)
                            val parts = buildList {
                                g.heightCm?.let { h ->
                                    var s = "Boy: ${trim(h)} cm"
                                    if (sex != null && age != null) {
                                        s += " (P${whoPercentile(GrowthMetric.HEIGHT, sex, age, h.toFloat())})"
                                    }
                                    add(s)
                                }
                                g.weightKg?.let { w ->
                                    var s = "Kilo: ${trim(w)} kg"
                                    if (sex != null && age != null) {
                                        s += " (P${whoPercentile(GrowthMetric.WEIGHT, sex, age, w.toFloat())})"
                                    }
                                    add(s)
                                }
                            }
                            Text(
                                parts.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { scope.launch { repo.deleteGrowth(g.id) } }) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = "Sil",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (sex != null && entries.isNotEmpty()) {
                item {
                    Text(
                        "Gölgeli bant: DSÖ P3–P97 aralığı (yaklaşık) · kesikli çizgi: medyan. Bilgilendirme amaçlıdır.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showDialog = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Ölçüm ekle")
        }
    }

    if (showDialog) {
        GrowthBottomSheet(
            onDismiss = { showDialog = false },
            onSave = { h, w ->
                scope.launch {
                    repo.addGrowth(h, w)
                    showDialog = false
                }
            }
        )
    }
}

private fun trim(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

@Composable
private fun ChartCard(
    title: String,
    icon: ImageVector,
    points: List<Pair<Float, Float>>,
    metric: GrowthMetric,
    sex: Sex?,
    color: Color,
    bg: Color,
) {
    Card(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(bg),
                    contentAlignment = Alignment.Center
                ) { Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp)) }
                Spacer(Modifier.size(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                val last = points.lastOrNull()
                if (last != null && sex != null) {
                    val p = whoPercentile(metric, sex, last.first, last.second)
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            "~P$p",
                            style = MaterialTheme.typography.labelLarge,
                            color = color,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            WhoChart(points, metric, sex, color)
        }
    }
}

@Composable
private fun WhoChart(
    points: List<Pair<Float, Float>>,
    metric: GrowthMetric,
    sex: Sex?,
    color: Color,
) {
    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        val ages = points.map { it.first }
        val xMin = max(0f, (ages.minOrNull() ?: 0f) - 1f)
        val xMax = min(24f, max((ages.maxOrNull() ?: 0f) + 2f, xMin + 4f))

        // Y aralığı: veri + (varsa) bant
        var yMin = points.minOf { it.second }
        var yMax = points.maxOf { it.second }
        if (sex != null) {
            var a = xMin
            while (a <= xMax) {
                val (lo, hi) = whoBand(metric, sex, a)
                yMin = min(yMin, lo)
                yMax = max(yMax, hi)
                a += 0.5f
            }
        }
        val pad = (yMax - yMin).takeIf { it > 0 } ?: 1f
        yMin -= pad * 0.08f
        yMax += pad * 0.08f

        fun px(age: Float) = (age - xMin) / (xMax - xMin) * size.width
        fun py(v: Float) = size.height - (v - yMin) / (yMax - yMin) * size.height

        // Yatay kılavuz çizgileri
        for (frac in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            val y = size.height * frac
            drawLine(
                color.copy(alpha = 0.10f),
                Offset(0f, y),
                Offset(size.width, y),
                strokeWidth = 2f
            )
        }

        // DSÖ bandı + medyan
        if (sex != null) {
            val step = 0.5f
            val bandPath = Path()
            var a = xMin
            var first = true
            while (a <= xMax) {
                val (_, hi) = whoBand(metric, sex, a)
                if (first) { bandPath.moveTo(px(a), py(hi)); first = false }
                else bandPath.lineTo(px(a), py(hi))
                a += step
            }
            a = min(a - step, xMax)
            while (a >= xMin) {
                val (lo, _) = whoBand(metric, sex, a)
                bandPath.lineTo(px(a), py(lo))
                a -= step
            }
            bandPath.close()
            drawPath(bandPath, color.copy(alpha = 0.10f))

            val medianPath = Path()
            a = xMin
            first = true
            while (a <= xMax) {
                val m = whoMedian(metric, sex, a)
                if (first) { medianPath.moveTo(px(a), py(m)); first = false }
                else medianPath.lineTo(px(a), py(m))
                a += step
            }
            drawPath(
                medianPath,
                color.copy(alpha = 0.45f),
                style = Stroke(
                    width = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                )
            )
        }

        // Ölçüm çizgisi
        if (points.size >= 2) {
            val linePath = Path().apply {
                moveTo(px(points.first().first), py(points.first().second))
                points.drop(1).forEach { lineTo(px(it.first), py(it.second)) }
            }
            drawPath(linePath, color, style = Stroke(width = 6f, cap = StrokeCap.Round))
        }

        // Noktalar
        points.forEach { (age, v) ->
            drawCircle(Color.White, radius = 9f, center = Offset(px(age), py(v)))
            drawCircle(color, radius = 6f, center = Offset(px(age), py(v)))
        }
    }
}

// ---------------------------------------------------------------- Beden takibi

private val CLOTHES_SIZES = listOf("0-3 ay", "3-6 ay", "6-9 ay", "9-12 ay", "12-18 ay", "18-24 ay", "2 yaş", "3 yaş")
private val DIAPER_SIZES = listOf("1", "2", "3", "4", "5", "6")
private val SHOE_SIZES = (16..27).map { it.toString() }

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@androidx.compose.runtime.Composable
private fun SizeCard(repo: Repository) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val sizes by repo.eventsOfType("SIZE", 60).collectAsState(initial = emptyList())

    // Her tür için en güncel değer (detail formatı: "Kıyafet · 6-9 ay")
    fun current(kind: String): String? = sizes
        .firstOrNull { it.detail?.startsWith("$kind · ") == true }
        ?.detail?.substringAfter("· ")?.trim()

    fun set(kind: String, value: String) {
        scope.launch { repo.addEvent("SIZE", "$kind · $value") }
    }

    androidx.compose.material3.Card(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Beden", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            SizeRow("👕 Kıyafet", CLOTHES_SIZES, current("Kıyafet")) { set("Kıyafet", it) }
            SizeRow("🧷 Bez", DIAPER_SIZES, current("Bez")) { set("Bez", it) }
            SizeRow("👟 Ayakkabı", SHOE_SIZES, current("Ayakkabı")) { set("Ayakkabı", it) }
            Text(
                "Alışverişte işine yarar: güncel beden en üstte, değiştikçe seç.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@androidx.compose.runtime.Composable
private fun SizeRow(label: String, options: List<String>, current: String?, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (current != null) {
                Spacer(Modifier.size(8.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(BebekColors.WakeFg)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(current, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { opt ->
                val selected = current == opt
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) BebekColors.WakeFg else BebekColors.WakeBg)
                        .clickable { onSelect(opt) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        opt,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else BebekColors.WakeFg
                    )
                }
            }
        }
    }
}
