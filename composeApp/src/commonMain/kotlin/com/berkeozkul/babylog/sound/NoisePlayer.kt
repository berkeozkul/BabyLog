package com.berkeozkul.babylog.sound

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

enum class NoiseType(val label: String) {
    WHITE("Beyaz gürültü"),
    VACUUM("Süpürge"),
    PINK("Pembe gürültü"),
    FAN("Vantilatör"),
    RAIN("Yağmur"),
    HEARTBEAT("Kalp atışı"),
    LULLABY("Sakin ninni"),
    OCEAN("Okyanus"),
    BROWN("Kahverengi gürültü"),
    WOMB("Anne karnı"),
    SHUSH("Şşş"),
    FOREST("Orman"),
    FIRE("Şömine"),
    WAVES("Dalgalar"),
    BIRDS("Kuş sesleri"),
    HAIRDRYER("Saç kurutma"),
    CAR("Araba"),
    WASHER("Çamaşır makinesi"),
    AC("Klima"),
    MUSICBOX("Müzik kutusu"),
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

            NoiseType.BROWN -> brownStep() * 0.4f

            // Alçak geçiren uğultu + yavaş nabız: rahim içi sesine benzer
            NoiseType.WOMB -> {
                lp += 0.03f * (brownStep() - lp)
                val period = 60.0 / 72.0
                val ph = t() % period
                val pulse = if (ph < 0.22) kotlin.math.exp(-ph * 12.0).toFloat() else 0f
                (lp * 1.2f * (0.75f + 0.25f * pulse) + brownStep() * 0.12f) * 0.6f
            }

            // Ritmik "şşş": tiz gürültü, ~1,6 sn'de bir kabarır
            NoiseType.SHUSH -> {
                val w = white()
                hpOut = 0.9f * (hpOut + w - hpPrev); hpPrev = w
                val ph = (t() % 1.6) / 1.6
                val env = if (ph < 0.7) kotlin.math.sin(PI * ph / 0.7).toFloat() else 0.08f
                hpOut * 0.22f * (0.15f + 0.85f * env)
            }

            // Hafif yaprak hışırtısı + ara ara kuş cıvıltısı
            NoiseType.FOREST -> {
                val wind = 0.6f + 0.4f * sin(2.0 * PI * t() / 11.0).toFloat()
                pink() * 0.12f * wind + chirp(0.00004f) * 0.08f
            }

            // Derin uğultu + rastgele çıtırtılar
            NoiseType.FIRE -> {
                if (random.nextFloat() < 0.0012f) { drop = 0.4f + random.nextFloat() * 0.6f; dropDecay = 0.985f }
                drop *= dropDecay
                brownStep() * 0.22f + white() * drop * 0.35f
            }

            // Okyanustan daha sık ve parlak dalgalar
            NoiseType.WAVES -> {
                val x = 0.5 + 0.5 * sin(2.0 * PI * t() / 6.0)
                val swell = 0.15 + 0.85 * x * x * x
                (pink() * 0.3f + brownStep() * 0.15f) * swell.toFloat()
            }

            NoiseType.BIRDS -> pink() * 0.03f + chirp(0.00012f) * 0.12f

            // Motor vınlaması + hava akışı
            NoiseType.HAIRDRYER -> {
                phase += 2.0 * PI * 190.0 / SAMPLE_RATE
                if (phase > 2.0 * PI) phase -= 2.0 * PI
                val w = white()
                hpOut = 0.6f * (hpOut + w - hpPrev); hpPrev = w
                hpOut * 0.16f + sin(phase).toFloat() * 0.035f + pink() * 0.08f
            }

            // Yol uğultusu: alçak ve hafif dalgalanan
            NoiseType.CAR -> {
                lp += 0.01f * (brownStep() - lp)
                val wob = 0.85f + 0.15f * sin(2.0 * PI * t() / 3.3).toFloat()
                (lp * 2.2f + brownStep() * 0.18f) * wob * 0.6f
            }

            // Tambur dönüşü: ~3 sn'de bir çalkalanma
            NoiseType.WASHER -> {
                val ph = (t() % 3.0) / 3.0
                val slosh = 0.4f + 0.6f * sin(PI * ph).toFloat().let { it * it }
                (brownStep() * 0.28f + pink() * 0.1f) * slosh
            }

            // Düz, yumuşak hava akışı + hafif uğultu
            NoiseType.AC -> {
                lp += 0.12f * (white() - lp)
                phase += 2.0 * PI * 100.0 / SAMPLE_RATE
                if (phase > 2.0 * PI) phase -= 2.0 * PI
                lp * 0.35f + sin(phase).toFloat() * 0.012f
            }

