package com.berkeozkul.babylog.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.datetime.daysUntil

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.ai.GeminiClient
import com.berkeozkul.babylog.ai.buildAdvicePrompt
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus

private const val KEY_GEMINI = "gemini_api_key"
private const val CHAT_KEY = "assistant_chat"
private const val CHATS_KEY = "assistant_chats"
private const val RETENTION_DAYS = 30

@kotlinx.serialization.Serializable
private data class Conversation(val id: Long, val title: String, val updatedAt: String, val messages: List<ChatMessage>, val pinned: Boolean = false)

/** [stats]: yanıtın altında gösterilen kayıt kutuları (etiket, değer); [chips]: devam soruları. */
@kotlinx.serialization.Serializable
private data class ChatMessage(
    val fromUser: Boolean, val text: String, val source: String? = null,
    val stats: List<List<String>> = emptyList(), val chips: List<String> = emptyList(),
    /** Kullanıcı mesajında: fotoğrafın ~32 px'lik bulanık önizlemesi (base64). Asıl görsel saklanmaz. */
    val thumb: String? = null,
    /** Fotoğraflı soruya verilen yanıtta: sorunun metni (yanıt işlemleri için). */
    val photoQuestion: String? = null,
)

// Tasarımdaki ikonlar (24'lük ızgara, 1.75 çizgi)
private const val IC_BACK = "M15 5l-7 7 7 7"
private const val IC_CHATS = "M7.5 2.5v4M16.5 2.5v4M3.5 10h17M5.5 4.5h13a2 2 0 012 2v12a2 2 0 01-2 2h-13a2 2 0 01-2-2v-12a2 2 0 012-2zM8 14h2M14 14h2M8 17.5h2"
private const val IC_NEW = "M12 5v14M5 12h14"
private const val IC_SEND = "M9 5l7 7-7 7"
private const val IC_SLEEP = "M19.5 14.6A7.5 7.5 0 019.4 4.5a7.5 7.5 0 1010.1 10.1zM15 3.5h4l-4 4h4"
private const val IC_DROP = "M12 3.5c3.2 3.8 6 7.2 6 10.5a6 6 0 01-12 0c0-3.3 2.8-6.7 6-10.5z"
private const val IC_DIAPER = "M3.5 6.5h17v3.2c0 2.3-1.7 4.2-4 4.8L15 16v2.5H9V16l-1.5-1.5c-2.3-.6-4-2.5-4-4.8zM6.5 6.5v2.5M17.5 6.5v2.5"
private const val IC_ASK = "M4 5.5A2.5 2.5 0 016.5 3h11A2.5 2.5 0 0120 5.5v8a2.5 2.5 0 01-2.5 2.5H10l-4.5 4v-4A1.5 1.5 0 014 14.5zM9.8 7.8a2.3 2.3 0 014.4.9c0 1.5-2.2 1.9-2.2 3.1M12 13.6h.01"
private const val IC_SEARCH = "M11 18a7 7 0 100-14 7 7 0 000 14zM20 20l-4-4"
private const val IC_CAMERA = "M4 8.5A1.5 1.5 0 015.5 7h2.3l1.5-2.2h5.4L16.2 7h2.3A1.5 1.5 0 0120 8.5v9a1.5 1.5 0 01-1.5 1.5h-13A1.5 1.5 0 014 17.5zM12 16a3.2 3.2 0 100-6.4 3.2 3.2 0 000 6.4z"
private const val IC_CLOSE = "M6 6l12 12M18 6L6 18"
private val PHOTO_PROMPTS = listOf("Bu döküntü ne olabilir?", "Bu kaka rengi olağan mı?", "Pişik mi, nasıl bakmalıyım?", "Gözündeki akıntı ne olabilir?")
private const val IC_WARN = "M12 21a9 9 0 100-18 9 9 0 000 18zM12 7.5v5.5M12 16.2v.01"

private val CHAT_PROMPTS = listOf(
    IC_SLEEP to "Bugün yeterince uyudu mu?",
    IC_DROP to "Beslenme aralıkları olağan mı?",
    IC_DIAPER to "Bez sayısı yeterli mi?",
    IC_ASK to "Bu hafta neye dikkat etmeliyim?",
)
private val READY_PROMPTS = listOf("Bugün yeterince uyudu mu?", "Gece neden sık uyanıyor?", "Ne kadar sıklıkla beslemeliyim?")

@Composable
private fun Ic(path: String, size: androidx.compose.ui.unit.Dp, tint: Color) = Icon(BebekIcons.line(path), null, Modifier.size(size), tint = tint)

