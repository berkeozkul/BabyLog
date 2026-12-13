package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.ui.motion.TabularNums
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/** Saat seçicinin modu; son kullanılan hatırlanır (App ayarlara yazar). */
enum class TimeMode(val label: String) { WHEEL("Kaydır"), DIAL("Kadran"), TYPE("Yaz") }

object TimePickerPrefs {
    const val KEY = "time_picker_mode"
    var mode by mutableStateOf(TimeMode.WHEEL)
}

private fun two(n: Int) = n.toString().padStart(2, '0')
private fun spoken(h: Int, m: Int) = "$h saat $m dakika"
internal fun durationText(min: Int) = if (min >= 60) "${min / 60} sa ${min % 60} dk" else "$min dk"

private fun LocalDateTime.plusMinutes(m: Int): LocalDateTime {
    val tz = TimeZone.UTC
    return (toInstant(tz).toEpochMilliseconds() + m * 60_000L).let { kotlinx.datetime.Instant.fromEpochMilliseconds(it).toLocalDateTime(tz) }
}

private fun dayLabel(d: LocalDate): String {
    val today = Repository.today()
    return when (d) {
        today -> "Bugün, ${trShortDate(d)}"
        today.minus(1, DateTimeUnit.DAY) -> "Dün, ${trShortDate(d)}"
        today.plus(1, DateTimeUnit.DAY) -> "Yarın, ${trShortDate(d)}"
        else -> "${trShortDate(d)} ${d.year}"
    }
}

/**
 * Ortak saat seçici: hızlı çipler, gün seçici, Kaydır / Kadran / Yaz.
 * [allowFuture] false ise seçilen an şimdiden ileride olamaz (uyarı + Tamam pasif).
 * [dayPicker] false ise gün [initial]'ın günü olarak kalır.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimePickerSheet(
    title: String,
    initial: LocalDateTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalDateTime) -> Unit,
    allowFuture: Boolean = false,
    dayPicker: Boolean = true,
    quickChips: Boolean = true,
    confirmText: String = "Tamam",
) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val openedAt = remember { Repository.now() }
    var date by remember { mutableStateOf(initial.date) }
    var h by remember { mutableIntStateOf(initial.hour) }
    var m by remember { mutableIntStateOf(initial.minute) }
    var typeError by remember { mutableStateOf(false) }
    // Dışarıdan (çip, gün) değişince tekerlek / kadran yeniden konumlanır
    var rev by remember { mutableIntStateOf(0) }
    val value = LocalDateTime(date, LocalTime(h, m))
    val future = !allowFuture && value > Repository.now()
    val valid = !future && !typeError

    DesignSheet(title, onDismiss) {
        if (quickChips) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Şimdi" to 0, "5 dk önce" to 5, "15 dk önce" to 15, "30 dk önce" to 30, "1 sa önce" to 60).forEach { (label, ago) ->
                val t = openedAt.plusMinutes(-ago)
                val on = value == LocalDateTime(t.date, LocalTime(t.hour, t.minute))
                Box(
                    Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (on) cs.primaryContainer else c.surface)
                        .border(1.dp, if (on) cs.primary else c.border, RoundedCornerShape(18.dp))
                        .clickable {
                            val n = if (ago == 0) Repository.now() else t
                            date = n.date; h = n.hour; m = n.minute; typeError = false; rev++
                        }.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) cs.onPrimaryContainer else c.textStrong) }
            }
        }
        if (dayPicker) {
            val canNext = allowFuture || date < Repository.today()
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable { date = date.minus(1, DateTimeUnit.DAY); rev++ }
                    .semantics { contentDescription = "Önceki gün" }, contentAlignment = Alignment.Center) {
                    Icon(LineIcons.ChevronLeft, null, Modifier.size(22.dp), tint = c.textStrong)
                }
                Text(dayLabel(date), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.textStrong, style = TabularNums,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f))
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable(enabled = canNext) { date = date.plus(1, DateTimeUnit.DAY); rev++ }
                    .semantics { contentDescription = "Sonraki gün" }, contentAlignment = Alignment.Center) {
                    Icon(LineIcons.ChevronRight, null, Modifier.size(22.dp), tint = if (canNext) c.textStrong else c.border)
                }
            }
        }
        ModeSegment(Modifier.padding(top = 14.dp))
        when (TimePickerPrefs.mode) {
            TimeMode.WHEEL -> {
                key(rev) { TimeWheels(h, m, Modifier.padding(top = 10.dp)) { nh, nm -> h = nh; m = nm } }
                WheelHint()
            }
            TimeMode.DIAL -> key(rev) { DialPicker(h, m) { nh, nm -> h = nh; m = nm } }
            TimeMode.TYPE -> key(rev) { TypePad(h, m, future) { nh, nm, err -> typeError = err; if (!err) { h = nh; m = nm } } }
        }
        if (future && TimePickerPrefs.mode != TimeMode.TYPE) Text("Gelecekteki bir saat seçilemez", fontSize = 13.sp, color = c.warning,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        SheetButton(confirmText, valid, Modifier.padding(top = 16.dp)) { onConfirm(value) }
    }
}

/** Tasarımdaki alt düğme: pasifken yüzey rengi + çerçeve. */
@Composable
internal fun SheetButton(text: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    Box(
        modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp))
            .background(if (enabled) cs.primary else c.surface)
            .then(if (enabled) Modifier else Modifier.border(1.dp, c.border, RoundedCornerShape(10.dp)))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (enabled) cs.onPrimary else c.textStrong) }
}

