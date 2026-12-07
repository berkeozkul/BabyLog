package com.berkeozkul.babylog

import com.berkeozkul.babylog.sound.NoiseGenerator
import com.berkeozkul.babylog.sound.NoiseType
import com.berkeozkul.babylog.sound.SAMPLE_RATE
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue

class NoiseGeneratorTest {
    private fun render(type: NoiseType, seconds: Int = 10): FloatArray {
        val g = NoiseGenerator(type)
        return FloatArray(SAMPLE_RATE * seconds) { g.nextSample() }
    }

    @Test
    fun everySoundIsAudibleAndNotClipping() {
        NoiseType.entries.forEach { t ->
            val s = render(t)
            val rms = sqrt(s.sumOf { (it * it).toDouble() } / s.size)
            val peak = s.maxOf { abs(it) }
            println("$t rms=$rms peak=$peak")
            assertTrue(rms > 0.01, "$t too quiet: $rms")
            assertTrue(peak < 1.0f, "$t clips: $peak")
        }
    }

    @Test
    fun soundsAreDifferent() {
        val first = NoiseType.entries.associateWith { render(it, 1).copyOfRange(20_000, 20_200) }
        NoiseType.entries.forEach { a ->
            NoiseType.entries.filter { it != a }.forEach { b ->
                assertTrue(!first.getValue(a).contentEquals(first.getValue(b)), "$a and $b are identical")
            }
        }
    }
}
