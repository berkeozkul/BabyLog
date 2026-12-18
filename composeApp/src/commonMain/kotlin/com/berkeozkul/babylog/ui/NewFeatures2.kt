package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/* "Yeni özellikler" 2. parti: ek gıda ve alerjen, uyku planı, ebeveyn uykusu, yılın özeti. */

private val tnum = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")

@Composable
private fun Header2(title: String, sub: String, nini: NiniState, onBack: () -> Unit) {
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
private fun Box2(content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
        .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp)) { content() }
}

@Composable
private fun Label2(t: String) {
    val c = LocalBebekColors.current
    Text(t.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
}

@Composable
private fun Tip(text: String, nini: NiniState = NiniState.NOD) {
    val c = LocalBebekColors.current
    Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.actionContainer).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NiniMascot(nini, 32.dp, priority = 4)
        Text(text, fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Chip2(text: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Text((if (on) "✓ " else "") + text, fontSize = 14.sp, color = if (on) c.actionContent else c.textStrong,
        modifier = Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(if (on) c.action else c.surfaceSubtle)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp))
}


// ───────────────────────────── 1. Ek gıda ve alerjen

private val ALLERGENS = listOf("Yumurta", "Süt ürn.", "Fıstık", "Buğday", "Balık")
private fun allergenOf(food: String): String? {
    val f = food.lowercase()
    return when {
        "yumurta" in f -> "Yumurta"
        listOf("yoğurt", "süt", "peynir", "kefir", "tereyağ").any { it in f } -> "Süt ürn."
        listOf("fıstık", "yer fıstığı").any { it in f } -> "Fıstık"
        listOf("buğday", "ekmek", "makarna", "irmik", "bulgur").any { it in f } -> "Buğday"
        listOf("balık", "somon", "levrek", "hamsi").any { it in f } -> "Balık"
        else -> null
    }
}
private fun foodName(e: Event) = e.detail.orEmpty().substringBefore("·").trim().replaceFirstChar { it.uppercase() }
private fun reactionOf(e: Event): String? = listOf("Kızarıklık", "Kusma", "Gaz").firstOrNull { e.detail.orEmpty().contains(it) }

@Composable
internal fun SolidsPage(repo: Repository, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val c = LocalBebekColors.current
    val today = Repository.today()
    var foods by remember { mutableStateOf<List<Event>>(emptyList()) }
    LaunchedEffect(tick) { foods = repo.eventsSince(today.minus(DatePeriod(days = 365)).toString()).filter { it.type == "FOOD" } }
    val byFood = foods.groupBy { foodName(it) }.filterKeys { it.isNotBlank() }
    fun firstDay(n: String) = byFood[n]!!.minOf { it.at.take(10) }.let { LocalDate.parse(it) }
    val latest = byFood.keys.maxByOrNull { firstDay(it) }
    val latestDay = latest?.let { firstDay(it).let { d -> d.toEpochDays() - 0 }.let { (today.toEpochDays() - it + 1) } }
    val week = byFood.keys.filter { byFood[it]!!.any { e -> e.at.take(10) >= today.minus(DatePeriod(days = 7)).toString() } }
    Column(modifier.fillMaxWidth().background(c.background).verticalScroll(rememberScrollState())) {
        Header2("Ek gıda", "${byFood.size} yiyecek denendi", NiniState.SPOON, onBack)
        if (latest != null && latestDay != null) {
            if (latestDay <= 3) Tip("$latest $latestDay. günde. Yeni bir yiyeceği denemeden önce 3 gün aynı yiyecekle devam etmek, tepkiyi fark etmeyi kolaylaştırır.")
            else Tip("$latest ${latestDay - 1} gündür deneniyor. Yeni bir yiyeceğe geçebilirsiniz.")
        } else Tip("İlk yiyeceği eklediğinde, her yeni yiyecek için kaçıncı günde olduğunu burada takip ederim.")
        if (week.isNotEmpty()) {
            Label2("Bu hafta")
            Box2 {
                week.forEach { n ->
                    val evs = byFood[n]!!
                    val day = today.toEpochDays() - firstDay(n).toEpochDays() + 1
                    val react = evs.mapNotNull(::reactionOf).firstOrNull()
                    val al = allergenOf(n)
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
                            Text(n.take(1), fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(n, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            Text(listOfNotNull("$day. gün", al?.let { "Alerjen" }, react ?: "tepki yok").joinToString(" · "), fontSize = 13.sp,
                                color = if (react != null) c.warning else c.textMuted)
                        }
                    }
                }
            }
        }
        Label2("Alerjenler")
        Box2 {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ALLERGENS.forEach { a ->
                    val evs = foods.filter { allergenOf(foodName(it)) == a }
                    val (mark, label, col) = when {
                        evs.isEmpty() -> Triple("–", "denenmedi", c.textMuted)
                        evs.any { reactionOf(it) != null } -> Triple("!", "tepki", c.warning)
                        else -> Triple("✓", "sorunsuz", c.success)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$a, $label" }) {
                        Box(Modifier.size(44.dp).clip(CircleShape).border(2.dp, col, CircleShape), contentAlignment = Alignment.Center) {
                            Text(mark, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = col)
                        }
                        Text(a, fontSize = 12.sp, color = c.textStrong, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            Text("! tepki görüldü · ✓ sorunsuz · – denenmedi. Tepki olursa doktorunuza danışın.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp))
        }
        PrimaryAction("Yeni yiyecek ekle", modifier = Modifier.padding(horizontal = 20.dp)) { adding = true }
        Spacer(Modifier.height(24.dp))
    }
    if (adding) FoodSheet(byFood.map { it.key to it.value.size }.sortedByDescending { it.second }.take(6), { adding = false }) { d ->
        scope.launch { repo.addEvent("FOOD", d); adding = false; tick++ }
    }
}

// ───────────────────────────── 4. Uyku planı

private const val PLAN_KEY = "sleep_plan"            // "yöntem|başlangıç tarihi"
private const val PLAN_WAKES_KEY = "sleep_plan_wakes" // "2026-12-01:3,2026-12-02:2"
private val METHODS = listOf(
    "Kademeli bekleme" to listOf(3, 5, 7, 10, 12, 15, 15),
    "Sandalye yöntemi" to listOf(0, 0, 0, 0, 0, 0, 0),
    "Yatır ve kucağa al" to listOf(0, 0, 0, 0, 0, 0, 0),
)
private fun planStep(method: String, night: Int): Pair<String, String> {
    val waits = METHODS.first { it.first == method }.second
    return when (method) {
        "Kademeli bekleme" -> "Odaya girmeden önce ${waits[night - 1]} dk bekle" to "Ağlarsa bu süre sonra kısa süre sakinleştir, kucağa almadan çık. Süreyi her gece biraz uzat."
        "Sandalye yöntemi" -> {
            val where = listOf("yatağın yanında", "yatağın yanında", "yatağın yarı yolunda", "yatağın yarı yolunda", "kapıya yakın", "kapıya yakın", "kapının dışında")[night - 1]
            "Sandalye $where" to "Uyuyana kadar sandalyede otur, gerekirse sözle sakinleştir; her iki gecede sandalyeyi kapıya yaklaştır."
        }
        else -> "Uyanık yatır, ağlarsa kucağa al" to "Sakinleşince hemen yatağa geri koy. Tekrar etmesi normal; amaç yatakta uykuya dalmak."
    }
}

@Composable
internal fun SleepPlanPage(repo: Repository, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    var plan by remember { mutableStateOf<Pair<String, LocalDate>?>(null) }
    var wakes by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var tick by remember { mutableIntStateOf(0) }
    var count by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) {
        plan = repo.getSetting(PLAN_KEY)?.split("|")?.takeIf { it.size == 2 }?.let { p -> runCatching { p[0] to LocalDate.parse(p[1]) }.getOrNull() }
        wakes = repo.getSetting(PLAN_WAKES_KEY).orEmpty().split(",").mapNotNull { x -> x.split(":").takeIf { it.size == 2 }?.let { it[0] to (it[1].toIntOrNull() ?: 0) } }.toMap()
        count = wakes[today.toString()] ?: 0
    }
    Column(modifier.fillMaxWidth().background(c.background).verticalScroll(rememberScrollState())) {
        val p = plan
        Header2("Uyku planı", p?.let { "${it.first} · 7 gece" } ?: "Yöntem seç, 7 gece birlikte", NiniState.BEDTIME, onBack)
        if (p == null) {
            Tip("Uyku eğitimi için doğru zaman bebeğe ve aileye göre değişir; genelde 4–6. aydan önce önerilmez. Emin değilsen doktoruna sor.")
            Label2("Yöntem")
            METHODS.forEach { (m, _) ->
                Box2 {
                    Text(m, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(planStep(m, 1).second, fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
                    PrimaryAction("Bu yöntemle başla") { scope.launch { repo.setSetting(PLAN_KEY, "$m|$today"); repo.setSetting(PLAN_WAKES_KEY, ""); tick++ } }
                }
            }
        } else {
            val night = (today.toEpochDays() - p.second.toEpochDays() + 1).coerceIn(1, 7)
            Box2 {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    (1..7).forEach { n ->
                        val d = p.second.plus(DatePeriod(days = n - 1)).toString()
                        val done = wakes.containsKey(d) && n < night || n < night
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(36.dp).clip(CircleShape).background(if (n == night) c.action else if (done) c.actionContainer else c.surfaceSubtle), contentAlignment = Alignment.Center) {
                                Text(if (done) "✓" else "$n", color = if (n == night) c.actionContent else c.textStrong, fontWeight = FontWeight.SemiBold)
                            }
                            Text(if (n == night) "bugün" else "$n", fontSize = 11.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
            val (step, body) = planStep(p.first, night)
            Label2("Bugünün adımı · $night. gece")
            Box2 {
                Text(step, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(body, fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
            }
            Label2("Gece uyanmaları")
            Box2 {
                val days = (1..7).map { p.second.plus(DatePeriod(days = it - 1)).toString() }
                val vals = days.map { wakes[it] }
                Row(Modifier.fillMaxWidth().height(90.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                    val max = (vals.filterNotNull().maxOrNull() ?: 1).coerceAtLeast(1)
                    vals.forEachIndexed { i, v ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(v?.toString() ?: "–", fontSize = 11.sp, color = c.textMuted, style = tnum)
                            Box(Modifier.fillMaxWidth().height(((v ?: 0) * 56f / max).dp.coerceAtLeast(2.dp)).clip(RoundedCornerShape(4.dp)).background(c.sleep))
                            Text("${i + 1}", fontSize = 11.sp, color = c.textMuted)
                        }
                    }
                }
                val known = vals.filterNotNull()
                if (known.size >= 2) Text(
                    if (known.last() < known.first()) "${known.first()}’ten ${known.last()}’ye indi. Gerileme olursa plan uzar, sorun değil."
                    else "Henüz belirgin bir azalma yok; tutarlılık en önemli kısım.", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Bu gece kaç kez uyandı?", fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                    listOf("−" to -1, "+" to 1).forEach { (l, d) ->
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, c.border, RoundedCornerShape(12.dp)).clickable { count = (count + d).coerceIn(0, 20) },
                            contentAlignment = Alignment.Center) { Text(l, fontSize = 22.sp, color = c.textStrong) }
                    }
                    Text("$count", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = tnum)
                }
                PrimaryAction("Bu geceyi kaydet") {
                    scope.launch {
                        val m = wakes + (today.toString() to count)
                        repo.setSetting(PLAN_WAKES_KEY, m.entries.joinToString(",") { "${it.key}:${it.value}" }); tick++
                    }
                }
            }
            SecondaryAction("Planı bitir", Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { scope.launch { repo.setSetting(PLAN_KEY, ""); tick++ } }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────────── 13. Ebeveyn uykusu ve mola

@Composable
internal fun ParentRestPage(repo: Repository, babyName: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    // sync_ önekli: yalnızca bu telefonda, kişiye özel.
    val key = "sync_parent_sleep_$today"
    var answer by remember { mutableStateOf<String?>(null) }
    var suggestion by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        answer = repo.getSetting(key)?.takeIf { it.isNotBlank() }
        val plan = com.berkeozkul.babylog.model.ShiftPlan.decode(repo.getSetting(com.berkeozkul.babylog.model.ShiftPlan.KEY))
        val now = Repository.now()
        suggestion = plan?.let { pl ->
            val hours = pl.forDay(now.date.dayOfWeek.ordinal >= 5)
            // Bugün kalan saatlerde en uzun aynı kişili nöbet bloğu: diğer ebeveyn o arada dinlenebilir.
            var best: Triple<Int, Int, Int>? = null
            var h = now.hour + 1
            while (h < 22) {
                val who = hours.getOrNull(h)?.digitToIntOrNull() ?: break
                var e = h; while (e < 22 && hours.getOrNull(e)?.digitToIntOrNull() == who) e++
                if (best == null || e - h > best.second - best.first) best = Triple(h, e, who)
                h = e
            }
            best?.takeIf { it.second - it.first >= 1 }?.let { (s, e, who) ->
                val onDuty = pl.names.getOrNull(who).orEmpty().ifBlank { pl.roles.getOrNull(who).orEmpty() }
                val other = pl.names.getOrNull(1 - who).orEmpty().ifBlank { pl.roles.getOrNull(1 - who).orEmpty() }
                "$s:00–$e:00 arası nöbet $onDuty’da; $other bu arada ${e - s} saat uzanabilir."
            }
        }
    }
    Column(modifier.fillMaxWidth().background(c.background).verticalScroll(rememberScrollState())) {
        Header2("Sen nasılsın?", "Ebeveyn uykusu ve mola", NiniState.TEA, onBack)
        Box2 {
            Text("Dün gece ne kadar uyudun?", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("3 sa'ten az", "3–5 sa", "5–7 sa", "7+ sa").forEach { o ->
                    Chip2(o, answer == o) { answer = o; scope.launch { repo.setSetting(key, o) } }
                }
            }
            answer?.let { a ->
                Text(if (a.startsWith("3 sa") || a == "3–5 sa") "Hedefin altında. Bugün kısa da olsa bir mola planlamaya çalış." else "İyi gidiyor; kendine de iyi bak.",
                    fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 10.dp))
            }
        }
        if (suggestion != null) Tip(suggestion!!, NiniState.SLEEP)
        else Tip("Nöbet planı kurarsan ($babyName için Diğer › Nöbet), sana uygun mola saatini buradan öneririm.")
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────────── 11. Yılın özeti

private class YearCard(val kicker: String, val big: String, val label: String, val foot: String?, val nini: NiniState)

@Composable
internal fun YearSummaryPage(repo: Repository, babyName: String, backupIo: com.berkeozkul.babylog.data.BackupIo?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val year = Repository.today().year
    var cards by remember { mutableStateOf<List<YearCard>>(emptyList()) }
    LaunchedEffect(Unit) {
        val ev = repo.eventsSince("$year-01-01")
        fun mins(d: String?) = Regex("(\\d+)\\s*(sa|dk)").findAll(d.orEmpty()).sumOf { (it.groupValues[1].toIntOrNull() ?: 0) * if (it.groupValues[2] == "sa") 60 else 1 }
        val sleeps = ev.filter { it.type == "SLEEP" && it.detail != null }
        val longest = sleeps.maxByOrNull { mins(it.detail) }
        val firsts = repo.milestones().first().filter { it.date.startsWith("$year") }
        cards = listOf(
            YearCard("$babyName · $year", "Bu yıl", "birlikte", "Kaydır →", NiniState.PARTY_HAT),
            YearCard("Bez", trThousands(ev.count { it.type == "DIAPER" }), "bez değiştirdiniz", null, NiniState.DIAPER),
            YearCard("Uyku", "${trThousands(sleeps.sumOf { mins(it.detail) } / 60)} sa", "uyku",
                longest?.let { "En uzun: ${formatMinutes(mins(it.detail))} · ${runCatching { trShortDate(LocalDateTime.parse(it.at).date) }.getOrDefault("")}" }, NiniState.SLEEP),
            YearCard("Beslenme", trThousands(ev.count { it.type == "FEED" || it.type == "NURSE" }), "beslenme",
                ev.count { it.type == "FOOD" }.takeIf { it > 0 }?.let { "$it ek gıda denemesi" }, NiniState.NURSE),
            YearCard("İlkler", "${firsts.size}", "ilk ve anı", firsts.maxByOrNull { it.date }?.let { "Son: ${it.title}" }, NiniState.CELEBRATE),
        )
    }
    val pager = androidx.compose.foundation.pager.rememberPagerState { cards.size }
    val layers = List(5) { rememberGraphicsLayer() }
    Column(modifier.fillMaxWidth().background(c.background).verticalScroll(rememberScrollState())) {
        Header2("Yılın özeti", "${cards.size} kart · kaydır", NiniState.CELEBRATE, onBack)
        androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), pageSpacing = 12.dp) { i ->
            val card = cards[i]
            Box(Modifier.fillMaxWidth().drawWithContent { layers[i].record { this@drawWithContent.drawContent() }; drawLayer(layers[i]) }) {
                Column(Modifier.fillMaxWidth().height(380.dp).clip(RoundedCornerShape(20.dp)).background(if (i % 2 == 0) c.action else c.sleep).padding(24.dp)) {
                    Text(card.kicker, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.actionContent.copy(alpha = 0.85f))
                    Spacer(Modifier.weight(1f))
                    Text(card.big, fontSize = 52.sp, fontWeight = FontWeight.Bold, color = c.actionContent, style = tnum)
                    Text(card.label, fontSize = 20.sp, color = c.actionContent)
                    card.foot?.let { Text(it, fontSize = 15.sp, color = c.actionContent.copy(alpha = 0.9f), modifier = Modifier.padding(top = 10.dp)) }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("BabyLog · $babyName · $year", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.actionContent.copy(alpha = 0.8f), modifier = Modifier.weight(1f))
                        NiniMascot(card.nini, 48.dp, priority = 3)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
            repeat(cards.size) { i ->
                Box(Modifier.padding(3.dp).size(if (i == pager.currentPage) 10.dp else 7.dp).clip(CircleShape)
                    .background(if (i == pager.currentPage) c.action else c.border))
            }
        }
        Text("${pager.currentPage + 1} / ${cards.size}", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.align(Alignment.CenterHorizontally))
        if (backupIo != null && cards.isNotEmpty()) PrimaryAction("Bu kartı kaydet / paylaş", modifier = Modifier.padding(horizontal = 20.dp)) {
            val i = pager.currentPage
            scope.launch { backupIo.shareImage("${babyName}_${year}_${i + 1}.png", layers[i].toImageBitmap()) }
        }
        Text("Paylaşım menüsünde “Görüntüyü Kaydet” ile galeriye de kaydedebilirsin.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        Spacer(Modifier.height(24.dp))
    }
}

private fun trThousands(n: Int): String = n.toString().reversed().chunked(3).joinToString(".").reversed()
