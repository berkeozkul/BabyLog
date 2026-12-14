package com.berkeozkul.babylog.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.ui.motion.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.sin

/** Hızlı ekle gridinden seçilen tür; açılan formun başlığı bunu bir kez alır (kutudan başlığa büyüme). */
internal object QuickPick {
    private var at = kotlin.time.TimeSource.Monotonic.markNow()
    var type: String? = null
        set(v) { field = v; at = kotlin.time.TimeSource.Monotonic.markNow() }
    /** Seçimden sonraki 2 sn içinde açılan ilk form alır; Nini'siz yollar (ör. foto) bayat bırakmaz. */
    fun take(): String? = type.takeIf { at.elapsedNow().inWholeMilliseconds < 2000 }.also { type = null }
}

internal fun quickMood(type: String) = when (type) {
    "SLEEP", "WAKE" -> NiniMood.SLEEPY
    "PUMP", "TEMP" -> NiniMood.THINKING
    "NOTE" -> NiniMood.TALKING
    else -> NiniMood.HAPPY
}

internal fun quickIcon(type: String) = when (type) {
    "SLEEP" -> BebekIcons.Sleep; "WAKE" -> BebekIcons.Wake; "NURSE" -> BebekIcons.Nurse
    "PUMP" -> BebekIcons.Pump; "FEED" -> BebekIcons.Formula; "FOOD" -> BebekIcons.Food
    "DIAPER" -> BebekIcons.Diaper; "TEMP" -> BebekIcons.Thermometer; "MED" -> BebekIcons.Pill
    "GROWTH" -> BebekIcons.Steps; "MEMORY" -> BebekIcons.Image; else -> BebekIcons.Doc
}

/**
 * Rozetli, hareketsiz Nini. [play] her arttığında türe özel ~600 ms tek seferlik mikro animasyon oynar.
 * Dekoratif: anlamı kutunun etiketi taşır.
 */
@Composable
internal fun QuickNini(type: String, size: Dp = 40.dp, play: Int = 0, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val p = remember { Animatable(0f) }
    LaunchedEffect(play) {
        if (play > 0 && !reduce) { p.snapTo(0f); p.animateTo(1f, tween(600)) }
    }
    val t = p.value
    val wave = sin(t * 2 * PI).toFloat() * (1f - t) // sönümlü tek salınım
    val bell = sin(t * PI).toFloat()                 // 0→1→0
    val primary = MaterialTheme.colorScheme.primary
    val c = LocalBebekColors.current
    val scale = size.value / 40f
    Box(modifier.size(size).clearAndSetSemantics {}) {
        Box(
            Modifier.size(size).graphicsLayer {
                if (t > 0f && t < 1f) when (type) {
                    "SLEEP", "WAKE" -> translationY = -3.dp.toPx() * scale * bell
                    "NURSE", "PUMP" -> rotationZ = 6f * wave
                    "FEED", "FOOD" -> { transformOrigin = TransformOrigin(0.5f, 1f); rotationZ = 10f * bell; rotationX = 0f }
                    "DIAPER" -> translationX = 3.dp.toPx() * scale * sin(t * 6 * PI).toFloat() * (1f - t)
                    "MED", "NOTE", "MEMORY" -> { transformOrigin = TransformOrigin(0.5f, 1f); rotationX = 18f * bell; translationY = 2.dp.toPx() * scale * bell }
                    "TEMP" -> translationX = 1.5.dp.toPx() * scale * sin(t * 16 * PI).toFloat()
                    "GROWTH" -> { transformOrigin = TransformOrigin(0.5f, 1f); scaleY = 1f + 0.08f * bell }
                }
            },
        ) { NiniOwl(size, quickMood(type), animate = false) }
        if ((type == "SLEEP" || type == "WAKE") && t > 0f && t < 1f) {
            Text(
                "z", fontSize = (11 * scale).sp, fontWeight = FontWeight.Bold, color = primary.copy(alpha = 0.6f * bell),
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp * scale, y = (-10).dp * scale * t),
            )
        }
        val badge = 22.dp * scale
        Box(
            Modifier.align(Alignment.BottomEnd).offset(x = 8.dp * scale, y = 4.dp * scale).size(badge)
                .background(c.surface, CircleShape).border(1.5.dp, primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) { BebekIcon(quickIcon(type), null, size = 14.dp * scale, tint = primary) }
    }
}

/** Form başlığında 60 dp Nini; kutudaki 40 dp'den büyüyerek gelir. */
@Composable
internal fun QuickNiniHeader(type: String) {
    val reduce = LocalReduceMotion.current
    val s = remember { Animatable(if (reduce) 1f else 40f / 60f) }
    LaunchedEffect(Unit) { if (!reduce) s.animateTo(1f, tween(320)) }
    QuickNini(type, 60.dp, modifier = Modifier.graphicsLayer {
        scaleX = s.value; scaleY = s.value; transformOrigin = TransformOrigin(0f, 0.5f)
    })
}
