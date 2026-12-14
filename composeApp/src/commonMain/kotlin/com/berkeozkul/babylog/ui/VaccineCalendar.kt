package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.model.NEWBORN_CARE
import com.berkeozkul.babylog.model.VACCINE_SCHEDULE
import com.berkeozkul.babylog.model.VaccineDef
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant

private val VAC_MON_CAPS = listOf("OCA", "ŞUB", "MAR", "NİS", "MAY", "HAZ", "TEM", "AĞU", "EYL", "EKİ", "KAS", "ARA")
private fun vPeriod(m: Int) = if (m == 0) "Doğum" else "$m. ay"
private fun vName(v: VaccineDef) = v.name.replace(" — ", " · ")
private fun vShort(v: VaccineDef) = v.name.substringBefore(" (").substringBefore(" — ").let { base ->
    val dose = v.name.substringAfter(" — ", "").takeIf { it.isNotBlank() }
    if (dose != null && dose.endsWith("doz")) "$base ${dose.substringBefore(".")}" else base
}

@Composable
internal fun VaccineCalendarPage(
    repo: Repository, baby: Baby, onBack: () -> Unit, modifier: Modifier = Modifier,
    notifier: com.berkeozkul.babylog.notify.Notifier? = null,
) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val done by repo.vaccinesDone().collectAsState(initial = emptyList())
    val doneMap = done.associate { it.vaccineKey to it.doneDate }
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()
    val today = Repository.today()
    val meta = remember(baby.id) { mutableStateMapOf<String, String>() }
    LaunchedEffect(baby.id) {
        repo.settingsWithPrefix("vac_meta_${baby.id}_").forEach { (k, v) -> meta[k.removePrefix("vac_meta_${baby.id}_")] = v }
    }
    val groups = (VACCINE_SCHEDULE + com.berkeozkul.babylog.model.OPTIONAL_VACCINES + NEWBORN_CARE).sortedBy { it.monthDue }.groupBy { it.monthDue }.toList()
    val vacPeriods = VACCINE_SCHEDULE.groupBy { it.monthDue }
    val periodsDone = vacPeriods.count { (_, l) -> l.all { it.key in doneMap } }
    val next = groups.firstOrNull { (_, l) -> l.any { it.mandatory && it.key !in doneMap && (it.kind == "Aşı" || it.kind == "Tarama") } }
    val overdueKeys = birth?.let { b -> com.berkeozkul.babylog.model.vaccineStatuses(b, doneMap, today).filter { it.overdue }.map { it.def.key }.toSet() }.orEmpty()
    val late = groups.firstOrNull { (_, l) -> l.any { it.key in overdueKeys } }
    val expanded = remember { mutableStateMapOf<Int, Boolean>() }
    var marking by remember { mutableStateOf<VaccineDef?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }

    DetailPage("Aşı takvimi", onBack, modifier) {
        late?.let { (m, _) ->
            val days = birth!!.plus(DatePeriod(months = m)).daysUntil(today)
            NoteBox("${vPeriod(m)} aşıları $days gün gecikti. Aile hekiminizle yeni bir tarih belirleyin; gecikme tek başına aşıları tekrarlamayı gerektirmez.",
                warning = true, modifier = Modifier.padding(horizontal = 20.dp).padding(top = 8.dp))
        }
        next?.let { (m, list) ->
            val due = birth?.plus(DatePeriod(months = m))
            val pending = list.filter { it.mandatory && it.key !in doneMap && it.kind != "Destek" && it.kind != "Uygulama" }
            Column(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(c.surface).border(1.5.dp, c.action, RoundedCornerShape(14.dp)).padding(16.dp),
            ) {
                val days = due?.let { today.daysUntil(it) }
                Text(
                    "SIRADAKİ" + when { days == null -> ""; days > 0 -> " · $days gün sonra"; days == 0 -> " · bugün"; else -> " · ${-days} gün geçti" },
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, color = if (days != null && days < 0) c.warning else c.action,
                )
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (due != null) Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(VAC_MON_CAPS[due.monthNumber - 1], fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.action)
                        Text("${due.dayOfMonth}", fontSize = 26.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(if (m == 0) "Doğum aşıları" else "$m. ay kontrolü", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        Text(pending.joinToString(" · ") { vShort(it) }, fontSize = 14.sp, color = c.textMuted)
                    }
                }
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryAction("Randevu ekle", modifier = Modifier.weight(1f), top = 0.dp) {
                        scope.launch {
                            repo.addDoctorItem("APPT", if (m == 0) "Doğum aşıları" else "$m. ay kontrolü", (due ?: today).toString())
                            toast = "Randevu Doktor bölümüne eklendi"
                        }
                    }
                    if (notifier != null && due != null && due > today) SecondaryAction("Hatırlat", Modifier.weight(1f)) {
                        val at = LocalDateTime(due.minus(DatePeriod(days = 1)), LocalTime(10, 0)).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
                        notifier.requestPermission()
                        notifier.schedule("vac_${baby.id}_$m", "Yarın ${vPeriod(m)} aşıları", pending.joinToString(", ") { vShort(it) }, at)
                        toast = "${trShortDate(due.minus(DatePeriod(days = 1)))} 10:00’da hatırlatılacak"
                    }
                }
                toast?.let { Text(it, fontSize = 13.sp, color = c.success, modifier = Modifier.padding(top = 8.dp)) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$periodsDone / ${vacPeriods.size} dönem tamamlandı", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, modifier = Modifier.weight(1f))
        }
        // Dönem segmentleri: tamamlanan her dönem 400 ms'de dolar.
        Row(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp).fillMaxWidth().height(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val reduceSeg = com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current
            repeat(vacPeriods.size) { i ->
                val fill by androidx.compose.animation.core.animateFloatAsState(if (i < periodsDone) 1f else 0f,
                    androidx.compose.animation.core.tween(if (reduceSeg) 0 else com.berkeozkul.babylog.ui.motion.Alive2.SEGMENT_MS, delayMillis = if (reduceSeg) 0 else i * 40), label = "seg$i")
                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(c.surfaceSubtle)) {
                    Box(Modifier.fillMaxWidth(fill).fillMaxHeight().background(c.action))
                }
            }
        }
        Column(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
                .border(1.dp, c.border, RoundedCornerShape(14.dp)),
        ) {
            groups.forEachIndexed { gi, (m, list) ->
                if (gi > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                val due = birth?.plus(DatePeriod(months = m))
                val doneCount = list.count { it.key in doneMap }
                val allDone = list.filter { it.mandatory }.all { it.key in doneMap }
                val isNext = next?.first == m
                val open = expanded[m] ?: isNext
                Row(
                    Modifier.fillMaxWidth().clickable { expanded[m] = !open }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).background(if (allDone) c.action else c.surface)
                            .border(1.5.dp, if (allDone) c.action else if (isNext) c.action else c.border, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (allDone) com.berkeozkul.babylog.ui.motion.DrawnCheck(c.surface, 14.dp) }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(if (m == 0 || due == null) vPeriod(m) else "${vPeriod(m)} · ~${trShortDate(due)}", fontSize = 16.sp,
                            fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Medium, color = c.textStrong)
                        Text(
                            when {
                                allDone -> "${list.count { it.mandatory }} zorunlu yapıldı" + list.count { !it.mandatory }.takeIf { it > 0 }?.let { n -> " · $n özel (${list.count { !it.mandatory && it.key in doneMap }} yapıldı)" }.orEmpty()
                                open -> "${list.size} işlem"
                                else -> list.filter { it.kind == "Aşı" }.ifEmpty { list }.joinToString(", ") { vShort(it) }
                            },
                            fontSize = 13.sp, color = c.textMuted, maxLines = 1,
                        )
                    }
                    Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp).rotate(if (open) 90f else 0f))
                }
                if (open) list.forEach { v ->
                    val d = doneMap[v.key]?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
                    Row(
                        Modifier.fillMaxWidth().clickable { marking = v }.padding(start = 52.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(vName(v), fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f, fill = false))
                                if (v.kind == "Aşı") {
                                    val cs = androidx.compose.material3.MaterialTheme.colorScheme
                                    Text(
                                        if (v.mandatory) "Zorunlu" else "Özel",
                                        fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                        color = if (v.mandatory) cs.onPrimaryContainer else c.textMuted,
                                        modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(4.dp))
                                            .background(if (v.mandatory) cs.primaryContainer else c.surfaceSubtle)
                                            .then(if (v.mandatory) Modifier else Modifier.border(1.dp, c.border, RoundedCornerShape(4.dp)))
                                            .padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                            val place = meta[v.key]?.substringBefore("|")?.takeIf { it.isNotBlank() }
                            Text(listOfNotNull(v.kind, if (d != null) place?.let { when (it) { "Aile hekimi" -> "Aile hekiminde"; "Hastane" -> "Hastanede"; "Özel klinik" -> "Özel klinikte"; else -> it } } else v.note?.substringBefore(";")?.substringBefore(",")).joinToString(" · "),
                                fontSize = 13.sp, color = c.textMuted, maxLines = 1)
                        }
                        if (d != null) Row(verticalAlignment = Alignment.CenterVertically) {
                            com.berkeozkul.babylog.ui.motion.DrawnCheck(c.success, 16.dp)
                            Text(trShortDate(d), fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(start = 4.dp))
                        } else Box(
                            Modifier.heightIn(min = 32.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, c.border, RoundedCornerShape(16.dp))
                                .clickable { marking = v }.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text("Yapıldı", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action) }
                    }
                }
            }
        }
        FootNote("“Zorunlu” aşılar T.C. Sağlık Bakanlığı rutin takvimindedir ve aile hekiminde ücretsiz yapılır. “Özel” aşılar (rotavirüs, menenjit, grip) takvim dışıdır, ücretlidir; zamanları yaklaşıktır, uygulanıp uygulanmayacağına doktorunuzla karar verin. K vitamini, taramalar ve destekler aşı dönemi sayısına dahil değildir.")
        Spacer(Modifier.height(16.dp))
    }

    marking?.let { v -> VaccineDoneSheet(v, doneMap[v.key], meta[v.key], today, onDismiss = { marking = null },
        onUnmark = { scope.launch { repo.setVaccineDone(v.key, false); marking = null } }) { date, place, after ->
        scope.launch {
            repo.setVaccineDate(v.key, date.toString())
            val value = "$place|${after.joinToString(",")}"
            repo.setSetting("vac_meta_${baby.id}_${v.key}", value); meta[v.key] = value
            marking = null
        }
    } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VaccineDoneSheet(
    v: VaccineDef, doneDate: String?, meta: String?, today: LocalDate,
    onDismiss: () -> Unit, onUnmark: () -> Unit, onSave: (LocalDate, String, List<String>) -> Unit,
) {
    val c = LocalBebekColors.current
    val prev = doneDate?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
    var day by remember { mutableStateOf(prev ?: today) }
    var choice by remember { mutableStateOf(when (prev) { null, today -> "Bugün"; today.minus(DatePeriod(days = 1)) -> "Dün"; else -> "Tarih seç" }) }
    var picking by remember { mutableStateOf(false) }
    var place by remember { mutableStateOf(meta?.substringBefore("|")?.takeIf { it.isNotBlank() } ?: "Aile hekimi") }
    val after = remember { mutableStateMapOf<String, Boolean>().apply { meta?.substringAfter("|", "")?.split(",")?.filter { it.isNotBlank() }?.forEach { put(it, true) } } }
    DesignSheet(vName(v), onDismiss) {
        FieldLabel("Ne zaman yapıldı?")
        ChoiceRow(listOf("Bugün", "Dün", "Tarih seç"), choice) {
            choice = it
            when (it) { "Bugün" -> day = today; "Dün" -> day = today.minus(DatePeriod(days = 1)); else -> picking = true }
        }
        if (choice == "Tarih seç") Text(trShortDate(day), fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
        FieldLabel("Nerede?")
        ChoiceRow(listOf("Aile hekimi", "Hastane", "Özel klinik"), place) { place = it }
        if (v.kind == "Aşı") {
            FieldLabel("Sonrası · isteğe bağlı")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Sorun yok", "Huzursuz", "Hafif ateş", "Kızarıklık").forEach { o ->
                    val on = after[o] == true
                    Text(o, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.textStrong,
                        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) c.actionContainer else c.surface)
                            .border(1.dp, if (on) c.action else c.border, RoundedCornerShape(20.dp))
                            .clickable {
                                if (o == "Sorun yok") { after.clear(); after[o] = !on } else { after.remove("Sorun yok"); after[o] = !on }
                            }.padding(horizontal = 14.dp, vertical = 9.dp))
                }
            }
            NoteBox("Aşı sonrası hafif ateş ve huzursuzluk 1–2 gün sürebilir. 38,5 °C üstü ateşte doktorunuza danışın.", modifier = Modifier.padding(top = 12.dp))
        }
        PrimaryAction("Yapıldı olarak kaydet") { onSave(day, place, after.filterValues { it }.keys.toList()) }
        if (prev != null) Text("İşareti kaldır", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.warning,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onUnmark).padding(vertical = 14.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
    if (picking) PastDatePicker(day, { picking = false }) { day = it; picking = false }
}
