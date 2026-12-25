package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.report.*
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

// ---------------------------------------------------------------------------
// Doktor raporu (NewReport): bölüm seçimi → A4 önizleme → paylaş
// ---------------------------------------------------------------------------

@Composable
internal fun DoctorReportPage(repo: Repository, baby: Baby, backupIo: BackupIo, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    var purpose by remember { mutableStateOf(ReportPurpose.ROUTINE) }
    var range by remember { mutableStateOf("7 gün") }
    var customFrom by remember { mutableStateOf(today.minus(30, DateTimeUnit.DAY)) }
    var customTo by remember { mutableStateOf(today) }
    var picking by remember { mutableStateOf(0) } // 1 başlangıç, 2 bitiş
    var preview by remember { mutableStateOf<PdfDoc?>(null) }
    var present by remember { mutableStateOf(false) }
    var s by remember { mutableStateOf(ReportSections()) }
    var qTouched by remember { mutableStateOf(false) }
    var addQ by remember { mutableStateOf(false) }
    var fix by remember { mutableStateOf<com.berkeozkul.babylog.db.Event?>(null) }
    var reload by remember { mutableStateOf(0) }
    var savedMsg by remember { mutableStateOf<String?>(null) }

    val span = when (range) { "14 gün" -> 14; "30 gün" -> 30; else -> 7 }
    val from = today.minus(span - 1, DateTimeUnit.DAY)
    val to = today

    val growth by repo.growth().collectAsState(initial = emptyList())
    val vaccines by repo.vaccinesDone().collectAsState(initial = emptyList())
    val doctor by repo.doctorItems().collectAsState(initial = emptyList())
    val events by produceState<List<com.berkeozkul.babylog.db.Event>?>(null, from, to, reload) {
        value = repo.eventsSince("${from}T00:00").filter { it.at <= "${to}T23:59:59" }
    }
    val prevFrom = from.minus(span, DateTimeUnit.DAY)
    val prevEvents by produceState(emptyList<com.berkeozkul.babylog.db.Event>(), from, reload) {
        value = repo.eventsSince("${prevFrom}T00:00").filter { it.at < "${from}T00:00" }
    }
    val careRows by repo.careSince(from.toString()).collectAsState(initial = emptyList())
    LoadCustomCare(repo)
    val ageMonths = runCatching { LocalDate.parse(baby.birthDate.take(10)).let { b -> (today.year - b.year) * 12 + (today.monthNumber - b.monthNumber) } }.getOrDefault(0)
    val careItems = CustomCare.forBaby(ageMonths)
    val anyEver by produceState<Boolean?>(null) { value = repo.eventsSince("2000-01-01T00:00").isNotEmpty() }

    val input = ReportInput(
        baby, from, to, events.orEmpty(), growth, vaccines.associate { it.vaccineKey to it.doneDate },
        doctor, today, purpose,
        prevEvents = prevEvents,
        careDone = careRows.groupBy { com.berkeozkul.babylog.model.careBaseKey(it.itemKey) }.mapValues { (_, l) -> l.map { it.date }.toSet() },
        careNames = careItems.associate { it.key to it.name },
        careTimes = careItems.associate { it.key to CustomCare.timesOf(it.key) },
        careDoses = careRows.filter { com.berkeozkul.babylog.model.careDoseNo(it.itemKey) <= CustomCare.timesOf(com.berkeozkul.babylog.model.careBaseKey(it.itemKey)) }
            .groupingBy { com.berkeozkul.babylog.model.careBaseKey(it.itemKey) }.eachCount(),
    )
    val growthCount = input.growthInRange().size
    val healthCount = input.healthEvents().size
    val overdue = input.overdueVaccines().size
    val qCount = input.questions().size
    val hasGrowth = growth.isNotEmpty()
    val cov = if (events != null) input.coverage() else null
    val bad = input.badNursing()
    val fileName = reportFileName(baby, today)
    val questionsOn = if (qTouched) s.questions else qCount > 0
    val sections = s.copy(growth = s.growth && hasGrowth, questions = questionsOn && qCount > 0)

    val backMod = com.berkeozkul.babylog.ui.motion.rememberBackEnter(present || preview != null, rootIsDetailPage = true)
    if (present) {
        com.berkeozkul.babylog.ui.motion.PageEnter { PresentPage(input, sections, onBack = { present = false }, modifier = modifier) }
        return
    }
    preview?.let { doc ->
        ReportPreviewPage(
            doc, fileName, savedMsg, onBack = { preview = null; savedMsg = null }, onEdit = { preview = null; savedMsg = null },
            onShare = { backupIo.sharePdf(fileName, doc) },
            onSave = { backupIo.savePdf(fileName, doc) { savedMsg = it } },
            onPrint = { backupIo.printPdf(fileName, doc) },
            onPresent = { present = true },
            modifier = modifier,
        )
        return
    }
    @Suppress("NAME_SHADOWING") val modifier = modifier.then(backMod)

    if (anyEver == false && growth.isEmpty()) {
        DetailPage("Doktor raporu", onBack, modifier, scroll = false) {
            Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 130.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).clip(RoundedCornerShape(32.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(32.dp)), contentAlignment = Alignment.Center) {
                    BebekIcon(BebekIcons.Doc, null, size = 28.dp, tint = c.textMuted)
                }
                Text("Rapor için henüz kayıt yok", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
                Text(
                    "En az birkaç günlük uyku, beslenme veya sağlık kaydı girdiğinizde doktorunuzla paylaşabileceğiniz 5 sayfalık grafikli bir rapor hazırlarız.",
                    fontSize = 16.sp, lineHeight = 24.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
                )
                PrimaryAction("Bugün'e git", top = 20.dp) { onBack() }
            }
        }
        return
    }

    DetailPage("Doktor raporu", onBack, modifier, subtitle = "PDF · 5 sayfa", bottom = {
        PrimaryAction("Önizle", enabled = events != null) {
            scope.launch { preview = buildReportPdf(input).withFonts(loadPdfFonts()) }
        }
    }) {
        @Composable fun Head(t: String, meta: String = "") {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
                Text(t, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                if (meta.isNotEmpty()) Text(meta, fontSize = 13.sp, color = c.textMuted)
            }
        }
        val cs = androidx.compose.material3.MaterialTheme.colorScheme
        Head("Rapor ne için?")
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReportPurpose.entries.forEach { p ->
                val sel = p == purpose
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if (sel) cs.primaryContainer else c.surface)
                        .border(if (sel) 2.dp else 1.dp, if (sel) cs.primary else c.border, RoundedCornerShape(14.dp))
                        .clickable { purpose = p; range = if (p == ReportPurpose.ILLNESS) "7 gün" else range }
                        .semantics { selected = sel }
                        .padding(12.dp),
                ) {
                    val fg = if (sel) cs.onPrimaryContainer else c.textStrong
                    Text(p.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = fg)
                    Text(if (p == ReportPurpose.ROUTINE) "Büyüme, aşı, düzen" else "Ateş, belirti, ilaç", fontSize = 12.sp, color = fg.copy(alpha = 0.8f))
                }
            }
        }
        val period = if (from.year == to.year && from.month == to.month) "${from.dayOfMonth}–${to.dayOfMonth} ${MONTHS[to.monthNumber - 1].take(3)}"
            else "${from.dayOfMonth} ${MONTHS[from.monthNumber - 1].take(3)} – ${to.dayOfMonth} ${MONTHS[to.monthNumber - 1].take(3)}"
        Head("Dönem", period)
        Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(4.dp)) {
            listOf("7 gün", "14 gün", "30 gün").forEach { o ->
                val sel = o == range
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(9.dp)).background(if (sel) c.surface else Color.Transparent)
                        .clickable { range = o }.semantics { selected = sel },
                    contentAlignment = Alignment.Center,
                ) { Text(o, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (sel) c.textStrong else c.textMuted) }
            }
        }
        if (range == "30 gün") Text("30 günde grafikler haftalık toplanır.", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 6.dp))
        if (false) {
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to customFrom, 2 to customTo).forEach { (i, d) ->
                    Box(
                        Modifier.weight(1f).padding(top = 8.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                            .border(1.dp, c.border, RoundedCornerShape(10.dp)).clickable { picking = i }.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) { Text(trShortDate(d) + " ${d.year}", fontSize = 15.sp, color = c.textStrong) }
                }
            }
        }
        // Eksik veri notu (tasarımdaki gri not kutusu)
        val notes = buildList {
            if (cov != null && cov.excluded.any { it.second == "eksik kayıt" }) add("${cov.excluded.count { it.second == "eksik kayıt" }} günde beslenme ve bez kaydı az. Bu günler ortalamalara katılmaz, raporda belirtilir.")
            if (bad.isNotEmpty()) add("${bad.size} emzirme kaydı bitmemiş ya da 90 dakikadan uzun; süre ortalamasına katılmaz.")
        }
        if (notes.isNotEmpty()) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).padding(horizontal = 12.dp, vertical = 10.dp)) {
                notes.forEach { n ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        androidx.compose.material3.Icon(LineIcons.Info, null, modifier = Modifier.size(18.dp), tint = c.textMuted)
                        Text(n, fontSize = 13.sp, lineHeight = 18.sp, color = c.textStrong)
                    }
                }
                bad.take(3).forEach { e ->
                    Row(Modifier.padding(start = 28.dp, top = 6.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Emzirme · ${e.at.take(10).let { runCatching { trShortDate(LocalDate.parse(it)) }.getOrDefault(it) }} ${e.at.drop(11).take(5)}",
                            fontSize = 13.sp, color = c.textMuted, modifier = Modifier.weight(1f),
                        )
                        Text("Düzelt", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.clickable { fix = e }.padding(4.dp))
                    }
                }
            }
        }
        Head("İçerik", "6 bölüm")
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))) {
            @Composable fun Item(first: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: @Composable () -> Unit, checked: Boolean, onChange: (Boolean) -> Unit) {
                if (!first) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    androidx.compose.material3.Icon(icon, null, modifier = Modifier.size(22.dp), tint = c.textMuted)
                    Column(Modifier.weight(1f)) { Text(title, fontSize = 15.sp, color = c.textStrong); sub() }
                    DesignSwitch(checked, onChange)
                }
            }
            @Composable fun Sub(t: String) = Text(t, fontSize = 13.sp, color = c.textMuted)
            Item(true, BtIcons.NavBuyume, "Büyüme", { Sub(if (growthCount > 0) "$growthCount ölçüm · persentil" else if (growth.isNotEmpty()) "Son ölçüm · persentil" else "Ölçüm yok") }, s.growth && hasGrowth) { if (hasGrowth) s = s.copy(growth = it) }
            Item(false, BtIcons.Uyku, "Uyku", { Sub("Gece / gündüz ortalaması") }, s.sleep) { s = s.copy(sleep = it) }
            Item(false, BtIcons.Biberon, "Beslenme ve bez", { Sub("Günlük ortalamalar") }, s.feed) { s = s.copy(feed = it) }
            Item(false, BtIcons.Ates, "Ateş ve ilaç", { Sub(if (healthCount == 0) "Kayıt yok" else "$healthCount kayıt") }, s.health) { s = s.copy(health = it) }
            Item(false, BtIcons.Asi, "Aşılar", { Sub(if (overdue == 0) "Güncel" else "$overdue gecikmiş") }, s.vaccines) { s = s.copy(vaccines = it) }
            Item(false, BtIcons.Soru, "Doktora sorularım", {
                if (qCount == 0) Row {
                    Sub("Henüz soru yok · ")
                    Text("ekle", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.clickable { addQ = true })
                } else Sub("$qCount soru")
            }, questionsOn && qCount > 0) { if (qCount == 0) addQ = true else { qTouched = true; s = s.copy(questions = it) } }
        }
        Spacer(Modifier.height(20.dp))
    }


    if (picking != 0) PastDatePicker(if (picking == 1) customFrom else customTo, onDismiss = { picking = 0 }) { dd ->
        if (picking == 1) { customFrom = dd; if (customTo < dd) customTo = dd } else { customTo = dd; if (customFrom > dd) customFrom = dd }
        picking = 0
    }
    if (addQ) {
        var text by remember { mutableStateOf("") }
        DesignSheet("Soru ekle", onDismiss = { addQ = false }) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                DesignInput(text, { text = it }, "Örn. Gece uyanmaları normal mi?")
                PrimaryAction("Kaydet", enabled = text.isNotBlank(), top = 16.dp) {
                    scope.launch { addDoctorQuestion(repo, text.trim()); qTouched = false; addQ = false }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
    fix?.let { e ->
        var min by remember(e.id) { mutableStateOf(parseMinutes(e.detail).coerceIn(1, 90).takeIf { parseMinutes(e.detail) in 1..90 } ?: 15) }
        DesignSheet("Emzirme süresini düzelt", onDismiss = { fix = null }, subtitle = e.at.replace('T', ' ').take(16)) {
            Column(Modifier.padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Stepper("$min", "dk", onMinus = { min = (min - 1).coerceAtLeast(1) }, onPlus = { min = (min + 1).coerceAtMost(90) })
                PrimaryAction("Kaydet", top = 16.dp) {
                    scope.launch {
                        val side = e.detail?.replace(Regex("""\d+(?:[.,]\d+)?\s*sa|\d+\s*dk"""), "")?.trim()?.trim('·', ',', ' ').orEmpty()
                        repo.updateEventDetail(e.id, if (side.isBlank()) "$min dk" else "$side · $min dk")
                        fix = null; reload++
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ReportPreviewPage(
    doc: PdfDoc, fileName: String, savedMsg: String?, onBack: () -> Unit, onEdit: () -> Unit,
    onShare: () -> Unit, onSave: () -> Unit, onPrint: () -> Unit, onPresent: () -> Unit, modifier: Modifier,
) {
    val c = LocalBebekColors.current
    var sheet by remember { mutableStateOf(false) }
    DetailPage("Önizleme", onBack, modifier, subtitle = "$fileName · ${doc.pages.size} sayfa", scroll = false, bottom = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(10.dp))
                    .clickable(onClick = onEdit).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Düzenle", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong) }
            PrimaryAction("Paylaş", modifier = Modifier.weight(1f), top = 0.dp) { sheet = true }
        }
    }) {
        Column(Modifier.fillMaxSize()) {
            var zoom by remember { mutableStateOf(1f) }
            var pan by remember { mutableStateOf(Offset.Zero) }
            Box(
                Modifier.padding(top = 12.dp).fillMaxWidth().background(c.surfaceSubtle).padding(vertical = 16.dp)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, p, z, _ ->
                            zoom = (zoom * z).coerceIn(1f, 4f)
                            pan = if (zoom == 1f) Offset.Zero else pan + p
                        }
                    },
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y },
                    verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    doc.pages.forEachIndexed { i, ops ->
                        PdfPagePreview(ops, Modifier.width(320.dp).aspectRatio(PdfDoc.W / PdfDoc.H).shadow(5.dp).background(Color.White))
                    }
                }
            }
            Text("Yakınlaştırmak için iki parmakla açın", fontSize = 12.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            savedMsg?.let { Text("Kaydedildi: $it", fontSize = 12.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) }
        }
    }
    if (sheet) {
        DesignSheet("Raporu paylaş", onDismiss = { sheet = false }) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                listOf(
                    Triple(LineIcons.Chat, "WhatsApp / mesaj", "PDF olarak") to onShare,
                    Triple(LineIcons.Doc, "Dosyalara kaydet", "") to onSave,
                    Triple(PrinterIcon, "Yazdır", "A4") to onPrint,
                    Triple(LineIcons.Eye, "Muayenede ekranda göster", "Büyük yazı") to onPresent,
                ).forEachIndexed { i, (r, f) ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                    Row(
                        Modifier.fillMaxWidth().clickable { sheet = false; f() }.padding(horizontal = 4.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        androidx.compose.material3.Icon(r.first, null, modifier = Modifier.size(22.dp), tint = c.textStrong)
                        Text(r.second, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                        if (r.third.isNotEmpty()) Text(r.third, fontSize = 13.sp, color = c.textMuted)
                    }
                }
                Text(
                    "Rapor bebeğinizin sağlık bilgilerini içerir; yalnızca doktorunuzla paylaşın.",
                    fontSize = 12.sp, color = c.textMuted, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 34.dp),
                )
            }
        }
    }
}

