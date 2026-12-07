package com.berkeozkul.babylog.sound

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

enum class NoiseType(val label: String) {
    WHITE("Beyaz gürültü"),
    VACUUM("Süpürge sesi"),
    PINK("Pembe gürültü"),
    FAN("Vantilatör"),
    RAIN("Yağmur"),
    HEARTBEAT("Kalp atışı"),
    LULLABY("Ninni"),
    OCEAN("Okyanus"),
}

const val SAMPLE_RATE = 44100

/** Ses dosyası yerine sesi örnek örnek sentezler; iki platformda da aynı kod. */
class NoiseGenerator(private val type: NoiseType) {
    private val random = Random(0)
    private var brown = 0f
    private var b0 = 0f
    private var b1 = 0f
    private var b2 = 0f
    private var lp = 0f
    private var hpPrev = 0f
    private var hpOut = 0f
    private var phase = 0.0
    private var n = 0L
    private var drop = 0f
    private var dropDecay = 0f

    private fun white(): Float = random.nextFloat() * 2f - 1f
    private fun t() = n.toDouble() / SAMPLE_RATE

    private fun pink(): Float {
        val w = white()
        b0 = 0.99765f * b0 + w * 0.0990460f
        b1 = 0.96300f * b1 + w * 0.2965164f
        b2 = 0.57000f * b2 + w * 1.0526913f
        return (b0 + b1 + b2 + w * 0.1848f) * 0.25f
    }

    private fun brownStep(): Float {
        brown = (brown + 0.02f * white()) / 1.02f
        return brown * 3.5f
    }

    fun nextSample(): Float {
        n++
        return when (type) {
            NoiseType.WHITE -> white() * 0.2f

            NoiseType.VACUUM -> {
                phase += 2.0 * PI * 120.0 / SAMPLE_RATE
                if (phase > 2.0 * PI) phase -= 2.0 * PI
                (brownStep() + sin(phase).toFloat() * 0.12f) * 0.45f
            }

            NoiseType.PINK -> pink() * 0.32f

            // Yumuşak, alçak uğultu + kanat dönüşü gibi hafif dalgalanma
            NoiseType.FAN -> {
                lp += 0.05f * (white() - lp)
                phase += 2.0 * PI * 55.0 / SAMPLE_RATE
                if (phase > 2.0 * PI) phase -= 2.0 * PI
                val wobble = 0.85f + 0.15f * sin(2.0 * PI * 4.0 * t()).toFloat()
                (lp * 1.6f * wobble + sin(phase).toFloat() * 0.05f) * 0.5f
            }

            // Tiz hışırtı + rastgele damla tıkırtıları
            NoiseType.RAIN -> {
                val w = white()
                hpOut = 0.97f * (hpOut + w - hpPrev); hpPrev = w
                if (random.nextFloat() < 0.0006f) { drop = 0.6f + random.nextFloat() * 0.4f; dropDecay = 0.997f }
                drop *= dropDecay
                (pink() * 0.18f + hpOut * 0.06f + white() * drop * 0.25f)
            }

            // Dakikada ~70 atım, "güm-güm"
            NoiseType.HEARTBEAT -> {
                val period = 60.0 / 70.0
                val ph = t() % period
                fun thump(at: Double, amp: Double): Double {
                    val x = ph - at
                    return if (x < 0 || x > 0.18) 0.0 else amp * kotlin.math.exp(-x * 28.0) * sin(2.0 * PI * 48.0 * x)
                }
                lp += 0.02f * (white() - lp)
                ((thump(0.0, 0.9) + thump(0.28, 0.6)).toFloat() + lp * 0.08f) * 0.7f
            }

            // Basit, yavaş bir ninni ezgisi (yumuşak sinüs notalar)
            NoiseType.LULLABY -> {
                val notes = doubleArrayOf(392.0, 330.0, 392.0, 330.0, 294.0, 330.0, 349.0, 330.0, 262.0, 294.0, 330.0, 294.0, 262.0, 0.0, 262.0, 0.0)
                val beat = 0.75
                val idx = ((t() / beat).toLong() % notes.size).toInt()
                val inNote = (t() % beat) / beat
                val f = notes[idx]
                if (f == 0.0) 0f else {
                    val env = kotlin.math.min(inNote * 8.0, 1.0) * kotlin.math.exp(-inNote * 2.2)
                    val v = sin(2.0 * PI * f * t()) + 0.3 * sin(2.0 * PI * f * 2 * t())
                    (v * env * 0.18).toFloat()
                }
            }

            // Kahverengi gürültü, ~9 sn'de bir kabarıp çekilen dalga
            NoiseType.OCEAN -> {
                val swell = 0.25 + 0.75 * (0.5 + 0.5 * sin(2.0 * PI * t() / 9.0)).let { it * it }
                (brownStep() * 0.35f + pink() * 0.15f) * swell.toFloat()
            }
        }
    }
}

/** Uygulamanın her yerinden görülen çalma durumu (ekran değişince kaybolmaz). */
object NowPlaying {
    var sound by androidx.compose.runtime.mutableStateOf<NoiseType?>(null)
    var paused by androidx.compose.runtime.mutableStateOf(false)
    var timerMinutes by androidx.compose.runtime.mutableStateOf(30)
    /** Epoch ms when the timer ends; 0 = no timer. */
    var endsAt by androidx.compose.runtime.mutableStateOf(0L)
    var player: NoisePlayer? = null

    fun start(type: NoiseType, minutes: Int = timerMinutes) {
        val p = player ?: return
        timerMinutes = minutes
        p.play(type, minutes)
        sound = type; paused = false
        endsAt = if (minutes > 0) kotlinx.datetime.Clock.System.now().toEpochMilliseconds() + minutes * 60_000L else 0L
    }
    fun pause() { player?.stop(); paused = true }
    fun stop() { player?.stop(); sound = null; paused = false; endsAt = 0L }
    /** Clears the state once the timer has run out (the player stops itself). */
    fun expireIfDone() { if (sound != null && !paused && endsAt in 1..kotlinx.datetime.Clock.System.now().toEpochMilliseconds()) { sound = null; endsAt = 0L } }
}

expect class NoisePlayer {
    /** timerMinutes 0 ise süresiz çalar; >0 ise o kadar dakika sonra kendiliğinden durur. */
    fun play(type: NoiseType, timerMinutes: Int)
    fun stop()
}
