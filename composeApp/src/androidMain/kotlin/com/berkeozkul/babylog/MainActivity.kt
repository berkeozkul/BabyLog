package com.berkeozkul.babylog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.notify.Notifier
import com.berkeozkul.babylog.photo.PhotoPicker
import com.berkeozkul.babylog.sound.NoisePlayer

class MainActivity : ComponentActivity() {
    companion object { const val EXTRA_ACTION = "babylog_action" }

    private fun handle(intent: android.content.Intent?) {
        intent?.getStringExtra(EXTRA_ACTION)?.let { com.berkeozkul.babylog.live.DeepLinks.handle(it) }
        intent?.data?.toString()?.takeIf { it.startsWith("babylog://") }?.let { com.berkeozkul.babylog.live.DeepLinks.handle(it) }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        com.berkeozkul.babylog.live.LiveStatus.appContext = applicationContext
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
