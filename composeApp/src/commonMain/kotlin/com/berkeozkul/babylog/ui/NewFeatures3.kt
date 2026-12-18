package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.report.PdfBuilder
import com.berkeozkul.babylog.report.PdfDoc
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

/* "Yeni özellikler" 3. parti: bakıcı modu (izinler + devir notu), görüntüleyici (anneanne) ve ilk yıl kitabı PDF. */

/** Bu telefondaki kişinin ailedeki izni ("full", "log_health", "log", "read"). Aile bilgisi okununca güncellenir. */
object MyRole {
    const val KEY = "sync_my_perms"   // sync_: yalnızca bu telefonda
    var perms by mutableStateOf("full")
    var relation by mutableStateOf("")
    val canDelete get() = perms == "full"
    val canHealth get() = perms == "full" || perms == "log_health"
    val viewer get() = perms == "read"

    suspend fun load(repo: Repository) {
        repo.getSetting(KEY)?.split("|")?.let { p -> perms = p.getOrNull(0)?.ifBlank { null } ?: "full"; relation = p.getOrNull(1).orEmpty() }
    }

    suspend fun update(repo: Repository, info: com.berkeozkul.babylog.sync.FamilyInfo?) {
        val me = info?.members?.firstOrNull { it.me } ?: return
        val p = if (me.role == "Yönetici") "full" else me.perms
        if (p != perms || me.relation != relation) { perms = p; relation = me.relation; repo.setSetting(KEY, "$p|${me.relation}") }
    }
}

@Composable
private fun Head3(title: String, sub: String, nini: NiniState, onBack: () -> Unit) {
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
private fun Panel(content: @Composable () -> Unit) {
    val c = LocalBebekColors.current
    Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
        .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp)) { content() }
}

// ───────────────────────────── 5. Bakıcı modu

/** Günün kayıtlarından kısa devir notu: uyku, beslenme, bez ve notlar. */
internal fun handoverNote(events: List<com.berkeozkul.babylog.db.Event>): String {
    fun mins(d: String?) = Regex("(\\d+)\\s*(sa|dk)").findAll(d.orEmpty()).sumOf { (it.groupValues[1].toIntOrNull() ?: 0) * if (it.groupValues[2] == "sa") 60 else 1 }
    val sleeps = events.filter { it.type == "SLEEP" && it.detail != null }
    val feeds = events.filter { it.type == "FEED" || it.type == "NURSE" }
    val ml = events.filter { it.type == "FEED" }.sumOf { Regex("(\\d+)\\s*ml").find(it.detail.orEmpty())?.groupValues?.get(1)?.toIntOrNull() ?: 0 }
    val diapers = events.count { it.type == "DIAPER" }
    val notes = events.filter { it.type == "NOTE" || it.type == "CRY" || it.type == "MED" || it.type == "TEMP" }.map { e ->
        val t = e.at.substring(11, 16)
        when (e.type) { "CRY" -> "$t’te ${e.detail ?: ""} ağladı"; "MED" -> "$t ilaç: ${e.detail ?: ""}"; "TEMP" -> "$t ateş ${e.detail ?: ""}"; else -> "$t ${e.detail ?: ""}" }
    }
    return buildString {
        append("${sleeps.size} uyku (${formatMinutes(sleeps.sumOf { mins(it.detail) })})")
        append(" · ${feeds.size} beslenme"); if (ml > 0) append(" ($ml ml)")
        append(" · $diapers bez.")
        if (notes.isNotEmpty()) append(" " + notes.joinToString(". ") + ".")
    }
}

