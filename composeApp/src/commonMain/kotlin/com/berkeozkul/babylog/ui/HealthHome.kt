package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.model.CARE_ITEMS
import com.berkeozkul.babylog.model.DEV_ITEMS
import com.berkeozkul.babylog.model.VACCINE_SCHEDULE
import com.berkeozkul.babylog.model.activeMedDoses
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant

private val WD_SHORT = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
private val MON_CAPS = listOf("OCA", "ŞUB", "MAR", "NİS", "MAY", "HAZ", "TEM", "AĞU", "EYL", "EKİ", "KAS", "ARA")

private fun periodLabel(m: Int) = if (m == 0) "Doğum" else "$m. ay"

/** Sağlık ana ekranı (tasarım: Sağlık · yeniden tasarım). */
@Composable
internal fun HealthHome(repo: Repository, baby: Baby, modifier: Modifier, onNavigate: (HealthTab) -> Unit) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    val now = Repository.now()
    val temps by repo.eventsOfType("TEMP", 10).collectAsState(initial = emptyList())
    val meds by repo.eventsOfType("MED", 40).collectAsState(initial = emptyList())
    val symptoms by repo.eventsOfType("SYMPTOM", 10).collectAsState(initial = emptyList())
    val doneVaccines by repo.vaccinesDone().collectAsState(initial = emptyList())
    val doctorItems by repo.doctorItems().collectAsState(initial = emptyList())
    val teeth by repo.teeth().collectAsState(initial = emptyList())
    val devDone by repo.devDone().collectAsState(initial = emptyList())
    var record by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(HealthDeepLink.openFeature) {
        when (HealthDeepLink.openFeature) { "fever" -> record = "Ateş"; "symptom" -> record = "Belirti"; else -> return@LaunchedEffect }
        HealthDeepLink.openFeature = null
    }

    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()
    val doneMap = doneVaccines.associate { it.vaccineKey to it.doneDate }
    val periods = VACCINE_SCHEDULE.groupBy { it.monthDue }.entries.sortedBy { it.key }.map { (m, list) ->
        Triple(m, birth?.plus(DatePeriod(months = m)), list.all { it.key in doneMap })
    }
    val donePeriods = periods.count { it.third }
    val nextPeriod = periods.firstOrNull { !it.third }
    val overdue = nextPeriod?.second?.let { it < today } == true

    // Ateş uyarısı: son 24 saatte 38 °C ve üzeri
    val fever = temps.firstOrNull()?.let { e ->
        val v = e.detail?.substringBefore("°")?.trim()?.replace(',', '.')?.toDoubleOrNull()
        val at = runCatching { LocalDateTime.parse(e.at) }.getOrNull()
        if (v != null && isFever(e) && at != null && minutesBetween(at, now) < 24 * 60) Triple(e, v, at) else null
    }
    val under3m = birth == null || birth.plus(DatePeriod(months = 3)) > today
    val newborn = birth != null && birth.daysUntil(today) <= 30 && "hepb_0" !in doneMap

    val appts = doctorItems.filter { it.kind == "APPT" && it.done == 0L }
        .mapNotNull { a -> runCatching { LocalDate.parse(a.date) }.getOrNull()?.let { it to a } }
        .filter { it.first >= today }.sortedBy { it.first }
    val nextAppt = appts.firstOrNull()
    val openQuestions = doctorItems.count { it.kind == "QUESTION" && it.done == 0L }
    val hasDoctor = doctorItems.isNotEmpty()
    val activeMeds = activeMedDoses(meds, now)
    val routines = CARE_ITEMS.filter { !it.forMom && it.key !in CustomCare.hidden }
    val devCount = devDone.count { d -> DEV_ITEMS.any { it.key == d.itemKey } }
    val careDone by repo.careSince(today.minus(DatePeriod(days = 14)).toString()).collectAsState(initial = emptyList())
    val babyCare = careDone.mapNotNull { d -> (CARE_ITEMS + CustomCare.items).firstOrNull { it.key == d.itemKey && !it.forMom }?.let { item ->
        val t = item.time.takeIf { it.matches(Regex("\\d{2}:\\d{2}")) } ?: "00:00"
        "${d.date}T$t" to (item to d.date)
    } }
    val recent: List<Pair<String, Any>> = ((temps + meds + symptoms).map { it.at to (it as Any) } +
        doneVaccines.map { it.doneDate to (it as Any) } + babyCare).sortedByDescending { it.first }.take(3)

    LazyColumn(modifier.fillMaxSize().background(c.background), contentPadding = PaddingValues(bottom = 12.dp)) {
        item { TabTopBar(repo, baby, "Sağlık", extra = listOf(TopBarAction(BtIcons.Rapor, "Doktor raporu") { onNavigate(HealthTab.REPORT) })) }
        // Durum
        item {
            when {
                fever != null -> FeverCard(fever.second, fever.third, fever.first.detail, temps.size <= 1, under3m, now,
                    onDoctor = { onNavigate(HealthTab.DOCTOR) }, onMeasure = { record = "Ateş" })
                newborn -> NewbornCard { scope.launch { repo.setVaccineDone("hepb_0", true) } }
                overdue -> StatusCard("Geciken aşı var",
                    nextPeriod?.let { (m, d, _) -> "${periodLabel(m)} aşıları${d?.let { " · ${trShortDate(it)}" }.orEmpty()}" }.orEmpty(), warn = true,
                ) { onNavigate(HealthTab.VACCINES) }
                else -> StatusCard(
                    "Takipte her şey güncel",
                    nextAppt?.let { (d, a) -> "Sıradaki: ${a.text} · ${trShortDate(d)}${a.m().time?.let { ", $it" }.orEmpty()}" }
                        ?: nextPeriod?.let { (m, d, _) -> "Sıradaki: ${periodLabel(m)} aşıları${d?.let { " · ${trShortDate(it)}" }.orEmpty()}" }
                        ?: "Tüm aşı dönemleri tamamlandı",
                    warn = false,
                ) { if (nextAppt != null) onNavigate(HealthTab.DOCTOR) else onNavigate(HealthTab.VACCINES) }
            }
        }
        // Günlük takviyeler (D vitamini, demir): tek dokunuşla "bugün verildi".
        item {
            val todayS = today.toString()
            val care by repo.careSince(todayS).collectAsState(initial = emptyList())
            val ageM = runCatching { kotlinx.datetime.LocalDate.parse(baby.birthDate).let { b -> (today.year - b.year) * 12 + (today.monthNumber - b.monthNumber) - (if (today.dayOfMonth < b.dayOfMonth) 1 else 0) } }.getOrNull() ?: 0
            LoadCustomCare(repo)
            val daily = CustomCare.forBaby(ageM)
            var adding by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            if (adding) AddCareSheet(repo) { adding = false }
            run {
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Günlük takviyeler", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                        Text("Geçmiş", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.clickable { onNavigate(HealthTab.CARE) }.padding(4.dp))
                    }
                    daily.forEach { item ->
                        val done = care.any { it.itemKey == item.key && it.date == todayS }
                        Row(
                            Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(if (done) c.actionContainer else c.surfaceSubtle)
                                .clickable { scope.launch { repo.setCare(item.key, todayS, !done) } }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(if (done) LineIcons.Check else LineIcons.Pill, null, tint = c.action, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(item.name, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                            Text(if (done) "Bugün verildi" else "Ver · işaretle", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (done) c.action else c.textMuted)
                        }
                    }
                    Text("+ Takviye ekle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                        modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).clickable { adding = true }.padding(vertical = 8.dp, horizontal = 4.dp))
                }
            }
        }
        // Hızlı kayıt
        item {
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickBtn(BtIcons.Ates, "Ateş ölç", Modifier.weight(1f)) { record = "Ateş" }
                QuickBtn(LineIcons.Health, "Belirti ekle", Modifier.weight(1f)) { record = "Belirti" }
            }
        }
        // Aşı takvimi
        if (!newborn) item {
            HCard(Modifier.padding(top = 14.dp).clickable { onNavigate(HealthTab.VACCINES) }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(BtIcons.Asi, null, tint = c.textStrong, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Aşılar", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                    Text("$donePeriods / ${periods.size} dönem", fontSize = 13.sp, color = c.textMuted)
                }
                Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    periods.forEach { (_, _, done) ->
                        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (done) c.action else c.border))
                    }
                }
                Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        periods.filter { it.third }.takeLast(2).joinToString(" · ") { "${periodLabel(it.first)} ✓" }.ifEmpty { "Henüz işaretlenmedi" },
                        fontSize = 13.sp, color = c.textMuted,
                    )
                    nextPeriod?.let { (m, d, _) ->
                        Text(
                            buildAnnotatedString {
                                append("Sıradaki: ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = if (overdue) c.warning else c.textStrong)) {
                                    append(periodLabel(m) + (d?.let { " · ${trShortDate(it)}" } ?: ""))
                                }
                            },
                            fontSize = 13.sp, color = c.textMuted,
                        )
                    }
                }
            }
        }
        // Bölümler
        item {
            val lastMed = meds.maxByOrNull { it.at }
            val medSub = lastMed?.let { e ->
                val at = runCatching { LocalDateTime.parse(e.at) }.getOrNull()
                val name = e.detail?.substringBefore(" · ")?.trim().orEmpty().ifEmpty { "İlaç" }
                "$name · ${at?.let { (if (it.date == today) "bugün " else trShortDate(it.date) + " ") + sheetTime(it) + " verildi" }.orEmpty()}"
            } ?: "Henüz kayıt yok"
            val rows = listOf(
                Triple(BtIcons.Ilac, "İlaç ve vitaminler", medSub) to HealthTab.ILLNESS,
                Triple(BtIcons.Ilac, "Günlük takviyeler", "Son 7 gün · düzenle") to HealthTab.CARE,
                Triple(BtIcons.Doktor, "Doktor ve randevular", "Randevu, sorular, takvim") to HealthTab.APPTS,
                Triple(BtIcons.Rapor, "Doktor raporu", "PDF oluştur") to HealthTab.REPORT,
                Triple(LineIcons.Warning, "Acil durum kartı", "Kan grubu · alerji · kişiler") to HealthTab.EMERGENCY,
            )
            Column(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp)),
            ) {
                rows.forEachIndexed { i, (t, tab) ->
                    if (i > 0) Box(Modifier.padding(start = 64.dp).fillMaxWidth().height(1.dp).background(c.border))
                    SectionRow(t.first, t.second, t.third) { onNavigate(tab) }
                }
            }
        }
        // Randevu
        item {
            if (nextAppt != null) {
                val (d, a) = nextAppt
                val m = a.m()
                HCard(Modifier.padding(top = 14.dp).clickable { onNavigate(HealthTab.DOCTOR) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(
                            Modifier.width(52.dp).drawBehind { drawLine(c.border, androidx.compose.ui.geometry.Offset(size.width, 0f), androidx.compose.ui.geometry.Offset(size.width, size.height), 1.dp.toPx()) }
                                .padding(end = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(MON_CAPS[d.monthNumber - 1], fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.action)
                            Text("${d.dayOfMonth}", fontSize = 24.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            Text(WD_SHORT[d.dayOfWeek.ordinal], fontSize = 12.sp, color = c.textMuted)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(a.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            val line = listOfNotNull(m.time, m.doctor ?: m.place).joinToString(" · ")
                            if (line.isNotBlank()) Text(line, fontSize = 14.sp, color = c.textMuted)
                            if (openQuestions > 0) Text("$openQuestions soru hazır", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.padding(top = 4.dp))
                        }
                        Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
                    }
                }
            } else if (hasDoctor) {
                HCard(Modifier.padding(top = 14.dp).clickable { onNavigate(HealthTab.DOCTOR) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(BtIcons.Doktor, null, tint = c.textMuted, modifier = Modifier.size(22.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Yaklaşan randevu yok", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            Text(if (openQuestions > 0) "$openQuestions soru hazır · randevu ekleyin" else "Randevu ekleyin", fontSize = 14.sp, color = c.textMuted)
                        }
                        Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
                    }
                }
            } else {
                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp).fillMaxWidth()
                        .drawBehind {
                            drawRoundRect(c.border, cornerRadius = CornerRadius(14.dp.toPx()),
                                style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
                        }.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(BtIcons.Doktor, null, tint = c.textMuted, modifier = Modifier.size(24.dp))
                    Text("Doktorunuzu ekleyin", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 8.dp))
                    Text("Randevular, sorular ve raporlar için.", fontSize = 14.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                    OutlineBtn("Doktor ekle", Modifier.padding(top = 12.dp)) { onNavigate(HealthTab.DOCTOR) }
                }
            }
        }
        // Son kayıtlar
        run {
            item {
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp).fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Text("Son sağlık kayıtları", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                    Text("Tümü", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onNavigate(HealthTab.ALL) }.padding(horizontal = 8.dp, vertical = 12.dp))
                }
            }
            if (recent.isEmpty()) item {
                EmptyLayout(EmptySection.HEALTH, "Henüz sağlık kaydı yok", "Ateş, ilaç ya da aşı eklediğinizde burada görünür.",
                    "Ateş kaydet") { onNavigate(HealthTab.ILLNESS) }
            }
            recent.forEach { (k, x) ->
                when (x) {
                    is Pair<*, *> -> item(key = "c$k") {
                        val item = x.first as com.berkeozkul.babylog.model.CareItem
                        val d = runCatching { LocalDate.parse(x.second as String) }.getOrNull()
                        CareRecentRow(item.name.substringBefore(" ·"), listOfNotNull(d?.let { if (it == today) "Bugün" else trShortDate(it) }, item.time.takeIf { it.isNotBlank() }).joinToString(" "))
                    }
                    is Event -> item(key = "r${x.id}") { RecentRow(x, today) }
                    is com.berkeozkul.babylog.db.VaccineDone -> item(key = "v${x.vaccineKey}$k") { VaccineRow(x, today) }
                }
            }
        }
        item {
            Text(
                "BabyLog kayıt tutmanıza yardımcı olur, tanı koymaz ve doktor muayenesinin yerini tutmaz. Acil durumda 112.",
                fontSize = 12.sp, lineHeight = 17.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp),
            )
        }
    }
    record?.let { kind ->
        HealthRecordSheet(initial = kind, lastDoses = meds, onDismiss = { record = null }) { type, detail ->
            scope.launch { repo.addEvent(type, detail); record = null }
        }
    }
}

