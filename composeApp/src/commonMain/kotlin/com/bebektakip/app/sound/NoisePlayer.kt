package com.bebektakip.app.sound

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class NoiseType {
    WHITE,   // klasik beyaz gürültü
    VACUUM,  // süpürge: koyu (brown) gürültü + motor uğultusu
    PINK,    // pembe gürültü: daha yumuşak, dalga sesine yakın
}

const val SAMPLE_RATE = 44100

/** Ses dosyası yerine gürültüyü örnek örnek sentezler; iki platformda da aynı kod. */
class NoiseGenerator(private val type: NoiseType) {
    private val random = Random(0)
    private var brown = 0f
    private var b0 = 0f
    private var b1 = 0f
    private var b2 = 0f
    private var phase = 0.0

    private fun white(): Float = random.nextFloat() * 2f - 1f

    fun nextSample(): Float = when (type) {
        NoiseType.WHITE -> white() * 0.2f

        NoiseType.VACUUM -> {
            brown = (brown + 0.02f * white()) / 1.02f
            phase += 2.0 * PI * 120.0 / SAMPLE_RATE
            if (phase > 2.0 * PI) phase -= 2.0 * PI
            val hum = sin(phase).toFloat() * 0.12f
            (brown * 3.5f + hum) * 0.45f
        }

        NoiseType.PINK -> {
            val w = white()
            b0 = 0.99765f * b0 + w * 0.0990460f
            b1 = 0.96300f * b1 + w * 0.2965164f
            b2 = 0.57000f * b2 + w * 1.0526913f
            (b0 + b1 + b2 + w * 0.1848f) * 0.08f
        }
    }
}

expect class NoisePlayer {
    /** timerMinutes 0 ise süresiz çalar; >0 ise o kadar dakika sonra kendiliğinden durur. */
    fun play(type: NoiseType, timerMinutes: Int)
    fun stop()
}