@Composable
private fun ModeSegment(modifier: Modifier) {
    val c = LocalBebekColors.current
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(4.dp)) {
        TimeMode.entries.forEach { mode ->
            val on = TimePickerPrefs.mode == mode
            Box(
                Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(9.dp)).background(if (on) c.surface else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { TimePickerPrefs.mode = mode }.semantics { if (on) stateDescription = "Seçili" },
                contentAlignment = Alignment.Center,
            ) { Text(mode.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) c.textStrong else c.textMuted) }
        }
    }
}

@Composable
private fun WheelHint() {
    Text("Dakikalar 2’şer ilerler · 1 dk için basılı tutun", fontSize = 12.sp, color = LocalBebekColors.current.textMuted,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
}

// ---------------------------------------------------------------------------- Kaydır

private const val ROW = 40

/** Saat (0–23) ve dakika tekerlekleri; dakika 2'şer, uzun basınca 1'er. */
@Composable
internal fun TimeWheels(h: Int, m: Int, modifier: Modifier = Modifier, onChange: (Int, Int) -> Unit) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    var step by remember { mutableIntStateOf(if (m % 2 == 0) 2 else 1) }
    var curH by remember { mutableIntStateOf(h) }
    var curM by remember { mutableIntStateOf(m) }
    Box(
        modifier.fillMaxWidth().height((ROW * 5).dp).semantics(mergeDescendants = true) {
            contentDescription = "Saat seçici"
            stateDescription = spoken(curH, curM)
        },
    ) {
        Box(Modifier.padding(horizontal = 20.dp).offset(y = (ROW * 2).dp).fillMaxWidth().height(ROW.dp).clip(RoundedCornerShape(12.dp)).background(cs.primaryContainer))
        Row(Modifier.fillMaxWidth().padding(horizontal = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Wheel(24, { it }, h, Modifier.weight(1f)) { curH = it; onChange(curH, curM) }
            Text(":", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            key(step) {
                val values = 60 / step
                Wheel(values, { it * step }, if (step == 2) (curM / 2) * 2 else curM,
                    Modifier.weight(1f).pointerInput(Unit) { detectTapGestures(onLongPress = { if (step == 2) step = 1 }) }) {
                    curM = it; onChange(curH, curM)
                }
            }
        }
    }
}

/** Döngüsel tekerlek: [count] öğe, [valueOf] indeksin değeri; ortadaki seçili. */
@Composable
private fun Wheel(count: Int, valueOf: (Int) -> Int, initial: Int, modifier: Modifier, onValue: (Int) -> Unit) {
    val c = LocalBebekColors.current
    val loops = 400
    val startIndex = remember { count * (loops / 2) + (0 until count).firstOrNull { valueOf(it) == initial }.let { it ?: 0 } - 2 }
    val state = rememberLazyListState(startIndex)
    val fling = rememberSnapFlingBehavior(state)
    val center by remember { derivedStateOf {
        val info = state.layoutInfo
        val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
        info.visibleItemsInfo.minByOrNull { kotlin.math.abs(it.offset + it.size / 2 - mid) }?.index ?: (startIndex + 2)
    } }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress to center }.filter { !it.first }.distinctUntilChanged()
            .collect { (_, idx) -> onValue(valueOf(idx % count)) }
    }
    LazyColumn(modifier.height((ROW * 5).dp), state = state, flingBehavior = fling, horizontalAlignment = Alignment.CenterHorizontally) {
        items(count * loops) { i ->
            val d = kotlin.math.abs(i - center)
            Box(Modifier.height(ROW.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    two(valueOf(i % count)), style = TabularNums,
                    fontSize = if (d == 0) 28.sp else 20.sp, fontWeight = if (d == 0) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (d == 0) c.textStrong else c.textMuted,
                    modifier = Modifier.alpha(when (d) { 0 -> 1f; 1 -> .55f; else -> .25f }),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------- Kadran

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialPicker(h: Int, m: Int, onChange: (Int, Int) -> Unit) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val st = rememberTimePickerState(h, m, is24Hour = true)
    LaunchedEffect(st) { snapshotFlow { st.hour to st.minute }.collect { (a, b) -> onChange(a, b) } }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).semantics { stateDescription = spoken(st.hour, st.minute) }, horizontalAlignment = Alignment.CenterHorizontally) {
        TimePicker(
            st,
            colors = TimePickerDefaults.colors(
                clockDialColor = c.surfaceSubtle,
                clockDialSelectedContentColor = cs.onPrimary,
                clockDialUnselectedContentColor = c.textStrong,
                selectorColor = cs.primary,
                containerColor = c.surface,
                timeSelectorSelectedContainerColor = cs.primaryContainer,
                timeSelectorUnselectedContainerColor = c.surface,
                timeSelectorSelectedContentColor = cs.onPrimaryContainer,
                timeSelectorUnselectedContentColor = c.textMuted,
            ),
        )
        Text("Saati seçin, sonra dakika açılır", fontSize = 12.sp, color = c.textMuted)
    }
}

// ---------------------------------------------------------------------------- Yaz

@Composable
private fun TypePad(h: Int, m: Int, future: Boolean, onChange: (Int, Int, Boolean) -> Unit) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    // Boşken mevcut saat soluk görünür; ilk rakamla yazım baştan başlar.
    var digits by remember { mutableStateOf("") }
    val hh = if (digits.isEmpty()) two(h) else digits.take(2)
    val mm = if (digits.isEmpty()) two(m) else digits.drop(2)
    val complete = digits.length == 4
    val hv = digits.take(2).toIntOrNull(); val mv = digits.drop(2).toIntOrNull()
    val bad = complete && (hv == null || mv == null || hv > 23 || mv > 59)
    val warn = bad || (future && (complete || digits.isEmpty()))
    fun push(d: String) {
        digits = if (digits.length >= 4) d else digits + d
        if (digits.length == 4) {
            val a = digits.take(2).toInt(); val b = digits.drop(2).toInt()
            val err = a > 23 || b > 59
            onChange(a, b, err)
        } else onChange(h, m, true) // eksik giriş: Tamam pasif
    }
    Row(Modifier.fillMaxWidth().padding(top = 16.dp).semantics(mergeDescendants = true) { stateDescription = if (complete && !bad) spoken(hv!!, mv!!) else "Saat yazılıyor" },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        listOf(hh to (digits.length < 2), mm to (digits.length >= 2)).forEachIndexed { i, (txt, active) ->
            if (i == 1) Text(":", fontSize = 32.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            val border = when { warn && (i == 1 || bad) -> c.warning; active -> cs.primary; else -> c.border }
            Box(Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)).background(c.surface)
                .border(if (active || warn) 2.dp else 1.dp, border, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Text(txt, fontSize = 36.sp, fontWeight = FontWeight.SemiBold, style = TabularNums,
                    color = if (digits.isEmpty()) c.textMuted else c.textStrong)
            }
        }
    }
    Text(
        when { bad -> "Saat 00–23, dakika 00–59 olmalı"; warn -> "Gelecekteki bir saat seçilemez"; else -> "4 rakam yazın, örn. 1320" },
        fontSize = if (warn) 13.sp else 12.sp, color = if (warn) c.warning else c.textMuted,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    )
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(c.surfaceSubtle).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { k ->
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                            .then(if (k.isEmpty() || k == "⌫") Modifier else Modifier.background(c.surface))
                            .then(if (k.isEmpty()) Modifier else Modifier.clickable {
                                if (k == "⌫") { digits = digits.dropLast(1); onChange(h, m, digits.isNotEmpty()) } else push(k)
                            })
                            .semantics { if (k == "⌫") contentDescription = "Sil" },
                        contentAlignment = Alignment.Center,
                    ) { if (k.isNotEmpty()) Text(k, fontSize = if (k == "⌫") 20.sp else 22.sp, color = c.textStrong, style = TabularNums) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------- Başlangıç–bitiş

/**
 * Süreli kayıtlar: Başladı / Bitti kutuları, seçili kutuyu düzenleyen tekerlek, saat şeridi ve canlı süre.
 * Bitiş başlangıçtan önce görünüyorsa ve ertesi güne taşınınca süre 14 saati geçmiyorsa gece yarısı geçilmiş sayılır.
 */
@Composable
fun TimeRangeSheet(
    title: String,
    start: LocalDateTime,
    end: LocalDateTime,
    onDismiss: () -> Unit,
    onSave: (LocalDateTime, LocalDateTime) -> Unit,
) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    var sh by remember { mutableIntStateOf(start.hour) }
    var sm by remember { mutableIntStateOf(start.minute) }
    var eh by remember { mutableIntStateOf(end.hour) }
    var em by remember { mutableIntStateOf(end.minute) }
    var editingEnd by remember { mutableStateOf(true) }
    val s = sh * 60 + sm
    val e = eh * 60 + em
    val crossesMidnight = e < s && e + 1440 - s <= 14 * 60
    val invalid = e < s && !crossesMidnight
    val duration = if (crossesMidnight) e + 1440 - s else e - s
    val startDt = LocalDateTime(start.date, LocalTime(sh, sm))
    val endDt = LocalDateTime(if (crossesMidnight) start.date.plus(1, DateTimeUnit.DAY) else start.date, LocalTime(eh, em))

    DesignSheet(title, onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "Başladı", true to "Bitti").forEach { (isEnd, label) ->
                val on = editingEnd == isEnd
                val bad = isEnd && invalid
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(c.surface)
                        .border(if (on || bad) 2.dp else 1.dp, when { bad -> c.warning; on -> cs.primary; else -> c.border }, RoundedCornerShape(12.dp))
                        .clickable { editingEnd = isEnd }.padding(horizontal = 12.dp, vertical = 10.dp)
                        .semantics(mergeDescendants = true) { stateDescription = if (isEnd) spoken(eh, em) else spoken(sh, sm) },
                ) {
                    Text(label + if (isEnd && crossesMidnight) " · ertesi gün" else "", fontSize = 12.sp, color = c.textMuted)
                    Text(if (isEnd) "${two(eh)}:${two(em)}" else "${two(sh)}:${two(sm)}", fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                        style = TabularNums, color = if (bad) c.warning else c.textStrong)
                }
            }
        }
        // Saat şeridi: 6 saatlik (gerekirse daha geniş) pencere, çift saatten başlar
        val from = ((s / 60 - 1).coerceAtLeast(0) / 2) * 2 * 60
        val span = maxOf(6 * 60, (((if (invalid) s - e else duration) + (s - from) + 119) / 120) * 120)
        BoxWithConstraints(Modifier.padding(top = 14.dp).fillMaxWidth().height(28.dp).clip(RoundedCornerShape(8.dp)).background(c.surfaceSubtle)) {
            val a = if (invalid) e else s
            val len = if (invalid) s - e else duration
            val left = ((a - from).toFloat() / span).coerceIn(0f, 1f)
            val w = (len.toFloat() / span).coerceIn(0.01f, 1f - left)
            Box(Modifier.offset(x = maxWidth * left).width(maxWidth * w).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(if (invalid) c.warning else cs.primary))
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            (0..3).forEach { i -> Text("${two(((from + span * i / 3) / 60) % 24)}:00", fontSize = 11.sp, color = c.textMuted, style = TabularNums) }
        }
        Text(
            if (invalid) "Bitiş, başlangıçtan önce olamaz" else "Süre: ${durationText(duration)}",
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (invalid) c.warning else c.textStrong, style = TabularNums,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        key(editingEnd) {
            TimeWheels(if (editingEnd) eh else sh, if (editingEnd) em else sm, Modifier.padding(top = 10.dp)) { a, b ->
                if (editingEnd) { eh = a; em = b } else { sh = a; sm = b }
            }
        }
        WheelHint()
        SheetButton("Kaydet", !invalid && duration > 0, Modifier.padding(top = 16.dp)) { onSave(startDt, endDt) }
    }
}

/** Ayar kutusu gibi görünen saat alanı + açılan [TimePickerSheet]. */
@Composable
internal fun TimePickField(
    label: String, value: LocalDateTime, title: String = "Saat", allowFuture: Boolean = false, dayPicker: Boolean = true, quickChips: Boolean = true,
    onPick: (LocalDateTime) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    TimeField(label) { open = true }
    if (open) TimePickerSheet(title, value, { open = false }, { onPick(it); open = false }, allowFuture, dayPicker, quickChips)
}

