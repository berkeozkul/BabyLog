package com.bebektakip.app.ui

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
import com.bebektakip.app.data.Repository
import com.bebektakip.app.db.Event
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

/** Tasarımdaki 3 sütunlu “Tümü” kayıt seçicisi. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllRecordsSheet(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val records = listOf(
        "NURSE" to "Emzirme", "FEED" to "Formül", "DIAPER" to "Bez",
        "SLEEP" to "Uyku", "FOOD" to "Ek gıda", "WAKE" to "Uyandı",
        "PUMP" to "Sağım", "TEMP" to "Ateş", "MED" to "İlaç",
        "SYMPTOM" to "Belirti", "NOTE" to "Not", "GROWTH" to "Ölçüm",
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Tüm kayıtlar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Eklemek istediğiniz kayıt türünü seçin.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            records.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (type, label) ->
                        val style = eventStyle(type)
                        Column(
                            Modifier.weight(1f).height(88.dp).clip(RoundedCornerShape(10.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                .clickable { onSelect(type) }.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(style.icon, contentDescription = null, tint = style.fg, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Box(Modifier.padding(top = 5.dp).size(5.dp).clip(CircleShape).background(style.fg))
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/**
 * Uyandı / Uyudu / Mama / Bez kaydı için alttan kayan, tipe göre renklenen sayfa.
 * Yazı yazmak yerine çiplerle hızlı seçim; not alanı isteğe bağlı.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventBottomSheet(
    type: String,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
    onStartTimer: (() -> Unit)? = null,
) {
    val style = eventStyle(type)
    var option by remember { mutableStateOf<String?>(null) }
    var colorOption by remember { mutableStateOf<String?>(null) }
    var amount by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf("") }

    // Bez rengi — pediatristlerin sorduğu detay, özellikle yenidoğan döneminde
    val colorOptions = if (type == "DIAPER")
        listOf("💛 Sarı", "💚 Yeşil", "🤎 Kahverengi", "🖤 Koyu")
    else emptyList()

    val options = when (type) {
        "FEED" -> listOf("🤱 Anne sütü", "🍼 Biberon", "🥣 Ek gıda")
        "DIAPER" -> listOf("💧 Çiş", "💩 Kaka", "🌀 Karışık")
        else -> emptyList()
    }
    val amounts = when (type) {
        "FEED" -> listOf("5 dk", "10 dk", "15 dk", "20 dk", "30 dk+")
        "SLEEP" -> listOf("30 dk", "45 dk", "1 sa", "1,5 sa", "2 sa+")
        else -> emptyList()
    }

    val now = Repository.now()
    val timeText = "${now.hour.toString().padStart(2, '0')}:${now.minute.toString().padStart(2, '0')}"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Başlık
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(style.bg),
                    contentAlignment = Alignment.Center
                ) { Icon(style.icon, contentDescription = null, tint = style.fg, modifier = Modifier.size(26.dp)) }
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(
                        style.label,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Şimdi · $timeText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (onStartTimer != null) {
                Button(
                    onClick = onStartTimer,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = style.fg,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        "⏱ Şimdi uyudu — kronometreyi başlat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    "Uyanınca ☀️ Uyandı'ya dokun, süre otomatik hesaplanır. Geçmiş bir uykuyu girmek içinse aşağıdan süre seç.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (options.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(if (type == "FEED") "Ne verdin?" else "Ne oldu?")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        options.forEach { o ->
                            SelectChip(
                                text = o,
                                selected = option == o,
                                fg = style.fg,
                                bg = style.bg,
                                onClick = { option = if (option == o) null else o }
                            )
                        }
                    }
                }
            }

            if (colorOptions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Renk (isteğe bağlı)")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        colorOptions.forEach { c ->
                            SelectChip(
                                text = c,
                                selected = colorOption == c,
                                fg = style.fg,
                                bg = style.bg,
                                onClick = { colorOption = if (colorOption == c) null else c }
                            )
                        }
                    }
                }
            }

            if (amounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(if (type == "SLEEP") "Ne kadar uyudu?" else "Süre / miktar")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        amounts.forEach { a ->
                            SelectChip(
                                text = a,
                                selected = amount == a,
                                fg = style.fg,
                                bg = style.bg,
                                onClick = { amount = if (amount == a) null else a }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Not (isteğe bağlı)") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val detail = listOfNotNull(option, colorOption, amount, note.ifBlank { null })
                        .joinToString(" · ")
                        .ifBlank { null }
                    onSave(detail)
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = style.fg,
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

/** Boy/kilo ölçümü için alttan kayan sayfa. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrowthBottomSheet(
    onDismiss: () -> Unit,
    onSave: (heightCm: Double?, weightKg: Double?) -> Unit,
    onSaveDetails: ((String) -> Unit)? = null,
) {
    var height by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var head by remember { mutableStateOf("") }
    var place by remember { mutableStateOf("") }
    var clothes by remember { mutableStateOf("") }
    var diaper by remember { mutableStateOf("") }
    var shoe by remember { mutableStateOf("") }
    val weightValue = weight.replace(',', '.').toDoubleOrNull()
    val weightSuggestion = weightValue?.takeIf { it > 30 }?.div(10)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(BebekColors.WakeBg),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.MonitorWeight, contentDescription = null, tint = BebekColors.FeedFg) }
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

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = height,
                    onValueChange = { height = it },
                    label = { Text("Boy (cm)") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = weight,
                    onValueChange = { weight = it },
                    label = { Text("Kilo (kg)") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(value = head, onValueChange = { head = it }, label = { Text("Baş çevresi (cm) · isteğe bağlı") }, singleLine = true, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = place, onValueChange = { place = it }, label = { Text("Ölçüm yeri · ev, aile hekimi…") }, singleLine = true, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth())
            if (weightSuggestion != null) {
                Text("Olası yazım hatası: ${weight.replace('.', ',')} yerine ${weightSuggestion.toString().replace('.', ',')} kg mı? Düzeltmek için dokun.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.clickable { weight = weightSuggestion.toString().replace('.', ',') })
            }
            Text("Bedenler · isteğe bağlı", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(clothes, { clothes = it }, label = { Text("Kıyafet") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(diaper, { diaper = it }, label = { Text("Bez") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(shoe, { shoe = it }, label = { Text("Ayakkabı") }, singleLine = true, modifier = Modifier.weight(1f))
            }

            Button(
                onClick = {
                    val h = height.replace(',', '.').toDoubleOrNull()
                    val w = weight.replace(',', '.').toDoubleOrNull()
                    if (h != null || w != null) onSave(h, w)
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
                    "🌟 Kaydet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** Emzirme: taraf seçimi + canlı kronometre başlatma veya geçmiş kayıt girme. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NurseSheet(
    lastSide: String?,
    onDismiss: () -> Unit,
    onStart: (side: String) -> Unit,
    onSaveManual: (detail: String) -> Unit,
    onSavePump: ((detail: String) -> Unit)? = null,
) {
    val style = eventStyle("NURSE")
    val suggested = when (lastSide) {
        "Sol" -> "Sağ"
        "Sağ" -> "Sol"
        else -> null
    }
    var manualSide by remember { mutableStateOf<String?>(null) }
    var manualMin by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(style.bg),
                    contentAlignment = Alignment.Center
                ) { Icon(style.icon, contentDescription = null, tint = style.fg, modifier = Modifier.size(26.dp)) }
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(
                        "Emzirme",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (lastSide != null) "Geçen sefer: $lastSide taraf · şimdi $suggested önerilir"
                        else "Taraf seç, kronometre başlasın",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Sol", "Sağ").forEach { side ->
                    val highlight = side == suggested || suggested == null
                    Button(
                        onClick = { onStart(side) },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (highlight) style.fg else style.bg,
                            contentColor = if (highlight) Color.White else style.fg
                        )
                    ) {
                        Text(
                            "🤱 $side" + if (side == suggested) " ✓" else "",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            SectionLabel("Ya da geçmiş bir emzirmeyi kaydet")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Sol", "Sağ").forEach { s ->
                    SelectChip(s, manualSide == s, style.fg, style.bg) {
                        manualSide = if (manualSide == s) null else s
                    }
                }
                listOf("5 dk", "10 dk", "15 dk", "20 dk", "30 dk+").forEach { m ->
                    SelectChip(m, manualMin == m, style.fg, style.bg) {
                        manualMin = if (manualMin == m) null else m
                    }
                }
            }
            Button(
                onClick = {
                    val detail = listOfNotNull(manualSide, manualMin).joinToString(" · ")
                    if (detail.isNotBlank()) onSaveManual(detail)
                },
                enabled = manualSide != null || manualMin != null,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = style.fg,
                    contentColor = Color.White
                )
            ) { Text("Kaydet", fontWeight = FontWeight.Bold) }

            if (onSavePump != null) {
                SectionLabel("🍶 Sağma kaydı (pompa)")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("30 ml", "60 ml", "90 ml", "120 ml", "150 ml", "180 ml+").forEach { ml ->
                        SelectChip(ml, false, style.fg, style.bg) {
                            onSavePump(ml)
                        }
                    }
                }
                Text(
                    "Miktara dokunmak yeterli — anında kaydedilir.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** Mevcut bir kaydın saatini ve detayını düzenler. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditEventSheet(
    event: Event,
    onDismiss: () -> Unit,
    onSave: (at: String, detail: String?) -> Unit,
    onDelete: () -> Unit,
) {
    val style = eventStyle(event.type)
    val originalTime = runCatching {
        val dt = LocalDateTime.parse(event.at)
        "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"
    }.getOrDefault("")
    var time by remember { mutableStateOf(originalTime) }
    var detail by remember { mutableStateOf(event.detail ?: "") }
    var error by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("${style.label} kaydı silinsin mi?") },
            text = { Text("${event.at.take(10)} tarihli bu kayıt aile cihazlarından da kaldırılır. Silindikten sonra kısa süre geri alınabilir.") },
            confirmButton = { TextButton(onClick = onDelete) { Text("Kaydı sil", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Vazgeç") } },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(style.bg),
                    contentAlignment = Alignment.Center
                ) { Icon(style.icon, contentDescription = null, tint = style.fg, modifier = Modifier.size(26.dp)) }
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(
                        "${style.label} kaydını düzenle",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        event.at.take(10),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it; error = false },
                    label = { Text("Saat (SS:DD)") },
                    isError = error,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it },
                    label = { Text("Detay / not") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1.4f)
                )
            }

            Button(
                onClick = {
                    val match = Regex("""^(\d{1,2}):(\d{2})$""").find(time.trim())
                    val h = match?.groupValues?.get(1)?.toIntOrNull()
                    val m = match?.groupValues?.get(2)?.toIntOrNull()
                    if (h == null || m == null || h !in 0..23 || m !in 0..59) {
                        error = true
                    } else {
                        val newAt = event.at.take(10) +
                            "T${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}:00"
                        onSave(newAt, detail.ifBlank { null })
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = style.fg,
                    contentColor = Color.White
                )
            ) {
                Text("Güncelle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Kaydı sil", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/**
 * Ek gıda kaydı: besin + reaksiyon. "3 gün kuralı" için son denenen
 * besinlerin kaçıncı gününde olunduğunu gösterir.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FoodSheet(
    recentFoods: List<Pair<String, Int>>,
    onDismiss: () -> Unit,
    onSave: (detail: String) -> Unit,
) {
    val style = eventStyle("FOOD")
    var food by remember { mutableStateOf("") }
    var reaction by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(style.bg),
                    contentAlignment = Alignment.Center
                ) { Icon(style.icon, contentDescription = null, tint = style.fg, modifier = Modifier.size(26.dp)) }
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(
                        "Ek Gıda",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Yeni besinleri 3 gün arayla tek tek dene, reaksiyonu not et.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (recentFoods.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionLabel("Deneme sürecindekiler")
                    recentFoods.forEach { (name, day) ->
                        Text(
                            "• $name — ${day}. gün" + if (day >= 3) " ✓ (3 gün tamam)" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (day >= 3) BebekColors.Success
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Ne denedin?")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.bebektakip.app.model.COMMON_FIRST_FOODS.forEach { f ->
                        SelectChip(f, food == f, style.fg, style.bg) {
                            food = if (food == f) "" else f
                        }
                    }
                }
            }

            OutlinedTextField(
                value = food,
                onValueChange = { food = it },
                label = { Text("Besin adı") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Reaksiyon")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("✅ Yok", "🔴 Kızarıklık", "🤢 Kusma", "💩 İshal", "😖 Huzursuzluk").forEach { r ->
                        SelectChip(r, reaction == r, style.fg, style.bg) {
                            reaction = if (reaction == r) null else r
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (food.isNotBlank()) {
                        onSave(
                            listOfNotNull(food.trim(), reaction).joinToString(" · ")
                        )
                    }
                },
                enabled = food.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = style.fg,
                    contentColor = Color.White
                )
            ) {
                Text("Kaydet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(
                "Kızarıklık, kusma, nefes zorluğu gibi belirgin reaksiyonda besini kes ve doktoruna danış.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
    val questions = com.bebektakip.app.model.EPDS_QUESTIONS
    // -1 = yanıtlanmadı
    val answers = remember { mutableStateListOf<Int>().apply { repeat(questions.size) { add(-1) } } }
    var result by remember { mutableStateOf<com.bebektakip.app.model.EpdsResult?>(null) }
    val scroll = androidx.compose.foundation.rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).verticalScroll(scroll),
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
                        result = com.bebektakip.app.model.interpretEpds(total, q10)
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
