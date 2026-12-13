package com.berkeozkul.babylog.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** Uygulama içi SpeechRecognizer: canlı metin, ses seviyesi; mümkünse cihazda (çevrimdışı) tanıma. Ses saklanmaz. */
private class AndroidSpeech(private val ctx: android.content.Context, private val deliver: (String?) -> Unit) : SpeechInput {
    override var listening by mutableStateOf(false)
    override var partial by mutableStateOf("")
    override var level by mutableStateOf(0f)
    override var denied by mutableStateOf(false)
    var askPermission: () -> Unit = {}
    private var rec: SpeechRecognizer? = null
    private var done = true
    private var cancelled = false

    fun hasPermission() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    override fun start() {
        if (listening) return
        if (!hasPermission()) { askPermission(); return }
        begin()
    }

    fun begin() {
        denied = false
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) { deliver(null); return }
        val r = if (android.os.Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx))
            SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx) else SpeechRecognizer.createSpeechRecognizer(ctx)
        rec = r
        partial = ""; level = 0f; done = false; cancelled = false; listening = true
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) denied = true
                finish(partial)
            }
            override fun onResults(results: Bundle?) {
                val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                finish(t ?: partial)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { partial = it }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
        try { r.startListening(intent) } catch (_: Exception) { finish("") }
    }

    private fun finish(text: String) {
        if (done) return
        done = true
        listening = false; level = 0f
        rec?.destroy(); rec = null
        if (!cancelled) deliver(text.trim().ifBlank { null })
    }

    override fun stop() {
        // stopListening sonucu onResults ile gelir; gelmezse kısmi metinle bitir.
        val r = rec ?: return
        try { r.stopListening() } catch (_: Exception) { finish(partial) }
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ finish(partial) }, 1500)
    }

    override fun cancel() { cancelled = true; finish("") }
}

@Composable
actual fun rememberSpeechInput(onResult: (String?) -> Unit): SpeechInput {
    val cb = rememberUpdatedState(onResult)
    val ctx = LocalContext.current
    val s = remember { AndroidSpeech(ctx) { cb.value(it) } }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) s.begin() else { s.denied = true; cb.value(null) }
    }
    s.askPermission = { perm.launch(Manifest.permission.RECORD_AUDIO) }
    DisposableEffect(Unit) { onDispose { s.cancel() } }
    return s
}
