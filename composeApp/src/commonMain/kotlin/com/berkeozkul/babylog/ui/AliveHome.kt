package com.berkeozkul.babylog.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.ui.motion.Alive2
import com.berkeozkul.babylog.ui.motion.LocalReduceMotion
import com.berkeozkul.babylog.ui.motion.Motion
import kotlinx.coroutines.delay
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.minus

private const val GREET_KEY = "sync_greet_day"   // sync_: yalnızca bu telefon

internal fun greetingFor(hour: Int) = when (hour) {
    in 5..11 -> "Günaydın"
    in 12..17 -> "İyi günler"
    in 18..21 -> "İyi akşamlar"
    else -> "İyi geceler"
}

/** Günün ilk açılışında 1,2 sn selam; dokununca atlanır. */
@Composable
internal fun GreetingOverlay(repo: Repository, babyName: String) {
    var show by remember { mutableStateOf(false) }
    var bubble by remember { mutableStateOf<String?>(null) }
    val today = Repository.today().toString()
    LaunchedEffect(Unit) {
        if (repo.getSetting(GREET_KEY) != today) {
            repo.setSetting(GREET_KEY, today)
            val night = nightSleepMinutes(repo)
            show = true
            delay(300)
            bubble = if (night >= 60 && babyName.isNotBlank()) "${greetingFor(Repository.now().hour)}! $babyName gece ${formatMinutes(night)} uyudu." else null
            delay(3_000)
            show = false
        }
    }
    val reduce = LocalReduceMotion.current
    val c = LocalBebekColors.current
    AnimatedVisibility(show, enter = fadeIn(tween(if (reduce) Motion.REDUCED else Motion.Medium)), exit = fadeOut(tween(if (reduce) Motion.REDUCED else Motion.Medium))) {
        Box(
            Modifier.fillMaxSize().background(c.background)
                .clickable(remember { MutableInteractionSource() }, indication = null) { show = false },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                NiniMascot(NiniState.WAVE, 72.dp, priority = 9)
                bubble?.let { Text(it, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).background(c.surface).padding(horizontal = 12.dp, vertical = 6.dp)) }
                Text(greetingFor(Repository.now().hour), fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
                if (babyName.isNotBlank()) Text("$babyName ile yeni bir gün", fontSize = 16.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

/**
 * Son 7 günün kayıt serisi: kayıt olan günler 60 ms arayla dolar.
 * Rozet ya da puan yok; seri bozulduğunda uyarı da yok — yalnızca bilgi.
 */
@Composable
internal fun StreakCard(repo: Repository, refresh: Any?, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val today = Repository.today()
    val days = (6 downTo 0).map { today.minus(DatePeriod(days = it)) }
    val logged by produceState<Set<String>?>(null, refresh) {
        value = repo.eventsSince(days.first().toString()).map { it.at.take(10) }.toSet()
    }
    val set = logged ?: return
    val reduce = LocalReduceMotion.current
    val names = listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz")
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(14.dp),
    ) {
        Text("Son 7 gün · ${days.count { it.toString() in set }} gün kayıt", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted)
        Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEachIndexed { i, d ->
                val on = d.toString() in set
                val a = remember(d) { Animatable(if (reduce || !on) 1f else 0f) }
                LaunchedEffect(on) { if (on && a.value < 1f) { delay(i * Alive2.STREAK_STAGGER_MS.toLong()); a.animateTo(1f, tween(Motion.Short, easing = Motion.Emphasized)) } }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
                        if (on) Box(Modifier.size(26.dp).graphicsLayer { scaleX = a.value; scaleY = a.value }.clip(CircleShape).background(c.action))
                    }
                    Text(names[d.dayOfWeek.ordinal], fontSize = 11.sp, color = if (d == today) c.textStrong else c.textMuted,
                        fontWeight = if (d == today) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}


/** Dün 18:00'den bu yana başlayan ve 19:00–06:00 arasında başlamış uykuların toplamı (dk). */
internal suspend fun nightSleepMinutes(repo: Repository): Int {
    val since = Repository.today().minus(kotlinx.datetime.DatePeriod(days = 1)).toString() + "T18:00"
    return repo.eventsSince(since).filter { it.type == "SLEEP" && it.detail != null }.filter {
        val h = runCatching { kotlinx.datetime.LocalDateTime.parse(it.at).hour }.getOrDefault(12); h >= 19 || h < 6
    }.sumOf { e ->
        val d = e.detail.orEmpty()
        (Regex("(\\d+)\\s*sa").find(d)?.groupValues?.get(1)?.toIntOrNull() ?: 0) * 60 + (Regex("(\\d+)\\s*dk").find(d)?.groupValues?.get(1)?.toIntOrNull() ?: 0)
    }
}
