package com.berkeozkul.babylog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ComposeUIViewController
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.data.DriverFactory
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.notify.Notifier
import com.berkeozkul.babylog.photo.PhotoPicker
import com.berkeozkul.babylog.sound.NoisePlayer
import com.berkeozkul.babylog.ui.BebekTheme
import kotlinx.coroutines.launch

private val repository by lazy { Repository(DriverFactory()) }

fun MainViewController() = ComposeUIViewController {
    var startupError by remember { mutableStateOf<String?>(null) }
    val repo = remember {
        runCatching { repository }
            .onFailure { startupError = it.message ?: it.toString() }
            .getOrNull()
    }

    if (repo == null || startupError != null) {
        BebekTheme {
            Surface(color = MaterialTheme.colorScheme.background) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = startupError ?: "Uygulama başlatılamadı.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    } else {
        val demoTab = remember {
            DemoArgs.seed?.let { seedDemo(repo, it == "dark") }
            DemoArgs.tab
        }
        App(
            repo, Notifier(), NoisePlayer(), PhotoPicker(), BackupIo(),
            initialTab = demoTab ?: Tab.TODAY,
            showSplash = demoTab == null,
        )
    }
}

/** Kilit ekranı / Dynamic Island düğmesi (LiveActivityIntent): uygulamayı açmadan işlemi yapar. */
fun performLiveAction(action: String, done: () -> Unit) {
    kotlinx.coroutines.MainScope().launch {
        runCatching { com.berkeozkul.babylog.live.LiveBackground.handle(repository, action.substringAfterLast('/')) }
        done()
    }
}
