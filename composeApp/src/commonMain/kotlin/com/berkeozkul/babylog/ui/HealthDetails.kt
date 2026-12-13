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

// ---------------------------------------------------------------------------
// Sağlık kayıtları + kaydı ekle paneli
// ---------------------------------------------------------------------------

@Composable
internal fun HealthRecordsPage(repo: Repository, onBack: () -> Unit, modifier: Modifier = Modifier, baby: Baby? = null) =
    FeverSymptomsPage(repo, baby, onBack, modifier)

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

    DesignSheet(if (kind == "Ateş") "Ölçüm ekle" else if (kind == "İlaç") "İlaç ekle" else "Belirti ekle", onDismiss) {
        Spacer(Modifier.height(4.dp))
        SheetSegment(listOf("Ateş", "Belirti", "İlaç"), kind) { kind = it }
        when (kind) {
            "Ateş" -> {
                BigTempCounter(tenths, { tenths = (tenths - 1).coerceAtLeast(340) }, { tenths = (tenths + 1).coerceAtMost(430) })
                SheetLabel("Nereden ölçüldü?", 16)
                FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TEMP_PLACES.forEach { p -> SheetChip(p, p == place) { place = p } }
                }
                SheetLabel("Saat", 14)
                TimeChips()
                FieldLabel("Eşlik eden belirtiler")
                SymptomChips(symptoms.value) { s -> symptoms.value = if (s in symptoms.value) symptoms.value - s else symptoms.value + s }
                val thr = feverThreshold(place)
                if (tenths >= (thr * 10).toInt()) NoteBox("${place.lowercase().replaceFirstChar { it.uppercase() }} ölçümünde ${trTemp(thr)} °C ve üzeri ateş sayılır. 3 aydan küçük bebekte ya da beslenmeyi reddederse doktorunuzu arayın.", warning = true)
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

@Composable
private fun SheetSegment(items: List<String>, sel: String, onPick: (String) -> Unit) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(4.dp)) {
        items.forEach { k ->
            val on = k == sel
            Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(9.dp)).background(if (on) c.surface else androidx.compose.ui.graphics.Color.Transparent).clickable { onPick(k) },
                contentAlignment = Alignment.Center) {
                Text(k, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) c.textStrong else c.textMuted)
            }
        }
    }
}

@Composable
private fun SheetLabel(text: String, top: Int) =
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = LocalBebekColors.current.textStrong, modifier = Modifier.padding(top = top.dp))

@Composable
internal fun SheetChip(text: String, selected: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    Row(
        Modifier.height(44.dp).clip(RoundedCornerShape(10.dp)).background(if (selected) cs.primaryContainer else c.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) cs.primary else c.border, RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (selected) Icon(icon ?: LineIcons.Check, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(16.dp))
        Text(text, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = if (selected) cs.onPrimaryContainer else c.textStrong)
    }
}

@Composable
private fun BigTempCounter(tenths: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    val c = LocalBebekColors.current
    @Composable
    fun Btn(t: String, f: () -> Unit) = Box(Modifier.size(52.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape).clickable(onClick = f), contentAlignment = Alignment.Center) {
        Text(t, fontSize = 24.sp, color = c.textStrong)
    }
    Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        Btn("−", onMinus)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${tenths / 10},${tenths % 10}", fontSize = 44.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = com.berkeozkul.babylog.ui.motion.TabularNums)
            Text(" °C", fontSize = 20.sp, color = c.textMuted, modifier = Modifier.padding(bottom = 7.dp))
        }
        Btn("+", onPlus)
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
