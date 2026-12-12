package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.model.DEV_ITEMS
import com.berkeozkul.babylog.model.VACCINE_SCHEDULE
import com.berkeozkul.babylog.model.NEWBORN_CARE
import com.berkeozkul.babylog.report.buildDoctorReport
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus

// ---------------------------------------------------------------------------
// Status badge
// ---------------------------------------------------------------------------

@Composable
internal fun StatusBadge(text: String, kind: String) {
    val c = LocalBebekColors.current
    val color = when (kind) { "done" -> c.success; "late" -> c.warning; else -> c.textMuted }
    Text(
        text.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, color = color,
        modifier = Modifier.border(1.dp, color, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

// ---------------------------------------------------------------------------
// Aşı takvimi
// ---------------------------------------------------------------------------

@Composable
internal fun VaccineCalendarPage(repo: Repository, baby: Baby, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val done by repo.vaccinesDone().collectAsState(initial = emptyList())
    val doneMap = done.associate { it.vaccineKey to it.doneDate }
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()
    val today = Repository.today()
    val groups = (VACCINE_SCHEDULE + NEWBORN_CARE).sortedBy { it.monthDue }.groupBy { it.monthDue }
    val late = groups.entries.firstOrNull { (m, list) ->
        val due = birth?.plus(DatePeriod(months = m))
        due != null && due < today && list.any { it.kind == "Aşı" && it.key !in doneMap }
    }

    DetailPage("Aşı takvimi", onBack, modifier, subtitle = "T.C. Sağlık Bakanlığı rutin takvimi") {
        late?.let { (m, _) ->
            val days = birth!!.plus(DatePeriod(months = m)).daysUntil(today)
            NoteBox(
                "${if (m == 0) "Doğum" else "$m. ay"} aşıları $days gün gecikti. Aile hekiminizle yeni bir tarih belirleyin; gecikme tek başına aşıları tekrarlamayı gerektirmez.",
                warning = true, modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        groups.forEach { (month, list) ->
            val due = birth?.plus(DatePeriod(months = month))
            val allDone = list.all { it.key in doneMap }
            val isLate = !allDone && due != null && due < today
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (month == 0) "DOĞUM" else "$month. AY", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, color = c.textMuted)
                Text(
                    when { allDone -> "  · tamamlandı"; isLate -> "  · ${due?.let { trShortDate(it) }} · ${due!!.daysUntil(today)} gün geçti"; else -> due?.let { "  · ~${trShortDate(it)}" } ?: "" },
                    fontSize = 12.sp, color = if (isLate) c.warning else c.textMuted, modifier = Modifier.weight(1f),
                )
                Text(
                    if (allDone) "Hepsini kaldır" else "Hepsi yapıldı", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                    modifier = Modifier.clickable { scope.launch { list.forEach { repo.setVaccineDone(it.key, !allDone) } } }.padding(4.dp),
                )
            }
            list.forEach { v ->
                val done = v.key in doneMap
                val status = when { done -> "done"; due != null && due < today -> "late"; else -> "next" }
                Row(
                    Modifier.fillMaxWidth().clickable { scope.launch { repo.setVaccineDone(v.key, !done) } }.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(if (done) c.action else c.surface)
                            .border(1.5.dp, when (status) { "done" -> c.action; "late" -> c.warning; else -> c.border }, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (done) Icon(LineIcons.Check, null, tint = c.surface, modifier = Modifier.size(14.dp)) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(v.name, fontSize = 16.sp, color = c.textStrong)
                        val sub = listOfNotNull(
                            v.kind.takeIf { it != "Aşı" },
                            if (done) doneMap[v.key]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let { "Yapıldı ${trShortDate(it)}" } else v.note,
                        ).joinToString(" · ")
                        if (sub.isNotEmpty()) Text(sub, fontSize = 13.sp, lineHeight = 18.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
                    }
                    if (!done && v.kind == "Aşı") StatusBadge(if (status == "late") "Gecikti" else "Sırada", status)
                }
            }
            RowDivider(inset = 20)
        }
        FootNote("Takvim bilgilendirme amaçlıdır; özel aşılar ve tarihler için doktorunuza danışın. Tek tek işaretlemek için satıra, bir grubun tamamı için “Hepsi yapıldı”ya dokunun. K vitamini, taramalar ve destekler aşı sayısına dahil değildir.")
    }
}

// ---------------------------------------------------------------------------
// Sağlık kayıtları + kaydı ekle paneli
// ---------------------------------------------------------------------------

@Composable
internal fun HealthRecordsPage(repo: Repository, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val temps by repo.eventsOfType("TEMP", 30).collectAsState(initial = emptyList())
    val meds by repo.eventsOfType("MED", 40).collectAsState(initial = emptyList())
    val symptoms by repo.eventsOfType("SYMPTOM", 40).collectAsState(initial = emptyList())
    var adding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val timeline = (temps + meds + symptoms).sortedByDescending { it.at }.take(40)

    DetailPage("Ateş, ilaç ve belirtiler", onBack, modifier, action = "Ekle", onAction = { adding = true }) {
        if (timeline.isEmpty()) FootNote("Henüz sağlık kaydı yok. Ekle'ye dokunarak ateş, ilaç veya belirti kaydedin.", top = 20)
        timeline.groupBy { it.at.take(10) }.forEach { (day, list) ->
            val d = runCatching { LocalDate.parse(day) }.getOrNull()
            SectionCaps(if (d == Repository.today()) "Bugün" else d?.let { trShortDate(it) } ?: day, top = 18)
            list.forEach { e ->
                val style = eventStyle(e.type)
                val at = runCatching { LocalDateTime.parse(e.at) }.getOrNull()
                ListRow(e.detail ?: style.label, style.label, trailing = at?.let(::sheetTime), chevron = false,
                    leading = { androidx.compose.material3.Icon(style.icon, null, tint = LocalBebekColors.current.textStrong, modifier = Modifier.size(20.dp)) })
            }
        }
        FootNote("38 °C üzeri sürerse ya da bebek 3 aydan küçükse vakit kaybetmeden doktora başvurun.")
    }
    if (adding) HealthRecordSheet(lastDoses = meds, onDismiss = { adding = false }) { type, detail ->
        scope.launch { repo.addEvent(type, detail); adding = false }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HealthRecordSheet(initial: String = "Ateş", lastDoses: List<com.berkeozkul.babylog.db.Event> = emptyList(), onDismiss: () -> Unit, onSave: (type: String, detail: String) -> Unit) {
    val c = LocalBebekColors.current
    val now = Repository.now()
    var kind by remember { mutableStateOf(initial) }
    var tenths by remember { mutableIntStateOf(372) }
    var place by remember { mutableStateOf("Koltuk altı") }
    val symptoms = remember { mutableStateOf(setOf<String>()) }
    var med by remember { mutableStateOf("") }
    var doseTenths by remember { mutableIntStateOf(25) }
    var remind by remember { mutableStateOf(true) }
    var remindHours by remember { mutableIntStateOf(6) }
    var earlyWarn by remember { mutableStateOf<Int?>(null) }

    DesignSheet("Sağlık kaydı", onDismiss) {
        Spacer(Modifier.height(16.dp))
        ChoiceRow(listOf("Ateş", "İlaç", "Belirti"), kind) { kind = it }
        when (kind) {
            "Ateş" -> {
                FieldLabel("Sıcaklık")
                Stepper("${tenths / 10},${tenths % 10}", "°C", { tenths = (tenths - 1).coerceAtLeast(340) }, { tenths = (tenths + 1).coerceAtMost(430) })
                FieldLabel("Ölçüm yeri")
                ChoiceRow(listOf("Koltuk altı", "Kulak", "Alın", "Makat"), place) { place = it }
                FieldLabel("Saat")
                NowTimeField()
                FieldLabel("Eşlik eden belirtiler")
                SymptomChips(symptoms.value) { s -> symptoms.value = if (s in symptoms.value) symptoms.value - s else symptoms.value + s }
                if (tenths >= 380) NoteBox("38 °C ve üzeri ateş kaydedildi. 3 aydan küçük bebeklerde ya da beslenmeyi reddederse doktorunuzu arayın.", warning = true)
                PrimaryAction("Kaydet") {
                    onSave("TEMP", (listOf("${tenths / 10},${tenths % 10} °C", place) + symptoms.value).joinToString(" · "))
                }
            }
            "İlaç" -> {
                FieldLabel("İlaç")
                DesignInput(med, { med = it }, "Örn. Parasetamol şurup 120 mg/5 ml", focused = true)
                FieldLabel("Verilen doz")
                Stepper("${doseTenths / 10},${doseTenths % 10}", "ml", { doseTenths = (doseTenths - 5).coerceAtLeast(0) }, { doseTenths = (doseTenths + 5).coerceAtMost(200) })
                FieldLabel("Saat")
                NowTimeField()
                FieldLabel("Doz aralığı")
                ChoiceRow(listOf("4 sa", "6 sa", "8 sa", "12 sa"), "$remindHours sa", height = 44) { remindHours = it.removeSuffix(" sa").toInt() }
                Text("Doktorunuzun ya da prospektüsün belirttiği aralığı seçin.", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                    Text("Sonraki dozu hatırlat", fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                    DesignSwitch(remind) { remind = it }
                }
                val detail = listOfNotNull(med.trim(), "${doseTenths / 10},${doseTenths % 10} ml", "her $remindHours sa", if (remind) null else "sessiz").joinToString(" · ")
                val early = lastDoses.mapNotNull { com.berkeozkul.babylog.model.parseMedDose(it) }
                    .filter { it.name.equals(med.trim(), ignoreCase = true) }.maxByOrNull { it.at }
                    ?.let { com.berkeozkul.babylog.model.minutesBetween(it.at, now) }
                    ?.takeIf { it in 0 until remindHours * 60 }
                PrimaryAction("Kaydet", enabled = med.isNotBlank()) {
                    if (early != null) earlyWarn = early else onSave("MED", detail)
                }
                earlyWarn?.let { since ->
                    EarlyDoseDialog(since, remindHours, onCancel = { earlyWarn = null }, onSaveAnyway = { earlyWarn = null; onSave("MED", detail) })
                }
            }
            else -> {
                FieldLabel("Belirtiler")
                SymptomChips(symptoms.value) { s -> symptoms.value = if (s in symptoms.value) symptoms.value - s else symptoms.value + s }
                FieldLabel("Saat")
                NowTimeField()
                NoteBox("Nefes almada güçlük, morarma, nöbet veya uyandırılamama varsa 112'yi arayın.", warning = true)
                PrimaryAction("Kaydet", enabled = symptoms.value.isNotEmpty()) { onSave("SYMPTOM", symptoms.value.joinToString(" · ")) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SymptomChips(selected: Set<String>, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Huzursuz", "Az emiyor", "Döküntü", "Öksürük", "Burun akıntısı", "Kusma", "İshal").forEach { s ->
            ChoiceTile(s, s in selected, height = 44) { onToggle(s) }
        }
    }
}

// ---------------------------------------------------------------------------
// Doktor
// ---------------------------------------------------------------------------

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun FutureDatePicker(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val c = LocalBebekColors.current
    val state = androidx.compose.material3.rememberDatePickerState(
        initialSelectedDateMillis = initial.toEpochDays().toLong() * 86_400_000L,
    )
    androidx.compose.material3.DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                state.selectedDateMillis?.let {
                    onPick(LocalDate.fromEpochDays((it / 86_400_000L).toInt()))
                }
                onDismiss()
            }) { Text("Tamam", color = c.action) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Vazgeç", color = c.textMuted) } },
    ) { androidx.compose.material3.DatePicker(state = state) }
}


// ---------------------------------------------------------------------------
// Diş takibi
// ---------------------------------------------------------------------------

// ---------------------------------------------------------------------------
// Gelişim adımları
// ---------------------------------------------------------------------------

private fun devCategory(key: String) = when (key) {
    "d4", "d6", "d7", "d8", "d9", "d11", "d12", "d15", "d17", "d18" -> "Hareket"
    "d5", "d13", "d16", "d19" -> "Dil"
    "d1", "d3", "d10", "d14" -> "Sosyal"
    else -> "Bilişsel"
}

@Composable
internal fun DevelopmentPage(repo: Repository, baby: Baby, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val done by repo.devDone().collectAsState(initial = emptyList())
    val doneKeys = done.associate { it.itemKey to it.date }
    val ageMonths = runCatching { LocalDate.parse(baby.birthDate).monthsUntil(Repository.today()) }.getOrNull() ?: 0
    var cat by remember { mutableStateOf("Hareket") }
    var mode by remember { mutableStateOf(0) }
    val doneSteps = doneKeys.keys.count { k -> DEV_ITEMS.any { it.key == k } }

    DetailPage("Gelişim", onBack, modifier, subtitle = "$ageMonths ay · $doneSteps / ${DEV_ITEMS.size} adım") {
        DevSegment(listOf("Yolculuk", "Adımlar"), mode, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) { mode = it }
        if (mode == 0) { DevJourney(repo, baby, doneKeys.keys); return@DetailPage }
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Hareket", "Dil", "Sosyal", "Bilişsel").forEach { k ->
                val sel = k == cat
                Text(k, fontSize = 14.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (sel) c.textStrong else c.textMuted,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (sel) c.actionContainer else c.surface)
                        .border(1.dp, if (sel) c.action else c.border, RoundedCornerShape(20.dp))
                        .clickable { cat = k }.padding(horizontal = 14.dp, vertical = 9.dp))
            }
        }
        RowDivider()
        DEV_ITEMS.filter { devCategory(it.key) == cat }.forEach { item ->
            val isDone = item.key in doneKeys
            Row(
                Modifier.fillMaxWidth().clickable { scope.launch { repo.setDev(item.key, !isDone) } }.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(22.dp).clip(RoundedCornerShape(4.dp)).background(if (isDone) c.action else c.surface)
                        .border(1.5.dp, if (isDone) c.action else c.textMuted, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center,
                ) { if (isDone) BebekIcon(BebekIcons.Check, null, size = 14.dp, tint = c.actionContent, strokeWidth = 2.25f) }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(item.text, fontSize = 15.sp, color = c.textStrong)
                    Text("Genellikle ${item.monthFrom}–${item.monthTo} ay", fontSize = 13.sp, color = c.textMuted)
                }
            }
            RowDivider()
        }
        NoteBox(
            "Her bebek kendi hızında gelişir. Bir adımın gecikmesinden endişe ediyorsanız kontrolde doktorunuza sorun; soruyu doktor listenize ekleyebilirsiniz.",
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(20.dp))
    }
}
