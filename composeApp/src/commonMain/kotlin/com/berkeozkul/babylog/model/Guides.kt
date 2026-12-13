package com.berkeozkul.babylog.model

/** Keşfet: kısa, özgün rehber yazıları. Genel bilgidir, tıbbi tavsiye yerine geçmez. */
data class GuideSection(val heading: String, val text: String = "", val bullets: List<String> = emptyList())

data class Guide(
    val id: String,
    val category: String,
    val title: String,
    val minAgeMonths: Int,
    val maxAgeMonths: Int,
    val minutes: Int,
    val short: String,
    val sections: List<GuideSection>,
    val warn: String? = null,
) {
    /** Arama için düz metin. */
    val searchText: String get() = (listOf(title, short, warn.orEmpty()) + sections.flatMap { listOf(it.heading, it.text) + it.bullets }).joinToString(" ")
}

val GUIDE_CATEGORIES = listOf("Gelişim", "Bakım", "Uyku", "Beslenme", "Sağlık", "Anne")

/** Yaş aralığı etiketi: "0–3 HAFTA", "0–6 AY". */
fun guideAgeLabel(g: Guide): String = when {
    g.maxAgeMonths <= 1 -> "0–3 HAFTA"
    g.maxAgeMonths >= 24 && g.minAgeMonths == 0 -> "0–2 YAŞ"
    else -> "${g.minAgeMonths}–${g.maxAgeMonths} AY"
}

/** Kısa temel rehberler + ayrıntılı rehberler; aynı kimlikte ayrıntılı sürüm kullanılır. */
val GUIDES: List<Guide> by lazy {
    val more = GUIDES_MORE.associateBy { it.id }
    GUIDES_BASE.map { more[it.id] ?: it } + GUIDES_MORE.filter { m -> GUIDES_BASE.none { it.id == m.id } }
}

