package com.berkeozkul.babylog.ui

import kotlinx.coroutines.flow.first
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.db.MilkBag
import com.berkeozkul.babylog.ui.motion.TabularNums
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/* Süt stoğu (tasarım: Milk2) — poşetler, ana sayfadan biberonla kullanım, kalan süt ve kullanılanlar. */

private const val FRIDGE = "FRIDGE"
private const val FREEZER = "FREEZER"
/** Açılmış/kalan süt: buzdolabında, açık son kullanma zamanıyla ("OPEN|2026-12-14T13:20"). */
private const val OPEN = "OPEN|"
private fun shelfDays(loc: String) = if (loc == FREEZER) 180 else 4

internal fun isFreezer(bag: MilkBag) = bag.location == FREEZER
private fun bagDate(bag: MilkBag): LocalDate? = runCatching { LocalDate.parse(bag.storedAt.take(10)) }.getOrNull()

/** Poşetin son kullanma anı. */
internal fun milkExpiry(bag: MilkBag): LocalDateTime? {
    if (bag.location.startsWith(OPEN)) return runCatching { LocalDateTime.parse(bag.location.removePrefix(OPEN)) }.getOrNull()
    val d = bagDate(bag) ?: return null
    return LocalDateTime(d.plus(DatePeriod(days = shelfDays(bag.location))), LocalTime(23, 59))
}

private fun thousands(n: Long): String = n.toString().reversed().chunked(3).joinToString(".").reversed()
internal fun mlText(n: Long) = "${thousands(n)} ml"

/** FIFO: süresi en yakın, sonra en eski. */
internal fun fifo(bags: List<MilkBag>) = bags.sortedWith(compareBy<MilkBag>({ milkExpiry(it) ?: LocalDateTime(9999, 1, 1, 0, 0) }, { it.storedAt }))

private fun bagLabel(bag: MilkBag) = bagDate(bag)?.let { trShortDate(it) } ?: "Poşet"

private fun hoursBetween(a: LocalDateTime, b: LocalDateTime): Long {
    val tz = TimeZone.currentSystemDefault()
    return (b.toInstant(tz) - a.toInstant(tz)).inWholeHours
}

/** "Buzdolabı · yarın bitiyor" ve uyarı rengi gerekip gerekmediği. */
private fun bagStatus(bag: MilkBag, now: LocalDateTime): Pair<String, Boolean> {
    val place = if (isFreezer(bag)) "Dondurucu" else "Buzdolabı"
    val exp = milkExpiry(bag) ?: return place to false
    if (bag.location.startsWith(OPEN)) {
        val h = hoursBetween(now, exp)
        return (if (h <= 0) "$place · süresi geçti" else "$place · kalan · $h sa içinde") to true
    }
    val d = now.date.daysUntil(exp.date)
    val text = when {
        d < 0 -> "süresi geçti"
        d == 0 -> "bugün bitiyor"
        d == 1 -> "yarın bitiyor"
        d < 30 -> "$d gün"
        else -> "${d / 30} ay"
    }
    return "$place · $text" to (d <= 1)
}

internal fun expiringSoon(bags: List<MilkBag>, now: LocalDateTime) =
    bags.count { b -> milkExpiry(b)?.let { now.date.daysUntil(it.date) in 0..3 } == true }

/* ---------- Kullanım kaydı (ayar olarak saklanır, aileyle eşitlenir) ---------- */

@Serializable
internal data class MilkUse(
    val at: String,
    val bagId: Long,
    val bagDate: String,          // "3 Ara"
    val bagMl: Long,              // verilmeden önceki miktar
    val given: Long,              // 0 → yalnız atıldı
    val left: Long = 0,
    val fate: String? = null,     // "fridge" | "discard"
    val eventId: Long? = null,
    val leftover: Boolean = false, // kalan sütten
)

private const val LOG_KEY = "milk_log"
private val logJson = Json { ignoreUnknownKeys = true }
private val logSer = ListSerializer(MilkUse.serializer())

internal suspend fun readMilkLog(repo: Repository): List<MilkUse> =
    repo.getSetting(LOG_KEY)?.let { runCatching { logJson.decodeFromString(logSer, it) }.getOrNull() }.orEmpty()

