package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.model.GrowthPhase
import com.berkeozkul.babylog.model.Insight
import com.berkeozkul.babylog.model.MedDose
import com.berkeozkul.babylog.model.minutesBetween
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

private fun hm(t: LocalDateTime) = "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"

internal object NewIcons {
    val Pill: ImageVector get() = LineIcons.Pill
    val Spark: ImageVector get() = BebekIcons.line("M11 3.5 l2.3 4.7 5.2 .8 -3.8 3.7 .9 5.2 -4.6 -2.4 -4.6 2.4 .9 -5.2 L3.5 9 l5.2 -.8zM19.5 15 v4M17.5 17 h4")
    val Moon: ImageVector get() = BebekIcons.line("M19.5 14.6 A7.5 7.5 0 0 1 9.4 4.5 a7.5 7.5 0 1 0 10.1 10.1zM15 3.5 h4 l-4 4 h4")
    val Sun: ImageVector get() = BebekIcons.line("M3 18.5 h18M7 18.5 a5 5 0 0 1 10 0M12 7.5 v3M5.7 11.6 l1.9 1.3M18.3 11.6 l-1.9 1.3M9 21 h6")
    val Drop: ImageVector get() = BebekIcons.line("M12 3.5 c3.2 3.8 6 7.2 6 10.5 a6 6 0 0 1 -12 0 c0 -3.3 2.8 -6.7 6 -10.5zM9.4 14.6 a2.6 2.6 0 0 0 2.6 2.6")
    val Trend: ImageVector get() = BebekIcons.line("M5 21 V3.5M5 4 h12.5 L15 8.5 l2.5 4.5 H5")
    val ChevronRight: ImageVector get() = BebekIcons.line("M9 5 l7 7 -7 7")
    val Warning: ImageVector get() = BebekIcons.line("M10.3 4.2 L2.8 17.5 A2 2 0 0 0 4.5 20.5 h15 a2 2 0 0 0 1.7 -3 L13.7 4.2 a2 2 0 0 0 -3.4 0zM12 9.5 v4M12 17 v.01")
}

/** Tasarımdaki kart kabuğu: 20 kenar boşluğu, surface, ince çerçeve, 14 köşe, 16 iç boşluk. */
@Composable
internal fun NewCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalBebekColors.current
    Column(
        modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp),
        content = content,
    )
}

@Composable
internal fun CardCaps(text: String, icon: ImageVector, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.26.sp, color = color)
    }
}

@Composable
internal fun ThinBar(fraction: Float, color: Color) {
    val c = LocalBebekColors.current
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.surfaceSubtle)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(color))
    }
}

@Composable
internal fun CardButton(text: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
            .then(if (primary) Modifier.background(c.action) else Modifier.border(1.dp, c.border, RoundedCornerShape(10.dp)))
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (primary) c.actionContent else c.textStrong)
    }
}

// ---------------------------------------------------------------------------
// 7 · İlaç sayacı (tasarım: NewMeds 1–2)
// ---------------------------------------------------------------------------

@Composable
internal fun MedTimerCard(d: MedDose, now: LocalDateTime, onGiven: () -> Unit, onSkip: () -> Unit) {
    val c = LocalBebekColors.current
    val total = d.intervalHours * 60
    val left = minutesBetween(now, d.nextAt)
    val ready = left <= 0
    NewCard {
        CardCaps("İLAÇ SAYACI", NewIcons.Pill, c.health)
        Text(d.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 8.dp))
        Text("Son doz ${hm(d.at)}${if (d.dose.isNotBlank()) " · ${d.dose}" else ""}", fontSize = 14.sp, color = c.textMuted)
        if (!ready) {
            Text(
                buildAnnotatedString {
                    append("Sonraki doza ")
                    append(if (left >= 60) "${left / 60} sa ${left % 60} dk" else "$left dk")
                },
                fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 10.dp),
            )
            Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text("Son: ${hm(d.at)}", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.weight(1f))
                Text("Sonraki: ${hm(d.nextAt)}", fontSize = 13.sp, color = c.textMuted)
            }
            Spacer(Modifier.height(6.dp))
            ThinBar((total - left).toFloat() / total, c.health)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                Text("Sonraki doz verilebilir", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                NiniMascot(NiniState.MEDICINE, 40.dp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp, bottom = 10.dp)) {
                Text(
                    "VERİLEBİLİR", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.success,
                    modifier = Modifier.border(1.dp, c.success, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Aralık ${d.intervalHours} sa · ${hm(d.nextAt)}'ten beri", fontSize = 14.sp, color = c.textMuted)
            }
            ThinBar(1f, c.success)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CardButton("Doz verildi", true, Modifier.weight(1f), onGiven)
                CardButton("Atla", false, onClick = onSkip)
            }
        }
    }
}

