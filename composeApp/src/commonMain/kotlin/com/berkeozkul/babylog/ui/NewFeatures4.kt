package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.photo.PhotoSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.plus
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.offsetAt

/* "Yeni özellikler" son parti: randevular (takvime ekle), aylık fotoğraf (rehber + slayt), seyahat modu. */

@Composable
private fun Head4(title: String, sub: String, nini: NiniState, onBack: () -> Unit) {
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
private fun Panel4(content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
        .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp)) { content() }
}

@Composable
private fun Note4(text: String, nini: NiniState = NiniState.NOD) {
    val c = LocalBebekColors.current
    Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.actionContainer).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NiniMascot(nini, 32.dp, priority = 4)
        Text(text, fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong, modifier = Modifier.weight(1f))
    }
}

// ───────────────────────────── 8. Randevular

/** Takvim dosyası (.ics): paylaşım menüsünden telefon takvimine eklenir; bir gün önce hatırlatma içerir. */
internal fun appointmentIcs(title: String, date: LocalDate, time: String?, place: String?): String {
    val d = date.toString().replace("-", "")
    val hm = time?.takeIf { it.matches(Regex("\\d{1,2}:\\d{2}")) }?.split(":")
    fun esc(s: String) = s.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", " ")
    val start = if (hm != null) "DTSTART:${d}T${hm[0].padStart(2, '0')}${hm[1]}00" else "DTSTART;VALUE=DATE:$d"
    val end = if (hm != null) {
        val h = (hm[0].toInt() + 1).coerceAtMost(23)
        "DTEND:${d}T${h.toString().padStart(2, '0')}${hm[1]}00"
    } else "DTEND;VALUE=DATE:${date.plus(DatePeriod(days = 1)).toString().replace("-", "")}"
    return listOf(
        "BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//BabyLog//TR", "BEGIN:VEVENT",
        "UID:${d}-${title.hashCode().toUInt()}@babylog", "DTSTAMP:${d}T000000Z",
        start, end, "SUMMARY:${esc(title)}", place?.let { "LOCATION:${esc(it)}" },
        "BEGIN:VALARM", "TRIGGER:-P1D", "ACTION:DISPLAY", "DESCRIPTION:${esc(title)} yarın", "END:VALARM",
        "END:VEVENT", "END:VCALENDAR",
    ).filterNotNull().joinToString("\r\n")
}

@Composable
internal fun AppointmentsPage(repo: Repository, backupIo: com.berkeozkul.babylog.data.BackupIo?, onBack: () -> Unit, onDoctor: () -> Unit, onReport: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val today = Repository.today()
    val items by repo.doctorItems().collectAsState(initial = emptyList())
    val appts = items.filter { it.kind == "APPT" && it.done == 0L }
        .mapNotNull { a -> runCatching { LocalDate.parse(a.date) }.getOrNull()?.let { it to a } }
        .filter { it.first >= today }.sortedBy { it.first }
    val questions = items.count { it.kind == "QUESTION" && it.done == 0L }
    Column(modifier.fillMaxWidth().background(c.background).verticalScroll(rememberScrollState())) {
        Head4("Randevular", "Takvime ekle · bir gün önce hatırlat", NiniState.MEDICINE, onBack)
        // Haftalık şerit: randevulu günler nokta + kalın yazıyla (yalnızca renkle değil).
        Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (0..6).map { today.plus(DatePeriod(days = it)) }.forEach { d ->
                val has = appts.any { it.first == d }
                Column(Modifier.size(44.dp, 60.dp).clip(RoundedCornerShape(12.dp)).background(if (d == today) c.action else c.surface),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("${d.dayOfMonth}", fontSize = 16.sp, fontWeight = if (has) FontWeight.Bold else FontWeight.Normal, color = if (d == today) c.actionContent else c.textStrong)
                    Text(if (has) "●" else " ", fontSize = 10.sp, color = if (d == today) c.actionContent else c.action)
                }
            }
        }
        appts.firstOrNull { it.first == today }?.let { (_, a) ->
            Note4("Bugün ${a.m().time?.let { "$it’da " } ?: ""}${a.text.lowercase()} var. Doktor raporu hazır${if (questions > 0) ", $questions sorunuz ekli" else ""}.")
            PrimaryAction("Raporu aç", modifier = Modifier.padding(horizontal = 20.dp)) { onReport() }
        }
        Text("YAKLAŞANLAR", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 16.dp))
        if (appts.isEmpty()) Panel4 { Text("Yaklaşan randevu yok.", fontSize = 15.sp, color = c.textMuted) }
        appts.forEach { (d, a) ->
            Panel4 {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        Text(listOfNotNull(a.m().doctor ?: a.m().place, a.m().time).joinToString(" · ").ifBlank { " " }, fontSize = 13.sp, color = c.textMuted)
                    }
                    Text(if (d == today) "Bugün" else trShortDate(d), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                }
                if (backupIo != null) SecondaryAction("Takvime ekle", Modifier.padding(top = 8.dp)) {
                    val hm = a.m().time?.split(":")?.mapNotNull { it.trim().toIntOrNull() }?.takeIf { it.size == 2 }
                    val start = kotlinx.datetime.LocalDateTime(d.year, d.monthNumber, d.dayOfMonth, hm?.get(0) ?: 9, hm?.get(1) ?: 0)
                        .toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
                    backupIo.addCalendarEvent(a.text, start, if (hm == null) 1440 else 45, a.m().place, allDay = hm == null) { ok ->
                        // İzin verilmezse eski yol: .ics dosyası paylaş.
                        if (!ok) backupIo.shareText("randevu_${d}.ics", appointmentIcs(a.text, d, a.m().time, a.m().place), "text/calendar")
                    }
                }
            }
        }
        PrimaryAction("Randevu ekle", modifier = Modifier.padding(horizontal = 20.dp)) { onDoctor() }
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────────── 9. Aylık fotoğraf

