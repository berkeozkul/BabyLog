package com.berkeozkul.babylog

import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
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
        intent?.data?.toString()?.takeIf { it.startsWith("babylog://") || it.startsWith("https://") }?.let { com.berkeozkul.babylog.live.DeepLinks.handle(it) }
    }

    override fun onStop() { super.onStop(); com.berkeozkul.babylog.security.AppLock.onBackground() }
    override fun onStart() { super.onStart(); com.berkeozkul.babylog.security.AppLock.onForeground() }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        com.berkeozkul.babylog.live.LiveStatus.appContext = applicationContext
        com.berkeozkul.babylog.sync.SyncWorker.schedule(applicationContext)
        // Aileden gelen kayıtlar da dahil, bugünkü kayıtlar değişince ana ekran widget'ını yenile.
        lifecycleScope.launch {
            AppGraph.repository(applicationContext).eventsForDay(com.berkeozkul.babylog.data.Repository.today()).collect {
                runCatching { com.berkeozkul.babylog.widget.BebekWidgetProvider.updateAll(applicationContext) }
            }
        }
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
