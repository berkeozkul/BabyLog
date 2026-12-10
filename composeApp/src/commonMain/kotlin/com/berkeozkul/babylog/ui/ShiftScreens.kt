package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.model.ShiftPlan
import com.berkeozkul.babylog.model.currentShift
import com.berkeozkul.babylog.model.hh
import com.berkeozkul.babylog.model.shiftBlocks
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime

internal val ShiftA = Color(0xFF7D4A6E)
internal val ShiftB = Color(0xFF4A5A8C)

private fun isWeekend(d: kotlinx.datetime.LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY

internal fun ShiftPlan.todayHours(): String = forDay(isWeekend(Repository.today()))

@Composable
internal fun ShiftNamesSheet(initial: List<String>, onDismiss: () -> Unit, onSave: (List<String>) -> Unit) {
    var a by remember { mutableStateOf(initial.getOrElse(0) { "" }) }
    var b by remember { mutableStateOf(initial.getOrElse(1) { "" }) }
    DesignSheet("Nöbetçiler", onDismiss) {
        FieldLabel("Anne")
        DesignInput(a, { a = it }, "Örn. Zeynep", focused = true)
        FieldLabel("Baba")
        DesignInput(b, { b = it }, "Örn. Emre")
        Spacer(Modifier.height(16.dp))
        PrimaryAction("Kaydet", enabled = a.isNotBlank() && b.isNotBlank()) { onSave(listOf(a.trim(), b.trim())) }
    }
}

/** Bugün ekranı üstündeki şerit (tasarım: NewShift 3). */
@Composable
internal fun ShiftStrip(plan: ShiftPlan, now: LocalDateTime, night: List<com.berkeozkul.babylog.model.NightBlock>, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    val duty = dutyNow(plan, nightDateFor(plan.night, now), night, now)
    val owner = duty.who
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(c.surfaceSubtle).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val name = plan.names.getOrElse(owner) { "" }
        MemberAvatar(name, 28, ring = Members.colorOf(name) ?: if (owner == 0) ShiftA else ShiftB)
        Spacer(Modifier.width(10.dp))
        Text(
            buildAnnotatedString {
                append("Şu an nöbet: ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(plan.names.getOrElse(owner) { "" }) }
                append(" · ${com.berkeozkul.babylog.model.timeLocative(duty.until.hour * 60 + duty.until.minute)} ${com.berkeozkul.babylog.model.nameDative(plan.names.getOrElse(1 - owner) { "" })} geçiyor")
            },
            fontSize = 14.sp, color = c.textStrong, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        MemberAvatar(plan.names.getOrElse(1 - owner) { "" }, 24)
    }
}

/** Devir teslim sheet'i (tasarım: NewShift 5). */
@Composable
internal fun HandoverSheet(repo: Repository, plan: ShiftPlan, recent: List<Event>, night: List<com.berkeozkul.babylog.model.NightBlock>, onDismiss: () -> Unit) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { note = repo.getSetting(ShiftPlan.NOTE_KEY).orEmpty() }
    val now = Repository.now()
    val duty = dutyNow(plan, nightDateFor(plan.night, now), night, now)
    val owner = duty.who
    fun t(e: Event) = runCatching { sheetTime(LocalDateTime.parse(e.at)) }.getOrDefault("")
    val feed = recent.firstOrNull { it.type == "NURSE" || it.type == "FEED" }
    val diaper = recent.firstOrNull { it.type == "DIAPER" }
    val sw = recent.firstOrNull { it.type == "SLEEP" || it.type == "WAKE" }
    val med = recent.firstOrNull { it.type == "MED" }
    DesignSheet("Devir teslim", onDismiss) {
        Text("${plan.names.getOrElse(owner) { "" }} → ${plan.names.getOrElse(1 - owner) { "" }} · ${sheetTime(duty.until)}", fontSize = 14.sp, color = c.textMuted)
        Column(Modifier.padding(top = 12.dp)) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            @Composable fun row(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, label: String, value: String) {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(label, fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                    Text(value, fontSize = 15.sp, color = c.textMuted)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            }
            row(LineIcons.Nurse, c.nurse, "Son beslenme", feed?.let { "${t(it)}${it.detail?.let { d -> " · $d" }.orEmpty()}" } ?: "—")
            row(LineIcons.Diaper, c.diaper, "Son bez", diaper?.let { "${t(it)}${it.detail?.let { d -> " · ${d.lowercase()}" }.orEmpty()}" } ?: "—")
            row(LineIcons.Moon, c.sleep, "Uyku", sw?.let { if (it.type == "SLEEP" && it.detail == null) "${t(it)}'ten beri uyuyor" else "${t(it)}'de uyandı" } ?: "—")
            row(LineIcons.Pill, c.health, "İlaç", med?.let { "${t(it)} ${it.detail?.substringBefore(" · her").orEmpty()}" } ?: "—")
        }
        FieldLabel("Not", top = 16)
        DesignInput(note, { note = it; scope.launch { repo.setSetting(ShiftPlan.NOTE_KEY, it) } }, "Sıradakine iletmek istediğiniz bir şey")
        Spacer(Modifier.height(16.dp))
        PrimaryAction("Devraldım") {
            scope.launch { repo.setSetting(ShiftPlan.NOTE_KEY, ""); onDismiss() }
        }
    }
}
