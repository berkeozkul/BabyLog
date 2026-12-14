package com.berkeozkul.babylog.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.ui.motion.LocalReduceMotion
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlin.math.PI
import kotlin.math.sin

/** Nini'nin durumları. Her biri kendi hareketi ve aksesuar katmanıyla çizilir. */
enum class NiniState {
    IDLE, WAVE, SLEEP, LOOK, NOD, THINK, OFFLINE, HAPPY, NIGHT, CELEBRATE, PEEK,
    NURSE, MEASURE, PARTY_HAT, HEADPHONES, READING, WELCOME, MEDICINE,
    DIAPER, BATH, CALM, RETREAT, BRAVE, TEETHING, ROCK, TEA, BALLOON,
    SPOON, TUMMY, WALK, BEDTIME, SURF, BIRTHDAY, NEWSPAPER,
}

/** Ayarlar › Görünüm: "Nini animasyonları" ve "Mevsim aksesuarları". */
object NiniPrefs {
    const val ANIM_KEY = "sync_nini_anim"
    const val SEASON_KEY = "sync_nini_season"
    var animations by mutableStateOf(true)
    var seasonal by mutableStateOf(true)
    internal var peekDay: String? = null
}

@Composable
private fun NiniMascotStatic(size: Dp, modifier: Modifier) =
    Box(modifier.size(size)) { NiniOwl(size, NiniMood.HAPPY, animate = false, color = MaterialTheme.colorScheme.primary, face = LocalBebekColors.current.surface) }

/**
 * Sahne: ekranda aynı anda tek Nini. Her NiniMascot öncelikle kayıt olur; yalnızca en yüksek öncelikli
 * (eşitse en son gelen) çizilir. [suppress] > 0 iken (hata / acil ekranı) hiç Nini görünmez;
 * [alert] açıkken (sağlık uyarısı) tüm Nini'ler Retreat'e düşer.
 */
object NiniStage {
    private var seq = 0
    internal val claims = mutableStateMapOf<Int, Pair<Int, Int>>() // id -> (priority, order)
    var suppress by mutableIntStateOf(0)
    var alert by mutableIntStateOf(0)
    internal fun claim(priority: Int): Int { val id = ++seq; claims[id] = priority to id; return id }
    internal fun release(id: Int) { claims.remove(id) }
    internal fun isTop(id: Int): Boolean {
        val me = claims[id] ?: return false
        return claims.values.none { (p, o) -> p > me.first || (p == me.first && o > me.second) }
    }
}

/** Hata / acil ekranında Nini'yi gizler. */
@Composable
fun NiniHidden() { DisposableEffect(Unit) { NiniStage.suppress++; onDispose { NiniStage.suppress-- } } }

/** Sağlık uyarısı ekranında tüm Nini'leri Retreat'te tutar. */
@Composable
fun NiniAlert(active: Boolean = true) {
    DisposableEffect(active) { if (active) NiniStage.alert++; onDispose { if (active) NiniStage.alert-- } }
}

enum class Season { WINTER, SUMMER, NEW_YEAR, NONE }

fun seasonOf(d: LocalDate): Season = when {
    (d.monthNumber == 12 && d.dayOfMonth >= 20) || (d.monthNumber == 1 && d.dayOfMonth <= 2) -> Season.NEW_YEAR
    d.monthNumber in listOf(12, 1, 2) -> Season.WINTER
    d.monthNumber in 6..8 -> Season.SUMMER
    else -> Season.NONE
}

/** Durumların varsayılan önceliği: ekranda içeriğe bağlı olanlar üst bardakinden önce gelir. */
private fun defaultPriority(s: NiniState) = when (s) {
    NiniState.IDLE, NiniState.NIGHT, NiniState.OFFLINE, NiniState.HAPPY, NiniState.PARTY_HAT, NiniState.BALLOON -> 0
    NiniState.WAVE, NiniState.CELEBRATE, NiniState.NOD, NiniState.WELCOME -> 30
    else -> 20
}

/**
 * Nini maskotu. Gövde [NiniOwl] çizimi; üstüne duruma göre hareket (salınım, zıplama, dönme, yön) ve
 * aksesuar/partikül katmanı, en üstte mevsim aksesuarı biner. Hareketi azalt ya da "Nini animasyonları"
 * kapalıyken statik çizilir. [side] Nurse/Look için aktif taraf ("Sol"/"Sağ"); [progress] Measure/Tummy/Surf için 0–1;
 * [label] Measure/Diaper/Surf'te küçük etiket; [bubble] tek cümlelik balon.
 */
