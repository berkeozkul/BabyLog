package com.bebektakip.app.ui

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
import com.bebektakip.app.data.Repository
import com.bebektakip.app.db.Baby
import com.bebektakip.app.notify.Notifier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.periodUntil
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

private val NightBackground = BebekDarkColors.background
private val NightSheet = BebekDarkColors.surface
private val NightSurface = BebekDarkColors.surfaceRaised
private val NightSelected = BebekDarkColors.actionContainer
private val NightOutline = BebekDarkColors.border
private val NightText = BebekDarkColors.textStrong
private val NightMuted = BebekDarkColors.textMuted
private val NightTeal = BebekDarkColors.action
private val NightTealInk = BebekDarkColors.actionContent
private val NightNurse = Color(0xFFD0A0C4)
private const val NIGHT_NURSING_KEY = "nursing_active"

@Composable
fun TodayAdaptiveScreen(
    repo: Repository,
    baby: Baby,
    notifier: Notifier,
    modifier: Modifier = Modifier,
    darkMode: Boolean = false,
    onOpenProfile: () -> Unit = {},
    onOpenAssistant: () -> Unit = {},
) {
    if (darkMode) {
        TodayNightScreen(repo, baby, modifier, onOpenProfile)
    } else {
        TodayDayScreen(repo, baby, notifier, modifier, onOpenProfile, onOpenAssistant)
    }
}

@Composable
private fun TodayNightScreen(
    repo: Repository,
    baby: Baby,
    modifier: Modifier,
    onOpenProfile: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var startedAt by remember { mutableStateOf<LocalDateTime?>(null) }
    var activeSide by remember { mutableStateOf("Sağ") }
    var now by remember { mutableStateOf(Repository.now()) }
    var showFormula by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var pausedAt by remember { mutableStateOf<LocalDateTime?>(null) }

    LaunchedEffect(Unit) {
        repo.getSetting(NIGHT_NURSING_KEY)?.takeIf(String::isNotBlank)?.split("|")?.let { parts ->
            startedAt = parts.firstOrNull()?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
            activeSide = parts.getOrNull(1) ?: "Sağ"
        }
    }
    LaunchedEffect(startedAt, paused) {
        while (startedAt != null && !paused) {
            now = Repository.now()
            delay(1_000)
        }
    }

    val elapsedSeconds = startedAt?.let { nightSecondsBetween(it, now) } ?: 0L
    val elapsedText = nightTimer(elapsedSeconds)
    val sheetOffset = with(LocalDensity.current) { 24.dp.roundToPx() }

    fun switchSide(side: String) {
        activeSide = side
        startedAt?.let { start -> scope.launch { repo.setSetting(NIGHT_NURSING_KEY, "$start|$side") } }
    }

    fun finishNursing() {
        val start = startedAt ?: return
        scope.launch {
            val end = pausedAt ?: Repository.now()
            val minutes = (nightSecondsBetween(start, end) / 60).toInt().coerceAtLeast(1)
            repo.addEvent("NURSE", "$activeSide · ${formatMinutes(minutes)}")
            repo.setSetting(NIGHT_NURSING_KEY, "")
            startedAt = null
            pausedAt = null
            paused = false
        }
    }

    fun togglePause() {
        if (!paused) {
            val stoppedAt = Repository.now()
            now = stoppedAt
            pausedAt = stoppedAt
            paused = true
            return
        }
        val resumedAt = Repository.now()
        val pauseStart = pausedAt ?: resumedAt
        startedAt = startedAt?.let { resumedNursingStart(it, pauseStart, resumedAt, TimeZone.currentSystemDefault()) }
        now = resumedAt
        pausedAt = null
        paused = false
        startedAt?.let { start -> scope.launch { repo.setSetting(NIGHT_NURSING_KEY, "$start|$activeSide") } }
    }

    Box(modifier.fillMaxSize().background(NightBackground)) {
        Column(Modifier.fillMaxSize()) {
            NightTopBar(baby, now, onOpenProfile)
            if (startedAt != null) {
                NightNursingPanel(
                    start = nightTime(startedAt!!),
                    elapsed = elapsedText,
                    activeSide = activeSide,
                    paused = paused,
                    onSide = ::switchSide,
                    onFinish = ::finishNursing,
                    onPause = ::togglePause,
                )
                Text(
                    "Son kayıtlarınızı aşağıdaki hızlı işlemlerden ekleyebilirsiniz.",
                    fontSize = 15.sp,
                    color = NightMuted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                )
            } else {
                NightEmptyTimer(
                    onStart = {
                        val start = Repository.now()
                        startedAt = start
                        activeSide = "Sağ"
                        scope.launch { repo.setSetting(NIGHT_NURSING_KEY, "$start|Sağ") }
                    },
                )
            }
            Spacer(Modifier.weight(1f))
            NightQuickActions(onFormula = { showFormula = true })
        }

        AnimatedVisibility(
            visible = showFormula,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(160)),
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { showFormula = false })
        }
        AnimatedVisibility(
            visible = showFormula && startedAt != null,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 250.dp, start = 20.dp, end = 20.dp),
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(120)),
        ) {
            NightMiniTimer(activeSide, elapsedText)
        }
        AnimatedVisibility(
            visible = showFormula,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(
                animationSpec = tween(280, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)),
                initialOffsetY = { sheetOffset },
            ) + fadeIn(tween(220)),
            exit = slideOutVertically(
                animationSpec = tween(180, easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)),
                targetOffsetY = { sheetOffset / 2 },
            ) + fadeOut(tween(140)),
        ) {
            FormulaSheet(
                now = now,
                timerRunning = startedAt != null,
                onDismiss = { showFormula = false },
                onSave = { amount, note ->
                    scope.launch {
                        repo.addEvent("FEED", formulaDetail(amount, note))
                        showFormula = false
                    }
                },
            )
        }
    }
}

