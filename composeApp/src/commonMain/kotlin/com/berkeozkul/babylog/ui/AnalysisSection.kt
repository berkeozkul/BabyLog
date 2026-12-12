package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.coroutines.launch

private data class DayStat(
    val date: LocalDate, val night: Int, val day: Int, val naps: Int, val longestNight: Int,
    val feeds: Int, val ml: Int, val diapers: Int, val dirty: Int, val hasData: Boolean,
)

private val SHORT_DAYS = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

private fun statsFor(date: LocalDate, events: List<Event>): DayStat {
    val day = events.filter { it.at.startsWith(date.toString()) }
    var night = 0; var dayMin = 0; var naps = 0; var longest = 0
    day.filter { it.type == "SLEEP" && it.detail != null }.forEach { e ->
        val m = parseMinutes(e.detail)
        val h = runCatching { LocalDateTime.parse(e.at).hour }.getOrDefault(12)
        if (h >= 20 || h < 6) { night += m; longest = maxOf(longest, m) } else { dayMin += m; naps++ }
    }
    val feeds = day.count { it.type == "NURSE" || it.type == "FEED" }
    val ml = day.filter { it.type == "FEED" }.sumOf { Regex("""(\d+)\s*ml""").find(it.detail.orEmpty())?.groupValues?.get(1)?.toInt() ?: 0 }
    val diapers = day.filter { it.type == "DIAPER" }
    return DayStat(date, night, dayMin, naps, longest, feeds, ml, diapers.size,
        diapers.count { it.detail.orEmpty().contains("kirli", true) || it.detail.orEmpty().contains("ikisi", true) }, day.isNotEmpty())
}

private fun fmtDec(v: Double) = ((v * 10).toInt() / 10.0).toString().replace('.', ',').removeSuffix(",0")

@Composable
fun AnalysisSection(repo: Repository) {
    val c = LocalBebekColors.current
    var range by remember { mutableIntStateOf(7) }
    var stats by remember { mutableStateOf<List<DayStat>>(emptyList()) }
    var previous by remember { mutableStateOf<List<DayStat>>(emptyList()) }
    val today = Repository.today()
    LaunchedEffect(range) {
        val from = today.minus(DatePeriod(days = range * 2 - 1))
        val events = repo.eventsSince(from.toString())
        val all = (0 until range * 2).map { statsFor(today.minus(DatePeriod(days = it)), events) }.reversed()
        previous = all.take(range).filter { it.hasData }
        stats = all.drop(range)
    }
    val withData = stats.filter { it.hasData }
    fun avg(f: (DayStat) -> Int, list: List<DayStat> = withData) = if (list.isEmpty()) 0.0 else list.sumOf(f).toDouble() / list.size
    val avgSleep = avg({ it.night + it.day }).toInt()
    val prevSleep = avg({ it.night + it.day }, previous).toInt()

    Column(Modifier.padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(12.dp))
        val opts = listOf(7 to "7 gün", 14 to "14 gün", 30 to "30 gün")
        ChoiceRow(opts.map { it.second }, opts.first { it.first == range }.second, height = 44) { l -> range = opts.first { it.second == l }.first }

        Text("Uyku", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 24.dp))
        Text(
            if (withData.isEmpty()) "Bu dönemde uyku kaydı yok"
            else "Günlük ortalama ${formatMinutes(avgSleep)}" + if (previous.isNotEmpty()) {
                val d = avgSleep - prevSleep
                " · önceki $range güne göre ${if (d >= 0) "+" else "−"}${formatMinutes(kotlin.math.abs(d))}"
            } else "",
            fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp),
        )
        val nightColor = c.sleep; val dayColor = c.sleep.copy(alpha = 0.4f); val empty = c.surfaceSubtle
        val maxMin = maxOf(stats.maxOfOrNull { it.night + it.day } ?: 0, 60)
        Canvas(Modifier.padding(top = 16.dp).fillMaxWidth().height(140.dp)) {
            val n = stats.size.coerceAtLeast(1)
            val slot = size.width / n
            val bw = slot * if (n <= 7) 0.78f else 0.7f
            stats.forEachIndexed { i, s ->
                val x = i * slot + (slot - bw) / 2
                val total = s.night + s.day
                if (total == 0) {
                    drawRoundRect(empty, Offset(x, size.height - 4.dp.toPx()), Size(bw, 4.dp.toPx()), CornerRadius(1.dp.toPx()))
                    return@forEachIndexed
                }
                val hNight = size.height * s.night / maxMin
                val hDay = size.height * s.day / maxMin
                drawRect(nightColor, Offset(x, size.height - hNight), Size(bw, hNight))
                drawRect(dayColor, Offset(x, size.height - hNight - hDay - 2.dp.toPx()), Size(bw, hDay))
            }
        }
        if (stats.size <= 14) Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            stats.forEach { s ->
                Text(
                    if (s.date == today) "Bug" else if (range == 7) SHORT_DAYS[s.date.dayOfWeek.isoDayNumber - 1] else "${s.date.dayOfMonth}",
                    fontSize = 11.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Legend(nightColor, "Gece"); Legend(dayColor, "Gündüz")
        }

        Text("Ortalamalar", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 24.dp, bottom = 4.dp))
        val longest = withData.maxByOrNull { it.longestNight }
        AvgRow("En uzun gece uykusu", longest?.takeIf { it.longestNight > 0 }?.let { formatMinutes(it.longestNight) } ?: "—",
            longest?.takeIf { it.longestNight > 0 }?.let { SHORT_DAYS[it.date.dayOfWeek.isoDayNumber - 1] } ?: "")
        val napAvg = avg({ it.naps }); val napMin = avg({ it.day })
        AvgRow("Gündüz uykusu", "${fmtDec(napAvg)} kez", if (napMin > 0) compactMin(napMin.toInt()) else "")
        AvgRow("Beslenme", "${fmtDec(avg({ it.feeds }))} kez", avg({ it.ml }).toInt().takeIf { it > 0 }?.let { "$it ml" } ?: "")
        AvgRow("Bez", fmtDec(avg({ it.diapers })), "${fmtDec(avg({ it.dirty }))} kirli", last = true)
        Text(
            "Veriler yalnızca sizin kayıtlarınızdan hesaplanır; eksik gün varsa ortalamaya katılmaz.",
            fontSize = 12.sp, lineHeight = 18.sp, color = c.textMuted, modifier = Modifier.padding(top = 14.dp, bottom = 16.dp),
        )
    }
}