@Composable
internal fun MonthlyPhotoPage(repo: Repository, birth: String, picker: com.berkeozkul.babylog.photo.PhotoPicker?, backupIo: com.berkeozkul.babylog.data.BackupIo?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val months = runCatching { LocalDate.parse(birth.take(10)).monthsUntil(Repository.today()) }.getOrDefault(0)
    var photos by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var tick by remember { mutableIntStateOf(0) }
    var guide by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) { photos = (0..months).mapNotNull { m -> repo.getSetting("monthly_photo_$m")?.takeIf { it.isNotBlank() }?.let { m to it } }.toMap() }
    val ordered = photos.entries.sortedBy { it.key }.map { it.value }
    LaunchedEffect(playing) { frame = 0; while (playing && ordered.isNotEmpty()) { delay(900); frame = (frame + 1) % ordered.size } }
    fun take(source: PhotoSource) {
        guide = false
        val done: (String?) -> Unit = { p -> if (p != null) scope.launch { repo.setSetting("monthly_photo_$months", p); tick++ } }
        if (source == PhotoSource.CAMERA) picker?.pickCameraWithGuide(photos[months - 1], done) else picker?.pick(source, done)
    }
    var making by remember { mutableStateOf(false) }
    var videoMsg by remember { mutableStateOf<String?>(null) }
    Column(modifier.fillMaxWidth().background(c.background).verticalScroll(rememberScrollState())) {
        Head4("Aylık fotoğraf", "Her ay aynı açı, aynı yer", NiniState.HAPPY, onBack)
        val shown = if (playing) ordered.getOrNull(frame) else photos[months] ?: photos[months - 1]
        Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(16.dp)).background(c.surfaceSubtle),
            contentAlignment = Alignment.Center) {
            if (shown != null) AsyncImage(com.berkeozkul.babylog.photo.photoUri(shown), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Text("Bu ayın fotoğrafı henüz yok", color = c.textMuted)
            if (playing) Text("${photos.keys.sorted().getOrNull(frame) ?: 0}. ay", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                color = c.actionContent, modifier = Modifier.align(Alignment.BottomStart).padding(12.dp).clip(RoundedCornerShape(8.dp)).background(c.action).padding(horizontal = 10.dp, vertical = 4.dp))
        }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (0..months).forEach { m ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle).border(if (m == months) 2.dp else 0.dp, c.action, RoundedCornerShape(10.dp))) {
                        photos[m]?.let { AsyncImage(com.berkeozkul.babylog.photo.photoUri(it), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                    }
                    Text(if (m == 0) "Doğum" else "$m ay", fontSize = 11.sp, color = c.textMuted)
                }
            }
        }
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryAction(if (playing) "Durdur" else "Slayt göster", Modifier.weight(1f)) { playing = !playing && ordered.size > 1 }
            PrimaryAction("Çek", modifier = Modifier.weight(1f), top = 0.dp) { if (photos[months - 1] != null) guide = true else take(PhotoSource.CAMERA) }
        }
        SecondaryAction("Galeriden seç", Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { take(PhotoSource.GALLERY) }
        if (backupIo != null && ordered.size >= 2) {
            SecondaryAction(if (making) "Video hazırlanıyor…" else "Video yap (${ordered.size} ay)", Modifier.padding(horizontal = 20.dp)) {
                if (!making) { making = true; videoMsg = null
                    backupIo.makeSlideshowVideo(ordered, 1.5) { path -> making = false
                        if (path != null) backupIo.shareVideo(path) else videoMsg = "Video oluşturulamadı." } }
            }
            videoMsg?.let { Text(it, fontSize = 14.sp, color = c.error, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
        }
        Spacer(Modifier.height(24.dp))
    }
    // Rehber: geçen ayın fotoğrafı yarı saydam; aynı açıyı yakalamak için kameradan önce bakılır.
    if (guide) DesignSheet("Geçen ayın açısı", { guide = false }, subtitle = "Aynı açı ve mesafeyi yakalamaya çalış") {
        Box(Modifier.padding(top = 12.dp).fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(14.dp)).background(c.surfaceSubtle)) {
            photos[months - 1]?.let { AsyncImage(com.berkeozkul.babylog.photo.photoUri(it), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.45f)) }
        }
        PrimaryAction("Kamerayı aç") { take(PhotoSource.CAMERA) }
    }
}

