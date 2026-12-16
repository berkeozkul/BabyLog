package com.berkeozkul.babylog.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Sick
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import babylog.composeapp.generated.resources.Res
import babylog.composeapp.generated.resources.source_sans_3_bold
import babylog.composeapp.generated.resources.source_sans_3_medium
import babylog.composeapp.generated.resources.source_sans_3_regular
import babylog.composeapp.generated.resources.source_sans_3_semibold
import org.jetbrains.compose.resources.Font

/** BabyLog tasarım dili: sıcak pastel tonlar, bol yuvarlak köşe. */
object BebekColors {
    // Sıcak, editoryal palet
    val Lilac = Color(0xFF789182)
    val LilacDeep = Color(0xFF405D4E)
    val Peach = Color(0xFFD18A6D)
    val Mint = Color(0xFF87A997)
    val Cream = Color(0xFFF5F2EA)
    val Night = Color(0xFF1C211E)
    val NightCard = Color(0xFF272D29)

    // Kayıt tipi renkleri (açık tema pastel kutu + koyu vurgu)
    val WakeBg = Color(0xFFF3E9CC)
    val WakeFg = Color(0xFF7D6527)
    val SleepBg = Color(0xFFDDE7E0)
    val SleepFg = Color(0xFF405D4E)
    val FeedBg = Color(0xFFF2DED4)
    val FeedFg = Color(0xFF9A4F35)
    val DiaperBg = Color(0xFFDCE9E4)
    val DiaperFg = Color(0xFF3F7463)
    val NurseBg = Color(0xFFF0DFDF)
    val NurseFg = Color(0xFF98565D)

    val Success = Color(0xFF4CAF8C)
    val Danger = Color(0xFFE57373)
}

data class EventStyle(val icon: ImageVector, val label: String, val bg: Color, val fg: Color)

fun eventStyle(type: String): EventStyle = when (type) {
    "WAKE" -> EventStyle(BtIcons.Uyandi, "Uyandı", BebekColors.WakeBg, BebekColors.WakeFg)
    "SLEEP" -> EventStyle(LineIcons.Sleep, "Uyudu", BebekColors.SleepBg, BebekColors.SleepFg)
    "NURSE" -> EventStyle(LineIcons.Nurse, "Emzirme", BebekColors.NurseBg, BebekColors.NurseFg)
    "FEED" -> EventStyle(LineIcons.Formula, "Süt", BebekColors.FeedBg, BebekColors.FeedFg)
    "DIAPER" -> EventStyle(LineIcons.Diaper, "Bez", BebekColors.DiaperBg, BebekColors.DiaperFg)
    "FOOD" -> EventStyle(LineIcons.Food, "Ek Gıda", BebekColors.WakeBg, BebekColors.WakeFg)
    "TEMP" -> EventStyle(LineIcons.Thermometer, "Ateş", Color(0xFFFDE3E3), BebekColors.Danger)
    "MED" -> EventStyle(LineIcons.Pill, "İlaç", Color(0xFFE3EEFD), Color(0xFF3F6DB0))
    "SYMPTOM" -> EventStyle(LineIcons.Thermometer, "Belirti", Color(0xFFFDEEDD), Color(0xFFC2772E))
    "PUMP" -> EventStyle(LineIcons.Nurse, "Sağma", BebekColors.NurseBg, BebekColors.NurseFg)
    "MOOD" -> EventStyle(LineIcons.Nurse, "Ruh hali", BebekColors.NurseBg, BebekColors.NurseFg)
    "WATER" -> EventStyle(LineIcons.Water, "Su", BebekColors.DiaperBg, BebekColors.DiaperFg)
    "MOMSLEEP" -> EventStyle(LineIcons.Sleep, "Anne uykusu", BebekColors.SleepBg, BebekColors.SleepFg)
    "PERIOD" -> EventStyle(LineIcons.Calendar, "Döngü", BebekColors.NurseBg, BebekColors.NurseFg)
    "BATH" -> EventStyle(LineIcons.Water, "Banyo", BebekColors.DiaperBg, BebekColors.DiaperFg)
    "TUMMY" -> EventStyle(LineIcons.Report, "Karın üstü", BebekColors.WakeBg, BebekColors.WakeFg)
    "SIZE" -> EventStyle(Icons.Filled.Checkroom, "Beden", BebekColors.WakeBg, BebekColors.WakeFg)
    else -> EventStyle(LineIcons.Report, type, BebekColors.SleepBg, BebekColors.SleepFg)
}

