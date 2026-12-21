package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.model.DEV_ITEMS
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

// ───────────────────────────── Özellik kaydı: her özellik tek bir yerde

/** Diğer sekmesindeki kategoriler. Tıbbi olanlar burada değil, Sağlık sekmesinde. */
enum class MoreCategory(val title: String, val icon: ImageVector) {
    BABY("Bebek", LineIcons.Baby),
    HOME("Ev ve aile", LineIcons.Family),
    MEMORIES("Anılar", LineIcons.Image),
    YOU("Sen", LineIcons.Heart),
    SOUNDS("Sesler", LineIcons.Sound),
}

/** Bir özelliğin tek evi: Sağlık sekmesi ya da Diğer'de bir kategori. */
sealed class FeatureHome {
    data object Health : FeatureHome()
    data class More(val category: MoreCategory) : FeatureHome()
    val key: String get() = when (this) { Health -> "HEALTH"; is More -> "MORE:${category.name}" }
}

data class Feature(
    val id: String,
    val name: String,
    val icon: ImageVector,
    val home: FeatureHome,
    val sub: String,
    val synonyms: List<String> = emptyList(),
    val minAgeDays: Int = 0,
    val isNew: Boolean = false,
)

object FeatureRegistry {
    private fun more(c: MoreCategory) = FeatureHome.More(c)
    val all: List<Feature> = listOf(
        // Sağlık sekmesi
        Feature("fever", "Ateş", BtIcons.Ates, FeatureHome.Health, "Ölç ve kaydet", listOf("ateş", "derece", "termometre", "sıcaklık")),
        Feature("symptom", "Belirti", LineIcons.Health, FeatureHome.Health, "Öksürük, kusma, döküntü…", listOf("hasta", "öksürük", "kusma", "ishal", "döküntü")),
        Feature("meds", "İlaç ve vitaminler", BtIcons.Ilac, FeatureHome.Health, "Verilen dozlar", listOf("ilaç", "vitamin", "d vitamini", "demir", "şurup", "takviye")),
        Feature("vaccines", "Aşılar", BtIcons.Asi, FeatureHome.Health, "Takvim ve dönemler", listOf("aşı", "asi")),
        Feature("appts", "Doktor ve randevular", BtIcons.Doktor, FeatureHome.Health, "Randevu, sorular, takvim", listOf("doktor", "randevu", "muayene", "kontrol", "hekim")),
        Feature("report", "Doktor raporu", BtIcons.Rapor, FeatureHome.Health, "PDF oluştur", listOf("rapor", "pdf")),
        Feature("emergency", "Acil durum kartı", LineIcons.Warning, FeatureHome.Health, "Kan grubu · alerji · kişiler", listOf("acil", "kan grubu", "alerji", "telefon")),
        // Bebek
        Feature("dev", "Gelişim", BtIcons.Gelisim, more(MoreCategory.BABY), "Adımlar", listOf("gelişim", "adım", "beceri", "emekleme")),
        Feature("teeth", "Dişler", BtIcons.Dis, more(MoreCategory.BABY), "Çıkan dişler", listOf("diş", "dis")),
        Feature("tummy", "Karın üstü", LineIcons.Baby, more(MoreCategory.BABY), "Günlük hedef", listOf("karın", "tummy"), isNew = true),
        Feature("cry", "Ağlama", LineIcons.Wave, more(MoreCategory.BABY), "Sayaç · örüntü", listOf("kolik", "huzursuz"), isNew = true),
        Feature("solids", "Ek gıda", BtIcons.EkGida, more(MoreCategory.BABY), "Yiyecekler · alerjenler", listOf("yemek", "püre", "mama", "gıda", "alerjen"), minAgeDays = 120, isNew = true),
        Feature("sleepplan", "Uyku planı", LineIcons.Moon, more(MoreCategory.BABY), "7 gecelik adımlar", listOf("uyku eğitimi", "gece"), minAgeDays = 120, isNew = true),
        Feature("routines", "Rutinler", LineIcons.Clock, more(MoreCategory.BABY), "Banyo · uyku öncesi", listOf("rutin", "banyo")),
        Feature("explore", "Keşfet", BtIcons.Kesfet, more(MoreCategory.BABY), "Haftanın rehberi", listOf("rehber", "hafta", "bilgi")),
        // Ev ve aile
        Feature("stock", "Stok", BtIcons.Bez, more(MoreCategory.HOME), "Bez · mama · mendil", listOf("mama", "bez", "mendil", "alışveriş", "liste"), isNew = true),
        Feature("family", "Aile ve bakıcılar", LineIcons.Family, more(MoreCategory.HOME), "Davet · izinler", listOf("eş", "davet", "aile", "paylaş", "senkron")),
        Feature("caregiver", "Bakıcı", LineIcons.Info, more(MoreCategory.HOME), "Devir notu", listOf("bakıcı", "anneanne", "babaanne", "devir"), isNew = true),
        Feature("shift", "Nöbet planı", BtIcons.Nobet, more(MoreCategory.HOME), "Gece sırası", listOf("nöbet", "gece", "sıra")),
        Feature("travel", "Seyahat modu", LineIcons.Calendar, more(MoreCategory.HOME), "Saat farkı · yatma", listOf("seyahat", "uçak", "tatil", "saat farkı"), isNew = true),
        // Anılar
        Feature("memories", "Anılar", BtIcons.Ilkler, more(MoreCategory.MEMORIES), "Fotoğraflar ve ilkler", listOf("fotoğraf", "ilk", "anı")),
        Feature("monthly", "Aylık fotoğraf", BtIcons.Fotograf, more(MoreCategory.MEMORIES), "Rehber · video", listOf("fotoğraf", "ay", "video"), isNew = true),
        Feature("book", "İlk yıl kitabı", LineIcons.Doc, more(MoreCategory.MEMORIES), "Bölümlü PDF", listOf("kitap", "pdf", "albüm"), isNew = true),
        Feature("year", "Yılın özeti", LineIcons.Image, more(MoreCategory.MEMORIES), "Paylaşılabilir kartlar", listOf("özet", "yıl"), minAgeDays = 300, isNew = true),
        // Sen
        Feature("rest", "Sen nasılsın?", LineIcons.Heart, more(MoreCategory.YOU), "Ebeveyn uykusu · mola", listOf("anne", "baba", "yorgun", "uyku", "mola"), isNew = true),
        Feature("voice", "Sesle kayıt", LineIcons.Mic, more(MoreCategory.YOU), "Elleriniz doluyken", listOf("ses", "konuş", "mikrofon")),
        // Sesler
        Feature("sounds", "Uyku sesleri", LineIcons.Sound, more(MoreCategory.SOUNDS), "Beyaz gürültü · ninni", listOf("beyaz gürültü", "ninni", "ses", "müzik", "yağmur")),
    )
    fun byId(id: String) = all.firstOrNull { it.id == id }
    fun inCategory(c: MoreCategory) = all.filter { it.home == FeatureHome.More(c) }
    val moreFeatures get() = all.filter { it.home is FeatureHome.More }
    val defaultPins = listOf("sounds", "memories", "stock", "tummy")

