package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Anılar açılırken seçilecek filtre (ör. ana sayfa şeridinden "Aylık"). */
object MemoriesOpenFilter { var pending: String? = null }

// ------------------------------------------------------------------ Aylık anı şeridi

/** Bebek kaç aylık; ay dönümü tarihi. */
internal fun monthAnniversary(birth: LocalDate, today: LocalDate): Pair<Int, LocalDate>? {
    val months = (today.year - birth.year) * 12 + (today.monthNumber - birth.monthNumber) - if (today.dayOfMonth < birth.dayOfMonth) 1 else 0
    if (months < 1) return null
    return months to birth.plus(DatePeriod(months = months))
}

/**
 * Ay dönümünden sonraki 3 gün ana sayfada duyurur; ilk görüldüğünde Anılar'a "[Aylık]" kaydını kendisi ekler.
 * Kapatılınca o ay için bir daha görünmez.
 */
@Composable
internal fun MonthlyBanner(repo: Repository, babyName: String, birthDate: String?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val birth = birthDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return
    val today = Repository.today()
    val (months, date) = monthAnniversary(birth, today) ?: return
    if (today.toEpochDays() - date.toEpochDays() > 3) return
    val scope = rememberCoroutineScope()
    val key = "monthly_banner_${months}"
    var hidden by remember(months) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(months) {
        hidden = repo.getSetting(key) == "1"
        // Otomatik oluştur: Anılar'da bu ayın kartı yoksa ekle.
        val all = repo.milestones().first()
        if (all.none { it.note?.startsWith("[Aylık]") == true && it.date == date.toString() }) {
            repo.addMilestone("$babyName $months aylık oldu", date.toString(), "[Aylık]", repo.getSetting("monthly_photo_$months")?.ifBlank { null })
        }
    }
    if (hidden != false) return
    val c = LocalBebekColors.current
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.actionContainer)
            .clickable { MemoriesOpenFilter.pending = "Aylık"; onOpen() }.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(LineIcons.Calendar, null, tint = c.action, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text("$babyName $months aylık oldu", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text("Bu ayın anı kartı hazır · görmek için dokunun", fontSize = 12.sp, color = c.textMuted)
        }
        Box(Modifier.size(40.dp).clip(CircleShape).clickable { hidden = true; scope.launch { repo.setSetting(key, "1") } }, contentAlignment = Alignment.Center) {
            Icon(LineIcons.Close, "Kapat", tint = c.textMuted, modifier = Modifier.size(16.dp))
        }
    }
}

// ------------------------------------------------------------------ Aile etkinlik akışı

private fun typeName(t: String, n: Int) = when (t) {
    "FEED" -> "$n süt"; "NURSE" -> "$n emzirme"; "DIAPER" -> "$n bez"; "SLEEP" -> "$n uyku"; "WAKE" -> "$n uyanma"
    "PUMP" -> "$n sağım"; "MED" -> "$n ilaç"; "TEMP" -> "$n ateş"; "FOOD" -> "$n ek gıda"; else -> "$n kayıt"
}

internal fun summarizeFamily(events: List<Event>): String =
    events.groupBy { it.type }.entries.sortedByDescending { it.value.size }.take(3).joinToString(", ") { typeName(it.key, it.value.size) }

/** Dün 22:00 – bugün 07:00 arasında başkasının eklediği kayıtlar. */
internal suspend fun nightByOthers(repo: Repository): Pair<String?, List<Event>> {
    val me = repo.getSetting("sync_display_name")?.trim()?.ifEmpty { null }
    val today = Repository.today()
    val from = "${today.minus(DatePeriod(days = 1))}T22:00"; val to = "${today}T07:00"
    val evs = repo.eventsSince(today.minus(DatePeriod(days = 1)).toString())
        .filter { it.at >= from && it.at < to && it.author != null && it.author != me }
    return me to evs
}

