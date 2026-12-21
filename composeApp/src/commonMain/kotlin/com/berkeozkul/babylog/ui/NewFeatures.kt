package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant

/*
 * "Yeni özellikler" panosundan ilk modüller: karın üstü, ağlama, stok, acil durum kartı.
 * Kayıtlar mevcut olay tablosuna (TUMMY, CRY) ve aileyle eşitlenen ayarlara yazılır.
 */

private val tabular = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
private fun msOf(t: LocalDateTime) = t.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
private fun mmss(sec: Long) = "${(sec / 60).toString().padStart(2, '0')}:${(sec % 60).toString().padStart(2, '0')}"
private fun hm(t: LocalDateTime) = "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
private fun agoText(t: LocalDateTime?): String {
    t ?: return "kayıt yok"
    val m = ((msOf(Repository.now()) - msOf(t)) / 60_000).toInt().coerceAtLeast(0)
    return if (m >= 60) "${m / 60} sa ${m % 60} dk önce" else "$m dk önce"
}
private fun minsIn(detail: String?) = Regex("(\\d+)\\s*(dk|sa)").findAll(detail.orEmpty())
    .sumOf { (it.groupValues[1].toIntOrNull() ?: 0) * if (it.groupValues[2] == "sa") 60 else 1 }

/** Başlık satırı: sol başlık/alt yazı, sağ üstte bağlama uygun Nini. */
@Composable
internal fun FeatureHeader(title: String, sub: String, nini: NiniState, onBack: () -> Unit) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
            BebekIcon(BebekIcons.ChevronLeft, "Geri", size = 22.dp, tint = c.textStrong)
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(sub, fontSize = 13.sp, color = c.textMuted)
        }
        NiniMascot(nini, 56.dp, priority = 5)
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
        .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp)) { content() }
}

@Composable
private fun Caps(text: String) {
    val c = LocalBebekColors.current
    Text(text.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
}

@Composable
private fun NiniNote(text: String) {
    val c = LocalBebekColors.current
    Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.actionContainer).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NiniMascot(NiniState.NOD, 32.dp, priority = 4)
        Text(text, fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong, modifier = Modifier.weight(1f))
    }
}