    /** Türkçe harfleri sadeleştirip küçültür: "Aşı" → "asi". */
    fun norm(s: String): String = s.lowercase().map {
        when (it) { 'ı', 'i', 'İ' -> 'i'; 'ş' -> 's'; 'ğ' -> 'g'; 'ü' -> 'u'; 'ö' -> 'o'; 'ç' -> 'c'; else -> it }
    }.joinToString("").trim()

    fun search(q: String): List<Feature> {
        val n = norm(q); if (n.isBlank()) return emptyList()
        return all.map { f ->
            val name = norm(f.name)
            val score = when {
                name.startsWith(n) -> 3
                name.contains(n) -> 2
                f.synonyms.any { norm(it).startsWith(n) || n.startsWith(norm(it)) } -> 1
                else -> 0
            }
            f to score
        }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }
}

// ───────────────────────────── Kalıcı tercihler (yalnız bu telefonda: sync_ öneki)

private const val PINS_KEY = "sync_more_pins"
private const val OPENS_KEY = "sync_feature_opens"
private const val TIP_KEY = "sync_more_tip"           // "tarih|id|kapalı"

internal object FeatureUsage {
    suspend fun opens(repo: Repository): Map<String, Int> = repo.getSetting(OPENS_KEY).orEmpty().split(",")
        .mapNotNull { p -> p.split(":").takeIf { it.size == 2 }?.let { it[0] to (it[1].toIntOrNull() ?: 0) } }.toMap()
    suspend fun recordOpen(repo: Repository, id: String) {
        val m = opens(repo).toMutableMap(); m[id] = (m[id] ?: 0) + 1
        repo.setSetting(OPENS_KEY, m.entries.joinToString(",") { "${it.key}:${it.value}" })
    }
    suspend fun pins(repo: Repository): List<String> {
        val saved = repo.getSetting(PINS_KEY)
        if (saved != null) return saved.split(",").filter { FeatureRegistry.byId(it) != null }.take(4)
        // Varsayılan: en sık açılan 4 özellik (henüz yoksa sabit başlangıç seti).
        val top = opens(repo).entries.sortedByDescending { it.value }.map { it.key }.filter { FeatureRegistry.byId(it) != null }
        return (top + FeatureRegistry.defaultPins).distinct().take(4)
    }
    suspend fun savePins(repo: Repository, ids: List<String>) = repo.setSetting(PINS_KEY, ids.take(4).joinToString(","))
}

