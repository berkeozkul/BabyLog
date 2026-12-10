package com.berkeozkul.babylog.ui

import platform.UIKit.UIApplication
import platform.UIKit.alternateIconName
import platform.UIKit.setAlternateIconName
import platform.UIKit.supportsAlternateIcons

actual fun applyLauncherIcon(accent: AppAccent) {
    val app = UIApplication.sharedApplication
    if (!app.supportsAlternateIcons) return
    val want = when (accent) { AppAccent.Green -> null; AppAccent.Blue -> "AppIconBlue"; AppAccent.Pink -> "AppIconPink" }
    if (app.alternateIconName == want) return
    app.setAlternateIconName(want, completionHandler = { _: platform.Foundation.NSError? -> })
}
