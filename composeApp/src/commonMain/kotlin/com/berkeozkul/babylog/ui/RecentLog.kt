package com.berkeozkul.babylog.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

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

private fun recentRow(e: Event, now: LocalDateTime, activeSleepId: Long? = null, all: List<Event> = emptyList()): RecentRow {
    val time = rlTime(e.at)
    val detail = e.detail?.trim().orEmpty()
    return when (e.type) {
        "SLEEP" -> {
            val start = runCatching { LocalDateTime.parse(e.at) }.getOrNull()
            if (e.detail == null && start != null && activeSleepId != null && e.id != activeSleepId) {
                RecentRow("Uyku", "$time · bitiş girilmedi · bitirmek için dokunun", null, false)
            } else if (e.detail == null && start != null) {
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
        "WAKE" -> {
            // Uyanık kalma süresi: bu uyanıştan sonraki ilk uykuya kadar (yoksa sürüyor).
            val start = runCatching { LocalDateTime.parse(e.at) }.getOrNull()
            val next = all.filter { it.type == "SLEEP" && it.at > e.at }.minByOrNull { it.at }
            val nextStart = next?.let { runCatching { LocalDateTime.parse(it.at) }.getOrNull() }
            fun mins(a: LocalDateTime, b: LocalDateTime) = ((b.hour * 60 + b.minute) - (a.hour * 60 + a.minute) + 1440) % 1440
            when {
                start == null -> RecentRow("Uyandı", detail, null, false)
                nextStart != null -> RecentRow("Uyanık", "$time–${rlTime(next.at)}", hm(mins(start, nextStart)), false)
                all.none { (it.type == "WAKE" || it.type == "SLEEP") && it.at > e.at } ->
                    RecentRow("Uyanık", "${hm(mins(start, now))} · ${time}’ten beri", null, true)
                else -> RecentRow("Uyandı", detail, null, false)
            }
        }
        "GROWTH" -> RecentRow("Büyüme ölçümü", detail, null, false)
        "NURSE" -> {
            val total = Regex("(\\d+)\\s*dk").findAll(detail).sumOf { it.groupValues[1].toInt() }
            // Kayıt saati emzirmenin bittiği an; başlangıç = bitiş − süre.
            val endAt = runCatching { kotlinx.datetime.LocalDateTime.parse(e.at) }.getOrNull()
            val range = if (endAt != null && total > 0) {
                val st = ((endAt.hour * 60 + endAt.minute - total) % 1440 + 1440) % 1440
                "${(st / 60).toString().padStart(2, '0')}:${(st % 60).toString().padStart(2, '0')}–$time · "
            } else ""
            RecentRow("Emzirme", range + detail, total.takeIf { it > 0 }?.let { hm(it) }, false)
        }
        "FEED", "PUMP" -> {
            val ml = Regex("(\\d+)\\s*ml", RegexOption.IGNORE_CASE).find(detail)
            val rest = if (ml != null) detail.removeRange(ml.range).trim(' ', '·', ',').trim() else detail
            if (e.type == "FEED") RecentRow(feedTitle(detail), rest.replace(Regex("^(Anne sütü|Formül)\\s*·?\\s*"), ""), null, false)
            else RecentRow(eventStyle(e.type).label, rest, ml?.value?.replace(" ", " "), false)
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
    activeSleepId: Long? = null,
    onAdd: (() -> Unit)? = null,
) {
    val c = LocalBebekColors.current
    val sorted = events.sortedByDescending { it.at }

    if (sorted.isEmpty()) {
        Text("Son kayıtlar", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp))
        EmptyLayout(
            if (com.berkeozkul.babylog.ui.motion.isNightHours(now.hour)) EmptySection.SLEEP else EmptySection.FEED,
            "Bugün henüz kayıt yok", "Uyku, beslenme ya da bez; ilk kaydı ekleyince gün burada akmaya başlar.",
            if (onAdd != null) "İlk kaydı ekle" else null, onClick = onAdd ?: {},
        )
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
        // Yeni eklenen kayıtlar kayarak belirir; ilk açılıştakiler olduğu gibi gelir.
        val known = remember { mutableStateOf<Set<Long>?>(null) }
        val fresh = known.value?.let { k -> sorted.map { it.id }.filter { it !in k }.toSet() }.orEmpty()
        androidx.compose.runtime.SideEffect { known.value = sorted.map { it.id }.toSet() + (known.value ?: emptySet()) }
        sorted.forEachIndexed { i, e ->
            val part = partOfDay(e.at)
            if (lastPart != null && part != lastPart) {
                Text(part, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, color = c.textMuted, modifier = Modifier.padding(start = 54.dp, top = 4.dp, bottom = 10.dp))
            }
            lastPart = part
            androidx.compose.runtime.key(e.id) {
                SwipeRow(e, recentRow(e, now, activeSleepId ?: -1L, sorted), isLast = i == sorted.lastIndex, swipeable = e.type != "GROWTH", appear = e.id in fresh, onEdit = { onEdit(e) }, onDelete = { onDelete(e) })
            }
        }
    }
    Text("Düzenlemek için dokunun, silmek için sola kaydırın.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp))
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SwipeRow(e: Event, r: RecentRow, isLast: Boolean, swipeable: Boolean, appear: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    val c = LocalBebekColors.current
    // Geri alınan kayıt: 300 ms'de açılır ve 1 sn primaryContainer ile vurgulanır.
    val undone = com.berkeozkul.babylog.ui.motion.UndoHighlight.key == "${e.type}|${e.at}"
    var glow by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(undone) {
        if (undone) { glow = true; kotlinx.coroutines.delay(com.berkeozkul.babylog.ui.motion.Alive2.UNDO_HIGHLIGHT_MS); glow = false; com.berkeozkul.babylog.ui.motion.UndoHighlight.key = null }
    }
    val rowBg by androidx.compose.animation.animateColorAsState(
        if (glow && !com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current) androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer else c.surface,
        androidx.compose.animation.core.tween(com.berkeozkul.babylog.ui.motion.Motion.Medium), label = "undoGlow",
    )
    val reduce = com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current
    val M = com.berkeozkul.babylog.ui.motion.Motion
    var gone by remember { mutableStateOf(false) }
    val dismiss = androidx.compose.material3.rememberSwipeToDismissBoxState(
        confirmValueChange = { v -> if (v == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart) { gone = true; true } else false },
    )
    androidx.compose.runtime.LaunchedEffect(gone) { if (gone) { kotlinx.coroutines.delay(M.Medium.toLong()); onDelete() } }
    val vis = remember { androidx.compose.animation.core.MutableTransitionState(!appear) }
    vis.targetState = !gone
    androidx.compose.animation.AnimatedVisibility(
        vis,
        enter = if (reduce) androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(M.REDUCED))
            else androidx.compose.animation.expandVertically(M.tween(false, if (undone) com.berkeozkul.babylog.ui.motion.Alive2.UNDO_OPEN_MS else M.ITEM_MS)) + androidx.compose.animation.fadeIn(M.tween(false, M.ITEM_MS)),
        exit = if (reduce) androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(M.REDUCED))
            else androidx.compose.animation.shrinkVertically(M.tween(false, M.Medium, M.EmphasizedAccel)) + androidx.compose.animation.fadeOut(M.tween(false, M.Medium, M.EmphasizedAccel)),
    ) {
    androidx.compose.material3.SwipeToDismissBox(
        dismiss,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = swipeable,
        backgroundContent = {
            Box(Modifier.fillMaxWidth().fillMaxHeight().padding(bottom = 16.dp).clip(RoundedCornerShape(10.dp)).background(c.warning).padding(end = 18.dp), contentAlignment = Alignment.CenterEnd) {
                BebekIcon(BebekIcons.Trash, "Sil", size = 20.dp, tint = Color.White)
            }
        },
    ) {
        Row(
            Modifier.fillMaxWidth().background(rowBg)
                .clickable { onEdit() }
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.width(40.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(40.dp).then(with(com.berkeozkul.babylog.ui.motion.AliveMods) { Modifier.dropping(appear) }).clip(CircleShape).background(if (r.ongoing) c.action else c.surfaceSubtle),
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
                            com.berkeozkul.babylog.ui.motion.PulseDot(c.action)
                            Text("Sürüyor", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    } else r.value?.let { Text(it, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong) }
                }
            }
        }
    }
    }
}
private fun rlTime(at: String) = at.substringAfter('T').take(5).let { t -> TravelTime.homeOf(t)?.let { "$t ($it)" } ?: t }