// ───────────────────────────── Canlı alt satırlar ve Nini önerisi

private suspend fun liveSubs(repo: Repository): Map<String, String> {
    val out = mutableMapOf<String, String>()
    val today = Repository.today()
    runCatching { repo.milestones().first().size.let { out["memories"] = if (it == 0) "Henüz anı yok" else "$it anı" } }
    runCatching { repo.teeth().first().size.let { out["teeth"] = if (it == 0) "Henüz diş yok" else "$it diş" } }
    runCatching { repo.devDone().first().count { d -> DEV_ITEMS.any { it.key == d.itemKey } }.let { out["dev"] = "$it / ${DEV_ITEMS.size} adım" } }
    runCatching {
        val day = repo.eventsForDay(today).first()
        day.count { it.type == "TUMMY" }.let { out["tummy"] = if (it == 0) "Bugün henüz yok" else "Bugün $it kez" }
        day.count { it.type == "CRY" }.takeIf { it > 0 }?.let { out["cry"] = "Bugün $it kayıt" }
    }
    runCatching { repo.getSetting("stock_diaper")?.substringBefore("|")?.toIntOrNull()?.let { out["stock"] = "Son sayım: $it bez" } }
    runCatching { repo.getSetting("emergency_blood")?.takeIf { it.isNotBlank() }?.let { out["emergency"] = "Kan grubu $it" } }
    return out
}

internal data class NiniTip(val featureId: String, val text: String)

/** Yaşa ve son kayıtlara göre günde en çok bir öneri; kapatılınca o gün çıkmaz. */
private suspend fun niniTip(repo: Repository, ageDays: Int): NiniTip? {
    val today = Repository.today().toString()
    val saved = repo.getSetting(TIP_KEY).orEmpty().split("|")
    if (saved.getOrNull(0) == today) {
        if (saved.getOrNull(2) == "1") return null
        return tipFor(saved.getOrNull(1).orEmpty(), ageDays)
    }
    val events = runCatching { repo.eventsForDay(Repository.today()).first() }.getOrDefault(emptyList())
    val months = ageDays / 30
    val candidates = buildList {
        if (ageDays in 7..180 && events.none { it.type == "TUMMY" }) add("tummy")
        if (ageDays in 150..240 && repo.getSetting("solids_started").isNullOrBlank() &&
            runCatching { repo.eventsOfType("FOOD", 1).first().isEmpty() }.getOrDefault(true)) add("solids")
        if (repo.getSetting("monthly_photo_$months").isNullOrBlank()) add("monthly")
        if ((repo.getSetting("stock_diaper")?.substringBefore("|")?.toIntOrNull() ?: 99) < 15) add("stock")
        if (repo.getSetting("emergency_blood").isNullOrBlank()) add("emergency")
    }
    val pick = candidates.firstOrNull() ?: return null
    repo.setSetting(TIP_KEY, "$today|$pick|0")
    return tipFor(pick, ageDays)
}

