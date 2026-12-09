package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.report.ActivityDay
import com.berkeozkul.babylog.report.buildActivityDays
import com.berkeozkul.babylog.report.trendPercent
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** "1 sa 30 dk", "45 dk", "1,5 sa" gibi metinlerden dakika çıkarır. */
fun parseMinutes(detail: String?): Int {
    if (detail == null) return 0
    var total = 0
    Regex("""(\d+(?:[.,]\d+)?)\s*sa""").find(detail)?.let {
        total += (it.groupValues[1].replace(',', '.').toDouble() * 60).toInt()
    }
    Regex("""(\d+)\s*dk""").find(detail)?.let {
        total += it.groupValues[1].toInt()
    }
    return total
}

fun formatMinutes(min: Int): String {
    val h = min / 60
    val m = min % 60
    return when {
        h == 0 -> "$m dk"
        m == 0 -> "$h sa"
        else -> "$h sa $m dk"
    }
}

private val TR_DAYS = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

@Composable
fun WeekStatsSection(repo: Repository) {
    var rangeDays by remember { mutableStateOf(7) }
    var stats by remember { mutableStateOf<List<ActivityDay>?>(null) }

    LaunchedEffect(rangeDays) {
        val today = Repository.today()
        val since = today.minus(rangeDays - 1, DateTimeUnit.DAY)
        val events = repo.eventsSince(since.toString())
        stats = buildActivityDays(events, since, rangeDays, ::parseMinutes)
    }

    val data = stats
    if (data == null) {
        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val daysWithSleep = data.count { it.sleepMin > 0 }
    val avgSleep = if (daysWithSleep > 0) data.sumOf { it.sleepMin } / daysWithSleep else 0
    val avgFeed = data.sumOf { it.feedCount } / rangeDays.toDouble()
    val avgDiaper = data.sumOf { it.diaperCount } / rangeDays.toDouble()

    Column(
        Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(7, 14, 30).forEach { days ->
                val selected = rangeDays == days
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(50))
                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { rangeDays = days; stats = null }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "$days gün",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        // ---- Özet kartları ----
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(LineIcons.Sleep, "Ort. uyku", if (avgSleep > 0) formatMinutes(avgSleep) else "—",
                BebekColors.SleepBg, BebekColors.SleepFg, Modifier.weight(1f))
            StatCard(LineIcons.Formula, "Ort. beslenme", fmtAvg(avgFeed), BebekColors.FeedBg, BebekColors.FeedFg, Modifier.weight(1f))
            StatCard(LineIcons.Diaper, "Ort. bez", fmtAvg(avgDiaper), BebekColors.DiaperBg, BebekColors.DiaperFg, Modifier.weight(1f))
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            elevation = CardDefaults.cardElevation(0.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Önceki döneme göre", style = MaterialTheme.typography.titleSmall)
                Text(
                    listOf(
                        trendText("Uyku", trendPercent(data.map { it.sleepMin })),
                        trendText("Beslenme", trendPercent(data.map { it.feedCount })),
                        trendText("Bez", trendPercent(data.map { it.diaperCount })),
                    ).joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }

        // ---- 7 günlük uyku grafiği ----
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "Günlük toplam uyku",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(14.dp))
                val maxMin = (data.maxOfOrNull { it.sleepMin } ?: 0).coerceAtLeast(1)
                Row(
                    Modifier.fillMaxWidth().height(140.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    data.takeLast(7).forEach { day ->
                        Column(
                            Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (day.sleepMin > 0) {
                                Text(
                                    formatMinutes(day.sleepMin),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BebekColors.SleepFg,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    maxLines = 1
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                            val frac = day.sleepMin.toFloat() / maxMin
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height((100 * frac).coerceAtLeast(if (day.sleepMin > 0) 8f else 3f).dp)
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .background(
                                        if (day.sleepMin > 0)
                                            Brush.verticalGradient(
                                                listOf(BebekColors.Lilac, BebekColors.LilacDeep)
                                            )
                                        else Brush.verticalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.surfaceVariant,
                                                MaterialTheme.colorScheme.surfaceVariant
                                            )
                                        )
                                    )
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                TR_DAYS[day.date.dayOfWeek.isoDayNumber - 1],
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // ---- Gün gün döküm ----
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Gün gün",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                data.reversed().forEach { day ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${TR_DAYS[day.date.dayOfWeek.isoDayNumber - 1]} ${day.date.dayOfMonth}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                        Text(
                            if (day.sleepCount + day.feedCount + day.diaperCount == 0) "Kayıt yok"
                            else buildList {
                                if (day.sleepCount > 0) add(
                                    "Uyku ${day.sleepCount}" +
                                        if (day.sleepMin > 0) " (${formatMinutes(day.sleepMin)})" else ""
                                )
                                if (day.feedCount > 0) add("Beslenme ${day.feedCount}")
                                if (day.diaperCount > 0) add("Bez ${day.diaperCount}")
                            }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun trendText(label: String, percent: Int?): String = when {
    percent == null -> "$label: yeterli veri yok"
    percent > 0 -> "$label: ↑ %$percent"
    percent < 0 -> "$label: ↓ %${-percent}"
    else -> "$label: değişmedi"
}

private fun fmtAvg(v: Double): String {
    val rounded = (v * 10).toInt() / 10.0
    return if (rounded == rounded.toInt().toDouble()) "${rounded.toInt()}" else "$rounded"
}

@Composable
private fun StatCard(
    icon: ImageVector,
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = fg)
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.8f)
            )
        }
    }
}