private fun nightSecondsBetween(start: LocalDateTime, end: LocalDateTime): Long {
    val zone = TimeZone.currentSystemDefault()
    return (end.toInstant(zone) - start.toInstant(zone)).inWholeSeconds.coerceAtLeast(0)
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

private fun nightTimer(seconds: Long): String =
    "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

internal fun formulaDetail(amount: Int?, note: String): String {
    val amountText = amount?.let { "$it ml" } ?: "Miktar bilinmiyor"
    return note.trim().takeIf(String::isNotEmpty)?.let { "$amountText · $it" } ?: amountText
}

private fun nightTime(value: LocalDateTime): String =
    "${value.hour.toString().padStart(2, '0')}:${value.minute.toString().padStart(2, '0')}"

private fun nightAge(birthDate: String): String {
    val birth = runCatching { LocalDate.parse(birthDate) }.getOrNull() ?: return ""
    val age = birth.periodUntil(Repository.today())
    return "${age.months + age.years * 12} ay ${age.days} gün"
}

@Composable
private fun NightTopBar(baby: Baby, now: LocalDateTime, onOpenProfile: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().border(0.5.dp, NightOutline).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(NightSelected), contentAlignment = Alignment.Center) {
            Text(baby.name.take(1).uppercase(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = NightText)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).clickable(onClick = onOpenProfile)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(baby.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = NightText)
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Bebek değiştir", tint = NightText, modifier = Modifier.size(18.dp))
            }
            Text(nightAge(baby.birthDate), fontSize = 13.sp, color = NightMuted)
        }
        Text(nightTime(now), fontSize = 13.sp, color = NightMuted)
    }
}