private suspend fun writeMilkLog(repo: Repository, list: List<MilkUse>) =
    repo.setSetting(LOG_KEY, logJson.encodeToString(logSer, list.takeLast(300)))

/** "Süt · anne sütü 90 ml" / "Süt · formül 90 ml". */
internal fun feedTitle(detail: String?): String {
    val d = detail.orEmpty()
    val ml = Regex("(\\d+)\\s*ml", RegexOption.IGNORE_CASE).find(d)?.groupValues?.get(1)
    val kind = if (d.contains("anne sütü", ignoreCase = true)) "anne sütü" else "formül"
    return "Süt · $kind" + (ml?.let { " $it ml" } ?: "")
}

/** Ana sayfadaki "Süt" kaydı: poşetten düşer, kayıt ekler; kalan varsa kalan bilgisini döndürür. */
internal suspend fun saveBreastMilkFeed(repo: Repository, bag: MilkBag, given: Long): MilkUse {
    val left = (bag.ml - given).coerceAtLeast(0)
    val at = EventClock.pending ?: Repository.now()
    val id = repo.addEventReturningId("FEED", formulaDetail(given.toInt(), "Anne sütü · ${bagLabel(bag)} poşeti"))
    if (left == 0L) repo.deleteMilkBag(bag.id) else repo.updateMilkBag(bag.id, left, bag.location)
    val use = MilkUse(at.toString(), bag.id, bagLabel(bag), bag.ml, given, left, null, id, bag.location.startsWith(OPEN))
    writeMilkLog(repo, readMilkLog(repo) + use)
    return use
}

/** Kalan süt kararı: buzdolabında 24 sa sakla ya da at. */
internal suspend fun resolveLeftover(repo: Repository, use: MilkUse, keep: Boolean) {
    val now = Repository.now()
    if (keep) {
        val tz = TimeZone.currentSystemDefault()
        val exp = now.toInstant(tz).plus(24, DateTimeUnit.HOUR, tz).toLocalDateTime(tz)
        repo.updateMilkBag(use.bagId, use.left, OPEN + LocalDateTime(exp.date, LocalTime(exp.hour, exp.minute)))
    } else repo.deleteMilkBag(use.bagId)
    val log = readMilkLog(repo).map { if (it == use) it.copy(fate = if (keep) "fridge" else "discard") else it }
    writeMilkLog(repo, if (keep) log else log + MilkUse(now.toString(), use.bagId, use.bagDate, use.left, 0, 0, "discard", null, true))
}

/** Kullanılanlar kaydını listeden kaldırır (stok ve beslenme kaydı değişmez). */
internal suspend fun removeMilkUse(repo: Repository, use: MilkUse) =
    writeMilkLog(repo, readMilkLog(repo).filterNot { it == use })

/**
 * Yanlış kullanımı geri alır: poşet verilmeden önceki miktarıyla stoğa döner, eklenen "Süt" kaydı silinir,
 * kayıt (ve aynı poşetin sonradan atılan kalanı) listeden kalkar.
 */
internal suspend fun undoMilkUse(repo: Repository, use: MilkUse) {
    val existing = repo.milkBags().first().firstOrNull { it.id == use.bagId }
    if (existing != null) repo.updateMilkBag(existing.id, use.bagMl, existing.location)
    else repo.addMilkBagAt(use.bagMl, use.at.take(10), FRIDGE)
    use.eventId?.let { repo.deleteEvent(it) }
    writeMilkLog(repo, readMilkLog(repo).filterNot { it == use || (it.bagId == use.bagId && it.leftover && it.at >= use.at && it.given == 0L) })
}

/* ---------- Bileşenler ---------- */

