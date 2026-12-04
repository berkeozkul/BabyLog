package com.bebektakip.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bebektakip.app.sound.NoisePlayer
import com.bebektakip.app.sound.NoiseType

private data class SoundDef(
    val type: NoiseType,
    val icon: ImageVector,
    val name: String,
    val desc: String,
    val bg: Color,
    val fg: Color,
)

private val SOUNDS = listOf(
    SoundDef(
        NoiseType.WHITE, Icons.Filled.Air, "Beyaz Gürültü",
        "Klasik, sabit uğultu — anne karnını andırır",
        BebekColors.SleepBg, BebekColors.SleepFg
    ),
    SoundDef(
        NoiseType.VACUUM, Icons.Filled.CleaningServices, "Süpürge Sesi",
        "Derin motor uğultusu — birçok bebeğin favorisi",
        BebekColors.FeedBg, BebekColors.FeedFg
    ),
    SoundDef(
        NoiseType.PINK, Icons.Filled.Waves, "Pembe Gürültü",
        "Daha yumuşak, dalga sesine yakın",
        BebekColors.DiaperBg, BebekColors.DiaperFg
    ),
    SoundDef(
        NoiseType.VACUUM, Icons.Filled.Air, "Vantilatör",
        "Dengeli ve sürekli hava sesi",
        BebekColors.SleepBg, BebekColors.SleepFg
    ),
    SoundDef(
        NoiseType.PINK, Icons.Filled.Waves, "Yağmur",
        "Yumuşak ve düzenli yağmur hissi",
        BebekColors.FeedBg, BebekColors.FeedFg
    ),
    SoundDef(
        NoiseType.WHITE, Icons.Filled.Waves, "Okyanus",
        "Kesintisiz, sakin dalga uğultusu",
        BebekColors.DiaperBg, BebekColors.DiaperFg
    ),
)

@Composable
fun SoundsScreen(player: NoisePlayer, modifier: Modifier = Modifier) {
    var playing by remember { mutableStateOf<SoundDef?>(null) }
    var timerMinutes by remember { mutableStateOf(0) }

    DisposableEffect(Unit) {
        onDispose { }
    }

    Column(modifier.fillMaxSize()) {
        // Degrade başlık
        Box(
            Modifier
                .fillMaxWidth()
                .background(HeaderGradient)
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
                Text(
                    "Uyku Sesleri",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Ekran kapalıyken de çalar. Kısık sesle, bebekten uzakta kullan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            playing?.let { active ->
                Text("ÇALIYOR", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(active.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            // Zamanlayıcı seçimi
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Kapanma:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(0 to "Süresiz", 15 to "15 dk", 30 to "30 dk", 60 to "60 dk").forEach { (min, label) ->
                    val selected = timerMinutes == min
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable {
                                timerMinutes = min
                                // Çalarken değiştirilirse yeni süreyle yeniden başlat
                                playing?.let { player.play(it.type, min) }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            SOUNDS.forEach { sound ->
                val isPlaying = playing == sound
                val cardBg =
                    if (isPlaying) Brush.linearGradient(listOf(sound.bg, sound.bg.copy(alpha = 0.55f)))
                    else Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface)
                    )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .clickable {
                            if (isPlaying) {
                                player.stop()
                                playing = null
                            } else {
                                player.play(sound.type, timerMinutes)
                                playing = sound
                            }
                        }
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(52.dp).clip(CircleShape).background(sound.bg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                sound.icon,
                                contentDescription = null,
                                tint = sound.fg,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.size(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                sound.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isPlaying) sound.fg else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                if (isPlaying) {
                                    if (timerMinutes > 0) "Çalıyor · $timerMinutes dk sonra durur"
                                    else "Çalıyor · dokununca durur"
                                } else sound.desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isPlaying) sound.fg.copy(alpha = 0.8f)
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(sound.fg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Durdur" else "Çal",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
            Text(
                "Güvenli kullanım: Ses düzeyini düşük tutun ve telefonu beşikten en az 2 metre uzakta konumlandırın.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
