package com.berkeozkul.babylog.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter

/** Telefonun açılış ekranı zemini (Android ve iOS aynı). */
internal val SplashStart = Color(0xFFF7F5F0)
private val SplashPopEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val SplashCradleEasing = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)
private val SplashViewport = 270.dp
private val SplashArtwork = 218.734.dp

@Composable
fun BrandSplashScreen(modifier: Modifier = Modifier) {
    // Zemin aksanın logo rengi (Yeşil'de marka yeşili), logo ve yazı krem.
    // Telefonun açılış ekranı (krem, logosuz) ile aynı renkten başlayıp seçilen renge yumuşakça geçer.
    val groundAnim = remember { androidx.compose.animation.Animatable(SplashStart) }
    val target = LocalAppAccent.current.logo
    LaunchedEffect(target) { groundAnim.animateTo(target, tween(500, easing = SplashPopEasing)) }
    val ground = groundAnim.value
    val logo = Color(0xFFF3EEE5)
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.94f) }
    val rotation = remember { Animatable(0f) }
    val nameAlpha = remember { Animatable(0f) }
    val nameOffset = remember { Animatable(8f) }
    val clock = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { clock.animateTo(3200f, tween(3200, easing = androidx.compose.animation.core.LinearEasing)) }
        launch { logoAlpha.animateTo(1f, tween(700, easing = SplashPopEasing)) }
        launch { logoScale.animateTo(1f, tween(700, easing = SplashPopEasing)) }
        launch {
            delay(200)
            rotation.animateTo(
                0f,
                keyframes {
                    durationMillis = 2600
                    7f at 364 using SplashCradleEasing
                    -5.5f at 832 using SplashCradleEasing
                    3.5f at 1300 using SplashCradleEasing
                    -2f at 1768 using SplashCradleEasing
                    0.8f at 2184 using SplashCradleEasing
                    0f at 2600 using SplashCradleEasing
                },
            )
        }
        launch {
            delay(2300)
            launch { nameAlpha.animateTo(1f, tween(420, easing = SplashPopEasing)) }
            nameOffset.animateTo(0f, tween(420, easing = SplashPopEasing))
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ground)
            .semantics { contentDescription = "BabyLog açılıyor" },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(SplashViewport)) {
                Box(
                    Modifier
                        .size(SplashArtwork)
                        .align(Alignment.Center)
                        .alpha(logoAlpha.value)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            rotationZ = rotation.value
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.918f)
                        },
                ) {
                    Image(
                        painter = rememberVectorPainter(BabyLogLogo),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(logo),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillBounds,
                    )
                    AwakeFace(clock.value, logo, ground)
                }
                FloatingZ("z", clock.value / 3200f, 17.1f, logo, Modifier.offset(x = 176.dp, y = 94.dp))
                FloatingZ("z", (clock.value - 250f) / 3200f, 12f, logo, Modifier.offset(x = 189.dp, y = 74.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Baby") }
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal)) { append("Log") }
                },
                color = logo,
                fontSize = 34.sp,
                lineHeight = 34.sp,
                letterSpacing = (-0.68).sp,
                modifier = Modifier.graphicsLayer {
                    alpha = nameAlpha.value
                    translationY = nameOffset.value.dp.toPx()
                },
            )
        }
    }
}

/** Open eyes + smile drawn over the sleeping logo; blinks once, then fades so the baby "falls asleep". */
@Composable
private fun AwakeFace(ms: Float, ink: Color, ground: Color) {
    val p = ms / 3200f
    val alpha = when { p <= 0.58f -> 1f; p >= 0.64f -> 0f; else -> 1f - (p - 0.58f) / 0.06f }
    val blink = when {
        p < 0.30f || p >= 0.38f -> 1f
        p < 0.34f -> 1f - 0.9f * (p - 0.30f) / 0.04f
        else -> 0.1f + 0.9f * (p - 0.34f) / 0.04f
    }
    if (alpha <= 0f) return
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }) {
        val k = size.width / 512f
        fun o(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(x * k, y * k)
        fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float) =
            drawOval(ink, o(cx - rx, cy - ry), androidx.compose.ui.geometry.Size(2 * rx * k, 2 * ry * k))
        ellipse(220f, 280f, 27f, 19f); ellipse(292f, 243f, 25f, 17f); ellipse(278f, 289f, 22f, 15f)
        listOf(219f to 277f, 291f to 241f).forEach { (cx, cy) ->
            val r = 7.5f * k
            drawOval(ground, androidx.compose.ui.geometry.Offset(cx * k - r, cy * k - r * blink), androidx.compose.ui.geometry.Size(2 * r, 2 * r * blink))
        }
        val smile = androidx.compose.ui.graphics.Path().apply { moveTo(262f * k, 283f * k); quadraticTo(278f * k, 301f * k, 295f * k, 282f * k) }
        drawPath(smile, ground, style = androidx.compose.ui.graphics.drawscope.Stroke(7f * k, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
}

@Composable
private fun FloatingZ(text: String, p: Float, fontSize: Float, color: Color, modifier: Modifier = Modifier) {
    // Design keyframes: hidden until 66%, fully visible at 76%, faded out at 100% while drifting up-right.
    val alpha = when {
        p < 0.66f -> 0f
        p < 0.76f -> (p - 0.66f) / 0.10f
        else -> (1f - p) / 0.24f
    }.coerceIn(0f, 1f)
    val q = p.coerceIn(0f, 1f)
    Text(
        text = text,
        color = color,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            translationX = q * 12.8.dp.toPx()
            translationY = q * -25.6.dp.toPx()
            scaleX = 0.6f + q * 0.4f
            scaleY = 0.6f + q * 0.4f
        },
    )
}