@Composable
fun NiniMascot(
    state: NiniState,
    size: Dp,
    modifier: Modifier = Modifier,
    side: String? = null,
    progress: Float? = null,
    label: String? = null,
    bubble: String? = null,
    priority: Int = defaultPriority(state),
    onLongPress: (() -> Unit)? = null,
    fallback: @Composable () -> Unit = {},
) {
    val id = remember { NiniStage.claim(priority) }
    DisposableEffect(Unit) { onDispose { NiniStage.release(id) } }
    if (NiniStage.suppress > 0 || !NiniStage.isTop(id)) { fallback(); return }
    // Düşünme 300 ms'den kısa sürerse görünmez.
    var thinkReady by remember(state) { mutableStateOf(state != NiniState.THINK) }
    LaunchedEffect(state) { if (state == NiniState.THINK) { kotlinx.coroutines.delay(300); thinkReady = true } }
    if (!thinkReady) { fallback(); return }
    // Boş listede bakıp kaybolma günde en fazla 1 kez; sonrası sakin duruş.
    val peekOk = remember(state) {
        if (state != NiniState.PEEK) true else {
            val d = com.berkeozkul.babylog.data.Repository.today().toString()
            (NiniPrefs.peekDay != d).also { NiniPrefs.peekDay = d }
        }
    }
    if (state == NiniState.PEEK && !peekOk) { NiniMascotStatic(size, modifier); return }
    val st = if (NiniStage.alert > 0) NiniState.RETREAT else state
    val still = LocalReduceMotion.current || !NiniPrefs.animations || st == NiniState.RETREAT
    val ink = MaterialTheme.colorScheme.primary
    val face = LocalBebekColors.current.surface
    val warm = Color(0xFFC98A3C)

    // Dokunuş: sırayla göz kırpma → zıplama → dönme.
    val scope = rememberCoroutineScope()
    var tapStep by remember { mutableIntStateOf(0) }
    val tapJump = remember { Animatable(0f) }
    val tapSpin = remember { Animatable(0f) }
    var tapBlink by remember { mutableStateOf(false) }

    // Taraf yönü: 250 ms'de döner (Look / Nurse).
    val dir by animateFloatAsState(if (side == "Sol") -1f else 1f, tween(if (still) 0 else 250), label = "niniDir")

    // Tek seferlik giriş hareketleri (şapka düşmesi, cetvel dolumu, kutlama zıplaması).
    val intro = remember(st) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(st) { if (!still) intro.animateTo(1f, tween(if (st == NiniState.MEASURE) 600 else 700)) }

    val t = rememberInfiniteTransition(label = "nini")
    val loop = if (still) 0f else t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodOf(st), easing = LinearEasing), RepeatMode.Restart), label = "loop").value
    val wave = sin(loop * 2 * PI).toFloat()

    // Gövde dönüşümü
    val rot = when (st) {
        NiniState.NURSE -> dir * (8f + 2f * wave)          // aktif tarafa 6–10°
        NiniState.ROCK -> 6f * wave
        NiniState.HEADPHONES -> 3f * wave
        NiniState.NOD -> if (loop < 0.5f) 6f * sin(loop * 4 * PI).toFloat() else 0f
        NiniState.TEETHING -> 2f * wave
        NiniState.SURF -> 5f * wave
        else -> 0f
    } + tapSpin.value
    val jump = when (st) {
        NiniState.CELEBRATE, NiniState.WALK, NiniState.BIRTHDAY -> if (still) 0f else -kotlin.math.abs(sin(loop * 2 * PI).toFloat()) * 0.12f
        NiniState.PARTY_HAT -> if (intro.value in 0.6f..1f) -sin(((intro.value - 0.6f) / 0.4f) * PI).toFloat() * 0.1f else 0f
        NiniState.BATH -> 0.02f * wave
        NiniState.HEADPHONES -> 0f
        else -> 0f
    } + tapJump.value
    val breathe = if (st == NiniState.HEADPHONES && !still) 1f + 0.03f * wave else 1f
    val peek = if (st == NiniState.PEEK) 0.35f * (1f - intro.value) else 0f
    val alpha = if (st == NiniState.RETREAT) 0.35f else 1f
    val mood = when (st) {
        NiniState.SLEEP, NiniState.TEA, NiniState.BEDTIME -> NiniMood.SLEEPY
        NiniState.THINK, NiniState.OFFLINE, NiniState.READING, NiniState.RETREAT -> NiniMood.THINKING
        NiniState.WAVE, NiniState.WELCOME, NiniState.NEWSPAPER -> NiniMood.TALKING
        else -> NiniMood.HAPPY
    }
    val season = if (NiniPrefs.seasonal) seasonOf(com.berkeozkul.babylog.data.Repository.today()) else Season.NONE

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize()
                .pointerInput(onLongPress) {
                    detectTapGestures(
                        onTap = {
                            if (still) return@detectTapGestures
                            when (tapStep++ % 3) {
                                0 -> scope.launch { tapBlink = true; kotlinx.coroutines.delay(160); tapBlink = false }
                                1 -> scope.launch { tapJump.animateTo(-0.15f, tween(140)); tapJump.animateTo(0f, spring(dampingRatio = 0.4f)) }
                                else -> scope.launch { tapSpin.snapTo(0f); tapSpin.animateTo(360f, tween(500)); tapSpin.snapTo(0f) }
                            }
                        },
                        onLongPress = { onLongPress?.invoke() },
                    )
                }
                .graphicsLayer {
                    this.alpha = alpha
                    translationY = (jump + peek) * this.size.height
                    rotationZ = rot
                    scaleX = (if (st == NiniState.LOOK) dir else 1f) * breathe
                    scaleY = breathe
                },
        ) {
            NiniOwl(size, if (tapBlink) NiniMood.THINKING else mood, animate = !still && st != NiniState.RETREAT, color = ink, face = face)
            Canvas(Modifier.fillMaxSize()) { drawProps(st, loop, intro.value, ink, face, warm, side, progress, still) }
            if (st != NiniState.PARTY_HAT && st != NiniState.BIRTHDAY && st != NiniState.HEADPHONES)
                Canvas(Modifier.fillMaxSize()) { drawSeason(season, ink, face) }
        }
        if (label != null && (st == NiniState.MEASURE || st == NiniState.DIAPER || st == NiniState.SURF || st == NiniState.TUMMY) && intro.value > 0.9f) {
            Text(label, fontSize = (size.value * 0.16f).coerceIn(9f, 13f).sp, fontWeight = FontWeight.Bold, color = face,
                modifier = Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(8.dp)).background(ink).padding(horizontal = 5.dp, vertical = 1.dp))
        }
        if (bubble != null) {
            Text(bubble.substringBefore(". ").take(80), fontSize = 12.sp, lineHeight = 15.sp, color = LocalBebekColors.current.textStrong,
                modifier = Modifier.align(Alignment.TopStart).graphicsLayer { translationX = this.size.width * 0.2f; translationY = -this.size.height }
                    .widthIn(max = 180.dp).clip(RoundedCornerShape(10.dp)).background(LocalBebekColors.current.surface).padding(horizontal = 8.dp, vertical = 4.dp))
        }
    }
}

