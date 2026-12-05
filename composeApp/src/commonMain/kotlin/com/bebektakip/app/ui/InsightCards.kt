package com.bebektakip.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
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
import com.bebektakip.app.model.Insight
import com.bebektakip.app.model.MedDose
import com.bebektakip.app.model.PhaseStatus
import com.bebektakip.app.model.minutesBetween
import kotlinx.datetime.LocalDateTime

private fun hm(t: LocalDateTime) = "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"

/** Shared card shell: surface, hairline border, small caps header with a colored dot. */
@Composable
internal fun InfoCard(caps: String, dot: Color, modifier: Modifier = Modifier, trailing: String? = null, onTrailing: () -> Unit = {}, content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(
        modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(8.dp))
            Text(caps, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, modifier = Modifier.weight(1f))
            if (trailing != null) Text(trailing, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.clickable(onClick = onTrailing))
        }
        content()
    }
}

/** 7 · Next allowed dose countdown for each active medicine. */
@Composable
internal fun MedTimerCard(doses: List<MedDose>, now: LocalDateTime) {
    if (doses.isEmpty()) return
    val c = LocalBebekColors.current
    InfoCard("İLAÇ SAYACI", c.health) {
        doses.forEach { d ->
            val total = d.intervalHours * 60
            val left = minutesBetween(now, d.nextAt)
            val ready = left <= 0
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(d.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                    Text(
                        if (ready) "Verilebilir" else "${left / 60} sa ${left % 60} dk",
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (ready) c.success else c.textStrong,
                    )
                }
                LinearProgressIndicator(
                    progress = { ((total - left).toFloat() / total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = if (ready) c.success else c.health, trackColor = c.surfaceSubtle,
                )
                Text(
                    "Son doz ${hm(d.at)}${if (d.dose.isNotBlank()) " · ${d.dose}" else ""} · sonraki en erken ${hm(d.nextAt)}",
                    fontSize = 13.sp, color = c.textMuted,
                )
            }
        }
        Text("Aralık, kayıtta yazdığınız süredir. Doz için doktorunuza danışın.", fontSize = 12.sp, color = c.textMuted)
    }
}

/** 5 · Gentle pattern notes. Each can be hidden for the day. */
@Composable
internal fun InsightsCard(insights: List<Insight>, onHide: (Insight) -> Unit) {
    if (insights.isEmpty()) return
    val c = LocalBebekColors.current
    InfoCard("FARK ETTİKLERİMİZ", c.action) {
        insights.forEachIndexed { i, ins ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(ins.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(ins.body, fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted)
                Text("Gizle", fontSize = 13.sp, color = c.action, modifier = Modifier.padding(top = 2.dp).clickable { onHide(ins) })
            }
        }
        Text("Öneriler kayıtlarınıza dayanır, tıbbi değerlendirme değildir.", fontSize = 12.sp, color = c.textMuted)
    }
}

/** 6 · Current / upcoming growth phase. */
@Composable
internal fun GrowthPhaseCard(status: List<PhaseStatus>, onOpen: () -> Unit) {
    if (status.isEmpty()) return
    val c = LocalBebekColors.current
    InfoCard("GELİŞİM DÖNEMİ", c.feed, trailing = "Takvim", onTrailing = onOpen) {
        status.forEach { s ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (s.current) "Şu an · ${s.phase.title}" else "${s.startsInDays} gün sonra · ${s.phase.title}",
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
                )
                Text(s.phase.body, fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted)
            }
        }
    }
}