private fun compactMin(m: Int) = if (m >= 60) "${m / 60}s ${m % 60}d" else "${m}d"

@Composable
private fun Legend(color: androidx.compose.ui.graphics.Color, text: String) {
    val c = LocalBebekColors.current
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 12.sp, color = c.textMuted)
    }
}

@Composable
private fun AvgRow(label: String, value: String, meta: String, last: Boolean = false) {
    val c = LocalBebekColors.current
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(label, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(meta, fontSize = 12.sp, color = c.textMuted, textAlign = TextAlign.End, modifier = Modifier.width(72.dp))
        }
        if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
    }
}

@Composable
internal fun BabySwitcherSheet(
    repo: Repository,
    current: com.berkeozkul.babylog.db.Baby,
    currentStatus: String?,
    onDismiss: () -> Unit,
    onManage: () -> Unit,
) {
    val c = LocalBebekColors.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val babies by remember(repo) { repo.babies() }.collectAsState(initial = emptyList())
    DesignSheet("Hangi bebek?", onDismiss) {
        Spacer(Modifier.height(8.dp))
        babies.forEach { b ->
            val sel = b.id == current.id
            val age = runCatching { babyAgeText(LocalDate.parse(b.birthDate)) }.getOrDefault("")
            Row(
                Modifier.fillMaxWidth().clickableRow { scope.launch { repo.selectBaby(b.id); onDismiss() } }.padding(vertical = 12.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                BabyAvatar(repo, b.id, b.name)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(b.name, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.textStrong)
                    Text(listOfNotNull(age, if (sel) currentStatus else null).joinToString(" · "), fontSize = 13.sp, color = c.textMuted)
                }
                if (sel) BebekIcon(BebekIcons.Check, "Seçili", modifier = com.berkeozkul.babylog.ui.motion.popIn(), size = 20.dp, tint = c.action)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        }
        Text(
            "+ Bebek ekle", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.action,
            modifier = Modifier.padding(top = 4.dp).clickableRow(onManage).padding(vertical = 12.dp),
        )
        Text(
            "Profilleri, Diğer › Bebek profilleri bölümünden de düzenleyebilirsiniz.",
            fontSize = 13.sp, lineHeight = 19.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp),
        )
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) { SecondaryAction("Profilleri yönet", Modifier.fillMaxWidth(), onManage) }
    }
}

private fun Modifier.clickableRow(onClick: () -> Unit) = this.clickable(onClick = onClick)