// ───────────────────────────── 14. Seyahat modu

private const val HOME_TZ_KEY = "sync_home_tz"      // bu telefonun ev saat dilimi
private const val TRAVEL_BED_KEY = "travel_bedtime" // ev saatiyle yatma saati "20:30"

/** Seyahatteyken kayıt saatlerinin yanında ev saati de gösterilir. diffMin = yerel − ev (dk). */
object TravelTime {
    var diffMin by mutableStateOf(0)
    suspend fun load(repo: Repository) {
        val home = repo.getSetting(HOME_TZ_KEY)?.takeIf { it.isNotBlank() } ?: return
        diffMin = tzOffsetMin(TimeZone.currentSystemDefault().id) - tzOffsetMin(home)
    }
    /** "14:20" → "ev 11:20" (fark yoksa null). */
    fun homeOf(hm: String): String? {
        if (diffMin == 0) return null
        val p = hm.split(":"); val m = (p.getOrNull(0)?.toIntOrNull() ?: return null) * 60 + (p.getOrNull(1)?.toIntOrNull() ?: 0) - diffMin
        val x = ((m % 1440) + 1440) % 1440
        return "ev ${(x / 60).toString().padStart(2, '0')}:${(x % 60).toString().padStart(2, '0')}"
    }
}

private fun tzOffsetMin(id: String): Int = runCatching {
    kotlinx.datetime.TimeZone.of(id).offsetAt(kotlinx.datetime.Clock.System.now()).totalSeconds / 60
}.getOrDefault(0)

@Composable
internal fun TravelPage(repo: Repository, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val here = TimeZone.currentSystemDefault().id
    var home by remember { mutableStateOf<String?>(null) }
    var bed by remember { mutableStateOf("20:30") }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) {
        home = repo.getSetting(HOME_TZ_KEY)?.takeIf { it.isNotBlank() } ?: here.also { repo.setSetting(HOME_TZ_KEY, it) }
        bed = repo.getSetting(TRAVEL_BED_KEY)?.takeIf { it.matches(Regex("\\d{2}:\\d{2}")) } ?: "20:30"
    }
    val h = home ?: here
    val diff = tzOffsetMin(here) - tzOffsetMin(h)   // yerel − ev (dk)
    fun city(id: String) = id.substringAfterLast('/').replace('_', ' ')
    fun fmt(m: Int) = (((m % 1440) + 1440) % 1440).let { "${(it / 60).toString().padStart(2, '0')}:${(it % 60).toString().padStart(2, '0')}" }
    val bedMin = bed.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
    Column(modifier.fillMaxWidth().background(c.background).verticalScroll(rememberScrollState())) {
        Head4("Seyahat modu", if (diff != 0) "Saat dilimi değişti" else "Ev saat dilimindesiniz", NiniState.WALK, onBack)
        Panel4 {
            Text("${city(h)} → ${city(here)}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Text(if (diff == 0) "Saat farkı yok" else "${if (diff > 0) "+" else "−"}${formatMinutes(kotlin.math.abs(diff))} fark", fontSize = 14.sp, color = c.textMuted)
            Text("Ev saatiyle yatma: $bed", fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
        }
        if (diff != 0) {
            // Bebek ilk gün ev saatine göre yorulur: yerel karşılığından başla, her gün ~45 dk yerel hedefe yaklaş.
            val startLocal = bedMin + diff
            val steps = mutableListOf(startLocal)
            while (kotlin.math.abs(steps.last() - bedMin) > 45 && steps.size < 10) steps += steps.last() + if (bedMin > steps.last()) 45 else -45
            if (steps.last() != bedMin) steps += bedMin
            Text("YATMA SAATİ · YEREL SAATLE", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 16.dp))
            Panel4 {
                steps.forEachIndexed { i, m ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}. gün", fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                        Text(fmt(m), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"))
                        Text("  ev ${fmt(m - diff)}", fontSize = 13.sp, color = c.textMuted)
                    }
                }
            }
            Note4("Ev saatiyle $bed yatıyordu; her gün ~45 dk kaydırıp yerel $bed’a getiriyoruz. Kayıtlar telefonun saatiyle tutulur.", NiniState.BEDTIME)
        }
        Text("Ev saatiyle yatma saati", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
        Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("19:30", "20:00", "20:30", "21:00").forEach { t ->
                Text(t, fontSize = 14.sp, color = if (t == bed) c.actionContent else c.textStrong, modifier = Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp))
                    .background(if (t == bed) c.action else c.surfaceSubtle).clickable { scope.launch { repo.setSetting(TRAVEL_BED_KEY, t); tick++ } }.padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }
        SecondaryAction("Burayı ev saat dilimi yap", Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { scope.launch { repo.setSetting(HOME_TZ_KEY, here); TravelTime.load(repo); tick++ } }
        Spacer(Modifier.height(24.dp))
    }
}
