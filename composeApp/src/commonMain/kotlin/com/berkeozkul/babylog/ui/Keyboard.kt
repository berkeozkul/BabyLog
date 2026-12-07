package com.berkeozkul.babylog.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * Boş bir yere dokununca klavyeyi kapatır. Dokunuşu tüketmez; düğmeler ve metin alanları
 * çalışmaya devam eder (alt öğe dokunuşu zaten tüketmişse odak yine de kalır).
 */
@Composable
fun Modifier.dismissKeyboardOnTap(): Modifier {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return this.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            val up = waitForUpOrCancellation(PointerEventPass.Final)
            if (up != null && !up.isConsumed) {
                keyboard?.hide()
                focus.clearFocus()
            }
        }
    }
}

/** Ekran ya da sayfa değişince açık klavyeyi kapatır. */
@Composable
fun HideKeyboardOn(vararg keys: Any?) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    androidx.compose.runtime.LaunchedEffect(*keys) {
        keyboard?.hide()
        focus.clearFocus()
    }
}
