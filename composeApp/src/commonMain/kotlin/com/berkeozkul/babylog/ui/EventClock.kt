package com.berkeozkul.babylog.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.berkeozkul.babylog.data.Repository
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus

/**
 * Kayıt sayfalarında "Değiştir" ile seçilen saat. Bir sonraki addEvent bunu kullanır
 * (seçimden sonra 15 dk içinde), yoksa şimdiki saat yazılır.
 */
object EventClock {
    var pending by mutableStateOf<LocalDateTime?>(null)
    private var setAtMs = 0L

    fun set(t: LocalDateTime?) { pending = t; setAtMs = kotlinx.datetime.Clock.System.now().toEpochMilliseconds() }

    fun consume(): LocalDateTime? {
        val t = pending
        pending = null
        val fresh = kotlinx.datetime.Clock.System.now().toEpochMilliseconds() - setAtMs < 15 * 60_000
        return if (fresh) t else null
    }
}

/** "Şimdi · 14:05" alanı; Değiştir'e basınca saat seçilir (ileri bir saat seçilirse dün sayılır). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NowTimeField() {
    LaunchedEffect(Unit) { EventClock.set(null) }
    val now = Repository.now()
    val picked = EventClock.pending
    var open by remember { mutableStateOf(false) }
    val text = when {
        picked == null -> "Şimdi · ${sheetTime(now)}"
        picked.date == now.date -> "Bugün · ${sheetTime(picked)}"
        else -> "Dün · ${sheetTime(picked)}"
    }
    TimeField(text) { open = true }
    if (open) {
        val base = picked ?: now
        val st = rememberTimePickerState(base.hour, base.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    val n = Repository.now()
                    var t = LocalDateTime(n.date, LocalTime(st.hour, st.minute))
                    if (t > n) t = LocalDateTime(n.date.minus(1, DateTimeUnit.DAY), LocalTime(st.hour, st.minute))
                    EventClock.set(t)
                    open = false
                }) { Text("Tamam") }
            },
            dismissButton = { TextButton(onClick = { EventClock.set(null); open = false }) { Text("Şimdi") } },
            text = { TimePicker(st) },
        )
    }
}

/** "Şimdi" / "Saat seç" çipleri; seçilen saat EventClock'a yazılır. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun TimeChips() {
    LaunchedEffect(Unit) { EventClock.set(null) }
    val now = Repository.now()
    val picked = EventClock.pending
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.FlowRow(
        androidx.compose.ui.Modifier.padding(top = 6.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        SheetChip("Şimdi", picked == null) { EventClock.set(null) }
        SheetChip(picked?.let { (if (it.date == now.date) "Bugün " else "Dün ") + sheetTime(it) } ?: "Saat seç", picked != null) { open = true }
    }
    if (open) {
        val base = picked ?: now
        val st = rememberTimePickerState(base.hour, base.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    val n = Repository.now()
                    var t = LocalDateTime(n.date, LocalTime(st.hour, st.minute))
                    if (t > n) t = LocalDateTime(n.date.minus(1, DateTimeUnit.DAY), LocalTime(st.hour, st.minute))
                    EventClock.set(t); open = false
                }) { Text("Tamam") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Vazgeç") } },
            text = { TimePicker(st) },
        )
    }
}
