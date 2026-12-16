package com.berkeozkul.babylog.ui.motion

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Uygulamanın tek hareket kaynağı: süreler, eğriler ve ortak hareketli parçalar. */
object Motion {
    const val Short = 220
    const val Medium = 350
    const val Long = 450
    /** Hareketi azalt açıkken her geçiş bu sürede yalnızca solar. */
    const val REDUCED = 150

    /** Yavaş biten. */
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    /** Giriş için. */
    val EmphasizedDecel: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    /** Çıkış için. */
    val EmphasizedAccel: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** Yatay geçiş kayması. */
    val Shift: Dp = 40.dp
    /** Tam ekran akışların dikey kayması. */
    val FlowRise: Dp = 32.dp

    /** Liste/kart öğeleri: aralık ve süre. */
    const val STAGGER_MS = 60L
    const val ITEM_MS = Medium

    const val SCRIM_ALPHA = 0.32f
    const val SNACK_MS = 8_000L
    const val PULSE_MS = 1_600
    const val SHIMMER_MS = 1_400
    const val SKELETON_DELAY_MS = 300L
    const val CHART_LINE_MS = 600
    const val CHART_POINT_STAGGER_MS = 80
    const val CELEBRATE_MS = 900
    const val DIAL_MS = ITEM_MS
    const val DIAL_STAGGER_MS = STAGGER_MS

    fun <T> tween(reduce: Boolean, ms: Int, easing: Easing = Emphasized, delay: Int = 0): FiniteAnimationSpec<T> =
        if (reduce) androidx.compose.animation.core.tween(REDUCED) else androidx.compose.animation.core.tween(ms, delay, easing)

    /**
     * Detay ekranı. İleri: yeni ekran sağdan [Shift] kayar (Long, EmphasizedDecel) ve 50 ms gecikmeyle solarak belirir;
     * eski ekran sola yarım kayma ile çıkar (Medium, EmphasizedAccel) ve Short'ta söner. Geri: aynısının tersi.
     * Giren ekran her zaman üstte çizilir.
     */
    fun <S> detail(scope: AnimatedContentTransitionScope<S>, forward: Boolean, shiftPx: Int, reduce: Boolean): ContentTransform {
        if (reduce) return (fadeIn(tween(REDUCED)) togetherWith fadeOut(tween(REDUCED))).apply { targetContentZIndex = 1f }
        val enterFrom = if (forward) shiftPx else -shiftPx / 2
        val exitTo = if (forward) -shiftPx / 2 else shiftPx
        return ((slideInHorizontally(tween(Long, easing = EmphasizedDecel)) { enterFrom } + fadeIn(tween(Medium, delayMillis = 50))) togetherWith
            (slideOutHorizontally(tween(Medium, easing = EmphasizedAccel)) { exitTo } + fadeOut(tween(Short)))).apply { targetContentZIndex = 1f }
    }

    /** Alt sekmeler: önce eski söner, sonra yeni belirir (fade-through). */
    fun <S> tabs(reduce: Boolean): ContentTransform =
        if (reduce) fadeIn(tween(REDUCED)) togetherWith fadeOut(tween(REDUCED))
        else fadeIn(tween(Short, delayMillis = 60)) togetherWith fadeOut(tween(Short - 60))

    /** Tam ekran akış girişi (onboarding, sesle kayıt): 32dp aşağıdan + fade, 450 ms. */
    fun flowEnter(risePx: Int, reduce: Boolean): androidx.compose.animation.EnterTransition =
        if (reduce) fadeIn(tween(REDUCED))
        else androidx.compose.animation.slideInVertically(tween(Long, easing = EmphasizedDecel)) { risePx } + fadeIn(tween(Long))

    fun flowExit(risePx: Int, reduce: Boolean): androidx.compose.animation.ExitTransition =
        if (reduce) fadeOut(tween(REDUCED))
        else androidx.compose.animation.slideOutVertically(tween(Medium, easing = EmphasizedAccel)) { risePx } + fadeOut(tween(Short))
}

/** Sistemin "Hareketi azalt" ayarı; App kökünde sağlanır. */
val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
expect fun rememberReduceMotion(): Boolean

@Composable
fun flowRisePx(): Int = with(LocalDensity.current) { Motion.FlowRise.roundToPx() }

@Composable
fun maxShiftPx(): Int = with(LocalDensity.current) { Motion.Shift.roundToPx() }

/** Sekmeler arası fade-through: eski ekran söner, ardından yenisi belirir; arka plan boş kalmaz. */
@Composable
fun <T> TabFade(target: T, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val reduce = LocalReduceMotion.current
    androidx.compose.animation.AnimatedContent(
        target, modifier.background(androidx.compose.material3.MaterialTheme.colorScheme.background),
        transitionSpec = { Motion.tabs<T>(reduce) }, label = "tab",
    ) { content(it) }
}

