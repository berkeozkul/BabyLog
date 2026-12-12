package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.DoctorItem
import com.berkeozkul.babylog.voice.rememberSpeechInput
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// ---------------------------------------------------------------------------- veri

private const val APPT = "APPT"
private const val QUESTION = "QUESTION"
private const val NOTE = "NOTE"
private val TOPICS = listOf("Uyku", "Beslenme", "İlaç", "Belirti", "Gelişim", "Diğer")
private val VISIT_TYPES = listOf("Kontrol", "Hastalık", "Aşı")
private val WD = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

@Serializable
internal data class Todo(val text: String, val done: Boolean = false)

@Serializable
internal data class DocMeta(
    // randevu
    val time: String? = null,
    val doctor: String? = null,
    val place: String? = null,
    val type: String? = null,
    val summary: String? = null,
    val todos: List<Todo> = emptyList(),
    // soru
    val topic: String? = null,
    val important: Boolean = false,
    val apptId: Long? = null,
    val attach: String? = null,
    val answer: String? = null,
    val skipped: Boolean = false,
    val photos: List<String> = emptyList(),
    /** "M" = anne; null = bebek. */
    val who: String? = null,
)

private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
internal fun DoctorItem.m(): DocMeta = meta?.let { runCatching { json.decodeFromString(DocMeta.serializer(), it) }.getOrNull() } ?: DocMeta()
/** Açık doktor ekranının profili; yeni kayıtlar bu profile yazılır. */
private var docWho: String? = null
private fun DocMeta.enc() = json.encodeToString(DocMeta.serializer(), if (who == null && docWho != null) copy(who = docWho) else this)
private fun DoctorItem.day(): LocalDate? = runCatching { LocalDate.parse(date) }.getOrNull()
private fun apptLine(a: DoctorItem): String {
    val d = a.day() ?: return a.text
    return listOfNotNull("${WD[d.dayOfWeek.ordinal]} ${trShortDate(d)}", a.m().time, a.text).joinToString(" · ")
}

private suspend fun save(repo: Repository, it: DoctorItem, meta: DocMeta, done: Boolean = it.done == 1L, text: String = it.text, date: String = it.date) =
    repo.updateDoctorItem(it.id, text, date, done, meta.enc())

/** Konuya göre doktorun görmesi için son 7 günün özeti. */
private suspend fun topicEvidence(repo: Repository, topic: String): Pair<String, String>? {
    val today = Repository.today()
    val ev = repo.eventsSince(today.minus(6, DateTimeUnit.DAY).toString())
    val days = 7.0
    fun one(v: Double) = ((kotlin.math.round(v * 10)).toLong()).let { "${it / 10},${it % 10}" }
    return when (topic) {
        "Uyku" -> {
            val sl = ev.filter { it.type == "SLEEP" }
            val night = sl.count { e -> e.at.drop(11).take(2).toIntOrNull()?.let { it >= 19 || it < 7 } == true }
            val min = sl.sumOf { parseMinutes(it.detail) } / 7
            "Uyku · son 7 gün" to "Günde ort. ${min / 60} sa ${(min % 60).toString().padStart(2, '0')} dk · gece ort. ${one(night / days)} uyku"
        }
        "Beslenme" -> {
            val n = ev.count { it.type in setOf("NURSE", "FEED", "FOOD") }
            val ml = ev.filter { it.type == "FEED" }.sumOf { e -> Regex("""(\d+)\s*ml""").find(e.detail ?: "")?.groupValues?.get(1)?.toIntOrNull() ?: 0 }
            "Beslenme · son 7 gün" to "Günde ort. ${one(n / days)} beslenme" + if (ml > 0) " · formül ${ml / 7} ml/gün" else ""
        }
        "İlaç" -> ev.filter { it.type == "MED" }.takeIf { it.isNotEmpty() }?.let { l ->
            "İlaçlar · son 7 gün" to l.take(4).joinToString(", ") { it.detail ?: "ilaç" } + " · ${l.size} doz"
        }
        "Belirti" -> ev.filter { it.type == "TEMP" || it.type == "SYMPTOM" }.takeIf { it.isNotEmpty() }?.let { l ->
            "Ateş ve belirtiler · son 7 gün" to l.take(4).joinToString(", ") { it.detail ?: eventStyle(it.type).label }
        }
        "Gelişim" -> repo.latestGrowth()?.let { g ->
            "Son ölçüm" to listOfNotNull(g.weightKg?.let { "${it} kg" }, g.heightCm?.let { "${it} cm" }).joinToString(" · ") + " · ${g.date}"
        }
        else -> null
    }
}

