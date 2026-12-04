package com.bebektakip.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bebektakip.app.data.BackupIo
import com.bebektakip.app.notify.Notifier
import com.bebektakip.app.photo.PhotoPicker
import com.bebektakip.app.sound.NoisePlayer

class MainActivity : ComponentActivity() {
    companion object { const val EXTRA_ACTION = "babylog_action" }

    private fun handle(intent: android.content.Intent?) {
        intent?.getStringExtra(EXTRA_ACTION)?.let { com.bebektakip.app.live.DeepLinks.handle(it) }
        intent?.data?.toString()?.takeIf { it.startsWith("babylog://") }?.let { com.bebektakip.app.live.DeepLinks.handle(it) }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        com.bebektakip.app.live.LiveStatus.appContext = applicationContext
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
