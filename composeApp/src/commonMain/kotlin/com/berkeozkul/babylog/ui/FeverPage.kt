package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.Event
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus

// ---------------------------------------------------------------------------
// Ateş eşikleri — ölçüm yerine göre
// ---------------------------------------------------------------------------

internal val TEMP_PLACES = listOf("Koltuk altı", "Kulak", "Alın", "Makat")

/** Ölçüm yerine göre ateş sayılan en düşük değer (°C). */
internal fun feverThreshold(place: String?): Double = when (place?.trim()?.lowercase()) {
    "koltuk altı", "alın" -> 37.5
    else -> 38.0 // makat, kulak ve bilinmeyen yer
}

internal fun tempValue(detail: String?): Double? = detail?.substringBefore("°")?.trim()?.replace(',', '.')?.toDoubleOrNull()
internal fun tempPlace(detail: String?): String? = detail?.split("·")?.map { it.trim() }?.firstOrNull { p -> TEMP_PLACES.any { it.equals(p, true) } }
internal fun isFever(e: Event): Boolean = e.type == "TEMP" && tempValue(e.detail)?.let { it >= feverThreshold(tempPlace(e.detail)) } == true
internal fun trTemp(v: Double) = ((kotlin.math.round(v * 10)).toInt()).let { "${it / 10},${it % 10}" }

// ---------------------------------------------------------------------------
// Ateş ve belirtiler
// ---------------------------------------------------------------------------

