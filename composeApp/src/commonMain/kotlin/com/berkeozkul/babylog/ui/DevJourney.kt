package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.model.DEV_DOMAINS
import com.berkeozkul.babylog.model.GROWTH_PHASES
import com.berkeozkul.babylog.model.ageInDays
import com.berkeozkul.babylog.model.devGameKey
import com.berkeozkul.babylog.model.devStageForWeek
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

@Composable
internal fun DevSegment(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val c = LocalBebekColors.current
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(24.dp)).padding(4.dp),
    ) {
        options.forEachIndexed { i, o ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(if (sel) c.action else c.surface)
                    .clickable { onSelect(i) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(o, fontSize = 15.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (sel) c.actionContent else c.textMuted)
            }
        }
    }
}

private fun domainIcon(d: String) = when (d) {
    "Zihinsel" -> LineIcons.Bulb; "Sosyal" -> LineIcons.Smile; "Hareket" -> LineIcons.Move; "Dil" -> LineIcons.Chat; else -> LineIcons.Eye
}

@Composable
private fun IconBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, size: androidx.compose.ui.unit.Dp = 36.dp, tint: androidx.compose.ui.graphics.Color? = null, bg: androidx.compose.ui.graphics.Color? = null) {
    val c = LocalBebekColors.current
    Box(Modifier.size(size).clip(CircleShape).background(bg ?: c.actionContainer), contentAlignment = Alignment.Center) {
        androidx.compose.material3.Icon(icon, null, tint = tint ?: c.action, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
internal fun DevJourney(repo: Repository, baby: Baby, doneKeys: Set<String>) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull() ?: Repository.today()
    val ageDays = ageInDays(birth, Repository.today()).coerceAtLeast(0)
    val currentWeek = (ageDays / 7 + 1).coerceIn(1, 53)
    var week by remember(currentWeek) { mutableStateOf(currentWeek) }
    var tab by remember { mutableStateOf(0) }
    var asked by remember { mutableStateOf(false) }
    val stage = devStageForWeek(week)
    val wStart = birth.plus(DatePeriod(days = (week - 1) * 7))
    val wEnd = wStart.plus(DatePeriod(days = 6))

    // Hafta gezgini
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (week > 1) "‹ ${week - 1}" else "", fontSize = 17.sp, color = c.textMuted,
            modifier = Modifier.width(56.dp).clickable(enabled = week > 1) { week-- }.padding(8.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Hafta $week", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text("${trShortDate(wStart)} – ${trShortDate(wEnd)}" + if (week == currentWeek) " · bu hafta" else "",
                fontSize = 14.sp, color = c.textMuted)
        }
        Text(if (week < 53) "${week + 1} ›" else "", fontSize = 17.sp, color = c.textStrong, textAlign = TextAlign.End,
            modifier = Modifier.width(56.dp).clickable(enabled = week < 53) { week++ }.padding(8.dp))
    }
    if (week != currentWeek) {
        Text("Bu haftaya dön", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
            modifier = Modifier.fillMaxWidth().clickable { week = currentWeek }.padding(bottom = 8.dp), textAlign = TextAlign.Center)
    }

    // Atak / sakin dönem kartı
    val dayMid = (week - 1) * 7 + 3
    val phase = GROWTH_PHASES.firstOrNull { dayMid in it.startDay..it.endDay }
    val next = GROWTH_PHASES.firstOrNull { it.startDay > dayMid }
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(if (phase != null) c.warningContainer else c.actionContainer), contentAlignment = Alignment.Center) {
            if (phase != null && week == currentWeek) NiniMascot(NiniState.SURF, 40.dp,
                label = "${(phase.endDay - ageInDays(birth, Repository.today())).coerceAtLeast(0)} gün",
                fallback = { androidx.compose.material3.Icon(LineIcons.Wave, null, tint = c.warning, modifier = Modifier.size(22.dp)) })
            else androidx.compose.material3.Icon(if (phase != null) LineIcons.Wave else NewIcons.Sun, null, tint = if (phase != null) c.warning else c.action, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(if (phase != null) "Atak dönemi · ${phase.title}" else "Sakin dönem", fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold, color = if (phase != null) c.warning else c.action)
            Text(phase?.body ?: next?.let { "Sıradaki: ${it.title}, ~${trShortDate(birth.plus(DatePeriod(days = it.startDay)))}" }
                ?: "Bu dönemde beklenen bir atak yok.", fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong)
        }
    }

    Text(stage.headline, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp))

    DevSegment(listOf("Bilgi", "Oyunlar"), tab, Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { tab = it }

    if (tab == 0) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DEV_DOMAINS.forEach { d ->
                val note = stage.notes.firstOrNull { it.domain == d } ?: return@forEach
                Column(
                    Modifier.width(280.dp).heightIn(min = 220.dp).clip(RoundedCornerShape(18.dp)).background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(18.dp)).padding(18.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(domainIcon(d))
                        Spacer(Modifier.width(10.dp))
                        Text("$d gelişim", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    }
                    Text(note.text, fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
        Text("Kaydırarak diğer alanları görün", fontSize = 12.sp, color = c.textMuted,
            modifier = Modifier.padding(start = 20.dp, top = 6.dp))
    } else {
        val doneCount = stage.games.indices.count { devGameKey(stage, it) in doneKeys }
        Text("$doneCount / ${stage.games.size} oyun denendi", fontSize = 13.sp, color = c.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp))
        stage.games.forEachIndexed { i, g ->
            val key = devGameKey(stage, i)
            val done = key in doneKeys
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(c.surface).border(1.dp, if (done) c.action else c.border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(domainIcon(g.domain), null, tint = c.action, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(g.domain.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.action)
                    }
                    Text(g.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 2.dp))
                    Text(g.how, fontSize = 14.sp, lineHeight = 20.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(if (done) "✓ Yaptık" else "Yaptık", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    color = if (done) c.actionContent else c.action,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (done) c.action else c.actionContainer)
                        .clickable { scope.launch { repo.setDev(key, !done) } }.padding(horizontal = 12.dp, vertical = 7.dp))
            }
        }
    }

    // Dikkat notu
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(c.warningContainer).padding(16.dp),
    ) {
        Text("Ne zaman doktora danışmalı?", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.warning)
        Text(stage.watch, fontSize = 14.sp, lineHeight = 20.sp, color = c.textStrong, modifier = Modifier.padding(top = 4.dp))
        Text(if (asked) "✓ Doktor listesine eklendi" else "+ Doktora sor", fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            color = c.action, modifier = Modifier.padding(top = 8.dp).clickable(enabled = !asked) {
                asked = true
                scope.launch { addDoctorQuestion(repo, "Hafta $week gelişimi: ${stage.headline} — kontrol etmemiz gereken bir şey var mı?", "Gelişim") }
            })
    }
    Text("Bilgiler genel rehberlik içindir; her bebek kendi hızında gelişir.", fontSize = 12.sp, color = c.textMuted,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
    Spacer(Modifier.height(20.dp))
}

