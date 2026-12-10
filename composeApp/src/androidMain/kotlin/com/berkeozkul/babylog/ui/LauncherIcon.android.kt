package com.berkeozkul.babylog.ui

import android.content.ComponentName
import android.content.pm.PackageManager

actual fun applyLauncherIcon(accent: AppAccent) {
    val context = com.berkeozkul.babylog.live.LiveStatus.appContext ?: return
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