private fun minutesBetween(a: LocalDateTime, b: LocalDateTime): Long {
    val tz = TimeZone.currentSystemDefault()
    return (b.toInstant(tz) - a.toInstant(tz)).inWholeMinutes
}

@Composable
private fun HCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(
        Modifier.padding(horizontal = 20.dp).then(modifier).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
    ) { content() }
}

@Composable
private fun StatusCard(title: String, body: String, warn: Boolean, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (warn) c.surface else c.actionContainer)
            .let { if (warn) it.border(1.5.dp, c.warning, RoundedCornerShape(14.dp)) else it }
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(if (warn) c.surfaceSubtle else c.surface), contentAlignment = Alignment.Center) {
            Icon(if (warn) LineIcons.Warning else LineIcons.Check, null, tint = if (warn) c.warning else c.action, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(body, fontSize = 14.sp, color = c.textStrong.copy(alpha = .85f))
        }
    }
}

@Composable
private fun FeverCard(value: Double, at: LocalDateTime, detail: String?, first: Boolean, under3m: Boolean, now: LocalDateTime, onDoctor: () -> Unit, onMeasure: () -> Unit) {
    val c = LocalBebekColors.current
    val mins = minutesBetween(at, now)
    val ago = when { mins < 60 -> "$mins dk önce"; mins < 24 * 60 -> "${mins / 60} sa önce"; else -> "dün" }
    val place = detail?.substringAfter("·", "")?.trim().orEmpty()
    val v = ((value * 10).toInt()).let { "${it / 10},${it % 10}" }
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.5.dp, c.warning, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
                Icon(BtIcons.Ates, null, tint = c.warning, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("$v °C · $ago", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(listOf(place, if (first) "ilk ateş kaydı" else "").filter { it.isNotBlank() }.joinToString(" · ").ifEmpty { "Ateş kaydı" }, fontSize = 14.sp, color = c.textMuted)
            }
        }
        Text(
            if (under3m) "3 aydan küçük bebeklerde ateş (koltuk altı 37,5 °C, makat 38 °C ve üzeri) varsa doktorunuzu hemen arayın."
            else "Beslenmeyi reddediyor, çok uykulu ya da nefes almakta zorlanıyorsa doktorunuzu arayın. Çok halsizse 112.",
            fontSize = 14.sp, lineHeight = 20.sp, color = c.textStrong, modifier = Modifier.padding(top = 10.dp),
        )
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(c.action).clickable(onClick = onDoctor).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(BtIcons.Telefon, null, tint = c.actionContent, modifier = Modifier.size(18.dp))
                Text("Doktoru ara", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.actionContent)
            }
            OutlineBtn("Yeniden ölç", onClick = onMeasure)
        }
    }
}

