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
import com.berkeozkul.babylog.ui.AppTheme
import kotlinx.coroutines.launch

internal val repository by lazy { Repository(DriverFactory()) }

private val lifecycleObservers by lazy {
    val nc = platform.Foundation.NSNotificationCenter.defaultCenter
    listOf(
        nc.addObserverForName(platform.UIKit.UIApplicationDidEnterBackgroundNotification, null, null) { _ -> com.berkeozkul.babylog.security.AppLock.onBackground() },
        nc.addObserverForName(platform.UIKit.UIApplicationWillEnterForegroundNotification, null, null) { _ -> com.berkeozkul.babylog.security.AppLock.onForeground() },
    )
}

fun MainViewController() = ComposeUIViewController {
    remember { lifecycleObservers }
    var startupError by remember { mutableStateOf<String?>(null) }
    val repo = remember {
        runCatching { repository }
            .onFailure { startupError = it.message ?: it.toString() }
            .getOrNull()
    }

    // Widget aile akışı: "ben" kim? (kendi kayıtlarım aile akışında gösterilmez)
    androidx.compose.runtime.LaunchedEffect(repo) {
        val me = repo?.getSetting("sync_display_name").orEmpty()
        platform.Foundation.NSUserDefaults(suiteName = "group.com.berkeozkul.babylog").setObject(me, forKey = "widget_me")
    }
    if (repo == null || startupError != null) {
        AppTheme {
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
        val act = action.substringAfterLast('/')
        val group = platform.Foundation.NSUserDefaults(suiteName = "group.com.berkeozkul.babylog")
        when (act) {
            // Ana ekran hızlı kayıt widget'ı: kayıt + "Geri al" için son kimlik App Group'ta.
            "w_feed", "w_diaper" -> runCatching {
                val id = repository.addEventReturningId(if (act == "w_feed") "FEED" else "DIAPER", null)
                group.setObject("$id", forKey = "widget_undo_id")
                group.setObject(if (act == "w_feed") "Mama" else "Bez", forKey = "widget_undo_label")
            }
            "w_undo" -> runCatching {
                group.stringForKey("widget_undo_id")?.toLongOrNull()?.let { repository.deleteEvent(it) }
                group.removeObjectForKey("widget_undo_id")
            }
            else -> {
                if (act == "sleep" || act == "wake") group.removeObjectForKey("widget_undo_id")
                runCatching { com.berkeozkul.babylog.live.LiveBackground.handle(repository, act) }
            }
        }
        done()
    }
}
