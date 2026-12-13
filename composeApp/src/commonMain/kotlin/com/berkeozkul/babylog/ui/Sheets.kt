package com.berkeozkul.babylog.ui

import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MonitorWeight

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import kotlinx.datetime.LocalDateTime

/** Pastel, hap şeklinde seçim çipi. */
@Composable
private fun SelectChip(
    text: String,
    selected: Boolean,
    fg: Color,
    bg: Color,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) fg else bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else fg
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Boy/kilo ölçümü için alttan kayan sayfa. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrowthBottomSheet(
    onDismiss: () -> Unit,
    onSave: (heightCm: Double?, weightKg: Double?, date: kotlinx.datetime.LocalDate) -> Unit,
    onSaveDetails: ((String) -> Unit)? = null,
    birthWeightKg: Double? = null,
) {
    var height by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(com.berkeozkul.babylog.data.Repository.today()) }
    var pickDate by remember { mutableStateOf(false) }
    var head by remember { mutableStateOf("") }
    var place by remember { mutableStateOf("") }
    var clothes by remember { mutableStateOf("") }
    var diaper by remember { mutableStateOf("") }
    var shoe by remember { mutableStateOf("") }
    val weightValue = weight.replace(',', '.').toDoubleOrNull()
    val weightSuggestion = weightValue?.takeIf { it > 30 }?.div(10)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().dismissKeyboardOnTap().imePadding().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(BebekColors.WakeBg),
                    contentAlignment = Alignment.Center
                ) { Icon(LineIcons.Ruler, contentDescription = null, tint = BebekColors.FeedFg) }
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(
                        "Yeni ölçüm",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Birini ya da ikisini birden girebilirsin",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp)) {
                Icon(LineIcons.Calendar, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Ölçüm tarihi: " + if (date == com.berkeozkul.babylog.data.Repository.today()) "Bugün" else trShortDate(date) + " ${date.year}", fontWeight = FontWeight.SemiBold)
            }
            if (pickDate) PastDatePicker(date, { pickDate = false }) { date = it; pickDate = false }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = height,
                    onValueChange = { height = it },
                    label = { Text("Boy (cm)") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
                OutlinedTextField(
                    value = weight,
                    onValueChange = { weight = it },
                    label = { Text("Kilo (kg)") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
            }
            OutlinedTextField(value = head, onValueChange = { head = it }, label = { Text("Baş çevresi (cm) · isteğe bağlı") }, singleLine = true, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth(), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
            OutlinedTextField(value = place, onValueChange = { place = it }, label = { Text("Ölçüm yeri · ev, aile hekimi…") }, singleLine = true, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth(), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
            if (weightSuggestion != null) {
                Text("Olası yazım hatası: ${weight.replace('.', ',')} yerine ${weightSuggestion.toString().replace('.', ',')} kg mı? Düzeltmek için dokun.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.clickable { weight = weightSuggestion.toString().replace('.', ',') })
            }
            if (weightValue != null && birthWeightKg != null && birthWeightKg > 0 && weightValue < birthWeightKg * 0.9) {
                val pct = (((birthWeightKg - weightValue) / birthWeightKg) * 1000).toInt().let { "${it / 10},${it % 10}" }
                Text("Bu değer doğum kilosundan %$pct daha az. %10'u aşan kayıp doktor değerlendirmesi gerektirir; ölçümü kontrol edin ve doktorunuza danışın.",
                    color = LocalBebekColors.current.warning, style = MaterialTheme.typography.bodySmall)
            }
            Text("Bedenler · isteğe bağlı", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(clothes, { clothes = it }, label = { Text("Kıyafet") }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
                OutlinedTextField(diaper, { diaper = it }, label = { Text("Bez") }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
                OutlinedTextField(shoe, { shoe = it }, label = { Text("Ayakkabı") }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
            }

            Button(
                onClick = {
                    val h = height.replace(',', '.').toDoubleOrNull()
                    val w = weight.replace(',', '.').toDoubleOrNull()
                    if (h != null || w != null) onSave(h, w, date)
                    listOfNotNull(head.takeIf(String::isNotBlank)?.let { "Baş çevresi · $it cm${place.takeIf(String::isNotBlank)?.let { p -> " · $p" }.orEmpty()}" }, clothes.takeIf(String::isNotBlank)?.let { "Kıyafet · $it" }, diaper.takeIf(String::isNotBlank)?.let { "Bez · $it" }, shoe.takeIf(String::isNotBlank)?.let { "Ayakkabı · $it" }).forEach { onSaveDetails?.invoke(it) }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                )
            ) {
                Text(
                    "Kaydet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/**
 * Edinburgh Doğum Sonrası Depresyon Ölçeği (EPDS) anketi.
 * 10 soru, her biri 0-3; sonuçta skor + yorum gösterir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpdsSheet(
    onDismiss: () -> Unit,
    onDone: (total: Int) -> Unit,
) {
    val questions = com.berkeozkul.babylog.model.EPDS_QUESTIONS
    // -1 = yanıtlanmadı
    val answers = remember { mutableStateListOf<Int>().apply { repeat(questions.size) { add(-1) } } }
    var result by remember { mutableStateOf<com.berkeozkul.babylog.model.EpdsResult?>(null) }
    val scroll = androidx.compose.foundation.rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().dismissKeyboardOnTap().imePadding().padding(horizontal = 20.dp).verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Ruh hali testi (EPDS)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Son 7 günü düşünerek sana en uygun seçeneği işaretle. Bu bir tarama aracıdır, tanı koymaz.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val res = result
            if (res == null) {
                val firstUnanswered = answers.indexOfFirst { it < 0 }.let { if (it < 0) questions.lastIndex else it }
                Text("${firstUnanswered + 1} / ${questions.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                questions.forEachIndexed { qi, q ->
                    if (qi != firstUnanswered) return@forEachIndexed
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${qi + 1}. ${q.text}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        q.options.forEachIndexed { oi, opt ->
                            val selected = answers[qi] == oi
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) BebekColors.NurseFg else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { answers[qi] = oi }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    opt.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                val answered = answers.count { it >= 0 }
                Button(
                    onClick = {
                        val total = answers.mapIndexed { i, oi ->
                            if (oi >= 0) questions[i].options[oi].score else 0
                        }.sum()
                        val q10 = answers[9].let { if (it >= 0) questions[9].options[it].score else 0 }
                        result = com.berkeozkul.babylog.model.interpretEpds(total, q10)
                        onDone(total)
                    },
                    enabled = answered == questions.size,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = ButtonDefaults.buttonColors(containerColor = BebekColors.NurseFg, contentColor = Color.White)
                ) {
                    Text(
                        if (answered == questions.size) "Sonucu gör" else "Tümünü yanıtla ($answered/${questions.size})",
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                val total = answers.mapIndexed { i, oi -> if (oi >= 0) questions[i].options[oi].score else 0 }.sum()
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (res.urgent) Color(0xFFFDE3E3) else BebekColors.NurseBg
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Skor: $total / 30  ·  ${res.band}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (res.urgent) BebekColors.Danger else BebekColors.NurseFg
                        )
                        Text(res.message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White)
                ) { Text("Kapat", fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