@Composable
private fun NightNursingPanel(
    start: String,
    elapsed: String,
    activeSide: String,
    paused: Boolean,
    onSide: (String) -> Unit,
    onFinish: () -> Unit,
    onPause: () -> Unit,
) {
    Column(
        Modifier.padding(horizontal = 20.dp, vertical = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(NightSurface).border(1.dp, NightOutline, RoundedCornerShape(14.dp)).padding(16.dp),
    ) {
        Text("EMZİRME · ${start}'den beri", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = NightNurse, letterSpacing = 0.25.sp)
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
            Text(elapsed, fontSize = 36.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, color = NightText, modifier = Modifier.weight(1f))
            Text(
                "Sol ${if (activeSide == "Sol") elapsed else "0:00"} · Sağ ${if (activeSide == "Sağ") elapsed else "0:00"}\nSon başlanan: $activeSide",
                fontSize = 14.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.End,
                color = NightMuted,
            )
        }
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("Sol", "Sağ").forEach { side ->
                val selected = activeSide == side
                Row(
                    Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (selected) NightSelected else Color.Transparent)
                        .border(if (selected) 2.dp else 1.dp, if (selected) NightTeal else NightOutline, RoundedCornerShape(10.dp))
                        .clickable { onSide(side) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (selected) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = NightTeal, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (selected) "$side · aktif" else side, fontSize = 16.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = NightText)
                }
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onFinish,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NightTeal, contentColor = NightTealInk),
            ) { Text("Bitir ve kaydet", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            Button(
                onClick = onPause,
                modifier = Modifier.height(48.dp).border(1.dp, NightOutline, RoundedCornerShape(10.dp)),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = NightText),
            ) { Text(if (paused) "Sürdür" else "Duraklat", fontSize = 15.sp) }
        }
    }
}

@Composable
private fun NightEmptyTimer(onStart: () -> Unit) {
    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Gece görünümü", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = NightText)
        Text("Düşük ışıkta hızlı kayıt için hazır.", fontSize = 15.sp, color = NightMuted, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
        Button(onClick = onStart, colors = ButtonDefaults.buttonColors(containerColor = NightTeal, contentColor = NightTealInk), shape = RoundedCornerShape(10.dp)) {
            Text("Emzirmeyi başlat", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun NightQuickActions(onFormula: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(NightSurface).border(1.dp, NightOutline).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NightAction("Formül", Icons.Filled.Add, Modifier.weight(1f), onFormula)
        NightAction("Bez", Icons.Filled.Add, Modifier.weight(1f)) {}
        NightAction("Uyku", Icons.Filled.Add, Modifier.weight(1f)) {}
    }
}

@Composable
private fun NightAction(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(56.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, NightOutline, RoundedCornerShape(10.dp)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = NightText, modifier = Modifier.size(18.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = NightText)
    }
}

@Composable
private fun NightMiniTimer(side: String, elapsed: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp)).background(NightSurface).border(1.dp, NightOutline, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(NightNurse))
        Spacer(Modifier.width(8.dp))
        Text("Emzirme sürüyor · $side", fontSize = 14.sp, color = NightText, modifier = Modifier.weight(1f))
        Text(elapsed, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NightText)
    }
}

@Composable
private fun FormulaSheet(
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
        Row(
            Modifier.padding(top = 4.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).background(NightSurface)
                .border(1.dp, NightOutline, RoundedCornerShape(10.dp)).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Şimdi · ${nightTime(now)}", fontSize = 16.sp, color = NightText, modifier = Modifier.weight(1f))
            Text("Değiştir", fontSize = 14.sp, color = NightTeal)
        }

        Text("Miktar", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = NightMuted, modifier = Modifier.padding(top = 16.dp))
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormulaStepButton(Icons.Filled.Remove, "10 ml azalt") { unknown = false; amount = (amount - 10).coerceAtLeast(0) }
            OutlinedTextField(
                value = if (unknown) "" else amount.toString(),
                onValueChange = { value ->
                    unknown = false
                    amount = value.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 999) ?: 0
                },
                modifier = Modifier.weight(1f).height(56.dp),
                suffix = { Text("ml", color = NightMuted) },
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = NightText, textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
            )
            FormulaStepButton(Icons.Filled.Add, "10 ml artır") { unknown = false; amount = (amount + 10).coerceAtMost(999) }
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
            Icon(Icons.Filled.Add, contentDescription = null, tint = NightTeal, modifier = Modifier.size(16.dp))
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
                shape = RoundedCornerShape(10.dp),
            )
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