private fun greeting(h: Int) = when (h) { in 5..11 -> "Günaydın"; in 12..17 -> "İyi günler"; in 18..21 -> "İyi akşamlar"; else -> "İyi geceler" }
private fun hm(min: Int) = "${min / 60} sa ${min % 60} dk"

private fun chatTopic(t: String): String {
    val l = t.lowercase()
    return when {
        listOf("uyku", "uyan", "uyu", "gece").any { it in l } -> "Uyku"
        listOf("emzir", "beslen", "mama", "formül", "ek gıda", "süt").any { it in l } -> "Beslenme"
        listOf("bez", "kaka", "çiş").any { it in l } -> "Bez"
        else -> "Genel"
    }
}

/** Olağan günlük uyku (saat) — yaşa göre genel aralık. */
private fun sleepRange(ageMonths: Int) = when { ageMonths < 4 -> "14–17 sa"; ageMonths < 12 -> "12–15 sa"; ageMonths < 24 -> "11–14 sa"; else -> "10–13 sa" }

/** Konuya göre kayıtlardan hesaplanan kutular, kaynak satırı ve devam soruları. */
private fun recordContext(topic: String, babyName: String, events: List<com.berkeozkul.babylog.db.Event>, today: kotlinx.datetime.LocalDate, ageMonths: Int): Triple<List<List<String>>, String?, List<String>> {
    val byDay = events.groupBy { it.at.take(10) }
    val past = (1..7).map { today.minus(it, DateTimeUnit.DAY).toString() }.filter { byDay[it].orEmpty().isNotEmpty() }
    fun avg(f: (DaySum) -> Int) = if (past.isEmpty()) null else past.sumOf { f(summarize(byDay[it].orEmpty())) } / past.size
    val t = summarize(byDay[today.toString()].orEmpty())
    val who = trPossessive(babyName)
    return when (topic) {
        "Uyku" -> Triple(listOf(listOf("Bugün", hm(t.sleepMin)), listOf("7 gün ort.", avg { it.sleepMin }?.let(::hm) ?: "—"), listOf("Olağan", sleepRange(ageMonths))),
            "Kaynak: $who uyku kayıtları · son 7 gün", listOf("Gece uyanmaları?", "Uyku penceresi", "Haftalık özet"))
        "Beslenme" -> Triple(listOf(listOf("Bugün", "${t.feeds} kez"), listOf("7 gün ort.", avg { it.feeds }?.let { "$it kez" } ?: "—"), listOf("Olağan", if (ageMonths < 3) "8–12 kez" else "6–8 kez")),
            "Kaynak: $who beslenme kayıtları · son 7 gün", listOf("Gece beslenmeleri?", "Emzirme süresi", "Haftalık özet"))
        "Bez" -> Triple(listOf(listOf("Bugün", "${t.diapers}"), listOf("7 gün ort.", avg { it.diapers }?.toString() ?: "—"), listOf("Olağan", "6+ ıslak")),
            "Kaynak: $who bez kayıtları · son 7 gün", listOf("Kaka rengi", "Beslenme yeterli mi?", "Haftalık özet"))
        else -> Triple(emptyList(), "Kaynak: $who kayıtları · son 7 gün", listOf("Uyku nasıl?", "Beslenme nasıl?", "Haftalık özet"))
    }
}

