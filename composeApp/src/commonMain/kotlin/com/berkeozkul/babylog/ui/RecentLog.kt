package com.berkeozkul.babylog.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.db.Event
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Ana sayfa · Son kayıtlar (zaman çizelgesi)
// ---------------------------------------------------------------------------

private fun hm(min: Int) = if (min >= 60) "${min / 60} sa ${min % 60} dk" else "$min dk"

private fun partOfDay(at: String): String {
    val h = at.drop(11).take(2).toIntOrNull() ?: 12
    return when (h) { in 6..11 -> "SABAH"; in 12..17 -> "ÖĞLEDEN SONRA"; in 18..21 -> "AKŞAM"; else -> "GECE" }
}

private data class RecentRow(val title: String, val sub: String, val value: String?, val ongoing: Boolean)

private fun recentRow(e: Event, now: LocalDateTime): RecentRow {
    val time = rlTime(e.at)
    val detail = e.detail?.trim().orEmpty()
    return when (e.type) {
        "SLEEP" -> {
            val start = runCatching { LocalDateTime.parse(e.at) }.getOrNull()
            if (e.detail == null && start != null) {
                val m = ((now.hour * 60 + now.minute) - (start.hour * 60 + start.minute) + 1440) % 1440
                RecentRow("Uyku", "${hm(m)} · ${time}’ten beri", null, true)
            } else {
                val min = parseMinutes(e.detail)
                val h = start?.hour ?: 12
                val title = if (h >= 19 || h < 6) "Gece uykusu" else if (min in 1..44) "Kısa uyku" else "Gündüz uykusu"
                if (start == null || min == 0) RecentRow(title, detail, null, false)
                else {
                    val end = (start.hour * 60 + start.minute + min) % 1440
                    RecentRow(title, "$time–${(end / 60).toString().padStart(2, '0')}:${(end % 60).toString().padStart(2, '0')}", hm(min), false)
                }
            }
        }
        "GROWTH" -> RecentRow("Büyüme ölçümü", detail, null, false)
        "NURSE" -> {
            val total = Regex("(\\d+)\\s*dk").findAll(detail).sumOf { it.groupValues[1].toInt() }
            RecentRow("Emzirme", detail, total.takeIf { it > 0 }?.let { hm(it) }, false)
        }
        "FEED", "PUMP" -> {
            val ml = Regex("(\\d+)\\s*ml", RegexOption.IGNORE_CASE).find(detail)
            val rest = if (ml != null) detail.removeRange(ml.range).trim(' ', '·', ',').trim() else detail
            RecentRow(if (e.type == "FEED") "Formül" else eventStyle(e.type).label, rest, ml?.value?.replace(" ", " "), false)
        }
        else -> RecentRow(eventStyle(e.type).label, detail, null, false)
    }
}

@Composable
internal fun RecentLogSection(
    events: List<Event>,
    now: LocalDateTime,
    sleepMin: Int,
    feeds: Int,
    diapers: Int,
    onHistory: () -> Unit,
    onEdit: (Event) -> Unit,
    onDelete: (Event) -> Unit,
) {
    val c = LocalBebekColors.current
    val sorted = events.sortedByDescending { it.at }

    if (sorted.isEmpty()) {
        Text("Son kayıtlar", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape), contentAlignment = Alignment.Center) {
                BebekIcon(BebekIcons.Calendar, null, size = 26.dp, tint = c.textMuted)
            }
            Text("Bugün henüz kayıt yok", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
            Text("Sağ alttaki + düğmesiyle ilk kaydı ekleyin.", fontSize = 16.sp, lineHeight = 24.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        }
        return
    }

    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Son kayıtlar", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
        Row(
            Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onHistory).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("Geçmiş", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action)
            BebekIcon(BebekIcons.ChevronRight, null, size = 16.dp, tint = c.action)
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Uyku" to (if (sleepMin > 0) hm(sleepMin) else "—"), "Beslenme" to "$feeds kez", "Bez" to "$diapers").forEach { (label, value) ->
            Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle).padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(label, fontSize = 12.sp, color = c.textMuted)
                Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.textStrong, maxLines = 1)
            }
        }
    }
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(16.dp)).padding(start = 16.dp, end = 16.dp, top = 16.dp),
    ) {
        var lastPart: String? = null
        sorted.forEachIndexed { i, e ->
            val part = partOfDay(e.at)
            if (lastPart != null && part != lastPart) {
                Text(part, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, color = c.textMuted, modifier = Modifier.padding(start = 54.dp, top = 4.dp, bottom = 10.dp))
            }
            lastPart = part
            androidx.compose.runtime.key(e.id) {
                SwipeRow(e, recentRow(e, now), isLast = i == sorted.lastIndex, swipeable = e.type != "GROWTH", onEdit = { onEdit(e) }, onDelete = { onDelete(e) })
            }
        }
    }
    Text("Düzenlemek için dokunun, silmek için sola kaydırın.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp))
}