@Composable
private fun BagGlyph(ml: Long) {
    val c = LocalBebekColors.current
    // Dolum seviyesi (250 ml dolu poşet kabul edilir) 500 ms'de değişir; kalan miktar kesikli çizgiyle.
    val reduce = com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current
    val level by androidx.compose.animation.core.animateFloatAsState((ml / 250f).coerceIn(0.06f, 1f),
        androidx.compose.animation.core.tween(if (reduce) 0 else com.berkeozkul.babylog.ui.motion.Alive2.BAG_FILL_MS), label = "bag")
    val milk = Color(0xFFF7E7C4); val line = Color(0xFFB79A62)
    Box(
        Modifier.size(36.dp, 44.dp).clip(RoundedCornerShape(8.dp, 8.dp, 12.dp, 12.dp)).background(Color(0xFFF3EBDD))
            .drawBehind {
                val top = size.height * (1f - level)
                drawRect(milk, androidx.compose.ui.geometry.Offset(0f, top), androidx.compose.ui.geometry.Size(size.width, size.height - top))
                drawLine(line, androidx.compose.ui.geometry.Offset(3.dp.toPx(), top), androidx.compose.ui.geometry.Offset(size.width - 3.dp.toPx(), top), 1.5.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx())))
            }
            .border(1.dp, c.border, RoundedCornerShape(8.dp, 8.dp, 12.dp, 12.dp)).padding(bottom = 4.dp),
        contentAlignment = Alignment.BottomCenter,
    ) { Text("$ml", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF202522)) }
}

@Composable
private fun BagRow(bag: MilkBag, now: LocalDateTime, selected: Boolean = false, badge: String? = null, onClick: (() -> Unit)?) {
    val c = LocalBebekColors.current
    val (status, warn) = bagStatus(bag, now)
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.padding(top = 8.dp).fillMaxWidth().clip(shape)
            .background(if (selected) c.actionContainer else c.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.action else c.border, shape)
            .let { if (onClick != null) it.clickable(role = Role.RadioButton, onClick = onClick).semantics { this.selected = selected } else it }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BagGlyph(bag.ml)
        Column(Modifier.weight(1f)) {
            Text("${bagLabel(bag)} · ${bag.ml} ml", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(status, fontSize = 12.sp, color = if (warn) c.warning else c.textMuted)
        }
        if (badge != null) Text(badge, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.action)
    }
}

@Composable
internal fun MilkSegment(options: List<String>, selected: String, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    val c = LocalBebekColors.current
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(4.dp)) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(9.dp)).background(if (on) c.surface else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(o) }.semantics { this.selected = on },
                contentAlignment = Alignment.Center,
            ) { Text(o, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (on) c.textStrong else c.textMuted) }
        }
    }
}

@Composable
private fun RoundStep(label: String, desc: String, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape)
            .clickable(onClickLabel = desc, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 20.sp, color = c.textStrong) }
}