@Composable
fun AssistantScreen(repo: Repository, baby: Baby, modifier: Modifier = Modifier, onBack: () -> Unit = {}, picker: com.berkeozkul.babylog.photo.PhotoPicker? = null) {
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf<String?>(null) }
    var keyLoaded by remember { mutableStateOf(false) }
    var justReady by remember { mutableStateOf(false) }
    var question by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<ChatMessage>() }
    val chats = remember { mutableStateListOf<Conversation>() }
    var currentId by remember { mutableStateOf(0L) }
    var showChats by remember { mutableStateOf(false) }
    var myName by remember { mutableStateOf<String?>(null) }
    val json = remember { kotlinx.serialization.json.Json { ignoreUnknownKeys = true } }
    // Gönderilmeyi bekleyen fotoğraf: yalnız bellekte.
    var pendingImage by remember { mutableStateOf<com.berkeozkul.babylog.photo.ChatImage?>(null) }
    var preparing by remember { mutableStateOf(false) }
    var showPhotoSheet by remember { mutableStateOf(false) }

    fun pickPhoto(source: com.berkeozkul.babylog.photo.PhotoSource) {
        val p = picker ?: return
        showPhotoSheet = false
        p.pick(source) { path ->
            if (path == null) return@pick
            preparing = true
            scope.launch {
                val img = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { com.berkeozkul.babylog.photo.prepareChatImage(path) }
                preparing = false
                if (img != null) pendingImage = img
            }
        }
    }

    LaunchedEffect(Unit) {
        apiKey = repo.getSetting(KEY_GEMINI)?.ifBlank { null }
        // Aileden biri anahtarı girdiyse eşitlemeyle gelir; ekran açıkken de algıla.
        launch { while (apiKey == null) { kotlinx.coroutines.delay(3_000); apiKey = repo.getSetting(KEY_GEMINI)?.ifBlank { null } } }
        myName = repo.getSetting("sync_display_name")?.trim()?.ifEmpty { null }
        keyLoaded = true
        repo.getSetting(CHATS_KEY)?.let { raw -> runCatching { json.decodeFromString<List<Conversation>>(raw) }.getOrNull()?.let { chats.addAll(it) } }
        repo.getSetting(CHAT_KEY)?.let { raw ->
            runCatching { json.decodeFromString<List<ChatMessage>>(raw) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { old ->
                chats.add(0, Conversation(1L, old.firstOrNull { it.fromUser }?.text?.take(60) ?: "Sohbet", Repository.now().toString(), old))
            }
            repo.setSetting(CHAT_KEY, "")
        }
        // 30 günden eski sohbetler silinir
        val cutoff = Repository.today().minus(RETENTION_DAYS, DateTimeUnit.DAY).toString()
        chats.removeAll { !it.pinned && it.updatedAt.take(10) < cutoff }
        repo.setSetting(CHATS_KEY, json.encodeToString(chats.toList()))
        // Nini her açılışta yeni sohbetle başlar; eskiler sağ üstteki Sohbetler'de.
    }

    fun persist() {
        if (messages.isNotEmpty()) {
            if (currentId == 0L) currentId = (chats.maxOfOrNull { it.id } ?: 0L) + 1
            val pinned = chats.firstOrNull { it.id == currentId }?.pinned ?: false
            val conv = Conversation(currentId, messages.firstOrNull { it.fromUser }?.text?.take(60) ?: "Sohbet", Repository.now().toString(), messages.toList().takeLast(80), pinned)
            chats.removeAll { it.id == currentId }
            chats.add(0, conv)
        }
        val all = chats.toList().take(50)
        scope.launch { repo.setSetting(CHATS_KEY, json.encodeToString(all)) }
    }

    fun newChat() { persist(); messages.clear(); currentId = 0L; showChats = false }

    fun ask(q: String) {
        val key = apiKey ?: return
        if (q.isBlank() || loading) return
        val history = messages.map { it.fromUser to it.text }
        val image = pendingImage
        @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
        messages += ChatMessage(true, q.trim(), thumb = image?.let { kotlin.io.encoding.Base64.encode(it.thumb) })
        question = ""
        pendingImage = null
        loading = true
        scope.launch {
            val today = Repository.today()
            val since = today.minus(7, DateTimeUnit.DAY)
            val useRecords = repo.getSetting("privacy_assistant_access")?.toBooleanStrictOrNull() ?: true
            val events = if (useRecords) repo.eventsSince(since.toString()) else emptyList()
            val birth = runCatching { kotlinx.datetime.LocalDate.parse(baby.birthDate) }.getOrNull()
            val ageMonths = birth?.let { (it.daysUntil(today) / 30.44).toInt() } ?: 0
            runCatching {
                val growth = if (useRecords) repo.latestGrowth() else null
                GeminiClient(key).generate(buildAdvicePrompt(baby, today, events, growth, q, history, withPhoto = image != null), image?.jpeg)
            }.onSuccess { answer ->
                val (stats, source, chips) = if (useRecords) recordContext(chatTopic(q), baby.name, events, today, ageMonths) else Triple(emptyList(), null, emptyList())
                messages += if (image != null) ChatMessage(false, answer, photoQuestion = q.trim())
                else ChatMessage(false, answer, source, stats, chips)
            }.onFailure { messages += ChatMessage(false, it.message ?: "Bir şeyler ters gitti.") }
            loading = false
            persist()
        }
    }

    if (!keyLoaded) {
        Box(modifier.fillMaxSize().background(LocalBebekColors.current.background), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
        }
        return
    }
    if (apiKey == null || justReady) {
        NiniSetup(repo, baby.name, modifier, onBack, ready = justReady,
            onSaved = { k -> apiKey = k; justReady = true },
            onStart = { q -> justReady = false; if (q != null) ask(q) })
        return
    }
    if (showChats) {
        ChatList(
            chats.toList(), modifier,
            onBack = { showChats = false },
            onNew = { newChat() },
            onOpen = { conv -> messages.clear(); messages.addAll(conv.messages); currentId = conv.id; showChats = false },
            onDelete = { conv ->
                chats.removeAll { it.id == conv.id }
                if (conv.id == currentId) { messages.clear(); currentId = 0L }
                scope.launch { repo.setSetting(CHATS_KEY, json.encodeToString(chats.toList())) }
            },
        )
        return
    }
    NiniChat(
        babyName = baby.name, myName = myName, messages = messages, loading = loading, question = question,
        onQuestion = { question = it }, onAsk = ::ask, onBack = onBack,
        onChats = { persist(); showChats = true }, onNew = { newChat() }, modifier = modifier,
        canPhoto = picker != null, pendingThumb = pendingImage?.jpeg, preparing = preparing,
        onPhoto = { showPhotoSheet = true }, onRemovePhoto = { pendingImage = null },
        onSaveSymptom = { q -> scope.launch { repo.addEvent("SYMPTOM", "Fotoğraflı soru: " + q.take(120)) } },
        onAddQuestion = { q -> scope.launch { addDoctorQuestion(repo, q.take(200), topic = "Nini") } },
    )
    if (showPhotoSheet) PhotoAskSheet(
        onDismiss = { showPhotoSheet = false },
        onCamera = { pickPhoto(com.berkeozkul.babylog.photo.PhotoSource.CAMERA) },
        onGallery = { pickPhoto(com.berkeozkul.babylog.photo.PhotoSource.GALLERY) },
        onPrompt = { p -> question = p },
        selected = question,
    )
}

