package com.bebektakip.app.ui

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
import bebektakip.composeapp.generated.resources.Res
import bebektakip.composeapp.generated.resources.babylog_splash_logo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

private val SplashGreen = Color(0xFF3A594A)
private val SplashCream = Color(0xFFF3EEE5)
private val SplashFace = Color(0xFF2E6F68)
private val SplashPopEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val SplashCradleEasing = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)
private val SplashViewport = 270.dp
private val SplashArtwork = 218.734.dp

@Composable
fun BrandSplashScreen(modifier: Modifier = Modifier) {
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.94f) }
    val rotation = remember { Animatable(0f) }
    val firstZ = remember { Animatable(0f) }
    val secondZ = remember { Animatable(0f) }
    val nameAlpha = remember { Animatable(0f) }
    val nameOffset = remember { Animatable(8f) }

    LaunchedEffect(Unit) {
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
            delay(2112)
            firstZ.animateTo(1f, tween(1088))
        }
        launch {
            delay(2362)
            secondZ.animateTo(1f, tween(838))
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
            .background(SplashGreen)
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
                        painter = painterResource(Res.drawable.babylog_splash_logo),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillBounds,
                    )
                }
                FloatingZ("z", firstZ.value, 0.294f, 17.1f, Modifier.offset(x = 176.dp, y = 94.dp))
                FloatingZ("z", secondZ.value, 0.382f, 12f, Modifier.offset(x = 189.dp, y = 74.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Baby") }
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal)) { append("Log") }
                },
                color = SplashCream,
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

@Composable
private fun FloatingZ(text: String, progress: Float, peakAt: Float, fontSize: Float, modifier: Modifier = Modifier) {
    val alpha = when {
        progress <= 0f -> 0f
        progress < peakAt -> progress / peakAt
        else -> (1f - progress) / (1f - peakAt)
    }.coerceIn(0f, 1f)
    Text(
        text = text,
        color = SplashFace,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            translationX = progress * 12.8.dp.toPx()
            translationY = progress * -25.6.dp.toPx()
            scaleX = 0.6f + progress * 0.4f
            scaleY = 0.6f + progress * 0.4f
        },
    )
}

