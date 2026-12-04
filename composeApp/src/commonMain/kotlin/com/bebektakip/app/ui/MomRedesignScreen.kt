package com.bebektakip.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.SevereCold
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bebektakip.app.data.Repository
import com.bebektakip.app.db.Baby
import com.bebektakip.app.db.Event
import com.bebektakip.app.db.MilkBag
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.TimeZone

private val MomBackground = BebekLightColors.background
private val MomSurface = BebekLightColors.surface
private val MomSubtle = BebekLightColors.surfaceSubtle
private val MomOutline = BebekLightColors.border
private val MomInk = BebekLightColors.textStrong
private val MomMuted = BebekLightColors.textMuted
private val MomTeal = BebekLightColors.action
private val MomTealSoft = BebekLightColors.actionContainer
private val MomSuccess = BebekLightColors.success
private val MomNurse = BebekPrimitives.Nurse
private val MomWarning = BebekLightColors.warning
private const val MOM_VITAMIN_KEY = "mom_vit"
private const val MOM_FRIDGE = "FRIDGE"
private const val MOM_FREEZER = "FREEZER"

private data class MomMood(val label: String, val stored: String, val curve: Int)
private val MOM_MOODS = listOf(
    MomMood("Zor", "😢", -2),
    MomMood("Yorgun", "😔", -1),
    MomMood("Dengeli", "😐", 0),
    MomMood("İyi", "🙂", 1),
    MomMood("Çok iyi", "😄", 2),
)

@Composable
fun MomRedesignScreen(repo: Repository, baby: Baby, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val today = Repository.today()
    val events by repo.eventsForDay(today).collectAsState(initial = emptyList())
    val care by repo.careSince(today.toString()).collectAsState(initial = emptyList())
    val bags by repo.milkBags().collectAsState(initial = emptyList())
    var lastEpds by remember { mutableStateOf<Event?>(null) }
    var lastPeriod by remember { mutableStateOf<Event?>(null) }
    var weekMoods by remember { mutableStateOf<List<Event>>(emptyList()) }
    var showEpds by remember { mutableStateOf(false) }

    LaunchedEffect(events) {
        lastEpds = repo.lastEventOfType("EPDS")
        lastPeriod = repo.lastEventOfType("PERIOD")
        weekMoods = repo.eventsSince(today.minus(6, DateTimeUnit.DAY).toString()).filter { it.type == "MOOD" }
    }

    val currentMood = events.firstOrNull { it.type == "MOOD" }?.detail?.take(2)?.trim()
    val waterCount = events.count { it.type == "WATER" }
    val momSleep = events.firstOrNull { it.type == "MOMSLEEP" }?.detail
    val vitaminDone = care.any { it.itemKey == MOM_VITAMIN_KEY && it.date == today.toString() }
    val pumps = events.filter { it.type == "PUMP" }
    val pumpedMl = pumps.sumOf { Regex("(\\d+)\\s*ml", RegexOption.IGNORE_CASE).find(it.detail.orEmpty())?.groupValues?.get(1)?.toIntOrNull() ?: 0 }

    LazyColumn(
        modifier.fillMaxSize().background(MomBackground),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item { MomHeader(baby) }
        item {
            MomMoodSection(currentMood, weekMoods) { mood ->
                scope.launch { repo.addEvent("MOOD", mood.stored) }
            }
        }
        item {
            MomCareMetrics(
                waterMl = waterCount * 250,
                sleep = momSleep ?: "—",
                vitaminDone = vitaminDone,
                onWater = { scope.launch { repo.addEvent("WATER", "250 ml") } },
                onVitamin = { scope.launch { repo.setCare(MOM_VITAMIN_KEY, today.toString(), !vitaminDone) } },
            )
        }
        item { MomEpdsCard(lastEpds, onRepeat = { showEpds = true }) }
        item { MomPumpingSection(pumps.size, pumpedMl) { scope.launch { repo.addEvent("PUMP", "90 ml") } } }
        item { MomMilkHeader(bags) }
        if (bags.isEmpty()) {
            item { Text("Henüz süt stoğu kaydı yok.", fontSize = 14.sp, color = MomMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }
        } else {
            items(bags.take(6), key = { it.id }) { bag -> MomMilkRow(bag, today) { scope.launch { repo.deleteMilkBag(bag.id) } } }
        }
        item {
            Text(
                "Saklama süreleri genel rehberliktir; saklama koşullarınızı ve sağlık profesyonelinizin önerisini esas alın.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MomMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
        item { MomRecoverySection(lastPeriod) { detail -> scope.launch { repo.addEvent("PERIOD", detail) } } }
    }

    if (showEpds) {
        EpdsSheet(
            onDismiss = { showEpds = false },
            onDone = { score -> scope.launch { repo.addEvent("EPDS", score.toString()); lastEpds = repo.lastEventOfType("EPDS") } },
        )
    }
}

@Composable
private fun MomHeader(baby: Baby) {
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()
    val week = birth?.daysUntil(Repository.today())?.div(7)?.coerceAtLeast(0)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(week?.let { "Doğum sonrası $it. hafta" } ?: "Anne sağlığı", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MomMuted)
            Text("Sizin için", fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, color = MomInk, modifier = Modifier.padding(top = 4.dp))
        }
        Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = MomMuted, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("Yalnızca sizde", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MomMuted)
        }
    }
}

