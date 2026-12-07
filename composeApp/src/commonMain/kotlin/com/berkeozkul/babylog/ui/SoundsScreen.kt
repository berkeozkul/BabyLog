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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.sound.NoisePlayer
import com.berkeozkul.babylog.sound.NoiseType
import com.berkeozkul.babylog.sound.NowPlaying
import kotlinx.coroutines.delay

private data class SoundDef(val type: NoiseType, val icon: String, val name: String)

private val SOUNDS = listOf(
    SoundDef(NoiseType.WHITE, BebekIcons.Wave, "Beyaz gürültü"),
    SoundDef(NoiseType.FAN, "M12 12m-2 0a2 2 0 1 0 4 0a2 2 0 1 0 -4 0M12 10C11 6 7 5 6 8s4 4 6 4M14 12c4 -1 5 3 2 4s-4 -4 -4 -4M10 12c-4 1 -5 -3 -2 -4", "Vantilatör"),
    SoundDef(NoiseType.RAIN, "M8 15v3M12 15v5M16 15v3M7 12a4 4 0 0 1 1-7.9A5 5 0 0 1 17.6 6 3.5 3.5 0 0 1 17 13H7", "Yağmur"),
    SoundDef(NoiseType.HEARTBEAT, BebekIcons.Heart, "Kalp atışı"),
    SoundDef(NoiseType.LULLABY, "M4 12h1M7 9v6M10 6v12M13 9v6M16 7v10M19 11v2", "Ninni (enstrümantal)"),
    SoundDef(NoiseType.OCEAN, BebekIcons.Wave, "Okyanus"),
)

private fun soundName(t: NoiseType) = SOUNDS.firstOrNull { it.type == t }?.name ?: t.label

private fun remaining(): String? {
    if (NowPlaying.endsAt <= 0L) return null
    val left = ((NowPlaying.endsAt - kotlinx.datetime.Clock.System.now().toEpochMilliseconds()) / 60_000L).coerceAtLeast(0) + 1
    return "$left dk kaldı"
}

/** Keeps the "remaining" text and expiry fresh while something plays. */
@Composable
private fun rememberTicker(): Long {
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(NowPlaying.sound, NowPlaying.paused) {
        while (NowPlaying.sound != null) { NowPlaying.expireIfDone(); tick++; delay(15_000) }
    }
    return tick
}

@Composable
fun SoundsScreen(player: NoisePlayer, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val c = LocalBebekColors.current
    NowPlaying.player = player
    rememberTicker()
    val playing = NowPlaying.sound
    val timer = NowPlaying.timerMinutes

    DetailPage("Uyku sesleri", onBack, modifier) {
        playing?.let { s ->
            Column(
                Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(16.dp),
            ) {
                Text(if (NowPlaying.paused) "DURAKLATILDI" else "ÇALIYOR", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, color = c.textMuted)
                Text(soundName(s), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 4.dp))
                Text(remaining() ?: "Sürekli çalar", fontSize = 13.sp, color = c.textMuted)
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(c.action).clickable {
                            if (NowPlaying.paused) NowPlaying.start(s) else NowPlaying.pause()
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        BebekIcon(if (NowPlaying.paused) "M7 4l13 8 -13 8z" else BebekIcons.Pause, if (NowPlaying.paused) "Sürdür" else "Duraklat", size = 20.dp, tint = c.actionContent)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("Durdur", fontSize = 15.sp, color = c.action, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { NowPlaying.stop() }.padding(10.dp))
                }
            }
        } ?: Spacer(Modifier.height(20.dp))

        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SOUNDS.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { s ->
                        val sel = playing == s.type
                        Column(
                            Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(10.dp))
                                .background(if (sel) c.actionContainer else c.surface)
                                .border(if (sel) 1.5.dp else 1.dp, if (sel) c.action else c.border, RoundedCornerShape(10.dp))
                                .clickable { if (sel && !NowPlaying.paused) NowPlaying.stop() else NowPlaying.start(s.type) },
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
            ChoiceRow(opts.map { it.second }, (opts.firstOrNull { it.first == timer } ?: opts[1]).second, height = 44) { label ->
                val m = opts.first { it.second == label }.first
                NowPlaying.timerMinutes = m
                playing?.takeIf { !NowPlaying.paused }?.let { NowPlaying.start(it, m) }
            }
        }
        FootNote("Çalan sesi Bugün ekranından da durdurabilirsiniz. Cihazı bebeğin yatağından uzağa koyun ve sesi düşük tutun.")
    }
}

/** Compact "now playing" strip shown on Today while a sleep sound is on. */
@Composable
fun NowPlayingBar(modifier: Modifier = Modifier, onOpen: () -> Unit = {}) {
    val c = LocalBebekColors.current
    rememberTicker()
    val s = NowPlaying.sound ?: return
    Row(
        modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(12.dp)).clickable(onClick = onOpen).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BebekIcon(SOUNDS.firstOrNull { it.type == s }?.icon ?: BebekIcons.Wave, null, size = 20.dp, tint = c.textStrong)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(soundName(s), fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.textStrong)
            Text(if (NowPlaying.paused) "Duraklatıldı" else remaining() ?: "Çalıyor", fontSize = 12.sp, color = c.textMuted)
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).clickable { if (NowPlaying.paused) NowPlaying.start(s) else NowPlaying.pause() },
            contentAlignment = Alignment.Center,
        ) { BebekIcon(if (NowPlaying.paused) "M7 4l13 8 -13 8z" else BebekIcons.Pause, if (NowPlaying.paused) "Sürdür" else "Duraklat", size = 20.dp, tint = c.textStrong) }
        Text("Durdur", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.action,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { NowPlaying.stop() }.padding(horizontal = 10.dp, vertical = 12.dp))
    }
}
