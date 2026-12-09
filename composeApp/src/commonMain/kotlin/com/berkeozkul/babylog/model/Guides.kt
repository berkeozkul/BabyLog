package com.berkeozkul.babylog.model

/** Keşfet: kısa, özgün rehber yazıları. Genel bilgidir, tıbbi tavsiye yerine geçmez. */
data class Guide(val id: String, val category: String, val title: String, val minAgeMonths: Int, val maxAgeMonths: Int, val body: List<String>)

val GUIDE_CATEGORIES = listOf("Gelişim", "Bakım", "Beslenme", "Uyku")

val GUIDES = listOf(
    Guide("g_reflex", "Gelişim", "Yenidoğan refleksleri", 0, 3, listOf(
        "İlk haftalarda birçok hareket istemsizdir. Ani bir seste kolların açılıp kapanması, avuca dokununca kavrama, yanağa dokununca başı o yöne çevirme bunlardan bazılarıdır.",
        "Bu refleksler sinir sisteminin çalıştığını gösterir ve aylar içinde yerini istemli hareketlere bırakır.",
        "Bir refleks hiç görülmüyorsa ya da bir taraf belirgin şekilde zayıfsa kontrolde belirtin.",
    )),
    Guide("g_tummy", "Gelişim", "Karın üstü zamanı nasıl sevdirilir?", 0, 6, listOf(
        "Karın üstü süre boyun, omuz ve sırt kaslarını güçlendirir; dönme ve emeklemenin temelini oluşturur.",
        "Günde birkaç kez 1–2 dakikayla başlayın, bebek alıştıkça süreyi uzatın. Göğsünüzün üstü de sayılır.",
        "Önüne ayna veya kontrastlı bir kart koymak, yanına uzanıp yüz yüze konuşmak ilgisini artırır. Uyurken her zaman sırt üstü yatırın.",
    )),
    Guide("g_talk", "Gelişim", "Konuşmayı destekleyen günlük alışkanlıklar", 0, 24, listOf(
        "Bebekler dili karşılıklı sohbetle öğrenir. Ses çıkardığında durup cevap verin, sonra sıranın ona geçmesini bekleyin.",
        "Gün içinde yaptıklarınızı kısa cümlelerle anlatın: \"Şimdi bezini değiştiriyoruz.\"",
        "Ekran yerine kitap, şarkı ve tekerlemeler tercih edin; tekrar etmek öğrenmeyi kolaylaştırır.",
    )),
    Guide("g_play", "Gelişim", "Yaşa göre oyuncak seçimi", 0, 24, listOf(
        "İlk aylarda kontrastlı kartlar, yumuşak çıngıraklar ve sizin yüzünüz en iyi oyuncaktır.",
        "4–8 ay arası kavranabilir halkalar, dişlikler ve farklı dokular ilgisini çeker.",
        "Ağza sığabilecek küçük parçalardan, pilli ve mıknatıslı küçük oyuncaklardan uzak durun.",
    )),
    Guide("g_cord", "Bakım", "Göbek kordonu bakımı", 0, 1, listOf(
        "Kordonu temiz ve kuru tutun; bezi kordonun altından katlayın ki hava alsın.",
        "Kordon genellikle 1–3 hafta içinde kendiliğinden düşer. Çekmeyin.",
        "Kızarıklık yayılıyorsa, kötü koku, akıntı veya ateş varsa doktora başvurun.",
    )),
    Guide("g_bath", "Bakım", "İlk banyolar", 0, 6, listOf(
        "Haftada 2–3 banyo genellikle yeterlidir. Su ılık olmalı; dirseğinizle kontrol edin.",
        "Malzemeleri önceden hazırlayın ve bebeği suda bir saniye bile yalnız bırakmayın.",
        "Banyodan sonra cilt kıvrımlarını iyice kurulayın.",
    )),
    Guide("g_rash", "Bakım", "Pişik ve bez bölgesi", 0, 24, listOf(
        "Bezi sık değiştirin, bölgeyi suyla temizleyip kurulayın ve bir süre havalandırın.",
        "Bariyer krem tabakası cildi nemden korur.",
        "Kabarcıklı, yayılan veya birkaç günde düzelmeyen pişikte doktorunuza danışın.",
    )),
    Guide("g_fever", "Bakım", "Ateş ölçme ve ne zaman endişelenmeli", 0, 24, listOf(
        "3 aydan küçük bebekte 38°C ve üzeri ateş her zaman doktora başvuru gerektirir.",
        "Ateşle birlikte halsizlik, beslenmeyi reddetme, nefes almada zorlanma veya döküntü varsa beklemeyin.",
        "Ölçümleri uygulamaya kaydetmek, doktora anlatırken işinizi kolaylaştırır.",
    )),
    Guide("g_latch", "Beslenme", "Doğru kavrama ipuçları", 0, 6, listOf(
        "Bebeğin ağzı geniş açık olmalı, alt dudağı dışa dönük ve çenesi memeye değmeli.",
        "Emerken ritmik yutkunma sesleri duymak iyi bir işarettir.",
        "Meme ucunda sürekli ağrı veya çatlak varsa bir emzirme danışmanından destek alın.",
    )),
    Guide("g_enough", "Beslenme", "Yeterli besleniyor mu?", 0, 6, listOf(
        "İlk günlerden sonra günde yaklaşık 6 ve üzeri ıslak bez iyi bir göstergedir.",
        "Düzenli kilo alımı en güvenilir ölçüttür; büyüme kayıtlarınızı kontrollerde gösterin.",
        "Beslendikten sonra rahatlayan, uyanıkken canlı bir bebek genellikle doyuyordur.",
    )),
    Guide("g_solids", "Beslenme", "Ek gıdaya başlarken", 5, 12, listOf(
        "Genellikle 6. ay civarında, bebek destekle oturabiliyor ve yiyeceğe ilgi gösteriyorsa başlanır.",
        "Tek tek yeni besinler deneyip birkaç gün gözlemlemek olası tepkileri fark etmeyi kolaylaştırır.",
        "1 yaşından önce bal, tuz ve şeker eklenmez; boğulma riski olan sert ve yuvarlak yiyeceklerden kaçının.",
    )),
    Guide("g_safe_sleep", "Uyku", "Güvenli uyku", 0, 12, listOf(
        "Bebeği her uykuda sırt üstü, düz ve sert bir yatakta yatırın.",
        "Beşikte yastık, yorgan, peluş oyuncak veya kenar koruyucu bulunmamalı.",
        "İlk aylarda aynı odada ama ayrı yatakta uyumak önerilir.",
    )),
    Guide("g_wake", "Uyku", "Uyanıklık penceresi nedir?", 0, 18, listOf(
        "Bebeğin iki uyku arasında rahatça uyanık kalabildiği süreye uyanıklık penceresi denir. Yaşla birlikte uzar.",
        "Pencere kaçırılırsa bebek fazla yorulup uykuya dalmakta zorlanabilir.",
        "Uygulamadaki uyku planı yaşa ve sizin kayıtlarınıza göre bir sonraki uyku zamanını tahmin eder.",
    )),
    Guide("g_routine", "Uyku", "Yatış rutini kurmak", 2, 24, listOf(
        "Her akşam aynı sırayla tekrarlanan 20–30 dakikalık sakin bir rutin, uykuya geçişi kolaylaştırır.",
        "Örneğin: banyo, pijama, beslenme, kısa bir şarkı ve loş ışık.",
        "Gece-gündüz ayrımı için gündüz ışıklı ve canlı, gece karanlık ve sessiz bir ortam yardımcı olur.",
    )),
)
