package com.berkeozkul.babylog.ui

/** Türkçe küçük harf: I→ı, İ→i dönüşümü cihaz diline bağlı kalmasın. */
internal fun trLower(s: String): String = s.replace('I', 'ı').replace('İ', 'i').lowercase()

private val NUMBER_WORDS = mapOf(
    "bir" to 1, "iki" to 2, "üç" to 3, "dört" to 4, "beş" to 5, "altı" to 6, "yedi" to 7, "sekiz" to 8, "dokuz" to 9,
    "on" to 10, "yirmi" to 20, "otuz" to 30, "kırk" to 40, "elli" to 50, "altmış" to 60, "yetmiş" to 70, "seksen" to 80,
    "doksan" to 90, "yüz" to 100, "iki yüz" to 200,
)

/** "120", "yüz yirmi" gibi ifadelerden ilk sayıyı çıkarır. Ondalık için virgül/nokta kabul edilir. */
internal fun firstNumber(text: String): Double? {
    Regex("""(\d+(?:[.,]\d+)?)""").find(text)?.let { return it.value.replace(',', '.').toDoubleOrNull() }
    var total = 0
    var hundreds = 0
    var found = false
    text.split(' ', ',').forEach { w ->
        val v = NUMBER_WORDS[w] ?: return@forEach
        found = true
        if (v == 100) { hundreds = (if (total == 0) 1 else total) * 100; total = 0 } else total += v
    }
    return if (found) (hundreds + total).toDouble() else null
}

/**
 * Serbest konuşmayı uygulama eylemine çevirir. Dönen değer Bugün ekranının anladığı eylem adıdır
 * (ör. "voice_pee", "voice_feed_120", "diaper" = bez penceresini aç). Anlaşılamazsa null.
 * "BabyLog" demek gerekmez: "bebeğin bezini kaydet", "kaka yaptı", "120 ml mama verdim", "uyudu" yeterli.
 */
internal fun parseVoiceCommand(raw: String): String? {
    val t = " " + trLower(raw).replace(Regex("""[!?.;:"“”']"""), " ").replace(Regex("""\s+"""), " ").trim() + " "
    fun has(vararg w: String) = w.any { t.contains(it) }
    val num = firstNumber(t)

    // Uyku
    if (has("uyandı", "uyanmış", "kalktı", "uykudan", "uyku bitti", "uykuyu bitir", "uyanık")) return "voice_wake"
    if (has("uyudu", "uyuyor", "uyumuş", "uyku başla", "uykuya", "uyuttu", "yattı", "uykuyu başlat", "uyku kaydet")) return "voice_sleep"
    if (has(" uyku ")) return "voice_sleep"

    // Emzirme
    if (has("emzir", "meme ")) {
        if (has("bitti", "bitir", "bitirdi", "durdu", "durdur", "tamam")) return "voice_nurse_end"
        if (has("duraklat", "ara ver", "bekle")) return "nurse_pause"
        if (has("sol")) return "voice_nurse_left"
        if (has("sağ")) return "voice_nurse_right"
        return "nurse"
    }

    // Süt sağma (emzirmeden sonra: "sağ" kelimesi karışmasın)
    if (has("süt sağ", "sağdım", "pompa", "sağma")) return "pump"

    // Mama / biberon
    if (has("mama", "formül", "biberon", "süt verdim", "ml ")) {
        val ml = num?.toInt()
        return if (ml != null && ml in 5..400) "voice_feed_$ml" else "voice_feed"
    }

    // Ek gıda
    if (has("yemek", "ek gıda", "püre", "çorba", "meyve", "yedi ")) return "food"

    // Bez: çiş ve kaka ayrı
    val pee = has("çiş", "ıslak", "işedi", "işemiş", "sidik")
    val poop = has("kaka", "kirli", "dışkı", "büyük tuvalet")
    if (pee && poop) return "voice_diaper_both"
    if (poop) return "voice_poop"
    if (pee) return "voice_pee"
    if (has("kuru bez")) return "voice_diaper_dry"
    if (has("bez")) return "diaper"

    // Sağlık
    if (has("ateş", "derece", "sıcaklık")) {
        val d = num
        return if (d != null && d in 34.0..43.0) "voice_temp_$d" else "temp"
    }
    if (has("ilaç", "şurup", "damla", "vitamin", "aşı")) return "med"
    if (has("kustu", "kusma", "öksür", "ishal", "kabız", "gaz", "döküntü", "burun", "belirti")) return "symptom"

    // Not
    if (has(" not ", "not al", "not ekle", "not et")) return "note"
    return null
}