internal fun scheduleApptReminders(n: com.berkeozkul.babylog.notify.Notifier, babyName: String, a: DoctorItem) {
    val d = a.day() ?: return
    val m = a.m()
    val (h, mi) = (m.time ?: "10:00").split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 10) to (it.getOrNull(1)?.toIntOrNull() ?: 0) }
    val tz = kotlinx.datetime.TimeZone.currentSystemDefault()
    fun ms(dt: kotlinx.datetime.LocalDateTime) = dt.toInstant(tz).toEpochMilliseconds()
    val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
    val eve = ms(kotlinx.datetime.LocalDateTime(d.minus(1, DateTimeUnit.DAY), kotlinx.datetime.LocalTime(19, 0)))
    val before = ms(kotlinx.datetime.LocalDateTime(d, kotlinx.datetime.LocalTime(h, mi))) - 2 * 3_600_000L
    if (eve > now) n.schedule("appt_eve_${a.id}", "Yarın doktor randevusu", "$babyName · ${apptLine(a)} · sorularınızı gözden geçirin", eve)
    if (before > now) n.schedule("appt_soon_${a.id}", "Randevuya 2 saat var", "$babyName · ${apptLine(a)}", before)
}

/** Başka ekranlardan (Fark ettiklerimiz, asistan) doktora soru ekler. */
internal suspend fun addDoctorQuestion(repo: Repository, text: String, topic: String? = null, attach: String? = null) {
    repo.addDoctorItem(QUESTION, text, Repository.today().toString(), DocMeta(topic = topic, attach = attach).enc())
}

// ---------------------------------------------------------------------------- ana sayfa

enum class DoctorProfile { Baby, Mother }

