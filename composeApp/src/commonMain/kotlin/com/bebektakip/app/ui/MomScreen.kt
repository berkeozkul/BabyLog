package com.bebektakip.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material3.Icon

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bebektakip.app.data.Repository
import com.bebektakip.app.db.Event
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus

private const val WATER_GOAL = 12 // bardak (~3 litre)
private const val MOM_VIT_KEY = "mom_vit"

private val MOODS = listOf("😄", "🙂", "😐", "😔", "😢")
private val SAD_MOODS = setOf("😔", "😢")

@Composable
fun MomScreen(repo: Repository, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    val events by repo.eventsForDay(today).collectAsState(initial = emptyList())
    val since = today.minus(6, DateTimeUnit.DAY)
    val care by repo.careSince(since.toString()).collectAsState(initial = emptyList())

    // Son 14 günün ruh hali kayıtları (trend + destek mesajı için)
    val trendStart = today.minus(13, DateTimeUnit.DAY)
    var monthMoods by remember { mutableStateOf<List<Event>>(emptyList()) }
    var lastEpds by remember { mutableStateOf<Event?>(null) }
    LaunchedEffect(events) {
        monthMoods = repo.eventsSince(trendStart.toString()).filter { it.type == "MOOD" }
        lastEpds = repo.lastEventOfType("EPDS")
    }
    val weekMoods = monthMoods.filter { it.at.take(10) >= since.toString() }
    var showEpds by remember { mutableStateOf(false) }

    val todayMood = events.firstOrNull { it.type == "MOOD" }?.detail?.take(2)?.trim()
    val waterCount = events.count { it.type == "WATER" }
    val todaySleep = events.firstOrNull { it.type == "MOMSLEEP" }?.detail
    val vitDone = care.any { it.itemKey == MOM_VIT_KEY && it.date == today.toString() }
    val lastPeriod = remember(events) { mutableStateOf<Event?>(null) }
    LaunchedEffect(events) {
        lastPeriod.value = repo.lastEventOfType("PERIOD")
    }

    // Son 7 günde 4+ üzgün gün → nazik destek mesajı
    val sadDays = weekMoods
        .groupBy { it.at.take(10) }
        .count { (_, list) -> list.firstOrNull()?.detail?.take(2)?.trim() in SAD_MOODS }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(HeaderGradient)
            ) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
                    Text(
                        "Anne",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Bebeğe iyi bakmanın yolu kendine de iyi bakmaktan geçer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // ---- Ruh hali ----
        item {
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Bugün nasılsın?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        MOODS.forEach { mood ->
                            val selected = todayMood == mood
                            Box(
                                Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) BebekColors.NurseBg
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable {
                                        scope.launch { repo.addEvent("MOOD", mood) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(mood, fontSize = if (selected) 30.sp else 24.sp)
                            }
                        }
                    }
                    // 14 günlük trend
                    val byDay = monthMoods.groupBy { it.at.take(10) }
                    if (byDay.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text("Son 14 gün", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            Modifier.fillMaxWidth().height(56.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            (0..13).forEach { i ->
                                val d = trendStart.plus(kotlinx.datetime.DatePeriod(days = i))
                                val mood = byDay[d.toString()]?.firstOrNull()?.detail?.take(2)?.trim()
                                // 😄=5 … 😢=1
                                val score = MOODS.indexOf(mood).let { if (it < 0) 0 else 5 - it }
                                val frac = score / 5f
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxHeight(if (score == 0) 0.10f else frac.coerceAtLeast(0.2f))
                                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                        .background(
                                            if (score == 0) MaterialTheme.colorScheme.surfaceVariant
                                            else if (score >= 4) BebekColors.Success
                                            else if (score == 3) BebekColors.WakeFg
                                            else BebekColors.NurseFg
                                        )
                                )
                            }
                        }
                    }

                    if (sadDays >= 4) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = BebekColors.NurseBg)
                        ) {
                            Text(
                                "Bu hafta zor geçiyor gibi görünüyor 💗 Doğum sonrası dönemde böyle hissetmek çok yaygın ve senin suçun değil. Güvendiğin biriyle ya da bir uzmanla konuşmak gerçekten iyi gelebilir.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BebekColors.NurseFg,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // ---- EPDS (doğum sonrası ruh hali testi) ----
        item {
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clickable { showEpds = true },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Psychology, contentDescription = null, tint = BebekColors.SleepFg)
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Ruh hali testi (EPDS)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val le = lastEpds
                        Text(
                            if (le != null) "Son skor: ${le.detail} · ${le.at.take(10)} — tekrar çözmek için dokun"
                            else "Doğum sonrası dönemi 10 kısa soruyla değerlendir",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("›", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // ---- Su sayacı ----
        item {
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "💧 Su: $waterCount / $WATER_GOAL bardak",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Emziren anne için hedef ~3 litre",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { scope.launch { repo.addEvent("WATER", null) } },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BebekColors.DiaperFg,
                                contentColor = Color.White
                            )
                        ) { Text("+ Bardak", fontWeight = FontWeight.Bold) }
                    }
                    LinearProgressIndicator(
                        progress = { (waterCount.toFloat() / WATER_GOAL).coerceAtMost(1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                        color = BebekColors.DiaperFg,
                        trackColor = BebekColors.DiaperBg,
                    )
                }
            }
        }

        // ---- Anne uykusu ----
        item {
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "🛌 Dün gece kaç saat uyudun?" + (todaySleep?.let { "  ·  $it ✓" } ?: ""),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("3 sa-", "4 sa", "5 sa", "6 sa", "7 sa", "8 sa+").forEach { h ->
                            val selected = todaySleep == h
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (selected) BebekColors.SleepFg else BebekColors.SleepBg
                                    )
                                    .clickable { scope.launch { repo.addEvent("MOMSLEEP", h) } }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    h,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else BebekColors.SleepFg
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---- Vitamin ----
        item {
            Card(
                Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clickable {
                        scope.launch { repo.setCare(MOM_VIT_KEY, today.toString(), !vitDone) }
                    },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Medication, contentDescription = null, tint = BebekColors.FeedFg)
                    Spacer(Modifier.size(12.dp))
                    Text(
                        "Bugünkü vitamin/demir takviyeni aldın mı?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Checkbox(
                        checked = vitDone,
                        onCheckedChange = { checked ->
                            scope.launch { repo.setCare(MOM_VIT_KEY, today.toString(), checked) }
                        }
                    )
                }
            }
        }

        // ---- Döngü ----
        item {
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "🌸 Döngü / toparlanma",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    lastPeriod.value?.let { p ->
                        Text(
                            "Son kayıt: ${p.detail ?: ""} · ${p.at.take(10)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { scope.launch { repo.addEvent("PERIOD", "Regl başladı") } },
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium
                        ) { Text("Başladı") }
                        OutlinedButton(
                            onClick = { scope.launch { repo.addEvent("PERIOD", "Regl bitti") } },
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium
                        ) { Text("Bitti") }
                    }
                }
            }
        }

        // ---- Süt stoğu ----
        item { MilkStockCard(repo) }

        item {
            Text(
                "Bu veriler Asistan'a da gider: bebek + anne verisini birlikte yorumlayıp aileye göre öneri verir.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }

    if (showEpds) {
        EpdsSheet(
            onDismiss = { showEpds = false },
            onDone = { total ->
                scope.launch {
                    repo.addEvent("EPDS", total.toString())
                    lastEpds = repo.lastEventOfType("EPDS")
                }
            }
        )
    }
}

// ---------------------------------------------------------------- Süt stoğu

private const val FRIDGE = "FRIDGE"
private const val FREEZER = "FREEZER"
private const val FRIDGE_DAYS = 4      // anne sütü buzdolabında ~4 gün
private const val FREEZER_DAYS = 180   // dondurucuda ~6 ay

private fun locEmoji(loc: String) = if (loc == FREEZER) "❄️" else "🧊"
private fun locName(loc: String) = if (loc == FREEZER) "Dondurucu" else "Buzdolabı"

@androidx.compose.runtime.Composable
private fun MilkStockCard(repo: Repository) {
    val scope = rememberCoroutineScope()
    val bags by repo.milkBags().collectAsState(initial = emptyList())
    var selectedMl by remember { mutableStateOf(90L) }
    var location by remember { mutableStateOf(FRIDGE) }

    val today = Repository.today()
    val fridgeBags = bags.filter { it.location == FRIDGE }
    val freezerBags = bags.filter { it.location == FREEZER }

    androidx.compose.foundation.layout.Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Süt stoğu", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        // Özet
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StockSummary(
                "🧊 Buzdolabı",
                "${fridgeBags.size} poşet · ${fridgeBags.sumOf { it.ml }} ml",
                BebekColors.SleepBg, BebekColors.SleepFg, Modifier.weight(1f)
            )
            StockSummary(
                "❄️ Dondurucu",
                "${freezerBags.size} poşet · ${freezerBags.sumOf { it.ml }} ml",
                BebekColors.DiaperBg, BebekColors.DiaperFg, Modifier.weight(1f)
            )
        }

        // Ekleme
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(30L, 60L, 90L, 120L, 150L, 180L).forEach { ml ->
                MomChip("$ml ml", selectedMl == ml, BebekColors.NurseFg, BebekColors.NurseBg) {
                    selectedMl = ml
                }
            }
        }
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(FRIDGE, FREEZER).forEach { loc ->
                MomChip("${locEmoji(loc)} ${locName(loc)}", location == loc, BebekColors.NurseFg, BebekColors.NurseBg) {
                    location = loc
                }
            }
        }
        Button(
            onClick = { scope.launch { repo.addMilkBag(selectedMl, location) } },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(
                containerColor = BebekColors.NurseFg, contentColor = Color.White
            )
        ) { Text("+ $selectedMl ml ${locName(location).lowercase()}na ekle", fontWeight = FontWeight.Bold) }

        if (bags.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.LocalDrink,
                title = "Süt stoğu boş",
                message = "Sağdığınız sütü eklediğinizde en eski poşeti ve tahmini kullanım süresini burada göreceksiniz.",
            )
        }

        // Poşet listesi (en eski önce)
        bags.forEachIndexed { index, bag ->
            val stored = runCatching { LocalDate.parse(bag.storedAt) }.getOrNull()
            val days = if (bag.location == FREEZER) FREEZER_DAYS else FRIDGE_DAYS
            val expiry = stored?.plus(kotlinx.datetime.DatePeriod(days = days))
            val daysLeft = expiry?.let { stored.daysUntil(it) - stored.daysUntil(today) }
            val expired = daysLeft != null && daysLeft < 0
            val soon = daysLeft != null && daysLeft in 0..1
            val useNext = index == 0

            androidx.compose.foundation.layout.Row(
                Modifier
                    .fillMaxWidth()
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                    .background(
                        when {
                            expired -> Color(0xFFFDE3E3)
                            useNext -> BebekColors.NurseBg
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(locEmoji(bag.location), fontSize = 20.sp)
                androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
                androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                    Text(
                        "${bag.ml} ml" + if (useNext) "  •  önce bunu kullan" else "",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        buildString {
                            append("${bag.storedAt} · ")
                            append(
                                when {
                                    expired -> "süresi doldu, kullanma"
                                    daysLeft == 0 -> "bugün son gün"
                                    daysLeft != null -> "son kullanma: $expiry ($daysLeft gün)"
                                    else -> ""
                                }
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            expired -> BebekColors.Danger
                            soon -> Color(0xFFC2772E)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                androidx.compose.material3.TextButton(
                    onClick = { scope.launch { repo.deleteMilkBag(bag.id) } }
                ) { Text(if (expired) "At" else "Kullandım", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun StockSummary(title: String, value: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(
        modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .background(bg)
            .padding(12.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = fg)
        Text(value, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.85f))
    }
}

@androidx.compose.runtime.Composable
private fun MomChip(text: String, selected: Boolean, fg: Color, bg: Color, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        Modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
            .background(if (selected) fg else bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else fg
        )
    }
}