@Composable
internal fun FeverSymptomsPage(repo: Repository, baby: Baby?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val temps by repo.eventsOfType("TEMP", 60).collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<Event?>(null) }
    val meds by repo.eventsOfType("MED", 40).collectAsState(initial = emptyList())
    val symptoms by repo.eventsOfType("SYMPTOM", 40).collectAsState(initial = emptyList())
    var adding by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf("Hepsi") }
    var askPhone by remember { mutableStateOf(false) }
    NiniAlert()
    var doctorPhone by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { doctorPhone = repo.getSetting("doctor_phone").orEmpty() }
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    val now = Repository.now()
    val today = Repository.today()
    val birth = baby?.let { runCatching { LocalDate.parse(it.birthDate) }.getOrNull() }
    val ageDays = birth?.daysUntil(today)
    val under3m = ageDays == null || ageDays < 91

    val all = (temps + meds + symptoms).sortedByDescending { it.at }
    val Ekle = @Composable {
        Text("+ Ekle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimary,
            modifier = Modifier.padding(end = 4.dp).height(36.dp).clip(RoundedCornerShape(18.dp)).background(cs.primary)
                .clickable { adding = "Ateş" }.padding(horizontal = 14.dp).wrapCenter())
    }

    Column(modifier.background(c.background)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                BebekIcon(BebekIcons.ChevronLeft, "Geri", size = 22.dp, tint = c.textStrong)
            }
            Text("Ateş ve belirtiler", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
            Ekle()
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (all.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 90.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(BtIcons.Ates, null, tint = cs.primary, modifier = Modifier.size(28.dp))
                    }
                    Text("Kayıt yok", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 14.dp))
                    Text("Ateş ölçtüğünüzde ya da huzursuzluk, kusma, döküntü gibi bir belirti fark ettiğinizde buraya ekleyin.",
                        fontSize = 15.sp, lineHeight = 22.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                }
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryAction("Ateş ölç", modifier = Modifier.weight(1f), top = 0.dp) { adding = "Ateş" }
                    SecondaryAction("Belirti ekle", Modifier.weight(1f)) { adding = "Belirti" }
                }
                return@Column
            }

            // Son ölçüm kartı
            temps.firstOrNull()?.let { last ->
                val v = tempValue(last.detail)
                val place = tempPlace(last.detail)
                val thr = feverThreshold(place)
                val fever = v != null && v >= thr
                val at = runCatching { LocalDateTime.parse(last.at) }.getOrNull()
                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface)
                        .border(if (fever) 2.dp else 1.dp, if (fever) c.warning else c.border, RoundedCornerShape(16.dp)).padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(listOfNotNull("Son ölçüm", at?.let { (if (it.date == today) "" else "${it.date.dayOfMonth} ${MONTHS[it.date.monthNumber - 1].take(3)} ") + sheetTime(it) }, place?.lowercase()).joinToString(" · "),
                            fontSize = 13.sp, color = c.textMuted, modifier = Modifier.weight(1f))
                        TempStatus(fever, 13)
                    }
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
                        Text(v?.let(::trTemp) ?: "—", fontSize = 40.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = com.berkeozkul.babylog.ui.motion.TabularNums)
                        Text(" °C", fontSize = 20.sp, color = c.textMuted, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    TempSpark(temps, now, thr, Modifier.padding(top = 8.dp))
                    if (fever && under3m) {
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(cs.primary)
                                .clickable { if (doctorPhone.isBlank()) askPhone = true else runCatching { uri.openUri("tel:${doctorPhone.filter { it.isDigit() || it == '+' }}") } }
                                .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(BtIcons.Telefon, null, tint = cs.onPrimary, modifier = Modifier.size(18.dp))
                                Text("Doktoru ara", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimary)
                            }
                            Box(Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, c.warning, RoundedCornerShape(12.dp))
                                .clickable { runCatching { uri.openUri("tel:112") } }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text("112", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.warning)
                            }
                        }
                    }
                    val placeTxt = (place ?: "Koltuk altı").lowercase()
                    val msg = when {
                        fever && under3m -> "${trTemp(thr)} °C üzeri · ${ageDays?.let { "$it günlük bebekte" } ?: "3 aydan küçük bebekte"} hemen doktora başvurun"
                        fever -> "$placeTxt ölçümünde ${trTemp(thr)} °C ve üzeri ateş sayılır. Bebeği gözlemleyin, sıvı almasına dikkat edin; beslenmeyi reddediyor, çok uykulu ya da nefes almakta zorlanıyorsa doktorunuzu arayın."
                        under3m -> "3 aydan küçük bebeklerde $placeTxt ölçümünde ${trTemp(thr)} °C ve üzeri ateşte vakit kaybetmeden doktora başvurun."
                        else -> "${placeTxt.replaceFirstChar { it.uppercase() }} ölçümünde ${trTemp(thr)} °C ve üzeri ateş sayılır."
                    }
                    Text(msg, fontSize = 13.sp, lineHeight = 18.sp, color = if (fever && under3m) c.warning else c.textMuted, modifier = Modifier.padding(top = 8.dp))
                }
            }

            // Filtre
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Hepsi", "Ateş", "Belirti", "İlaç").forEach { f ->
                    val sel = f == filter
                    Box(Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (sel) cs.primaryContainer else c.surface)
                        .border(1.dp, if (sel) cs.primary else c.border, RoundedCornerShape(18.dp)).clickable { filter = f }.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center) {
                        Text(f, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (sel) cs.onPrimaryContainer else c.textStrong)
                    }
                }
            }
            val shown = all.filter {
                when (filter) { "Ateş" -> it.type == "TEMP"; "Belirti" -> it.type == "SYMPTOM"; "İlaç" -> it.type == "MED"; else -> true }
            }
            if (shown.isEmpty()) Text("Bu filtrede kayıt yok.", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(20.dp))
            shown.groupBy { it.at.take(10) }.forEach { (day, list) ->
                val d = runCatching { LocalDate.parse(day) }.getOrNull()
                val label = when (d) {
                    today -> "BUGÜN"
                    today.minus(1, DateTimeUnit.DAY) -> "DÜN"
                    null -> day
                    else -> "${d.dayOfMonth} ${MONTHS[d.monthNumber - 1]}".uppercase()
                }
                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp))
                Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(16.dp)).padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
                    list.forEachIndexed { i, e -> HealthTimelineRow(e, last = i == list.lastIndex) { editing = e } }
                }
            }
            Text("BebekTakip kayıt tutmanıza yardımcı olur, tanı koymaz ve doktor muayenesinin yerini tutmaz. Acil durumda 112.",
                fontSize = 12.sp, lineHeight = 17.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 12.dp))
        }
    }

    editing?.let { ev ->
        EditEventSheet(
            event = ev,
            onDismiss = { editing = null },
            onSave = { at, detail -> editing = null; scope.launch { repo.updateEvent(ev.id, at, detail) } },
            onDelete = { editing = null; scope.launch { repo.deleteEvent(ev.id) } },
        )
    }
    adding?.let { k ->
        HealthRecordSheet(initial = k, lastDoses = meds, onDismiss = { adding = null }) { type, detail ->
            scope.launch { repo.addEvent(type, detail); adding = null }
        }
    }
    if (askPhone) {
        var p by remember { mutableStateOf(doctorPhone) }
        DesignSheet("Doktorun numarası", onDismiss = { askPhone = false }) {
            Text("Bir kez kaydedin; sonra “Doktoru ara” doğrudan bu numarayı arar.", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
            FieldLabel("Telefon")
            DesignInput(p, { p = it }, "0 5xx xxx xx xx", focused = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            PrimaryAction("Kaydet ve ara", enabled = p.count { it.isDigit() } >= 3) {
                doctorPhone = p.trim(); askPhone = false
                scope.launch { repo.setSetting("doctor_phone", doctorPhone) }
                runCatching { uri.openUri("tel:${doctorPhone.filter { it.isDigit() || it == '+' }}") }
            }
        }
    }
}

@Composable
private fun TempStatus(fever: Boolean, size: Int) {
    val c = LocalBebekColors.current
    val col = if (fever) c.warning else c.success
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(if (fever) BtIcons.Ates else LineIcons.Check, null, tint = col, modifier = Modifier.size((size + 1).dp))
        Text(if (fever) "Ateş" else "Normal", fontSize = size.sp, fontWeight = FontWeight.SemiBold, color = col)
    }
}