/** Onay: 0.4 → 1.15 → 1 yaylı büyüme. Seçim true olduğunda bir kez. */
fun Modifier.popOnSelect(selected: Boolean): Modifier = composed {
    val reduce = LocalReduceMotion.current
    val scale = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected && !reduce) { scale.snapTo(0.4f); scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 400f)) }
    }
    graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** Form hatası: 3× ±6dp yatay titreme, 300 ms. [trigger] her arttığında. */
fun Modifier.shake(trigger: Int): Modifier = composed {
    val reduce = LocalReduceMotion.current
    val x = remember { Animatable(0f) }
    val px = with(LocalDensity.current) { 6.dp.toPx() }
    LaunchedEffect(trigger) {
        if (trigger > 0 && !reduce) x.animateTo(0f, keyframes {
            durationMillis = Motion.Long
            px at 25; -px at 75; px at 125; -px at 175; px at 225; -px at 275; 0f at Motion.Long
        })
    }
    graphicsLayer { translationX = x.value }
}

/** Süren zamanlayıcı noktası: 1.6 s nabız; hareketi azaltta sabit. */
@Composable
fun PulseDot(color: Color, size: Dp = 8.dp, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val a = if (reduce) 1f else {
        val t = rememberInfiniteTransition(label = "pulse")
        t.animateFloat(1f, 0.35f, infiniteRepeatable(tween(Motion.PULSE_MS / 2, easing = Motion.Emphasized), RepeatMode.Reverse), label = "pulseA").value
    }
    Box(modifier.size(size).graphicsLayer { alpha = a; scaleX = 0.85f + 0.15f * a; scaleY = 0.85f + 0.15f * a }.clip(CircleShape).background(color))
}

/** Sayaçlar için sabit genişlikli (tabular) rakamlar. */
val TabularNums: TextStyle = TextStyle(fontFeatureSettings = "tnum")

/** İskelet parıltısı (1.4 s). */
fun Modifier.shimmer(base: Color, highlight: Color = Color.White.copy(alpha = 0.55f)): Modifier = composed {
    val reduce = LocalReduceMotion.current
    val p = if (reduce) -1f else rememberInfiniteTransition(label = "shimmer")
        .animateFloat(-1f, 2f, infiniteRepeatable(tween(Motion.SHIMMER_MS, easing = LinearEasing)), label = "shimmerP").value
    drawWithContent {
        drawRect(base)
        if (!reduce) {
            val w = size.width
            drawRect(Brush.linearGradient(listOf(Color.Transparent, highlight, Color.Transparent), Offset(w * p - w * 0.4f, 0f), Offset(w * p + w * 0.4f, 0f)))
        }
        drawContent()
    }
}

/** Yükleme 300 ms'den kısaysa iskelet hiç görünmez. */
@Composable
fun DelayedVisible(content: @Composable () -> Unit) {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(Motion.SKELETON_DELAY_MS); show = true }
    if (show) content()
}

/** Eşitleme: dönen gösterge, bitince onay ikonuna crossfade. */
@Composable
fun SyncIndicator(syncing: Boolean, color: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    val reduce = LocalReduceMotion.current
    Crossfade(syncing, modifier, animationSpec = tween(if (reduce) Motion.REDUCED else Motion.Medium), label = "sync") { s ->
        if (s && !reduce) CircularProgressIndicator(Modifier.size(size), color = color, strokeWidth = 2.dp)
        else if (s) Box(Modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.3f)))
        else Icon(com.berkeozkul.babylog.ui.LineIcons.Check, "Eşitlendi", tint = color, modifier = Modifier.size(size))
    }
}

/** "Yazıyor": üç nokta, 150 ms faz farkıyla. */
@Composable
fun TypingDots(color: Color, modifier: Modifier = Modifier, dot: Dp = 7.dp) {
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "typing")
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) { i ->
            val a = if (reduce) 0.6f else t.animateFloat(
                0.3f, 0.3f,
                infiniteRepeatable(keyframes { durationMillis = 900; 0.3f at 0; 1f at 300; 0.3f at 600 }, initialStartOffset = androidx.compose.animation.core.StartOffset(i * Motion.Short)),
                label = "dot$i",
            ).value
            Box(Modifier.size(dot).graphicsLayer { alpha = a; translationY = if (reduce) 0f else -(a - 0.3f) * 6f }.clip(CircleShape).background(color))
        }
    }
}