/** Sabah 06–11 arası: siz uyurken (22–07) başkası kayıt eklediyse özet kartı. */
@Composable
internal fun NightActivityCard(repo: Repository, refresh: Any?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val hour = Repository.now().hour
    if (hour !in 6..10) return
    val data by produceState<List<Event>?>(null, refresh) { value = nightByOthers(repo).second }
    val evs = data ?: return
    if (evs.isEmpty()) return
    val c = LocalBebekColors.current
    val people = evs.mapNotNull { it.author }.distinct()
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) { people.take(3).forEach { MemberAvatar(it, 32) } }
        Column(Modifier.weight(1f)) {
            Text("Siz uyurken", fontSize = 12.sp, color = c.textMuted)
            Text("${people.joinToString(" ve ")} ${evs.size} kayıt ekledi: ${summarizeFamily(evs)}", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.textStrong)
        }
        NiniMascot(NiniState.NEWSPAPER, 32.dp, fallback = { Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp)) })
    }
}

private fun rangeOf(at: String): String = when (runCatching { LocalDateTime.parse(at).hour }.getOrDefault(12)) {
    in 0..5 -> "Gece"; in 6..11 -> "Sabah"; in 12..17 -> "Öğleden sonra"; else -> "Akşam"
}

/** Son 2 günün kayıtları: üstte özet, kişi çipleri, gün + zaman aralığına göre gruplu avatarlı liste. */
@Composable
internal fun FamilyActivityScreen(repo: Repository, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val today = Repository.today()
    val all by produceState<List<Event>>(emptyList()) {
        value = repo.eventsSince(today.minus(DatePeriod(days = 1)).toString()).filter { it.type != "GROWTH" }.sortedByDescending { it.at }
    }
    val night by produceState<List<Event>>(emptyList()) { value = nightByOthers(repo).second }
    var who by remember { mutableStateOf<String?>(null) }
    val people = all.mapNotNull { it.author }.distinct()
    DetailPage("Aile etkinliği", onBack, modifier, subtitle = "Son 2 gün") {
        val summary = if (night.isNotEmpty()) "Gece ${night.mapNotNull { it.author }.distinct().joinToString(" ve ")} ${night.size} kayıt ekledi: ${summarizeFamily(night)}."
            else "Son 2 günde ${all.size} kayıt eklendi" + (if (people.isNotEmpty()) " · ${people.size} kişi" else "") + "."
        Text(summary, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, color = c.textStrong, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf<String?>(null) + people).forEach { p ->
                val sel = who == p
                Row(
                    Modifier.clip(RoundedCornerShape(18.dp)).background(if (sel) c.actionContainer else c.surface)
                        .border(if (sel) 1.5.dp else 1.dp, if (sel) c.action else c.border, RoundedCornerShape(18.dp))
                        .clickable { who = p }.padding(start = if (p != null) 4.dp else 14.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (p != null) MemberAvatar(p, 26)
                    Text(p ?: "Herkes", fontSize = 14.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, color = c.textStrong)
                }
            }
        }
        val shown = all.filter { who == null || it.author == who }
        if (shown.isEmpty()) Text("Kayıt yok.", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(20.dp))
        shown.groupBy { (if (it.at.take(10) == today.toString()) "Bugün" else "Dün") + " · " + rangeOf(it.at) }.forEach { (g, list) ->
            Text(g, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp))
            Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))) {
                list.forEachIndexed { i, e ->
                    if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 56.dp).size(1.dp).background(c.border))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MemberAvatar(e.author ?: "?", 32)
                        Column(Modifier.weight(1f)) {
                            Text(eventStyle(e.type).label + (e.detail?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), fontSize = 15.sp, color = c.textStrong, maxLines = 1)
                            Text("${e.author ?: "Bilinmiyor"} · ${e.at.substringAfter('T').take(5)}", fontSize = 12.sp, color = c.textMuted)
                        }
                    }
                }
            }
        }
    }
}
