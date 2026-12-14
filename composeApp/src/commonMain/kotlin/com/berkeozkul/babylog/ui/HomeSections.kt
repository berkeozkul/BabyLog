package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.model.GrowthPhase
import com.berkeozkul.babylog.model.ageInDays
import com.berkeozkul.babylog.model.devStageForWeek
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.plus

/* Ana sayfa · kaydırınca: örüntü satırı, "Bu hafta" sayfalayıcısı, gün şeridi. */

internal const val PATTERN_DAYS = 5
private val SHORT_MONTHS = listOf("OCA", "ŞUB", "MAR", "NİS", "MAY", "HAZ", "TEM", "AĞU", "EYL", "EKİ", "KAS", "ARA")

/** 5 günden az kayıt varken: "Örüntüler N gün sonra" + ilerleme çubuğu. */
@Composable
internal fun PatternProgressRow(recordedDays: Int) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val left = (PATTERN_DAYS - recordedDays).coerceAtLeast(1)
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(LineIcons.Bulb, null, tint = c.textStrong, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text("Örüntüler $left gün sonra", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.surfaceSubtle)) {
                Box(Modifier.fillMaxWidth(recordedDays.coerceIn(0, PATTERN_DAYS) / PATTERN_DAYS.toFloat()).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(cs.primary))
            }
            Text("${recordedDays.coerceIn(0, PATTERN_DAYS)} / $PATTERN_DAYS gün kayıt", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

private fun phaseDates(birth: LocalDate, p: GrowthPhase): String {
    val a = birth.plus(p.startDay, DateTimeUnit.DAY); val b = birth.plus(p.endDay, DateTimeUnit.DAY)
    return if (a.monthNumber == b.monthNumber) "${a.dayOfMonth}–${b.dayOfMonth} ${SHORT_MONTHS[b.monthNumber - 1]}"
    else "${a.dayOfMonth} ${SHORT_MONTHS[a.monthNumber - 1]} – ${b.dayOfMonth} ${SHORT_MONTHS[b.monthNumber - 1]}"
}

/** "Bu hafta": gelişim haftası kartı + yaklaşan atak kartı, yatay sayfalı, altında sayfa göstergesi. */
@Composable
internal fun WeekPager(birth: LocalDate, today: LocalDate, phase: GrowthPhase?, onDev: () -> Unit, onPhase: () -> Unit) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val week = (ageInDays(birth, today) / 7 + 1).coerceIn(1, 53)
    val stage = devStageForWeek(week)
    val pages = if (phase != null) 2 else 1
    val state = rememberPagerState { pages }
    HomeSectionHeader("Bu hafta", "$week. hafta")
    HorizontalPager(
        state, contentPadding = PaddingValues(start = 20.dp, end = if (pages > 1) 44.dp else 20.dp), pageSpacing = 10.dp,
        pageSize = PageSize.Fill, verticalAlignment = Alignment.Top,
    ) { i ->
        if (i == 0) {
            Column(Modifier.fillMaxWidth().height(168.dp).clip(RoundedCornerShape(14.dp)).background(cs.primaryContainer).clickable(onClick = onDev).padding(14.dp)) {
                Text("GELİŞİM", fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, color = cs.onPrimaryContainer)
                Text(stage.headline, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimaryContainer, modifier = Modifier.padding(top = 4.dp))
                stage.notes.firstOrNull()?.let { Text(it.text, fontSize = 14.sp, lineHeight = 20.sp, color = cs.onPrimaryContainer, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)) }
                if (stage.games.isNotEmpty()) Text("${stage.games.size} oyun önerisi ›", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimaryContainer, modifier = Modifier.padding(top = 8.dp))
            }
        } else if (phase != null) {
            val nowIn = ageInDays(birth, today) >= phase.startDay
            Column(Modifier.fillMaxWidth().height(168.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable(onClick = onPhase).padding(14.dp)) {
                Text("${if (nowIn) "ŞU AN" else "YAKLAŞAN"} · ${phaseDates(birth, phase)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, color = c.textMuted)
                Text(phase.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 4.dp))
                Text(phase.body, fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, maxLines = 4, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    if (pages > 1) Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        repeat(pages) { i ->
            val sel = state.currentPage == i
            Box(Modifier.width(if (sel) 16.dp else 6.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(if (sel) cs.primary else c.border))
        }
    }
}

private fun minuteOf(at: String): Int? = runCatching { LocalDateTime.parse(at) }.getOrNull()?.let { it.hour * 60 + it.minute }

/** Bir günün [başlangıç dk, bitiş dk] aralıkları: uyku, beslenme; bez anlık. */
internal data class StripData(val sleep: List<Pair<Int, Int>>, val feed: List<Pair<Int, Int>>, val diaper: List<Int>)

internal fun stripData(events: List<Event>, nowMin: Int?): StripData {
    val sleep = events.filter { it.type == "SLEEP" }.mapNotNull { e ->
        val s = minuteOf(e.at) ?: return@mapNotNull null
        val len = if (e.detail == null) (nowMin?.minus(s) ?: 0) else parseMinutes(e.detail)
        if (len < 1) null else s to (s + len).coerceAtMost(1440)
    }
    val feed = events.filter { it.type == "NURSE" || it.type == "FEED" || it.type == "FOOD" }.mapNotNull { e ->
        val s = minuteOf(e.at) ?: return@mapNotNull null
        val len = if (e.type == "NURSE") parseMinutes(e.detail).coerceAtLeast(5) else 5
        // Emzirme kaydı bitişte eklenir: aralık başlangıca geri yayılır
        if (e.type == "NURSE") (s - len).coerceAtLeast(0) to s else s to s + len
    }
    val diaper = events.filter { it.type == "DIAPER" }.mapNotNull { minuteOf(it.at) }
    return StripData(sleep, feed, diaper)
}

/** 24 saatlik 3 satır (uyku, beslenme, bez) ve şu anki saati gösteren dikey çizgi. */
@Composable
internal fun DayStripCard(data: StripData, nowMin: Int?, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val rows = listOf("Uyku" to cs.primary, "Beslenme" to c.nurse, "Bez" to c.textMuted)
    // Scrub: parmakla sürükleyince dikey çizgi ve saat baloncuğu; kayıt sınırlarından geçerken hafif titreşim.
    val haptics = com.berkeozkul.babylog.ui.motion.rememberHaptics()
    var scrub by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
    val edges = androidx.compose.runtime.remember(data) {
        (data.sleep.flatMap { listOf(it.first, it.second) } + data.feed.flatMap { listOf(it.first, it.second) } + data.diaper).toSet()
    }
    val labelPx = with(androidx.compose.ui.platform.LocalDensity.current) { 70.dp.toPx() }
    val ink = c.textStrong
    Box(modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))
        .pointerInput(edges) {
            fun minAt(x: Float): Int { val w = size.width - labelPx - 14.dp.toPx(); return (((x - labelPx) / w) * 1440).toInt().coerceIn(0, 1439) }
            fun move(x: Float) {
                val m = minAt(x); val old = scrub
                if (old != null && edges.any { e -> (e in (minOf(old, m) + 1)..maxOf(old, m)) }) haptics.record()
                scrub = m
            }
            detectHorizontalDragGestures(
                onDragStart = { move(it.x) }, onDragEnd = { scrub = null }, onDragCancel = { scrub = null },
            ) { ch, _ -> move(ch.position.x) }
        }
        .drawWithContent {
            drawContent()
            scrub?.let { m ->
                val w = size.width - labelPx - 14.dp.toPx()
                val x = labelPx + w * m / 1440f
                drawRect(ink, Offset(x - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height))
            }
        }
        .padding(horizontal = 14.dp, vertical = 12.dp)) {
        rows.forEachIndexed { i, (label, color) ->
            Row(Modifier.padding(top = if (i == 0) 0.dp else 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, fontSize = 12.sp, color = c.textMuted, modifier = Modifier.width(62.dp))
                val track = c.surfaceSubtle
                val ink = c.textStrong
                Canvas(Modifier.weight(1f).height(22.dp)) {
                    val h = 14.dp.toPx(); val top = (size.height - h) / 2; val w = size.width
                    drawRoundRect(track, Offset(0f, top), Size(w, h), CornerRadius(h / 2))
                    val inset = 2.dp.toPx(); val min = 4.dp.toPx(); val r = CornerRadius(5.dp.toPx())
                    fun seg(a: Int, b: Int) {
                        val x = w * a / 1440f; val len = maxOf(min, w * (b - a) / 1440f)
                        drawRoundRect(color, Offset(x, top + inset), Size(len, h - 2 * inset), r)
                    }
                    when (i) {
                        0 -> data.sleep.forEach { (a, b) -> seg(a, b) }
                        1 -> data.feed.forEach { (a, b) -> seg(a, b) }
                        else -> data.diaper.forEach { seg(it, it + 1) }
                    }
                    if (nowMin != null) {
                        val x = w * nowMin / 1440f
                        drawRect(ink, Offset(x - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height))
                    }
                }
            }
        }
        Row(Modifier.padding(start = 70.dp, top = 6.dp).fillMaxWidth()) {
            listOf("00", "06", "12", "18", "24").forEachIndexed { i, t ->
                Text(t, fontSize = 11.sp, color = c.textMuted, textAlign = if (i == 0) TextAlign.Start else if (i == 4) TextAlign.End else TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
    }
    scrub?.let { m ->
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.matchParentSize()) {
            val w = maxWidth - 70.dp - 14.dp
            val x = 70.dp + w * (m / 1440f) - 24.dp
            Text("${(m / 60).toString().padStart(2, '0')}:${(m % 60).toString().padStart(2, '0')}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.surface,
                modifier = Modifier.offset(x = x, y = (-26).dp).clip(RoundedCornerShape(8.dp)).background(ink).padding(horizontal = 8.dp, vertical = 3.dp))
        }
    }
    }
}

/** "Gün şeridi" başlığı: "Liste ›" ile zaman çizelgesi görünümüne geçer. */
@Composable
internal fun DayStripHeader(listMode: Boolean, onToggle: () -> Unit) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Gün şeridi", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
        Text(if (listMode) "Şerit ›" else "Liste ›", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onToggle).padding(horizontal = 4.dp, vertical = 12.dp))
    }
}