@Composable
internal fun DoctorPage(
    repo: Repository, baby: Baby, backupIo: BackupIo, onBack: () -> Unit, modifier: Modifier = Modifier,
    notifier: com.berkeozkul.babylog.notify.Notifier? = null, onReport: () -> Unit = {}, onVaccines: () -> Unit = {},
    photoPicker: com.berkeozkul.babylog.photo.PhotoPicker? = null,
    profile: DoctorProfile = DoctorProfile.Baby,
) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var prof by remember { mutableStateOf(profile) }
    androidx.compose.runtime.DisposableEffect(prof) {
        docWho = if (prof == DoctorProfile.Mother) "M" else null
        onDispose { docWho = null }
    }
    val allItems by repo.doctorItems().collectAsState(initial = emptyList())
    val items = allItems.filter { (it.m().who == "M") == (prof == DoctorProfile.Mother) }
    val today = Repository.today()
    val appts = items.filter { it.kind == APPT }
    val upcoming = appts.filter { it.done == 0L && (it.day() ?: today) >= today }.sortedBy { it.date + (it.m().time ?: "") }
    val next = upcoming.firstOrNull()
    val open = items.filter { it.kind == QUESTION && it.done == 0L }
        .sortedWith(compareByDescending<DoctorItem> { it.m().important }.thenBy { it.id })
    var page by remember { mutableStateOf<String?>(null) }
    var pageId by remember { mutableStateOf(0L) }
    var addQ by remember { mutableStateOf<String?>(null) }
    var editQ by remember { mutableStateOf<DoctorItem?>(null) }
    var addAppt by remember { mutableStateOf(false) }
    var quick by remember { mutableStateOf("") }

    when (page) {
        "exam" -> items.firstOrNull { it.id == pageId }?.let { a ->
            ExamMode(repo, a, items.filter { it.kind == QUESTION && it.done == 0L && (it.m().apptId == null || it.m().apptId == a.id) }
                .sortedWith(compareByDescending<DoctorItem> { it.m().important }.thenBy { it.id }),
                onBack = { page = null }, onFinish = { page = "summary" }, modifier = modifier)
            return
        }
        "summary" -> items.firstOrNull { it.id == pageId }?.let { a ->
            VisitSummary(repo, baby, a, items.filter { it.kind == QUESTION && it.m().apptId == a.id }, backupIo, onBack = { page = null }, modifier = modifier, notifier = notifier)
            return
        }
        "notes" -> { DoctorNotesPage(items, onBack = { page = null }, onOpen = { pageId = it.id; page = "summary" }, modifier = modifier); return }
    }

    DetailPage("Doktor", onBack, modifier, subtitle = "Sorular ve notlar", action = "Notlar", onAction = { page = "notes" }) {
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(20.dp))
                .background(c.surfaceSubtle).padding(3.dp),
        ) {
            listOf(DoctorProfile.Baby to baby.name.ifBlank { "Bebek" }, DoctorProfile.Mother to "Anne").forEach { (p, label) ->
                val sel = prof == p
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(17.dp)).background(if (sel) c.surface else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { prof = p },
                    contentAlignment = Alignment.Center,
                ) { Text(label, fontSize = 14.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, color = if (sel) c.textStrong else c.textMuted) }
            }
        }
        if (next == null && open.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(c.actionContainer), contentAlignment = Alignment.Center) {
                    Icon(LineIcons.Question, null, tint = c.action, modifier = Modifier.size(28.dp))
                }
                Text("Randevuya hazırlanın", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
                Text(
                    "Aklınıza gelen soruları biriktirin; muayenede tek tek sorun, cevapları ve yapılacakları kaydedin.",
                    fontSize = 15.sp, lineHeight = 22.sp, color = c.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
                )
                PrimaryAction("Randevu ekle", top = 20.dp) { addAppt = true }
                SecondaryAction("Önce soru ekle", modifier = Modifier.padding(top = 8.dp)) { addQ = "" }
            }
            FootNote("“Fark ettiklerimiz” kartındaki bir gözlemi de tek dokunuşla soruya çevirebilirsiniz.")
        } else {
            if (next != null) {
                val d = next.day()
                val m = next.m()
                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(LineIcons.Calendar, null, tint = c.action, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        val dd = d?.let { today.daysUntil(it) }
                        Text("SONRAKİ RANDEVU · ${when (dd) { null -> ""; 0 -> "BUGÜN"; 1 -> "YARIN"; else -> "$dd GÜN SONRA" }}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, color = c.action, modifier = Modifier.weight(1f))
                        Text("Sil", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.clickable { scope.launch { repo.deleteDoctorItem(next.id) } })
                    }
                    Text(apptLine(next), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 6.dp))
                    listOfNotNull(m.doctor, m.place).joinToString(" · ").takeIf { it.isNotBlank() }?.let {
                        Text(it, fontSize = 14.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
                    }
                    Text("HAZIRLIK", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, color = c.textMuted, modifier = Modifier.padding(top = 14.dp))
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrepChip(LineIcons.Question, "${open.count { it.m().apptId == null || it.m().apptId == next.id }} soru")
                        PrepChip(LineIcons.Report, "Rapor hazır", onReport)
                        PrepChip(LineIcons.Calendar, "Aşı defteri", onVaccines)
                    }
                    PrimaryAction("Muayene modunu başlat", top = 14.dp) { pageId = next.id; page = "exam" }
                }
            } else {
                Row(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable { addAppt = true }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(LineIcons.Plus, null, tint = c.action, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Randevu ekle", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.action)
                }
            }
            // hızlı soru
            Row(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().heightIn(min = 50.dp).clip(RoundedCornerShape(10.dp))
                    .background(c.surface).border(1.dp, c.border, RoundedCornerShape(10.dp)).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (quick.isEmpty()) Text("Aklınıza gelen soruyu yazın…", fontSize = 15.sp, color = c.textMuted)
                    BasicTextField(quick, { quick = it }, textStyle = TextStyle(fontSize = 15.sp, color = c.textStrong), cursorBrush = SolidColor(c.action), modifier = Modifier.fillMaxWidth())
                }
                Box(Modifier.size(48.dp).clickable { addQ = quick; quick = "" }, contentAlignment = Alignment.Center) {
                    Icon(LineIcons.Plus, "Soru ekle", tint = c.action, modifier = Modifier.size(20.dp))
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
                Text("Sorulacaklar · ${open.size}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                Text("Önemliler üstte", fontSize = 13.sp, color = c.textMuted)
            }
            open.forEach { q -> QuestionRow(q) { editQ = q } }
            if (open.isEmpty()) FootNote("Henüz soru yok. Yukarıya yazıp + ile ekleyin.", top = 8)
            val past = appts.filter { it.done == 1L }.sortedByDescending { it.date }.firstOrNull()
            if (past != null) {
                SectionCaps("Son randevu", top = 20)
                ListRow(apptLine(past), past.m().summary ?: "Özet ve yapılacaklar", onClick = { pageId = past.id; page = "summary" })
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (addQ != null || editQ != null) {
        QuestionSheet(repo, editQ, addQ ?: "", upcoming, photoPicker, onDismiss = { addQ = null; editQ = null })
    }
    if (addAppt) AppointmentSheet(repo) { addAppt = false }
    // Yaklaşan randevular için bir gün önce 19:00'da ve randevudan 2 saat önce hatırlat.
    LaunchedEffect(upcoming.map { it.id to it.date + it.meta }) {
        val n = notifier ?: return@LaunchedEffect
        upcoming.forEach { a -> scheduleApptReminders(n, baby.name, a) }
    }
}

@Composable
private fun PrepChip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit = {}) {
    val c = LocalBebekColors.current
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).background(c.background).border(1.dp, c.border, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.textMuted, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, fontSize = 13.sp, color = c.textStrong)
    }
}

