package com.berkeozkul.babylog.model

import kotlin.math.exp

/**
 * DSÖ (WHO) 0-24 ay büyüme standartlarına dayalı YAKLAŞIK referans bantları.
 * Medyan değerler DSÖ tablolarından; P3/P97 bandı medyan etrafında tipik
 * yayılım oranıyla hesaplanır. Görselleştirme amaçlıdır, tanı aracı değildir.
 */
enum class Sex { BOY, GIRL }

enum class GrowthMetric { WEIGHT, HEIGHT, HEAD }

private val ANCHOR_MONTHS = floatArrayOf(0f, 1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f, 10f, 11f, 12f, 15f, 18f, 21f, 24f)

private val WEIGHT_BOY = floatArrayOf(3.3f, 4.5f, 5.6f, 6.4f, 7.0f, 7.5f, 7.9f, 8.3f, 8.6f, 8.9f, 9.2f, 9.4f, 9.6f, 10.3f, 10.9f, 11.5f, 12.2f)
private val WEIGHT_GIRL = floatArrayOf(3.2f, 4.2f, 5.1f, 5.8f, 6.4f, 6.9f, 7.3f, 7.6f, 7.9f, 8.2f, 8.5f, 8.7f, 8.9f, 9.6f, 10.2f, 10.9f, 11.5f)
private val HEIGHT_BOY = floatArrayOf(49.9f, 54.7f, 58.4f, 61.4f, 63.9f, 65.9f, 67.6f, 69.2f, 70.6f, 72.0f, 73.3f, 74.5f, 75.7f, 79.1f, 82.3f, 85.1f, 87.8f)
private val HEIGHT_GIRL = floatArrayOf(49.1f, 53.7f, 57.1f, 59.8f, 62.1f, 64.0f, 65.7f, 67.3f, 68.7f, 70.1f, 71.5f, 72.8f, 74.0f, 77.5f, 80.7f, 83.7f, 86.4f)

private val HEAD_BOY = floatArrayOf(34.5f, 37.3f, 39.1f, 40.5f, 41.6f, 42.6f, 43.3f, 44.0f, 44.5f, 45.0f, 45.4f, 45.8f, 46.1f, 46.8f, 47.4f, 47.8f, 48.3f)
private val HEAD_GIRL = floatArrayOf(33.9f, 36.5f, 38.3f, 39.5f, 40.6f, 41.5f, 42.2f, 42.8f, 43.4f, 43.8f, 44.2f, 44.6f, 44.9f, 45.7f, 46.2f, 46.7f, 47.2f)

// P3/P97'nin medyandan tipik sapma oranı (DSÖ tablolarına yaklaşık uyum)
private const val WEIGHT_SPREAD = 0.20f
private const val HEIGHT_SPREAD = 0.055f
private const val HEAD_SPREAD = 0.06f

private fun table(metric: GrowthMetric, sex: Sex): FloatArray = when (metric) {
    GrowthMetric.WEIGHT -> if (sex == Sex.BOY) WEIGHT_BOY else WEIGHT_GIRL
    GrowthMetric.HEIGHT -> if (sex == Sex.BOY) HEIGHT_BOY else HEIGHT_GIRL
    GrowthMetric.HEAD -> if (sex == Sex.BOY) HEAD_BOY else HEAD_GIRL
}

/** Aylar arasında doğrusal interpolasyonla medyan. */
fun whoMedian(metric: GrowthMetric, sex: Sex, ageMonths: Float): Float {
    val t = table(metric, sex)
    val age = ageMonths.coerceIn(0f, 24f)
    var i = 0
    while (i < ANCHOR_MONTHS.size - 1 && ANCHOR_MONTHS[i + 1] < age) i++
    if (i >= ANCHOR_MONTHS.size - 1) return t.last()
    val a = ANCHOR_MONTHS[i]
    val b = ANCHOR_MONTHS[i + 1]
    val frac = if (b == a) 0f else (age - a) / (b - a)
    return t[i] + (t[i + 1] - t[i]) * frac
}

fun whoBand(metric: GrowthMetric, sex: Sex, ageMonths: Float): Pair<Float, Float> {
    val m = whoMedian(metric, sex, ageMonths)
    val spread = when (metric) { GrowthMetric.WEIGHT -> WEIGHT_SPREAD; GrowthMetric.HEIGHT -> HEIGHT_SPREAD; GrowthMetric.HEAD -> HEAD_SPREAD }
    return (m * (1 - spread)) to (m * (1 + spread))
}

/** Ölçümün yaklaşık persentilini (1-99) döndürür. */
fun whoPercentile(metric: GrowthMetric, sex: Sex, ageMonths: Float, value: Float): Int {
    val m = whoMedian(metric, sex, ageMonths)
    val (p3, p97) = whoBand(metric, sex, ageMonths)
    val sd = (p97 - p3) / 3.76f // P3..P97 ≈ ±1.88 SD
    if (sd <= 0f) return 50
    val z = (value - m) / sd
    val phi = 1.0 / (1.0 + exp((-1.702 * z).toDouble()))
    return (phi * 100).toInt().coerceIn(1, 99)
}
