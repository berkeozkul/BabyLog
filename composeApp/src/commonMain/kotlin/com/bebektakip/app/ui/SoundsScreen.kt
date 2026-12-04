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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bebektakip.app.sound.NoisePlayer
import com.bebektakip.app.sound.NoiseType

private data class SoundDef(val type: NoiseType, val icon: String, val name: String)

private val SOUNDS = listOf(
    SoundDef(NoiseType.WHITE, BebekIcons.Wave, "Beyaz gürültü"),
    SoundDef(NoiseType.VACUUM, "M12 12m-2 0a2 2 0 1 0 4 0a2 2 0 1 0 -4 0M12 10C11 6 7 5 6 8s4 4 6 4M14 12c4 -1 5 3 2 4s-4 -4 -4 -4M10 12c-4 1 -5 -3 -2 -4", "Vantilatör"),
    SoundDef(NoiseType.PINK, BebekIcons.Nurse, "Yağmur"),
    SoundDef(NoiseType.PINK, BebekIcons.Heart, "Kalp atışı"),
    SoundDef(NoiseType.WHITE, "M4 12h1M7 9v6M10 6v12M13 9v6M16 7v10M19 11v2", "Ninni (enstrümantal)"),
    SoundDef(NoiseType.VACUUM, BebekIcons.Wave, "Okyanus"),
)

@Composable
fun SoundsScreen(player: NoisePlayer, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val c = LocalBebekColors.current
    var playing by remember { mutableStateOf<SoundDef?>(null) }
    var paused by remember { mutableStateOf(false) }
    var timer by remember { mutableStateOf(30) }

    fun start(s: SoundDef) { player.play(s.type, timer); playing = s; paused = false }

    DetailPage("Uyku sesleri", onBack, modifier) {
        playing?.let { s ->
            Column(
                Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(16.dp),
            ) {
                Text(if (paused) "DURAKLATILDI" else "ÇALIYOR", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, color = c.textMuted)
                Text(s.name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 4.dp))
                Text(if (timer == 0) "Sürekli çalar" else "$timer dk zamanlayıcı", fontSize = 13.sp, color = c.textMuted)
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(c.action).clickable {
                            if (paused) start(s) else { player.stop(); paused = true }
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        BebekIcon(if (paused) "M7 4l13 8 -13 8z" else BebekIcons.Pause, if (paused) "Sürdür" else "Duraklat", size = 20.dp, tint = c.actionContent)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("Kapat", fontSize = 15.sp, color = c.action, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { player.stop(); playing = null })
                }
            }
        } ?: Spacer(Modifier.height(20.dp))

        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SOUNDS.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { s ->
                        val sel = playing == s
                        Column(
                            Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(10.dp))
                                .background(if (sel) c.actionContainer else c.surface)
                                .border(if (sel) 1.5.dp else 1.dp, if (sel) c.action else c.border, RoundedCornerShape(10.dp))
                                .clickable { start(s) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            BebekIcon(s.icon, null, size = 20.dp, tint = c.textStrong)
                            Text(s.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.textStrong, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(horizontal = 20.dp)) { FieldLabel("Zamanlayıcı", top = 20) }
        Row(Modifier.padding(horizontal = 20.dp)) {
            val opts = listOf(15 to "15 dk", 30 to "30 dk", 60 to "1 sa", 0 to "Sürekli")
            ChoiceRow(opts.map { it.second }, opts.first { it.first == timer }.second, height = 44) { label ->
                timer = opts.first { it.second == label }.first
                playing?.takeIf { !paused }?.let { start(it) }
            }
        }
        FootNote("Cihazı bebeğin yatağından uzağa koyun ve sesi düşük tutun.")
    }
}