@Composable
internal fun WeekDevCard(birth: LocalDate, today: LocalDate, babyName: String, onOpen: () -> Unit) {
    val c = LocalBebekColors.current
    val week = (ageInDays(birth, today) / 7 + 1).coerceIn(1, 53)
    val stage = devStageForWeek(week)
    val tip = stage.notes[(today.toEpochDays() % stage.notes.size).toInt()]
    NewCard(Modifier.clickable(onClick = onOpen)) {
        CardCaps("$babyName İÇİN HAFTA $week · ${stage.headline.uppercase()}", NewIcons.Spark, c.action)
        Text("${tip.domain}: ${tip.text}", fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong,
            maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${stage.games.size} oyun önerisi", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.weight(1f))
            Text("Haftayı gör ›", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.action)
        }
    }
}

/** Bugün ekranı kısayolları: Nini, haftalık gelişim, Keşfet. */
@Composable
internal fun TodayShortcuts(week: Int?, onAssistant: () -> Unit, onDev: () -> Unit, onExplore: () -> Unit) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(
            Triple(LineIcons.Sprout, "Gelişim", week?.let { "Hafta $it" } ?: "Bu hafta") to onDev,
            Triple(LineIcons.Search, "Keşfet", "Rehberler") to onExplore,
        ).forEach { (t, action) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(16.dp)).clickable(onClick = action).padding(12.dp),
            ) {
                IconBadge(t.first, size = 34.dp)
                Text(t.second, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}
