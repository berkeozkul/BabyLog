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

/** 24 saatlik bant; düzenleme modunda bir saate dokunmak sahibini değiştirir. */
@Composable
private fun ShiftBar(plan: ShiftPlan, hours: String, nowHour: Float?, onToggle: ((Int) -> Unit)?) {
    val c = LocalBebekColors.current
    BoxWithConstraints(Modifier.fillMaxWidth().height(44.dp)) {
        val w = maxWidth
        shiftBlocks(hours).forEach { (a, b, who) ->
            Box(
                Modifier.offset(x = w * (a / 24f)).width(w * ((b - a) / 24f)).fillMaxHeight().padding(2.dp)
                    .clip(RoundedCornerShape(6.dp)),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(if (who == 0) ShiftA.copy(alpha = 0.85f) else ShiftB.copy(alpha = 0.9f))
                    if (who == 1) clipRect {
                        var x = -size.height
                        while (x < size.width) {
                            drawLine(Color.White.copy(alpha = 0.35f), Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 3.dp.toPx())
                            x += 8.dp.toPx()
                        }
                    }
                }
                val label = plan.roles.getOrElse(who) { "" } + if (who == 0 && b - a >= 10) " · gündüz" else ""
                Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, softWrap = false,
                    modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 6.dp))
            }
        }
        if (onToggle != null) Row(Modifier.fillMaxSize()) {
            repeat(24) { h -> Box(Modifier.weight(1f).fillMaxHeight().clickable { onToggle(h) }) }
        }
        nowHour?.let { Box(Modifier.offset(x = w * (it / 24f)).width(2.dp).height(56.dp).offset(y = (-6).dp).background(c.textStrong)) }
    }
}

private fun ownerRanges(hours: String, who: Int): String =
    shiftBlocks(hours).filter { it.third == who }.joinToString(" · ") { "${hh(it.first)} – ${if (it.second == 24) "24:00" else hh(it.second)}" }

@Composable
internal fun ShiftPlanPage(repo: Repository, babyName: String, onBack: () -> Unit, onInvite: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var plan by remember { mutableStateOf<ShiftPlan?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf("Bu gece") }
    var editing by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { plan = ShiftPlan.decode(repo.getSetting(ShiftPlan.KEY)); loaded = true }
    fun save(p: ShiftPlan) { plan = p; scope.launch { repo.setSetting(ShiftPlan.KEY, p.encode()) } }

    val p = plan
    if (loaded && p == null) {
        DetailPage("Nöbet planı", onBack, modifier, subtitle = babyName) {
            Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 110.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(LineIcons.Family, null, tint = c.textMuted, modifier = Modifier.size(28.dp))
                }
                Text("Henüz nöbet planı yok", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
                Text(
                    "Geceyi bölüşün: kimin hangi saatlerde kalkacağını belirleyin, devirde özet otomatik gelsin.",
                    fontSize = 16.sp, lineHeight = 24.sp, color = c.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Spacer(Modifier.height(20.dp))
                CardButton("Plan oluştur", true, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { naming = true }
                Text(
                    buildAnnotatedString {
                        append("Plan için ailede en az 2 kişi olmalı · ")
                        withStyle(SpanStyle(color = c.action, fontWeight = FontWeight.Bold)) { append("Kişi davet et") }
                    },
                    fontSize = 14.sp, color = c.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp).clickable(onClick = onInvite),
                )
            }
        }
    } else if (p != null) {
        val hours = when (tab) { "Hafta içi" -> p.weekday; "Hafta sonu" -> p.weekend; else -> p.tonight }
        fun setHours(h: String) = save(when (tab) { "Hafta içi" -> p.copy(weekday = h); "Hafta sonu" -> p.copy(weekend = h); else -> p.copy(tonight = h) })
        val now = Repository.now()
        DetailPage(
            "Nöbet planı", onBack, modifier, subtitle = "$babyName · ${p.names.joinToString(" ve ")}",
            action = if (editing) "Bitti" else "Düzenle", onAction = { editing = !editing },
        ) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(6.dp))
                ChoiceRow(listOf("Bu gece", "Hafta içi", "Hafta sonu"), tab, height = 44) { tab = it }
                Spacer(Modifier.height(10.dp))
                ShiftBar(p, hours, if (tab == "Bu gece") now.hour + now.minute / 60f else null, if (editing) { h ->
                    val arr = hours.toCharArray(); arr[h] = if (arr[h] == '0') '1' else '0'; setHours(arr.concatToString())
                } else null)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("00", "06", "12", "18", "24").forEach { Text(it, fontSize = 12.sp, color = c.textMuted) }
                }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    listOf(0, 1).forEach { who ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(14.dp, 10.dp).clip(RoundedCornerShape(2.dp)).background(if (who == 0) ShiftA else ShiftB))
                            Spacer(Modifier.width(6.dp))
                            Text("${p.roles.getOrElse(who) { "" }} · ${if (who == 0) "düz" else "çizgili"}", fontSize = 13.sp, color = c.textMuted)
                        }
                    }
                }
                if (editing) Text("Bir saate dokunarak kişiyi değiştirin.", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
            }
            SectionCaps(tab, top = 24)
            val (nowOwner, _) = currentShift(p.todayHours(), now.hour)
            listOf(0, 1).forEach { who ->
                ListRow(
                    "${p.roles.getOrElse(who) { "" }} · ${p.names.getOrElse(who) { "" }}", ownerRanges(hours, who), chevron = false,
                    leading = { Icon(LineIcons.Baby, null, tint = if (who == 0) ShiftA else ShiftB, modifier = Modifier.size(20.dp)) },
                    end = if (tab == "Bu gece" && who == nowOwner) ({ Text("Şu an", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.success) }) else null,
                    onClick = if (editing) ({ naming = true }) else null,
                )
            }
            SectionCaps("Tekrar")
            SwitchRow("Her gün aynı plan", "Hafta sonu ayrı plan", p.sameEveryDay) { save(p.copy(sameEveryDay = it)) }
            SwitchRow("Devir bildirimi", "Nöbet bitmeden 10 dk önce", p.notify) { save(p.copy(notify = it)) }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (naming) ShiftNamesSheet(plan?.names ?: listOf("", ""), onDismiss = { naming = false }) { names ->
        naming = false
        save(plan?.copy(names = names) ?: ShiftPlan.create(names))
    }
}