/** Basit gün çubukları; değerler tabular sayıyla da yazılır (yalnızca boy/renkle değil). */
@Composable
private fun DayBars(labels: List<String>, values: List<Int>, goal: Int? = null, highlight: Int = labels.lastIndex) {
    val c = LocalBebekColors.current
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(goal ?: 1).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        labels.forEachIndexed { i, l ->
            val v = values.getOrElse(i) { 0 }
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Text("$v", fontSize = 11.sp, color = c.textMuted, style = tabular)
                Box(Modifier.padding(top = 2.dp).fillMaxWidth().height((70f * v / max).dp.coerceAtLeast(2.dp)).clip(RoundedCornerShape(4.dp))
                    .background(if (i == highlight) c.action else c.action.copy(alpha = 0.35f)))
                Text(l, fontSize = 11.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

private val TR_DAYS = listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz")
private fun last7(today: LocalDate) = (6 downTo 0).map { today.minus(DatePeriod(days = it)) }

// ───────────────────────────── 2. Karın üstü

private const val TUMMY_GOAL_KEY = "tummy_goal_min"

@Composable
internal fun TummyTimePage(repo: Repository, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    var events by remember { mutableStateOf<List<Event>>(emptyList()) }
    var goal by remember { mutableIntStateOf(20) }
    var startedAt by remember { mutableStateOf<LocalDateTime?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) {
        events = repo.eventsSince(today.minus(DatePeriod(days = 6)).toString()).filter { it.type == "TUMMY" }
        goal = repo.getSetting(TUMMY_GOAL_KEY)?.toIntOrNull() ?: 20
    }
    var now by remember { mutableStateOf(Repository.now()) }
    LaunchedEffect(startedAt) { while (startedAt != null) { now = Repository.now(); delay(1000) } }
    val days = last7(today)
    val perDay = days.map { d -> events.filter { it.at.startsWith(d.toString()) }.sumOf { minsIn(it.detail) } }
    val todayMin = perDay.last()
    val hit = perDay.count { it >= goal }
    Column(modifier.fillMaxWidth().background(c.background).androidx_verticalScroll()) {
        FeatureHeader("Karın üstü", "Günde birkaç kısa seans yeter", NiniState.TUMMY, onBack)
        Card {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(108.dp).semantics { contentDescription = "Bugün $todayMin dakika, hedef $goal" }, contentAlignment = Alignment.Center) {
                    val p = (todayMin.toFloat() / goal).coerceIn(0f, 1f)
                    Canvas(Modifier.size(108.dp)) {
                        val sw = 10.dp.toPx()
                        drawArc(c.border, -90f, 360f, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw))
                        drawArc(c.action, -90f, 360f * p, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$todayMin / $goal", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = tabular)
                        Text("dakika", fontSize = 12.sp, color = c.textMuted)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text("bugün", fontSize = 13.sp, color = c.textMuted)
                    val s = startedAt
                    if (s != null) {
                        Text("Şu an", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
                        Text(mmss((msOf(now) - msOf(s)) / 1000), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = tabular)
                    } else Text(if (todayMin >= goal) "✓ Hedef tamam" else "Hedefe ${goal - todayMin} dk", fontSize = 16.sp, color = c.textStrong, modifier = Modifier.padding(top = 6.dp))
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15, 20, 30).forEach { g ->
                            Text("$g dk", fontSize = 13.sp, color = if (g == goal) c.actionContent else c.textStrong, modifier = Modifier.heightIn(min = 32.dp)
                                .clip(RoundedCornerShape(16.dp)).background(if (g == goal) c.action else c.surfaceSubtle)
                                .clickable { goal = g; scope.launch { repo.setSetting(TUMMY_GOAL_KEY, g.toString()) } }.padding(horizontal = 10.dp, vertical = 7.dp))
                        }
                    }
                }
            }
            val s = startedAt
            PrimaryAction(if (s == null) "Başlat" else "Bitir") {
                if (s == null) startedAt = Repository.now() else {
                    val mins = ((msOf(Repository.now()) - msOf(s)) / 60_000).toInt().coerceAtLeast(1)
                    startedAt = null
                    scope.launch { EventClock.set(s); repo.addEvent("TUMMY", "$mins dk"); tick++ }
                }
            }
        }
        Caps("Son 7 gün (dk)")
        Card {
            DayBars(days.map { TR_DAYS[it.dayOfWeek.ordinal] }, perDay, goal)
            Text("Hedef 7 günün $hit gününde tuttu.", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────────── 3. Ağlama

private const val CRY_ACTIVE_KEY = "cry_active"

@Composable
internal fun CryPage(repo: Repository, onBack: () -> Unit, onSounds: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    var started by remember { mutableStateOf<LocalDateTime?>(null) }
    var lastFeed by remember { mutableStateOf<LocalDateTime?>(null) }
    var lastDiaper by remember { mutableStateOf<LocalDateTime?>(null) }
    var cries by remember { mutableStateOf<List<Event>>(emptyList()) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) {
        started = repo.getSetting(CRY_ACTIVE_KEY)?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        fun p(e: Event?) = e?.let { runCatching { LocalDateTime.parse(it.at) }.getOrNull() }
        lastFeed = listOfNotNull(p(repo.lastEventOfType("FEED")), p(repo.lastEventOfType("NURSE"))).maxOrNull()
        lastDiaper = p(repo.lastEventOfType("DIAPER"))
        cries = repo.eventsSince(today.minus(DatePeriod(days = 6)).toString()).filter { it.type == "CRY" }
    }
    var now by remember { mutableStateOf(Repository.now()) }
    LaunchedEffect(started) { while (started != null) { now = Repository.now(); delay(1000) } }
    val hours = (10..22).toList()
    val byHour = hours.map { h -> cries.count { runCatching { LocalDateTime.parse(it.at).hour }.getOrNull() == h } }
    Column(modifier.fillMaxWidth().background(c.background).androidx_verticalScroll()) {
        FeatureHeader("Ağlama", "Nini yanında; birlikte deneyelim", NiniState.CALM, onBack)
        Card {
            val s = started
            if (s != null) {
                Text("Ağlıyor · başladı ${hm(s)}", fontSize = 14.sp, color = c.textMuted)
                Text(mmss((msOf(now) - msOf(s)) / 1000), fontSize = 40.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = tabular)
            } else Text("Ağlama başladığında süreyi tut; örüntü zamanla çıkar.", fontSize = 15.sp, color = c.textStrong)
            Text("Son beslenme ${agoText(lastFeed)} · bez ${agoText(lastDiaper)}", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
            PrimaryAction(if (s == null) "Ağlama başladı" else "Sakinleşti") {
                scope.launch {
                    if (s == null) repo.setSetting(CRY_ACTIVE_KEY, Repository.now().toString())
                    else {
                        val mins = ((msOf(Repository.now()) - msOf(s)) / 60_000).toInt().coerceAtLeast(1)
                        repo.setSetting(CRY_ACTIVE_KEY, "")
                        EventClock.set(s); repo.addEvent("CRY", "$mins dk")
                    }
                    tick++
                }
            }
        }
        Caps("Ne denesek?")
        Card {
            listOf(
                Triple("5S", "Kundak, yan yatış, şşş, sallama, emme", null),
                Triple("Beyaz gürültü", "Uyku seslerini açar", onSounds),
                Triple("Ninni", "Uyku seslerini açar", onSounds),
                Triple("Gaz kontrolü", "Bisiklet hareketi, karın masajı", null),
            ).forEach { (t, d, go) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).then(if (go != null) Modifier.clickable(onClick = go) else Modifier).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        Text(d, fontSize = 13.sp, color = c.textMuted)
                    }
                    if (go != null) Text("Aç ›", fontSize = 14.sp, color = c.action)
                }
            }
        }
        Caps("Örüntü · son 7 gün")
        Card {
            if (cries.isEmpty()) Text("Henüz ağlama kaydı yok. Birkaç kayıttan sonra hangi saatlerde daha huzursuz olduğu burada görünür.", fontSize = 14.sp, color = c.textMuted)
            else {
                val peak = hours.indices.maxByOrNull { i -> byHour[i] + byHour.getOrElse(i + 1) { 0 } }!!
                DayBars(hours.map { "$it" }, byHour, highlight = peak)
                Text("${hours[peak]}:00–${hours[peak] + 2}:00 arası daha huzursuz. Rutini biraz öne almayı deneyebilirsin.",
                    fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────────── 6. Stok

/** "stock_<ad>" = "miktar|güncellendiği an|birim". Bez stoğu, o andan sonraki bez kayıtları kadar düşer. */
private data class StockItem(val key: String, val name: String, val unit: String, val perPack: Int)
private val STOCK_ITEMS = listOf(StockItem("diaper", "Bez", "adet", 1), StockItem("formula", "Mama", "kutu", 0), StockItem("wipes", "Islak mendil", "paket", 0))

@Composable
internal fun StockPage(repo: Repository, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    var tick by remember { mutableIntStateOf(0) }
    var stock by remember { mutableStateOf<Map<String, Pair<Int, LocalDateTime>>>(emptyMap()) }
    var diaperEvents by remember { mutableStateOf<List<Event>>(emptyList()) }
    LaunchedEffect(tick) {
        stock = STOCK_ITEMS.mapNotNull { s ->
            repo.getSetting("stock_${s.key}")?.split("|")?.takeIf { it.size >= 2 }?.let { p ->
                val n = p[0].toIntOrNull() ?: return@let null
                val at = runCatching { LocalDateTime.parse(p[1]) }.getOrNull() ?: return@let null
                s.key to (n to at)
            }
        }.toMap()
        diaperEvents = repo.eventsSince(today.minus(DatePeriod(days = 14)).toString()).filter { it.type == "DIAPER" }
    }
    val avgDiaper = diaperEvents.filter { it.at >= today.minus(DatePeriod(days = 7)).toString() }.size / 7.0
    fun left(key: String): Int? = stock[key]?.let { (n, at) ->
        if (key == "diaper") (n - diaperEvents.count { it.at > at.toString() }).coerceAtLeast(0) else n
    }
    val diaperDays = left("diaper")?.let { l -> if (avgDiaper > 0) (l / avgDiaper).toInt() else null }
    // Alışveriş listesi: aileyle eşitlenir; satırlar "ad".
    var shopping by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(tick) { shopping = repo.getSetting("shopping_list").orEmpty().lines().filter { it.isNotBlank() } }
    fun setList(l: List<String>) { shopping = l; scope.launch { repo.setSetting("shopping_list", l.joinToString("\n")) } }
    Column(modifier.fillMaxWidth().background(c.background).androidx_verticalScroll()) {
        FeatureHeader("Stok", "Bez kayıtlarından otomatik düşer", NiniState.DIAPER, onBack)
        if (diaperDays != null && diaperDays < 5) {
            NiniNote("Bezler ~$diaperDays gün içinde bitebilir. Günde ortalama ${trNum(avgDiaper)} bez kullanıyorsunuz.")
            if ("Bez" !in shopping) SecondaryAction("✓ Listeye ekle", Modifier.padding(horizontal = 20.dp)) { setList(shopping + "Bez") }
        }
        STOCK_ITEMS.forEach { s ->
            val l = left(s.key)
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        val days = if (s.key == "diaper") diaperDays?.let { " · ~$it gün" }.orEmpty() else ""
                        Text(if (l == null) "Henüz girilmedi" else "$l ${s.unit}$days", fontSize = 14.sp, color = if (s.key == "diaper" && diaperDays != null && diaperDays < 5) c.warning else c.textMuted, style = tabular)
                    }
                    fun set(n: Int) = scope.launch { repo.setSetting("stock_${s.key}", "${n.coerceAtLeast(0)}|${Repository.now()}"); tick++ }
                    val step = if (s.key == "diaper") 10 else 1
                    listOf("−" to -step, "+" to step).forEach { (lbl, d) ->
                        Box(Modifier.padding(start = 8.dp).size(48.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, c.border, RoundedCornerShape(12.dp))
                            .clickable { set((l ?: 0) + d) }.semantics { contentDescription = "${s.name} ${if (d > 0) "artır" else "azalt"} $step" },
                            contentAlignment = Alignment.Center) { Text(lbl, fontSize = 22.sp, color = c.textStrong) }
                    }
                }
                if (s.key == "diaper") Text("Bez ±10 adet; her bez kaydı stoktan 1 düşer.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
                if (s.name !in shopping) Text("+ Alışveriş listesine ekle", fontSize = 14.sp, color = c.action, modifier = Modifier.padding(top = 6.dp).heightIn(min = 40.dp)
                    .clickable { setList(shopping + s.name) }.padding(vertical = 10.dp))
            }
        }
        Caps("Alışveriş listesi")
        Card {
            if (shopping.isEmpty()) Text("Liste boş.", fontSize = 14.sp, color = c.textMuted)
            shopping.forEach { item ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { setList(shopping - item) }.semantics { contentDescription = "$item, alındı olarak işaretle" },
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("☐  $item", fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                    Text("Alındı", fontSize = 14.sp, color = c.action)
                }
            }
            Text("Liste aileyle paylaşılır; alınan ürüne dokununca listeden çıkar.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun trNum(d: Double) = ((d * 10).toInt() / 10.0).toString().replace('.', ',').removeSuffix(",0")

// ───────────────────────────── 7. Acil durum kartı

private val EMERGENCY_FIELDS = listOf(
    "emergency_blood" to "Kan grubu (ör. A Rh+)",
    "emergency_allergy" to "Alerjiler ve dikkat",
    "emergency_doctor" to "Doktor adı",
    "emergency_doctor_phone" to "Doktor telefonu",
)
private const val CONTACTS_KEY = "emergency_contacts"   // satır başına "ad|telefon"

private fun parseContacts(raw: String): List<Pair<String, String>> =
    raw.lines().mapNotNull { l -> l.split("|").takeIf { it.size >= 2 }?.let { it[0] to it[1] } }

@Composable
internal fun EmergencyCardPage(repo: Repository, babyBirth: String, backupIo: com.berkeozkul.babylog.data.BackupIo?, babyName: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    var values by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var weight by remember { mutableStateOf<Double?>(null) }
    var editing by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var contacts by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(tick) {
        values = EMERGENCY_FIELDS.associate { (k, _) -> k to repo.getSetting(k).orEmpty() }
        // Eski tek ebeveyn alanı varsa listeye taşı.
        contacts = parseContacts(repo.getSetting(CONTACTS_KEY).orEmpty()).ifEmpty {
            val n = repo.getSetting("emergency_parent").orEmpty(); val p = repo.getSetting("emergency_parent_phone").orEmpty()
            if (p.isNotBlank()) listOf(n to p) else emptyList()
        }
        // Kilit ekranı / ana ekran widget'ı güncel kalsın (widget ilk kişiyi gösterir).
        backupIo?.publishEmergencyCard(values + mapOf("emergency_name" to babyName,
            "emergency_parent" to contacts.firstOrNull()?.first.orEmpty(), "emergency_parent_phone" to contacts.firstOrNull()?.second.orEmpty()))
        weight = repo.latestGrowth()?.weightKg
    }
    fun v(k: String) = values[k].orEmpty()
    fun call(n: String) = runCatching { uri.openUri("tel:" + n.filter { it.isDigit() || it == '+' }) }
    Column(modifier.fillMaxWidth().background(c.background).androidx_verticalScroll()) {
        FeatureHeader("Acil durum kartı", "Telefonu kim tutarsa hızlıca görsün", NiniState.MEDICINE, onBack)
        Card {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("Kan grubu" to v("emergency_blood").ifBlank { "—" },
                    "Kilo" to (weight?.let { trNum(it) + " kg" } ?: "—"),
                    "Doğum" to runCatching { trShortDate(LocalDate.parse(babyBirth.take(10))) }.getOrDefault("—")).forEach { (l, x) ->
                    Column(Modifier.weight(1f)) {
                        Text(l, fontSize = 12.sp, color = c.textMuted)
                        Text(x, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = tabular)
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.warningContainer).padding(16.dp)) {
            Text("⚠ Alerjiler ve dikkat", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(v("emergency_allergy").ifBlank { "Bilinen alerji girilmedi." }, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.padding(top = 4.dp))
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CallRow("Acil · 112", null, danger = true) { call("112") }
            if (v("emergency_doctor_phone").isNotBlank()) CallRow(v("emergency_doctor").ifBlank { "Doktor" }, v("emergency_doctor_phone")) { call(v("emergency_doctor_phone")) }
            contacts.forEach { (n, p) -> CallRow(n.ifBlank { "Yakın" }, p) { call(p) } }
        }
        SecondaryAction("Bilgileri düzenle", Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { editing = true }
        Spacer(Modifier.height(24.dp))
    }
    if (editing) {
        var draft by remember { mutableStateOf(values) }
        var people by remember { mutableStateOf(contacts.ifEmpty { listOf("" to "") }) }
        DesignSheet("Acil durum bilgileri", { editing = false }) {
            EMERGENCY_FIELDS.forEach { (k, label) ->
                FieldLabel(label, top = 12)
                DesignInput(draft[k].orEmpty(), { draft = draft + (k to it) }, "")
            }
            FieldLabel("Aranacak kişiler (ebeveynler, yakınlar)", top = 16)
            people.forEachIndexed { i, (n, p) ->
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { DesignInput(n, { v -> people = people.toMutableList().also { it[i] = v.replace("|", " ") to p } }, "Ad (ör. Anne)") }
                    Box(Modifier.weight(1f)) { DesignInput(p, { v -> people = people.toMutableList().also { it[i] = n to v.filter { ch -> ch.isDigit() || ch in "+ " } } }, "Telefon") }
                    Text("✕", fontSize = 18.sp, color = c.textMuted, textAlign = TextAlign.Center,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable { people = people.filterIndexed { j, _ -> j != i } }
                            .semantics { contentDescription = "Kişiyi kaldır" }.padding(top = 12.dp))
                }
            }
            SecondaryAction("+ Kişi ekle", Modifier.padding(top = 8.dp)) { people = people + ("" to "") }
            PrimaryAction("Kaydet", top = 16.dp) {
                scope.launch {
                    draft.forEach { (k, x) -> if (EMERGENCY_FIELDS.any { it.first == k }) repo.setSetting(k, x.trim()) }
                    val clean = people.map { it.first.trim() to it.second.trim() }.filter { it.second.isNotBlank() }
                    repo.setSetting(CONTACTS_KEY, clean.joinToString("\n") { "${it.first}|${it.second}" })
                    repo.setSetting("emergency_parent", clean.firstOrNull()?.first.orEmpty())
                    repo.setSetting("emergency_parent_phone", clean.firstOrNull()?.second.orEmpty())
                    editing = false; tick++
                }
            }
        }
    }
}

@Composable
private fun CallRow(title: String, number: String?, danger: Boolean = false, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp)).background(if (danger) c.error else c.surface)
        .border(1.dp, if (danger) c.error else c.border, RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (danger) Color.White else c.textStrong)
            if (number != null) Text(number, fontSize = 13.sp, color = c.textMuted, style = tabular)
        }
        Text("Ara", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (danger) Color.White else c.action, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
    }
}

@Composable
private fun Modifier.androidx_verticalScroll(): Modifier =
    this.then(Modifier.fillMaxWidth()).verticalScroll(androidx.compose.foundation.rememberScrollState())