private fun periodOf(s: NiniState) = when (s) {
    NiniState.HEADPHONES -> 6_000
    NiniState.NURSE -> 1_200
    NiniState.SLEEP, NiniState.TEA, NiniState.BEDTIME -> 3_000
    NiniState.NOD -> 1_400
    NiniState.ROCK -> 1_600
    NiniState.CELEBRATE, NiniState.WALK, NiniState.BIRTHDAY -> 800
    else -> 2_000
}

/** Aksesuar ve partikül katmanı; 100×100 birimlik Nini koordinatlarında. */
private fun DrawScope.drawProps(st: NiniState, loop: Float, intro: Float, ink: Color, face: Color, warm: Color, side: String?, progress: Float?, still: Boolean) {
    val s = size.width / 100f
    fun o(x: Float, y: Float) = Offset(x * s, y * s)
    val line = Stroke(2.4f * s, cap = StrokeCap.Round)
    val soft = ink.copy(alpha = 0.55f)
    when (st) {
        NiniState.SLEEP -> repeat(3) { i ->
            val p = ((loop + i / 3f) % 1f).let { if (still) 0.3f + i * 0.25f else it }
            val x = 78f + i * 6f + p * 6f; val y = 26f - p * 24f; val k = 5f + i * 2f
            val z = Path().apply { moveTo(x * s, y * s); lineTo((x + k) * s, y * s); lineTo(x * s, (y + k) * s); lineTo((x + k) * s, (y + k) * s) }
            drawPath(z, ink.copy(alpha = 0.7f * (1f - p * 0.6f)), style = Stroke(1.8f * s, cap = StrokeCap.Round))
        }
        NiniState.NIGHT -> {
            drawLine(warm, o(88f, 50f), o(88f, 60f), 1.6f * s)
            drawRoundRect(warm.copy(alpha = 0.35f + 0.15f * (if (still) 1f else sin(loop * 2 * PI).toFloat())), o(82f, 60f), Size(12 * s, 16 * s), CornerRadius(3 * s))
            drawRoundRect(warm, o(82f, 60f), Size(12 * s, 16 * s), CornerRadius(3 * s), style = Stroke(1.6f * s))
            drawCircle(Color(0xFFFFE3A3), 2.6f * s, o(88f, 68f))
        }
        NiniState.OFFLINE -> {
            drawCircle(soft, 7 * s, o(78f, 12f)); drawCircle(soft, 9 * s, o(88f, 9f)); drawCircle(soft, 6 * s, o(97f, 13f))
            val dy = if (still) 0f else loop * 10f
            drawCircle(ink, 1.8f * s, o(86f, 22f + dy))
        }
        NiniState.CELEBRATE, NiniState.BALLOON, NiniState.BIRTHDAY, NiniState.WALK -> {
            if (st != NiniState.WALK) repeat(4) { i ->
                val a = (i * 90f + loop * 360f) * (PI / 180f).toFloat()
                val r = 46f
                star(o(50f + r * kotlin.math.cos(a), 46f + r * 0.8f * sin(a)), 3.4f * s, if (i % 2 == 0) warm else ink)
            }
            if (st == NiniState.BALLOON) {
                drawLine(ink, o(84f, 74f), o(90f, 40f), 1.2f * s)
                drawOval(Color(0xFFE07A7A), o(82f, 12f), Size(16 * s, 22 * s))
            }
            if (st == NiniState.BIRTHDAY) partyHat(o(50f, 16f), s, intro, ink, warm)
            if (st == NiniState.WALK) {
                val l = if (still || loop < 0.5f) 0f else 3f
                drawOval(ink, o(36f, 88f - l), Size(10 * s, 6 * s)); drawOval(ink, o(54f, 88f - (3f - l)), Size(10 * s, 6 * s))
            }
        }
        NiniState.PARTY_HAT -> partyHat(o(50f, 16f), s, intro, ink, warm)
        NiniState.NURSE -> {
            // Aktif taraftan Nini'ye akan 3 damla ve altta 5 noktalı ritim.
            val from = if (side == "Sol") -1f else 1f
            repeat(3) { i ->
                val p = if (still) 0.3f * i else ((loop + i / 3f) % 1f)
                val x = 50f + from * (46f - 30f * p); val y = 60f - 10f * sin(p * PI).toFloat()
                drawCircle(face.copy(alpha = 0.9f - 0.5f * p), 2.4f * s, o(x, y))
                drawCircle(ink.copy(alpha = 0.5f), 2.4f * s, o(x, y), style = Stroke(1f * s))
            }
            repeat(5) { i ->
                val on = !still && ((loop * 5).toInt() == i)
                drawCircle(if (on) ink else ink.copy(alpha = 0.3f), (if (on) 2.4f else 1.8f) * s, o(34f + i * 8f, 98f))
            }
        }
        NiniState.MEASURE, NiniState.TUMMY, NiniState.SURF -> {
            val fill = (progress ?: 1f).coerceIn(0f, 1f) * (if (st == NiniState.MEASURE) intro else 1f)
            drawRoundRect(face, o(6f, 92f), Size(88 * s, 8 * s), CornerRadius(3 * s))
            drawRoundRect(ink, o(6f, 92f), Size(88 * s * fill, 8 * s), CornerRadius(3 * s))
            drawRoundRect(ink, o(6f, 92f), Size(88 * s, 8 * s), CornerRadius(3 * s), style = Stroke(1.2f * s))
            if (st == NiniState.MEASURE) for (i in 1..7) drawLine(face, o(6f + i * 11f, 92f), o(6f + i * 11f, 95f), 1f * s)
            if (st == NiniState.SURF) {
                val w = Path().apply { moveTo(0f, 86 * s); for (i in 0..4) quadraticTo((10 + i * 20) * s, (80 + (if (i % 2 == 0) 0 else 8)) * s, (20 + i * 20) * s, 86 * s) }
                drawPath(w, soft, style = line)
            }
        }
        NiniState.HEADPHONES -> {
            drawArc(ink, 200f, 140f, false, o(14f, 4f), Size(72 * s, 60 * s), style = Stroke(4 * s, cap = StrokeCap.Round))
            drawRoundRect(ink, o(8f, 36f), Size(12 * s, 18 * s), CornerRadius(5 * s))
            drawRoundRect(ink, o(80f, 36f), Size(12 * s, 18 * s), CornerRadius(5 * s))
        }
        NiniState.READING -> {
            drawCircle(ink, 12 * s, o(36f, 45f), style = Stroke(2 * s)); drawCircle(ink, 12 * s, o(64f, 45f), style = Stroke(2 * s))
            drawLine(ink, o(48f, 45f), o(52f, 45f), 2 * s)
            val turn = if (still) 0f else ((loop * 2f) % 1f)
            drawRect(face, o(28f, 70f), Size(44 * s, 22 * s)); drawRect(ink, o(28f, 70f), Size(44 * s, 22 * s), style = Stroke(1.6f * s))
            drawLine(ink, o(50f, 70f), o(50f, 92f), 1.2f * s)
            drawLine(soft, o(50f, 70f), o(50f + 20f * (1f - turn * 2f).coerceIn(-1f, 1f), 72f), 1.4f * s)
        }
        NiniState.WAVE, NiniState.WELCOME -> {
            val a = if (still) 0f else 22f * sin(loop * 4 * PI).toFloat()
            rotate(a - 20f, pivot = o(84f, 62f)) { drawLine(ink, o(84f, 62f), o(96f, 40f), 7 * s, StrokeCap.Round) }
        }
        NiniState.MEDICINE -> {
            drawRoundRect(face, o(80f, 40f), Size(8 * s, 26 * s), CornerRadius(2 * s)); drawRoundRect(ink, o(80f, 40f), Size(8 * s, 26 * s), CornerRadius(2 * s), style = Stroke(1.4f * s))
            drawRoundRect(warm, o(79f, 32f), Size(10 * s, 9 * s), CornerRadius(3 * s))
            val dy = if (still) 0f else loop * 14f
            drawCircle(ink.copy(alpha = 1f - loop), 1.8f * s, o(84f, 70f + dy))
        }
        NiniState.DIAPER -> {
            // Bez ikonu katlanır: üst kenar intro boyunca iner.
            val fold = intro
            drawRoundRect(face, o(66f, 64f), Size(28 * s, 22 * s), CornerRadius(4 * s))
            drawRoundRect(ink, o(66f, 64f), Size(28 * s, 22 * s), CornerRadius(4 * s), style = Stroke(1.6f * s))
            drawLine(ink, o(66f, 64f + 8 * fold), o(94f, 64f + 8 * fold), 1.6f * s)
        }
        NiniState.BATH -> repeat(5) { i ->
            val p = if (still) 0.2f * i else ((loop + i / 5f) % 1f)
            drawCircle(ink.copy(alpha = 0.5f * (1f - p)), (2f + i % 3) * s, o(12f + i * 19f, 92f - p * 70f), style = Stroke(1.2f * s))
        }
        NiniState.CALM -> {
            drawRoundRect(face, o(84f, 38f), Size(6 * s, 30 * s), CornerRadius(3 * s)); drawRoundRect(ink, o(84f, 38f), Size(6 * s, 30 * s), CornerRadius(3 * s), style = Stroke(1.4f * s))
            drawCircle(ink, 4.5f * s, o(87f, 70f)); drawLine(ink, o(87f, 54f), o(87f, 68f), 2.4f * s)
        }
        NiniState.BRAVE -> {
            rotate(-30f, pivot = o(72f, 70f)) {
                drawRoundRect(Color(0xFFE8C9A0), o(60f, 66f), Size(26 * s, 9 * s), CornerRadius(4 * s))
                drawRect(face, o(69f, 67f), Size(8 * s, 7 * s))
            }
        }
        NiniState.TEETHING -> {
            drawCircle(warm, 9 * s, o(82f, 72f), style = Stroke(4 * s))
        }
        NiniState.TEA -> {
            drawRoundRect(face, o(74f, 68f), Size(18 * s, 16 * s), CornerRadius(3 * s)); drawRoundRect(ink, o(74f, 68f), Size(18 * s, 16 * s), CornerRadius(3 * s), style = Stroke(1.6f * s))
            drawArc(ink, -90f, 180f, false, o(88f, 71f), Size(8 * s, 9 * s), style = Stroke(1.6f * s))
            val p = if (still) 0.3f else loop
            drawLine(soft.copy(alpha = 0.6f * (1f - p)), o(80f, 64f - p * 10f), o(82f, 58f - p * 10f), 1.4f * s, StrokeCap.Round)
        }
        NiniState.SPOON -> {
            drawLine(ink, o(78f, 84f), o(90f, 60f), 2.6f * s, StrokeCap.Round)
            drawOval(ink, o(86f, 50f), Size(10 * s, 12 * s))
        }
        NiniState.BEDTIME -> {
            val on = (progress ?: 0f) < 1f
            drawLine(ink, o(88f, 50f), o(88f, 84f), 2 * s)
            drawPath(Path().apply { moveTo(80 * s, 50 * s); lineTo(96 * s, 50 * s); lineTo(92 * s, 40 * s); lineTo(84 * s, 40 * s); close() }, if (on) Color(0xFFFFD98A) else ink.copy(alpha = 0.4f))
            if (on) drawCircle(Color(0xFFFFE9B8).copy(alpha = 0.35f), 12 * s, o(88f, 54f))
        }
        NiniState.NEWSPAPER -> {
            drawRect(face, o(22f, 64f), Size(56 * s, 30 * s)); drawRect(ink, o(22f, 64f), Size(56 * s, 30 * s), style = Stroke(1.6f * s))
            for (i in 0..2) drawLine(soft, o(28f, 72f + i * 7f), o(72f, 72f + i * 7f), 1.4f * s)
        }
        NiniState.THINK -> Unit // NiniOwl düşünce baloncukları
        else -> Unit
    }
}

