package com.berkeozkul.babylog.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.voice.rememberSpeechInput
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Bas-konuş durumu: mikrofon ya da FAB'a uzun basılınca başlar, bırakınca biter. */
internal object PushToTalk {
    var active by mutableStateOf(false)
    var cancelArmed by mutableStateOf(false)
    var startTick by mutableIntStateOf(0)
    var endTick by mutableIntStateOf(0)
    var endCancelled = false
}

/**
 * Uzun basışta bas-konuş: basılı tutarken dinler, bırakınca kaydeder, yukarı kaydırınca iptal eder.
 * Kısa dokunuş ve sürükleme dokunulmadan diğer işleyicilere bırakılır. Bu modifier tıklama/sürükleme
 * modifier'larından SONRA gelmeli ki uzun basışı onlardan önce yakalayıp tüketebilsin.
 */
@Composable
internal fun Modifier.pushToTalk(): Modifier {
    val haptic = LocalHapticFeedback.current
    return this.pointerInput(Unit) {
        val cancelPx = 72.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val slop = viewConfiguration.touchSlop
            // Uzun basış süresi dolana kadar parmak kalkar ya da kayarsa bas-konuş değildir.
            val early = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                    if (!ch.pressed) return@withTimeoutOrNull true
                    if ((ch.position - down.position).getDistance() > slop) return@withTimeoutOrNull true
                }
                @Suppress("UNREACHABLE_CODE") true
            }
            if (early != null) return@awaitEachGesture
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            PushToTalk.cancelArmed = false
            PushToTalk.active = true
            PushToTalk.startTick++
            var cancelled = false
            while (true) {
                val ev = awaitPointerEvent()
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                ch.consume()
                val dy = ch.position.y - down.position.y
                PushToTalk.cancelArmed = dy < -cancelPx
                if (!ch.pressed) { cancelled = PushToTalk.cancelArmed; break }
            }
            haptic.performHapticFeedback(if (cancelled) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress)
            PushToTalk.active = false
            PushToTalk.endCancelled = cancelled
            PushToTalk.endTick++
        }
    }
}

/**
 * Uygulama kökünde: bas-konuş için konuşma tanıma ve ekrandaki transkript / sonuç baloncuğu.
 * Anlaşılan metin [onText] ile Bugün ekranına verilir (kayıt orada yapılır, belirsizse panel açılır).
 */
@Composable
internal fun PushToTalkHost(onText: (String) -> Unit) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    var bubble by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // metin, uyarı mı
    var bubbleTick by remember { mutableIntStateOf(0) }
    fun show(text: String, warn: Boolean) { bubble = text to warn; bubbleTick++ }
    val speech = rememberSpeechInput { said ->
        if (PushToTalk.endCancelled) return@rememberSpeechInput
        when {
            said.isNullOrBlank() -> show("Ses anlaşılamadı · mikrofon izni açık mı?", true)
            else -> {
                val p = parseVoiceRecords(said)
                if (p.records.isEmpty()) show("“$said” anlaşılamadı", true)
                else {
                    show(if (p.ambiguous) "“$said” · seçim gerekli" else p.records.joinToString(" · ") { it.title + if (it.action == null) " " + it.sub else "" }, p.ambiguous)
                    onText(said)
                }
            }
        }
    }
    LaunchedEffect(PushToTalk.startTick) { if (PushToTalk.startTick > 0) { bubble = null; speech.start() } }
    LaunchedEffect(PushToTalk.endTick) {
        if (PushToTalk.endTick > 0) { if (PushToTalk.endCancelled) { speech.cancel(); show("İptal edildi", false) } else speech.stop() }
    }
    LaunchedEffect(bubbleTick) { if (bubble != null) { delay(2500); bubble = null } }

    val listening = PushToTalk.active
    if (listening || bubble != null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val pulse by rememberInfiniteTransition(label = "ptt").animateFloat(1f, 1.15f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "s")
        Column(
            Modifier.padding(horizontal = 32.dp).fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)).background(c.textStrong).padding(20.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (listening) {
                val warn = PushToTalk.cancelArmed
                Box(
                    Modifier.size(56.dp).scale(if (warn) 1f else pulse).clip(CircleShape).background(if (warn) c.warning else cs.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(if (warn) LineIcons.Close else BtIcons.Mikrofon, null, tint = cs.onPrimary, modifier = Modifier.size(26.dp)) }
                Text(speech.partial.ifBlank { "Dinliyorum…" }, fontSize = 18.sp, lineHeight = 25.sp, color = c.background, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp))
                Text(if (warn) "Bırakınca iptal edilir" else "Bırakınca kaydedilir · iptal için yukarı kaydırın", fontSize = 13.sp,
                    color = if (warn) c.warning else c.background.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            } else bubble?.let { (t, warn) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(if (warn) LineIcons.Info else LineIcons.Check, null, tint = if (warn) c.warning else cs.primaryContainer, modifier = Modifier.size(20.dp))
                    Text(t, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.background)
                }
            }
        }
    }
}
