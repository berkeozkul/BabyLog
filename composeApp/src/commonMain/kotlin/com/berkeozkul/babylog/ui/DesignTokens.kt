package com.berkeozkul.babylog.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Layer 1 — raw values. UI components should use semantic or component tokens. */
object BebekPrimitives {
    val Warm0 = Color(0xFFFFFCF7)
    val Warm50 = Color(0xFFF7F5F0)
    val Warm100 = Color(0xFFF0EEE8)
    val Warm200 = Color(0xFFD8DCD5)
    val Ink900 = Color(0xFF202522)
    val Ink600 = Color(0xFF5D655F)
    val Teal700 = Color(0xFF173F3B)
    val Teal600 = Color(0xFF2E6F68)
    val Teal100 = Color(0xFFD5E7E2)
    val Red600 = Color(0xFFB94743)
    val Amber700 = Color(0xFFA15C18)
    val Green700 = Color(0xFF397257)

    val Night950 = Color(0xFF0B0F10)
    val Night900 = Color(0xFF121819)
    val Night800 = Color(0xFF192122)
    val Night700 = Color(0xFF20292A)
    val Night600 = Color(0xFF34403D)
    val NightText = Color(0xFFE7ECE8)
    val NightMuted = Color(0xFFA9B3AD)
    val NightTeal = Color(0xFF79B7AD)
    val NightTealContainer = Color(0xFF24443F)
    val NightTealInk = Color(0xFF0B2622)
    val NightError = Color(0xFFF08A85)
    val NightWarning = Color(0xFFE5A45F)
    val NightSuccess = Color(0xFF79B894)

    val Sleep = Color(0xFF4A5A8C)
    val Nurse = Color(0xFF7D4A6E)
    val Feed = Color(0xFF9A6A1E)
    val Diaper = Color(0xFF6B6F3A)
    val Health = Color(0xFFA24A3A)
}

/** Layer 2 — meaning. Theme switching changes aliases, not components. */
@Immutable
data class BebekSemanticColors(
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val textStrong: Color,
    val textMuted: Color,
    val action: Color,
    val actionContainer: Color,
    val actionContent: Color,
    val error: Color,
    val warning: Color,
    val success: Color,
    val sleep: Color = BebekPrimitives.Sleep,
    val nurse: Color = BebekPrimitives.Nurse,
    val feed: Color = BebekPrimitives.Feed,
    val diaper: Color = BebekPrimitives.Diaper,
    val health: Color = BebekPrimitives.Health,
    val chartBandOuter: Color = Color(0xFFEDF1EE),
    val chartBandInner: Color = Color(0xFFDDE8E3),
    val chartMedian: Color = Color(0xFF7E928B),
    val warningContainer: Color = Color(0xFFFBEBD7),
    val successContainer: Color = Color(0xFFE3EEE7),
)

val BebekLightColors = BebekSemanticColors(
    background = BebekPrimitives.Warm50,
    surface = BebekPrimitives.Warm0,
    surfaceRaised = BebekPrimitives.Warm0,
    surfaceSubtle = BebekPrimitives.Warm100,
    border = BebekPrimitives.Warm200,
    textStrong = BebekPrimitives.Ink900,
    textMuted = BebekPrimitives.Ink600,
    action = BebekPrimitives.Teal600,
    actionContainer = BebekPrimitives.Teal100,
    actionContent = Color.White,
    error = BebekPrimitives.Red600,
    warning = BebekPrimitives.Amber700,
    success = BebekPrimitives.Green700,
)

val BebekDarkColors = BebekSemanticColors(
    background = BebekPrimitives.Night950,
    surface = BebekPrimitives.Night900,
    surfaceRaised = BebekPrimitives.Night800,
    surfaceSubtle = BebekPrimitives.Night700,
    border = BebekPrimitives.Night600,
    textStrong = BebekPrimitives.NightText,
    textMuted = BebekPrimitives.NightMuted,
    action = BebekPrimitives.NightTeal,
    actionContainer = BebekPrimitives.NightTealContainer,
    actionContent = BebekPrimitives.NightTealInk,
    error = BebekPrimitives.NightError,
    warning = BebekPrimitives.NightWarning,
    success = BebekPrimitives.NightSuccess,
    sleep = Color(0xFF9FAEDC),
    nurse = Color(0xFFD0A0C4),
    feed = Color(0xFFD9B06A),
    diaper = Color(0xFFB7BC84),
    health = Color(0xFFE59A8B),
    chartBandOuter = Color(0xFF172021),
    chartBandInner = Color(0xFF1F2E2C),
    chartMedian = Color(0xFF7F8C86),
    warningContainer = Color(0xFF2E2418),
    successContainer = Color(0xFF1B2B22),
)

val LocalBebekColors = staticCompositionLocalOf { BebekLightColors }

object BebekSpacing {
    val x1 = 4.dp
    val x2 = 8.dp
    val x3 = 12.dp
    val x4 = 16.dp
    val x5 = 20.dp
    val x6 = 24.dp
    val x8 = 32.dp
    val x10 = 40.dp
}

object BebekRadius {
    val small = 6.dp
    val control = 10.dp
    val card = 14.dp
    val modal = 14.dp
    val pill = 999.dp
}

object BebekMotion {
    const val fast = 150
    const val normal = 200
    const val slow = 300
}

/** Layer 3 — component contracts. */
object BebekComponentTokens {
    val controlHeight = 48.dp
    val primaryActionHeight = 52.dp
    val listRowHeight = 56.dp
    val minimumTouchTarget = 48.dp
    val controlRadius = BebekRadius.control
    val cardRadius = BebekRadius.card
    val pageHorizontalPadding = BebekSpacing.x5
    val cardPadding = BebekSpacing.x4
}