private fun DrawScope.partyHat(tip: Offset, s: Float, intro: Float, ink: Color, warm: Color) {
    val drop = (1f - (intro / 0.6f).coerceAtMost(1f)) * 30f * s
    val hat = Path().apply { moveTo(tip.x, tip.y - 16 * s - drop); lineTo(tip.x - 11 * s, tip.y + 2 * s - drop); lineTo(tip.x + 11 * s, tip.y + 2 * s - drop); close() }
    drawPath(hat, warm)
    drawPath(hat, ink, style = Stroke(1.2f * s))
    drawCircle(Color(0xFFE07A7A), 3 * s, Offset(tip.x, tip.y - 17 * s - drop))
}

private fun DrawScope.star(c: Offset, r: Float, color: Color) {
    val p = Path()
    for (i in 0 until 10) {
        val a = (i * 36f - 90f) * (PI / 180f).toFloat()
        val rr = if (i % 2 == 0) r else r * 0.45f
        val x = c.x + rr * kotlin.math.cos(a); val y = c.y + rr * sin(a)
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close(); drawPath(p, color)
}

/** Mevsim aksesuarı ayrı katman: kış atkı, yaz şapka, yılbaşı şapka. Uyuyan Nini de atkılı görünür. */
private fun DrawScope.drawSeason(season: Season, ink: Color, face: Color) {
    val s = size.width / 100f
    fun o(x: Float, y: Float) = Offset(x * s, y * s)
    when (season) {
        Season.WINTER -> {
            val red = Color(0xFFB5534A)
            drawRoundRect(red, o(24f, 64f), Size(52 * s, 9 * s), CornerRadius(4 * s))
            drawRoundRect(red, o(60f, 68f), Size(9 * s, 20 * s), CornerRadius(3 * s))
            drawLine(face.copy(alpha = 0.6f), o(62f, 84f), o(67f, 84f), 1.2f * s)
        }
        Season.SUMMER -> {
            val straw = Color(0xFFE2C27A)
            drawOval(straw, o(14f, 14f), Size(72 * s, 12 * s))
            drawRoundRect(straw, o(30f, 2f), Size(40 * s, 16 * s), CornerRadius(8 * s))
            drawLine(ink.copy(alpha = 0.5f), o(30f, 14f), o(70f, 14f), 2 * s)
        }
        Season.NEW_YEAR -> {
            val red = Color(0xFFC0473F)
            drawPath(Path().apply { moveTo(26 * s, 20 * s); quadraticTo(52 * s, -14 * s, 84 * s, 6 * s); lineTo(74 * s, 22 * s); close() }, red)
            drawRoundRect(face, o(22f, 16f), Size(58 * s, 8 * s), CornerRadius(4 * s))
            drawCircle(face, 4 * s, o(86f, 6f))
        }
        Season.NONE -> Unit
    }
}