            // Yüksek perdeden, çan gibi yavaş bir ezgi
            NoiseType.MUSICBOX -> {
                val notes = doubleArrayOf(784.0, 659.0, 587.0, 523.0, 587.0, 659.0, 784.0, 0.0, 880.0, 784.0, 659.0, 587.0, 523.0, 0.0, 0.0, 0.0)
                val beat = 0.6
                val idx = ((t() / beat).toLong() % notes.size).toInt()
                val inNote = (t() % beat)
                val f = notes[idx]
                if (f == 0.0) 0f else {
                    val env = kotlin.math.min(inNote * 200.0, 1.0) * kotlin.math.exp(-inNote * 4.0)
                    ((sin(2.0 * PI * f * t()) + 0.25 * sin(2.0 * PI * f * 3 * t())) * env * 0.12).toFloat()
                }
            }
        }
    }

    private var chirpLeft = 0
    private var chirpF = 0.0
    private var chirpPh = 0.0
    /** Kısa, yükselen sinüs cıvıltısı; olasılık örnek başına. */
    private fun chirp(chance: Float): Float {
        if (chirpLeft <= 0 && random.nextFloat() < chance) { chirpLeft = (SAMPLE_RATE * (0.08 + random.nextFloat() * 0.1)).toInt(); chirpF = 2200.0 + random.nextFloat() * 1600.0 }
        if (chirpLeft <= 0) return 0f
        chirpLeft--
        chirpF *= 1.00003
        chirpPh += 2.0 * PI * chirpF / SAMPLE_RATE
        val env = kotlin.math.min(1.0, chirpLeft / 600.0)
        return (sin(chirpPh) * env).toFloat()
    }
}

/** Çalan karışım: en fazla 3 katman, ses düzeyleri canlı değiştirilebilir. */
class SoundMix(val layers: List<NoiseType>, initial: List<Float> = layers.map { 0.6f }) {
    val volumes = FloatArray(layers.size) { initial.getOrElse(it) { 0.6f } }
    val name: String get() = layers.joinToString(" + ") { it.label }
}

/** Tüm platformların okuduğu ortak durum: karışım ve kısılarak kapanma. */
object SoundEngine {
    @kotlin.concurrent.Volatile var mix: SoundMix? = null
    /** Epoch ms; 0 = süresiz. */
    @kotlin.concurrent.Volatile var endsAt: Long = 0L
    /** Bitişten önceki kısılma süresi (ms); 0 = hemen kapanır. */
    @kotlin.concurrent.Volatile var fadeMs: Long = 60_000L
}

/** Katmanları toplayıp ses düzeyi ve kısılma uygulayan üretici. */
class MixGenerator(private val mix: SoundMix) {
    private val gens = mix.layers.map { NoiseGenerator(it) }
    private var n = 0
    private var gain = 1f
    fun nextSample(): Float {
        if (n++ % 2048 == 0) {
            val end = SoundEngine.endsAt
            val fade = SoundEngine.fadeMs
            gain = if (end <= 0L || fade <= 0L) 1f else {
                val left = end - kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
                (left.toFloat() / fade).coerceIn(0f, 1f)
            }
        }
        var s = 0f
        for (i in gens.indices) s += gens[i].nextSample() * mix.volumes[i] * 1.6f
        return (s * gain).coerceIn(-1f, 1f)
    }
}

/** Uygulamanın her yerinden görülen çalma durumu (ekran değişince kaybolmaz). */
object NowPlaying {
    var mix by androidx.compose.runtime.mutableStateOf<SoundMix?>(null)
    val sound: NoiseType? get() = mix?.layers?.firstOrNull()
    var paused by androidx.compose.runtime.mutableStateOf(false)
    var timerMinutes by androidx.compose.runtime.mutableStateOf(30)
    var fadeMinutes by androidx.compose.runtime.mutableStateOf(1)
    /** Epoch ms when the timer ends; 0 = no timer. */
    var endsAt by androidx.compose.runtime.mutableStateOf(0L)
    /** Duraklatınca kalan süre (ms). */
    private var leftWhenPaused = 0L
    var player: NoisePlayer? = null

    fun start(type: NoiseType, minutes: Int = timerMinutes) = startMix(SoundMix(listOf(type)), minutes)

    fun startMix(m: SoundMix, minutes: Int = timerMinutes) {
        val p = player ?: return
        timerMinutes = minutes
        val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        endsAt = if (minutes > 0) now + minutes * 60_000L else 0L
        SoundEngine.mix = m; SoundEngine.endsAt = endsAt; SoundEngine.fadeMs = fadeMinutes * 60_000L
        p.play(m, if (minutes > 0) minutes * 60_000L else 0L)
        mix = m; paused = false
    }
    fun pause() {
        player?.stop(); paused = true
        leftWhenPaused = if (endsAt > 0) endsAt - kotlinx.datetime.Clock.System.now().toEpochMilliseconds() else 0L
    }
    fun resume() {
        val m = mix ?: return
        val p = player ?: return
        val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        endsAt = if (leftWhenPaused > 0) now + leftWhenPaused else 0L
        SoundEngine.mix = m; SoundEngine.endsAt = endsAt
        p.play(m, if (endsAt > 0) endsAt - now else 0L)
        paused = false
    }
    /** Süreyi şimdiden yeniden kurar (çalıyorsa). */
    fun setTimer(minutes: Int, fade: Int) {
        timerMinutes = minutes; fadeMinutes = fade
        SoundEngine.fadeMs = fade * 60_000L
        mix?.takeIf { !paused }?.let { startMix(it, minutes) }
    }
    fun stop() { player?.stop(); mix = null; paused = false; endsAt = 0L; SoundEngine.mix = null; SoundEngine.endsAt = 0L }
    /** Clears the state once the timer has run out (the player stops itself). */
    fun expireIfDone() { if (mix != null && !paused && endsAt in 1..kotlinx.datetime.Clock.System.now().toEpochMilliseconds()) stop() }
}

expect class NoisePlayer {
    /** durationMs 0 ise süresiz çalar; >0 ise o kadar sonra kendiliğinden durur. */
    fun play(mix: SoundMix, durationMs: Long)
    fun stop()
}
