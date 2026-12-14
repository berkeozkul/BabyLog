package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.berkeozkul.babylog.data.Repository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Rutinler (tasarım "Nini her yerde"): banyo kaydı, karın üstü zamanlayıcısı ve uyku rutini.
 * Her biri kendi Nini halini gösterir: Bath, Tummy, Bedtime.
 */
@Composable
internal fun RoutinesPage(repo: Repository, babyName: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var lampOff by remember { mutableStateOf(false) }
    Box(modifier.fillMaxSize()) {
        DetailPage("Rutinler", onBack, subtitle = babyName.ifBlank { null }) {
            // ---- Banyo
            var bathSaved by remember { mutableStateOf<Int?>(null) }
            RoutineCard("Banyo") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NiniMascot(if (bathSaved != null) NiniState.BATH else NiniState.IDLE, 56.dp, priority = 6)
                    Column(Modifier.weight(1f)) {
                        Text(bathSaved?.let { "Banyo kaydedildi · $it dk" } ?: "Banyo süresini seçip kaydedin", fontSize = 15.sp, color = c.textStrong)
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15).forEach { m ->
                                Chip("$m dk") { scope.launch { repo.addEvent("BATH", "$m dk"); bathSaved = m; delay(4_000); bathSaved = null } }
                            }
                        }
                    }
                }
            }
            // ---- Karın üstü
            var target by remember { mutableStateOf(3) }
            var startedAt by remember { mutableStateOf<Long?>(null) }
            var elapsed by remember { mutableStateOf(0L) }
            LaunchedEffect(startedAt) {
                while (startedAt != null) { elapsed = (nowMs() - startedAt!!) / 1000; delay(500) }
            }
            val done = startedAt != null && elapsed >= target * 60
            RoutineCard("Karın üstü") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NiniMascot(if (done) NiniState.CELEBRATE else NiniState.TUMMY, 56.dp, priority = 6,
                        progress = if (startedAt == null) 0f else (elapsed / (target * 60f)).coerceIn(0f, 1f),
                        label = if (startedAt == null) null else "${elapsed / 60}/$target dk")
                    Column(Modifier.weight(1f)) {
                        Text(if (startedAt == null) "Hedef süre" else "Karın üstü · ${elapsed / 60}:${(elapsed % 60).toString().padStart(2, '0')} / $target dk",
                            fontSize = 15.sp, color = c.textStrong)
                        if (startedAt == null) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 3, 5).forEach { m -> Chip("$m dk", selected = target == m) { target = m } }
                        }
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (startedAt == null) Chip("Başlat", primary = true) { startedAt = nowMs(); elapsed = 0 }
                            else Chip("Bitir ve kaydet", primary = true) {
                                val mins = (elapsed / 60).toInt().coerceAtLeast(1)
                                scope.launch { repo.addEvent("TUMMY", "$mins dk") }
                                startedAt = null
                            }
                        }
                    }
                }
            }
            // ---- Uyku rutini
            val steps = listOf("Banyo", "Masaj", "Pijama", "Emzirme", "Ninni")
            val checked = remember { mutableStateListOf<String>() }
            RoutineCard("Uyku rutini") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NiniMascot(NiniState.BEDTIME, 56.dp, priority = 6, progress = checked.size / steps.size.toFloat())
                    Text(steps.joinToString(" · ") { if (it in checked) "$it ✓" else it }, fontSize = 14.sp, color = c.textMuted, modifier = Modifier.weight(1f))
                }
                Column(Modifier.padding(top = 8.dp)) {
                    steps.forEach { s ->
                        val on = s in checked
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                                if (on) checked.remove(s) else checked.add(s)
                                if (checked.size == steps.size) lampOff = true
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(Modifier.size(22.dp).clip(CircleShape).background(if (on) c.action else Color.Transparent).border(1.5.dp, c.action, CircleShape),
                                contentAlignment = Alignment.Center) { if (on) Text("✓", color = c.actionContent, fontSize = 13.sp) }
                            Text(s, fontSize = 16.sp, color = c.textStrong)
                        }
                    }
                }
            }
        }
        // Son adımda lamba söner: ekran %15 kısılır; dokununca açılır.
        if (lampOff) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.15f)).clickable { lampOff = false })
    }
}

private fun nowMs() = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()

@Composable
private fun RoutineCard(title: String, content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(
        Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(16.dp)).padding(14.dp),
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, modifier = Modifier.padding(bottom = 8.dp))
        content()
    }
}

@Composable
private fun Chip(text: String, selected: Boolean = false, primary: Boolean = false, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    val bg = if (primary || selected) c.action else c.surfaceSubtle
    Box(
        Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(bg).clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (primary || selected) c.actionContent else c.textStrong) }
}
