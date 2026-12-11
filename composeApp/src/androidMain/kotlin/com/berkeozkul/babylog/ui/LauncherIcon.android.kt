package com.berkeozkul.babylog.ui

import android.content.ComponentName
import android.content.pm.PackageManager

/** Aksana göre pencere teması (açılış ekranı rengi). */
fun accentThemeRes(accent: AppAccent): Int = when (accent) {
    AppAccent.Green -> com.berkeozkul.babylog.R.style.Theme_BabyLog
    AppAccent.Blue -> com.berkeozkul.babylog.R.style.Theme_BabyLog_Blue
    AppAccent.Pink -> com.berkeozkul.babylog.R.style.Theme_BabyLog_Pink
}

/** Uygulama açılırken (veritabanından önce) okunabilsin diye aksan ayrıca burada tutulur. */
fun savedAccent(context: android.content.Context): AppAccent =
    context.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE).getString("accent", null)
        ?.let { v -> AppAccent.entries.firstOrNull { it.name == v } } ?: AppAccent.Green

actual fun applyLauncherIcon(accent: AppAccent) {
    val context = com.berkeozkul.babylog.live.LiveStatus.appContext ?: return
    context.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE).edit().putString("accent", accent.name).apply()
    // Android 13+: sistem açılış ekranı bir sonraki açılışta bu renkte gelir.
    if (android.os.Build.VERSION.SDK_INT >= 33) {
        com.berkeozkul.babylog.security.Biometric.activity?.get()?.let { a ->
            runCatching { a.splashScreen.setSplashScreenTheme(accentThemeRes(accent)) }
        }
    }
    val pm = context.packageManager
    AppAccent.entries.forEach { a ->
        val component = ComponentName(context.packageName, "com.berkeozkul.babylog.Launcher${a.name}")
        val want = if (a == accent) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        val now = pm.getComponentEnabledSetting(component)
        val effective = if (now == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) {
            if (a == AppAccent.Green) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        } else now
        if (effective != want) runCatching { pm.setComponentEnabledSetting(component, want, PackageManager.DONT_KILL_APP) }
    }
}