private fun tipFor(id: String, ageDays: Int): NiniTip? = when (id) {
    "tummy" -> NiniTip(id, "Bugün karın üstü zamanı henüz kaydedilmedi. Uyanıkken kısa bir deneme iyi gelebilir.")
    "solids" -> NiniTip(id, "Ek gıdaya geçiş dönemi yaklaşıyor. İlk tatları ve olası alerjenleri buradan takip edebilirsin.")
    "monthly" -> NiniTip(id, "${ageDays / 30}. ayın fotoğrafı henüz çekilmedi. Geçen ayın açısıyla çekmek ister misin?")
    "stock" -> NiniTip(id, "Bez stoğu azalıyor gibi görünüyor. Listeye eklemek ister misin?")
    "emergency" -> NiniTip(id, "Acil durum kartı boş. Kan grubu ve bir telefon eklemek bir dakika sürer.")
    else -> null
}

// ───────────────────────────── Diğer ana ekranı

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoreHub(
    repo: Repository,
    baby: Baby,
    onOpen: (String) -> Unit,
    onCategory: (MoreCategory) -> Unit,
    onSettings: () -> Unit,
    onAssistant: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val ageDays = runCatching { LocalDate.parse(baby.birthDate.take(10)).daysUntil(Repository.today()) }.getOrDefault(0)
    var query by remember { mutableStateOf("") }
    var pins by remember { mutableStateOf<List<String>>(emptyList()) }
    var subs by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var opens by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var tip by remember { mutableStateOf<NiniTip?>(null) }
    LaunchedEffect(repo, baby.id) {
        pins = FeatureUsage.pins(repo); opens = FeatureUsage.opens(repo)
        subs = liveSubs(repo); tip = niniTip(repo, ageDays)
    }
    fun sub(f: Feature) = subs[f.id] ?: f.sub
    LazyColumn(modifier.fillMaxSize().background(c.background), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { TabTopBar(repo, baby, null, extra = listOf(TopBarAction(GearIcon, "Ayarlar", onSettings))) }
        item {
            // Arama
            Row(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
                    .background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(androidx.compose.material.icons.Icons.Filled.Search, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Özellik ara (ör. mama, aşı)", fontSize = 16.sp, color = c.textMuted)
                    BasicTextField(query, { query = it.take(40) }, singleLine = true, cursorBrush = SolidColor(c.action),
                        textStyle = TextStyle(fontSize = 16.sp, color = c.textStrong), modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Özellik ara" })
                }
                if (query.isNotEmpty()) Icon(LineIcons.Close, "Aramayı temizle", tint = c.textMuted,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable { query = "" }.padding(12.dp))
            }
        }
        if (query.isNotBlank()) {
            val results = FeatureRegistry.search(query)
            if (results.isEmpty()) item {
                Column(Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NiniMascot(NiniState.THINK, size = 48.dp)
                        Text("“$query” için bir özellik bulamadım. Nini'ye sesle sormak ister misin?", fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                    }
                    PrimaryAction("Nini'ye sor") { onAssistant() }
                }
            } else item {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))) {
                    results.forEachIndexed { i, f ->
                        if (i > 0) Box(Modifier.padding(start = 60.dp).fillMaxWidth().height(1.dp).background(c.border))
                        FeatureRow(f, if (f.home == FeatureHome.Health) "Sağlık sekmesinde" else sub(f), pinned = null, isNew = false, onPin = {}) { onOpen(f.id) }
                    }
                }
            }
            return@LazyColumn
        }
        // Sık arananlar (en çok açılanlar)
        item {
            val frequent = opens.entries.sortedByDescending { it.value }.mapNotNull { FeatureRegistry.byId(it.key) }.take(4)
                .ifEmpty { listOf("vaccines", "stock", "fever", "sounds").mapNotNull { FeatureRegistry.byId(it) } }
            FlowRow(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                frequent.forEach { f ->
                    Text(f.name, fontSize = 14.sp, color = c.textStrong, modifier = Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp))
                        .background(c.surfaceSubtle).clickable { query = f.name }.padding(horizontal = 14.dp, vertical = 10.dp))
                }
            }
        }
        // Sabitlediklerin
        item {
            SectionTitle("Sabitlediklerin", if (pins.size > 1) "Sıralamak için basılı tutup sürükle" else null)
            if (pins.isEmpty()) Text("Kategorilerdeki ☆ ile en çok 4 özellik sabitleyebilirsin.", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp))
            else PinnedRow(pins, ::sub, onOpen = onOpen) { reordered -> pins = reordered; scope.launch { FeatureUsage.savePins(repo, reordered) } }
        }
        // Nini önerisi
        tip?.let { t ->
            FeatureRegistry.byId(t.featureId)?.let { f ->
                item {
                    Row(
                        Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.actionContainer)
                            .clickable { onOpen(f.id) }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        NiniMascot(NiniState.HAPPY, size = 52.dp)
                        Column(Modifier.weight(1f)) {
                            Text("Nini'nin önerisi", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted)
                            Text(t.text, fontSize = 15.sp, color = c.textStrong)
                            Text("${f.name} →", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.padding(top = 4.dp))
                        }
                        Icon(LineIcons.Close, "Öneriyi bugün için kapat", tint = c.textMuted, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(22.dp))
                            .clickable { tip = null; scope.launch { repo.setSetting(TIP_KEY, "${Repository.today()}|${t.featureId}|1") } }.padding(12.dp))
                    }
                }
            }
        }
        // Tümü: kategoriler
        item {
            SectionTitle("Tümü", null)
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MoreCategory.entries.chunked(2).forEach { row ->
                    Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { cat ->
                            val items = FeatureRegistry.inCategory(cat).filter { ageDays >= it.minAgeDays }
                            val newCount = items.count { it.isNew && (opens[it.id] ?: 0) == 0 }
                            Column(
                                Modifier.weight(1f).fillMaxHeight().heightIn(min = 96.dp).clip(RoundedCornerShape(14.dp)).background(c.surface)
                                    .border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable(role = Role.Button) { onCategory(cat) }.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(cat.icon, null, tint = c.textStrong, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.weight(1f))
                                    if (newCount > 0) NewBadge()
                                }
                                Text(cat.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                                Text("${items.size} özellik", fontSize = 13.sp, color = c.textMuted)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Text("Ateş, ilaç, aşı ve doktor işleri Sağlık sekmesinde.", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp))
        }
    }
}

