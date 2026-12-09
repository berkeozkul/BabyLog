package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.model.GUIDES
import com.berkeozkul.babylog.model.GUIDE_CATEGORIES
import com.berkeozkul.babylog.model.Guide
import kotlinx.datetime.LocalDate
import kotlinx.datetime.monthsUntil

@Composable
fun ExploreScreen(baby: Baby, modifier: Modifier = Modifier, onBack: () -> Unit, onDevelopment: () -> Unit = {}, showDevLink: Boolean = true) {
    val c = LocalBebekColors.current
    val age = runCatching { LocalDate.parse(baby.birthDate).monthsUntil(Repository.today()) }.getOrDefault(0)
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Guide?>(null) }

    open?.let { g ->
        DetailPage(g.title, { open = null }, modifier, subtitle = g.category) {
            g.body.forEach { p ->
                Text(p, fontSize = 16.sp, lineHeight = 24.sp, color = c.textStrong, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
            FootNote("Genel bilgilendirme amaçlıdır; endişeniz varsa doktorunuza danışın.")
        }
        return
    }

    DetailPage("Keşfet", onBack, modifier, subtitle = "${baby.name} · $age ay için öneriler") {
        Row(
            Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface)
                .border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(14.dp),
        ) {
            BasicTextField(query, { query = it }, singleLine = true, cursorBrush = SolidColor(c.action),
                textStyle = TextStyle(fontSize = 16.sp, color = c.textStrong), modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner -> if (query.isEmpty()) Text("Rehberlerde ara", fontSize = 16.sp, color = c.textMuted); inner() })
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GUIDE_CATEGORIES.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { k ->
                        val sel = cat == k
                        Text(k, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (sel) c.actionContent else c.textStrong,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (sel) c.action else c.actionContainer)
                                .clickable { cat = if (sel) null else k }.padding(horizontal = 16.dp, vertical = 16.dp))
                    }
                }
            }
        }
        if (showDevLink && query.isBlank() && cat == null) {
            SectionCaps("BU HAFTA")
            ListRow("Haftalık gelişim ve oyunlar", "Yolculuk", onClick = onDevelopment)
        }
        val q = query.trim().lowercase()
        val list = GUIDES.filter { (cat == null || it.category == cat) && (q.isEmpty() || it.title.lowercase().contains(q) || it.body.any { b -> b.lowercase().contains(q) }) }
            .sortedBy { if (age in it.minAgeMonths..it.maxAgeMonths) 0 else 1 }
        SectionCaps(if (q.isNotEmpty()) "SONUÇLAR (${list.size})" else if (cat != null) cat!!.uppercase() else "YAŞINA UYGUN")
        if (list.isEmpty()) Text("Sonuç bulunamadı.", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(20.dp))
        list.forEach { g ->
            ListRow(g.title, g.category + if (age in g.minAgeMonths..g.maxAgeMonths) " · yaşına uygun" else "", onClick = { open = g })
        }
        Spacer(Modifier.height(24.dp))
    }
}