/** Kutlama: tek halka, 900 ms, bir kez. [trigger] değişince. */
fun Modifier.celebrateRing(trigger: Any?, color: Color): Modifier = composed {
    val reduce = LocalReduceMotion.current
    val p = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger != null && !reduce) { p.snapTo(0f); p.animateTo(1f, tween(Motion.CELEBRATE_MS, easing = Motion.Emphasized)); p.snapTo(0f) }
    }
    drawBehind {
        val v = p.value
        if (v > 0f) drawCircle(color.copy(alpha = (1f - v) * 0.6f), radius = size.minDimension / 2 * (1f + 0.6f * v), style = Stroke(3.dp.toPx()))
    }
}

/** Snackbar altında 8 sn'de azalan ilerleme çubuğu. */
@Composable
fun CountdownBar(key: Any?, color: Color, modifier: Modifier = Modifier, durationMs: Long = Motion.SNACK_MS) {
    val p = remember(key) { Animatable(1f) }
    LaunchedEffect(key) { p.animateTo(0f, tween(durationMs.toInt(), easing = LinearEasing)) }
    Box(modifier.fillMaxWidth().height(3.dp)) {
        Box(Modifier.fillMaxWidth(p.value).fillMaxHeight().background(color))
    }
}

/**
 * Grafik açılışı: çizgi 600 ms'de çizilir, ardından noktalar 80 ms arayla belirir. Ekran ilk açıldığında bir kez.
 * [line] 0–1 çizgi oranı; [point] i'inci noktanın görünürlüğü.
 */
class ChartReveal internal constructor(private val t: Animatable<Float, *>, private val reduce: Boolean) {
    /** Sonradan eklenen nokta: son parça 400 ms'de uzar, nokta yaylı düşer. -1 = yok. */
    var growIndex by mutableStateOf(-1)
    internal val growA = Animatable(1f)
    internal val dropA = Animatable(0f)
    val grow: Float get() = growA.value
    /** Yeni noktanın dikey kayması (px oranı, 1 = tam yukarıda). */
    val drop: Float get() = dropA.value
    val line: Float get() = if (reduce) 1f else (t.value / Motion.CHART_LINE_MS).coerceIn(0f, 1f)
    fun point(i: Int): Float = if (reduce) 1f else ((t.value - Motion.CHART_LINE_MS - i * Motion.CHART_POINT_STAGGER_MS) / Motion.Short).coerceIn(0f, 1f)
}

@Composable
fun rememberChartReveal(points: Int): ChartReveal {
    val reduce = LocalReduceMotion.current
    val total = (Motion.CHART_LINE_MS + points * Motion.CHART_POINT_STAGGER_MS + Motion.Short).toFloat()
    val t = remember { Animatable(if (reduce) total else 0f) }
    LaunchedEffect(Unit) { if (!reduce) t.animateTo(total, tween(total.toInt(), easing = LinearEasing)) }
    val r = remember(t, reduce) { ChartReveal(t, reduce) }
    var prev by remember { mutableStateOf(points) }
    LaunchedEffect(points) {
        if (points > prev && prev > 0 && !reduce && t.value >= total - 1f) {
            r.growIndex = points - 1
            r.growA.snapTo(0f); r.dropA.snapTo(1f)
            kotlinx.coroutines.coroutineScope {
                launch { r.growA.animateTo(1f, tween(com.berkeozkul.babylog.ui.motion.Alive2.GROWTH_LINE_MS, easing = Motion.Emphasized)) }
                launch { r.dropA.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 300f)) }
            }
        }
        prev = points
    }
    return r
}

/** [path]'in ilk [fraction] kısmı (PathMeasure ile). */
fun partialPath(path: androidx.compose.ui.graphics.Path, fraction: Float): androidx.compose.ui.graphics.Path {
    if (fraction >= 1f) return path
    val pm = androidx.compose.ui.graphics.PathMeasure().apply { setPath(path, false) }
    val out = androidx.compose.ui.graphics.Path()
    pm.getSegment(0f, pm.length * fraction, out, true)
    return out
}

/** Yalnızca seçiliyken gösterilen onay işareti için: belirirken bir kez yaylı büyür. */
fun popIn(): Modifier = Modifier.popOnSelect(true)
fun popOn(selected: Boolean): Modifier = Modifier.popOnSelect(selected)

fun celebrateModifier(trigger: Any?, color: Color): Modifier = Modifier.celebrateRing(trigger, color)