@Composable
private fun MomMoodSection(current: String?, weekMoods: List<Event>, onSelect: (MomMood) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
        Text("Bugün nasılsınız?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MomInk)
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MOM_MOODS.forEach { mood ->
                val selected = current == mood.stored
                Column(
                    Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(10.dp)).background(if (selected) MomTealSoft else MomSurface)
                        .border(if (selected) 2.dp else 1.dp, if (selected) MomTeal else MomOutline, RoundedCornerShape(10.dp))
                        .clickable { onSelect(mood) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    MoodFace(mood.curve, Modifier.size(27.dp))
                    Text(mood.label, fontSize = 11.sp, lineHeight = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = MomInk, maxLines = 1)
                }
            }
        }
        val mostCommon = weekMoods.groupBy { it.detail?.take(2)?.trim() }.maxByOrNull { it.value.size }?.key
        val label = MOM_MOODS.firstOrNull { it.stored == mostCommon }?.label
        Text(
            if (label == null) "Son 7 gün için henüz yeterli kayıt yok. Not eklemek isteğe bağlı." else "Son 7 gün: çoğunlukla “$label”. Not eklemek isteğe bağlı.",
            fontSize = 14.sp,
            color = MomMuted,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun MoodFace(curve: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = Stroke(width = 1.7.dp.toPx())
        drawCircle(MomInk, radius = size.minDimension / 2 - 1.dp.toPx(), style = stroke)
        drawCircle(MomInk, radius = 1.2.dp.toPx(), center = Offset(size.width * 0.37f, size.height * 0.42f))
        drawCircle(MomInk, radius = 1.2.dp.toPx(), center = Offset(size.width * 0.63f, size.height * 0.42f))
        val y = size.height * 0.66f
        when {
            curve < 0 -> drawArc(MomInk, 205f, 130f, false, Offset(size.width * 0.30f, y), Size(size.width * 0.40f, size.height * 0.22f), style = stroke)
            curve == 0 -> drawLine(MomInk, Offset(size.width * 0.34f, y), Offset(size.width * 0.66f, y), strokeWidth = 1.7.dp.toPx())
            else -> drawArc(MomInk, 25f, 130f, false, Offset(size.width * 0.30f, y - size.height * 0.15f), Size(size.width * 0.40f, size.height * 0.22f), style = stroke)
        }
    }
}

@Composable
private fun MomCareMetrics(waterMl: Int, sleep: String, vitaminDone: Boolean, onWater: () -> Unit, onVitamin: () -> Unit) {
    Row(Modifier.padding(horizontal = 20.dp, vertical = 24.dp).fillMaxWidth().border(1.dp, MomOutline)) {
        MomMetric("SU", "${waterMl / 1000},${(waterMl % 1000) / 100} L", "+ 250 ml", Icons.Filled.WaterDrop, Modifier.weight(1f), onWater)
        MomMetric("UYKU", sleep, "bugün", Icons.Outlined.Bedtime, Modifier.weight(1f).momHorizontalDividers(1.dp, MomOutline))
        MomMetric("VİTAMİN", if (vitaminDone) "Alındı" else "Bekliyor", "Takviye", Icons.Filled.Medication, Modifier.weight(1f), onVitamin, vitaminDone)
    }
}

private fun Modifier.momHorizontalDividers(horizontal: androidx.compose.ui.unit.Dp, color: Color): Modifier =
    background(color).padding(horizontal = horizontal).background(MomBackground)

@Composable
private fun MomMetric(
    label: String,
    value: String,
    meta: String,
    icon: ImageVector,
    modifier: Modifier,
    onClick: (() -> Unit)? = null,
    checked: Boolean = false,
) {
    Column(modifier.padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MomMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MomMuted)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            if (checked) Icon(Icons.Filled.Check, contentDescription = null, tint = MomSuccess, modifier = Modifier.size(16.dp))
            Text(value, fontSize = if (value.length > 7) 15.sp else 20.sp, fontWeight = FontWeight.SemiBold, color = MomInk, maxLines = 1)
        }
        Box(
            Modifier.padding(top = 6.dp).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(6.dp))
                .then(if (onClick != null) Modifier.border(1.dp, MomOutline, RoundedCornerShape(6.dp)).clickable(onClick = onClick) else Modifier),
            contentAlignment = Alignment.Center,
        ) { Text(meta, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MomMuted, maxLines = 1) }
    }
}

