package com.berkeozkul.babylog.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.berkeozkul.babylog.data.DriverFactory
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.notify.Notifier

/** Üç aksan (Yeşil / Mavi / Pembe) için Bugün, Sağlık ve Onboarding önizlemeleri. */
class AccentProvider : PreviewParameterProvider<AppAccent> {
    override val values = AppAccent.entries.asSequence()
}

private fun previewBaby(accent: AppAccent) = Baby(
    id = 1, name = "Defne", birthDate = "2026-09-01",
    gender = when (accent) { AppAccent.Blue -> "BOY"; AppAccent.Pink -> "GIRL"; AppAccent.Green -> null },
)

@Composable
private fun previewRepo(): Repository {
    val context = LocalContext.current
    return remember { Repository(DriverFactory(context)) }
}

@Preview(name = "Bugün", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun TodayAccentPreview(@PreviewParameter(AccentProvider::class) accent: AppAccent) {
    val context = LocalContext.current
    AppTheme(accent) { TodayDayScreen(previewRepo(), previewBaby(accent), remember { Notifier(context) }) }
}

@Preview(name = "Sağlık", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun HealthAccentPreview(@PreviewParameter(AccentProvider::class) accent: AppAccent) {
    AppTheme(accent) { HealthHome(previewRepo(), previewBaby(accent), Modifier, onNavigate = {}) }
}

@Preview(name = "Onboarding", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun OnboardingAccentPreview(@PreviewParameter(AccentProvider::class) accent: AppAccent) {
    AppTheme(accent) { OnboardingScreen(previewRepo(), onComplete = {}) }
}

@Preview(name = "Uygulama rengi satırı", widthDp = 390, showBackground = true)
@Composable
fun AccentPickerPreview(@PreviewParameter(AccentProvider::class) accent: AppAccent) {
    val gender = previewBaby(accent).gender ?: "GIRL"
    AppTheme(accent) { AccentPicker(accentsFor(gender), accent) {} }
}