/** Ana sayfadaki "Süt" bottom sheet'i: Formül / Anne sütü. */
@Composable
internal fun MilkFeedSheet(
    repo: Repository,
    lastFormulaMl: Int?,
    onDismiss: () -> Unit,
    initialBagId: Long? = null,
    onSaved: (MilkUse?) -> Unit,
) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val now = Repository.now()
    val bags by repo.milkBags().collectAsState(initial = emptyList())
    val ordered = remember(bags) { fifo(bags) }
    var mode by remember { mutableStateOf<String?>(if (initialBagId != null) "Anne sütü" else null) }
    val breast = (mode ?: if (bags.isNotEmpty()) "Anne sütü" else "Formül") == "Anne sütü"
    var bagId by remember { mutableStateOf(initialBagId) }
    LaunchedEffect(Unit) { EventClock.set(null) }
    val picked = EventClock.pending
    var pickTime by remember { mutableStateOf(false) }
    var addBag by remember { mutableStateOf(false) }
    val bag = ordered.firstOrNull { it.id == bagId } ?: ordered.firstOrNull()
    var showAll by remember { mutableStateOf(false) }
    var formulaMl by remember { mutableStateOf((lastFormulaMl ?: 90).toLong()) }
    var milkMl by remember { mutableStateOf<Long?>(null) }
    val given = (milkMl ?: minOf(90L, bag?.ml ?: 90L)).coerceAtMost(bag?.ml ?: 999L)
    var saving by remember { mutableStateOf(false) }

    DesignSheet("Süt", onDismiss) {
        Spacer(Modifier.height(4.dp))
        MilkSegment(listOf("Formül", "Anne sütü"), if (breast) "Anne sütü" else "Formül") { mode = it }
        FieldLabel("Saat", top = 14)
        TimeField(picked?.let { (if (it.date == now.date) "Bugün · " else "Dün · ") + hm(it) } ?: "Şimdi · ${hm(now)}") { pickTime = true }
        if (breast) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Hangi poşet?", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                Text("+ Poşet ekle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                    modifier = Modifier.heightIn(min = 40.dp).clickable { addBag = true }.padding(horizontal = 4.dp).wrapContentHeight(Alignment.CenterVertically))
            }
            if (ordered.isEmpty()) {
                Text("Stokta poşet yok. “+ Poşet ekle” ile sağdığınız sütü ekleyin ya da formül kaydedin.", fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
            } else {
                val shown = if (showAll) ordered else ordered.take(2)
                shown.forEachIndexed { i, b ->
                    BagRow(b, now, selected = b.id == bag?.id, badge = if (i == 0) "EN ESKİ" else null) { bagId = b.id; milkMl = null }
                }
                if (!showAll && bag != null && shown.none { it.id == bag.id }) BagRow(bag, now, selected = true) {}
                if (!showAll && ordered.size > 2) {
                    Text(
                        "Tüm poşetler (${ordered.size}) ›", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                        modifier = Modifier.padding(top = 6.dp).heightIn(min = 40.dp).clickable { showAll = true }.wrapContentHeight(Alignment.CenterVertically),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (breast) "Verilen miktar" else "Miktar", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
            if (breast) MlAmount(given, max = bag?.ml ?: 999) { milkMl = it }
            else MlAmount(formulaMl, max = 400) { formulaMl = it }
        }
        Text("Tam miktar için sayıya dokunun.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.align(Alignment.End))
        PrimaryAction("Kaydet", enabled = !saving && (!breast || bag != null), top = 16.dp) {
            saving = true
            scope.launch {
                if (breast && bag != null) {
                    val use = saveBreastMilkFeed(repo, bag, given)
                    onSaved(use.takeIf { it.left > 0 })
                } else {
                    repo.addEvent("FEED", formulaDetail(formulaMl.toInt(), ""))
                    onSaved(null)
                }
            }
        }
    }
    if (pickTime) TimePickerSheet("Saat", picked ?: now, { pickTime = false }, { EventClock.set(it); pickTime = false })
    if (addBag) AddMilkBagWithPump(repo, scope, onDismiss = { addBag = false }) { mode = "Anne sütü" }
}

/** Poşet ekleme (sağım kaydı seçeneğiyle); ana sayfadan ve stok ekranından aynı sheet. */
@Composable
internal fun AddMilkBagWithPump(repo: Repository, pageScope: kotlinx.coroutines.CoroutineScope, onDismiss: () -> Unit, onAdded: () -> Unit = {}) {
    // Kapsam çağırandan gelir: sheet kapanınca kayıt yarıda kesilmesin.
    PumpSheet(repo, pageScope, onDismiss, onSaved = onAdded)
}

/** − [ 90 ml ] + ; sayıya dokununca tam miktar yazılır. */
@Composable
internal fun MlAmount(value: Long, min: Long = 1, max: Long = 999, onChange: (Long) -> Unit) {
    val c = LocalBebekColors.current
    var editing by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        RoundStep("−", "10 ml azalt") { onChange((value - 10).coerceIn(min, max)) }
        Text(
            "$value ml", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = c.textStrong, style = TabularNums,
            modifier = Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = "Miktarı yaz") { editing = true }.padding(horizontal = 6.dp, vertical = 4.dp),
        )
        RoundStep("+", "10 ml artır") { onChange((value + 10).coerceIn(min, max)) }
    }
    if (editing) {
        var text by remember { mutableStateOf(value.toString()) }
        val n = text.toLongOrNull()
        val ok = n != null && n in min..max
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editing = false },
            containerColor = c.surface,
            title = { Text("Miktar (ml)", color = c.textStrong) },
            text = {
                Column {
                    androidx.compose.material3.OutlinedTextField(
                        text, { v -> text = v.filter(Char::isDigit).take(3) }, singleLine = true,
                        suffix = { Text("ml") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    )
                    if (n != null && n > max) Text("En fazla $max ml", fontSize = 13.sp, color = c.error, modifier = Modifier.padding(top = 6.dp))
                }
            },
            confirmButton = { androidx.compose.material3.TextButton({ onChange(n!!); editing = false }, enabled = ok) { Text("Tamam") } },
            dismissButton = { androidx.compose.material3.TextButton({ editing = false }) { Text("Vazgeç") } },
        )
    }
}

