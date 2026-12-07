package com.berkeozkul.babylog.voice

import androidx.compose.runtime.Composable

/** Cihazın Türkçe konuşma tanıması. [start] dinlemeyi açar; sonuç (ya da iptalde null) onResult'a gelir. */
interface SpeechInput {
    /** Uygulama kendi "dinliyorum" katmanını göstermeli mi (iOS). Android sistem penceresini kullanır. */
    val listening: Boolean
    val partial: String
    fun start()
    fun stop()
}

@Composable
expect fun rememberSpeechInput(onResult: (String?) -> Unit): SpeechInput