/** Aralık dolmadan doz uyarısı (tasarım: NewMeds 5). */
@Composable
internal fun EarlyDoseDialog(sinceMinutes: Int, intervalHours: Int, onCancel: () -> Unit, onSaveAnyway: () -> Unit) {
    val c = LocalBebekColors.current
    androidx.compose.ui.window.Dialog(onDismissRequest = onCancel) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp)) {
            Icon(NewIcons.Warning, null, tint = c.warning, modifier = Modifier.size(28.dp))
            Text(
                "Son dozdan ${if (sinceMinutes >= 60) "${sinceMinutes / 60} sa ${sinceMinutes % 60} dk" else "$sinceMinutes dk"} geçti",
                fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 10.dp),
            )
            Text(
                "Seçtiğiniz aralık $intervalHours saat. Erken doz vermeden önce doktorunuza ya da eczacınıza danışın. Yine de kaydetmek isterseniz saatini doğru girin.",
                fontSize = 16.sp, lineHeight = 23.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp),
            )
            CardButton("Vazgeç", true, Modifier.fillMaxWidth().padding(top = 20.dp).heightIn(min = 52.dp), onCancel)
            CardButton("Yine de kaydet", false, Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 52.dp), onSaveAnyway)
        }
    }
}

// ---------------------------------------------------------------------------
// 5 · Fark ettiklerimiz (tasarım: NewPatterns)
// ---------------------------------------------------------------------------

