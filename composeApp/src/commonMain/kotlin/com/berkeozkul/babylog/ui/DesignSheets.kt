package com.berkeozkul.babylog.ui

import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import kotlinx.datetime.LocalDateTime

// ---------------------------------------------------------------------------
// Shared sheet primitives (design: "Kayıt" sheets)
// ---------------------------------------------------------------------------

internal fun sheetTime(dt: LocalDateTime) =
    "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"

/** Bottom sheet with drag handle, title, optional subtitle and a close (×) button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DesignSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalBebekColors.current
    val pick = remember { if (title == "Ne kaydedelim?") null else QuickPick.take() }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Sürükledikçe karartma da açılır: açıklık oranı = (ekran altı − sayfa üstü) / (en açık hâlde aynı fark).
    val winH = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height.toFloat()
    var minTop by remember { mutableStateOf(Float.MAX_VALUE) }
    val top = runCatching { state.requireOffset() }.getOrNull()
    if (top != null && state.targetValue == androidx.compose.material3.SheetValue.Expanded && top < minTop) minTop = top
    val open = if (top == null || minTop == Float.MAX_VALUE || winH <= minTop) 1f else ((winH - top) / (winH - minTop)).coerceIn(0f, 1f)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = c.surface,
        scrimColor = Color.Black.copy(alpha = com.berkeozkul.babylog.ui.motion.Motion.SCRIM_ALPHA * open),
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        dragHandle = {
            Box(Modifier.padding(top = 8.dp, bottom = 4.dp).width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.border))
        },
    ) {
        Column(
            Modifier.fillMaxWidth().dismissKeyboardOnTap().imePadding().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                if (pick != null) { QuickNiniHeader(pick); Spacer(Modifier.width(18.dp)) }
                Column(Modifier.weight(1f).padding(top = 6.dp)) {
                    if (pick != null) Text("Hızlı ekle", fontSize = 12.sp, color = c.textMuted)
                    Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
                }
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                    BebekIcon(BebekIcons.Close, "Kapat", size = 20.dp, tint = c.textMuted)
                }
            }
            content()
        }
    }
}

@Composable
internal fun FieldLabel(text: String, top: Int = 18) {
    Text(
        text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = LocalBebekColors.current.textMuted,
        modifier = Modifier.padding(top = top.dp, bottom = 6.dp),
    )
}

/** Bordered choice tile; selected = teal border, tinted fill and a check mark. */
@Composable
internal fun ChoiceTile(text: String, selected: Boolean, modifier: Modifier = Modifier, height: Int = 48, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Row(
        modifier.heightIn(min = height.dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) c.actionContainer else c.surface)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) c.action else c.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text, fontSize = 15.sp, color = c.textStrong, textAlign = TextAlign.Center,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

/** A row of equally wide choice tiles. */
@Composable
internal fun ChoiceRow(options: List<String>, selected: String?, height: Int = 48, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> ChoiceTile(o, selected == o, Modifier.weight(1f), height) { onSelect(o) } }
    }
}

/** Two-column grid of choice tiles. */
@Composable
internal fun ChoiceGrid(options: List<String>, selected: String?, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { o -> ChoiceTile(o, selected == o, Modifier.weight(1f)) { onSelect(o) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** "Şimdi · 14:32   Değiştir" field. */
@Composable
internal fun TimeField(text: String, onChange: (() -> Unit)? = null) {
    val c = LocalBebekColors.current
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(10.dp))
            .let { if (onChange != null) it.clickable(onClick = onChange) else it }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
        if (onChange != null) Text("Değiştir", fontSize = 14.sp, color = c.action, fontWeight = FontWeight.Medium)
    }
}

/** − [ 12 dk ] + stepper. */
@Composable
internal fun Stepper(value: String, unit: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StepButton("−", onMinus)
        Row(
            Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                .border(1.5.dp, c.action, RoundedCornerShape(10.dp)),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(" $unit", fontSize = 14.sp, color = c.textMuted)
        }
        StepButton("+", onPlus)
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(
        Modifier.size(50.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(10.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 22.sp, color = c.textStrong) }
}

/** Plain bordered single-line text input. */
@Composable
internal fun DesignInput(value: String, onChange: (String) -> Unit, placeholder: String, focused: Boolean = false, keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done)) {
    val c = LocalBebekColors.current
    Box(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
            .border(if (focused) 1.5.dp else 1.dp, if (focused) c.action else c.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Text(placeholder, fontSize = 15.sp, color = c.textMuted)
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = TextStyle(fontSize = 15.sp, color = c.textStrong),
            cursorBrush = SolidColor(c.action),
            modifier = Modifier.fillMaxWidth(), keyboardOptions = keyboardOptions)
    }
}

/** Grey info box with an (i) icon, or amber warning. */
@Composable
internal fun NoteBox(text: String, warning: Boolean = false, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    Row(
        modifier.fillMaxWidth().padding(top = 16.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min).clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle).padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (warning) Box(Modifier.padding(end = 12.dp).width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(c.warning))
        Text(text, fontSize = 13.sp, lineHeight = 19.sp, color = c.textStrong)
    }
}