@Composable
private fun ShiftNamesSheet(initial: List<String>, onDismiss: () -> Unit, onSave: (List<String>) -> Unit) {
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
internal fun ShiftStrip(plan: ShiftPlan, now: LocalDateTime, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    val (owner, next) = currentShift(plan.todayHours(), now.hour)
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(c.surfaceSubtle).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (owner == 0) ShiftA else ShiftB))
        Spacer(Modifier.width(10.dp))
        Text(
            buildAnnotatedString {
                append("Şu an nöbet: ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(plan.roles.getOrElse(owner) { "" }) }
                append(" · ${hh(next)}'de ${plan.roles.getOrElse(1 - owner) { "" }}'ya geçiyor")
            },
            fontSize = 14.sp, color = c.textStrong, modifier = Modifier.weight(1f),
        )
        Icon(NewIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(16.dp))
    }
}

/** Devir teslim sheet'i (tasarım: NewShift 5). */
@Composable
internal fun HandoverSheet(repo: Repository, plan: ShiftPlan, recent: List<Event>, onDismiss: () -> Unit) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { note = repo.getSetting(ShiftPlan.NOTE_KEY).orEmpty() }
    val now = Repository.now()
    val (owner, next) = currentShift(plan.todayHours(), now.hour)
    fun t(e: Event) = runCatching { sheetTime(LocalDateTime.parse(e.at)) }.getOrDefault("")
    val feed = recent.firstOrNull { it.type == "NURSE" || it.type == "FEED" }
    val diaper = recent.firstOrNull { it.type == "DIAPER" }
    val sw = recent.firstOrNull { it.type == "SLEEP" || it.type == "WAKE" }
    val med = recent.firstOrNull { it.type == "MED" }
    DesignSheet("Devir teslim", onDismiss) {
        Text("${plan.names.getOrElse(owner) { "" }} → ${plan.names.getOrElse(1 - owner) { "" }} · ${hh(next)}", fontSize = 14.sp, color = c.textMuted)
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
