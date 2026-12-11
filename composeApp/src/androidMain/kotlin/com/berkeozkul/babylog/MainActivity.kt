package com.berkeozkul.babylog

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.notify.Notifier
import com.berkeozkul.babylog.photo.PhotoPicker
import com.berkeozkul.babylog.sound.NoisePlayer

class MainActivity : androidx.fragment.app.FragmentActivity() {
    companion object { const val EXTRA_ACTION = "babylog_action" }

    private fun handle(intent: android.content.Intent?) {
        intent?.getStringExtra(EXTRA_ACTION)?.let { com.berkeozkul.babylog.live.DeepLinks.handle(it) }
        intent?.data?.toString()?.takeIf { it.startsWith("babylog://") }?.let { com.berkeozkul.babylog.live.DeepLinks.handle(it) }
    }

    override fun onStop() { super.onStop(); com.berkeozkul.babylog.security.AppLock.onBackground() }
    override fun onStart() { super.onStart(); com.berkeozkul.babylog.security.AppLock.onForeground() }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Kayıtlı uygulama rengine göre pencere zemini; böylece açılışta başka renk görünmez.
        setTheme(com.berkeozkul.babylog.ui.accentThemeRes(com.berkeozkul.babylog.ui.savedAccent(this)))
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        com.berkeozkul.babylog.live.LiveStatus.appContext = applicationContext
        com.berkeozkul.babylog.security.Biometric.activity = java.lang.ref.WeakReference(this)
        handle(intent)
        val photoPicker = PhotoPicker(this)
        val backupIo = BackupIo(this)
        setContent {
            App(
                AppGraph.repository(this),
                Notifier(this),
                NoisePlayer(applicationContext),
                photoPicker,
                backupIo
            )
        }
    }
}