@Composable
private fun Tag(text: String) {
    val c = LocalBebekColors.current
    Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.textMuted,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(c.background).border(1.dp, c.border, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionRow(q: DoctorItem, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    val m = q.m()
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(q.text, fontSize = 16.sp, fontWeight = if (m.important) FontWeight.SemiBold else FontWeight.Normal, color = c.textStrong, modifier = Modifier.weight(1f, fill = false))
                if (m.important) Icon(LineIcons.Warning, "Önemli", tint = c.warning, modifier = Modifier.padding(start = 6.dp).size(14.dp))
            }
            FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                m.topic?.let { Tag(it) }
                m.attach?.let { a -> Tag("Ek: ${a.substringBefore(" — ")}") }
                if (m.photos.isNotEmpty()) Tag("Fotoğraf · ${m.photos.size}")
            }
        }
    }
    RowDivider(inset = 20)
}

// ---------------------------------------------------------------------------- soru ekle

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionSheet(repo: Repository, editing: DoctorItem?, initial: String, upcoming: List<DoctorItem>, picker: com.berkeozkul.babylog.photo.PhotoPicker?, onDismiss: () -> Unit) {
    var photos by remember { mutableStateOf(editing?.m()?.photos ?: emptyList()) }
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val m0 = editing?.m() ?: DocMeta()
    var text by remember { mutableStateOf(editing?.text ?: initial) }
    var topic by remember { mutableStateOf(m0.topic ?: "Diğer") }
    var important by remember { mutableStateOf(m0.important) }
    var attachOn by remember { mutableStateOf(m0.attach != null) }
    var apptIdx by remember { mutableIntStateOf(upcoming.indexOfFirst { it.id == m0.apptId }.coerceAtLeast(0)) }
    val evidence by produceState<Pair<String, String>?>(null, topic) { value = topicEvidence(repo, topic) }
    DesignSheet(if (editing == null) "Soru ekle" else "Soruyu düzenle", onDismiss) {
        FieldLabel("Soru")
        DesignInput(text, { text = it }, "Örn. Gece 3–4 kez uyanması normal mi?", focused = editing == null)
        FieldLabel("Konu")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TOPICS.forEach { t ->
                val sel = t == topic
                Text(t, fontSize = 15.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, color = c.textStrong,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (sel) c.actionContainer else c.surface)
                        .border(if (sel) 2.dp else 1.dp, if (sel) c.action else c.border, RoundedCornerShape(10.dp))
                        .clickable { topic = t }.padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }
        FieldLabel("Kayıt ekle (doktor görsün)")
        val ev = evidence
        if (ev != null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (attachOn) c.actionContainer else c.surface)
                    .border(1.dp, if (attachOn) c.action else c.border, RoundedCornerShape(10.dp)).clickable { attachOn = !attachOn }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(LineIcons.Report, null, tint = c.action, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(ev.first, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(ev.second, fontSize = 13.sp, color = c.textMuted)
                }
                DesignSwitch(attachOn) { attachOn = it }
            }
        } else Text("Bu konu için son 7 günde kayıt yok.", fontSize = 14.sp, color = c.textMuted)
        if (picker != null) {
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                photos.forEach { p ->
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).clickable { photos = photos - p }) {
                        coil3.compose.AsyncImage(com.berkeozkul.babylog.photo.photoUri(p), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.size(56.dp))
                    }
                }
                if (photos.size < 4) PrepButton(LineIcons.Image, "Fotoğraf") {
                    picker.pick(com.berkeozkul.babylog.photo.PhotoSource.GALLERY) { path -> if (path != null) photos = photos + path }
                }
            }
            if (photos.isNotEmpty()) Text("Kaldırmak için fotoğrafa dokunun", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Önemli olarak işaretle", fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
            DesignSwitch(important) { important = it }
        }
        if (upcoming.isNotEmpty()) {
            FieldLabel("Hangi randevu?")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(upcoming[apptIdx].let { a -> listOfNotNull(a.day()?.let(::trShortDate), a.text).joinToString(" · ") }, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                if (upcoming.size > 1) Text("Değiştir", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                    modifier = Modifier.clickable { apptIdx = (apptIdx + 1) % upcoming.size }.padding(4.dp))
            }
        }
        PrimaryAction(if (editing == null) "Ekle" else "Kaydet", enabled = text.isNotBlank()) {
            val meta = m0.copy(topic = topic, important = important, apptId = upcoming.getOrNull(apptIdx)?.id,
                attach = if (attachOn && ev != null) "${ev.first} — ${ev.second}" else null, photos = photos)
            scope.launch {
                if (editing == null) repo.addDoctorItem(QUESTION, text.trim(), Repository.today().toString(), meta.enc())
                else save(repo, editing, meta, text = text.trim())
                onDismiss()
            }
        }
        if (editing != null) SecondaryAction("Soruyu sil", modifier = Modifier.padding(top = 8.dp)) {
            scope.launch { repo.deleteDoctorItem(editing.id); onDismiss() }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AppointmentSheet(repo: Repository, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var type by remember { mutableStateOf<String?>("Kontrol") }
    var date by remember { mutableStateOf(Repository.today().plus(1, DateTimeUnit.DAY)) }
    var time by remember { mutableStateOf("10:00") }
    var doctor by remember { mutableStateOf("") }
    var place by remember { mutableStateOf("") }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    DesignSheet("Randevu ekle", onDismiss) {
        FieldLabel("Ne için?")
        DesignInput(text, { text = it }, "Örn. 4. ay kontrolü", focused = true)
        FieldLabel("Tür")
        ChoiceRow(VISIT_TYPES, type) { type = it }
        FieldLabel("Tarih ve saat")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1.4f)) { TimeField("${WD[date.dayOfWeek.ordinal]} ${trShortDate(date)}") { pickDate = true } }
            Box(Modifier.weight(1f)) { TimeField(time) { pickTime = true } }
        }
        FieldLabel("Doktor (isteğe bağlı)")
        DesignInput(doctor, { doctor = it }, "Dr. adı")
        FieldLabel("Yer (isteğe bağlı)")
        DesignInput(place, { place = it }, "Klinik / hastane")
        PrimaryAction("Kaydet", enabled = text.isNotBlank()) {
            scope.launch {
                repo.addDoctorItem(APPT, text.trim(), date.toString(),
                    DocMeta(time = time, type = type, doctor = doctor.trim().ifBlank { null }, place = place.trim().ifBlank { null }).enc())
                onDismiss()
            }
        }
    }
    if (pickDate) FutureDatePicker(date, { pickDate = false }) { date = it }
    if (pickTime) {
        val st = rememberTimePickerState(time.take(2).toIntOrNull() ?: 10, time.takeLast(2).toIntOrNull() ?: 0, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = { TextButton(onClick = { time = "${st.hour.toString().padStart(2, '0')}:${st.minute.toString().padStart(2, '0')}"; pickTime = false }) { Text("Tamam") } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Vazgeç") } },
            text = { TimePicker(st) },
        )
    }
}