@Composable
internal fun PrimaryAction(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, top: androidx.compose.ui.unit.Dp = 16.dp, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.fillMaxWidth().padding(top = top).height(52.dp),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.action, contentColor = c.actionContent),
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
internal fun SecondaryAction(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, c.border),
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.textStrong) }
}

/** Cancel + primary pair. */
@Composable
internal fun CancelSaveRow(primary: String, onCancel: () -> Unit, enabled: Boolean = true, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryAction("Vazgeç", onClick = onCancel)
        val c = LocalBebekColors.current
        Button(
            onClick = onSave, enabled = enabled,
            modifier = Modifier.weight(1f).height(52.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = c.action, contentColor = c.actionContent),
        ) { Text(primary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
internal fun AddNoteLink(text: String = "Not ekle", onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Row(Modifier.padding(top = 12.dp).height(40.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Text("+ $text", fontSize = 15.sp, color = c.action, fontWeight = FontWeight.Medium)
    }
}

// ---------------------------------------------------------------------------
// "Ne kaydedelim?" — all record types
// ---------------------------------------------------------------------------

private data class RecordKind(val type: String, val label: String, val icon: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllRecordsSheet(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val c = LocalBebekColors.current
    val kinds = listOf(
        RecordKind("SLEEP", "Uyudu", BebekIcons.Sleep), RecordKind("WAKE", "Uyandı", BebekIcons.Wake), RecordKind("NURSE", "Emzirme", BebekIcons.Nurse),
        RecordKind("PUMP", "Sağım", BebekIcons.Pump), RecordKind("FEED", "Formül", BebekIcons.Formula), RecordKind("FOOD", "Ek gıda", BebekIcons.Food),
        RecordKind("DIAPER", "Bez", BebekIcons.Diaper), RecordKind("TEMP", "Ateş", BebekIcons.Thermometer), RecordKind("MED", "İlaç", BebekIcons.Pill),
        RecordKind("GROWTH", "Ölçüm", BebekIcons.Steps), RecordKind("MEMORY", "Anı", BebekIcons.Image), RecordKind("NOTE", "Not", BebekIcons.Doc),
    )
    fun dot(type: String) = when (type) {
        "SLEEP", "WAKE" -> c.sleep
        "NURSE", "PUMP" -> c.nurse
        "FEED", "FOOD" -> c.feed
        "DIAPER", "GROWTH" -> c.diaper
        "TEMP", "MED" -> c.health
        else -> c.textMuted
    }
    DesignSheet("Ne kaydedelim?", onDismiss) {
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            kinds.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { k ->
                        var play by remember { mutableIntStateOf(0) }
                        val reduce = com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current
                        LaunchedEffect(play) {
                            if (play > 0) { if (!reduce) kotlinx.coroutines.delay(600); QuickPick.type = k.type; onSelect(k.type) }
                        }
                        Box(
                            Modifier.weight(1f).height(92.dp).clip(RoundedCornerShape(16.dp)).background(c.surfaceSubtle)
                                .clickable(onClickLabel = k.label) { if (play == 0) play = 1 }
                                .semantics(mergeDescendants = true) { contentDescription = k.label },
                        ) {
                            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                QuickNini(k.type, 40.dp, play)
                                Spacer(Modifier.height(4.dp))
                                Text(k.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            }
                        }
                    }
                }
            }
        }
        Text(
            "Hızlı kayıt çubuğundaki 4 eylemi Ayarlar › Ana ekran bölümünden seçebilirsiniz.",
            fontSize = 13.sp, lineHeight = 19.sp, color = c.textMuted, modifier = Modifier.padding(top = 16.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Emzirme
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NurseSheet(
    lastSide: String?,
    onDismiss: () -> Unit,
    onStart: (side: String) -> Unit,
    onSaveManual: (detail: String) -> Unit,
    onSavePump: ((detail: String) -> Unit)? = null,
    babyName: String? = null,
    lastSummary: String? = null,
) {
    val suggested = when (lastSide) { "Sol" -> "Sağ"; "Sağ" -> "Sol"; else -> "Sol" }
    var manual by remember { mutableStateOf(false) }
    var side by remember { mutableStateOf(suggested) }
    var left by remember { mutableIntStateOf(10) }
    var right by remember { mutableIntStateOf(10) }
    var note by remember { mutableStateOf<String?>(null) }
    val now = Repository.now()

    DesignSheet("Emzirme", onDismiss, subtitle = if (manual) "Sonradan giriş" else babyName) {
        if (!manual) FieldLabel("Nasıl kaydedelim?")
        else Spacer(Modifier.height(16.dp))
        ChoiceRow(listOf("Zamanlayıcı başlat", "Sonradan gir"), if (manual) "Sonradan gir" else "Zamanlayıcı başlat") { manual = it == "Sonradan gir" }

        if (!manual) {
            FieldLabel("Hangi taraftan başlıyor?")
            ChoiceRow(listOf("Sol", "Sağ"), side) { side = it }
            Text(
                lastSummary?.let { "$it, öneri: $suggested" }
                    ?: lastSide?.let { "Son emzirme $it tarafla bitti, öneri: $suggested" }
                    ?: "İlk emzirme kaydı",
                fontSize = 13.sp, color = LocalBebekColors.current.textMuted, modifier = Modifier.padding(top = 8.dp),
            )
            FieldLabel("Başlangıç")
            NowTimeField()
            NoteBox("Zamanlayıcı ekranda kalır; uygulamayı kapatsanız da bildirimden devam eder.")
            PrimaryAction("Başlat") { onStart(side) }
        } else {
            FieldLabel("Saat")
            NowTimeField()
            FieldLabel("Sol")
            Stepper("$left", "dk", { left = (left - 1).coerceAtLeast(0) }, { left = (left + 1).coerceAtMost(90) })
            FieldLabel("Sağ")
            Stepper("$right", "dk", { right = (right - 1).coerceAtLeast(0) }, { right = (right + 1).coerceAtMost(90) })
            if (note == null) AddNoteLink { note = "" }
            else { Spacer(Modifier.height(12.dp)); DesignInput(note!!, { note = it }, "Not") }
            CancelSaveRow("Kaydet", onDismiss, enabled = left + right > 0) {
                val parts = listOfNotNull(
                    "Sol $left dk".takeIf { left > 0 },
                    "Sağ $right dk".takeIf { right > 0 },
                    note?.takeIf(String::isNotBlank),
                )
                onSaveManual(parts.joinToString(" · "))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Bez, Uyku, Uyandı, Sağım, Ateş, İlaç, Not
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventBottomSheet(
    type: String,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
    onStartTimer: (() -> Unit)? = null,
    onStartPump: ((targetMin: Int) -> Unit)? = null,
) {
    val c = LocalBebekColors.current
    val now = Repository.now()
    var note by remember { mutableStateOf("") }
    when (type) {
        "DIAPER" -> {
            var diaperDetail by remember { mutableStateOf<String?>("Çiş") }
            DesignSheet("Bez", onDismiss) {
                DiaperPicker(null) { diaperDetail = it }
                FieldLabel("Saat")
                NowTimeField()
                NoteBox("Beyaz, kırmızı veya siyah dışkı fark ederseniz doktorunuza danışın.", warning = true)
                PrimaryAction("Kaydet") { onSave(diaperDetail) }
            }
        }
        "SLEEP" -> {
            var manual by remember { mutableStateOf(onStartTimer == null) }
            var minutes by remember { mutableIntStateOf(60) }
            DesignSheet("Uyku", onDismiss) {
                if (onStartTimer != null) {
                    FieldLabel("Nasıl kaydedelim?")
                    ChoiceRow(listOf("Zamanlayıcı başlat", "Sonradan gir"), if (manual) "Sonradan gir" else "Zamanlayıcı başlat") { manual = it == "Sonradan gir" }
                }
                if (!manual && onStartTimer != null) {
                    FieldLabel("Başlangıç")
                    NowTimeField()
                    NoteBox("Uyanınca \"Uyandı\"ya dokunun; süre otomatik hesaplanır.")
                    PrimaryAction("Başlat") { onStartTimer() }
                } else {
                    FieldLabel("Bitiş")
                    NowTimeField()
                    FieldLabel("Süre")
                    Stepper(sheetMinutes(minutes), "", { minutes = (minutes - 5).coerceAtLeast(5) }, { minutes = (minutes + 5).coerceAtMost(720) })
                    CancelSaveRow("Kaydet", onDismiss) { onSave("Uyku: ${sheetMinutes(minutes)}") }
                }
            }
        }
        "PUMP" -> {
            var ml by remember { mutableIntStateOf(90) }
            var side by remember { mutableStateOf<String?>("İkisi") }
            var timer by remember { mutableStateOf(false) }
            var target by remember { mutableIntStateOf(15) }
            DesignSheet("Sağım", onDismiss) {
                if (onStartPump != null) {
                    FieldLabel("Nasıl kaydedelim?")
                    ChoiceRow(listOf("Zamanlayıcı başlat", "Miktarı gir"), if (timer) "Zamanlayıcı başlat" else "Miktarı gir") { timer = it == "Zamanlayıcı başlat" }
                }
                if (timer && onStartPump != null) {
                    FieldLabel("Hedef süre")
                    ChoiceRow(listOf("10 dk", "15 dk", "20 dk", "30 dk"), "$target dk") { target = it.substringBefore(" ").toInt() }
                    NoteBox("Kilit ekranında hedefe doğru dolan bir çubuk görünür. Bitince \"Bitir ve ml gir\"e dokunun.")
                    PrimaryAction("Başlat") { onStartPump(target) }
                    return@DesignSheet
                }
                FieldLabel("Taraf")
                ChoiceRow(listOf("Sol", "Sağ", "İkisi"), side) { side = it }
                FieldLabel("Miktar")
                Stepper("$ml", "ml", { ml = (ml - 10).coerceAtLeast(0) }, { ml = (ml + 10).coerceAtMost(500) })
                FieldLabel("Saat")
                NowTimeField()
                PrimaryAction("Kaydet") { onSave(listOfNotNull("$ml ml", side).joinToString(" · ")) }
            }
        }
        "TEMP" -> {
            var tenths by remember { mutableIntStateOf(372) }
            var method by remember { mutableStateOf<String?>("Koltuk altı") }
            DesignSheet("Ateş", onDismiss) {
                FieldLabel("Ölçüm")
                Stepper("${tenths / 10},${tenths % 10}", "°C", { tenths = (tenths - 1).coerceAtLeast(340) }, { tenths = (tenths + 1).coerceAtMost(430) })
                FieldLabel("Nereden?")
                ChoiceRow(listOf("Koltuk altı", "Kulak", "Alın", "Makat"), method) { method = it }
                FieldLabel("Saat")
                NowTimeField()
                if (tenths >= 380) NoteBox("3 aydan küçük bebeklerde 38 °C ve üzeri ateşte doktorunuzu arayın.", warning = true)
                PrimaryAction("Kaydet") { onSave(listOfNotNull("${tenths / 10},${tenths % 10} °C", method).joinToString(" · ")) }
            }
        }
        "MED" -> {
            var name by remember { mutableStateOf("") }
            var dose by remember { mutableStateOf("") }
            DesignSheet("İlaç", onDismiss) {
                FieldLabel("İlaç adı")
                DesignInput(name, { name = it }, "Örn. Parasetamol şurup", focused = true)
                FieldLabel("Doz")
                DesignInput(dose, { dose = it }, "Örn. 2,5 ml")
                FieldLabel("Saat")
                NowTimeField()
                NoteBox("Dozu her zaman doktorunuzun veya eczacınızın önerisine göre verin.")
                PrimaryAction("Kaydet", enabled = name.isNotBlank()) { onSave(listOf(name.trim(), dose.trim()).filter(String::isNotBlank).joinToString(" · ")) }
            }
        }
        else -> {
            val style = eventStyle(type)
            DesignSheet(if (type == "NOTE") "Not" else style.label, onDismiss) {
                FieldLabel("Saat")
                NowTimeField()
                FieldLabel(if (type == "NOTE") "Not" else "Not (isteğe bağlı)")
                DesignInput(note, { note = it }, if (type == "NOTE") "Ne olduğunu yazın" else "Not")
                PrimaryAction("Kaydet", enabled = type != "NOTE" || note.isNotBlank()) { onSave(note.ifBlank { null }) }
            }
        }
    }
}

private fun sheetMinutes(m: Int): String = when {
    m < 60 -> "$m dk"
    m % 60 == 0 -> "${m / 60} sa"
    else -> "${m / 60} sa ${m % 60} dk"
}

// ---------------------------------------------------------------------------
// Ek gıda
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FoodSheet(
    recentFoods: List<Pair<String, Int>>,
    onDismiss: () -> Unit,
    onSave: (detail: String) -> Unit,
) {
    val c = LocalBebekColors.current
    var food by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf<String?>("Birkaç kaşık") }
    var firstTime by remember { mutableStateOf(true) }
    var reaction by remember { mutableStateOf<String?>("Sorun yok") }
    val suggestions = (recentFoods.map { it.first } + com.berkeozkul.babylog.model.COMMON_FIRST_FOODS).distinct().take(4)

    DesignSheet("Ek gıda", onDismiss) {
        FieldLabel("Ne yedi?")
        DesignInput(food, { food = it }, "Örn. Havuç püresi", focused = true)
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.forEach { s ->
                Box(
                    Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).border(1.dp, c.border, RoundedCornerShape(17.dp))
                        .clickable { food = s }.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(s, fontSize = 13.sp, color = c.textStrong) }
            }
        }
        FieldLabel("Ne kadar?")
        ChoiceGrid(listOf("Tattı", "Birkaç kaşık", "Yarım kase", "Bitirdi"), amount) { amount = it }
        FieldLabel("İlk kez mi denendi?")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (firstTime) "Evet, ilk kez" else "Hayır", fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
            Switch(
                checked = firstTime, onCheckedChange = { firstTime = it },
                colors = SwitchDefaults.colors(checkedTrackColor = c.action, checkedThumbColor = c.surface),
            )
        }
        FieldLabel("Tepki")
        ChoiceGrid(listOf("Sorun yok", "Kızarıklık", "Kusma", "Gaz"), reaction) { reaction = it }
        NoteBox("İlk kez denenen besinleri 3 gün takip etmenizi hatırlatırız.")
        PrimaryAction("Kaydet", enabled = food.isNotBlank()) {
            onSave(listOfNotNull(food.trim(), amount, "ilk kez".takeIf { firstTime }, reaction).joinToString(" · "))
        }
    }
}

// ---------------------------------------------------------------------------
// Kaydı düzenle + silme onayı
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditEventSheet(
    event: Event,
    onDismiss: () -> Unit,
    onSave: (at: String, detail: String?) -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalBebekColors.current
    val style = eventStyle(event.type)
    val at = runCatching { LocalDateTime.parse(event.at) }.getOrNull()
    val dayLabel = if (at?.date == Repository.today()) "Bugün" else at?.date?.let { trShortDate(it) } ?: ""
    val isNurse = event.type == "NURSE"
    val isSleep = event.type == "SLEEP" && event.detail != null
    val durMin = if (isSleep) parseMinutes(event.detail) else 0
    fun minOf(re: String) = Regex(re).find(event.detail.orEmpty())?.groupValues?.get(1)?.toIntOrNull() ?: 0
    var left by remember { mutableStateOf(if (isNurse) minOf("""Sol\s*(\d+)""") else 0) }
    var right by remember { mutableStateOf(if (isNurse) minOf("""Sağ\s*(\d+)""") else 0) }
    fun hm(total: Int) = "${(total / 60 % 24).toString().padStart(2, '0')}:${(total % 60).toString().padStart(2, '0')}"
    val startMin = at?.let { it.hour * 60 + it.minute } ?: 0
    var time by remember { mutableStateOf(at?.let(::sheetTime) ?: "") }
    var endTime by remember { mutableStateOf(hm(startMin + if (isNurse) left + right else durMin)) }
    val nurseNote = if (isNurse) event.detail.orEmpty().split("·").map { it.trim() }
        .filter { p -> !p.contains("Sol") && !p.contains("Sağ") && !Regex("""^\d+\s*dk$""").matches(p) }.joinToString(" · ") else ""
    var detail by remember { mutableStateOf(if (isNurse) nurseNote else if (isSleep) "" else event.detail ?: "") }
    var error by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pickStart by remember { mutableStateOf(false) }
    var pickRange by remember { mutableStateOf(false) }
    fun parse(t: String): Int? {
        val m = Regex("""^(\d{1,2}):(\d{2})$""").find(t.trim()) ?: return null
        val h = m.groupValues[1].toInt(); val mi = m.groupValues[2].toInt()
        return if (h in 0..23 && mi in 0..59) h * 60 + mi else null
    }

    if (confirmDelete) {
        DeleteConfirmDialog(
            summary = listOfNotNull(style.label, at?.let { if (isNurse || isSleep) "${sheetTime(it)}–$endTime" else sheetTime(it) }, event.detail).joinToString(" · "),
            onCancel = { confirmDelete = false },
            onConfirm = onDelete,
        )
    }

    DesignSheet("Kaydı düzenle", onDismiss, subtitle = listOf(dayLabel, at?.let(::sheetTime)).filterNotNull().joinToString(" ")) {
        FieldLabel("Tür")
        Row(
            Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, c.border, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(style.icon, null, tint = c.textStrong, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(style.label, fontSize = 15.sp, color = c.textStrong)
        }
        val day = at?.date ?: Repository.today()
        fun dt(t: String) = parse(t)?.let { LocalDateTime(day, kotlinx.datetime.LocalTime(it / 60, it % 60)) } ?: (at ?: Repository.now())
        if (isSleep) {
            FieldLabel("Başlangıç – bitiş")
            TimeField("$time – $endTime") { pickRange = true }
        } else {
            FieldLabel(if (isNurse) "Başlangıç" else "Saat")
            TimeField(time) { pickStart = true }
        }
        if (pickStart) TimePickerSheet(if (isNurse) "Başlangıç saati" else "Saat", dt(time), { pickStart = false },
            { time = sheetTime(it); error = false; pickStart = false }, dayPicker = false)
        if (pickRange) TimeRangeSheet("Uyku saatleri", dt(time), dt(endTime), { pickRange = false }) { s, e ->
            time = sheetTime(s); endTime = sheetTime(e); error = false; pickRange = false
        }
        if (error) Text("Saati 13:20 biçiminde yazın.", fontSize = 13.sp, color = c.error, modifier = Modifier.padding(top = 4.dp))
        if (isNurse) {
            FieldLabel("Sol")
            Stepper("$left", "dk", { left = (left - 1).coerceAtLeast(0) }, { left += 1 })
            FieldLabel("Sağ")
            Stepper("$right", "dk", { right = (right - 1).coerceAtLeast(0) }, { right += 1 })
        }
        if (event.type == "DIAPER") DiaperPicker(event.detail) { detail = it ?: "" }
        else if (!isSleep) {
            FieldLabel("Not")
            DesignInput(detail, { detail = it }, "Detay veya not")
        }
        Box(Modifier.fillMaxWidth().padding(top = 20.dp).height(1.dp).background(c.border))
        Row(
            Modifier.padding(top = 8.dp).height(44.dp).clickable { confirmDelete = true },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Trash, null, tint = c.error, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Kaydı sil", fontSize = 15.sp, color = c.error, fontWeight = FontWeight.Medium)
        }
        CancelSaveRow("Değişiklikleri kaydet", onDismiss) {
            val st = parse(time)
            val en = if (isNurse || isSleep) parse(endTime) else st
            if (st == null || en == null) { error = true; return@CancelSaveRow }
            val atIso = event.at.take(10) + "T${hm(st)}:00"
            val newDetail = when {
                isSleep -> formatMinutes(((en - st + 1440) % 1440).coerceAtLeast(1))
                isNurse -> (listOfNotNull(left.takeIf { it > 0 }?.let { "Sol $it dk" }, right.takeIf { it > 0 }?.let { "Sağ $it dk" }) +
                    listOfNotNull(detail.trim().ifBlank { null }) +
                    listOfNotNull(Regex("(Sol|Sağ) memeden bitti").find(event.detail.orEmpty())?.value)).joinToString(" · ").ifBlank { null }
                else -> detail.ifBlank { null }
            }
            onSave(atIso, newDetail)
        }
    }
}

@Composable
internal fun DeleteConfirmDialog(summary: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val c = LocalBebekColors.current
    Dialog(onDismissRequest = onCancel) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).padding(20.dp)) {
            Text("Bu kayıt silinsin mi?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(
                "$summary. Silindikten sonra 8 saniye içinde geri alabilirsiniz; aile cihazlarından da kaldırılır.",
                fontSize = 14.sp, lineHeight = 21.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp),
            )
            OutlinedButton(
                onClick = onCancel, modifier = Modifier.fillMaxWidth().padding(top = 18.dp).height(48.dp),
                shape = RoundedCornerShape(10.dp), border = androidx.compose.foundation.BorderStroke(1.dp, c.border),
            ) { Text("Vazgeç", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.textStrong) }
            OutlinedButton(
                onClick = onConfirm, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp),
                shape = RoundedCornerShape(10.dp), border = androidx.compose.foundation.BorderStroke(1.dp, c.error),
            ) { Text("Kaydı sil", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.error) }
        }
    }
}


private val DIAPER_KINDS = listOf("Çiş", "Kaka", "Çiş + kaka", "Kuru")
private val DIAPER_TEXTURES = listOf("Sıvı", "Yumuşak", "Normal", "Sert")
private val DIAPER_COLORS = listOf("Sarı", "Hardal", "Yeşil", "Kahve", "Diğer")

/** Bez seçimi: Çiş / Kaka / Çiş + kaka / Kuru; kaka varsa kıvam ve renk. Eski "Islak/Kirli" kayıtlarını da okur. */
@Composable
internal fun DiaperPicker(initial: String?, onChange: (String?) -> Unit) {
    val c = LocalBebekColors.current
    val parts = initial.orEmpty().split("·").map { it.trim() }
    val init = parts.firstOrNull()?.let { p ->
        when {
            p in DIAPER_KINDS -> p
            p.contains("Islak", true) && p.contains("kirli", true) -> "Çiş + kaka"
            p.contains("Islak", true) -> "Çiş"
            p.contains("Kirli", true) -> "Kaka"
            else -> null
        }
    } ?: "Çiş"
    var kind by remember { mutableStateOf<String?>(init) }
    var texture by remember { mutableStateOf(parts.firstOrNull { it in DIAPER_TEXTURES }) }
    var color by remember { mutableStateOf(parts.firstOrNull { it in DIAPER_COLORS }) }
    androidx.compose.runtime.LaunchedEffect(kind, texture, color) {
        val poop = kind == "Kaka" || kind == "Çiş + kaka"
        onChange(listOfNotNull(kind, texture?.takeIf { poop }, color?.takeIf { poop }).joinToString(" · ").ifBlank { null })
    }
    FieldLabel("Ne vardı?")
    // Seçilen türün damlası 400 ms'de alttan dolar.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Çiş", "Kaka", "Çiş + kaka", "Kuru").forEach { o ->
            val sel = kind == o
            val c2 = LocalBebekColors.current
            Column(
                Modifier.weight(1f).heightIn(min = 64.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (sel) c2.actionContainer else c2.surface)
                    .border(if (sel) 1.5.dp else 1.dp, if (sel) c2.action else c2.border, RoundedCornerShape(10.dp))
                    .clickable { kind = o }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                com.berkeozkul.babylog.ui.motion.DropFill(sel && o != "Kuru", if (o == "Kaka") Color(0xFFB0823A) else c2.action, c2.textMuted)
                Text(o, fontSize = 14.sp, color = c2.textStrong, textAlign = TextAlign.Center, fontWeight = if (sel) FontWeight.Medium else FontWeight.Normal, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    if (kind == "Kaka" || kind == "Çiş + kaka") {
    FieldLabel("Kıvam (isteğe bağlı)")
    ChoiceRow(listOf("Sıvı", "Yumuşak", "Normal", "Sert"), texture) { texture = if (texture == it) null else it }
    FieldLabel("Renk (isteğe bağlı)")
    val colors = listOf(
        "Sarı" to Color(0xFFE2B33C), "Hardal" to Color(0xFFC8962E), "Yeşil" to Color(0xFF6F8A3A),
        "Kahve" to Color(0xFF6B4A2E), "Diğer" to Color(0xFFD5D5D0),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        colors.forEach { (name, swatch) ->
            val sel = color == name
            Column(
                Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(10.dp))
                    .border(if (sel) 1.5.dp else 1.dp, if (sel) c.textStrong else c.border, RoundedCornerShape(10.dp))
                    .clickable { color = if (sel) null else name },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.size(16.dp).clip(CircleShape).background(swatch))
                Text(name, fontSize = 11.sp, color = c.textStrong, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    }
}
