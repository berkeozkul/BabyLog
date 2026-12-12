package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.live.LivePush
import com.berkeozkul.babylog.model.ShiftPlan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant

private const val SLEEP_START_KEY = "sync_mom_sleep_start"   // yalnız bu cihaz
internal const val MOM_SHIFT_REQ_KEY = "mom_shift_req"         // aileyle eşitlenir: cihaz|tarih|durum|isteyen|saat

/** "4 sa 10 dk", "50 dk", "6 sa", "6" (saat) → dakika. */
internal fun momSleepMinutes(detail: String?): Int {
    val d = detail ?: return 0
    val h = Regex("(\\d+)\\s*sa").find(d)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val m = Regex("(\\d+)\\s*dk").find(d)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    if (h == 0 && m == 0) return (d.trim().replace(',', '.').toDoubleOrNull()?.times(60))?.toInt() ?: 0
    return h * 60 + m
}

private fun hm(min: Int) = if (min >= 60) "${min / 60} sa ${(min % 60).toString().padStart(2, '0')} dk" else "$min dk"
private val DAYS = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

@Composable
internal fun MomSleepCard(repo: Repository, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val mom = androidx.compose.material3.MaterialTheme.colorScheme.primary
    val scope = rememberCoroutineScope()
    val now by produceState(Repository.now()) { while (true) { delay(30_000); value = Repository.now() } }
    val today = now.date
    var tick by remember { mutableStateOf(0) }
    var start by remember { mutableStateOf<LocalDateTime?>(null) }
    var week by remember { mutableStateOf<List<Event>>(emptyList()) }
    var plan by remember { mutableStateOf<ShiftPlan?>(null) }
    var req by remember { mutableStateOf<List<String>?>(null) }
    var myId by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }
    LaunchedEffect(tick) {
        start = repo.getSetting(SLEEP_START_KEY)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        week = repo.eventsSince(today.minus(7, DateTimeUnit.DAY).toString()).filter { it.type == "MOMSLEEP" && momSleepMinutes(it.detail) >= 1 }
        Members.load(repo)
        plan = ShiftPlan.decode(repo.getSetting(ShiftPlan.KEY))
        req = repo.getSetting(MOM_SHIFT_REQ_KEY)?.split("|")?.takeIf { it.size >= 5 && it[1] == today.toString() }
        myId = LivePush.deviceId(repo)
    }
    val perDay = (0..6).map { i -> val d = today.minus(6 - i, DateTimeUnit.DAY); d to week.filter { it.at.startsWith(d.toString()) } }
    val todayEv = perDay.last().second
    val todayMin = todayEv.sumOf { momSleepMinutes(it.detail) }
    val ongoing = start?.let { s ->
        ((now.toInstant(TimeZone.currentSystemDefault()) - s.toInstant(TimeZone.currentSystemDefault())).inWholeMinutes).toInt().coerceAtLeast(0)
    }
    val weekAvg = perDay.dropLast(1).map { d -> d.second.sumOf { momSleepMinutes(it.detail) } }.filter { it > 0 }.let { if (it.isEmpty()) 0 else it.sum() / it.size }
    val empty = week.none { it.at >= today.minus(6, DateTimeUnit.DAY).toString() } && start == null
    val tz = TimeZone.currentSystemDefault()
    val nowI = now.toInstant(tz)
    val last24 = week.sumOf { e ->
        val at = runCatching { LocalDateTime.parse(e.at.take(19)) }.getOrNull()?.toInstant(tz) ?: return@sumOf 0
        if ((nowI - at).inWholeHours < 24) momSleepMinutes(e.detail) else 0
    } + (ongoing ?: 0)

    Column(
        modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(LineIcons.Moon, null, tint = mom, modifier = Modifier.size(16.dp))
            Text("Benim uykum", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = mom)
        }
        if (empty) {
            Text(
                "Kendi uykunuzu da kaydedin; bebeğinizin nöbet planını buna göre öneririz. Yalnızca siz görürsünüz.",
                fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong, modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            if (todayEv.isEmpty() && ongoing == null) Text(
                "Bugün henüz uyku kaydı yok", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 8.dp),
            ) else Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (ongoing != null) "${ongoing / 60}:${(ongoing % 60).toString().padStart(2, '0')}" else hm(todayMin),
                    fontSize = 32.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
                )
                Text(
                    if (ongoing != null) "${sheetTime(start!!)}'dan beri uyuyorsunuz\nbugün toplam ${hm(todayMin + ongoing)}"
                    else "bugün · ${todayEv.size} parça" + (if (weekAvg > 0) "\nhafta ort. ${hm(weekAvg)}" else ""),
                    fontSize = 13.sp, lineHeight = 18.sp, color = c.textMuted, textAlign = TextAlign.End,
                )
            }
            val maxMin = 10 * 60
            Row(Modifier.fillMaxWidth().padding(top = 12.dp).height(52.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                perDay.forEachIndexed { i, (_, ev) ->
                    val m = ev.sumOf { momSleepMinutes(it.detail) } + if (i == 6) (ongoing ?: 0) else 0
                    val last = i == 6
                    if (m <= 0) Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).border(1.dp, c.border, RoundedCornerShape(3.dp)))
                    else Box(
                        Modifier.weight(1f).fillMaxHeight((m.toFloat() / maxMin).coerceIn(0.06f, 1f)).alpha(if (last) 1f else .6f)
                            .clip(RoundedCornerShape(3.dp)).background(mom),
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                perDay.forEachIndexed { i, (d, _) ->
                    Text(if (i == 6) "Bug" else DAYS[d.dayOfWeek.ordinal], fontSize = 12.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (start != null) {
                PrimaryAction("Uyandım", modifier = Modifier.weight(1f), top = 0.dp) {
                    scope.launch {
                        if ((ongoing ?: 0) >= 1) repo.addEvent("MOMSLEEP", hm(ongoing ?: 0))
                        repo.setSetting(SLEEP_START_KEY, ""); tick++
                    }
                }
            } else {
                PrimaryAction("Uyudum", modifier = Modifier.weight(1f), top = 0.dp) {
                    scope.launch { repo.setSetting(SLEEP_START_KEY, Repository.now().toString()); tick++ }
                }
                SecondaryAction("Sonradan ekle", modifier = Modifier.weight(1f)) { adding = true }
            }
        }
    }

    if (empty) {
        Text(
            "Partner önerisi, ailede ikinci bir kişi olduğunda görünür.", fontSize = 13.sp, color = c.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
    }

    // Nöbet önerisi: 18:00 sonrası ve son 24 saatte 4 saatten az uyku
    val p = plan
    val me = p?.names?.getOrNull(0)?.takeIf { it.isNotBlank() }
    val partner = Members.all.values.firstOrNull { !it.name.equals(me, true) && !it.role.equals("Anne", true) && it.name.isNotBlank() }?.name
        ?: p?.names?.getOrNull(1)?.takeIf { it.isNotBlank() }
    val slot = "00:00 – 03:00"
    val sent = req?.let { it[0] == myId }
    if (partner != null && !empty && (now.hour >= 18 || sent == true) && last24 < 4 * 60 && !dismissed) {
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
                .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp),
        ) {
            Text(
                buildAnnotatedString {
                    append("Son 24 saatte ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(hm(last24)) }
                    append(" uyudunuz. Bu gece ilk nöbeti $partner alsın mı?")
                },
                fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong,
            )
            if (sent == true) {
                val status = req!![2]
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(LineIcons.Check, null, tint = c.success, modifier = Modifier.size(18.dp))
                    Text(
                        when (status) { "ok" -> "$partner nöbeti aldı"; "talk" -> "$partner konuşmak istiyor"; else -> "$partner'a gönderildi · yanıt bekleniyor" },
                        fontSize = 15.sp, color = c.textStrong,
                    )
                }
            } else {
                Row(Modifier.padding(top = 12.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).background(c.action).clickable {
                            scope.launch {
                                repo.setSetting(MOM_SHIFT_REQ_KEY, listOf(myId, today.toString(), "sent", me ?: "Anne", slot, hm(last24)).joinToString("|"))
                                tick++
                            }
                        }.padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Gönder", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.surface) }
                    Box(
                        Modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).clickable { dismissed = true }.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Şimdi değil", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.action) }
                }
            }
        }
    }

    if (adding) {
        var min by remember { mutableStateOf(90) }
        DesignSheet("Uyku ekle", { adding = false }) {
            FieldLabel("Süre")
            Stepper(hm(min), "", onMinus = { min = (min - 15).coerceAtLeast(15) }, onPlus = { min = (min + 15).coerceAtMost(14 * 60) })
            PrimaryAction("Kaydet", top = 20.dp) {
                scope.launch { repo.addEvent("MOMSLEEP", hm(min)); tick++ }
                adding = false
            }
        }
    }
}