// ---------------------------------------------------------------------------- Kurulum

private enum class KeyState { IDLE, CHECKING, ERROR }

@Composable
private fun NiniSetup(repo: Repository, babyName: String, modifier: Modifier, onBack: () -> Unit, ready: Boolean, onSaved: (String) -> Unit, onStart: (String?) -> Unit) {
    val c = LocalBebekColors.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    @Suppress("DEPRECATION") val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var key by remember { mutableStateOf("") }
    var state by remember { mutableStateOf(KeyState.IDLE) }

    fun check() {
        val k = key.trim()
        if (k.isEmpty() || state == KeyState.CHECKING) return
        state = KeyState.CHECKING
        scope.launch {
            runCatching { GeminiClient(k).generate("Merhaba de.") }
                .onSuccess { repo.setSetting(KEY_GEMINI, k); state = KeyState.IDLE; onSaved(k) }
                .onFailure { state = KeyState.ERROR }
        }
    }

    Column(modifier.fillMaxSize().background(c.background).imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) { Ic(IC_BACK, 22.dp, c.textStrong) }
            Text("Nini", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (ready) {
                Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    NiniOwl(88.dp, NiniMood.HAPPY)
                    Text("Nini hazır", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 8.dp))
                    Text("İlk sorunuzu sorun.", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
                }
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
                    READY_PROMPTS.forEach { p ->
                        Box(
                            Modifier.padding(top = 8.dp).fillMaxWidth().defaultMinSize(minHeight = 50.dp).clip(RoundedCornerShape(14.dp)).background(c.surface)
                                .border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable { onStart(p) }.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) { Text(p, fontSize = 15.sp, color = c.textStrong) }
                    }
                }
                return@Column
            }
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                NiniOwl(88.dp, if (state == KeyState.CHECKING) NiniMood.THINKING else NiniMood.HAPPY)
                Text(if (state == KeyState.CHECKING) "Kontrol ediliyor" else "Nini’yi açalım", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 8.dp))
                Text(if (state == KeyState.CHECKING) "Birkaç saniye sürer." else "Bir kerelik, yaklaşık 1 dakika.", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(top = 2.dp))
            }
            val pasted = key.isNotBlank()
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))) {
                listOf(
                    Triple("Google AI Studio’yu açın", "Google hesabınızla giriş yapın", pasted),
                    Triple("“Create API key”e dokunun", "Ücretsiz; kart bilgisi istemez", pasted),
                    Triple("Anahtarı kopyalayıp aşağı yapıştırın", null, false),
                ).forEachIndexed { i, (t, s, done) ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(26.dp).clip(CircleShape).background(if (done) cs.primary else cs.primaryContainer), contentAlignment = Alignment.Center) {
                            if (done) Icon(BebekIcons.line(BebekIcons.Check), null, Modifier.size(14.dp), tint = cs.onPrimary)
                            else Text("${i + 1}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(t, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            if (s != null) Text(s, fontSize = 13.sp, color = c.textMuted)
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                Box(Modifier.fillMaxWidth().height(48.dp).clickable { runCatching { uri.openUri("https://aistudio.google.com/apikey") } }, contentAlignment = Alignment.Center) {
                    Text("AI Studio’yu aç ↗", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = cs.primary)
                }
            }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                Text("API anahtarı", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                val border = when (state) { KeyState.CHECKING -> cs.primary; KeyState.ERROR -> c.warning; else -> c.border }
                Row(
                    Modifier.padding(top = 8.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(c.surface)
                        .border(if (state == KeyState.IDLE) 1.dp else 2.dp, border, RoundedCornerShape(12.dp)).padding(start = 14.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val mono = androidx.compose.ui.text.font.FontFamily.Monospace
                    if (state == KeyState.IDLE) {
                        BasicTextField(
                            key, { key = it.trim() }, singleLine = true, cursorBrush = SolidColor(cs.primary),
                            textStyle = TextStyle(fontSize = 15.sp, fontFamily = mono, color = c.textStrong), modifier = Modifier.weight(1f),
                            decorationBox = { inner -> Box { if (key.isEmpty()) Text("AIza…", fontSize = 15.sp, fontFamily = mono, color = c.textMuted); inner() } },
                        )
                    } else {
                        val masked = if (key.length > 11) key.take(8) + "•".repeat(15) + key.takeLast(3) else key
                        Text(masked, fontSize = 15.sp, fontFamily = mono, color = c.textStrong, maxLines = 1, modifier = Modifier.weight(1f).clickable(enabled = state == KeyState.ERROR) { state = KeyState.IDLE })
                    }
                    when (state) {
                        KeyState.CHECKING -> CircularProgressIndicator(Modifier.size(18.dp), color = cs.primary, trackColor = c.border, strokeWidth = 2.5.dp)
                        KeyState.ERROR -> Ic(IC_WARN, 20.dp, c.warning)
                        else -> if (key.isEmpty()) Box(
                            Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(cs.primaryContainer)
                                .clickable { clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let { key = it } }.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text("Yapıştır", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimaryContainer) }
                    }
                }
                Text(
                    when (state) { KeyState.CHECKING -> "Anahtar kontrol ediliyor…"; KeyState.ERROR -> "Bu anahtar çalışmadı. Tamamını kopyaladığınızdan emin olun."; else -> "Aile paylaşımı açıksa anahtar ailedeki diğer telefonlara da gider; onların ayrıca girmesi gerekmez." },
                    fontSize = 13.sp, color = if (state == KeyState.ERROR) c.warning else c.textMuted, modifier = Modifier.padding(top = 6.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
        }
        Column(Modifier.fillMaxWidth().background(c.background).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp)) {
            if (ready) {
                SetupButton("Sohbete başla", filled = true) { onStart(null) }
            } else {
                Text("Nini sağlık uzmanı değildir; tanı ve acil durum kararı için kullanmayın.", fontSize = 12.sp, lineHeight = 17.sp, color = c.textMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
                if (state == KeyState.ERROR) SetupButton("Tekrar dene", filled = true) { state = KeyState.IDLE; check() }
                else SetupButton("Kaydet ve başla", filled = false) { check() }
            }
        }
    }
}

@Composable
private fun SetupButton(text: String, filled: Boolean, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).clip(RoundedCornerShape(10.dp))
            .background(if (filled) cs.primary else c.surface)
            .then(if (filled) Modifier else Modifier.border(1.dp, c.border, RoundedCornerShape(10.dp)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (filled) cs.onPrimary else c.textStrong) }
}

// ---------------------------------------------------------------------------- Sohbet

@Composable
private fun NiniChat(
    babyName: String, myName: String?, messages: List<ChatMessage>, loading: Boolean, question: String,
    onQuestion: (String) -> Unit, onAsk: (String) -> Unit, onBack: () -> Unit, onChats: () -> Unit, onNew: () -> Unit, modifier: Modifier,
    canPhoto: Boolean = false, pendingThumb: ByteArray? = null, preparing: Boolean = false,
    onPhoto: () -> Unit = {}, onRemovePhoto: () -> Unit = {},
    onSaveSymptom: (String) -> Unit = {}, onAddQuestion: (String) -> Unit = {},
) {
    val done = remember { mutableStateListOf<String>() }
    val c = LocalBebekColors.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    LaunchedEffect(messages.size, loading) { scroll.animateScrollTo(scroll.maxValue) }
    val speech = com.berkeozkul.babylog.voice.rememberSpeechInput { t -> if (!t.isNullOrBlank()) onQuestion(listOf(question, t).filter { it.isNotBlank() }.joinToString(" ")) }
    val night = niniNight(Repository.now().hour)

    Column(modifier.fillMaxSize().background(c.background).imePadding()) {
        Row(
            Modifier.fillMaxWidth().drawBehindBorder(c.border).padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HeaderBtn(IC_BACK, "Geri", onBack)
            NiniOwl(30.dp, if (loading) NiniMood.THINKING else if (night) NiniMood.SLEEPY else NiniMood.HAPPY, animate = false)
            Column(Modifier.weight(1f)) {
                Text("Nini", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(if (loading) "Kayıtlara bakıyor…" else "${trPossessive(babyName)} kayıtlarını biliyor", fontSize = 12.sp, color = c.textMuted, maxLines = 1)
            }
            HeaderBtn(IC_CHATS, "Sohbetler", onChats)
            HeaderBtn(IC_NEW, "Yeni sohbet", onNew)
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
            if (messages.isEmpty() && !loading) {
                Column(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    NiniOwl(84.dp, if (night) NiniMood.SLEEPY else NiniMood.HAPPY)
                    Text(greeting(Repository.now().hour) + (myName?.let { " $it" } ?: ""), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 10.dp))
                    Text("${trPossessive(babyName)} son 7 gününe bakarak yanıt veririm.", fontSize = 15.sp, lineHeight = 22.sp, color = c.textMuted,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(start = 36.dp, end = 36.dp, top = 6.dp))
                }
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp)) {
                    CHAT_PROMPTS.forEach { (icon, p) ->
                        Row(
                            Modifier.padding(top = 8.dp).fillMaxWidth().defaultMinSize(minHeight = 52.dp).clip(RoundedCornerShape(14.dp)).background(c.surface)
                                .border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable { onAsk(p) }.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Ic(icon, 18.dp, cs.primary)
                            Text(p, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            messages.forEachIndexed { i, m ->
                if (m.fromUser) {
                    @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
                    val thumbBytes = remember(m.thumb) { m.thumb?.let { runCatching { kotlin.io.encoding.Base64.decode(it) }.getOrNull() } }
                    if (thumbBytes != null) Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp), contentAlignment = Alignment.CenterEnd) {
                        // Yalnız küçük, bulanık önizleme kalır; asıl fotoğraf gönderildikten sonra hiçbir yerde tutulmaz.
                        Box(Modifier.size(96.dp).clip(RoundedCornerShape(14.dp)).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
                            coil3.compose.AsyncImage(thumbBytes, "Gönderilen fotoğrafın bulanık önizlemesi", contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().blur(8.dp))
                            Ic(IC_CAMERA, 22.dp, Color.White)
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (thumbBytes != null) 6.dp else 14.dp), contentAlignment = Alignment.CenterEnd) {
                        Text(m.text, fontSize = 15.sp, lineHeight = 21.sp, color = cs.onPrimary,
                            modifier = Modifier.fillMaxWidth(0.78f).wrapContentWidth(Alignment.End)
                                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 4.dp, bottomStart = 18.dp)).background(cs.primary)
                                .padding(horizontal = 14.dp, vertical = 10.dp))
                    }
                } else Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    NiniOwl(36.dp, if (i == messages.lastIndex) NiniMood.TALKING else NiniMood.HAPPY, animate = false, wiggleKey = if (i == messages.lastIndex) messages.size else null)
                    Column(Modifier.weight(1f)) {
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(m.text.replace("**", ""), fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong)
                        }
                        if (m.stats.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            m.stats.forEach { s ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(10.dp)) {
                                    Text(s.getOrElse(0) { "" }, fontSize = 11.sp, color = c.textMuted)
                                    Text(s.getOrElse(1) { "" }, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, style = com.berkeozkul.babylog.ui.motion.TabularNums, maxLines = 1)
                                }
                            }
                        }
                        m.source?.let { Text(it, fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp)) }
                        m.photoQuestion?.let { pq ->
                            Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("s$i" to "Belirti olarak kaydet", "q$i" to "Doktora soru ekle").forEach { (id, label) ->
                                    val isDone = id in done
                                    Box(Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (isDone) cs.primaryContainer else c.surface)
                                        .border(1.dp, if (isDone) cs.primaryContainer else c.border, RoundedCornerShape(18.dp))
                                        .clickable(enabled = !isDone) { done += id; if (id.startsWith("s")) onSaveSymptom(pq) else onAddQuestion(pq) }
                                        .padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                        Text(if (!isDone) label else if (id.startsWith("s")) "✓ Belirtilere eklendi" else "✓ Soracaklarım’a eklendi",
                                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (isDone) cs.onPrimaryContainer else c.textStrong)
                                    }
                                }
                            }
                        }
                        if (m.chips.isNotEmpty() && i == messages.lastIndex && !loading) Row(
                            Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            m.chips.forEach { ch ->
                                Box(Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(17.dp))
                                    .clickable { onAsk(ch) }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(ch, fontSize = 13.sp, color = c.textStrong)
                                }
                            }
                        }
                    }
                }
            }
            if (loading) Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                NiniMascot(NiniState.THINK, 36.dp, priority = 8, fallback = { NiniOwl(36.dp, NiniMood.THINKING, animate = false) })
                com.berkeozkul.babylog.ui.motion.TypingDots(c.textMuted,
                    Modifier.clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 12.dp))
            }
            Spacer(Modifier.height(16.dp))
        }
        // Giriş çubuğu
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        if (pendingThumb != null || preparing) Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(64.dp)) {
                Box(Modifier.matchParentSize().clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle).border(1.dp, c.border, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    if (pendingThumb != null) coil3.compose.AsyncImage(pendingThumb, "Eklenecek fotoğraf", contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else CircularProgressIndicator(Modifier.size(20.dp), color = cs.primary, strokeWidth = 2.dp)
                }
                if (pendingThumb != null) Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-8).dp).size(28.dp).clip(CircleShape).background(c.textStrong).clickable(onClick = onRemovePhoto),
                    contentAlignment = Alignment.Center,
                ) { Icon(BebekIcons.line(IC_CLOSE), "Fotoğrafı kaldır", Modifier.size(14.dp), tint = Color.White) }
            }
            Text(if (preparing) "Fotoğraf hazırlanıyor…" else "Fotoğraf sorunuzla gönderilecek · konum bilgisi silindi", fontSize = 12.sp, lineHeight = 16.sp, color = c.textMuted, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().background(c.background).padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canPhoto) Box(Modifier.size(44.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape).clickable(enabled = !loading && !preparing, onClick = onPhoto), contentAlignment = Alignment.Center) {
                Icon(BebekIcons.line(IC_CAMERA), "Fotoğraf ekle", Modifier.size(20.dp), tint = c.textStrong)
            }
            Box(Modifier.size(44.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape).clickable { speech.start() }, contentAlignment = Alignment.Center) {
                Icon(BebekIcons.line(BebekIcons.Mic), "Sesle sor", Modifier.size(20.dp), tint = c.textStrong)
            }
            Box(
                Modifier.weight(1f).defaultMinSize(minHeight = 44.dp).clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(22.dp)).padding(horizontal = 16.dp, vertical = 11.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    question, onQuestion, maxLines = 4, cursorBrush = SolidColor(cs.primary),
                    textStyle = TextStyle(fontSize = 15.sp, color = c.textStrong), modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner -> Box { if (question.isEmpty()) Text(if (speech.listening) speech.partial.ifEmpty { "Dinliyorum…" } else "Bir şey sorun…", fontSize = 15.sp, color = c.textMuted); inner() } },
                )
            }
            val canSend = question.isNotBlank() && !loading && !preparing
            Box(Modifier.size(44.dp).clip(CircleShape).background(if (canSend) cs.primary else c.border).clickable(enabled = canSend) { onAsk(question) }, contentAlignment = Alignment.Center) {
                Icon(BebekIcons.line(IC_SEND), "Gönder", Modifier.size(20.dp), tint = Color.White)
            }
        }
    }
}

