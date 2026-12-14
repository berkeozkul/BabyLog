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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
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
    fun Modifier.breathing2(active: Boolean, color: Color): Modifier = breathRing(active, color)
    fun Modifier.hold(color: Color, onComplete: () -> Unit): Modifier = holdToConfirm(true, color, 14.dp, onComplete)
}

// ---------------------------------------------------------------- Can katan detaylar · 2

object Alive2 {
    const val HOLD_MS = 600
    const val SIDE_MS = Motion.Medium            // 350
    const val UNDO_OPEN_MS = 300
    const val UNDO_HIGHLIGHT_MS = 1_000L
    const val DROP_FILL_MS = 400
    const val BAG_FILL_MS = 500
    const val GROWTH_LINE_MS = 400
    const val CHECK_DRAW_MS = 300
    const val SEGMENT_MS = 400
    const val SOUND_BREATH_MS = 6_000
    const val THEME_MS = 400
    const val GREETING_MS = 1_200L
    const val STREAK_STAGGER_MS = 60
}

/** 22:00–06:00 arası: zamanlayıcılar yanlışlıkla başlamasın diye basılı tutma gerekir. */
fun isNightHours(hour: Int) = hour >= 22 || hour < 6

/**
 * Basılı tutunca kenarda halka 600 ms'de dolar; dolunca [onComplete]. Erken bırakılırsa halka geri sarar.
 * Hareketi azalt açıkken halka çizilmez ama süre yine beklenir.
 */
fun Modifier.holdToConfirm(enabled: Boolean, color: Color, corner: androidx.compose.ui.unit.Dp, onComplete: () -> Unit): Modifier = composed {
    if (!enabled) return@composed this
    val reduce = LocalReduceMotion.current
    var holding by remember { mutableStateOf(false) }
    val p by animateFloatAsState(
        if (holding) 1f else 0f,
        tween(if (holding) Alive2.HOLD_MS else Motion.Short, easing = androidx.compose.animation.core.LinearEasing),
        label = "hold",
        finishedListener = { v -> if (v >= 1f && holding) { holding = false; onComplete() } },
    )
    this.pointerInput(Unit) {
        detectTapGestures(onPress = {
            holding = true
            tryAwaitRelease()
            holding = false
        })
    }.drawWithContent {
        drawContent()
        if (!reduce && p > 0f) {
            val sw = 3.dp.toPx()
            val r = corner.toPx()
            val path = androidx.compose.ui.graphics.Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(sw / 2, sw / 2, size.width - sw / 2, size.height - sw / 2, androidx.compose.ui.geometry.CornerRadius(r)))
            }
            drawPath(partialPath(path, p), color, style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
    }
}

/** Onay işareti path ile çizilir (300 ms). */
@Composable
fun DrawnCheck(color: Color, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, stroke: androidx.compose.ui.unit.Dp = 2.dp) {
    val reduce = LocalReduceMotion.current
    val p = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (p.value < 1f) p.animateTo(1f, tween(Alive2.CHECK_DRAW_MS, easing = Motion.Emphasized)) }
    androidx.compose.foundation.Canvas(modifier.then(Modifier.size(size))) {
        val w = this.size.width
        val path = androidx.compose.ui.graphics.Path().apply { moveTo(w * 0.2f, w * 0.52f); lineTo(w * 0.42f, w * 0.72f); lineTo(w * 0.8f, w * 0.3f) }
        drawPath(partialPath(path, p.value), color, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

/** Damla: [filled] olunca alttan yukarı 400 ms'de dolar (drawWithContent + clip). */
@Composable
fun DropFill(filled: Boolean, color: Color, outline: Color, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 18.dp) {
    val reduce = LocalReduceMotion.current
    val f by animateFloatAsState(if (filled) 1f else 0f, tween(if (reduce) 0 else Alive2.DROP_FILL_MS, easing = Motion.Emphasized), label = "drop")
    androidx.compose.foundation.Canvas(modifier.then(Modifier.size(size)).drawWithContent {
        drawContent()
    }) {
        val w = this.size.width; val h = this.size.height
        val drop = androidx.compose.ui.graphics.Path().apply {
            moveTo(w / 2, h * 0.06f)
            cubicTo(w * 0.78f, h * 0.38f, w * 0.88f, h * 0.55f, w * 0.88f, h * 0.66f)
            cubicTo(w * 0.88f, h * 0.86f, w * 0.71f, h * 0.97f, w / 2, h * 0.97f)
            cubicTo(w * 0.29f, h * 0.97f, w * 0.12f, h * 0.86f, w * 0.12f, h * 0.66f)
            cubicTo(w * 0.12f, h * 0.55f, w * 0.22f, h * 0.38f, w / 2, h * 0.06f)
            close()
        }
        if (f > 0f) clipRect(top = h * (1f - f)) { drawPath(drop, color) }
        drawPath(drop, if (f > 0f) color else outline, style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx()))
    }
}

/** Uyku sesi çalarken 6 sn'lik nefes halkası. Ekran kapalıyken kare üretilmediği için çalışmaz. */
fun Modifier.breathRing(active: Boolean, color: Color): Modifier = composed {
    if (!active || LocalReduceMotion.current) return@composed this
    val t by rememberInfiniteTransition(label = "soundBreath")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(Alive2.SOUND_BREATH_MS / 2, easing = Motion.Emphasized), RepeatMode.Reverse), label = "sb")
    drawBehind {
        drawCircle(color.copy(alpha = 0.10f + 0.18f * t), radius = size.minDimension / 2 * (1.05f + 0.35f * t))
    }
}

/** Geri alınan kaydı 1 sn vurgulamak için (tür + zaman). */
object UndoHighlight { var key by mutableStateOf<String?>(null) }
