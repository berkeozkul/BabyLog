package com.berkeozkul.babylog.model

/**
 * Edinburgh Doğum Sonrası Depresyon Ölçeği (EPDS).
 * Bilgilendirme/tarama amaçlıdır; tanı koymaz. Son 7 güne göre yanıtlanır.
 * Her seçenek 0-3 puan; toplam 0-30.
 */
data class EpdsOption(val label: String, val score: Int)
data class EpdsQuestion(val text: String, val options: List<EpdsOption>)

val EPDS_QUESTIONS: List<EpdsQuestion> = listOf(
    EpdsQuestion(
        "Gülebildim ve olayların komik yanını görebildim",
        listOf(
            EpdsOption("Her zamanki kadar", 0),
            EpdsOption("Artık pek o kadar değil", 1),
            EpdsOption("Artık kesinlikle o kadar değil", 2),
            EpdsOption("Artık hiç", 3),
        )
    ),
    EpdsQuestion(
        "Geleceğe hevesle baktım",
        listOf(
            EpdsOption("Her zamanki kadar", 0),
            EpdsOption("Öncekinden biraz az", 1),
            EpdsOption("Öncekinden kesinlikle az", 2),
            EpdsOption("Neredeyse hiç", 3),
        )
    ),
    EpdsQuestion(
        "İşler kötü gittiğinde gereksiz yere kendimi suçladım",
        listOf(
            EpdsOption("Evet, çoğu zaman", 3),
            EpdsOption("Evet, bazen", 2),
            EpdsOption("Çok sık değil", 1),
            EpdsOption("Hayır, hiç", 0),
        )
    ),
    EpdsQuestion(
        "Belli bir neden yokken kaygılı ya da endişeli hissettim",
        listOf(
            EpdsOption("Hayır, hiç", 0),
            EpdsOption("Çok nadir", 1),
            EpdsOption("Evet, bazen", 2),
            EpdsOption("Evet, çoğu zaman", 3),
        )
    ),
    EpdsQuestion(
        "Belli bir neden yokken korku ya da panik hissettim",
        listOf(
            EpdsOption("Evet, oldukça sık", 3),
            EpdsOption("Evet, bazen", 2),
            EpdsOption("Hayır, çok sık değil", 1),
            EpdsOption("Hayır, hiç", 0),
        )
    ),
    EpdsQuestion(
        "İşler üstüme yığıldı, baş etmekte zorlandım",
        listOf(
            EpdsOption("Evet, çoğu zaman baş edemedim", 3),
            EpdsOption("Evet, bazen baş edemedim", 2),
            EpdsOption("Hayır, çoğu zaman iyi idare ettim", 1),
            EpdsOption("Hayır, her zamanki gibi idare ettim", 0),
        )
    ),
    EpdsQuestion(
        "O kadar mutsuzdum ki uyumakta zorlandım",
        listOf(
            EpdsOption("Evet, çoğu zaman", 3),
            EpdsOption("Evet, bazen", 2),
            EpdsOption("Çok sık değil", 1),
            EpdsOption("Hayır, hiç", 0),
        )
    ),
    EpdsQuestion(
        "Kendimi üzgün ya da çökkün hissettim",
        listOf(
            EpdsOption("Evet, çoğu zaman", 3),
            EpdsOption("Evet, oldukça sık", 2),
            EpdsOption("Çok sık değil", 1),
            EpdsOption("Hayır, hiç", 0),
        )
    ),
    EpdsQuestion(
        "O kadar mutsuzdum ki ağladım",
        listOf(
            EpdsOption("Evet, çoğu zaman", 3),
            EpdsOption("Evet, oldukça sık", 2),
            EpdsOption("Yalnızca ara sıra", 1),
            EpdsOption("Hayır, hiç", 0),
        )
    ),
    EpdsQuestion(
        "Kendime zarar verme düşüncesi aklıma geldi",
        listOf(
            EpdsOption("Evet, oldukça sık", 3),
            EpdsOption("Bazen", 2),
            EpdsOption("Neredeyse hiç", 1),
            EpdsOption("Hiçbir zaman", 0),
        )
    ),
)

data class EpdsResult(val band: String, val message: String, val urgent: Boolean)

/** total: 0-30, q10: 10. sorunun puanı (kendine zarar). */
fun interpretEpds(total: Int, q10: Int): EpdsResult {
    val urgent = q10 > 0
    return when {
        urgent -> EpdsResult(
            "Acil dikkat",
            "Kendine zarar verme düşüncesi işaretledin. Lütfen yalnız kalma ve bugün bir uzmana " +
                "ya da güvendiğin birine ulaş. Türkiye'de acil destek için 112, psikolojik destek için " +
                "182 (Sağlık Bakanlığı) aranabilir.",
            true
        )
        total >= 13 -> EpdsResult(
            "Yüksek",
            "Skorun doğum sonrası depresyon açısından yüksek. Bu bir tanı değil ama bir uzmanla " +
                "(kadın doğum, aile hekimi ya da psikolog) konuşman gerçekten önemli. Yalnız değilsin.",
            false
        )
        total >= 10 -> EpdsResult(
            "Orta",
            "Skorun olası bir zorlanmaya işaret ediyor. Bir uzmanla konuşmak iyi gelebilir; " +
                "birkaç gün sonra tekrar değerlendirebilirsin.",
            false
        )
        else -> EpdsResult(
            "Düşük",
            "Skorun düşük görünüyor. Yine de kendini kötü hissedersen çekinmeden destek iste.",
            false
        )
    }
}
