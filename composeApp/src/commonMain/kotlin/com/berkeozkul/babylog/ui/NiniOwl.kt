package com.berkeozkul.babylog.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Nini'nin hâlleri. */
enum class NiniMood { HAPPY, TALKING, THINKING, SLEEPY }

/** Saat 22:00–06:00 arası Nini uykulu görünür. */
internal fun niniNight(hour: Int) = hour >= 22 || hour < 6

/**
 * Nini baykuş: tek renk gövde + yüz. Renk tema vurgusuna uyar.
 * Konuşurken ağız 2 kare, düşünürken baloncuklar sırayla, uykuluyken yavaş salınım.
 */
@Composable
internal fun NiniOwl(
    size: Dp,
    mood: NiniMood = NiniMood.HAPPY,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    face: Color = LocalBebekColors.current.surface,
    animate: Boolean = true,
    /** Değiştiğinde (ör. yeni ipucu) 2 kez ±8° sallanır. */
    wiggleKey: Any? = null,
) {
    val beak = Color(0xFFC98A3C)
    val t = rememberInfiniteTransition(label = "nini")
    val frame = t.animateFloat(0f, 1f, infiniteRepeatable(tween(if (mood == NiniMood.SLEEPY) 4000 else 900, easing = LinearEasing), RepeatMode.Restart), label = "f")
    val moving = animate && !com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current
    val f = if (moving) frame.value else 0f
    // Göz kırpma: 6 sn'de bir, ~120 ms.
    val blinkT = t.animateFloat(0f, 1f, infiniteRepeatable(tween(com.berkeozkul.babylog.ui.motion.Alive.NINI_BLINK_MS, easing = LinearEasing), RepeatMode.Restart), label = "blink")
    val closed = moving && blinkT.value > 0.98f
    Canvas(modifier.wiggleIf(wiggleKey).size(size).semantics { contentDescription = "Nini baykuş" }) {
        val s = this.size.width / 100f
        fun o(x: Float, y: Float) = Offset(x * s, y * s)
        val sway = if (mood == NiniMood.SLEEPY && moving) kotlin.math.sin(f * 2 * kotlin.math.PI).toFloat() * 4f else 0f
        rotate(sway, pivot = o(50f, 90f)) {
            // Gövde
            val body = Path().apply {
                moveTo(50 * s, 14 * s)
                cubicTo(30 * s, 14 * s, 16 * s, 27 * s, 16 * s, 48 * s)
                lineTo(16 * s, 66 * s)
                cubicTo(16 * s, 80 * s, 30 * s, 90 * s, 50 * s, 90 * s)
                cubicTo(70 * s, 90 * s, 84 * s, 80 * s, 84 * s, 66 * s)
                lineTo(84 * s, 48 * s)
                cubicTo(84 * s, 27 * s, 70 * s, 14 * s, 50 * s, 14 * s)
                close()
            }
            drawPath(body, color)
            // Kulak tüyleri
            drawLine(color, o(20f, 22f), o(30f, 32f), 9 * s, StrokeCap.Round)
            drawLine(color, o(80f, 22f), o(70f, 32f), 9 * s, StrokeCap.Round)
            // Karın
            drawOval(face.copy(alpha = .22f), o(32f, 59f), Size(36 * s, 26 * s))
            // Göz akları
            drawCircle(face, 13 * s, o(36f, 45f))
            drawCircle(face, 13 * s, o(64f, 45f))
            val eye = Stroke(3.4f * s, cap = StrokeCap.Round)
            when (mood) {
                NiniMood.HAPPY -> {
                    // gülen gözler (q6-7 12 0)
                    listOf(30f, 58f).forEach { x ->
                        drawPath(Path().apply { moveTo(x * s, 47 * s); quadraticTo((x + 6) * s, 40 * s, (x + 12) * s, 47 * s) }, color, style = eye)
                    }
                }
                NiniMood.SLEEPY -> {
                    listOf(30f, 58f).forEach { x ->
                        drawPath(Path().apply { moveTo(x * s, 45 * s); quadraticTo((x + 6) * s, 50 * s, (x + 12) * s, 45 * s) }, color, style = eye)
                    }
                }
                NiniMood.TALKING, NiniMood.THINKING -> if (closed) {
                    listOf(30f, 58f).forEach { x -> drawLine(color, o(x, 45f), o(x + 12f, 45f), 3.4f * s, StrokeCap.Round) }
                } else if (mood == NiniMood.TALKING) {
                    drawCircle(color, 5 * s, o(36f, 45f)); drawCircle(color, 5 * s, o(64f, 45f))
                    drawCircle(face, 1.6f * s, o(38f, 43f)); drawCircle(face, 1.6f * s, o(66f, 43f))
                } else {
                    drawCircle(color, 5 * s, o(38f, 41f)); drawCircle(color, 5 * s, o(66f, 41f))
                }
            }
            // Gaga (konuşurken 2 kare)
            val open = mood == NiniMood.TALKING && f > .5f
            drawPath(Path().apply {
                moveTo(46 * s, 56 * s); lineTo(50 * s, (if (open) 63f else 61f) * s); lineTo(54 * s, 56 * s); close()
            }, beak)
            if (mood == NiniMood.TALKING && open) drawLine(color, o(47f, 57f), o(53f, 57f), 1.2f * s)
        }
        when (mood) {
            NiniMood.THINKING -> {
                val step = if (moving) (f * 3).toInt() else 2
                if (step >= 0) drawCircle(color.copy(alpha = .5f), 4 * s, o(86f, 16f))
                if (step >= 1) drawCircle(color.copy(alpha = .35f), 5 * s, o(94f, 6f))
            }
            NiniMood.SLEEPY -> {
                // "z" harfi
                val z = Path().apply { moveTo(80 * s, 8 * s); lineTo(89 * s, 8 * s); lineTo(80 * s, 18 * s); lineTo(89 * s, 18 * s) }
                drawPath(z, color.copy(alpha = .6f), style = Stroke(2.4f * s, cap = StrokeCap.Round))
            }
            else -> Unit
        }
    }
}

private fun Modifier.wiggleIf(key: Any?): Modifier = with(com.berkeozkul.babylog.ui.motion.AliveMods) { wiggleOf(key) }