/** Son 24 saatin ölçümleri; kesikli çizgi ölçüm yerine göre ateş eşiği. */
@Composable
private fun TempSpark(temps: List<Event>, now: LocalDateTime, threshold: Double, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val pts = temps.mapNotNull { e ->
        val at = runCatching { LocalDateTime.parse(e.at) }.getOrNull() ?: return@mapNotNull null
        val v = tempValue(e.detail) ?: return@mapNotNull null
        val minsAgo = com.berkeozkul.babylog.model.minutesBetween(at, now)
        if (minsAgo in 0..(24 * 60)) (24 * 60 - minsAgo) to v else null
    }.sortedBy { it.first }
    val lo = minOf(36.0, pts.minOfOrNull { it.second } ?: 36.0) - 0.2
    val hi = maxOf(threshold + 0.6, pts.maxOfOrNull { it.second } ?: 0.0) + 0.2
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(56.dp)) {
            fun y(v: Double) = (size.height * (1 - (v - lo) / (hi - lo))).toFloat()
            fun x(m: Int) = size.width * m / (24f * 60)
            val ty = y(threshold)
            drawLine(c.warning, Offset(0f, ty), Offset(size.width, ty), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            if (pts.size > 1) {
                val path = Path()
                pts.forEachIndexed { i, (m, v) -> if (i == 0) path.moveTo(x(m), y(v)) else path.lineTo(x(m), y(v)) }
                drawPath(path, cs.primary, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            }
            pts.forEach { (m, v) -> drawCircle(if (v >= threshold) c.warning else cs.primary, 3.5.dp.toPx(), Offset(x(m), y(v))) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text("24 sa önce", fontSize = 11.sp, color = c.textMuted, modifier = Modifier.weight(1f))
            Text("eşik ${trTemp(threshold)} °C", fontSize = 11.sp, color = c.warning, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Text("şimdi", fontSize = 11.sp, color = c.textMuted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun HealthTimelineRow(e: Event, last: Boolean, onClick: () -> Unit = {}) {
    val c = LocalBebekColors.current
    val style = eventStyle(e.type)
    val time = e.at.drop(11).take(5)
    val parts = e.detail?.split("·")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
    val (title, sub, status) = when (e.type) {
        "TEMP" -> {
            val v = tempValue(e.detail)
            Triple(v?.let { "Ateş ${trTemp(it)} °C" } ?: "Ateş", (listOf(time) + parts.drop(1).map { it.lowercase() }).joinToString(" · "), if (v != null) isFever(e) else null)
        }
        "MED" -> Triple(parts.firstOrNull() ?: style.label, (listOf(time) + parts.drop(1)).joinToString(" · "), null)
        else -> Triple(parts.firstOrNull() ?: style.label, (listOf(time) + parts.drop(1)).joinToString(" · "), null)
    }
    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).clickable(onClickLabel = "Düzenle veya sil", onClick = onClick), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.width(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
                Icon(style.icon, null, tint = c.textStrong, modifier = Modifier.size(20.dp))
            }
            if (!last) Box(Modifier.weight(1f).width(2.dp).padding(vertical = 4.dp).background(c.border))
        }
        Row(Modifier.weight(1f).padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(sub, fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
            }
            when {
                status != null -> Box(Modifier.padding(top = 2.dp)) { TempStatus(status, 12) }
                e.type == "MED" -> Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(LineIcons.Check, null, tint = c.success, modifier = Modifier.size(13.dp))
                    Text("Verildi", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.success)
                }
            }
        }
    }
}

private fun Modifier.wrapCenter() = this.wrapContentHeight(Alignment.CenterVertically)
