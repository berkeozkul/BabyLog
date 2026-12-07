package com.berkeozkul.babylog.voice

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

@Composable
actual fun rememberSpeechInput(onResult: (String?) -> Unit): SpeechInput {
    val cb = rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val text = if (r.resultCode == Activity.RESULT_OK)
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() else null
        cb.value(text)
    }
    return remember(launcher) {
        object : SpeechInput {
            override val listening = false
            override val partial = ""
            override fun start() {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Örn. “kaka yaptı”, “120 ml mama”, “uyudu”")
                try { launcher.launch(intent) } catch (_: ActivityNotFoundException) { cb.value(null) }
            }
            override fun stop() {}
        }
    }
}