// ---------------------------------------------------------------------------- muayene modu

@Composable
private fun ExamMode(repo: Repository, appt: DoctorItem, questions: List<DoctorItem>, onBack: () -> Unit, onFinish: () -> Unit, modifier: Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    // Sorular cevaplandıkça listeden düşer; ilk açıldığı andaki sırayı sabitle.
    val list = remember(appt.id) { questions }
    var idx by remember { mutableIntStateOf(0) }
    var todos by remember { mutableStateOf(appt.m().todos) }
    var answer by remember(idx) { mutableStateOf("") }
    var todoText by remember { mutableStateOf<String?>(null) }
    val speech = rememberSpeechInput { t -> if (t != null) answer = listOf(answer, t).filter { it.isNotBlank() }.joinToString(" ") }

    suspend fun finish() {
        save(repo, appt, appt.m().copy(todos = todos), done = true)
        onFinish()
    }

    val q = list.getOrNull(idx)
    DetailPage("Muayene modu", onBack, modifier, subtitle = listOfNotNull(appt.m().doctor, appt.day()?.let(::trShortDate)).joinToString(" · ").ifBlank { appt.text },
        action = "Bitir", onAction = { scope.launch { finish() } },
        bottom = if (q == null) null else ({
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryAction("Geç", modifier = Modifier.weight(1f)) {
                    scope.launch { save(repo, q, q.m().copy(apptId = appt.id, skipped = true)); if (idx + 1 >= list.size) finish() else idx++ }
                }
                PrimaryAction("Kaydet ve sonraki", modifier = Modifier.weight(2f), top = 0.dp) {
                    scope.launch {
                        save(repo, q, q.m().copy(apptId = appt.id, answer = answer.trim().ifBlank { null }, skipped = false), done = true)
                        save(repo, appt, appt.m().copy(todos = todos))
                        if (idx + 1 >= list.size) finish() else idx++
                    }
                }
            }
        }),
    ) {
        if (q == null) {
            Column(Modifier.padding(20.dp)) {
                Text("Sorulacak soru yok", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text("Randevu özetine geçip ölçümleri ve yapılacakları kaydedebilirsiniz.", fontSize = 15.sp, lineHeight = 22.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
                PrimaryAction("Özete geç", top = 20.dp) { scope.launch { finish() } }
            }
            return@DetailPage
        }
        val m = q.m()
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text("Soru ${idx + 1} / ${list.size}${m.topic?.let { " · $it" } ?: ""}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action)
            Text(q.text, fontSize = 24.sp, lineHeight = 31.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 8.dp))
            m.attach?.let { a ->
                Column(
                    Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(14.dp),
                ) {
                    Text("DOKTORA GÖSTER", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, color = c.textMuted)
                    Text(a.substringBefore(" — "), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 6.dp))
                    Text(a.substringAfter(" — ", ""), fontSize = 15.sp, color = c.textStrong, modifier = Modifier.padding(top = 2.dp))
                }
            }
            if (m.photos.isNotEmpty()) Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                m.photos.forEach { p ->
                    coil3.compose.AsyncImage(com.berkeozkul.babylog.photo.photoUri(p), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.weight(1f).height(140.dp).clip(RoundedCornerShape(10.dp)))
                }
            }
            FieldLabel("Doktorun cevabı")
            Box(
                Modifier.fillMaxWidth().heightIn(min = 110.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(10.dp)).padding(14.dp),
            ) {
                if (answer.isEmpty()) Text(if (speech.listening) speech.partial.ifBlank { "Dinliyorum…" } else "Doktorun söylediklerini yazın", fontSize = 16.sp, color = c.textMuted)
                BasicTextField(answer, { answer = it }, textStyle = TextStyle(fontSize = 16.sp, lineHeight = 23.sp, color = c.textStrong), cursorBrush = SolidColor(c.action), modifier = Modifier.fillMaxWidth())
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrepButton(LineIcons.Mic, if (speech.listening) "Durdur" else "Sesle not") { if (speech.listening) speech.stop() else speech.start() }
                PrepButton(LineIcons.Plus, "Yapılacak ekle") { todoText = "" }
            }
            if (todos.isNotEmpty()) {
                FieldLabel("Yapılacaklar")
                todos.forEach { t -> Text("• ${t.text}", fontSize = 15.sp, color = c.textStrong, modifier = Modifier.padding(vertical = 3.dp)) }
            }
        }
    }
    todoText?.let { tt ->
        DesignSheet("Yapılacak ekle", { todoText = null }) {
            DesignInput(tt, { todoText = it }, "Örn. D vitamini 400 IU devam", focused = true)
            PrimaryAction("Ekle", enabled = tt.isNotBlank()) { todos = todos + Todo(tt.trim()); todoText = null }
        }
    }
}

