package com.berkeozkul.babylog.ui

import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Stairs
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.model.CARE_ITEMS
import com.berkeozkul.babylog.model.DEV_ITEMS
import com.berkeozkul.babylog.model.TEETH
import com.berkeozkul.babylog.model.VACCINE_SCHEDULE
import kotlinx.coroutines.launch
import com.berkeozkul.babylog.report.buildDoctorReport
import com.berkeozkul.babylog.report.buildDoctorReportText
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.minus
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant

internal enum class HealthTab(val title: String) {
    GENERAL("Genel"),
    VACCINES("Aşılar"),
    ILLNESS("Kayıtlar"),
    DOCTOR("Doktor"),
    DEV("Gelişim"),
    CARE("Rutinler"),
    TEETH("Dişler"),
    REPORT("Rapor"),
}

private val HEALTH_PRIMARY_TABS = listOf(
    HealthTab.GENERAL, HealthTab.VACCINES, HealthTab.ILLNESS, HealthTab.DOCTOR, HealthTab.DEV
)

@Composable
fun HealthScreen(repo: Repository, baby: Baby, backupIo: BackupIo, modifier: Modifier = Modifier, notifier: com.berkeozkul.babylog.notify.Notifier? = null, photoPicker: com.berkeozkul.babylog.photo.PhotoPicker? = null) {
    var tab by remember { mutableStateOf(HealthTab.GENERAL) }
    val back = { tab = HealthTab.GENERAL }
    androidx.compose.runtime.LaunchedEffect(HealthDeepLink.openReport) {
        if (HealthDeepLink.openReport) { tab = HealthTab.REPORT; HealthDeepLink.openReport = false }
    }
    com.berkeozkul.babylog.ui.motion.PageSwitch(tab, { it == HealthTab.GENERAL }, modifier) { t -> when (t) {
        HealthTab.VACCINES -> VaccineCalendarPage(repo, baby, back, Modifier.fillMaxSize(), notifier)
        HealthTab.ILLNESS -> HealthRecordsPage(repo, back, Modifier.fillMaxSize(), baby)
        HealthTab.DOCTOR -> DoctorPage(repo, baby, backupIo, back, Modifier.fillMaxSize(), notifier, photoPicker = photoPicker, onReport = { tab = HealthTab.REPORT }, onVaccines = { tab = HealthTab.VACCINES }, onMeds = { tab = HealthTab.ILLNESS })
        HealthTab.TEETH -> TeethPage(repo, baby, back, Modifier.fillMaxSize())
        HealthTab.DEV -> DevelopmentPage(repo, baby, back, Modifier.fillMaxSize(), photoPicker)
        HealthTab.REPORT -> DoctorReportPage(repo, baby, backupIo, back, Modifier.fillMaxSize())
        HealthTab.CARE -> Column(Modifier.fillMaxSize()) {
            DetailPage("Günlük takviyeler", back, Modifier.weight(1f), scroll = false) { CareSection(repo, baby) }
        }
        else -> HealthHome(repo, baby, Modifier.fillMaxSize(), onNavigate = { tab = it })
    } }
}

private val HealthPageBackground: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.background
private val HealthSurface: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.surface
private val HealthSubtle: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.surfaceSubtle
private val HealthOutline: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.border
private val HealthInk: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.textStrong
private val HealthMuted: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.textMuted
private val HealthTeal: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.action
private val HealthDanger: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.error
private val HealthWarning: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.warning
private val HealthSuccess: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.success

private fun healthAgeText(birthDate: String): String {
    val birth = runCatching { LocalDate.parse(birthDate) }.getOrNull() ?: return ""
    val age = birth.monthsUntil(Repository.today())
    val days = birth.plus(DatePeriod(months = age)).daysUntil(Repository.today())
    return "$age ay $days gün"
}

