package com.berkeozkul.babylog.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant

private val TR_MONTHS_SHORT = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
private fun shortDate(d: LocalDate) = "${d.dayOfMonth} ${TR_MONTHS_SHORT[d.monthNumber - 1]}"
private fun dateOf(at: String) = runCatching { LocalDate.parse(at.take(10)) }.getOrNull()

/** Doğum sonrası iyileşme notları: kısa not ekle, geçmiş notları gör/sil. */
@Composable
internal fun RecoveryNotesSheet(repo: Repository, onDismiss: () -> Unit) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val notes by repo.eventsOfType("RECOVERY", 30).collectAsState(initial = emptyList())
    var text by remember { mutableStateOf("") }
    var mood by remember { mutableStateOf<String?>(null) }
    DesignSheet("İyileşme notları", onDismiss, subtitle = "Doğum sonrası kendinizi nasıl hissediyorsunuz?") {
        FieldLabel("Bugün")
        ChoiceRow(listOf("İyi", "Orta", "Zor"), mood) { mood = if (mood == it) null else it }
        FieldLabel("Not")
        DesignInput(text, { text = it }, "örn. dikiş ağrısı azaldı, kanama az")
        PrimaryAction("Kaydet", enabled = text.isNotBlank() || mood != null, modifier = Modifier.padding(top = 16.dp)) {
            val detail = listOfNotNull(mood, text.trim().ifBlank { null }).joinToString(" · ")
            scope.launch { repo.addEvent("RECOVERY", detail); text = ""; mood = null }
        }
        if (notes.isNotEmpty()) {
            FieldLabel("Önceki notlar", top = 24)
            notes.forEach { e ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(e.detail ?: "", fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong)
                        Text(dateOf(e.at)?.let { "${shortDate(it)} · ${e.at.drop(11).take(5)}" } ?: "", fontSize = 13.sp, color = c.textMuted)
                    }
                    Text("Sil", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.clickable { scope.launch { repo.deleteEvent(e.id) } }.padding(start = 12.dp, top = 2.dp))
                }
            }
        }
    }
}

/** Adet döngüsü: başlangıç/bitiş kaydı (geçmiş tarih seçilebilir), ortalama döngü ve tahmini sonraki. */
@Composable
internal fun PeriodSheet(repo: Repository, notifier: com.berkeozkul.babylog.notify.Notifier? = null, onDismiss: () -> Unit) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val all by repo.eventsOfType("PERIOD", 40).collectAsState(initial = emptyList())
    var kind by remember { mutableStateOf<String?>("Başladı") }
    var date by remember { mutableStateOf(Repository.today()) }
    var pick by remember { mutableStateOf(false) }
    val starts = all.filter { it.detail?.contains("başla", true) != false }.mapNotNull { dateOf(it.at) }.distinct().sortedDescending()
    val gaps = starts.zipWithNext { a, b -> b.daysUntil(a) }.filter { it in 15..60 }
    val avg = if (gaps.isNotEmpty()) gaps.sum() / gaps.size else null
    var remind by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { remind = repo.getSetting("period_remind") == "1" }
    // Tahmini başlangıçtan 2 gün önce 09:00'da hatırlat.
    androidx.compose.runtime.LaunchedEffect(remind, starts.firstOrNull(), avg) {
        val n = notifier ?: return@LaunchedEffect
        val last = starts.firstOrNull()
        if (!remind || last == null) { n.cancel("period_next"); return@LaunchedEffect }
        val at = last.plus((avg ?: 28) - 2, DateTimeUnit.DAY)
        val ms = LocalDateTime(at, kotlinx.datetime.LocalTime(9, 0)).toInstant(kotlinx.datetime.TimeZone.currentSystemDefault()).toEpochMilliseconds()
        if (ms > kotlinx.datetime.Clock.System.now().toEpochMilliseconds())
            n.schedule("period_next", "Adet döngüsü", "Tahmini başlangıç 2 gün sonra (${shortDate(at.plus(2, DateTimeUnit.DAY))})", ms)
    }
    DesignSheet("Adet döngüsü", onDismiss) {
        if (notifier != null && starts.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("2 gün önce hatırlat", fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
            DesignSwitch(remind) { remind = it; scope.launch { repo.setSetting("period_remind", if (it) "1" else "0") } }
        }
        if (starts.isNotEmpty()) {
            val next = starts.first().plus(avg ?: 28, DateTimeUnit.DAY)
            NoteBox(
                "Son başlangıç: ${shortDate(starts.first())}" +
                    (avg?.let { " · Ortalama döngü $it gün" } ?: "") +
                    " · Tahmini sonraki: ${shortDate(next)}" +
                    if (avg == null) " (28 gün varsayıldı)" else "",
            )
        }
        FieldLabel("Ne kaydedelim?")
        ChoiceRow(listOf("Başladı", "Bitti"), kind) { kind = it }
        FieldLabel("Tarih")
        TimeField(if (date == Repository.today()) "Bugün · ${shortDate(date)}" else shortDate(date)) { pick = true }
        PrimaryAction("Kaydet", modifier = Modifier.padding(top = 16.dp)) {
            val n = Repository.now()
            if (date != n.date) EventClock.set(LocalDateTime(date, n.time))
            scope.launch { repo.addEvent("PERIOD", if (kind == "Bitti") "Regl bitti" else "Regl başladı"); onDismiss() }
        }
        if (all.isNotEmpty()) {
            FieldLabel("Geçmiş", top = 24)
            all.take(12).forEach { e ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(e.detail ?: "Regl", fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                    Text(dateOf(e.at)?.let(::shortDate) ?: "", fontSize = 14.sp, color = c.textMuted)
                    Text("Sil", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.textMuted, modifier = Modifier.clickable { scope.launch { repo.deleteEvent(e.id) } }.padding(start = 16.dp))
                }
            }
        }
    }
    if (pick) PastDatePicker(date, { pick = false }) { date = it }
}
