package com.berkeozkul.babylog.ui

import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.notify.Notifier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.periodUntil
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

private val NightBackground: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.background
private val NightSheet: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.surface
private val NightSurface: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.surfaceRaised
private val NightSelected: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.actionContainer
private val NightOutline: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.border
private val NightText: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.textStrong
private val NightMuted: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.textMuted
private val NightTeal: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.action
private val NightTealInk: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.actionContent
private val NightNurse: Color
    @Composable @ReadOnlyComposable get() = LocalBebekColors.current.nurse

@Composable
fun TodayAdaptiveScreen(
    repo: Repository,
    baby: Baby,
    notifier: Notifier,
    modifier: Modifier = Modifier,
    onOpenProfile: () -> Unit = {},
    onOpenAssistant: () -> Unit = {},
    onOpenMemories: () -> Unit = {},
    onOpenSounds: () -> Unit = {},
    onOpenShift: () -> Unit = {},
    onOpenExplore: () -> Unit = {},
    onOpenWakeSettings: () -> Unit = {},
) {
    // Bugün ekranı.
    TodayDayScreen(repo, baby, notifier, modifier, onOpenProfile, onOpenAssistant, onOpenMemories, onOpenSounds, onOpenShift, onOpenExplore, onOpenWakeSettings)
}

internal fun resumedNursingStart(
    start: LocalDateTime,
    pausedAt: LocalDateTime,
    resumedAt: LocalDateTime,
    zone: TimeZone,
): LocalDateTime {
    val pausedDuration = resumedAt.toInstant(zone) - pausedAt.toInstant(zone)
    return (start.toInstant(zone) + pausedDuration).toLocalDateTime(zone)
}

internal fun formulaDetail(amount: Int?, note: String): String {
    val amountText = amount?.let { "$it ml" } ?: "Miktar bilinmiyor"
    return note.trim().takeIf(String::isNotEmpty)?.let { "$amountText · $it" } ?: amountText
}

private fun nightTime(value: LocalDateTime): String =
    "${value.hour.toString().padStart(2, '0')}:${value.minute.toString().padStart(2, '0')}"

@Composable
internal fun NightMiniTimer(side: String, elapsed: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp)).background(NightSurface).border(1.dp, NightOutline, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.berkeozkul.babylog.ui.motion.PulseDot(NightNurse)
        Spacer(Modifier.width(8.dp))
        Text("Emzirme sürüyor · $side", fontSize = 14.sp, color = NightText, modifier = Modifier.weight(1f))
        Text(elapsed, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NightText, style = com.berkeozkul.babylog.ui.motion.TabularNums)
    }
}

@Composable
internal fun FormulaSheet(
    now: LocalDateTime,
    timerRunning: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int?, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var amount by remember { mutableIntStateOf(90) }
    var unknown by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)).background(NightSheet)
            .border(1.dp, NightOutline, RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 34.dp),
    ) {
        Box(Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(NightOutline).align(Alignment.CenterHorizontally))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Formül ekle", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = NightText, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Vazgeç", fontSize = 16.sp, color = NightMuted) }
        }

        Text("Saat", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = NightMuted, modifier = Modifier.padding(top = 8.dp))
        var pickTime by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { EventClock.set(null) }
        val picked = EventClock.pending
        Row(
            Modifier.padding(top = 4.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).background(NightSurface)
                .border(1.dp, NightOutline, RoundedCornerShape(10.dp)).clickable { pickTime = true }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(picked?.let { (if (it.date == now.date) "Bugün · " else "Dün · ") + nightTime(it) } ?: "Şimdi · ${nightTime(now)}",
                fontSize = 16.sp, color = NightText, modifier = Modifier.weight(1f))
            Text("Değiştir", fontSize = 14.sp, color = NightTeal)
        }
        if (pickTime) TimePickerSheet("Saat", picked ?: com.berkeozkul.babylog.data.Repository.now(), { pickTime = false }, { EventClock.set(it); pickTime = false })

        Text("Miktar", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = NightMuted, modifier = Modifier.padding(top = 16.dp))
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormulaStepButton(LineIcons.Minus, "10 ml azalt") { unknown = false; amount = (amount - 10).coerceAtLeast(0) }
            OutlinedTextField(
                value = if (unknown) "" else amount.toString(),
                onValueChange = { value ->
                    unknown = false
                    amount = value.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 999) ?: 0
                },
                modifier = Modifier.weight(1f).height(56.dp),
                suffix = { Text("ml", color = NightMuted) },
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = NightText, textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done, keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
            )
            FormulaStepButton(LineIcons.Plus, "10 ml artır") { unknown = false; amount = (amount + 10).coerceAtMost(999) }
        }

        Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf<Int?>(60, 90, 120, null).forEach { option ->
                val selected = if (option == null) unknown else !unknown && amount == option
                Box(
                    Modifier.weight(if (option == null) 1.35f else 1f).height(40.dp).clip(RoundedCornerShape(20.dp))
                        .background(if (selected) NightSelected else Color.Transparent)
                        .border(1.dp, if (selected) NightTeal else NightOutline, RoundedCornerShape(20.dp))
                        .clickable { if (option == null) unknown = true else { unknown = false; amount = option } },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        when (option) { 90 -> "90 · son"; null -> "Bilmiyorum"; else -> option.toString() },
                        fontSize = 13.sp,
                        color = if (selected) NightText else NightMuted,
                        maxLines = 1,
                    )
                }
            }
        }

        Row(
            Modifier.padding(top = 12.dp).fillMaxWidth().height(48.dp).clickable { showDetails = !showDetails },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Plus, contentDescription = null, tint = NightTeal, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Marka, kalan miktar veya not ekle", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = NightTeal)
        }
        if (showDetails) {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Not", color = NightMuted) },
                textStyle = androidx.compose.ui.text.TextStyle(color = NightText),
                shape = RoundedCornerShape(10.dp), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
        }
        Button(
            onClick = { onSave(if (unknown) null else amount, note) },
            modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NightTeal, contentColor = NightTealInk),
        ) { Text("Kaydet", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
        if (timerRunning) {
            Text("Emzirme zamanlayıcısı çalışmaya devam eder.", fontSize = 13.sp, color = NightMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp).fillMaxWidth())
        }
    }
}

@Composable
private fun FormulaStepButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(NightSurface)
            .border(1.dp, NightOutline, RoundedCornerShape(10.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = NightText)
    }
}