@Composable
internal fun CaregiverPage(repo: Repository, babyName: String, backupIo: com.berkeozkul.babylog.data.BackupIo?, onBack: () -> Unit, onFamily: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    var note by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { note = handoverNote(repo.eventsSince(Repository.today().toString())) }
    val now = Repository.now()
    Column(modifier.fillMaxWidth().background(c.background).verticalScroll(rememberScrollState())) {
        Head3("Bakıcı", "İzinler aile üyesi ayarından verilir", NiniState.WAVE, onBack)
        Text("İZİN DÜZEYLERİ", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 8.dp))
        Panel {
            val rows = listOf(
                Triple("Kayıt ekleyebilir", "Uyku, beslenme, bez, not", setOf("full", "log_health", "log")),
                Triple("Geçmişi görebilir", "Tüm kayıtlar", setOf("full", "log_health", "log", "read")),
                Triple("Kayıt silebilir", "Yalnızca tam erişim", setOf("full")),
                Triple("Rapor ve sağlık", "Aşı, ilaç geçmişi", setOf("full", "log_health")),
            )
            val levels = listOf("full" to "Tam", "log_health" to "Kayıt+sağlık", "log" to "Kayıt", "read" to "Görüntüle")
            Row { Spacer(Modifier.weight(1.6f)); levels.forEach { (_, l) -> Text(l, fontSize = 11.sp, color = c.textMuted, modifier = Modifier.weight(1f)) } }
            rows.forEach { (t, d, allowed) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1.6f)) {
                        Text(t, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                        Text(d, fontSize = 12.sp, color = c.textMuted)
                    }
                    levels.forEach { (k, l) ->
                        val ok = k in allowed
                        Text(if (ok) "✓" else "–", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (ok) c.success else c.textMuted,
                            modifier = Modifier.weight(1f).semantics { contentDescription = "$l: ${if (ok) "evet" else "hayır"}" })
                    }
                }
            }
            Text("Bakıcıya izin vermek için: Aile › üyeye dokun › yakınlık “Bakıcı”, izin düzeyini seç. Senin iznin: ${com.berkeozkul.babylog.sync.permsLabel(MyRole.perms).lowercase()}.",
                fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
            SecondaryAction("Aile üyelerini aç", Modifier.padding(top = 8.dp)) { onFamily() }
        }
        Text("GÜNÜN DEVİR NOTU · ${now.hour.toString().padStart(2, '0')}:${now.minute.toString().padStart(2, '0')}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 16.dp))
        Panel {
            Text(note.ifBlank { "Bugün henüz kayıt yok." }, fontSize = 16.sp, lineHeight = 23.sp, color = c.textStrong)
            Text("Bugünün kayıtlarından otomatik hazırlandı.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
        }
        if (backupIo != null && note.isNotBlank()) PrimaryAction("Devir notunu paylaş", modifier = Modifier.padding(horizontal = 20.dp)) {
            backupIo.shareMessage("$babyName · bugün\n$note")
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────────── 12. Görüntüleyici (anneanne) ana ekranı

/** Salt okunur üye: yalnızca anılar ve "ilk"ler. Uyku, beslenme gibi kayıtlar gösterilmez. */
@Composable
internal fun ViewerHome(repo: Repository, babyName: String, onOpenMemories: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    val firsts by repo.milestones().collectAsStateCompat()
    val sync = remember { com.berkeozkul.babylog.sync.FamilySyncController(repo) }
    var reactions by remember { mutableStateOf<List<com.berkeozkul.babylog.sync.Reaction>>(emptyList()) }
    var tick by remember { mutableStateOf(0) }
    var commentFor by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(tick) { reactions = runCatching { sync.reactions() }.getOrDefault(emptyList()) }
    Column(modifier.fillMaxSize().background(c.background).verticalScroll(rememberScrollState())) {
        Head3(babyName, "Paylaşılan anılar ve ilkler", NiniState.HAPPY, onBack = {})
        Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.actionContainer).padding(14.dp)) {
            Text("Bu ailede görüntüleme izniniz var: yalnızca paylaşılan fotoğraf ve “ilk”leri görürsünüz. Kalp ve yorum bırakabilirsiniz.", fontSize = 15.sp, color = c.textStrong)
        }
        firsts.sortedByDescending { it.date }.forEach { m -> MemoryReactions(m, reactions, onHeart = {
            scope.launch { runCatching { sync.addReaction(m.id, "heart") }; tick++ }
        }, onComment = { commentFor = m.id }) }
        if (firsts.isEmpty()) Text("Henüz paylaşılan bir anı yok.", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(20.dp))
        PrimaryAction("Fotoğrafları aç", modifier = Modifier.padding(horizontal = 20.dp)) { onOpenMemories() }
        Spacer(Modifier.height(24.dp))
    }
    commentFor?.let { id ->
        var text by remember(id) { mutableStateOf("") }
        DesignSheet("Yorum yaz", { commentFor = null }) {
            DesignInput(text, { text = it.take(500) }, "Ne güzel!", focused = true)
            PrimaryAction("Gönder", enabled = text.isNotBlank()) {
                scope.launch { runCatching { sync.addReaction(id, "comment", text.trim()) }; commentFor = null; tick++ }
            }
        }
    }
}

/** Anı kartı + kalp sayısı + yorumlar (görüntüleyici ve aile için ortak). */
@Composable
internal fun MemoryReactions(m: com.berkeozkul.babylog.db.Milestone, all: List<com.berkeozkul.babylog.sync.Reaction>, onHeart: () -> Unit, onComment: () -> Unit) {
    val c = LocalBebekColors.current
    val mine = all.filter { it.milestone == m.id }
    val hearts = mine.count { it.kind == "heart" }
    val liked = mine.any { it.kind == "heart" && it.me }
    Panel {
        m.photoPath?.takeIf { it.isNotBlank() }?.let {
            coil3.compose.AsyncImage(com.berkeozkul.babylog.photo.photoUri(it), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(10.dp)))
        }
        Text(m.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 8.dp))
        Text(runCatching { trShortDate(LocalDate.parse(m.date.take(10))) }.getOrDefault(m.date), fontSize = 13.sp, color = c.textMuted)
        m.note?.takeIf { it.isNotBlank() && !it.startsWith("[") }?.let { Text(it, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.padding(top = 6.dp)) }
        mine.filter { it.kind == "comment" }.forEach { r ->
            Text("${r.name.ifBlank { "Aile" }}: ${r.body.orEmpty()}", fontSize = 14.sp, color = c.textStrong, modifier = Modifier.padding(top = 6.dp))
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${if (liked) "♥" else "♡"} $hearts", fontSize = 15.sp, color = if (liked) c.error else c.textStrong,
                modifier = Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(c.surfaceSubtle).clickable(onClick = onHeart)
                    .semantics { contentDescription = if (liked) "Kalbi geri al, $hearts kalp" else "Kalp bırak, $hearts kalp" }.padding(horizontal = 16.dp, vertical = 12.dp))
            Text("Yorum yaz", fontSize = 15.sp, color = c.textStrong, modifier = Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp))
                .background(c.surfaceSubtle).clickable(onClick = onComment).padding(horizontal = 16.dp, vertical = 12.dp))
        }
    }
}

