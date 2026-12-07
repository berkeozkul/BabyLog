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
    var range by remember { mutableStateOf("Son 30 gün") }
    var customFrom by remember { mutableStateOf(today.minus(30, DateTimeUnit.DAY)) }
    var customTo by remember { mutableStateOf(today) }
    var picking by remember { mutableStateOf(0) } // 1 başlangıç, 2 bitiş
    var preview by remember { mutableStateOf<PdfDoc?>(null) }
    var s by remember { mutableStateOf(ReportSections()) }

    val from = when (range) { "Son 7 gün" -> today.minus(7, DateTimeUnit.DAY); "Son 30 gün" -> today.minus(30, DateTimeUnit.DAY); else -> customFrom }
    val to = if (range == "Özel") customTo else today

    val growth by repo.growth().collectAsState(initial = emptyList())
    val vaccines by repo.vaccinesDone().collectAsState(initial = emptyList())
    val doctor by repo.doctorItems().collectAsState(initial = emptyList())
    val events by produceState<List<com.berkeozkul.babylog.db.Event>?>(null, from, to) {
        value = repo.eventsSince("${from}T00:00").filter { it.at <= "${to}T23:59:59" }
    }
    val anyEver by produceState<Boolean?>(null) { value = repo.eventsSince("2000-01-01T00:00").isNotEmpty() }

    val input = ReportInput(
        baby, from, to, events.orEmpty(), growth, vaccines.associate { it.vaccineKey to it.doneDate },
        doctor, today,
    )
    val growthCount = input.growthInRange().size
    val healthCount = input.healthEvents().size
    val overdue = input.overdueVaccines().size
    val qCount = input.questions().size
    val hasGrowth = growthCount > 0
    val fileName = reportFileName(baby, today)

    preview?.let { doc ->
        ReportPreviewPage(doc, fileName, onBack = { preview = null }, onEdit = { preview = null }, onShare = { backupIo.sharePdf(fileName, doc) }, modifier = modifier)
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
                PrimaryAction("Bugün'e git", modifier = Modifier.padding(top = 20.dp)) { onBack() }
            }
        }
        return
    }

    DetailPage("Doktor raporu", onBack, modifier, subtitle = "PDF · tek sayfa A4", bottom = {
        PrimaryAction("Önizle", enabled = events != null) {
            scope.launch { preview = buildDoctorReport(input, s.copy(growth = s.growth && hasGrowth)) }
        }
    }) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            FieldLabel("Tarih aralığı")
            ChoiceRow(listOf("Son 7 gün", "Son 30 gün", "Özel"), range, height = 44) { range = it }
            if (range == "Özel") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to customFrom, 2 to customTo).forEach { (i, d) ->
                        Box(
                            Modifier.weight(1f).padding(top = 4.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                                .border(1.dp, c.border, RoundedCornerShape(10.dp)).clickable { picking = i }.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) { Text(trShortDate(d) + " ${d.year}", fontSize = 16.sp, color = c.textStrong) }
                    }
                }
            }
            if (!hasGrowth && events != null) {
                val last = growth.maxByOrNull { it.date }?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                Row(
                    Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    androidx.compose.material3.Icon(LineIcons.Info, null, modifier = Modifier.size(18.dp), tint = c.warning)
                    Text(
                        "Seçili aralıkta büyüme ölçümü yok. Grafik rapora eklenmeyecek" +
                            (last?.let { "; son ölçüm (${trShortDate(it)}) metin olarak yazılır." } ?: "."),
                        fontSize = 14.sp, lineHeight = 20.sp, color = c.textStrong,
                    )
                }
            }
        }
        SectionCaps("RAPORA DAHİL ET")
        SwitchRow("Büyüme grafiği", if (hasGrowth) "Kilo, boy · $growthCount ölçüm" else "Bu aralıkta veri yok", s.growth && hasGrowth) { if (hasGrowth) s = s.copy(growth = it) }
        SwitchRow("Beslenme", "Günlük ortalamalar", s.feed) { s = s.copy(feed = it) }
        SwitchRow("Uyku", "Gece / gündüz ortalamaları", s.sleep) { s = s.copy(sleep = it) }
        SwitchRow("Ateş ve ilaç", if (healthCount == 0) "Kayıt yok" else "$healthCount kayıt", s.health) { s = s.copy(health = it) }
        SwitchRow("Aşılar", if (overdue == 0) "Güncel" else "$overdue gecikmiş", s.vaccines) { s = s.copy(vaccines = it) }
        SwitchRow("Doktora sorular", if (qCount == 0) "Soru yok" else "$qCount soru", s.questions) { s = s.copy(questions = it) }
        Spacer(Modifier.height(24.dp))
    }

    if (picking != 0) PastDatePicker(if (picking == 1) customFrom else customTo, onDismiss = { picking = 0 }) { d ->
        if (picking == 1) { customFrom = d; if (customTo < d) customTo = d } else { customTo = d; if (customFrom > d) customFrom = d }
        picking = 0
    }
}

@Composable
private fun ReportPreviewPage(doc: PdfDoc, fileName: String, onBack: () -> Unit, onEdit: () -> Unit, onShare: () -> Unit, modifier: Modifier) {
    val c = LocalBebekColors.current
    DetailPage("Önizleme", onBack, modifier, subtitle = "$fileName · 1 sayfa", scroll = false, bottom = {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.height(52.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, c.border, RoundedCornerShape(10.dp))
                    .clickable(onClick = onEdit).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Düzenle", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong) }
            PrimaryAction("Paylaş", modifier = Modifier.weight(1f), onClick = onShare)
        }
    }) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF20292A)).padding(top = 16.dp), contentAlignment = Alignment.TopCenter) {
            val w = minOf(330.dp, maxWidth - 24.dp)
            PdfPreview(doc, Modifier.width(w).aspectRatio(PdfDoc.W / PdfDoc.H).shadow(6.dp).background(Color.White))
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
            }
        }
    }
}
