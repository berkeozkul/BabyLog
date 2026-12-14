package com.berkeozkul.babylog.ui

import platform.UIKit.UIApplication
import platform.UIKit.alternateIconName
import platform.UIKit.setAlternateIconName
import platform.UIKit.supportsAlternateIcons

actual fun applyLauncherIcon(accent: AppAccent) {
    // Widget / Live Activity aksanı: App Group'a yaz, uygulama tarafı timeline'ları ve etkinliği yeniler.
    val group = platform.Foundation.NSUserDefaults(suiteName = "group.com.berkeozkul.babylog")
    if (group.stringForKey("widget_accent") != accent.name) {
        group.setObject(accent.name, forKey = "widget_accent")
        platform.Foundation.NSNotificationCenter.defaultCenter.postNotificationName("BabyLogAccentChanged", `object` = null)
    }
    val app = UIApplication.sharedApplication
    if (!app.supportsAlternateIcons) return
    val want = when (accent) { AppAccent.Green -> null; AppAccent.Blue -> "AppIconBlue"; AppAccent.Pink -> "AppIconPink" }
    if (app.alternateIconName == want) return
    app.setAlternateIconName(want, completionHandler = { _: platform.Foundation.NSError? -> })
}