@Composable
private fun kotlinx.coroutines.flow.Flow<List<com.berkeozkul.babylog.db.Milestone>>.collectAsStateCompat() =
    androidx.compose.runtime.produceState(emptyList<com.berkeozkul.babylog.db.Milestone>(), this) { collect { value = it } }

// ───────────────────────────── 10. İlk yıl kitabı (PDF)

@Composable
internal fun FirstYearBookPage(repo: Repository, babyName: String, birth: String, backupIo: com.berkeozkul.babylog.data.BackupIo?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var firsts by remember { mutableStateOf(true) }
    var growth by remember { mutableStateOf(true) }
    var numbers by remember { mutableStateOf(true) }
    var photos by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var counts by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { counts = "${repo.milestones().first().size} ilk · ${repo.growth().first().size} ölçüm" }
    Column(modifier.fillMaxWidth().background(c.background).verticalScroll(rememberScrollState())) {
        Head3("İlk yıl kitabı", "PDF · $counts", NiniState.READING, onBack)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.action).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            NiniMascot(NiniState.READING, 72.dp, priority = 3)
            Text("$babyName · İlk yıl", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = c.actionContent, modifier = Modifier.padding(top = 8.dp))
            Text("BabyLog", fontSize = 13.sp, color = c.actionContent.copy(alpha = 0.8f))
        }
        Text("BÖLÜMLER", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 16.dp))
        Panel {
            listOf(Triple("Fotoğraflar (aylık + anılar)", photos) { v: Boolean -> photos = v }, Triple("İlkler ve anılar", firsts) { v: Boolean -> firsts = v }, Triple("Büyüme ölçümleri", growth) { v: Boolean -> growth = v },
                Triple("Yılın sayıları", numbers) { v: Boolean -> numbers = v }).forEach { (t, on, set) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { set(!on) }.semantics { role = Role.Checkbox; stateDescription = if (on) "Dahil" else "Dahil değil" },
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(t, fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                    Text(if (on) "✓ Dahil" else "Dahil değil", fontSize = 14.sp, color = if (on) c.action else c.textMuted, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (backupIo != null) PrimaryAction(if (busy) "Hazırlanıyor…" else "PDF oluştur ve paylaş", enabled = !busy && (firsts || growth || numbers || photos), modifier = Modifier.padding(horizontal = 20.dp)) {
            busy = true
            scope.launch {
                runCatching {
                    val doc = buildFirstYearBook(repo, babyName, birth, firsts, growth, numbers, photos).withFonts(loadPdfFonts())
                    backupIo.sharePdf("${babyName}_ilk_yil.pdf", doc)
                }
                busy = false
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private suspend fun buildFirstYearBook(repo: Repository, name: String, birth: String, firsts: Boolean, growth: Boolean, numbers: Boolean, photos: Boolean): PdfDoc {
    val pages = mutableListOf<List<com.berkeozkul.babylog.report.PdfOp>>()
    val teal = 0xFF2E6F68; val ink = 0xFF202522; val muted = 0xFF6B716E
    fun date(s: String) = runCatching { trShortDate(LocalDate.parse(s.take(10))) }.getOrDefault(s.take(10))
    // Kapak
    PdfBuilder().apply {
        rect(0f, 0f, PdfDoc.W, PdfDoc.H, teal)
        text(PdfDoc.W / 2, 360f, name, 40f, bold = true, color = 0xFFFFFFFF, center = true)
        text(PdfDoc.W / 2, 400f, "İlk yıl", 20f, color = 0xFFFFFFFF, center = true)
        text(PdfDoc.W / 2, 430f, "Doğum: ${date(birth)}", 13f, color = 0xFFDDEEEA, center = true)
        text(PdfDoc.W / 2, 800f, "BabyLog", 11f, color = 0xFFDDEEEA, center = true)
        pages += ops.toList()
    }
    fun listPages(title: String, rows: List<Pair<String, String>>) {
        rows.chunked(22).ifEmpty { listOf(emptyList()) }.forEach { chunk ->
            PdfBuilder().apply {
                text(48f, 70f, title, 22f, bold = true, color = teal)
                line(48f, 84f, PdfDoc.W - 48f, 84f, 1f, 0xFFCCCCCC)
                if (chunk.isEmpty()) text(48f, 120f, "Henüz kayıt yok.", 12f, color = muted)
                chunk.forEachIndexed { i, (a, b) ->
                    val y = 116f + i * 30f
                    text(48f, y, a, 12f, color = ink)
                    text(PdfDoc.W - 48f, y, b, 12f, color = muted, right = true)
                    line(48f, y + 10f, PdfDoc.W - 48f, y + 10f, 0.4f, 0xFFE6E6E6)
                }
                pages += ops.toList()
            }
        }
    }
    // Fotoğraflı sayfalar: sayfa başına 4 fotoğraf (2×2), altında başlık ve tarih.
    fun photoPages(title: String, items: List<Triple<String, String, String>>) {
        items.chunked(4).forEach { chunk ->
            PdfBuilder().apply {
                text(48f, 70f, title, 22f, bold = true, color = teal)
                line(48f, 84f, PdfDoc.W - 48f, 84f, 1f, 0xFFCCCCCC)
                chunk.forEachIndexed { i, (path, cap, sub) ->
                    val x = 48f + (i % 2) * 257f; val y = 104f + (i / 2) * 350f
                    image(x, y, 242f, 280f, com.berkeozkul.babylog.photo.resolvePhotoPath(path))
                    text(x, y + 300f, cap.take(40), 12f, bold = true, color = ink)
                    text(x, y + 318f, sub, 10f, color = muted)
                }
                pages += ops.toList()
            }
        }
    }
    if (photos) {
        val months = (0..12).mapNotNull { m -> repo.getSetting("monthly_photo_$m")?.takeIf { it.isNotBlank() }?.let { Triple(it, if (m == 0) "Doğum" else "$m. ay", "Aylık fotoğraf") } }
        val withPhoto = repo.milestones().first().sortedBy { it.date }.mapNotNull { m -> m.photoPath?.takeIf { it.isNotBlank() }?.let { Triple(it, m.title, date(m.date)) } }
        photoPages("Aylık fotoğraflar", months)
        photoPages("Fotoğraflı anılar", withPhoto)
    }
    if (firsts) listPages("İlkler ve anılar", repo.milestones().first().sortedBy { it.date }.map { m -> m.title.take(60) to date(m.date) })
    if (growth) listPages("Büyüme", repo.growth().first().sortedBy { it.date }.map { g ->
        date(g.date) to listOfNotNull(g.weightKg?.let { "${it.toString().replace('.', ',')} kg" }, g.heightCm?.let { "${it.toString().replace('.', ',')} cm" }).joinToString(" · ")
    })
    if (numbers) {
        val ev = repo.eventsSince(birth.take(10))
        listPages("Yılın sayıları", listOf(
            "Bez değişimi" to "${ev.count { it.type == "DIAPER" }}",
            "Beslenme" to "${ev.count { it.type == "FEED" || it.type == "NURSE" }}",
            "Uyku kaydı" to "${ev.count { it.type == "SLEEP" }}",
            "Ek gıda denemesi" to "${ev.count { it.type == "FOOD" }}",
        ))
    }
    return PdfDoc(pages)
}
