package com.berkeozkul.babylog.sound

import kotlin.test.Test
import kotlin.test.assertTrue

class MixGeneratorTest {
    @Test
    fun everySoundProducesFiniteAudibleSamples() {
        NoiseType.entries.forEach { t ->
            val g = NoiseGenerator(t)
            var peak = 0f
            repeat(SAMPLE_RATE * 3) {
                val s = g.nextSample()
                assertTrue(s.isFinite(), "$t produced $s")
                peak = maxOf(peak, kotlin.math.abs(s))
            }
            assertTrue(peak > 0.005f, "$t is silent")
            assertTrue(peak < 2f, "$t too loud: $peak")
        }
    }

    @Test
    fun mixStaysInRange() {
        SoundEngine.endsAt = 0L
        val g = MixGenerator(SoundMix(listOf(NoiseType.PINK, NoiseType.RAIN, NoiseType.HEARTBEAT), listOf(1f, 1f, 1f)))
        repeat(SAMPLE_RATE) { val s = g.nextSample(); assertTrue(s in -1f..1f) }
    }
}