private val GUIDES_BASE = listOf(
    Guide("g_week1", "Bakım", "İlk hafta: beslenme, uyku ve göbek bakımı", 0, 1, 6,
        "İlk hafta sık beslenme, kısa uykular ve kordon bakımıyla geçer; çoğu zorluk geçicidir.",
        listOf(
            GuideSection("Beslenme", "Yenidoğan günde 8–12 kez beslenir. Gece de dahil 2–3 saatte bir uyanması beklenir.",
                listOf("Açlık işaretlerini erken yakalayın: ağız açma, el emme, başı çevirme", "İlk günlerde kilo kaybı normaldir; 2. haftada geri kazanılır")),
            GuideSection("Uyku", "Günde toplam 14–17 saat uyur ama bölük pörçük. Her uykuda sırt üstü yatırın."),
            GuideSection("Göbek kordonu", "Kordonu kuru ve temiz tutun; bezi altından katlayın."),
        ),
        "Islak bez sayısı çok azsa, sarılık artıyorsa, bebek emmekte zorlanıyorsa veya ateşi varsa."),
    Guide("g_cord", "Bakım", "Göbek kordonu bakımı", 0, 1, 3,
        "Kordon kuru ve temiz kalsın; genellikle 1–3 hafta içinde kendiliğinden düşer.",
        listOf(GuideSection("Günlük bakım", "Bezi kordonun altından katlayın ki hava alsın. Kirlenirse ılık suyla silip kurulayın.",
            listOf("Kordonu çekmeyin, kendiliğinden düşmesini bekleyin", "Banyoyu kordon düşene kadar silerek yapabilirsiniz"))),
        "Çevresinde kızarıklık yayılıyorsa, akıntı ya da kötü koku varsa veya bebeğin ateşi çıkarsa."),
    Guide("g_bath", "Bakım", "İlk banyolar", 0, 6, 3,
        "Haftada 2–3 banyo genellikle yeterlidir; su ılık olmalı ve bebek bir an bile yalnız kalmamalı.",
        listOf(GuideSection("Hazırlık", bullets = listOf("Havlu, temiz bez ve kıyafeti önceden hazırlayın", "Suyun sıcaklığını dirseğinizle kontrol edin", "Banyodan sonra cilt kıvrımlarını iyice kurulayın")))),
    Guide("g_rash", "Bakım", "Pişik ve bez bölgesi", 0, 24, 3,
        "Sık bez değişimi ve kuru cilt, pişiğin en iyi önlemidir.",
        listOf(GuideSection("Bakım", bullets = listOf("Bölgeyi suyla temizleyip kurulayın", "Bir süre bezsiz havalandırın", "Bariyer kremi ince bir tabaka sürün"))),
        "Pişik kabarcıklı, yayılıyor ya da birkaç günde düzelmiyorsa."),
    Guide("g_fever_dress", "Bakım", "Ateşli bebeği giydirme", 0, 24, 2,
        "Ateşli bebeği kat kat sarmak ateşi yükseltebilir; ince ve rahat giydirin.",
        listOf(GuideSection("Öneriler", bullets = listOf("Tek kat ince pamuklu giysi yeterlidir", "Odayı serin ama üşütmeyecek sıcaklıkta tutun", "Titriyorsa ince bir örtü ekleyin, sonra yeniden kontrol edin"))),
        "3 aydan küçük bebekte 38 °C ve üzeri ateş varsa veya bebek halsiz ve beslenmeyi reddediyorsa."),
    Guide("g_reflex", "Gelişim", "Yenidoğan refleksleri", 0, 3, 4,
        "İlk haftalardaki hareketlerin çoğu istemsizdir ve sinir sisteminin çalıştığını gösterir.",
        listOf(GuideSection("Sık görülen refleksler", bullets = listOf("Ani seste kolları açıp kapatma", "Avuca dokununca sıkıca kavrama", "Yanağa dokununca başı o yöne çevirme")),
            GuideSection("Ne zaman kaybolur?", "Aylar içinde yerlerini istemli hareketlere bırakırlar.")),
        "Bir refleks hiç görülmüyorsa veya bir taraf belirgin şekilde zayıfsa."),
    Guide("g_tummy", "Gelişim", "Karın üstü zamanı", 0, 6, 3,
        "Karın üstü süre boyun ve omuz kaslarını güçlendirir; dönmenin ve emeklemenin temelidir.",
        listOf(GuideSection("Nasıl başlanır?", bullets = listOf("Günde birkaç kez 1–2 dakikayla başlayın", "Göğsünüzün üstü de sayılır", "Önüne ayna veya kontrastlı bir kart koyun")),
            GuideSection("Güvenlik", "Yalnızca uyanıkken ve yanında biri varken yapın; uykuda her zaman sırt üstü."))),
    Guide("g_talk", "Gelişim", "Konuşmayı destekleyen alışkanlıklar", 0, 24, 3,
        "Bebekler dili karşılıklı sohbetle öğrenir; sesine cevap verip sırayı ona bırakın.",
        listOf(GuideSection("Gün içinde", bullets = listOf("Yaptıklarınızı kısa cümlelerle anlatın", "Çıkardığı sesleri tekrar edin", "Kitap, şarkı ve tekerlemeleri tekrarlayın")))),
    Guide("g_play", "Gelişim", "Yaşa göre oyuncak seçimi", 0, 24, 3,
        "İlk aylarda en iyi oyuncak sizin yüzünüz ve sesinizdir.",
        listOf(GuideSection("Yaşa göre", bullets = listOf("0–3 ay: kontrastlı kartlar, yumuşak çıngırak", "4–8 ay: kavranabilir halkalar, dişlikler, farklı dokular", "9 ay+: kutular, bloklar, kalın sayfalı kitaplar")),
            GuideSection("Güvenlik", "Ağza sığabilecek küçük parçalardan, düğme pil ve mıknatıslı küçük oyuncaklardan uzak durun."))),
    Guide("g_newborn_sleep", "Uyku", "Yenidoğan ne kadar uyur?", 0, 3, 3,
        "Günde 14–17 saat, ancak 1–3 saatlik parçalar halinde uyumak bu dönemde normaldir.",
        listOf(GuideSection("Beklenenler", bullets = listOf("Gece ve gündüz ayrımı henüz yoktur", "Beslenmek için sık uyanır", "Uyurken ses çıkarması ve kıpırdanması olağandır")))),
    Guide("g_safe_sleep", "Uyku", "Güvenli uyku ortamı", 0, 12, 4,
        "Her uykuda sırt üstü, düz ve sert bir yatak; içinde başka eşya yok.",
        listOf(GuideSection("Beşikte", bullets = listOf("Yastık, yorgan, peluş oyuncak ve kenar koruyucu bulunmasın", "Oda serin olsun, bebek fazla giydirilmesin", "İlk aylarda aynı odada ama ayrı yatakta uyuyun")))),
    Guide("g_daynight", "Uyku", "Gece ile gündüzü ayırt etmeye yardım", 0, 4, 3,
        "Gündüz ışık ve hareket, gece karanlık ve sessizlik ritmin oturmasını hızlandırır.",
        listOf(GuideSection("Öneriler", bullets = listOf("Gündüz perdeleri açın, gündelik sesleri kısmayın", "Gece beslemelerini loş ışıkta ve sessizce yapın", "Gece bez değişimini kısa tutun")))),
    Guide("g_swaddle", "Uyku", "Kundaklama: ne zaman, nasıl", 0, 4, 4,
        "Kundak ilk haftalarda irkilmeyi azaltabilir; dönmeye başlayınca bırakılmalıdır.",
        listOf(GuideSection("Doğru kundak", bullets = listOf("Kalçalar ve bacaklar serbest hareket edebilmeli", "Göğüs çevresinde iki parmak boşluk kalmalı", "Bebek dönmeye çalışıyorsa kundağı bırakın")))),
    Guide("g_white_noise", "Uyku", "Beyaz gürültü işe yarar mı?", 0, 12, 2,
        "Düzenli bir arka plan sesi bazı bebeklerin uykuya geçişini kolaylaştırabilir.",
        listOf(GuideSection("Kullanırken", bullets = listOf("Sesi düşük tutun, kulağının dibine koymayın", "Bebeğin başından uzak bir yere yerleştirin", "Uygulamadaki uyku seslerinde zamanlayıcı kullanabilirsiniz")))),
    Guide("g_wake", "Uyku", "Uyanıklık penceresi nedir?", 0, 18, 3,
        "İki uyku arasında bebeğin rahatça uyanık kalabildiği süredir ve yaşla uzar.",
        listOf(GuideSection("Neden önemli?", "Pencere kaçırılırsa bebek fazla yorulup uykuya dalmakta zorlanabilir. Uygulamadaki uyku planı bir sonraki uykuyu tahmin eder."))),
    Guide("g_routine", "Uyku", "Yatış rutini kurmak", 2, 24, 3,
        "Her akşam aynı sırayla tekrarlanan 20–30 dakikalık sakin bir rutin uykuya geçişi kolaylaştırır.",
        listOf(GuideSection("Örnek rutin", bullets = listOf("Banyo", "Pijama ve beslenme", "Kısa bir şarkı, loş ışık")))),
    Guide("g_latch", "Beslenme", "Doğru kavrama ipuçları", 0, 6, 4,
        "Ağız geniş açık, alt dudak dışa dönük ve çene memeye değiyorsa kavrama iyidir.",
        listOf(GuideSection("İşaretler", bullets = listOf("Ritmik yutkunma sesleri duyulur", "Emzirme sonrası meme ucu düz değil yuvarlaktır", "Bebek beslendikten sonra rahatlar"))),
        "Meme ucunda sürekli ağrı, çatlak ya da bebekte kilo alamama varsa bir uzmandan destek alın."),
    Guide("g_enough", "Beslenme", "Yeterli besleniyor mu?", 0, 6, 3,
        "Düzenli kilo alımı ve günde 6+ ıslak bez en güvenilir göstergelerdir.",
        listOf(GuideSection("Takip", bullets = listOf("Islak bez sayısını kaydedin", "Büyüme ölçümlerini kontrollerde gösterin", "Uyanıkken canlı ve ilgili olması iyi bir işarettir"))),
        "Islak bez sayısı belirgin azaldıysa, bebek halsizse veya kilo almıyorsa."),
    Guide("g_gas", "Beslenme", "Gaz sancısı", 0, 4, 3,
        "Akşamları artan huzursuzluk ilk aylarda sık görülür ve genellikle 3–4. ayda azalır.",
        listOf(GuideSection("Rahatlatmak için", bullets = listOf("Beslenme sırasında ve sonrasında gazını çıkarın", "Karnına saat yönünde hafif masaj yapın", "Sırt üstünde bacaklarına bisiklet hareketi yaptırın"))),
        "Ağlama çok uzun sürüyor, kusma, ateş ya da kanlı dışkı eşlik ediyorsa."),
    Guide("g_solids", "Beslenme", "Ek gıdaya başlarken", 5, 12, 5,
        "Genellikle 6. ay civarında, bebek destekle oturabiliyor ve yiyeceğe ilgi gösteriyorsa başlanır.",
        listOf(GuideSection("İlk adımlar", bullets = listOf("Yeni besinleri tek tek deneyin, birkaç gün gözlemleyin", "1 yaşından önce bal, tuz ve şeker eklenmez", "Sert ve yuvarlak yiyecekleri ezerek ya da keserek verin")))),
    Guide("g_fever", "Sağlık", "Ateş ölçme ve ne zaman endişelenmeli", 0, 24, 5,
        "3 aydan küçük bebekte 38 °C ve üzeri ateş her zaman doktora başvuru gerektirir.",
        listOf(GuideSection("Ölçerken", bullets = listOf("Aynı termometre ve yöntemi kullanın", "Ölçümü uygulamaya kaydedin", "Bebeği fazla giydirmeyin"))),
        "Ateşle birlikte halsizlik, beslenmeyi reddetme, nefes almada zorlanma veya döküntü varsa."),
    Guide("g_vaccine_fever", "Sağlık", "Aşı sonrası hafif ateş", 0, 24, 3,
        "Aşıdan sonraki 1–2 gün hafif ateş ve huzursuzluk sık görülür ve genellikle kendiliğinden geçer.",
        listOf(GuideSection("Neler yapılabilir?", bullets = listOf("Bol emzirin veya besleyin", "İnce giydirin, odayı serin tutun", "Aşı yerinde hafif şişlik olabilir"))),
        "Ateş 2 günden uzun sürüyor, çok yüksekse ya da bebek olağan dışı uykulu ve tepkisizse."),
    Guide("g_teeth", "Sağlık", "Diş çıkarırken ateş olur mu?", 4, 24, 3,
        "Diş çıkarma salya ve huzursuzluk yapabilir ama yüksek ateş beklenen bir belirti değildir.",
        listOf(GuideSection("Rahatlatmak için", bullets = listOf("Soğutulmuş (dondurulmamış) dişlik verin", "Temiz parmakla diş etine hafif masaj yapın", "Salyayı sık sık silip cildi kuru tutun"))),
        "Ateş 38 °C'nin üzerindeyse diş dışında bir neden olabilir."),
    Guide("g_mom_rest", "Anne", "Doğum sonrası dinlenme", 0, 6, 3,
        "Toparlanma haftalar sürer; dinlenmek ve yardım istemek iyileşmenin parçasıdır.",
        listOf(GuideSection("Küçük adımlar", bullets = listOf("Bebek uyurken siz de kısa bir uyku alın", "Su içmeyi ve düzenli yemeyi unutmayın", "Ev işlerini paylaşın, ziyaretleri sınırlayın")))),
    Guide("g_mom_mood", "Anne", "Duygu dalgalanmaları", 0, 12, 3,
        "İlk iki haftada ağlama ve hassasiyet yaygındır; daha uzun sürerse destek almak önemlidir.",
        listOf(GuideSection("Size iyi gelebilir", bullets = listOf("Duygularınızı güvendiğiniz biriyle paylaşın", "Kısa da olsa dışarı çıkın", "Anne bölümündeki ruh hali kaydını kullanın"))),
        "Üzüntü iki haftadan uzun sürüyorsa, kendinize veya bebeğe zarar verme düşüncesi varsa hemen yardım alın."),
)