@Composable
private fun NewbornCard(onHepB: () -> Unit) {
    val c = LocalBebekColors.current
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(BtIcons.Asi, null, tint = c.action, modifier = Modifier.size(16.dp))
            Text("AŞI TAKVİMİ HAZIR", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .26.sp, color = c.action)
        }
        Text(
            "Doğum tarihine göre T.C. Sağlık Bakanlığı takvimi oluşturuldu. Hastanede yapılan Hepatit B aşısını işaretleyin.",
            fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong, modifier = Modifier.padding(top = 8.dp),
        )
        PrimaryAction("Hepatit B yapıldı", top = 12.dp, onClick = onHepB)
    }
}


@Composable
private fun QuickBtn(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, null, tint = c.textStrong, modifier = Modifier.size(20.dp))
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
    }
}

@Composable
private fun SectionRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.textStrong, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(sub, fontSize = 13.sp, color = c.textMuted, maxLines = 1)
        }
        Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
    }
}


@Composable
private fun OutlineBtn(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong) }
}

@Composable
private fun RecentRow(e: Event, today: LocalDate) {
    val c = LocalBebekColors.current
    val at = runCatching { LocalDateTime.parse(e.at) }.getOrNull()
    val icon = when (e.type) { "TEMP" -> BtIcons.Ates; "MED" -> BtIcons.Ilac; else -> LineIcons.Health }
    val title = when (e.type) {
        "TEMP" -> "Ateş ${e.detail?.substringBefore("·")?.trim().orEmpty()}"
        "MED" -> e.detail?.substringBefore(" · her")?.trim().orEmpty().ifEmpty { "İlaç" }
        else -> e.detail.orEmpty().ifEmpty { "Belirti" }
    }
    val v = if (e.type == "TEMP") e.detail?.substringBefore("°")?.trim()?.replace(',', '.')?.toDoubleOrNull() else null
    val day = at?.let { if (it.date == today) "Bugün" else trShortDate(it.date) }
    val sub = listOfNotNull(day?.let { d -> at.let { "$d ${sheetTime(it)}" } }, e.author).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().drawBehind { drawLine(c.border, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.textStrong, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.textStrong, maxLines = 1)
            Text(sub, fontSize = 13.sp, color = c.textMuted)
        }
        if (v != null) Text(if (isFever(e)) "Ateş" else "Normal", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (isFever(e)) c.warning else c.success)
    }
}