private fun Modifier.drawBehindBorder(color: Color) = this.then(
    Modifier.drawBehind { drawLine(color, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 1.dp.toPx()) }
)

@Composable
private fun HeaderBtn(path: String, label: String, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(BebekIcons.line(path), label, Modifier.size(22.dp), tint = c.textStrong)
    }
}

// ---------------------------------------------------------------------------- Eski sohbetler

private val DAY_SHORT = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

private fun chatWhen(at: String): Pair<Int, String> {
    val t = runCatching { kotlinx.datetime.LocalDateTime.parse(at) }.getOrNull() ?: return 3 to ""
    val today = Repository.today()
    val days = t.date.daysUntil(today)
    val hm = "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
    return when {
        days <= 0 -> 1 to hm
        days < 7 -> 2 to DAY_SHORT[t.date.dayOfWeek.ordinal]
        else -> 3 to trShortDate(t.date)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ChatList(chats: List<Conversation>, modifier: Modifier, onBack: () -> Unit, onNew: () -> Unit, onOpen: (Conversation) -> Unit, onDelete: (Conversation) -> Unit) {
    val c = LocalBebekColors.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Conversation?>(null) }
    Box(modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) { Ic(IC_BACK, 22.dp, c.textStrong) }
                Text("Sohbetler", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
                Box(Modifier.padding(end = 12.dp).height(36.dp).clip(RoundedCornerShape(18.dp)).background(cs.primary).clickable(onClick = onNew).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                    Text("+ Yeni", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimary)
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Row(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(22.dp)).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Ic(IC_SEARCH, 18.dp, c.textMuted)
                    BasicTextField(query, { query = it }, singleLine = true, cursorBrush = SolidColor(cs.primary),
                        textStyle = TextStyle(fontSize = 15.sp, color = c.textStrong), modifier = Modifier.weight(1f),
                        decorationBox = { inner -> Box { if (query.isEmpty()) Text("Sohbetlerde ara", fontSize = 15.sp, color = c.textMuted); inner() } })
                }
                val q = query.trim().lowercase()
                val list = chats.filter { q.isEmpty() || it.title.lowercase().contains(q) || it.messages.any { m -> m.text.lowercase().contains(q) } }.sortedByDescending { it.updatedAt }
                if (chats.isEmpty()) Text("Henüz sohbet yok.", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(20.dp))
                else if (list.isEmpty()) Text("Sonuç bulunamadı", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(20.dp))
                listOf("BUGÜN" to 1, "BU HAFTA" to 2, "DAHA ÖNCE" to 3).forEach { (label, g) ->
                    val items = list.filter { chatWhen(it.updatedAt).first == g }
                    if (items.isEmpty()) return@forEach
                    Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp))
                    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))) {
                        items.forEachIndexed { i, conv ->
                            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                            Row(
                                Modifier.fillMaxWidth().combinedClickable(onClick = { onOpen(conv) }, onLongClick = { confirm = conv }).padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(conv.title, fontSize = 15.sp, color = c.textStrong, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(chatWhen(conv.updatedAt).second, fontSize = 13.sp, color = c.textMuted)
                            }
                        }
                    }
                }
                Text("Sohbetler 30 gün sonra silinir · Silmek için basılı tutun", fontSize = 12.sp, color = c.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp))
            }
        }
        confirm?.let { conv ->
            Box(Modifier.fillMaxSize().background(Color(0x73202522)).clickable(interactionSource = null, indication = null) { confirm = null })
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
                    .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
            ) {
                Text("Sohbet silinsin mi?", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text("“${conv.title}” ve ${conv.messages.size} mesajı silinir. Bebeğin kayıtları etkilenmez.", fontSize = 16.sp, lineHeight = 23.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(20.dp))
                Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, c.border, RoundedCornerShape(10.dp)).clickable { confirm = null }, contentAlignment = Alignment.Center) {
                    Text("Vazgeç", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, c.error, RoundedCornerShape(10.dp)).clickable { onDelete(conv); confirm = null }, contentAlignment = Alignment.Center) {
                    Text("Sohbeti sil", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.error)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------- Fotoğrafla sor

@Composable
private fun PhotoAskSheet(onDismiss: () -> Unit, onCamera: () -> Unit, onGallery: () -> Unit, onPrompt: (String) -> Unit, selected: String) {
    val c = LocalBebekColors.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    DesignSheet("Fotoğrafla sor", onDismiss, subtitle = "Döküntü, kaka rengi, pişik gibi görünen şeyler için") {
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.background).border(1.dp, c.border, RoundedCornerShape(14.dp))) {
            listOf(Triple(IC_CAMERA, "Fotoğraf çek", onCamera), Triple(BebekIcons.Image, "Galeriden seç", onGallery)).forEachIndexed { i, (icon, label, action) ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                Row(Modifier.fillMaxWidth().height(56.dp).clickable(onClick = action).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Ic(icon, 22.dp, cs.primary)
                    Text(label, fontSize = 16.sp, color = c.textStrong, modifier = Modifier.weight(1f))
                }
            }
        }
        Text("HAZIR SORULAR", fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, color = c.textMuted, modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp))
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PHOTO_PROMPTS.forEach { p ->
                val on = p == selected
                Box(Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (on) cs.primaryContainer else c.surface)
                    .border(1.dp, if (on) cs.primary else c.border, RoundedCornerShape(18.dp)).clickable { onPrompt(p) }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Text(p, fontSize = 13.sp, color = if (on) cs.onPrimaryContainer else c.textStrong)
                }
            }
        }
        NoteBox("Fotoğraf göndermeden önce küçültülür ve konum gibi bilgileri silinir. Yalnız yanıt için Google Gemini’ye gönderilir; uygulama fotoğrafı saklamaz, sohbette yalnız bulanık küçük bir önizleme kalır. Nini tanı koymaz; acil bir durumda 112’yi arayın.",
            modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(20.dp))
    }
}
