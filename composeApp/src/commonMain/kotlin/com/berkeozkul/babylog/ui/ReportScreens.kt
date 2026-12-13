package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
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
    var range by remember { mutableStateOf("30 gün") }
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

    val from = when (range) { "7 gün" -> today.minus(6, DateTimeUnit.DAY); "30 gün" -> today.minus(29, DateTimeUnit.DAY); else -> customFrom }
    val to = if (range == "Özel") customTo else today

    val growth by repo.growth().collectAsState(initial = emptyList())
    val vaccines by repo.vaccinesDone().collectAsState(initial = emptyList())
    val doctor by repo.doctorItems().collectAsState(initial = emptyList())
    val events by produceState<List<com.berkeozkul.babylog.db.Event>?>(null, from, to, reload) {
        value = repo.eventsSince("${from}T00:00").filter { it.at <= "${to}T23:59:59" }
    }
    val anyEver by produceState<Boolean?>(null) { value = repo.eventsSince("2000-01-01T00:00").isNotEmpty() }

    val input = ReportInput(
        baby, from, to, events.orEmpty(), growth, vaccines.associate { it.vaccineKey to it.doneDate },
        doctor, today, purpose,
    )
    val growthCount = input.growthInRange().size
    val healthCount = input.healthEvents().size
    val overdue = input.overdueVaccines().size
    val qCount = input.questions().size
    val hasGrowth = growthCount > 0
    val cov = if (events != null) input.coverage() else null
    val bad = input.badNursing()
    val fileName = reportFileName(baby, today)
    val questionsOn = if (qTouched) s.questions else qCount > 0
    val sections = s.copy(growth = s.growth && hasGrowth, questions = questionsOn && qCount > 0)

    if (present) {
        PresentPage(input, sections, onBack = { present = false }, modifier = modifier)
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

    if (anyEver == false && growth.isEmpty()) {
        DetailPage("Doktor raporu", onBack, modifier, scroll = false) {
            Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 130.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).clip(RoundedCornerShape(32.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(32.dp)), contentAlignment = Alignment.Center) {
                    BebekIcon(BebekIcons.Doc, null, size = 28.dp, tint = c.textMuted)
                }
                Text("Rapor için henüz kayıt yok", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
                Text(
                    "En az birkaç günlük uyku, beslenme veya sağlık kaydı girdiğinizde doktorunuzla paylaşabileceğiniz tek sayfalık bir özet hazırlarız.",
                    fontSize = 16.sp, lineHeight = 24.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
                )
                PrimaryAction("Bugün'e git", top = 20.dp) { onBack() }
            }
        }
        return
    }

    DetailPage("Doktor raporu", onBack, modifier, subtitle = "PDF · tek sayfa A4", bottom = {
        PrimaryAction("Önizle", enabled = events != null) {
            scope.launch { preview = buildDoctorReport(input, sections) }
        }
    }) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            FieldLabel("Rapor amacı")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportPurpose.entries.forEach { p ->
                    val sel = p == purpose
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .background(if (sel) c.actionContainer else c.surface)
                            .border(if (sel) 1.5.dp else 1.dp, if (sel) c.action else c.border, RoundedCornerShape(12.dp))
                            .clickable { purpose = p; range = if (p == ReportPurpose.ILLNESS) "7 gün" else "30 gün" }
                            .padding(14.dp),
                    ) {
                        Text(p.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (sel) c.actionContent else c.textStrong)
                        Text(
                            if (p == ReportPurpose.ROUTINE) "Büyüme, beslenme, uyku · 30 gün" else "Ateş, ilaç, belirtiler önce · 7 gün",
                            fontSize = 13.sp, lineHeight = 18.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
            FieldLabel("Dönem")
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle).padding(3.dp)) {
                listOf("7 gün", "30 gün", "Özel").forEach { o ->
                    val sel = o == range
                    Box(
                        Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(8.dp)).background(if (sel) c.surface else Color.Transparent)
                            .clickable { range = o },
                        contentAlignment = Alignment.Center,
                    ) { Text(o, fontSize = 15.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, color = if (sel) c.textStrong else c.textMuted) }
                }
            }
            if (range == "Özel") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to customFrom, 2 to customTo).forEach { (i, d) ->
                        Box(
                            Modifier.weight(1f).padding(top = 8.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                                .border(1.dp, c.border, RoundedCornerShape(10.dp)).clickable { picking = i }.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) { Text(trShortDate(d) + " ${d.year}", fontSize = 16.sp, color = c.textStrong) }
                    }
                }
            }
            Text("${d(from)} – ${d(to)}", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))

            // Eksik veri uyarısı
            val warnings = buildList {
                if (cov != null && cov.excluded.isNotEmpty()) add("${cov.excluded.size} gün ortalamaya katılmadı (eksik kayıt veya gün bitmedi). Raporda listelenir.")
                if (!hasGrowth && events != null) {
                    val last = growth.maxByOrNull { it.date }?.date?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
                    add("Bu dönemde büyüme ölçümü yok" + (last?.let { "; son ölçüm (${trShortDate(it)}) metin olarak yazılır." } ?: "."))
                }
                if (bad.isNotEmpty()) add("${bad.size} emzirme kaydı ortalamaya katılmadı (bitmemiş ya da 90 dk'dan uzun).")
            }
            if (warnings.isNotEmpty()) {
                Column(
                    Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.warningContainer).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(LineIcons.Info, null, modifier = Modifier.size(18.dp), tint = c.warning)
                        Text("Eksik veri", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    }
                    warnings.forEach { Text("• $it", fontSize = 14.sp, lineHeight = 20.sp, color = c.textStrong) }
                    bad.take(5).forEach { e ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(c.surface).padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Emzirme · ${e.at.take(10).let { runCatching { trShortDate(LocalDate.parse(it)) }.getOrDefault(it) }} ${e.at.drop(11).take(5)} · " +
                                    (parseMinutes(e.detail).takeIf { it > 0 }?.let { "$it dk" } ?: "bitmedi"),
                                fontSize = 14.sp, color = c.textStrong, modifier = Modifier.weight(1f),
                            )
                            Text("Düzelt", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.clickable { fix = e })
                        }
                    }
                }
            }
        }
        SectionCaps("RAPORA DAHİL ET")
        SwitchRow("Büyüme", if (hasGrowth) "$growthCount ölçüm" else "Bu dönemde ölçüm yok", s.growth && hasGrowth) { if (hasGrowth) s = s.copy(growth = it) }
        SwitchRow("Beslenme", "${cov?.included?.size ?: 0} tam gün ortalaması", s.feed) { s = s.copy(feed = it) }
        SwitchRow("Uyku", "Gece / gündüz · son 7 gün grafiği", s.sleep) { s = s.copy(sleep = it) }
        SwitchRow("Ateş, ilaç" + if (purpose == ReportPurpose.ILLNESS) ", belirti" else "", if (healthCount == 0) "Kayıt yok" else "$healthCount kayıt", s.health) { s = s.copy(health = it) }
        SwitchRow("Aşılar", if (overdue == 0) "Güncel" else "$overdue gecikmiş", s.vaccines) { s = s.copy(vaccines = it) }
        if (qCount == 0) {
            ListRow("Doktora sorularım", "Soru yok", chevron = false, end = {
                Text("ekle", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.clickable { addQ = true }.padding(8.dp))
            })
        } else {
            SwitchRow("Doktora sorularım", "$qCount soru", questionsOn) { qTouched = true; s = s.copy(questions = it) }
        }
        Spacer(Modifier.height(12.dp))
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
    DetailPage("Önizleme", onBack, modifier, subtitle = "$fileName · 1 sayfa", scroll = false, action = "Düzenle", onAction = onEdit, bottom = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            savedMsg?.let { Text("Kaydedildi: $it", fontSize = 13.sp, color = c.textMuted) }
            PrimaryAction("Paylaş", top = 0.dp, onClick = onShare)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Kaydet" to onSave, "Yazdır" to onPrint, "Muayenede göster" to onPresent).forEach { (t, f) ->
                    Box(
                        Modifier.weight(if (t.length > 8) 1.6f else 1f).height(48.dp).clip(RoundedCornerShape(10.dp))
                            .border(1.dp, c.border, RoundedCornerShape(10.dp)).clickable(onClick = f),
                        contentAlignment = Alignment.Center,
                    ) { Text(t, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, maxLines = 1) }
                }
            }
        }
    }) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant).padding(top = 16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            val w = minOf(340.dp, maxWidth - 32.dp)
            PdfPreview(doc, Modifier.width(w).aspectRatio(PdfDoc.W / PdfDoc.H).shadow(4.dp).background(Color.White))
        }
    }
}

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