@Composable
private fun PrepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Row(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, c.border, RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.textStrong, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
    }
}

// ---------------------------------------------------------------------------- randevu özeti

@Composable
private fun VisitSummary(repo: Repository, baby: Baby, appt: DoctorItem, questions: List<DoctorItem>, backupIo: BackupIo, onBack: () -> Unit, modifier: Modifier, notifier: com.berkeozkul.babylog.notify.Notifier? = null) {
    var remindIdx by remember { mutableStateOf<Int?>(null) }
    var nextVisit by remember { mutableStateOf(false) }
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val growth by repo.growth().collectAsState(initial = emptyList())
    val vacc by repo.vaccinesDone().collectAsState(initial = emptyList())
    val g = growth.filter { it.date.take(10) <= appt.date }.maxByOrNull { it.date }
    val vaccineDone = vacc.any { it.doneDate.take(10) == appt.date }
    val m = appt.m()
    var summary by remember(appt.id) { mutableStateOf(m.summary ?: "") }
    var todoText by remember { mutableStateOf<String?>(null) }
    fun fmt(v: Double?, unit: String) = v?.let { "${((kotlin.math.round(it * 100)).toLong()).let { x -> "${x / 100},${(x % 100).toString().padStart(2, '0')}" }} $unit" } ?: "—"
    val answered = questions.filter { it.done == 1L || it.m().skipped }

    fun shareText(): String = buildString {
        appendLine("${baby.name} · ${apptLine(appt)}")
        listOfNotNull(m.doctor, m.place).joinToString(" · ").takeIf { it.isNotBlank() }?.let { appendLine(it) }
        if (summary.isNotBlank()) appendLine("\n$summary")
        if (m.todos.isNotEmpty()) { appendLine("\nYapılacaklar:"); m.todos.forEach { appendLine("${if (it.done) "✓" else "•"} ${it.text}") } }
        if (answered.isNotEmpty()) { appendLine("\nSorular:"); answered.forEach { appendLine("• ${it.text}\n  Doktor: ${it.m().answer ?: "—"}") } }
    }

    DetailPage("Randevu özeti", onBack, modifier, subtitle = listOfNotNull(appt.day()?.let(::trShortDate), appt.text).joinToString(" · "),
        action = "Paylaş", onAction = { backupIo.shareMessage(shareText()) }) {
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("KİLO" to fmt(g?.weightKg, "kg"), "BOY" to fmt(g?.heightCm, "cm").replace(",00 ", ",0 "), "AŞI" to if (vaccineDone) "Yapıldı" else "—").forEach { (l, v) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(12.dp)) {
                    Text(l, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, color = c.textMuted)
                    Text(v, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.textStrong, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        FieldLabelPadded("Doktorun özeti")
        Box(Modifier.padding(horizontal = 20.dp)) {
            DesignInput(summary, { summary = it; scope.launch { save(repo, appt, m.copy(summary = it.ifBlank { null })) } }, "Örn. Gelişim normal, D vitamini devam")
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("YAPILACAKLAR", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, color = c.textMuted, modifier = Modifier.weight(1f))
            Text("+ Ekle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.clickable { todoText = "" }.padding(8.dp))
        }
        if (m.todos.isEmpty()) FootNote("Doktorun önerdiği adımları ekleyin.", top = 4)
        m.todos.forEachIndexed { i, t ->
            Row(
                Modifier.fillMaxWidth().clickable {
                    scope.launch { save(repo, appt, m.copy(todos = m.todos.mapIndexed { j, x -> if (j == i) x.copy(done = !x.done) else x })) }
                }.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(if (t.done) c.action else c.surface).border(1.5.dp, if (t.done) c.action else c.border, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { if (t.done) Icon(LineIcons.Check, null, tint = c.surface, modifier = Modifier.size(14.dp)) }
                Spacer(Modifier.width(12.dp))
                Text(t.text, fontSize = 16.sp, color = if (t.done) c.textMuted else c.textStrong, textDecoration = if (t.done) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f))
                if (!t.done && notifier != null) Text("Hatırlat", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.clickable { remindIdx = i }.padding(start = 8.dp))
                Text("Sil", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.clickable {
                    scope.launch { save(repo, appt, m.copy(todos = m.todos.filterIndexed { j, _ -> j != i })) }
                }.padding(start = 8.dp))
            }
            RowDivider(inset = 54)
        }
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .border(1.dp, c.border, RoundedCornerShape(10.dp)).clickable { nextVisit = true }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Calendar, null, tint = c.action, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text("Sonraki randevuyu ekle", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.action, modifier = Modifier.weight(1f))
        }
        Text("CEVAPLAR · ${answered.count { it.m().answer != null }} / ${answered.size}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, color = c.textMuted,
            modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 6.dp))
        if (answered.isEmpty()) FootNote("Bu randevuda soru kaydedilmedi.", top = 4)
        answered.forEach { q ->
            val qm = q.m()
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (qm.answer != null) LineIcons.Check else LineIcons.Info, null, tint = if (qm.answer != null) c.success else c.textMuted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(q.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                    qm.topic?.let { Tag(it) }
                }
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append("Doktor: "); pop()
                        append(qm.answer ?: if (qm.skipped) "sorulmadı" else "—")
                    },
                    fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong, modifier = Modifier.padding(start = 24.dp, top = 4.dp),
                )
            }
            RowDivider(inset = 20)
        }
        Spacer(Modifier.height(24.dp))
    }
    if (nextVisit) AppointmentSheet(repo) { nextVisit = false }
    remindIdx?.let { i ->
        val t = m.todos.getOrNull(i)
        if (t == null) remindIdx = null else FutureDatePicker(Repository.today().plus(7, DateTimeUnit.DAY), { remindIdx = null }) { d ->
            val tz = kotlinx.datetime.TimeZone.currentSystemDefault()
            val at = kotlinx.datetime.LocalDateTime(d, kotlinx.datetime.LocalTime(9, 0)).toInstant(tz).toEpochMilliseconds()
            notifier?.schedule("todo_${appt.id}_$i", "Doktorun önerisi", "${baby.name} · ${t.text}", at)
            scope.launch { save(repo, appt, m.copy(todos = m.todos.mapIndexed { j, x -> if (j == i) x.copy(text = x.text) else x })) }
            remindIdx = null
        }
    }
    todoText?.let { tt ->
        DesignSheet("Yapılacak ekle", { todoText = null }) {
            DesignInput(tt, { todoText = it }, "Örn. Gece uyanmalarını 3 hafta izle", focused = true)
            PrimaryAction("Ekle", enabled = tt.isNotBlank()) {
                scope.launch { save(repo, appt, m.copy(todos = m.todos + Todo(tt.trim()))) }
                todoText = null
            }
        }
    }
}

