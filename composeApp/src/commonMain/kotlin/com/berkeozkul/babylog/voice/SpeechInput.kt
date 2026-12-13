package com.berkeozkul.babylog.voice

import androidx.compose.runtime.Composable

/**
 * Cihazda Türkçe konuşma tanıma (Android SpeechRecognizer, iOS SFSpeechRecognizer).
 * Ses kaydı saklanmaz; yalnızca yazıya çevrilen metin uygulamaya gelir.
 * [start] dinlemeyi açar; [stop] o ana kadarki metni onResult'a verir; [cancel] hiçbir şey vermez.
 * Sonuç null ise izin yok ya da tanıma başarısız ([denied] izin durumunu söyler).
 */
interface SpeechInput {
    val listening: Boolean
    val partial: String
    /** 0..1 arası ses seviyesi (dalga için); bilinmiyorsa 0. */
    val level: Float
    val denied: Boolean
    fun start()
    fun stop()
    fun cancel()
}

@Composable
expect fun rememberSpeechInput(onResult: (String?) -> Unit): SpeechInput