@Composable
private fun HealthOverview(repo: Repository, baby: Baby, onNavigate: (HealthTab) -> Unit) {
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    val temps by repo.eventsOfType("TEMP", 10).collectAsState(initial = emptyList())
    val doneVaccines by repo.vaccinesDone().collectAsState(initial = emptyList())
    val care by repo.careSince(today.toString()).collectAsState(initial = emptyList())
    val doctorItems by repo.doctorItems().collectAsState(initial = emptyList())
    val teeth by repo.teeth().collectAsState(initial = emptyList())
    val devDone by repo.devDone().collectAsState(initial = emptyList())
    val latestTemp = temps.firstOrNull()
    val latestTempValue = latestTemp?.detail?.replace("°C", "")?.trim()?.replace(',', '.')?.toDoubleOrNull()
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()
    val doneMap = doneVaccines.associate { it.vaccineKey to it.doneDate }
    val vaccineRows = VACCINE_SCHEDULE.mapNotNull { vaccine ->
        val due = birth?.plus(DatePeriod(months = vaccine.monthDue)) ?: return@mapNotNull null
        Triple(vaccine, due, doneMap[vaccine.key])
    }
    val overdue = vaccineRows.firstOrNull { (_, due, done) -> done == null && due < today }
    val next = vaccineRows.firstOrNull { (_, due, done) -> done == null && due >= today }
    val lastDone = vaccineRows.lastOrNull { (_, _, done) -> done != null }
    val routineItems = CARE_ITEMS.filter { !it.forMom }.take(2)

    LazyColumn(
        Modifier.fillMaxSize().background(HealthPageBackground),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
    ) {
        if (latestTemp != null && latestTempValue != null && isFever(latestTemp)) {
            item {
                HealthTemperatureAlert(
                    detail = latestTemp.detail ?: "Ateş kaydı",
                    time = hhmmOf(latestTemp.at),
                    olderThan3Months = birth == null || birth.plus(DatePeriod(months = 3)) <= today,
                    onDoctor = { onNavigate(HealthTab.DOCTOR) },
                    onMeasure = { onNavigate(HealthTab.ILLNESS) },
                )
            }
        }

        item {
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
                Text("Aşılar", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = HealthInk, modifier = Modifier.weight(1f))
                Text("T.C. Sağlık Bakanlığı takvimi", fontSize = 12.sp, color = HealthMuted)
            }
        }
        overdue?.let { (vaccine, due, _) ->
            item {
                HealthVaccineRow(
                    status = "GECİKTİ",
                    statusColor = HealthWarning,
                    title = vaccine.name,
                    subtitle = "Planlanan tarih $due · ${due.daysUntil(today)} gün geçti",
                    action = "Yapıldı olarak işaretle",
                    onAction = { scope.launch { repo.setVaccineDone(vaccine.key, true) } },
                    secondaryAction = "Randevu ekle",
                    onSecondaryAction = { onNavigate(HealthTab.DOCTOR) },
                )
            }
        }
        next?.let { (vaccine, due, _) ->
            item { HealthVaccineRow("SIRADA", HealthMuted, vaccine.name, "Planlanan tarih $due") }
        }
        lastDone?.let { (vaccine, _, doneDate) ->
            item { HealthVaccineRow("YAPILDI", HealthSuccess, vaccine.name, doneDate.orEmpty()) }
        }
        item {
            Text("Tüm aşıları gör", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = HealthTeal, modifier = Modifier.clickable { onNavigate(HealthTab.VACCINES) }.padding(horizontal = 20.dp, vertical = 12.dp))
        }

        item { Text("Günlük rutin", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = HealthInk, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }
        items(routineItems, key = { it.key }) { routine ->
            val checked = care.any { it.itemKey == routine.key && it.date == today.toString() }
            HealthRoutineRow(routine.name, routine.time, checked) { scope.launch { repo.setCare(routine.key, today.toString(), !checked) } }
        }

        item { Text("Kayıtlar ve doktor", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = HealthInk, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }
        item { HealthEntryRow(LineIcons.Thermometer, "Ateş, belirti ve ilaç", if (temps.isEmpty()) "" else "Bugün ${temps.size}") { onNavigate(HealthTab.ILLNESS) } }
        item { HealthEntryRow(LineIcons.Calendar, "Doktor randevuları", doctorItems.firstOrNull { it.kind == "APPT" }?.date.orEmpty()) { onNavigate(HealthTab.DOCTOR) } }
        item { HealthEntryRow(LineIcons.Question, "Doktora sorularım", "${doctorItems.count { it.kind == "QUESTION" }} soru") { onNavigate(HealthTab.DOCTOR) } }
        item { HealthEntryRow(LineIcons.Tooth, "Diş takibi", if (teeth.isEmpty()) "Henüz diş yok" else "${teeth.size} diş") { onNavigate(HealthTab.TEETH) } }
        item { HealthEntryRow(LineIcons.Steps, "Gelişim adımları", "${devDone.count { d -> DEV_ITEMS.any { it.key == d.itemKey } }} / ${DEV_ITEMS.size}") { onNavigate(HealthTab.DEV) } }
        item { HealthEntryRow(LineIcons.Report, "Doktor raporu oluştur", "PDF") { onNavigate(HealthTab.REPORT) } }
        item {
            Text(
                "BabyLog kayıt tutmanıza yardımcı olur; tıbbi tanı veya tedavi önermez ve doktor muayenesinin yerini tutmaz. Acil durumda 112'yi arayın.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = HealthMuted,
                modifier = Modifier.padding(20.dp).border(top = 1.dp, color = HealthOutline).padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun Modifier.border(top: androidx.compose.ui.unit.Dp = 0.dp, color: Color): Modifier =
    background(color).padding(top = top).background(HealthPageBackground)

@Composable
private fun HealthTemperatureAlert(detail: String, time: String, olderThan3Months: Boolean, onDoctor: () -> Unit, onMeasure: () -> Unit) {
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(HealthSurface)
            .border(1.5.dp, HealthDanger, RoundedCornerShape(14.dp)),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(LineIcons.Warning, contentDescription = null, tint = HealthDanger, modifier = Modifier.size(22.dp))
            Spacer(Modifier.size(12.dp))
            Column {
                Text("$detail ateş kaydedildi", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = HealthInk)
                Text("Kayıt: bugün $time", fontSize = 14.sp, color = HealthMuted)
            }
        }
        Column(Modifier.fillMaxWidth().background(HealthSubtle).border(0.5.dp, HealthOutline).padding(16.dp)) {
            Text("GENEL BİLGİ", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = HealthMuted)
            Text(
                if (olderThan3Months) "3 aydan büyük bebeklerde ateş tek başına acil olmayabilir. Beslenmeyi reddediyor, alışılmadık derecede uykulu ya da nefes almakta zorlanıyorsa doktorunuzu arayın; çok halsizse 112'yi arayın."
                else "3 aydan küçük bebeklerde 38 °C ve üzeri ateş doktor değerlendirmesi gerektirir. Doktorunuzu hemen arayın; çok halsizse 112'yi arayın.",
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = HealthInk,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onDoctor,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HealthTeal, contentColor = LocalBebekColors.current.actionContent),
                ) { Text("Doktoru ara", fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                Button(
                    onClick = onMeasure,
                    modifier = Modifier.weight(1f).height(48.dp).border(1.dp, HealthOutline, RoundedCornerShape(10.dp)),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HealthSurface, contentColor = HealthInk),
                ) { Text("Ölçüm ekle", fontSize = 15.sp) }
            }
        }
    }
}

@Composable
private fun HealthVaccineRow(
    status: String,
    statusColor: Color,
    title: String,
    subtitle: String,
    action: String? = null,
    onAction: () -> Unit = {},
    secondaryAction: String? = null,
    onSecondaryAction: () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().background(HealthSurface).border(0.5.dp, HealthOutline).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(6.dp)).then(
                if (status == "GECİKTİ") Modifier.border(1.dp, statusColor, RoundedCornerShape(6.dp)) else Modifier.background(if (status == "YAPILDI") LocalBebekColors.current.successContainer else HealthSubtle)
            ).padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (status == "YAPILDI") {
                Icon(LineIcons.Check, contentDescription = null, tint = statusColor, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(status, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = statusColor)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = HealthInk)
            Text(subtitle, fontSize = 14.sp, lineHeight = 20.sp, color = HealthMuted)
            if (action != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(action, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = HealthTeal, modifier = Modifier.clickable(onClick = onAction).padding(top = 12.dp, bottom = 10.dp))
                    if (secondaryAction != null) {
                        Text(secondaryAction, fontSize = 15.sp, color = HealthTeal, modifier = Modifier.clickable(onClick = onSecondaryAction).padding(top = 12.dp, bottom = 10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthRoutineRow(title: String, time: String, checked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().border(0.5.dp, HealthOutline).clickable(onClick = onClick).height(56.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(if (checked) HealthTeal else Color.Transparent)
                .border(if (checked) 0.dp else 1.5.dp, HealthInk, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Icon(LineIcons.Check, contentDescription = null, tint = LocalBebekColors.current.actionContent, modifier = com.berkeozkul.babylog.ui.motion.popOn(true).size(14.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 16.sp, color = HealthInk, modifier = Modifier.weight(1f))
        Text(time.ifEmpty { if (checked) "Tamamlandı" else "Bekliyor" }, fontSize = 14.sp, color = HealthMuted, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun HealthEntryRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, meta: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().border(0.5.dp, HealthOutline).clickable(onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(24.dp).height(56.dp), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = HealthMuted, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 16.sp, color = HealthInk, modifier = Modifier.weight(1f))
        if (meta.isNotBlank()) Text(meta, fontSize = 14.sp, color = HealthMuted)
        Spacer(Modifier.width(8.dp))
        Icon(LineIcons.ChevronRight, contentDescription = null, tint = HealthMuted, modifier = Modifier.size(16.dp))
    }
}



@Composable
private fun ReportSection(repo: Repository, baby: Baby, backupIo: BackupIo) {
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    var from by remember { mutableStateOf(today.minus(7, DateTimeUnit.DAY).toString()) }
    var to by remember { mutableStateOf(today.toString()) }
    var message by remember { mutableStateOf<String?>(null) }
    var includeCare by remember { mutableStateOf(true) }
    var includeHealth by remember { mutableStateOf(true) }
    var includeMom by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Doktor raporu", style = MaterialTheme.typography.titleLarge)
            Text(
                "Uyku, beslenme, bez, ateş, ilaç ve belirti kayıtlarını seçtiğin tarih aralığında dışa aktar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(from, { from = it }, label = { Text("Başlangıç") }, modifier = Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
                OutlinedTextField(to, { to = it }, label = { Text("Bitiş") }, modifier = Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = HealthSurface), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Text("Rapora dahil edilecekler", fontWeight = FontWeight.SemiBold, color = HealthInk)
                    listOf("Bakım kayıtları" to includeCare, "Sağlık kayıtları" to includeHealth, "Anne bölümü" to includeMom).forEachIndexed { index, item ->
                        Row(Modifier.fillMaxWidth().clickable { when (index) { 0 -> includeCare = !includeCare; 1 -> includeHealth = !includeHealth; else -> includeMom = !includeMom } }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(item.second, modifier = com.berkeozkul.babylog.ui.motion.popOn(item.second), onCheckedChange = { checked -> when (index) { 0 -> includeCare = checked; 1 -> includeHealth = checked; else -> includeMom = checked } })
                            Text(item.first, color = HealthInk)
                        }
                    }
                    Text("Anne bölümü gizlilik nedeniyle varsayılan olarak kapalıdır.", fontSize = 12.sp, color = HealthMuted)
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().border(1.dp, HealthOutline, RoundedCornerShape(14.dp)).padding(14.dp)) {
                Text("Rapor önizlemesi", fontWeight = FontWeight.SemiBold, color = HealthInk)
                Text("$from – $to", fontSize = 14.sp, color = HealthMuted)
                Text(listOfNotNull(if (includeCare) "Bakım" else null, if (includeHealth) "Sağlık" else null, if (includeMom) "Anne" else null).joinToString(" · "), fontSize = 14.sp, color = HealthMuted)
            }
        }
        item {
            Button(
                onClick = {
                    scope.launch {
                        val report = buildDoctorReportText(
                            baby.name, from, to,
                            repo.eventsSince("${from}T00:00").filter { it.at <= "${to}T23:59:59" },
                        )
                        backupIo.shareText("${baby.name}-saglik-$from-$to.csv", report.csv, "text/csv")
                        message = "CSV raporu hazırlandı."
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("CSV paylaş") }
        }
        item {
            Button(
                onClick = {
                    scope.launch {
                        val report = buildDoctorReportText(
                            baby.name, from, to,
                            repo.eventsSince("${from}T00:00").filter { it.at <= "${to}T23:59:59" },
                        )
                        backupIo.shareText("${baby.name}-saglik-$from-$to.html", report.printableHtml, "text/html")
                        message = "Yazdırılabilir rapor hazırlandı; paylaşım menüsünden PDF olarak kaydedebilirsin."
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            ) { Text("Yazdır / PDF olarak kaydet") }
        }
        message?.let { item { Text(it, color = BebekColors.Success, style = MaterialTheme.typography.bodySmall) } }
        item {
            Text(
                "Bu rapor ebeveyn kayıtlarından oluşturulur ve tıbbi tanı yerine geçmez.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------- Rutinler

@Composable
private fun CareSection(repo: Repository, baby: Baby) {
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    val since = today.minus(6, DateTimeUnit.DAY)
    val care by repo.careSince(since.toString()).collectAsState(initial = emptyList())
    val ageMonths = runCatching { LocalDate.parse(baby.birthDate).monthsUntil(today) }.getOrNull() ?: 0

    LoadCustomCare(repo)
    val items = CustomCare.forBaby(ageMonths)
    var adding by remember { mutableStateOf(false) }
    var removeKey by remember { mutableStateOf<String?>(null) }
    if (adding) AddCareSheet(repo) { adding = false }
    removeKey?.let { k ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { removeKey = null },
            title = { Text("Takviye silinsin mi?") },
            text = { Text("Listeden kalkar; geçmiş işaretler silinmez.") },
            confirmButton = { androidx.compose.material3.TextButton({ scope.launch { CustomCare.remove(repo, k) }; removeKey = null }) { Text("Sil") } },
            dismissButton = { androidx.compose.material3.TextButton({ removeKey = null }) { Text("Vazgeç") } },
        )
    }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {

        item {
            MedicalSafetyBanner(
                title = "Acil belirtilerde bekleme",
                message = "Nefes almada güçlük, morarma, nöbet, uyandırılamama veya hızla kötüleşme varsa uygulama kaydıyla oyalanma; 112'yi ara ya da acile başvur.",
                critical = true,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        items(items, key = { it.key }) { item ->
            val doneToday = care.any { it.itemKey == item.key && it.date == today.toString() }
            Card(
                Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clickable {
                        scope.launch { repo.setCare(item.key, today.toString(), !doneToday) }
                    },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(LineIcons.Pill, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        // Son 7 gün noktaları
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (0..6).forEach { i ->
                                val d = since.plus(DatePeriod(days = i))
                                val done = care.any { it.itemKey == item.key && it.date == d.toString() }
                                Box(
                                    Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (done) BebekColors.Success
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                )
                            }
                        }
                    }
                    if (item.key.startsWith("c_")) androidx.compose.material3.TextButton({ removeKey = item.key }) { Text("Sil") }
                    Checkbox(
                        checked = doneToday, modifier = com.berkeozkul.babylog.ui.motion.popOn(doneToday),
                        onCheckedChange = { checked ->
                            scope.launch { repo.setCare(item.key, today.toString(), checked) }
                        }
                    )
                }
            }
        }
        item {
            androidx.compose.material3.OutlinedButton({ adding = true }, Modifier.padding(horizontal = 16.dp).fillMaxWidth()) { Text("+ Takviye ekle") }
        }
        item {
            Text(
                "Her gün verildiğinde işaretle; noktalar son 7 günü gösterir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

// ---------------------------------------------------------------- Hastalık

private val MED_CHIPS = listOf("Parasetamol", "İbuprofen", "Antibiyotik", "Serum fizyolojik")
private val DOSE_CHIPS = listOf("2,5 ml", "5 ml", "7,5 ml", "10 ml", "1 ölçek", "1 damla")
private val SYMPTOM_CHIPS = listOf(
    "Burun akıntısı", "Öksürük", "Kusma", "İshal",
    "Döküntü", "Huzursuzluk", "İştahsızlık",
)

/** İlaç adına göre en erken tekrar aralığı (saat). 0 = bilinen aralık yok. */
private fun medMinHours(name: String): Int {
    val n = name.lowercase()
    return when {
        listOf("parasetamol", "parol", "calpol", "tylol", "ateş").any { it in n } -> 4
        listOf("i̇buprofen", "ibuprofen", "dolven", "nurofen", "pedifen").any { it in n } -> 6
        else -> 0
    }
}

private fun hhmmOf(at: String): String = runCatching {
    val dt = LocalDateTime.parse(at)
    "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"
}.getOrDefault("")

private fun hoursSince(at: String): Double? = runCatching {
    val tz = kotlinx.datetime.TimeZone.currentSystemDefault()
    val then = LocalDateTime.parse(at).toInstant(tz)
    val now = Repository.now().toInstant(tz)
    (now - then).inWholeMinutes / 60.0
}.getOrNull()

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IllnessSection(repo: Repository) {
    val scope = rememberCoroutineScope()
    val temps by repo.eventsOfType("TEMP", 30).collectAsState(initial = emptyList())
    val meds by repo.eventsOfType("MED", 40).collectAsState(initial = emptyList())
    val symptoms by repo.eventsOfType("SYMPTOM", 40).collectAsState(initial = emptyList())

    var temp by remember { mutableStateOf("") }
    var medName by remember { mutableStateOf("") }
    var medDose by remember { mutableStateOf<String?>(null) }

    // Zaman çizelgesi: üç tür tek listede, en yeni üstte
    val timeline = remember(temps, meds, symptoms) {
        (temps + meds + symptoms).sortedByDescending { it.at }.take(40)
    }

    // Son doz uyarısı: her ilaç için son verilen + en erken tekrar
    val lastDoseByMed = remember(meds) {
        meds.groupBy { it.detail?.substringBefore("·")?.trim()?.lowercase() ?: "" }
            .mapNotNull { (_, list) -> list.maxByOrNull { it.at } }
    }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {

        // ---- Son doz uyarı kartları ----
        items(lastDoseByMed, key = { "dose_${it.id}" }) { last ->
            val name = last.detail?.substringBefore("·")?.trim() ?: return@items
            val minH = medMinHours(name)
            if (minH == 0) return@items
            val since = hoursSince(last.at) ?: return@items
            val tooSoon = since < minH
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (tooSoon) Color(0xFFFDE3E3) else BebekColors.DiaperBg
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(if (tooSoon) LineIcons.Clock else LineIcons.Check, null, tint = if (tooSoon) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.size(12.dp))
                    Column {
                        Text(
                            "$name — son doz ${hhmmOf(last.at)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val remaining = minH - since
                        Text(
                            if (tooSoon)
                                "Kayıtlı genel aralığa ${formatHours(remaining)} var; doktorun planı esas alınır."
                            else "Kayıtlı genel aralık doldu; bu, yeni dozun güvenli olduğu anlamına gelmez.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (tooSoon) BebekColors.Danger else BebekColors.Success
                        )
                    }
                }
            }
        }

        // ---- Ateş girişi ----
        item {
            val focus = androidx.compose.ui.platform.LocalFocusManager.current
            val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
            Row(
                Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = temp,
                    onValueChange = { temp = it },
                    label = { Text("Ateş (°C)") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
                Button(
                    onClick = {
                        val v = temp.replace(',', '.').toDoubleOrNull()
                        if (v != null && v in 30.0..45.0) {
                            focus.clearFocus(); keyboard?.hide()
                            scope.launch {
                                repo.addEvent("TEMP", temp.replace('.', ',') + " °C")
                                temp = ""
                            }
                        }
                    },
                    shape = MaterialTheme.shapes.medium
                ) { Text("Ekle", fontWeight = FontWeight.Bold) }
            }
        }

        // ---- İlaç girişi ----
        item {
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("İlaç ver", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Yalnızca doktorun önerdiği ilaç ve dozu kaydet. Uygulama doz hesaplamaz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MED_CHIPS.forEach { m ->
                            HealthChip(m, medName == m, Color(0xFF3F6DB0), Color(0xFFE3EEFD)) {
                                medName = if (medName == m) "" else m
                            }
                        }
                    }
                    OutlinedTextField(
                        value = medName,
                        onValueChange = { medName = it },
                        label = { Text("İlaç adı") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DOSE_CHIPS.forEach { d ->
                            HealthChip(d, medDose == d, Color(0xFF3F6DB0), Color(0xFFE3EEFD)) {
                                medDose = if (medDose == d) null else d
                            }
                        }
                    }
                    Button(
                        onClick = {
                            if (medName.isNotBlank()) {
                                val detail = listOfNotNull(medName.trim(), medDose).joinToString(" · ")
                                scope.launch {
                                    repo.addEvent("MED", detail)
                                    medName = ""; medDose = null
                                }
                            }
                        },
                        enabled = medName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF3F6DB0), contentColor = Color.White
                        )
                    ) { Text("Kaydet (${hhmmNow()})", fontWeight = FontWeight.Bold) }
                }
            }
        }

        // ---- Belirti çipleri ----
        item {
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Belirti ekle", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SYMPTOM_CHIPS.forEach { s ->
                            HealthChip(s, false, Color(0xFFC2772E), Color(0xFFFDEEDD)) {
                                scope.launch { repo.addEvent("SYMPTOM", s) }
                            }
                        }
                    }
                    Text(
                        "Belirtiye dokun — anında kaydedilir.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // ---- Birleşik zaman çizelgesi ----
        if (timeline.isNotEmpty()) {
            item {
                Text(
                    "Hastalık günlüğü",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
        items(timeline, key = { it.id }) { e ->
            val style = eventStyle(e.type)
            val value = e.detail?.replace("°C", "")?.trim()?.replace(',', '.')?.toDoubleOrNull()
            val hotFever = value != null && isFever(e)
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (hotFever) Color(0xFFFDE3E3) else MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(style.icon, contentDescription = null, tint = if (hotFever) BebekColors.Danger else style.fg, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            e.detail ?: style.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hotFever) BebekColors.Danger else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "${style.label} · ${e.at.take(10)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        hhmmOf(e.at),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        item {
            Text(
                "38 °C üzeri sürerse ya da bebek 3 aydan küçükse vakit kaybetmeden doktora başvur. " +
                    "İlaç aralığı uyarıları geneldir; doktorun talimatı önce gelir.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

private fun hhmmNow(): String {
    val n = Repository.now()
    return "${n.hour.toString().padStart(2, '0')}:${n.minute.toString().padStart(2, '0')}"
}

private fun formatHours(h: Double): String {
    val totalMin = (h * 60).toInt().coerceAtLeast(0)
    val hh = totalMin / 60
    val mm = totalMin % 60
    return when {
        hh == 0 -> "$mm dk"
        mm == 0 -> "$hh sa"
        else -> "$hh sa $mm dk"
    }
}

@Composable
private fun HealthChip(text: String, selected: Boolean, fg: Color, bg: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) fg else bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else fg
        )
    }
}

// ---------------------------------------------------------------- Dişler

@Composable
private fun TeethSection(repo: Repository) {
    val scope = rememberCoroutineScope()
    val done by repo.teeth().collectAsState(initial = emptyList())
    val doneMap = done.associate { it.toothKey to it.date }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "${done.size} / 20 diş çıktı",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    listOf(true, false).forEach { upper ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TEETH.filter { it.upper == upper }
                                .sortedBy { it.position }
                                .forEach { tooth ->
                                    val isDone = doneMap.containsKey(tooth.key)
                                    Box(
                                        Modifier
                                            .size(26.dp)
                                            .clip(
                                                if (upper) RoundedCornerShape(
                                                    topStart = 13.dp, topEnd = 13.dp,
                                                    bottomStart = 5.dp, bottomEnd = 5.dp
                                                ) else RoundedCornerShape(
                                                    topStart = 5.dp, topEnd = 5.dp,
                                                    bottomStart = 13.dp, bottomEnd = 13.dp
                                                )
                                            )
                                            .background(
                                                if (isDone) BebekColors.NurseFg
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            )
                                            .clickable {
                                                scope.launch { repo.setTooth(tooth.key, !isDone) }
                                            }
                                    )
                                }
                        }
                    }
                    Text(
                        "Çıkan dişe dokun — tarihiyle kaydedilir.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        items(
            done.sortedByDescending { it.date },
            key = { it.toothKey }
        ) { t ->
            val tooth = TEETH.firstOrNull { it.key == t.toothKey } ?: return@items
            Row(
                Modifier.padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(LineIcons.Pill, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(8.dp))
                Text(
                    "${tooth.name} — ${t.date}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Gelişim

@Composable
private fun DevSection(repo: Repository, baby: Baby) {
    val scope = rememberCoroutineScope()
    val done by repo.devDone().collectAsState(initial = emptyList())
    val doneKeys = done.associate { it.itemKey to it.date }
    val ageMonths = runCatching {
        LocalDate.parse(baby.birthDate).monthsUntil(Repository.today())
    }.getOrNull() ?: 0

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                "Her bebek kendi hızında gelişir; bu liste genel bir rehberdir. Bir basamak yaş aralığını belirgin aştıysa doktoruna danış.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
        items(DEV_ITEMS, key = { it.key }) { item ->
            val isDone = doneKeys.containsKey(item.key)
            val isCurrent = ageMonths in item.monthFrom..item.monthTo
            val isPast = !isDone && ageMonths > item.monthTo
            Card(
                Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clickable { scope.launch { repo.setDev(item.key, !isDone) } },
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        isCurrent && !isDone -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isDone, modifier = com.berkeozkul.babylog.ui.motion.popOn(isDone),
                        onCheckedChange = { checked ->
                            scope.launch { repo.setDev(item.key, checked) }
                        }
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.text,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Text(
                            "${item.monthFrom}-${item.monthTo} ay" +
                                (doneKeys[item.key]?.let { " · yapıldı: $it" } ?: "") +
                                (if (isPast) " · henüz işaretlenmedi" else ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPast) BebekColors.Danger
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

