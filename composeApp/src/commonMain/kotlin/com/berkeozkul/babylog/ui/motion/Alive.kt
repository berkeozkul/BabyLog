package com.berkeozkul.babylog.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Uygulamaya can katan detayların ortak süreleri. */
object Alive {
    const val STATUS_COLOR_MS = Motion.Long          // 450
    const val STATUS_ICON_MS = 600
    const val PRESS_MS = 120
    const val PRESS_SCALE = 0.94f
    const val SUCCESS_HOLD_MS = 1_200L
    const val RING_FILL_MS = 800
    const val NINI_BLINK_MS = 6_000
    const val NINI_WIGGLE_DEG = 8f
    const val BREATHE_MS = 4_000
    const val BREATHE_SCALE = 1.04f
    const val FLIP_MS = 600
    const val DROP_DP = 12
    const val SHEET_DAMPING = 0.8f
}

/** Ayarlar > Titreşim. Kapalıyken hiçbir dokunsal geri bildirim verilmez. */
object HapticPrefs {
    const val KEY = "haptics_enabled"
    var enabled by mutableStateOf(true)
}

/** Haptic tablosu: kayıt = ContextClick, zamanlayıcı = LongPress, hata = iki kısa; sekme = yok. */
class Haptics(private val h: HapticFeedback) {
    fun record() { if (HapticPrefs.enabled) h.performHapticFeedback(HapticFeedbackType.ContextClick) }
    fun timer() { if (HapticPrefs.enabled) h.performHapticFeedback(HapticFeedbackType.LongPress) }
    suspend fun error() {
        if (!HapticPrefs.enabled) return
        h.performHapticFeedback(HapticFeedbackType.Reject); delay(110); h.performHapticFeedback(HapticFeedbackType.Reject)
    }
}

@Composable
fun rememberHaptics(): Haptics { val h = LocalHapticFeedback.current; return remember(h) { Haptics(h) } }

/** Basınca 0.94'e küçülür (120 ms). */
fun Modifier.pressScale(source: MutableInteractionSource): Modifier = composed {
    val reduce = LocalReduceMotion.current
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed && !reduce) Alive.PRESS_SCALE else 1f, tween(Alive.PRESS_MS), label = "press")
    graphicsLayer { scaleX = s; scaleY = s }
}

/** 4 sn'lik nefes alma: 1 ↔ 1.04. */
fun Modifier.breathe(): Modifier = composed {
    if (LocalReduceMotion.current) return@composed this
    val s by rememberInfiniteTransition(label = "breathe")
        .animateFloat(1f, Alive.BREATHE_SCALE, infiniteRepeatable(tween(Alive.BREATHE_MS / 2, easing = Motion.Emphasized), RepeatMode.Reverse), label = "b")
    graphicsLayer { scaleX = s; scaleY = s }
}

/** Yeni öğenin ikonu 12dp yukarıdan yaylı düşer. */
fun Modifier.dropIn(active: Boolean): Modifier = composed {
    val reduce = LocalReduceMotion.current
    val px = with(LocalDensity.current) { Alive.DROP_DP.dp.toPx() }
    val y = remember { Animatable(if (active && !reduce) -px else 0f) }
    LaunchedEffect(Unit) { if (y.value != 0f) y.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)) }
    graphicsLayer { translationY = y.value }
}

/** [key] her değiştiğinde 2 kez ±8° sallanır. */
fun Modifier.wiggle(key: Any?): Modifier = composed {
    val reduce = LocalReduceMotion.current
    val r = remember { Animatable(0f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        if (first) { first = false; return@LaunchedEffect }
        if (reduce) return@LaunchedEffect
        repeat(2) {
            r.animateTo(Alive.NINI_WIGGLE_DEG, tween(90)); r.animateTo(-Alive.NINI_WIGGLE_DEG, tween(180))
        }
        r.animateTo(0f, tween(90))
    }
    graphicsLayer { rotationZ = r.value }
}

/**
 * Basamak bazlı sayı: yalnızca değişen karakter dikey kayar (artışta yukarı).
 * Sağdan hizalı anahtarlama sayesinde "9 → 10" gibi uzunluk değişiminde de doğru basamak oynar.
 */
@Composable
fun RollingText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = FontWeight.SemiBold,
    style: TextStyle = TabularNums,
) {
    val reduce = LocalReduceMotion.current
    if (reduce) { Text(text, modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, style = style, maxLines = 1); return }
    var prev by remember { mutableStateOf(text) }
    val up = text >= prev
    LaunchedEffect(text) { prev = text }
    Row(modifier) {
        val n = text.length
        text.forEachIndexed { i, ch ->
            androidx.compose.runtime.key(n - i) {
                AnimatedContent(
                    ch,
                    transitionSpec = {
                        val dir = if (up) 1 else -1
                        (slideInVertically(tween(Motion.Short)) { it * dir } + fadeIn(tween(Motion.Short)))
                            .togetherWith(slideOutVertically(tween(Motion.Short)) { -it * dir } + fadeOut(tween(Motion.Short)))
                            .using(SizeTransform(clip = true))
                    },
                    label = "digit",
                ) { c -> Text(c.toString(), color = color, fontSize = fontSize, fontWeight = fontWeight, style = style, maxLines = 1) }
            }
        }
    }
}

/** Uzantıları dosya dışından nitelikli çağırmak için. */
object AliveMods {
    fun Modifier.wiggleOf(key: Any?): Modifier = if (key == null) this else wiggle(key)
    fun Modifier.breathing(): Modifier = breathe()
    fun Modifier.dropping(active: Boolean): Modifier = dropIn(active)
}
