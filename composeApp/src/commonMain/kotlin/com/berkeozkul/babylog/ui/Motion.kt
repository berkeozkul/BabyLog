package com.berkeozkul.babylog.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/** Uygulama genelinde hareket sabitleri. */
object Motion {
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    const val SHORT = 150
    const val MEDIUM = 300
    const val PAGE = 300
    const val PROGRESS = 400
    const val DROP = 350
    const val LONG = 1200
    const val STAGGER = 150L

    val Rise = 12.dp
    val Drop = 24.dp
    val PageShift = 30.dp

    /** Sayfa geçişi: ileri giderken sağdan, geri giderken soldan, solarak. */
    fun <S> page(scope: AnimatedContentTransitionScope<S>, forward: Boolean, density: Density, reduce: Boolean): ContentTransform {
        if (reduce) return EnterTransition.None togetherWith ExitTransition.None
        val shift = with(density) { PageShift.roundToPx() }
        val dir = if (forward) 1 else -1
        return (slideInHorizontally(tween(PAGE, easing = Emphasized)) { dir * shift } + fadeIn(tween(PAGE))) togetherWith
            fadeOut(tween(SHORT))
    }
}

/** Sistemin "Hareketi azalt" / animasyonları kapat ayarı. */
@Composable
expect fun rememberReduceMotion(): Boolean