@Composable
private fun VaccineRow(v: com.berkeozkul.babylog.db.VaccineDone, today: LocalDate) {
    val c = LocalBebekColors.current
    val name = VACCINE_SCHEDULE.firstOrNull { it.key == v.vaccineKey }?.name?.replace(" — ", " ") ?: "Aşı"
    val d = runCatching { LocalDate.parse(v.doneDate.take(10)) }.getOrNull()
    Row(
        Modifier.fillMaxWidth().drawBehind { drawLine(c.border, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
            Icon(BtIcons.Asi, null, tint = c.textStrong, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.textStrong, maxLines = 1)
            Text(d?.let { if (it == today) "Bugün" else trShortDate(it) }.orEmpty(), fontSize = 13.sp, color = c.textMuted)
        }
        Text("Yapıldı", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.success)
    }
}

@Composable
private fun CareRecentRow(title: String, sub: String) {
    val c = LocalBebekColors.current
    Row(
        Modifier.fillMaxWidth().drawBehind { drawLine(c.border, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
            Icon(BtIcons.Vitamin, null, tint = c.textStrong, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.textStrong, maxLines = 1)
            Text(sub, fontSize = 13.sp, color = c.textMuted)
        }
    }
}

/** "Son sağlık kayıtları › Tümü": ateş, ilaç, belirti, aşı ve takviyeler tarih sırasıyla. */
@Composable
internal fun HealthAllRecordsPage(repo: Repository, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val today = Repository.today()
    val temps by repo.eventsOfType("TEMP", 200).collectAsState(initial = emptyList())
    val meds by repo.eventsOfType("MED", 300).collectAsState(initial = emptyList())
    val symptoms by repo.eventsOfType("SYMPTOM", 200).collectAsState(initial = emptyList())
    val vaccines by repo.vaccinesDone().collectAsState(initial = emptyList())
    val care by repo.careSince(today.minus(DatePeriod(days = 90)).toString()).collectAsState(initial = emptyList())
    val careRows = care.mapNotNull { d -> (CARE_ITEMS + CustomCare.items).firstOrNull { it.key == d.itemKey && !it.forMom }?.let { item ->
        val t = item.time.takeIf { it.matches(Regex("\\d{2}:\\d{2}")) } ?: "00:00"
        "${d.date}T$t" to (item to d.date)
    } }
    val all: List<Pair<String, Any>> = ((temps + meds + symptoms).map { it.at to (it as Any) } +
        vaccines.map { it.doneDate to (it as Any) } + careRows).sortedByDescending { it.first }
    DetailPage("Tüm sağlık kayıtları", onBack, modifier, subtitle = "${all.size} kayıt") {
        if (all.isEmpty()) Text("Henüz sağlık kaydı yok.", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(20.dp))
        all.forEach { (_, x) ->
            when (x) {
                is Pair<*, *> -> {
                    val item = x.first as com.berkeozkul.babylog.model.CareItem
                    val d = runCatching { LocalDate.parse(x.second as String) }.getOrNull()
                    CareRecentRow(item.name.substringBefore(" ·"), listOfNotNull(d?.let { if (it == today) "Bugün" else trShortDate(it) }, item.time.takeIf { it.isNotBlank() }).joinToString(" "))
                }
                is Event -> RecentRow(x, today)
                is com.berkeozkul.babylog.db.VaccineDone -> VaccineRow(x, today)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
