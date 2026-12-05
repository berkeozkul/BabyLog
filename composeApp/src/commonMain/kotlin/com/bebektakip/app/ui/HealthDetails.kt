package com.bebektakip.app.ui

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
import com.bebektakip.app.data.BackupIo
import com.bebektakip.app.data.Repository
import com.bebektakip.app.db.Baby
import com.bebektakip.app.model.DEV_ITEMS
import com.bebektakip.app.model.VACCINE_SCHEDULE
import com.bebektakip.app.report.buildDoctorReport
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
    val groups = VACCINE_SCHEDULE.sortedBy { it.monthDue }.groupBy { it.monthDue }
    val late = groups.entries.firstOrNull { (m, list) ->
        val due = birth?.plus(DatePeriod(months = m))
        due != null && due < today && list.any { it.key !in doneMap }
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
            val status = when { allDone -> "done"; isLate -> "late"; else -> "next" }
            Row(Modifier.fillMaxWidth().clickable {
                scope.launch { list.forEach { repo.setVaccineDone(it.key, !allDone) } }
            }.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Box(Modifier.padding(top = 4.dp).size(10.dp).clip(CircleShape).background(
                    when (status) { "done" -> c.action; "late" -> c.warning; else -> c.border },
                ))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (month == 0) "DOĞUM" else "$month. AY", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, color = c.textMuted)
                    Text(list.joinToString(" · ") { it.name }, fontSize = 16.sp, color = c.textStrong, modifier = Modifier.padding(top = 4.dp))
                    val sub = when {
                        allDone -> doneMap[list.first().key]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let { trShortDate(it) } ?: ""
                        isLate -> "${due?.let { trShortDate(it) }} · ${due!!.daysUntil(today)} gün geçti"
                        else -> due?.let { "~${trShortDate(it)}" } ?: ""
                    }
                    Text(sub, fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
                }
                StatusBadge(when (status) { "done" -> "Yapıldı"; "late" -> "Gecikti"; else -> "Sırada" }, status)
            }
            RowDivider(inset = 44)
        }
        FootNote("Takvim bilgilendirme amaçlıdır; özel aşılar ve tarihler için doktorunuza danışın. Bir aşı grubunu işaretlemek için satıra dokunun.")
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
internal fun HealthRecordSheet(initial: String = "Ateş", lastDoses: List<com.bebektakip.app.db.Event> = emptyList(), onDismiss: () -> Unit, onSave: (type: String, detail: String) -> Unit) {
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
                TimeField("Şimdi · ${sheetTime(now)}")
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
                TimeField("Şimdi · ${sheetTime(now)}")
                FieldLabel("Doz aralığı")
                ChoiceRow(listOf("4 sa", "6 sa", "8 sa", "12 sa"), "$remindHours sa", height = 44) { remindHours = it.removeSuffix(" sa").toInt() }
                Text("Doktorunuzun ya da prospektüsün belirttiği aralığı seçin.", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                    Text("Sonraki dozu hatırlat", fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                    DesignSwitch(remind) { remind = it }
                }
                val detail = listOfNotNull(med.trim(), "${doseTenths / 10},${doseTenths % 10} ml", "her $remindHours sa", if (remind) null else "sessiz").joinToString(" · ")
                val early = lastDoses.mapNotNull { com.bebektakip.app.model.parseMedDose(it) }
                    .filter { it.name.equals(med.trim(), ignoreCase = true) }.maxByOrNull { it.at }
                    ?.let { com.bebektakip.app.model.minutesBetween(it.at, now) }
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
                TimeField("Şimdi · ${sheetTime(now)}")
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

private const val KIND_APPT = "APPT"
private const val KIND_QUESTION = "QUESTION"
private const val KIND_NOTE = "NOTE"

@Composable
internal fun DoctorPage(repo: Repository, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val items by repo.doctorItems().collectAsState(initial = emptyList())
    val today = Repository.today()
    val appts = items.filter { it.kind == KIND_APPT }.sortedBy { it.date }
    val next = appts.firstOrNull { (runCatching { LocalDate.parse(it.date) }.getOrNull() ?: today) >= today }
    val questions = items.filter { it.kind == KIND_QUESTION }
    val notes = items.filter { it.kind == KIND_NOTE }.sortedByDescending { it.date }
    var adding by remember { mutableStateOf<String?>(null) }

    DetailPage("Doktor", onBack, modifier, action = "Ekle", onAction = { adding = KIND_APPT }) {
        Text("Yaklaşan randevu", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 10.dp))
        if (next != null) {
            val d = runCatching { LocalDate.parse(next.date) }.getOrNull()
            Column(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(10.dp)).padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BebekIcon(BebekIcons.Calendar, null, size = 14.dp, tint = c.action)
                    Spacer(Modifier.width(6.dp))
                    Text(d?.let { "${trLongDate(it).uppercase()} · ${today.daysUntil(it)} GÜN SONRA" } ?: next.date, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.action)
                }
                Text(next.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 6.dp))
                Text("Silmek için dokunun", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp).clickable { scope.launch { repo.deleteDoctorItem(next.id) } })
            }
        } else {
            Text("Planlanmış randevu yok.", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp))
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Sorulacaklar", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
            androidx.compose.material3.TextButton(onClick = { adding = KIND_QUESTION }) { Text("+ Soru", color = c.action, fontSize = 14.sp) }
        }
        RowDivider()
        if (questions.isEmpty()) FootNote("Aklınıza takılan soruları ekleyin; kontrolde unutmayın.", top = 10)
        questions.forEach { q ->
            val asked = q.done == 1L
            Row(
                Modifier.fillMaxWidth().clickable { scope.launch { repo.setDoctorDone(q.id, !asked) } }.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(20.dp).clip(RoundedCornerShape(4.dp)).background(if (asked) c.action else c.surface)
                        .border(1.5.dp, if (asked) c.action else c.textMuted, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center,
                ) { if (asked) BebekIcon(BebekIcons.Check, null, size = 14.dp, tint = c.actionContent, strokeWidth = 2.25f) }
                Spacer(Modifier.width(12.dp))
                Text(q.text, fontSize = 15.sp, color = if (asked) c.textMuted else c.textStrong,
                    textDecoration = if (asked) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f))
                Text("Sil", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.clickable { scope.launch { repo.deleteDoctorItem(q.id) } }.padding(start = 8.dp))
            }
            RowDivider()
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Önceki notlar", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
            androidx.compose.material3.TextButton(onClick = { adding = KIND_NOTE }) { Text("+ Not", color = c.action, fontSize = 14.sp) }
        }
        RowDivider()
        notes.forEach { n ->
            val d = runCatching { LocalDate.parse(n.date) }.getOrNull()
            ListRow(n.text, null, trailing = d?.let { trShortDate(it) }, chevron = false,
                end = { Text("Sil", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.clickable { scope.launch { repo.deleteDoctorItem(n.id) } }) })
        }
        Spacer(Modifier.height(24.dp))
    }

    adding?.let { kind ->
        var text by remember(kind) { mutableStateOf("") }
        var date by remember(kind) { mutableStateOf(today) }
        var picking by remember { mutableStateOf(false) }
        DesignSheet(when (kind) { KIND_APPT -> "Randevu ekle"; KIND_QUESTION -> "Soru ekle"; else -> "Not ekle" }, { adding = null }) {
            FieldLabel(when (kind) { KIND_APPT -> "Ne için?"; KIND_QUESTION -> "Soru"; else -> "Doktorun söyledikleri" })
            DesignInput(text, { text = it }, when (kind) { KIND_APPT -> "Örn. 4. ay kontrolü + aşılar"; KIND_QUESTION -> "Örn. D vitamini dozu değişecek mi?"; else -> "Not" }, focused = true)
            if (kind == KIND_APPT) {
                FieldLabel("Tarih")
                TimeField("${trLongDate(date)} ${date.year}") { picking = true }
            }
            PrimaryAction("Kaydet", enabled = text.isNotBlank()) {
                scope.launch { repo.addDoctorItem(kind, text.trim(), date.toString()); adding = null }
            }
        }
        if (picking) FutureDatePicker(date, { picking = false }) { date = it }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun FutureDatePicker(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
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
// Doktor raporu
// ---------------------------------------------------------------------------

@Composable
internal fun DoctorReportPage(repo: Repository, baby: Baby, backupIo: BackupIo, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    var range by remember { mutableStateOf("Son 30 gün") }
    var sleep by remember { mutableStateOf(true) }
    var feed by remember { mutableStateOf(true) }
    var health by remember { mutableStateOf(true) }
    var growth by remember { mutableStateOf(true) }
    var vaccine by remember { mutableStateOf(true) }
    var mom by remember { mutableStateOf(false) }
    val from = today.minus(if (range == "Son 7 gün") 7 else if (range == "Son 30 gün") 30 else 90, DateTimeUnit.DAY)
    val monthName = trLongDate(today).substringAfter(' ')

    DetailPage("Doktor raporu", onBack, modifier, subtitle = "PDF olarak paylaşılır", bottom = {
        val cc = LocalBebekColors.current
        androidx.compose.material3.Button(
            onClick = {
                scope.launch {
                    val types = buildSet {
                        if (sleep) addAll(listOf("SLEEP", "WAKE"))
                        if (feed) addAll(listOf("NURSE", "FEED", "FOOD", "DIAPER", "PUMP"))
                        if (health) addAll(listOf("TEMP", "MED", "SYMPTOM"))
                    }
                    val report = buildDoctorReport(
                        baby.name, from.toString(), today.toString(),
                        repo.eventsSince("${from}T00:00").filter { it.at <= "${today}T23:59:59" && it.type in types },
                    )
                    backupIo.shareText("${baby.name}_rapor_$monthName.html", report.printableHtml, "text/html")
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(10.dp),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = cc.action, contentColor = cc.actionContent),
        ) {
            BebekIcon(BebekIcons.Upload, null, size = 18.dp, tint = cc.actionContent)
            Spacer(Modifier.width(8.dp))
            Text("Oluştur ve paylaş", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            FieldLabel("Tarih aralığı")
            ChoiceRow(listOf("Son 7 gün", "Son 30 gün", "Son 90 gün"), range) { range = it }
            FieldLabel("Rapora dahil et")
        }
        SwitchRow("Uyku özeti", null, sleep) { sleep = it }
        SwitchRow("Beslenme ve bez", null, feed) { feed = it }
        SwitchRow("Ateş, ilaç, belirtiler", null, health) { health = it }
        SwitchRow("Büyüme ve persentiller", null, growth) { growth = it }
        SwitchRow("Aşı durumu", null, vaccine) { vaccine = it }
        SwitchRow("Anne bölümü", null, mom) { mom = it }
        Row(
            Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surface)
                .border(1.dp, c.border, RoundedCornerShape(10.dp)).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BebekIcon(BebekIcons.Doc, null, size = 28.dp, tint = c.textMuted)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("${baby.name}_rapor_$monthName.pdf", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.textStrong)
                Text("${trShortDate(from)} – ${trShortDate(today)}", fontSize = 13.sp, color = c.textMuted)
            }
        }
        FootNote("Anne bölümündeki bilgiler varsayılan olarak rapora eklenmez. Rapor tıbbi tanı yerine geçmez.", top = 0)
    }
}

// ---------------------------------------------------------------------------
// Diş takibi
// ---------------------------------------------------------------------------

private data class ToothGroup(val name: String, val keys: List<String>, val range: String)

private val TOOTH_ORDER = listOf(
    ToothGroup("Alt orta kesiciler", listOf("l_L0", "l_R0"), "6–10 ay"),
    ToothGroup("Üst orta kesiciler", listOf("u_L0", "u_R0"), "8–12 ay"),
    ToothGroup("Üst yan kesiciler", listOf("u_L1", "u_R1"), "9–13 ay"),
    ToothGroup("Alt yan kesiciler", listOf("l_L1", "l_R1"), "10–16 ay"),
    ToothGroup("İlk azılar", listOf("u_L3", "u_R3", "l_L3", "l_R3"), "13–19 ay"),
    ToothGroup("Köpek dişleri", listOf("u_L2", "u_R2", "l_L2", "l_R2"), "16–23 ay"),
    ToothGroup("İkinci azılar", listOf("u_L4", "u_R4", "l_L4", "l_R4"), "23–33 ay"),
)

@Composable
internal fun TeethPage(repo: Repository, baby: Baby, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val done by repo.teeth().collectAsState(initial = emptyList())
    val doneMap = done.associate { it.toothKey to it.date }
    val nextIndex = TOOTH_ORDER.indexOfFirst { g -> g.keys.any { it !in doneMap } }

    DetailPage("Diş takibi", onBack, modifier, subtitle = "${baby.name} · ${done.size} diş") {
        val ink = c.textStrong; val muted = c.textMuted; val border = c.border; val fill = c.action
        Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.width(220.dp).height(120.dp)) {
                drawRoundRect(border, cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.5.dp.toPx()))
                val tw = 8.dp.toPx(); val th = 11.dp.toPx(); val gap = 3.dp.toPx()
                listOf(true, false).forEach { upper ->
                    val positions = (-5..5).filter { it != 0 }
                    val total = positions.size * (tw + gap)
                    positions.forEachIndexed { i, p ->
                        val idx = kotlin.math.abs(p) - 1
                        val key = "${if (upper) "u" else "l"}_${if (p < 0) "L" else "R"}$idx"
                        val x = size.width / 2 - total / 2 + i * (tw + gap)
                        val y = if (upper) 10.dp.toPx() else size.height - 10.dp.toPx() - th
                        if (key in doneMap) drawRoundRect(fill, Offset(x, y), Size(tw, th), CornerRadius(2.dp.toPx()))
                        else drawRoundRect(muted.copy(alpha = 0.5f), Offset(x, y), Size(tw, th), CornerRadius(2.dp.toPx()),
                            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))))
                    }
                }
            }
            Text("Dolu: çıktı · kesik çizgi: sırada", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
        }
        Text("Sıra", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ink, modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 10.dp))
        RowDivider()
        TOOTH_ORDER.forEachIndexed { i, g ->
            val all = g.keys.all { it in doneMap }
            val date = g.keys.mapNotNull { doneMap[it] }.maxOrNull()?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ListRow(
                g.name,
                if (all) "Çıktı${date?.let { " · ${trShortDate(it)}" } ?: ""}" else "Genellikle ${g.range}",
                chevron = false,
                end = {
                    if (all) BebekIcon(BebekIcons.Check, "Çıktı", size = 18.dp, tint = c.action)
                    else Text(
                        "Çıktı", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ink,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, border, RoundedCornerShape(8.dp))
                            .clickable { scope.launch { g.keys.forEach { repo.setTooth(it, true) } } }.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                },
                onClick = if (all) ({ scope.launch { g.keys.forEach { repo.setTooth(it, false) } } }) else null,
            )
            if (i == nextIndex) Unit
        }
        FootNote("Diş çıkarma zamanları bebekten bebeğe çok değişir; aralıklar yalnızca yaygın dönemleri gösterir.")
    }
}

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

    DetailPage("Gelişim adımları", onBack, modifier, subtitle = "$ageMonths ay · ${doneKeys.size} / ${DEV_ITEMS.size} adım") {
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
