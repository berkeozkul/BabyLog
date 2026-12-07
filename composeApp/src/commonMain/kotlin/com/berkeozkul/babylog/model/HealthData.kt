package com.berkeozkul.babylog.model

/** Günlük rutinler (bebek + anne). monthFrom/monthTo: hangi yaş aralığında gösterilir. */
data class CareItem(
    val key: String,
    val emoji: String,
    val name: String,
    val forMom: Boolean = false,
    val monthFrom: Int = 0,
    val monthTo: Int = 999,
    val time: String = "",
)

val CARE_ITEMS = listOf(
    CareItem("dvit", "💧", "D vitamini · 400 IU", monthTo = 12, time = "09:00"),
    CareItem("demir", "🩸", "Demir damla · 1 ml", monthFrom = 4, monthTo = 24, time = "17:00"),
    CareItem("mom_vit", "💊", "Anne vitamini", forMom = true),
)

/** 20 süt dişi: üst ve alt çene, ortadan dışa doğru. */
data class Tooth(val key: String, val name: String, val upper: Boolean, val position: Int)

val TEETH: List<Tooth> = buildList {
    val names = listOf("Orta kesici", "Yan kesici", "Köpek dişi", "1. azı", "2. azı")
    for (upper in listOf(true, false)) {
        for (side in listOf("Sol", "Sağ")) {
            names.forEachIndexed { i, n ->
                val pos = if (side == "Sol") -(i + 1) else (i + 1)
                add(
                    Tooth(
                        key = "${if (upper) "u" else "l"}_${if (side == "Sol") "L" else "R"}$i",
                        name = "$side $n (${if (upper) "üst" else "alt"})",
                        upper = upper,
                        position = pos
                    )
                )
            }
        }
    }
}

/** Yaş grubuna göre gelişim basamakları (genel pediatrik rehberlere dayalı, bilgilendirme amaçlı). */
data class DevItem(val key: String, val text: String, val monthFrom: Int, val monthTo: Int)

val DEV_ITEMS = listOf(
    DevItem("d1", "Yüzlere bakar, göz teması kurar", 0, 2),
    DevItem("d2", "Sese tepki verir, irkilir", 0, 2),
    DevItem("d3", "Gülümser (sosyal gülümseme)", 1, 3),
    DevItem("d4", "Yüzüstü başını kaldırır", 2, 4),
    DevItem("d5", "Agular, sesler çıkarır", 2, 4),
    DevItem("d6", "Nesnelere uzanır ve tutar", 3, 5),
    DevItem("d7", "Destekle oturur", 4, 6),
    DevItem("d8", "Sırtından karnına döner", 4, 6),
    DevItem("d9", "Desteksiz oturur", 6, 9),
    DevItem("d10", "Kahkaha atar, adına tepki verir", 6, 9),
    DevItem("d11", "Emekler ya da sürünür", 7, 10),
    DevItem("d12", "Tutunarak ayağa kalkar", 9, 12),
    DevItem("d13", "\"Anne/baba\" gibi heceler söyler", 9, 12),
    DevItem("d14", "Baş baş yapar, el sallar", 9, 12),
    DevItem("d15", "İlk adımlarını atar", 11, 15),
    DevItem("d16", "2-3 anlamlı kelime söyler", 12, 18),
    DevItem("d17", "Kaşıkla yemeye çalışır", 13, 18),
    DevItem("d18", "Koşar, merdivene tırmanmayı dener", 18, 24),
    DevItem("d19", "İki kelimelik cümle kurar", 18, 24),
    DevItem("d20", "Basit yönergeleri uygular", 18, 24),
)

/** Ek gıda döneminde sık denenen ilk besinler. */
val COMMON_FIRST_FOODS = listOf(
    "Yoğurt", "Muz", "Avokado", "Kabak", "Havuç", "Elma püresi",
    "Yumurta sarısı", "Yumurta beyazı", "Pirinç", "Yulaf", "Tavuk", "Balık",
)
