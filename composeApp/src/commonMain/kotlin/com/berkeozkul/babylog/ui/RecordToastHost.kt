package com.berkeozkul.babylog.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.RecordBus
import com.berkeozkul.babylog.data.Repository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * "Kayıt tamam · Nini onaylar": uygulamanın neresinden kayıt eklenirse eklensin alttan 24 dp Nini'li onay
 * ve "Geri al". Nini türüne göre poz alır (bez: mandal + günün kaçıncı bezi, ateş: sakin / geri çekilir…).
 */
@Composable
fun RecordToastHost(repo: Repository) {
    data class Toast(val rec: RecordBus.Rec, val title: String, val rest: String, val nini: NiniState)
    var toast by remember { mutableStateOf<Toast?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        RecordBus.records.collect { r ->
            // Uyku başlangıcı ve süren emzirme kendi canlı kartlarıyla görünür.
            if (r.type == "SLEEP" && r.detail == null) return@collect
            val d = r.detail.orEmpty()
            var rest = d.takeIf { it.isNotBlank() }?.let { " · ${it.take(40)}" } ?: ""
            when (r.type) {
                "GROWTH" -> { toast = Toast(r, "Ölçüm kaydedildi", rest, NiniState.MEASURE); return@collect }
                "FIRST" -> { toast = Toast(r, "İlk an kaydedildi!", rest, if ("adım" in d.lowercase()) NiniState.WALK else NiniState.CELEBRATE); return@collect }
                "VACCINE_DONE" -> {
                    val name = (com.berkeozkul.babylog.model.VACCINE_SCHEDULE + com.berkeozkul.babylog.model.OPTIONAL_VACCINES + com.berkeozkul.babylog.model.NEWBORN_CARE)
                        .firstOrNull { it.key == r.key }?.name ?: "Aşı"
                    toast = Toast(r, "Cesur bebek!", " · $name tamam", NiniState.BRAVE); return@collect
                }
            }
            val nini = when (r.type) {
                "DIAPER", "PEE", "POOP" -> {
                    val today = Repository.today().toString()
                    val n = repo.eventsOfType(r.type, 60).first().count { it.at.startsWith(today) }
                    rest += " · bugün $n. bez"; NiniState.DIAPER
                }
                "TEMP" -> {
                    val v = Regex("""\d+[.,]\d""").find(d)?.value?.replace(',', '.')?.toDoubleOrNull()
                    if (v != null && v >= 38.0) NiniState.RETREAT else NiniState.CALM
                }
                "FOOD" -> NiniState.SPOON
                "VACCINE" -> NiniState.BRAVE
                "BATH" -> NiniState.BATH
                "TUMMY" -> NiniState.TUMMY
                "SYMPTOM" -> if ("diş" in d.lowercase()) NiniState.TEETHING else NiniState.ROCK
                else -> NiniState.NOD
            }
            toast = Toast(r, "${eventStyle(r.type).label} kaydedildi", rest, nini)
        }
    }
    LaunchedEffect(toast) { val t = toast ?: return@LaunchedEffect; delay(6_000); if (toast == t) toast = null }

    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars).padding(start = 16.dp, end = 16.dp, bottom = 92.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(toast != null, enter = slideInVertically { it / 2 } + fadeIn(), exit = slideOutVertically { it / 2 } + fadeOut()) {
            val t = toast ?: return@AnimatedVisibility
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(DayInk)) {
                Row(Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    NiniMascot(t.nini, 24.dp, priority = 7, fallback = { androidx.compose.material3.Icon(LineIcons.Check, null, tint = DaySurface) })
                    Spacer(Modifier.width(10.dp))
                    Text(
                        buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(t.title) }; append(t.rest) },
                        color = DaySurface, fontSize = 15.sp, lineHeight = 19.sp, maxLines = 2, modifier = Modifier.weight(1f),
                    )
                    Text(
                        "Geri al", color = Color(0xFF9FD3C9), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { toast = null; scope.launch {
                            when (t.rec.type) {
                                "GROWTH" -> repo.deleteGrowth(t.rec.id)
                                "FIRST" -> repo.deleteMilestone(t.rec.id)
                                "VACCINE_DONE" -> t.rec.key?.let { repo.setVaccineDone(it, false) }
                                else -> repo.deleteEvent(t.rec.id)
                            }
                        } }.padding(horizontal = 14.dp, vertical = 14.dp),
                    )
                }
                com.berkeozkul.babylog.ui.motion.CountdownBar(t, Color(0xFF9FD3C9), durationMs = 6_000L)
            }
        }
    }
}