@Composable
internal fun InsightsCard(insights: List<Insight>, recordedDays: Int, onAsk: ((Insight) -> Unit)? = null, onHide: (Insight) -> Unit) {
    val c = LocalBebekColors.current
    if (recordedDays >= 5 && insights.isEmpty()) return
    NewCard {
        CardCaps("FARK ETTİKLERİMİZ", NewIcons.Spark, c.action)
        if (recordedDays < 5) {
            Text(
                buildAnnotatedString {
                    append("Örüntüleri görebilmek için en az ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("5 günlük") }
                    append(" kayıt gerekiyor. Şu an $recordedDays gün var.")
                },
                fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong, modifier = Modifier.padding(top = 10.dp),
            )
            Spacer(Modifier.height(10.dp))
            ThinBar(recordedDays / 5f, c.action)
            Text("$recordedDays / 5 gün", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
            return@NewCard
        }
        insights.forEachIndexed { i, ins ->
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Icon(
                    when (ins.icon) { "sleep" -> NewIcons.Moon; "day" -> NewIcons.Sun; "feed" -> NewIcons.Drop; else -> NewIcons.Trend },
                    null, tint = c.textMuted, modifier = Modifier.padding(top = 2.dp).size(18.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(ins.title, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(ins.body, fontSize = 14.sp, lineHeight = 19.6.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
                    if (onAsk != null) Text(
                        "Doktora sor", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                        modifier = Modifier.padding(top = 6.dp).clickable { onAsk(ins) }.heightIn(min = 32.dp),
                    )
                }
                Text(
                    "Gizle", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.textMuted,
                    modifier = Modifier.clickable { onHide(ins) }.heightIn(min = 36.dp).padding(horizontal = 4.dp),
                )
            }
            if (i < insights.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        Text(
            "Kayıtlarınızdan çıkarılan genel gözlemlerdir; tıbbi değerlendirme değildir.",
            fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// 6 · Gelişim dönemi (tasarım: NewLeaps)
// ---------------------------------------------------------------------------

internal fun phaseRange(birth: LocalDate, p: GrowthPhase): String {
    val a = com.berkeozkul.babylog.model.phaseStart(birth, p); val b = com.berkeozkul.babylog.model.phaseEnd(birth, p)
    return "~${trShortDate(a)} – ${trShortDate(b)}"
}

@Composable
internal fun GrowthPhaseCard(birth: LocalDate, today: LocalDate, phase: GrowthPhase, onOpen: () -> Unit) {
    val c = LocalBebekColors.current
    val now = com.berkeozkul.babylog.model.ageInDays(birth, today) >= phase.startDay
    NewCard {
        CardCaps(
            (if (now) "ŞU AN · " else "YAKINDA · ") + "${phase.label} ${phase.title}".uppercase(),
            NewIcons.Trend, c.action,
        )
        Text(phase.cardBody, fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(phaseRange(birth, phase), fontSize = 13.sp, color = c.textMuted, modifier = Modifier.weight(1f))
            Row(Modifier.clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically) {
                Text("Takvim", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.action)
                Spacer(Modifier.width(4.dp))
                Icon(NewIcons.ChevronRight, null, tint = c.action, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
internal fun GrowthPhasesPage(birth: LocalDate, babyName: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val ageDays = com.berkeozkul.babylog.model.ageInDays(birth, com.berkeozkul.babylog.data.Repository.today())
    DetailPage("Gelişim dönemleri", onBack, modifier, subtitle = "Doğumdan 1 yaşa · $babyName") {
        Spacer(Modifier.height(8.dp))
        val phases = com.berkeozkul.babylog.model.GROWTH_PHASES
        phases.forEachIndexed { i, p ->
            val w = com.berkeozkul.babylog.model.phaseWhen(p, ageDays)
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                Column(Modifier.width(16.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (w) {
                        com.berkeozkul.babylog.model.PhaseWhen.PAST -> Box(Modifier.padding(top = 20.dp).size(8.dp).clip(CircleShape).background(c.textMuted))
                        com.berkeozkul.babylog.model.PhaseWhen.NOW -> Box(
                            Modifier.padding(top = 12.dp).size(24.dp).clip(CircleShape).background(c.actionContainer).padding(4.dp).clip(CircleShape).background(c.action),
                        )
                        com.berkeozkul.babylog.model.PhaseWhen.NEXT -> Box(Modifier.padding(top = 18.dp).size(12.dp).clip(CircleShape).background(c.background).border(2.dp, c.textMuted, CircleShape))
                    }
                    if (i < phases.lastIndex) Box(Modifier.width(2.dp).weight(1f).background(c.border))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f).padding(vertical = if (w == com.berkeozkul.babylog.model.PhaseWhen.NOW) 8.dp else 10.dp)) {
                    if (w == com.berkeozkul.babylog.model.PhaseWhen.NOW) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (c.background.luminanceIsDark()) c.actionContainer else c.surface)
                                .border(1.dp, c.action, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text("${p.label} · ŞU AN", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action)
                            Text(p.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            Text("${phaseRange(birth, p)} · ${p.body}", fontSize = 14.sp, lineHeight = 19.6.sp, color = c.textMuted)
                        }
                    } else {
                        val past = w == com.berkeozkul.babylog.model.PhaseWhen.PAST
                        Text(p.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted)
                        Text(p.title, fontSize = 16.sp, fontWeight = if (past) FontWeight.Medium else FontWeight.SemiBold, color = if (past) c.textMuted else c.textStrong)
                        Text(p.body, fontSize = 14.sp, lineHeight = 19.6.sp, color = c.textMuted)
                    }
                }
            }
        }
        Text(
            "Dönemler yaygın gözlemlere dayanır ve bebekten bebeğe haftalarca kayabilir.",
            fontSize = 12.sp, lineHeight = 17.sp, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }
}

private fun Color.luminanceIsDark(): Boolean = (0.299 * red + 0.587 * green + 0.114 * blue) < 0.5
