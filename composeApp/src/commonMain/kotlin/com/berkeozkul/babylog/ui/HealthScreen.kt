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
    APPTS("Doktor ve randevular"),
    CARE("Rutinler"),
    EMERGENCY("Acil durum kartı"),
    REPORT("Rapor"),
    ALL("Tüm sağlık kayıtları"),
}


@Composable
fun HealthScreen(repo: Repository, baby: Baby, backupIo: BackupIo, modifier: Modifier = Modifier, notifier: com.berkeozkul.babylog.notify.Notifier? = null, photoPicker: com.berkeozkul.babylog.photo.PhotoPicker? = null) {
    var tab by remember { mutableStateOf(HealthTab.GENERAL) }
    val back = { tab = HealthTab.GENERAL }
    androidx.compose.runtime.LaunchedEffect(HealthDeepLink.openReport) {
        if (HealthDeepLink.openReport) { tab = HealthTab.REPORT; HealthDeepLink.openReport = false }
    }
    androidx.compose.runtime.LaunchedEffect(HealthDeepLink.openFeature) {
        when (HealthDeepLink.openFeature) {
            "meds" -> tab = HealthTab.ILLNESS
            "vaccines" -> tab = HealthTab.VACCINES
            "appts" -> tab = HealthTab.APPTS
            "report" -> tab = HealthTab.REPORT
            "emergency" -> tab = HealthTab.EMERGENCY
            "fever", "symptom" -> { tab = HealthTab.GENERAL; return@LaunchedEffect }   // HealthHome kendisi açar
            else -> return@LaunchedEffect
        }
        HealthDeepLink.openFeature = null
    }
    androidx.compose.runtime.LaunchedEffect(HealthDeepLink.openDoctor) {
        if (HealthDeepLink.openDoctor) { tab = HealthTab.DOCTOR; HealthDeepLink.openDoctor = false }
    }
    com.berkeozkul.babylog.ui.motion.PageSwitch(tab, { it == HealthTab.GENERAL }, modifier) { t -> when (t) {
        HealthTab.VACCINES -> VaccineCalendarPage(repo, baby, back, Modifier.fillMaxSize(), notifier)
        HealthTab.ILLNESS -> HealthRecordsPage(repo, back, Modifier.fillMaxSize(), baby)
        HealthTab.DOCTOR -> DoctorPage(repo, baby, backupIo, back, Modifier.fillMaxSize(), notifier, photoPicker = photoPicker, onReport = { tab = HealthTab.REPORT }, onVaccines = { tab = HealthTab.VACCINES }, onMeds = { tab = HealthTab.ILLNESS })
        HealthTab.ALL -> HealthAllRecordsPage(repo, back, Modifier.fillMaxSize())
        HealthTab.APPTS -> AppointmentsPage(repo, backupIo, back, { tab = HealthTab.DOCTOR }, { tab = HealthTab.REPORT }, Modifier.fillMaxSize())
        HealthTab.EMERGENCY -> EmergencyCardPage(repo, baby.birthDate, backupIo, baby.name, back, Modifier.fillMaxSize())
        HealthTab.REPORT -> DoctorReportPage(repo, baby, backupIo, back, Modifier.fillMaxSize())
        HealthTab.CARE -> Column(Modifier.fillMaxSize()) {
            DetailPage("Günlük ilaç ve takviyeler", back, Modifier.weight(1f), scroll = false) { CareSection(repo, baby) }
        }
        else -> HealthHome(repo, baby, Modifier.fillMaxSize(), onNavigate = { tab = it })
    } }
}

private val HealthPageBackground: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.background



@Composable
private fun Modifier.border(top: androidx.compose.ui.unit.Dp = 0.dp, color: Color): Modifier =
    background(color).padding(top = top).background(HealthPageBackground)








// ---------------------------------------------------------------- Rutinler

@Composable
private fun CareSection(repo: Repository, baby: Baby) {
    val ageMonths = runCatching { LocalDate.parse(baby.birthDate).monthsUntil(Repository.today()) }.getOrNull() ?: 0
    LoadCustomCare(repo)
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<com.berkeozkul.babylog.model.CareItem?>(null) }
    if (adding) AddCareSheet(repo) { adding = false }
    editing?.let { EditCareSheet(repo, it) { editing = null } }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            MedicalSafetyBanner(
                title = "Acil belirtilerde bekleme",
                message = "Nefes almada güçlük, morarma, nöbet, uyandırılamama veya hızla kötüleşme varsa uygulama kaydıyla oyalanma; 112'yi ara ya da acile başvur.",
                critical = true,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item { Column(Modifier.padding(horizontal = 16.dp)) { DailyCareList(repo, CustomCare.forBaby(ageMonths), history = true) { editing = it } } }
        item {
            androidx.compose.material3.OutlinedButton({ adding = true }, Modifier.padding(horizontal = 16.dp).fillMaxWidth()) { Text("+ İlaç veya takviye ekle") }
        }
        item {
            Text(
                "Unuttuğun gün için yukarıdan günü seçip işaretle. Oklarla daha eski haftalara gidebilirsin.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

// ---------------------------------------------------------------- Hastalık









// ---------------------------------------------------------------- Dişler


// ---------------------------------------------------------------- Gelişim