@Composable
private fun MomEpdsCard(last: Event?, onRepeat: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MomSurface)
            .border(1.dp, MomOutline, RoundedCornerShape(14.dp)).padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Duygu durumu taraması", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MomInk, modifier = Modifier.weight(1f))
            Text("EPDS · 10 soru", fontSize = 13.sp, color = MomMuted)
        }
        Text(
            "Sonuçlar yalnızca sizin cihazınızda tutulur; aile eşitlemesine dahil edilmemelidir.",
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = MomInk,
            modifier = Modifier.padding(top = 8.dp),
        )
        Column(Modifier.padding(top = 12.dp).momTopDivider(1.dp, MomOutline).padding(top = 12.dp)) {
            Text(last?.let { "${it.at.take(10)} sonucu" } ?: "Henüz tarama yapılmadı", fontSize = 14.sp, color = MomMuted)
            Text(
                if (last == null) "Bu kısa tarama doğum sonrası duygu durumunuzu fark etmenize yardımcı olabilir."
                else "Sonuç bir tanı değildir. Sonuç sizi düşündürüyorsa bir sağlık profesyoneliyle konuşmak faydalı olabilir.",
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = MomInk,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onRepeat,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MomTeal, contentColor = Color.White),
            ) {
                Text(
                    if (last == null) "Taramayı başlat" else "Taramayı tekrarla",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
            Box(
                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, MomOutline, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) { Text("Destek kaynakları", fontSize = 14.sp, color = MomInk) }
        }
        Text(
            "Kendinize zarar verme düşünceleriniz varsa şimdi 112’yi arayın.",
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = MomInk,
            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MomSubtle).padding(12.dp),
        )
    }
}

private fun Modifier.momTopDivider(top: androidx.compose.ui.unit.Dp, color: Color): Modifier =
    background(color).padding(top = top).background(MomSurface)

@Composable
private fun MomPumpingSection(count: Int, ml: Int, onAdd: () -> Unit) {
    Column(Modifier.padding(top = 24.dp)) {
        Text("Emzirme ve sağım", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MomInk, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        Row(
            Modifier.fillMaxWidth().border(0.5.dp, MomOutline).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(3.dp).height(46.dp).clip(RoundedCornerShape(2.dp)).background(MomNurse))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Bugün sağım", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MomInk)
                Text("$count kez${if (ml > 0) " · toplam $ml ml" else ""}", fontSize = 14.sp, color = MomMuted)
            }
            Box(
                Modifier.height(44.dp).clip(RoundedCornerShape(10.dp)).background(MomSurface).border(1.dp, MomOutline, RoundedCornerShape(10.dp))
                    .clickable(onClick = onAdd).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Sağım ekle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MomInk) }
        }
    }
}

@Composable
private fun MomMilkHeader(bags: List<MilkBag>) {
    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
        Text("Süt stoğu", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MomInk, modifier = Modifier.weight(1f))
        Text("Toplam ${bags.sumOf { it.ml }} ml", fontSize = 14.sp, color = MomMuted)
    }
}

@Composable
private fun MomMilkRow(bag: MilkBag, today: LocalDate, onRemove: () -> Unit) {
    val stored = runCatching { LocalDate.parse(bag.storedAt.take(10)) }.getOrNull()
    val limit = if (bag.location == MOM_FREEZER) 180 else 4
    val expiry = stored?.plus(kotlinx.datetime.DatePeriod(days = limit))
    val daysLeft = expiry?.let { today.daysUntil(it) }
    val status = when {
        daysLeft == null -> "Uygun"
        daysLeft < 0 -> "Süresi doldu"
        daysLeft == 0 -> "Bugün kullan"
        bag.location == MOM_FRIDGE -> "$daysLeft gün kaldı"
        else -> "Uygun"
    }
    val statusColor = when {
        daysLeft != null && daysLeft <= 0 -> MomWarning
        bag.location == MOM_FRIDGE -> MomSuccess
        else -> MomMuted
    }
    Row(
        Modifier.fillMaxWidth().border(0.5.dp, MomOutline).clickable(onClick = onRemove).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (bag.location == MOM_FREEZER) Icons.Filled.SevereCold else Icons.Filled.Opacity, contentDescription = null, tint = MomMuted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(if (bag.location == MOM_FREEZER) "Dondurucu" else "Buzdolabı", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MomMuted, modifier = Modifier.width(72.dp))
        Text("${bag.ml} ml · ${bag.storedAt.take(10)}", fontSize = 15.sp, color = MomInk, modifier = Modifier.weight(1f))
        Text(status, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = statusColor, modifier = Modifier.border(1.dp, statusColor, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp))
    }
}

@Composable
private fun MomRecoverySection(lastPeriod: Event?, onPeriod: (String) -> Unit) {
    Column(Modifier.padding(top = 24.dp)) {
        Text("İyileşme ve döngü", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MomInk, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        MomRecoveryRow("Doğum sonrası iyileşme notları", "Not ekle") {}
        MomRecoveryRow("Adet döngüsü", lastPeriod?.let { "Son: ${it.at.take(10)}" } ?: "Henüz kayıt yok") { onPeriod("Regl başladı") }
    }
}

@Composable
private fun MomRecoveryRow(title: String, meta: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().border(0.5.dp, MomOutline).clickable(onClick = onClick).padding(horizontal = 20.dp).height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 16.sp, color = MomInk, modifier = Modifier.weight(1f))
        Text(meta, fontSize = 14.sp, color = MomMuted)
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MomMuted, modifier = Modifier.size(16.dp))
    }
}