/** Başlıklarda kullanılan ana degrade. */
val HeaderGradient: Brush
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = SolidColor(LocalAppAccent.current.logo)

private val LightColors = lightColorScheme(
    primary = BebekLightColors.action,
    onPrimary = BebekLightColors.actionContent,
    primaryContainer = BebekLightColors.actionContainer,
    onPrimaryContainer = BebekPrimitives.Teal700,
    secondary = BebekPrimitives.Nurse,
    secondaryContainer = BebekColors.NurseBg,
    onSecondaryContainer = BebekPrimitives.Nurse,
    tertiary = BebekPrimitives.Sleep,
    tertiaryContainer = BebekColors.SleepBg,
    onTertiaryContainer = BebekPrimitives.Sleep,
    background = BebekLightColors.background,
    onBackground = BebekLightColors.textStrong,
    surface = BebekLightColors.surface,
    onSurface = BebekLightColors.textStrong,
    surfaceVariant = BebekLightColors.surfaceSubtle,
    onSurfaceVariant = BebekLightColors.textMuted,
    error = BebekLightColors.error,
    outline = BebekLightColors.border,
)


private val BebekShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(BebekRadius.small),
    medium = RoundedCornerShape(BebekRadius.control),
    large = RoundedCornerShape(BebekRadius.card),
    extraLarge = RoundedCornerShape(BebekRadius.modal),
)

@Composable
internal fun sourceSans(): FontFamily = FontFamily(
    Font(Res.font.source_sans_3_regular, FontWeight.Normal),
    Font(Res.font.source_sans_3_medium, FontWeight.Medium),
    Font(Res.font.source_sans_3_semibold, FontWeight.SemiBold),
    Font(Res.font.source_sans_3_bold, FontWeight.Bold),
)

@Composable
private fun bebekTypography(): Typography {
    val sourceSans = sourceSans()
    fun style(
        weight: FontWeight,
        size: Int,
        lineHeight: Int,
        letterSpacing: Float = 0f,
    ) = TextStyle(
        fontFamily = sourceSans,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = letterSpacing.sp,
    )
    return Typography(
        displaySmall = style(FontWeight.SemiBold, 36, 40, -0.5f),
        headlineLarge = style(FontWeight.SemiBold, 28, 34, -0.3f),
        headlineMedium = style(FontWeight.SemiBold, 26, 32),
        headlineSmall = style(FontWeight.SemiBold, 20, 26),
        titleLarge = style(FontWeight.SemiBold, 18, 24),
        titleMedium = style(FontWeight.SemiBold, 16, 22),
        titleSmall = style(FontWeight.SemiBold, 14, 20),
        bodyLarge = style(FontWeight.Normal, 16, 23),
        bodyMedium = style(FontWeight.Normal, 14, 20),
        bodySmall = style(FontWeight.Normal, 12, 17),
        labelLarge = style(FontWeight.SemiBold, 14, 20),
        labelMedium = style(FontWeight.Medium, 12, 16),
    )
}

@Composable
fun AppTheme(accent: AppAccent = AppAccent.Green, content: @Composable () -> Unit) {
    // Bebek değişince tema rengi 400 ms'de geçer.
    val ms = if (com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current) 0 else com.berkeozkul.babylog.ui.motion.Alive2.THEME_MS
    @Composable fun anim(c: androidx.compose.ui.graphics.Color, l: String) = androidx.compose.animation.animateColorAsState(c, androidx.compose.animation.core.tween(ms), label = l).value
    val primary = anim(accent.primary, "p"); val onPrimary = anim(accent.onPrimary, "op")
    val container = anim(accent.primaryContainer, "pc"); val onContainer = anim(accent.onPrimaryContainer, "opc")
    val scheme = LightColors.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
    )
    val colors = BebekLightColors.copy(
        action = primary,
        actionContainer = container,
        actionContent = onPrimary,
    )
    CompositionLocalProvider(LocalBebekColors provides colors, LocalAppAccent provides accent) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = BebekShapes,
            typography = bebekTypography(),
            content = content
        )
    }
}
