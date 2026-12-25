package com.berkeozkul.babylog.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.model.CareItem
import com.berkeozkul.babylog.model.careDoseKey
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

private val DAYS = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

/**
 * Günlük ilaç ve takviye listesi: üstte son 7 gün, altta seçili günün dozları. Unutulan gün seçilip
 * işaretlenebilir. [history] açıkken oklarla daha eski haftalara gidilir; [onEdit] sıklık/silme sayfasını açar.
 */
@Composable
internal fun DailyCareList(repo: Repository, items: List<CareItem>, history: Boolean = false, onEdit: ((CareItem) -> Unit)? = null) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    var ago by remember { mutableIntStateOf(0) }    // seçili gün: kaç gün önce
    var week by remember { mutableIntStateOf(0) }
    val oldest = today.minus(DatePeriod(days = week * 7 + 6))
    val rows by remember(repo, oldest) { repo.careSince(oldest.toString()) }.collectAsState(initial = emptyList())
    val done = rows.map { it.itemKey to it.date }.toSet()
    fun given(item: CareItem, d: LocalDate) = (1..CustomCare.timesOf(item.key)).count { (careDoseKey(item.key, it) to d.toString()) in done }
    val total = items.sumOf { CustomCare.timesOf(it.key) }
    val day = today.minus(DatePeriod(days = ago))
    fun label(d: LocalDate) = when (d) { today -> "Bugün"; today.minus(DatePeriod(days = 1)) -> "Dün"; else -> trShortDate(d) }

    if (items.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (history) Arrow(true, true, "Önceki hafta") { week++; ago = week * 7 }
        (6 downTo 0).forEach { i ->
            val a = week * 7 + i
            val d = today.minus(DatePeriod(days = a))
            val n = items.sumOf { given(it, d) }
            val sel = a == ago
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (sel) c.actionContainer else Color.Transparent)
                    .border(1.dp, if (sel) c.action else Color.Transparent, RoundedCornerShape(10.dp))
                    .clickable { ago = a }.padding(vertical = 6.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "${label(d)}, $total dozdan $n tanesi verildi" },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(DAYS[d.dayOfWeek.ordinal], fontSize = 11.sp, maxLines = 1, color = c.textMuted)
                Text("${d.dayOfMonth}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                // Dolu: hepsi verildi · içi boş: bir kısmı · soluk: hiç işaret yok
                Box(Modifier.size(9.dp).clip(CircleShape).background(when { n >= total -> c.action; n > 0 -> Color.Transparent; else -> c.border })
                    .border(2.dp, if (n > 0) c.action else c.border, CircleShape))
            }
        }
        if (history) Arrow(false, week > 0, "Sonraki hafta") { week--; ago = week * 7 }
    }
    Text(if (ago == 0) "Bugün" else "${label(day)} için işaretliyorsun", fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        color = if (ago == 0) c.textMuted else c.action, modifier = Modifier.padding(top = 10.dp))

    items.forEach { item ->
        val times = CustomCare.timesOf(item.key)
        val n = given(item, day)
        fun toggle(dose: Int) {
            val k = careDoseKey(item.key, dose)
            scope.launch { repo.setCare(k, day.toString(), (k to day.toString()) !in done) }
        }
        Column(
            Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(if (n >= times) c.actionContainer else c.surfaceSubtle)
                .then(if (times == 1) Modifier.clickable { toggle(1) } else Modifier)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (n >= times) LineIcons.Check else LineIcons.Pill, null, tint = c.action, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.name, fontSize = 15.sp, color = c.textStrong)
                    if (times > 1 || onEdit != null) Text("Günde $times defa", fontSize = 13.sp, color = c.textMuted)
                }
                Text(
                    when { times > 1 -> "$n/$times verildi"; n == 0 -> "Ver · işaretle"; ago == 0 -> "Bugün verildi"; else -> "Verildi" },
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (n >= times) c.action else c.textMuted,
                )
                if (onEdit != null) Text("Düzenle", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                    modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(8.dp)).clickable { onEdit(item) }.padding(8.dp))
            }
            if (times > 1) Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..times).forEach { dose ->
                    val on = (careDoseKey(item.key, dose) to day.toString()) in done
                    Row(
                        Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(if (on) c.action else c.surface)
                            .border(1.dp, if (on) c.action else c.border, RoundedCornerShape(10.dp)).clickable { toggle(dose) }
                            .semantics(mergeDescendants = true) { contentDescription = "$dose. doz, ${if (on) "verildi" else "verilmedi"}" },
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) { Text("$dose. doz", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, color = if (on) c.actionContent else c.textStrong) }
                }
            }
        }
    }
    // Unutulan günü tek dokunuşla doldur (bugün için gösterilmez: henüz verilmemiş dozlar olabilir).
    if (ago > 0 && items.sumOf { given(it, day) } < total) Text(
        "${label(day)}: hepsi verildi", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
        modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).clickable {
            scope.launch {
                items.forEach { item -> (1..CustomCare.timesOf(item.key)).forEach { repo.setCare(careDoseKey(item.key, it), day.toString(), true) } }
            }
        }.padding(vertical = 10.dp, horizontal = 4.dp),
    )
}

@Composable
private fun Arrow(left: Boolean, enabled: Boolean, desc: String, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(Modifier.width(30.dp).height(48.dp).clip(RoundedCornerShape(10.dp)).clickable(enabled = enabled, onClick = onClick)
        .semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        Icon(if (left) LineIcons.ChevronLeft else LineIcons.ChevronRight, null, tint = if (enabled) c.textStrong else c.border, modifier = Modifier.size(20.dp))
    }
}

/** "Günde kaç defa?" seçimi. */
@Composable
internal fun CareTimesPicker(times: Int, onPick: (Int) -> Unit) {
    FieldLabel("Günde kaç defa?")
    ChoiceRow(listOf("1 defa", "2 defa", "3 defa", "4 defa"), "$times defa") { onPick(it.substringBefore(' ').toInt()) }
}

/** Var olan ilaç/takviyenin sıklığını değiştirir ya da listeden kaldırır. */
@Composable
internal fun EditCareSheet(repo: Repository, item: CareItem, onDismiss: () -> Unit) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var times by remember(item.key) { mutableIntStateOf(CustomCare.timesOf(item.key)) }
    var confirm by remember { mutableStateOf(false) }
    DesignSheet(item.name, onDismiss) {
        CareTimesPicker(times) { times = it }
        PrimaryAction("Kaydet") { scope.launch { CustomCare.setTimes(repo, item.key, times); onDismiss() } }
        Text(
            if (confirm) "Emin misin? Listeden kalkar, geçmiş işaretler silinmez. Silmek için tekrar dokun" else "Listeden sil",
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.warning,
            modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .clickable { if (confirm) scope.launch { CustomCare.remove(repo, item.key); onDismiss() } else confirm = true }.padding(vertical = 12.dp),
        )
    }
}