private val PrinterIcon get() = BebekIcons.line("M7 8.5 V3.5 h10 v5M7 17.5 H5 a2 2 0 0 1 -2 -2 v-5 a2 2 0 0 1 2 -2 h14 a2 2 0 0 1 2 2 v5 a2 2 0 0 1 -2 2 h-2M7 14 h10 v6.5 H7z")


/** Muayenede göster: telefonu doktora uzatmak için büyük yazılı tam ekran özet. */
@Composable
private fun PresentPage(input: ReportInput, s: ReportSections, onBack: () -> Unit, modifier: Modifier) = with(input) {
    val c = LocalBebekColors.current
    val st = stats()
    DetailPage(baby.name, onBack, modifier, subtitle = "${ageText()} · ${dm(from)} – ${dm(to)}") {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            @Composable fun Big(label: String, value: String, warn: Boolean = false) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (warn) c.warningContainer else c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(18.dp)) {
                    Text(label, fontSize = 17.sp, color = c.textMuted)
                    Text(value, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold, color = if (warn) c.warning else c.textStrong)
                }
            }
            if (purpose == ReportPurpose.ILLNESS || s.health) st.maxTemp?.let { Big("En yüksek ateş", "${fmt1(it)} °C", it >= 38.0) }
            st.lastWeight?.let { Big("Son kilo · ${dm(it.first)}", "${fmt1(it.second)} kg") }
            if (s.sleep) st.sleepMin?.let { Big("Günlük uyku (ort.)", hm(it)) }
            if (s.feed) st.feeds?.let { Big("Günlük beslenme (ort.)", "${fmt1(it)} kez") }
            if (s.feed) st.diapers?.let { Big("Günlük bez (ort.)", "${fmt1(it)}") }
            if (s.health) healthEvents().takeLast(6).reversed().forEach { e ->
                Text("${e.at.drop(5).take(11).replace('T', ' ')}  ${e.detail.orEmpty()}", fontSize = 20.sp, lineHeight = 28.sp, color = c.textStrong)
            }
            if (s.vaccines) overdueVaccines().forEach { v -> Big("Gecikmiş aşı", v.def.name, true) }
            if (s.questions) questions().forEach { q -> Text("• ${q.text}", fontSize = 22.sp, lineHeight = 30.sp, color = c.textStrong) }
            Text("${st.days} tam gün ortalaması", fontSize = 15.sp, color = c.textMuted)
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** Source Sans 3 baytları (PDF'e gömülür). */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
internal suspend fun loadPdfFonts(): Map<Int, ByteArray> = buildMap {
    listOf(400 to "regular", 500 to "medium", 600 to "semibold", 700 to "bold").forEach { (w, n) ->
        runCatching { babylog.composeapp.generated.resources.Res.readBytes("font/source_sans_3_$n.ttf") }.getOrNull()?.let { put(w, it) }
    }
}


/** Bir PDF sayfasını ekranda çizer (platform PDF'iyle aynı işlem listesi). */
@Composable
fun PdfPagePreview(ops: List<PdfOp>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val family = sourceSans()
    Canvas(modifier) {
        val k = size.width / PdfDoc.W
        val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3f * k, 2.5f * k))
        fun pathOf(pts: List<Pair<Float, Float>>) = Path().apply { pts.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * k, y * k) else lineTo(x * k, y * k) } }
        ops.forEach { op ->
            when (op) {
                is PdfOp.Text -> {
                    val layout = measurer.measure(
                        op.text,
                        TextStyle(fontSize = (op.size * k).toSp(), fontWeight = FontWeight(op.weight), color = Color(op.color), fontFamily = family, fontFeatureSettings = "tnum"),
                        softWrap = false,
                    )
                    val x = when { op.center -> op.x * k - layout.size.width / 2f; op.alignRight -> op.x * k - layout.size.width; else -> op.x * k }
                    drawText(layout, topLeft = Offset(x, op.y * k - layout.firstBaseline))
                }
                is PdfOp.Line -> drawLine(Color(op.color), Offset(op.x1 * k, op.y1 * k), Offset(op.x2 * k, op.y2 * k), op.width * k, pathEffect = if (op.dashed) dash else null)
                is PdfOp.Poly -> drawPath(pathOf(op.points), Color(op.color), style = Stroke(op.width * k, pathEffect = if (op.dashed) dash else null))
                is PdfOp.Fill -> drawPath(pathOf(op.points).apply { close() }, Color(op.color))
                is PdfOp.Arc -> drawArc(
                    Color(op.color), op.startDeg, op.sweepDeg, false,
                    Offset((op.cx - op.r) * k, (op.cy - op.r) * k), androidx.compose.ui.geometry.Size(op.r * 2 * k, op.r * 2 * k), style = Stroke(op.width * k),
                )
                is PdfOp.Dot -> drawCircle(Color(op.color), op.r * k, Offset(op.x * k, op.y * k))
                is PdfOp.Image -> drawRect(Color(0xFFE6E6E6), Offset(op.x * k, op.y * k), androidx.compose.ui.geometry.Size(op.w * k, op.h * k))
                is PdfOp.Rect -> {
                    val tl = Offset(op.x * k, op.y * k); val sz = androidx.compose.ui.geometry.Size(op.w * k, op.h * k)
                    val cr = androidx.compose.ui.geometry.CornerRadius(op.r * k)
                    if (op.fill) drawRoundRect(Color(op.color), tl, sz, cr) else drawRoundRect(Color(op.color), tl, sz, cr, style = Stroke(op.stroke * k, pathEffect = if (op.dashed) dash else null))
                }
            }
        }
    }
}