/** Kalan süt: buzdolabında sakla / atıldı. */
@Composable
internal fun LeftoverSheet(use: MilkUse, onDone: (keep: Boolean) -> Unit) {
    val c = LocalBebekColors.current
    var keep by remember { mutableStateOf(true) }
    DesignSheet("Kalan süt", { onDone(keep) }) {
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append("${use.bagDate} poşetinden ")
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append("${use.left} ml"); pop()
                append(" kaldı. Ne yapalım?")
            },
            fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong, modifier = Modifier.padding(top = 4.dp),
        )
        LeftoverOption("Buzdolabında sakla", "Bebek ağzı değmediyse 24 saat içinde kullanın", keep) { keep = true }
        LeftoverOption("Atıldı", "Stoktan düşülür, kullanılanlara “atıldı” yazılır", !keep) { keep = false }
        Text("Bebeğin içtiği biberonda kalan süt 1–2 saat içinde atılmalı.", fontSize = 12.sp, lineHeight = 17.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp))
        PrimaryAction("Tamam", top = 16.dp) { onDone(keep) }
    }
}

@Composable
private fun LeftoverOption(title: String, sub: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.padding(top = 8.dp).fillMaxWidth().clip(shape).background(if (on) c.actionContainer else c.surface)
            .border(if (on) 2.dp else 1.dp, if (on) c.action else c.border, shape)
            .clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = on }.padding(14.dp),
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
        Text(sub, fontSize = 13.sp, color = c.textMuted)
    }
}

/** Ana sayfa: stok > 0 iken süt stoğu kartı. */
@Composable
internal fun HomeMilkCard(repo: Repository, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val bags by repo.milkBags().collectAsState(initial = emptyList())
    val total = bags.sumOf { it.ml }
    var adding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    if (adding) AddMilkBagWithPump(repo, scope, onDismiss = { adding = false })
    if (total <= 0) return
    val soon = expiringSoon(bags, Repository.now())
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(c.actionContainer), contentAlignment = Alignment.Center) {
            Icon(BtIcons.Biberon, null, tint = c.actionContent, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text("Süt stoğu · ${mlText(total)}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    append("${bags.size} poşet")
                    if (soon > 0) {
                        append(" · ")
                        pushStyle(androidx.compose.ui.text.SpanStyle(color = c.warning)); append("${countSuffix(soon)} 3 gün içinde bitiyor"); pop()
                    }
                },
                fontSize = 13.sp, color = c.textMuted,
            )
        }
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(c.actionContainer).clickable(onClickLabel = "Poşet ekle") { adding = true },
            contentAlignment = Alignment.Center,
        ) { Text("+", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.actionContent) }
        BebekIcon(BebekIcons.ChevronRight, null, size = 18.dp, tint = c.textMuted)
    }
}

/** Beslenme kaydı ayrıntısı (poşetten verilen süt). */
@Composable
internal fun MilkFeedDetailSheet(event: Event, use: MilkUse, onDismiss: () -> Unit, onEdit: () -> Unit, onStock: () -> Unit) {
    val c = LocalBebekColors.current
    val at = runCatching { LocalDateTime.parse(event.at) }.getOrNull()
    DesignSheet("Beslenme kaydı", onDismiss) {
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(c.actionContainer), contentAlignment = Alignment.Center) {
                Icon(BtIcons.Biberon, null, tint = c.actionContent, modifier = Modifier.size(22.dp))
            }
            Column {
                Text(feedTitle(event.detail), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(listOfNotNull(at?.let { relDay(it) }, event.author?.let { "$it verdi" }).joinToString(" · "), fontSize = 13.sp, color = c.textMuted)
            }
        }
        val rows = listOfNotNull(
            "Poşet" to "${use.bagDate} sağımı · ${use.bagMl} ml",
            "Verilen" to "${use.given} ml",
            if (use.left > 0) "Kalan" to "${use.left} ml" + when (use.fate) { "fridge" -> " → buzdolabında"; "discard" -> " → atıldı"; else -> "" } else null,
        )
        Column(Modifier.padding(top = 14.dp).fillMaxWidth().border(1.dp, c.border, RoundedCornerShape(12.dp))) {
            rows.forEachIndexed { i, (k, v) ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(k, fontSize = 15.sp, color = c.textMuted, modifier = Modifier.weight(1f))
                    Text(v, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.textStrong)
                }
            }
        }
        Row(Modifier.padding(top = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetOutline("Düzenle", Modifier, onEdit)
            SheetOutline("Stokta gör", Modifier.weight(1f), onStock)
        }
    }
}

