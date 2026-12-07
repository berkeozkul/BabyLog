package com.berkeozkul.babylog.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.*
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
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.MilkBag
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlin.math.roundToInt

private const val FRIDGE = "FRIDGE"
private const val FREEZER = "FREEZER"
private fun shelfDays(loc: String) = if (loc == FREEZER) 180 else 4

private fun bagDate(bag: MilkBag): LocalDate? = runCatching { LocalDate.parse(bag.storedAt.take(10)) }.getOrNull()
private fun bagTime(bag: MilkBag): String? = bag.storedAt.substringAfter('T', "").take(5).ifEmpty { null }
private fun expiryOf(bag: MilkBag) = bagDate(bag)?.plus(DatePeriod(days = shelfDays(bag.location)))
private fun thousands(n: Long): String = n.toString().reversed().chunked(3).joinToString(".").reversed()

private enum class Fresh(val label: String) { EXPIRED("GEÇTİ"), SOON("YAKLAŞIYOR"), FRESH("TAZE") }

/** NewMilk: buzdolabı / dondurucu stoğu, en eski üstte. */
@Composable
internal fun MilkStockPage(repo: Repository, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    val all by repo.milkBags().collectAsState(initial = emptyList())
    var loc by remember { mutableStateOf(FRIDGE) }
    var adding by remember { mutableStateOf(false) }
    var used by remember { mutableStateOf<MilkBag?>(null) }
    var expandFreezer by remember { mutableStateOf(false) }
    LaunchedEffect(used) { if (used != null) { delay(5000); used = null } }

    val bags = all.filter { it.location == loc }.sortedBy { it.storedAt }
    val total = bags.sumOf { it.ml }

    Box(modifier.fillMaxSize()) {
        DetailPage("Süt stoğu", onBack, Modifier.fillMaxSize(), subtitle = "Önce en eski kullanılır", action = "Ekle", onAction = { adding = true }) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)) {
                Spacer(Modifier.height(6.dp))
                ChoiceRow(listOf("Buzdolabı", "Dondurucu"), if (loc == FRIDGE) "Buzdolabı" else "Dondurucu", height = 44) {
                    loc = if (it == "Buzdolabı") FRIDGE else FREEZER
                }
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(if (bags.isEmpty()) "0 ml" else "${thousands(total)} ml · ${bags.size} poşet", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text("toplam", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            if (bags.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(64.dp).clip(RoundedCornerShape(32.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(32.dp)), contentAlignment = Alignment.Center) {
                        Icon(if (loc == FREEZER) LineIcons.Freezer else BebekIcons.line(BebekIcons.Fridge), null, tint = c.textMuted, modifier = Modifier.size(28.dp))
                    }
                    Text(if (loc == FREEZER) "Dondurucuda süt yok" else "Buzdolabında süt yok", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
                    Text(
                        "Sağım kaydettiğinizde ya da poşet eklediğinizde burada en eskisi en üstte görünür.",
                        fontSize = 16.sp, lineHeight = 24.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
                    )
                    PrimaryAction("Poşet ekle", modifier = Modifier.padding(top = 20.dp)) { adding = true }
                }
            } else {
                val shown = if (loc == FREEZER && !expandFreezer && bags.size > 4) bags.take(4) else bags
                shown.forEachIndexed { i, bag ->
                    androidx.compose.runtime.key(bag.id) {
                        MilkRow(bag, i == 0, today) {
                            scope.launch { repo.deleteMilkBag(bag.id); used = bag }
                        }
                    }
                }
                if (shown.size < bags.size) {
                    Text(
                        "+${bags.size - shown.size} poşet daha", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.action,
                        modifier = Modifier.fillMaxWidth().clickable { expandFreezer = true }.padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                }
                Text(
                    "Saklama süreleri genel rehberliktir: buzdolabında 4 gün, dondurucuda 6 ay. Sola kaydırarak “Kullandım” işaretleyin ya da satıra dokunun.",
                    fontSize = 13.sp, lineHeight = 19.sp, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
        }
        used?.let { bag ->
            Row(
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp, vertical = 34.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp)).background(c.textStrong).padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(LineIcons.Check, null, tint = c.background, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("${bag.ml} ml kullanıldı · stoktan düşüldü", color = c.background, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text(
                    "Geri al", color = Color(0xFF9FD3C9), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { scope.launch { repo.restoreMilkBag(bag); used = null } }.padding(horizontal = 14.dp, vertical = 14.dp),
                )
            }
        }
    }

    if (adding) AddMilkBagSheet(loc, onDismiss = { adding = false }) { ml, at, l ->
        scope.launch { repo.addMilkBagAt(ml, at, l); loc = l }
        adding = false
    }
}

@Composable
private fun MilkRow(bag: MilkBag, first: Boolean, today: LocalDate, onUse: () -> Unit) {
    val c = LocalBebekColors.current
    val exp = expiryOf(bag)
    val left = exp?.let { today.daysUntil(it) }
    val fresh = when {
        left == null -> Fresh.FRESH
        left <= 0 -> Fresh.EXPIRED
        left <= 1 || (bag.location == FREEZER && left <= 14) -> Fresh.SOON
        else -> Fresh.FRESH
    }
    val tone = when (fresh) { Fresh.EXPIRED -> c.error; Fresh.SOON -> c.warning; Fresh.FRESH -> c.success }
    val d = bagDate(bag)
    val stored = listOfNotNull(d?.let { trShortDate(it) }, if (bag.location == FRIDGE) bagTime(bag) else null).joinToString(" ")
    val skt = when {
        exp == null -> ""
        exp == today -> "bugün"
        bag.location == FREEZER -> trShortDate(exp)
        else -> trShortDate(exp)
    }

    val density = LocalDensity.current
    val actionW = with(density) { 96.dp.toPx() }
    var drag by remember { mutableStateOf(0f) }
    val offset by animateFloatAsState(drag)
    Box(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Row(
            Modifier.matchParentSize().background(c.success).clickable(onClick = onUse).padding(end = 20.dp),
            horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Kullandım", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(
            Modifier.offset { IntOffset(offset.roundToInt(), 0) }.fillMaxWidth().heightIn(min = 64.dp).background(c.background)
                .draggable(
                    rememberDraggableState { dx -> drag = (drag + dx).coerceIn(-actionW * 1.4f, 0f) },
                    Orientation.Horizontal,
                    onDragStopped = { if (drag < -actionW * 1.2f) onUse() else drag = if (drag < -actionW / 2) -actionW else 0f },
                )
                .clickable { if (drag != 0f) drag = 0f else onUse() }
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(if (bag.location == FREEZER) LineIcons.Freezer else BebekIcons.line(BebekIcons.Fridge), null, tint = c.textMuted, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                if (first) Text("ÖNCE BUNU KULLAN", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.action)
                Text("${bag.ml} ml", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text("Sağım $stored · SKT $skt", fontSize = 14.sp, color = c.textMuted)
            }
            Text(
                fresh.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = tone, maxLines = 1,
                modifier = Modifier.border(1.dp, tone, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMilkBagSheet(initialLoc: String, onDismiss: () -> Unit, onSave: (Long, String, String) -> Unit) {
    val c = LocalBebekColors.current
    val now = Repository.now()
    var ml by remember { mutableStateOf(120L) }
    var loc by remember { mutableStateOf(initialLoc) }
    var time by remember { mutableStateOf(LocalTime(now.hour, now.minute)) }
    var pickTime by remember { mutableStateOf(false) }
    val today = now.date
    val exp = today.plus(DatePeriod(days = shelfDays(loc)))

    DesignSheet("Poşet ekle", onDismiss) {
        FieldLabel("Miktar")
        Stepper("$ml", "ml", onMinus = { ml = (ml - 10).coerceAtLeast(10) }, onPlus = { ml = (ml + 10).coerceAtMost(400) })
        Spacer(Modifier.height(8.dp))
        ChoiceRow(listOf("60", "90", "120", "150"), ml.toString(), height = 44) { ml = it.toLong() }
        FieldLabel("Sağım tarihi ve saati")
        TimeField("Bugün · ${sheetTime(LocalDateTime(today, time))}") { pickTime = true }
        FieldLabel("Konum")
        ChoiceRow(listOf("Buzdolabı", "Dondurucu"), if (loc == FRIDGE) "Buzdolabı" else "Dondurucu") { loc = if (it == "Buzdolabı") FRIDGE else FREEZER }
        Text(
            "Son kullanma: ${trShortDate(exp)}${if (loc == FREEZER) " ${exp.year}" else ""} (${if (loc == FREEZER) "6 ay" else "4 gün"})",
            fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp),
        )
        PrimaryAction("Stoğa ekle", modifier = Modifier.padding(top = 20.dp)) {
            onSave(ml, LocalDateTime(today, time).toString(), loc)
        }
    }
    if (pickTime) {
        val st = rememberTimePickerState(time.hour, time.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = { TextButton(onClick = { time = LocalTime(st.hour, st.minute); pickTime = false }) { Text("Tamam") } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Vazgeç") } },
            text = { TimePicker(st) },
        )
    }
}