/** Arka plan eşitlemesinin durumu (App döngüsü günceller). */
object SyncStatus {
    var syncing by mutableStateOf(false)
    var lastOk by mutableStateOf(false)
    /** Aile eşitlemesi kurulu mu (Nini çevrimdışı hali yalnız o zaman). */
    var hasFamily by mutableStateOf(false)
    /** Son eşitleme denemesi ağ/sunucu hatasıyla bitti. */
    var offline by mutableStateOf(false)
    /** Aileye yeni katılan kişi metni (Nini el sallar); gösterildikten sonra temizlenir. */
    var welcome by mutableStateOf<String?>(null)
}

/**
 * Sayfa içi alt sayfa geçişi (ör. Sağlık → İlaç ve vitaminler): kökten alt sayfaya ileri kayma, geri dönüşte ters.
 * [isRoot] kök (ana liste) durumunu söyler; kökten çıkış ve iki alt sayfa arası ileri sayılır.
 */
@Composable
fun <T> PageSwitch(target: T, isRoot: (T) -> Boolean, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val reduce = LocalReduceMotion.current
    val shift = maxShiftPx()
    androidx.compose.animation.AnimatedContent(
        target, modifier.background(androidx.compose.material3.MaterialTheme.colorScheme.background),
        transitionSpec = { Motion.detail(this, !isRoot(targetState), shift, reduce) }, label = "page",
    ) { androidx.compose.runtime.CompositionLocalProvider(LocalInPageTransition provides transition.isRunning) { content(it) } }
}

/** Bir AnimatedContent geçişinin içindeyken true: içerideki sayfalar ayrıca giriş animasyonu oynatmaz. */
val LocalInPageTransition = staticCompositionLocalOf { false }

/**
 * Sayfa ilk kez çizildiğinde sağdan kısa kayma + solma ile girer (Motion.detail'in giriş yarısı).
 * Geçiş zaten bir AnimatedContent içinde oynuyorsa ya da "Hareketi azalt" açıksa hiçbir şey yapmaz.
 */
fun Modifier.pageEnter(): Modifier = composed {
    val reduce = LocalReduceMotion.current
    val inTransition = LocalInPageTransition.current
    // İlk çizimdeki karar sabitlenir; sonradan değişen yerel değer animasyonu yeniden başlatmaz.
    val skip = remember { reduce || inTransition || BackGate.consume() }
    if (skip) return@composed this
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, androidx.compose.animation.core.tween(Motion.Long, easing = Motion.EmphasizedDecel)) }
    val shift = with(LocalDensity.current) { 48.dp.toPx() }
    graphicsLayer { translationX = shift * (1f - p.value); alpha = (p.value * 1.6f).coerceAtMost(1f) }
}

/** İçeriği [pageEnter] ile sarar (alt sayfa çağrıları için). */
@Composable
fun PageEnter(content: @Composable () -> Unit) {
    var animating by remember { androidx.compose.runtime.mutableStateOf(true) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(Motion.Long.toLong()); animating = false }
    androidx.compose.foundation.layout.Box(Modifier.pageEnter()) {
        androidx.compose.runtime.CompositionLocalProvider(LocalInPageTransition provides animating) { content() }
    }
}

/** Dosya dışından nitelikli kullanım için. */
object PageEnterMod { fun Modifier.enter(): Modifier = pageEnter() }

/**
 * Alt sayfadan geri dönüş: [subOpen] true → false olduğunda ana sayfa soldan yarım kayma + solma ile girer
 * (Motion.detail'in geri yönü). Alt sayfa açıkken de çağrılmalı (erken return'lerden önce).
 */
@Composable
fun rememberBackEnter(subOpen: Boolean, rootIsDetailPage: Boolean = false): Modifier {
    val reduce = LocalReduceMotion.current
    val p = remember { Animatable(1f) }
    var was by remember { androidx.compose.runtime.mutableStateOf(subOpen) }
    val justClosed = was && !subOpen
    // Geri dönülen kök bir DetailPage ise onun ileri giriş animasyonu bu kez oynamasın.
    if (justClosed && rootIsDetailPage) BackGate.armed = true
    LaunchedEffect(subOpen) {
        if (was && !subOpen && !reduce) { p.snapTo(0f); was = false; p.animateTo(1f, androidx.compose.animation.core.tween(Motion.Long, easing = Motion.EmphasizedDecel)) }
        was = subOpen
    }
    if (reduce || LocalInPageTransition.current) return Modifier
    val shift = with(LocalDensity.current) { 48.dp.toPx() }
    return Modifier.graphicsLayer {
        val v = if (justClosed && p.value == 1f) 0f else p.value
        translationX = -shift * (1f - v); alpha = (v * 1.6f).coerceAtMost(1f)
    }
}

/** Geri dönüşte kök sayfanın kendi ileri giriş animasyonunu bir kez bastırır. */
object BackGate {
    var armed = false
    fun consume(): Boolean = armed.also { armed = false }
}
