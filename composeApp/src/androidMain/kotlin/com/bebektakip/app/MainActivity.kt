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
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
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