@Composable
private fun SectionTitle(t: String, hint: String?) {
    val c = LocalBebekColors.current
    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp).fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(t, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
        hint?.let { Text(it, fontSize = 12.sp, color = c.textMuted) }
    }
}

@Composable
private fun NewBadge() {
    val c = LocalBebekColors.current
    Text("Yeni", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.actionContent,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(c.action).padding(horizontal = 7.dp, vertical = 2.dp))
}

/** Sabitlenenler: basılı tut + sürükle ile yeniden sıralanır. */
@Composable
private fun PinnedRow(pins: List<String>, sub: (Feature) -> String, onOpen: (String) -> Unit, onReorder: (List<String>) -> Unit) {
    val c = LocalBebekColors.current
    var order by remember(pins) { mutableStateOf(pins) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var slot by remember { mutableIntStateOf(1) }
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        order.forEach { id ->
            val f = FeatureRegistry.byId(id) ?: return@forEach
            val isDrag = dragging == id
            Column(
                Modifier.weight(1f).fillMaxHeight().heightIn(min = 104.dp)
                    .onSizeChanged { slot = it.width + 8 }
                    .graphicsLayer { if (isDrag) { translationX = dragX; scaleX = 1.05f; scaleY = 1.05f; shadowElevation = 12f } }
                    .clip(RoundedCornerShape(14.dp)).background(if (isDrag) c.actionContainer else c.surface)
                    .border(if (isDrag) 2.dp else 1.dp, if (isDrag) c.action else c.border, RoundedCornerShape(14.dp))
                    .pointerInput(order) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragging = id; dragX = 0f },
                            onDrag = { ch, d -> ch.consume(); dragX += d.x },
                            onDragEnd = {
                                val from = order.indexOf(id)
                                val to = (from + kotlin.math.round(dragX / slot).toInt()).coerceIn(0, order.lastIndex)
                                if (to != from) { order = order.toMutableList().apply { add(to, removeAt(from)) }; onReorder(order) }
                                dragging = null; dragX = 0f
                            },
                            onDragCancel = { dragging = null; dragX = 0f },
                        )
                    }
                    .clickable(role = Role.Button) { onOpen(id) }.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(f.icon, null, tint = c.textStrong, modifier = Modifier.size(22.dp))
                Text(f.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(sub(f), fontSize = 11.sp, color = c.textMuted, maxLines = 2)
            }
        }
        repeat(4 - order.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun FeatureRow(f: Feature, sub: String, pinned: Boolean?, isNew: Boolean, onPin: () -> Unit, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick).padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { Icon(f.icon, null, tint = c.textStrong, modifier = Modifier.size(22.dp)) }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(f.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                if (isNew) NewBadge()
            }
            Text(sub, fontSize = 13.sp, color = c.textMuted, maxLines = 1)
        }
        if (pinned != null) Text(if (pinned) "★" else "☆", fontSize = 22.sp, color = if (pinned) c.action else c.textMuted,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Switch, onClick = onPin)
                .semantics { contentDescription = if (pinned) "${f.name} sabitlemesini kaldır" else "${f.name} sabitle" }
                .padding(top = 10.dp).offset(x = 14.dp))
        else Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.padding(end = 12.dp).size(18.dp))
    }
}