/** PdfDoc'u ekranda çizer (platform PDF'iyle aynı işlem listesi). */
@Composable
fun PdfPreview(doc: PdfDoc, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        val k = size.width / PdfDoc.W
        doc.ops.forEach { op ->
            when (op) {
                is PdfOp.Text -> {
                    val layout = measurer.measure(
                        op.text,
                        TextStyle(fontSize = (op.size * k).toSp(), fontWeight = if (op.bold) FontWeight.Bold else FontWeight.Normal, color = Color(op.color)),
                        softWrap = false,
                    )
                    val x = if (op.alignRight) op.x * k - layout.size.width else op.x * k
                    drawText(layout, topLeft = Offset(x, op.y * k - layout.firstBaseline))
                }
                is PdfOp.Line -> drawLine(Color(op.color), Offset(op.x1 * k, op.y1 * k), Offset(op.x2 * k, op.y2 * k), op.width * k)
                is PdfOp.Poly -> {
                    val p = Path()
                    op.points.forEachIndexed { i, (x, y) -> if (i == 0) p.moveTo(x * k, y * k) else p.lineTo(x * k, y * k) }
                    drawPath(p, Color(op.color), style = Stroke(op.width * k))
                }
                is PdfOp.Dot -> drawCircle(Color(op.color), op.r * k, Offset(op.x * k, op.y * k))
                is PdfOp.Rect -> {
                    val tl = Offset(op.x * k, op.y * k); val sz = androidx.compose.ui.geometry.Size(op.w * k, op.h * k)
                    val cr = androidx.compose.ui.geometry.CornerRadius(op.r * k)
                    if (op.fill) drawRoundRect(Color(op.color), tl, sz, cr) else drawRoundRect(Color(op.color), tl, sz, cr, style = Stroke(op.stroke * k))
                }
            }
        }
    }
}
