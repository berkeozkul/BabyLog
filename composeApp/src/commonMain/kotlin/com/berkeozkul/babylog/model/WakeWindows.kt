package com.berkeozkul.babylog.model

/**
 * Yaşa (ay) göre önerilen uyanıklık penceresi (dakika).
 * Genel pediatrik uyku rehberlerindeki aralıklar; her bebek farklıdır.
 */
data class WakeWindow(val minMinutes: Int, val maxMinutes: Int) {
    val label: String
        get() {
            fun fmt(m: Int) = if (m % 60 == 0) "${m / 60} sa" else {
                val h = m / 60
                if (h == 0) "$m dk" else "$h sa ${m % 60} dk"
            }
            return "${fmt(minMinutes)} – ${fmt(maxMinutes)}"
        }
}

fun wakeWindowForAge(ageMonths: Int): WakeWindow = when {
    ageMonths < 1 -> WakeWindow(45, 60)
    ageMonths < 3 -> WakeWindow(60, 90)
    ageMonths < 5 -> WakeWindow(90, 120)
    ageMonths < 7 -> WakeWindow(120, 180)
    ageMonths < 9 -> WakeWindow(150, 210)
    ageMonths < 12 -> WakeWindow(180, 240)
    ageMonths < 18 -> WakeWindow(240, 300)
    else -> WakeWindow(300, 360)
}