// ───────────────────────────── Kategori sayfası

@Composable
internal fun MoreCategoryPage(repo: Repository, baby: Baby, category: MoreCategory, onOpen: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val ageDays = runCatching { LocalDate.parse(baby.birthDate.take(10)).daysUntil(Repository.today()) }.getOrDefault(0)
    var pins by remember { mutableStateOf<List<String>>(emptyList()) }
    var subs by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var opens by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var full by remember { mutableStateOf(false) }
    LaunchedEffect(repo) { pins = FeatureUsage.pins(repo); subs = liveSubs(repo); opens = FeatureUsage.opens(repo) }
    val all = FeatureRegistry.inCategory(category)
    val ready = all.filter { ageDays >= it.minAgeDays }
    val later = all - ready.toSet()
    LazyColumn(modifier.fillMaxSize().background(c.background), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { FeatureHeader(category.title, "${ready.size} özellik", NiniState.HAPPY, onBack) }
        item {
            Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))) {
                ready.forEachIndexed { i, f ->
                    if (i > 0) Box(Modifier.padding(start = 62.dp).fillMaxWidth().height(1.dp).background(c.border))
                    val pinned = f.id in pins
                    FeatureRow(f, subs[f.id] ?: f.sub, pinned = pinned, isNew = f.isNew && (opens[f.id] ?: 0) == 0, onPin = {
                        val next = when { pinned -> pins - f.id; pins.size >= 4 -> { full = true; pins }; else -> pins + f.id }
                        if (next != pins) { full = false; pins = next; scope.launch { FeatureUsage.savePins(repo, next) } }
                    }) { onOpen(f.id) }
                }
            }
            if (full) Text("En çok 4 özellik sabitlenebilir. Önce birini kaldır.", fontSize = 14.sp, color = c.warning, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp))
        }
        if (later.isNotEmpty()) item {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                Text("Henüz zamanı gelmeyenler", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted)
                later.forEach { f ->
                    Text("${f.name} · yaklaşık ${(f.minAgeDays + 15) / 30}. ayda açılır", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}