@Composable
private fun SwipeRow(e: Event, r: RecentRow, isLast: Boolean, swipeable: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val revealPx = with(LocalDensity.current) { 96.dp.toPx() }
    val offset = remember { Animatable(0f) }
    fun settle(open: Boolean) = scope.launch { offset.animateTo(if (open) -revealPx else 0f) }

    Box(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        if (swipeable && offset.value < 0f) Row(Modifier.align(Alignment.TopEnd).fillMaxHeight().padding(bottom = 16.dp)) {
            Box(Modifier.width(48.dp).fillMaxHeight().background(c.surfaceSubtle).clickable { settle(false); onEdit() }, contentAlignment = Alignment.Center) {
                BebekIcon(BebekIcons.Edit, "Düzenle", size = 20.dp, tint = c.textStrong)
            }
            Box(
                Modifier.width(48.dp).fillMaxHeight().clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)).background(c.warning)
                    .clickable { scope.launch { offset.snapTo(0f) }; onDelete() },
                contentAlignment = Alignment.Center,
            ) { BebekIcon(BebekIcons.Trash, "Sil", size = 20.dp, tint = Color.White) }
        }
        Row(
            Modifier.fillMaxWidth().offset { IntOffset(offset.value.roundToInt(), 0) }.background(c.surface)
                .then(
                    if (swipeable) Modifier.draggable(
                        rememberDraggableState { d -> scope.launch { offset.snapTo((offset.value + d).coerceIn(-revealPx, 0f)) } },
                        Orientation.Horizontal,
                        onDragStopped = { v -> settle(offset.value < -revealPx / 2 || v < -600f) },
                    ) else Modifier,
                )
                .clickable { if (offset.value < 0f) settle(false) else onEdit() }
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.width(40.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(if (r.ongoing) c.action else c.surfaceSubtle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (e.type == "GROWTH") BebekIcons.line(BebekIcons.Growth) else eventStyle(e.type).icon, null,
                        tint = if (r.ongoing) c.actionContent else c.textStrong, modifier = Modifier.size(20.dp),
                    )
                }
                if (!isLast) Box(Modifier.padding(vertical = 4.dp).width(2.dp).weight(1f).background(c.border))
            }
            Row(Modifier.weight(1f).padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(r.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        Text(rlTime(e.at), fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(bottom = 1.dp))
                    }
                    if (r.sub.isNotEmpty()) Text(r.sub, fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
                }
                Box(Modifier.padding(top = 2.dp)) {
                    if (r.ongoing) {
                        Row(
                            Modifier.clip(RoundedCornerShape(12.dp)).background(c.actionContainer).padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(c.action))
                            Text("Sürüyor", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    } else r.value?.let { Text(it, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong) }
                }
            }
        }
    }
}
private fun rlTime(at: String) = at.substringAfter('T').take(5)