@Composable
private fun SheetOutline(text: String, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong) }
}

private fun hm(t: LocalDateTime) = "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
private fun relDay(t: LocalDateTime): String {
    val today = Repository.today()
    val day = when (t.date.daysUntil(today)) { 0 -> "Bugün"; 1 -> "Dün"; else -> trShortDate(t.date) }
    return "$day ${hm(t)}"
}

/* ---------- Süt stoğu ekranı ---------- */

/** Süt stoğu: özet, Stok / Kullanılanlar. Ana sayfadan ve Anne sekmesinden aynı ekran açılır. */
@Composable
internal fun MilkStockPage(repo: Repository, onBack: () -> Unit, modifier: Modifier = Modifier) = MilkStockContent(repo, onBack, modifier)

@Composable
private fun MilkStockContent(repo: Repository, onBack: () -> Unit, modifier: Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val now = Repository.now()
    val all by repo.milkBags().collectAsState(initial = emptyList())
    val events by repo.eventsOfType("PUMP", 100).collectAsState(initial = emptyList())
    var log by remember { mutableStateOf<List<MilkUse>>(emptyList()) }
    LaunchedEffect(all) { log = readMilkLog(repo) }
    var tab by remember { mutableStateOf("Stok") }
    var adding by remember { mutableStateOf(false) }
    var manage by remember { mutableStateOf<MilkBag?>(null) }
    var giveFrom by remember { mutableStateOf<MilkBag?>(null) }
    var leftover by remember { mutableStateOf<MilkUse?>(null) }
    var editUse by remember { mutableStateOf<MilkUse?>(null) }

    val weekAgo = now.date.plus(DatePeriod(days = -6))
    fun inWeek(at: String) = runCatching { LocalDate.parse(at.take(10)) >= weekAgo }.getOrDefault(false)
    val pumped = events.filter { it.type == "PUMP" && inWeek(it.at) }
        .sumOf { Regex("(\\d+)\\s*ml").find(it.detail.orEmpty())?.groupValues?.get(1)?.toLongOrNull() ?: 0L }
    val givenWeek = log.filter { inWeek(it.at) }.sumOf { it.given }

    DetailPage("Süt stoğu", onBack, modifier, action = "+ Sağım", onAction = { adding = true }, divider = false, actionPill = true) {
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Stokta" to all.sumOf { it.ml }, "Bu hafta sağılan" to pumped, "Bu hafta verilen" to givenWeek).forEach { (k, v) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(10.dp)) {
                    Text(k, fontSize = 12.sp, color = c.textMuted, maxLines = 1)
                    Text(mlText(v), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = TabularNums)
                }
            }
        }
        MilkSegment(listOf("Stok", "Kullanılanlar"), tab, Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)) { tab = it }
        if (tab == "Stok") {
            Column(Modifier.padding(horizontal = 20.dp)) {
                val fridge = fifo(all.filter { !isFreezer(it) })
                val freezer = fifo(all.filter { isFreezer(it) })
                if (all.isEmpty()) {
                    Text("Stokta süt yok. “+ Sağım” ile poşet ekleyin.", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(top = 20.dp))
                }
                listOf("BUZDOLABI" to fridge, "DONDURUCU" to freezer).forEach { (name, list) ->
                    if (list.isEmpty()) return@forEach
                    Text("$name · ${list.size}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.textMuted, modifier = Modifier.padding(top = 14.dp))
                    list.forEach { b -> key(b.id) { BagRow(b, now) { manage = b } } }
                }
                Text(
                    "Saklama süreleri genel rehberliktir: buzdolabında 4 gün, dondurucuda 6 ay; kalan süt buzdolabında 24 saat.",
                    fontSize = 12.sp, lineHeight = 17.sp, color = c.textMuted, modifier = Modifier.padding(vertical = 14.dp),
                )
            }
        } else {
            val items = log.sortedByDescending { it.at }
            if (items.isEmpty()) {
                Text("Henüz kullanılan poşet yok. Ana sayfadaki “Süt” ile anne sütü verdiğinizde burada görünür.", fontSize = 15.sp, lineHeight = 22.sp, color = c.textMuted, modifier = Modifier.padding(20.dp))
            } else Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, c.border, RoundedCornerShape(14.dp)).background(c.surface)) {
                items.forEachIndexed { i, u ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                    val discard = u.given == 0L
                    val at = runCatching { LocalDateTime.parse(u.at) }.getOrNull()
                    val sub = buildList {
                        at?.let { add(relDay(it)) }
                        if (discard) add("${u.bagMl} ml atıldı") else {
                            add("${u.given} ml verildi")
                            if (u.left > 0) when (u.fate) { "fridge" -> add("${u.left} ml buzdolabında"); "discard" -> add("${u.left} ml atıldı"); else -> add("${u.left} ml kaldı") }
                        }
                    }.joinToString(" · ")
                    Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Düzenle veya sil") { editUse = u }.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(if (discard) c.surfaceSubtle else c.actionContainer), contentAlignment = Alignment.Center) {
                            Icon(if (discard) LineIcons.Trash else LineIcons.Check, null, tint = if (discard) c.textMuted else c.actionContent, modifier = Modifier.size(16.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text("${u.bagDate} poşeti" + if (u.leftover) " (kalan)" else "", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            Text(sub, fontSize = 13.sp, color = c.textMuted)
                        }
                    }
                }
            }
        }
    }

    if (adding) AddMilkBagWithPump(repo, scope, onDismiss = { adding = false })
    manage?.let { b ->
        DesignSheet("${bagLabel(b)} · ${b.ml} ml", { manage = null }, subtitle = bagStatus(b, now).first) {
            PrimaryAction("Bebeğe ver", top = 12.dp) { giveFrom = b; manage = null }
            SecondaryAction("Atıldı olarak işaretle", Modifier.padding(top = 8.dp)) {
                scope.launch {
                    repo.deleteMilkBag(b.id)
                    writeMilkLog(repo, readMilkLog(repo) + MilkUse(Repository.now().toString(), b.id, bagLabel(b), b.ml, 0, 0, "discard", null, b.location.startsWith(OPEN)))
                    log = readMilkLog(repo); manage = null
                }
            }
        }
    }
    giveFrom?.let { b ->
        MilkFeedSheet(repo, null, onDismiss = { giveFrom = null }, initialBagId = b.id) { use ->
            giveFrom = null; leftover = use; scope.launch { log = readMilkLog(repo) }
        }
    }
    editUse?.let { u ->
        DesignSheet("${u.bagDate} poşeti", { editUse = null }, subtitle = if (u.given == 0L) "${u.bagMl} ml atıldı" else "${u.given} ml verildi") {
            NoteBox(
                if (u.given == 0L) "Geri alırsanız ${u.bagMl} ml poşet yeniden stoğa girer."
                else "Geri alırsanız ${u.bagMl} ml poşet stoğa döner ve bu “Süt” kaydı da silinir."
            )
            PrimaryAction("Geri al · stoğa geri koy", top = 12.dp) {
                editUse = null; scope.launch { undoMilkUse(repo, u); log = readMilkLog(repo) }
            }
            SecondaryAction("Yalnızca listeden sil", Modifier.padding(top = 8.dp)) {
                editUse = null; scope.launch { removeMilkUse(repo, u); log = readMilkLog(repo) }
            }
        }
    }
    leftover?.let { use -> LeftoverSheet(use) { keep -> leftover = null; scope.launch { resolveLeftover(repo, use, keep); log = readMilkLog(repo) } } }
}

