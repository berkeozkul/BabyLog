package com.berkeozkul.babylog.sound

import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.FloatVar
import kotlinx.cinterop.get
import kotlinx.cinterop.pointed
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioFormat
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSourceNode
import platform.CoreAudioTypes.AudioBufferList
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.dispatch_after
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time

@OptIn(ExperimentalForeignApi::class)
actual class NoisePlayer {
    private var engine: AVAudioEngine? = null
    private var sourceNode: AVAudioSourceNode? = null
    private var generation = 0

    actual fun play(type: NoiseType, timerMinutes: Int) {
        stop()
        val generator = NoiseGenerator(type)

        val node = AVAudioSourceNode { _, _, frameCount, audioBufferList ->
            val abl: CPointer<AudioBufferList>? = audioBufferList
            if (abl != null) {
                val bufferCount = abl.pointed.mNumberBuffers.toInt()
                for (b in 0 until bufferCount) {
                    val buffer = abl.pointed.mBuffers[b]
                    val data = buffer.mData?.reinterpret<FloatVar>() ?: continue
                    for (i in 0 until frameCount.toInt()) {
                        data[i] = generator.nextSample()
                    }
                }
            }
            0 // noErr
        }

        val audioEngine = AVAudioEngine()
        audioEngine.attachNode(node)
        val format = AVAudioFormat(standardFormatWithSampleRate = SAMPLE_RATE.toDouble(), channels = 1u)
        audioEngine.connect(node, audioEngine.mainMixerNode, format)

        // Playback kategorisi + Info.plist'teki "audio" background mode sayesinde
        // ekran kilitliyken de çalmaya devam eder.
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, error = null)

        engine = audioEngine
        sourceNode = node
        audioEngine.startAndReturnError(null)

        generation++
        if (timerMinutes > 0) {
            val g = generation
            val delayNs = timerMinutes.toLong() * 60L * 1_000_000_000L
            dispatch_after(dispatch_time(DISPATCH_TIME_NOW, delayNs), dispatch_get_main_queue()) {
                if (g == generation) stop()
            }
        }
    }

    actual fun stop() {
        generation++
        engine?.let { e ->
            e.stop()
            sourceNode?.let { e.detachNode(it) }
        }
        engine = null
        sourceNode = null
    }
}
