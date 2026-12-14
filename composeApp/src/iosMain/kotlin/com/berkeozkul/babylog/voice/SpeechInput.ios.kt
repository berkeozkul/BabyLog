@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.berkeozkul.babylog.voice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionDuckOthers
import platform.AVFAudio.AVAudioSessionCategoryRecord
import platform.AVFAudio.AVAudioSessionModeMeasurement
import platform.AVFAudio.setActive
import platform.Foundation.NSLocale
import platform.Speech.SFSpeechAudioBufferRecognitionRequest
import platform.Speech.SFSpeechRecognitionTask
import platform.Speech.SFSpeechRecognizer
import platform.Speech.SFSpeechRecognizerAuthorizationStatus
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

private class IosSpeech(private val deliver: (String?) -> Unit) : SpeechInput {
    override var listening by mutableStateOf(false)
    override var partial by mutableStateOf("")
    override var level by mutableStateOf(0f)
    override var denied by mutableStateOf(false)
    private var cancelled = false
    private val scope = MainScope()
    private var engine: AVAudioEngine? = null
    private var request: SFSpeechAudioBufferRecognitionRequest? = null
    private var task: SFSpeechRecognitionTask? = null
    private var silence: Job? = null
    private var done = true

    override fun start() {
        if (listening) return
        SFSpeechRecognizer.requestAuthorization { status ->
            dispatch_async(dispatch_get_main_queue()) {
                if (status != SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusAuthorized) { denied = true; deliver(null); return@dispatch_async }
                AVAudioSession.sharedInstance().requestRecordPermission { ok ->
                    dispatch_async(dispatch_get_main_queue()) { if (ok) { denied = false; begin() } else { denied = true; deliver(null) } }
                }
            }
        }
    }

    private fun begin() {
        val recognizer = SFSpeechRecognizer(NSLocale(localeIdentifier = "tr-TR"))
        if (!recognizer.isAvailable()) { deliver(null); return }
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryRecord, AVAudioSessionModeMeasurement, AVAudioSessionCategoryOptionDuckOthers, null)
        session.setActive(true, null)
        // Ses cihazda yazıya çevrilir (destekleniyorsa sunucuya gönderilmez); ses kaydı saklanmaz.
        val req = SFSpeechAudioBufferRecognitionRequest().apply {
            shouldReportPartialResults = true
            // Tanıyıcıya uygulamanın sözcüklerini öğret: "çiş", "kaka" vb. daha doğru yazılır.
            contextualStrings = listOf("çiş", "kaka", "çiş kaka", "bez", "emzirme", "sol meme", "sağ meme", "mama", "formül", "anne sütü",
                "uyudu", "uyandı", "ateş", "süt sağma", "ek gıda", "buçukta")
            if (recognizer.supportsOnDeviceRecognition) requiresOnDeviceRecognition = true
        }
        val eng = AVAudioEngine()
        val input = eng.inputNode
        input.installTapOnBus(0u, 1024u, input.outputFormatForBus(0u)) { buffer, _ -> buffer?.let { req.appendAudioPCMBuffer(it) } }
        eng.prepare()
        if (!eng.startAndReturnError(null)) { input.removeTapOnBus(0u); deliver(null); return }
        engine = eng; request = req; partial = ""; done = false; cancelled = false; listening = true
        task = recognizer.recognitionTaskWithRequest(req) { result, error ->
            dispatch_async(dispatch_get_main_queue()) {
                if (result != null) {
                    partial = result.bestTranscription.formattedString
                    level = 0.4f + (partial.length % 5) * 0.12f
                    if (result.isFinal()) finish(partial) else armSilence(1_600)
                } else if (error != null) finish(partial)
            }
        }
        armSilence(7_000) // hiç konuşulmazsa kapat
    }

    private fun armSilence(ms: Long) {
        silence?.cancel()
        silence = scope.launch { delay(ms); finish(partial) }
    }

    private fun finish(text: String) {
        if (done) return
        done = true
        silence?.cancel()
        teardown()
        if (!cancelled) deliver(text.trim().ifBlank { null })
    }

    private fun teardown() {
        engine?.let { it.stop(); it.inputNode.removeTapOnBus(0u) }
        request?.endAudio()
        task?.cancel()
        engine = null; request = null; task = null
        listening = false
        AVAudioSession.sharedInstance().setActive(false, null)
    }

    override fun stop() { finish(partial) }
    override fun cancel() { cancelled = true; finish("") }
}

@Composable
actual fun rememberSpeechInput(onResult: (String?) -> Unit): SpeechInput {
    val cb = rememberUpdatedState(onResult)
    val s = remember { IosSpeech { cb.value(it) } }
    DisposableEffect(Unit) { onDispose { s.cancel() } }
    return s
}