/**
 * Tek sağım sheet'i: ana sayfadaki + → Süt sağma, sağım sayacı bitişi ve Süt stoğu "+ Sağım" aynı yeri kullanır.
 * Sağım kaydı eklenir; seçilirse süt aynı anda stoğa (buzdolabı/dondurucu) poşet olarak girer.
 */
@Composable
internal fun PumpSheet(
    repo: Repository,
    scope: kotlinx.coroutines.CoroutineScope,
    onDismiss: () -> Unit,
    durationMin: Int? = null,
    onStartTimer: ((Int) -> Unit)? = null,
    onSaved: () -> Unit = {},
) {
    val c = LocalBebekColors.current
    val now = Repository.now()
    var timer by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf(15) }
    var side by remember { mutableStateOf<String?>("İkisi") }
    var ml by remember { mutableStateOf(120L) }
    var at by remember { mutableStateOf(now) }
    var pickTime by remember { mutableStateOf(false) }
    var dest by remember { mutableStateOf("Buzdolabı") }
    val loc = if (dest == "Dondurucu") FREEZER else FRIDGE
    val exp = at.date.plus(DatePeriod(days = shelfDays(loc)))

    DesignSheet("Sağım", onDismiss, subtitle = durationMin?.let { "Süre: ${it} dk" }) {
        if (onStartTimer != null) {
            FieldLabel("Nasıl kaydedelim?")
            ChoiceRow(listOf("Zamanlayıcı başlat", "Miktarı gir"), if (timer) "Zamanlayıcı başlat" else "Miktarı gir") { timer = it == "Zamanlayıcı başlat" }
        }
        if (timer && onStartTimer != null) {
            FieldLabel("Hedef süre")
            ChoiceRow(listOf("10 dk", "15 dk", "20 dk", "30 dk"), "$target dk") { target = it.substringBefore(" ").toInt() }
            NoteBox("Kilit ekranında hedefe doğru dolan bir çubuk görünür. Bitince \"Bitir ve ml gir\"e dokunun; süt buradan stoğa eklenir.")
            PrimaryAction("Başlat") { onStartTimer(target) }
            return@DesignSheet
        }
        FieldLabel("Taraf")
        ChoiceRow(listOf("Sol", "Sağ", "İkisi"), side) { side = it }
        FieldLabel("Miktar")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { MlAmount(ml, max = 500) { ml = it } }
        Spacer(Modifier.height(8.dp))
        ChoiceRow(listOf("60", "90", "120", "150"), ml.toString(), height = 44) { ml = it.toLong() }
        FieldLabel("Saat")
        TimeField((if (at.date == now.date) "Bugün · " else "${trShortDate(at.date)} · ") + sheetTime(at)) { pickTime = true }
        FieldLabel("Süt nereye?")
        ChoiceRow(listOf("Buzdolabı", "Dondurucu", "Stoğa girmesin"), dest) { dest = it }
        Text(
            if (dest == "Stoğa girmesin") "Yalnızca sağım kaydı eklenir (örneğin süt hemen verildiyse)."
            else "Stoğa poşet olarak eklenir · son kullanma ${trShortDate(exp)}${if (loc == FREEZER) " ${exp.year}" else ""} (${if (loc == FREEZER) "6 ay" else "4 gün"})",
            fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp),
        )
        PrimaryAction(if (dest == "Stoğa girmesin") "Kaydet" else "Kaydet ve stoğa ekle", top = 20.dp) {
            val t = at
            val detail = listOfNotNull("$ml ml", side, durationMin?.let { formatMinutes(it) }).joinToString(" · ")
            val stock = dest != "Stoğa girmesin"
            scope.launch {
                EventClock.set(t)
                repo.addEvent("PUMP", detail)
                if (stock) repo.addMilkBagAt(ml, t.toString(), loc)
                onSaved()
            }
            onDismiss()
        }
    }
    if (pickTime) TimePickerSheet("Sağım saati", at, { pickTime = false }, { at = it; pickTime = false })
}

/** "2’si", "3’ü" … */
private fun countSuffix(n: Int): String {
    val last = n % 10
    val s = if (last != 0) when (last) { 1, 5, 8 -> "i"; 2, 7 -> "si"; 3, 4 -> "ü"; 6 -> "sı"; else -> "u" }
    else when ((n / 10) % 10) { 1, 3 -> "u"; 2, 5 -> "si"; 7, 8 -> "i"; 0 -> "ü"; else -> "ı" }
    return "$n’$s"
}