@Composable
private fun FieldLabelPadded(text: String) {
    Box(Modifier.padding(horizontal = 20.dp)) { Column { FieldLabel(text) } }
}

// ---------------------------------------------------------------------------- tüm notlar

@Composable
private fun DoctorNotesPage(items: List<DoctorItem>, onBack: () -> Unit, onOpen: (DoctorItem) -> Unit, modifier: Modifier) {
    val c = LocalBebekColors.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Hepsi") }
    val qs = items.filter { it.kind == QUESTION }
    val entries = items.filter { (it.kind == APPT && it.done == 1L) || it.kind == NOTE }.filter { e ->
        val m = e.m()
        (filter == "Hepsi" || m.type == filter) &&
            (query.isBlank() || listOfNotNull(e.text, m.summary, *m.todos.map { it.text }.toTypedArray(),
                *qs.filter { it.m().apptId == e.id }.flatMap { listOfNotNull(it.text, it.m().answer) }.toTypedArray()).any { it.contains(query, true) })
    }.sortedByDescending { it.date }
    DetailPage("Doktor notları", onBack, modifier, subtitle = "Tüm randevular") {
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp))
                .background(c.surface).border(1.dp, c.border, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(BebekIcons.line("M11 4 a7 7 0 1 0 0 14 a7 7 0 0 0 0 -14zM20 20 l-4 -4"), null, tint = c.textMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Notlarda ara: “D vitamini”, “göz”…", fontSize = 15.sp, color = c.textMuted)
                BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp, color = c.textStrong), cursorBrush = SolidColor(c.action), modifier = Modifier.fillMaxWidth())
            }
        }
        Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)) { ChoiceRow(listOf("Hepsi") + VISIT_TYPES, filter, height = 40) { filter = it } }
        if (entries.isEmpty()) FootNote(if (query.isBlank()) "Tamamlanan randevular ve notlar burada listelenir." else "“$query” için not bulunamadı.", top = 20)
        entries.groupBy { it.date.take(4) }.forEach { (year, list) ->
            SectionCaps(year, top = 18)
            list.forEach { e ->
                val d = e.day()
                val m = e.m()
                val eqs = qs.filter { it.m().apptId == e.id && it.done == 1L }
                Row(Modifier.fillMaxWidth().clickable(enabled = e.kind == APPT) { onOpen(e) }.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${d?.dayOfMonth ?: ""}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.textStrong)
                        Text(d?.let { trShortDate(it).substringAfter(' ').uppercase() } ?: "", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (e.kind == NOTE) "Doktor notu" else e.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        val body = if (e.kind == NOTE) e.text else m.summary ?: eqs.mapNotNull { it.m().answer }.joinToString(" ").ifBlank { null }
                        body?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = c.textStrong, maxLines = 2, modifier = Modifier.padding(top = 2.dp)) }
                        if (e.kind == APPT) Text(listOfNotNull("${eqs.size} soru", m.todos.size.takeIf { it > 0 }?.let { "$it yapılacak" }).joinToString(" · "),
                            fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
                    }
                    if (e.kind == APPT) Icon(LineIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(16.dp))
                }
                RowDivider(inset = 76)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
