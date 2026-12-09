package com.berkeozkul.babylog.model

/** Haftalık gelişim yolculuğu: hafta aralığına göre alan kartları, oyunlar ve dikkat notları. */
data class DevDomainNote(val domain: String, val text: String)
data class DevGame(val title: String, val how: String, val domain: String)
data class DevStage(
    val fromWeek: Int,
    val toWeek: Int,
    val headline: String,
    val notes: List<DevDomainNote>,
    val games: List<DevGame>,
    val watch: String,
)

val DEV_DOMAINS = listOf("Zihinsel", "Sosyal", "Hareket", "Dil", "Duyular")

val DEV_STAGES = listOf(
    DevStage(0, 1, "Dünyaya alışma haftası",
        listOf(
            DevDomainNote("Zihinsel", "Hareketlerin çoğu reflekstir: emme, avuçlama ve ani seste kolların açılması sinir sisteminin sağlıklı çalıştığını gösterir."),
            DevDomainNote("Sosyal", "Annesinin kokusunu ve sesini tanır; ten tene temas ve kucak onu en hızlı sakinleştiren şeydir."),
            DevDomainNote("Hareket", "Kollar ve bacaklar büzülü durur, baş kontrolü yoktur. Taşırken başı mutlaka destekleyin."),
            DevDomainNote("Dil", "Ağlama tek iletişim yoludur; açlık, gaz ve yorgunluk ağlamaları zamanla ayırt edilebilir hale gelir."),
            DevDomainNote("Duyular", "20–30 cm uzaklığı net görür; bu tam da emzirirken yüzünüzün mesafesidir. Siyah-beyaz zıtlıklar ilgisini çeker."),
        ),
        listOf(
            DevGame("Ten tene", "Bebeği çıplak göğsünüze yatırın, üzerini örtün; 15–20 dakika kalp atışınızı dinlesin.", "Sosyal"),
            DevGame("Yüz yüze", "Yüzünüzü 25 cm uzakta tutun, yavaşça gülümseyin ve konuşun.", "Duyular"),
            DevGame("Parmak tutma", "Avucuna parmağınızı bırakın, kavramasını izleyin, nazikçe sallayın.", "Hareket"),
        ),
        "Emmede belirgin zorlanma, gün içinde çok az ıslak bez veya sarılığın artması durumunda doktora başvurun."),
    DevStage(2, 3, "Uyanıklık pencereleri açılıyor",
        listOf(
            DevDomainNote("Zihinsel", "Uyanık kaldığı kısa sürelerde etrafı izler; tekrar eden rutinleri öğrenmeye başlar."),
            DevDomainNote("Sosyal", "Sesinizi duyunca durup dinleyebilir, kucağa alınınca sakinleşir."),
            DevDomainNote("Hareket", "Karın üstü kısa sürelerde başını bir yandan diğerine çevirmeyi dener."),
            DevDomainNote("Dil", "Ağlamaların yanında küçük gırtlak sesleri çıkarır."),
            DevDomainNote("Duyular", "Işığa ve hareketli nesnelere bakar, yüksek seslere irkilir."),
        ),
        listOf(
            DevGame("Karın üstü zaman", "Uyanıkken göğsünüzün üstünde veya sert zeminde 1–2 dakika karın üstü yatırın; günde birkaç kez.", "Hareket"),
            DevGame("Kontrast kart", "Siyah-beyaz bir kartı yavaşça sağdan sola gezdirin.", "Duyular"),
            DevGame("Günü anlat", "Bez değiştirirken ne yaptığınızı yumuşak sesle anlatın.", "Dil"),
        ),
        "Ateş (38°C üstü), sürekli halsizlik veya beslenmeyi reddetme acil değerlendirme gerektirir."),
    DevStage(4, 5, "İlk sosyal gülümsemeler",
        listOf(
            DevDomainNote("Zihinsel", "Tanıdık yüzleri yabancılardan ayırmaya başlar, ilgi süresi uzar."),
            DevDomainNote("Sosyal", "Size bakıp karşılık olarak gülümseyebilir; bu ilk gerçek sohbet denemesidir."),
            DevDomainNote("Hareket", "Karın üstünde başını kısa süre kaldırır; hareketler daha az sarsıntılıdır."),
            DevDomainNote("Dil", "\"Ağğ\", \"ooo\" gibi sesli harfler çıkarır."),
            DevDomainNote("Duyular", "Hareket eden bir nesneyi gözleriyle kısa süre takip eder."),
        ),
        listOf(
            DevGame("Gülümseme oyunu", "Yüzünü izleyin, gülümsediğinde siz de abartılı gülümseyip sesle karşılık verin.", "Sosyal"),
            DevGame("Takip et", "Renkli bir oyuncağı yüzünden 30 cm uzakta yavaşça yay çizerek hareket ettirin.", "Duyular"),
            DevGame("Ses taklidi", "Çıkardığı sesi tekrar edin, sonra bekleyin; sıra ona geçsin.", "Dil"),
        ),
        "6–8. haftaya kadar hiç göz teması kurmuyorsa veya seslere hiç tepki vermiyorsa kontrolde konuşun."),
    DevStage(6, 8, "Daha uyanık, daha meraklı",
        listOf(
            DevDomainNote("Zihinsel", "Ellerini keşfeder, uzun uzun bakar; neden-sonuç ilişkisinin ilk izleri görülür."),
            DevDomainNote("Sosyal", "Gülümsemeler sıklaşır, ilgi görünce bacaklarını hareket ettirir."),
            DevDomainNote("Hareket", "Karın üstünde başını 45° kaldırabilir; ellerini ağzına götürür."),
            DevDomainNote("Dil", "Agulama başlar; konuşulduğunda sesle karşılık verir."),
            DevDomainNote("Duyular", "Renkleri daha iyi ayırır, sesin geldiği yöne döner."),
        ),
        listOf(
            DevGame("Çıngırak nerede?", "Çıngırağı bir yanında sallayın; başını çevirmesini bekleyin, sonra diğer yan.", "Duyular"),
            DevGame("Ayna", "Güvenli bir aynayı karın üstü yatarken önüne koyun.", "Sosyal"),
            DevGame("Bisiklet", "Sırt üstünde bacaklarını nazikçe bisiklet hareketiyle çevirin; gaza da iyi gelir.", "Hareket"),
        ),
        "2 aylık kontrolde başını hiç kaldıramıyorsa veya bir tarafını belirgin az kullanıyorsa belirtin."),
    DevStage(9, 12, "Eller ve sesler keşfediliyor",
        listOf(
            DevDomainNote("Zihinsel", "Oyuncağa uzanmayı dener, tekrarlayan olaylarda ne olacağını bekler."),
            DevDomainNote("Sosyal", "Kahkahaya yakın sesler çıkarır, oyun bitince itiraz edebilir."),
            DevDomainNote("Hareket", "Karın üstünde dirseklerine yaslanır, baş kontrolü belirgin şekilde güçlenir."),
            DevDomainNote("Dil", "Farklı tonlarda agular, sesiyle dikkat çekmeye çalışır."),
            DevDomainNote("Duyular", "Nesneleri iki gözüyle birlikte takip eder, yakın ve uzak arasında odak değiştirir."),
        ),
        listOf(
            DevGame("Uzan ve yakala", "Hafif bir halkayı göğsünün üzerinde, ulaşabileceği mesafede tutun.", "Hareket"),
            DevGame("Dokunma sepeti", "Yumuşak, pürüzlü, serin dokular gösterip eline değdirin.", "Duyular"),
            DevGame("Şarkı rutini", "Her uyku öncesi aynı kısa şarkıyı söyleyin.", "Zihinsel"),
        ),
        "3 aylıkken hiç gülümsemiyor, nesneleri izlemiyor veya elleri sürekli yumruk ise doktorunuza sorun."),
    DevStage(13, 17, "Kahkahalar ve dönmeler",
        listOf(
            DevDomainNote("Zihinsel", "Nesnelerin nasıl hissettirdiğini ağzıyla keşfeder; her şey ağza gider."),
            DevDomainNote("Sosyal", "Sesli güler, tanıdığı kişiyi görünce heyecanlanır."),
            DevDomainNote("Hareket", "Karından sırta dönebilir, oyuncağı iki eliyle tutar."),
            DevDomainNote("Dil", "Ünsüzlere yaklaşan sesler, \"gu\", \"ga\" denemeleri."),
            DevDomainNote("Duyular", "Kendi adına benzer seslere ilgi gösterir."),
        ),
        listOf(
            DevGame("Dönme yardımı", "Oyuncağı yanına koyup dönmeye teşvik edin; kalçasından hafifçe destekleyin.", "Hareket"),
            DevGame("Gıdıklama şarkısı", "Tahmin edilebilir bir tekerleme sonunda nazik gıdıklama yapın.", "Sosyal"),
            DevGame("Neden-sonuç", "Ayağına hafif bir çıngırak bağlayın, tekmeledikçe ses çıksın.", "Zihinsel"),
        ),
        "4 aylıkken baş kontrolü çok zayıfsa veya seslere dönmüyorsa kontrolde konuşun."),
    DevStage(18, 26, "Oturmaya hazırlık",
        listOf(
            DevDomainNote("Zihinsel", "Düşürdüğü oyuncağa bakar; nesnelerin var olmaya devam ettiğini öğrenmeye başlar."),
            DevDomainNote("Sosyal", "Aynadaki görüntüsüne gülümser, yabancıları ayırt eder."),
            DevDomainNote("Hareket", "Destekle oturur, iki yöne döner, oyuncağı elden ele geçirir."),
            DevDomainNote("Dil", "\"ba\", \"ma\" gibi hece zincirleri başlar; adına tepki verir."),
            DevDomainNote("Duyular", "Ek gıdayla birlikte yeni tatlar ve dokularla tanışır."),
        ),
        listOf(
            DevGame("Ce-e", "Yüzünüzü bir bezle kapatıp açın; sonra bezi onun yüzüne hafifçe örtün.", "Zihinsel"),
            DevGame("Destekli oturma", "Yastıklarla çevreleyip önüne oyuncak koyun, kısa sürelerle.", "Hareket"),
            DevGame("Hece sohbeti", "\"ba-ba-ba\" dediğinde aynısını söyleyip yeni bir hece ekleyin.", "Dil"),
        ),
        "6 aylıkken dönme yoksa, hiç ses çıkarmıyorsa veya nesnelere uzanmıyorsa doktorunuza danışın."),
    DevStage(27, 35, "Hareket açılıyor",
        listOf(
            DevDomainNote("Zihinsel", "Saklanan oyuncağı arar; basit neden-sonuç oyunlarını tekrar tekrar ister."),
            DevDomainNote("Sosyal", "Ayrılık kaygısı başlayabilir; tanıdık kişiye yapışır."),
            DevDomainNote("Hareket", "Desteksiz oturur, sürünür veya emeklemeye hazırlanır."),
            DevDomainNote("Dil", "\"Hayır\" tonunu anlar, el sallama gibi jestleri izler."),
            DevDomainNote("Duyular", "Küçük nesneleri başparmak ve diğer parmaklarla kavramaya çalışır."),
        ),
        listOf(
            DevGame("Sakla bul", "Oyuncağı gözü önünde bir bezin altına saklayın, bulmasını bekleyin.", "Zihinsel"),
            DevGame("Engel parkuru", "Yere yastıklar koyun, üzerinden sürünmesi için oyuncakla çağırın.", "Hareket"),
            DevGame("Bay bay", "Odadan çıkarken her seferinde el sallayıp \"görüşürüz\" deyin, geri dönün.", "Sosyal"),
        ),
        "9 aylıkken desteksiz oturamıyorsa, adına hiç dönmüyorsa veya hece çıkarmıyorsa belirtin."),
    DevStage(36, 44, "Ayağa kalkma denemeleri",
        listOf(
            DevDomainNote("Zihinsel", "Taklit eder: telefonu kulağa götürmek, kaşığı ağza götürmek."),
            DevDomainNote("Sosyal", "Oyunlara katılır, alkışlar, tepki almak için bir hareketi tekrarlar."),
            DevDomainNote("Hareket", "Tutunarak ayağa kalkar, mobilya kenarında yan adımlar atabilir."),
            DevDomainNote("Dil", "Anlamlı ilk kelimeye yakın sesler; basit sözleri anlar (\"gel\", \"ver\")."),
            DevDomainNote("Duyular", "Kıskaç tutuşu gelişir; küçük parçaları parmak uçlarıyla alır."),
        ),
        listOf(
            DevGame("Ver-al", "Bir oyuncağı uzatıp \"ver\" deyin, verince teşekkür edip geri verin.", "Dil"),
            DevGame("Kutu doldur", "Bir kaba büyük tahta bloklar koyup çıkarın.", "Zihinsel"),
            DevGame("Kanepe turu", "Oyuncakları kanepe boyunca dizin, kenara tutunarak ilerlesin.", "Hareket"),
        ),
        "10–11 aylıkken hiç ağırlık taşımıyorsa veya göstermeyi/işaret etmeyi denemiyorsa sorun."),
    DevStage(45, 53, "İlk adımlar ve ilk kelimeler",
        listOf(
            DevDomainNote("Zihinsel", "Nesneleri işlevine göre kullanır, basit yönergeleri izler."),
            DevDomainNote("Sosyal", "İstediği şeyi işaret eder, ilgisini sizinle paylaşmak için gösterir."),
            DevDomainNote("Hareket", "Elinden tutulunca yürür, bazı bebekler tek başına ilk adımları atar."),
            DevDomainNote("Dil", "\"Anne\", \"baba\" gibi 1–3 anlamlı kelime kullanabilir."),
            DevDomainNote("Duyular", "Kitaplarda resimlere bakar, sayfa çevirmeyi dener."),
        ),
        listOf(
            DevGame("Resimli kitap", "Kalın sayfalı bir kitapta resimleri gösterip adlandırın, \"nerede?\" diye sorun.", "Dil"),
            DevGame("İtme yürüteci", "Sağlam bir sandalyeyi veya itme oyuncağını itmesine yardım edin.", "Hareket"),
            DevGame("Göster bakalım", "\"Top nerede?\" diye sorun, işaret ettiğinde coşkuyla onaylayın.", "Sosyal"),
        ),
        "12 aylıkken işaret etmiyor, tutunarak ayakta duramıyor veya kazandığı becerileri kaybediyorsa mutlaka danışın."),
)

fun devStageForWeek(week: Int): DevStage = DEV_STAGES.firstOrNull { week in it.fromWeek..it.toWeek } ?: DEV_STAGES.last()

fun devGameKey(stage: DevStage, index: Int) = "game_${stage.fromWeek}_$index"