/** Partnerin telefonunda: "Zeynep bu gece ilk nöbeti sizden istiyor". */
@Composable
internal fun PartnerShiftRequestCard(repo: Repository) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var req by remember { mutableStateOf<List<String>?>(null) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) {
        val r = repo.getSetting(MOM_SHIFT_REQ_KEY)?.split("|")
        req = r?.takeIf { it.size >= 6 && it[1] == Repository.today().toString() && it[2] == "sent" && it[0] != LivePush.deviceId(repo) }
    }
    val r = req ?: return
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp),
    ) {
        Text("${r[3]} bu gece ilk nöbeti sizden istiyor", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
        Text("Bugün ${r[5]} uyuyabildi. ${r[4]} nöbetini alır mısınız?", fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryAction("Alıyorum", modifier = Modifier.weight(1f), top = 0.dp) {
                scope.launch {
                    ShiftPlan.decode(repo.getSetting(ShiftPlan.KEY))?.let { p ->
                        val t = p.tonight.toCharArray().also { for (h in 0..2) it[h] = '1' }.concatToString()
                        repo.setSetting(ShiftPlan.KEY, p.copy(tonight = t).encode())
                    }
                    repo.setSetting(MOM_SHIFT_REQ_KEY, r.toMutableList().also { it[2] = "ok" }.joinToString("|")); tick++
                }
            }
            SecondaryAction("Konuşalım", modifier = Modifier.weight(1f)) {
                scope.launch { repo.setSetting(MOM_SHIFT_REQ_KEY, r.toMutableList().also { it[2] = "talk" }.joinToString("|")); tick++ }
            }
        }
    }
}
