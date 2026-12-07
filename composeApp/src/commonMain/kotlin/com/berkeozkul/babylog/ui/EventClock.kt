package com.berkeozkul.babylog.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.*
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
