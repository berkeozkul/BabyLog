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

private val PRESETS = listOf(
    "Son bir haftada gece kaç kez uyandı?",
    "Beslenmesi yeterli mi?",
    "Bu yaşta neler beklemeliyim?",
)

private const val CHAT_KEY = "assistant_chat"
private const val CHATS_KEY = "assistant_chats"

@kotlinx.serialization.Serializable
private data class Conversation(val id: Long, val title: String, val updatedAt: String, val messages: List<ChatMessage>, val pinned: Boolean = false)

private val TOPIC_PROMPTS = mapOf(
    "Uyku" to listOf("Son bir haftada gece kaç kez uyandı?", "Bugün bir sonraki uykusu ne zaman olmalı?", "Gündüz uykuları yaşına göre yeterli mi?"),
    "Beslenme" to listOf("Beslenmesi yeterli mi?", "Son 3 günde beslenme aralıkları nasıl değişti?", "Islak bez sayısı normal mi?"),
    "Gelişim" to listOf("Bu yaşta neler beklemeliyim?", "Bu hafta hangi oyunları oynayabiliriz?", "Hangi gelişim adımlarını doktora sormalıyım?"),
    "Oyun fikri" to listOf("Bugün 10 dakikalık bir oyun önerir misin?", "Karın üstü zamanını nasıl daha keyifli yaparız?", "Evdeki eşyalarla hangi oyunu oynayabiliriz?"),
)

@kotlinx.serialization.Serializable
private data class ChatMessage(val fromUser: Boolean, val text: String, val source: String? = null)

@Composable
fun AssistantScreen(repo: Repository, baby: Baby, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf<String?>(null) }
    var keyLoaded by remember { mutableStateOf(false) }
    var keyInput by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<ChatMessage>() }
    val chats = remember { mutableStateListOf<Conversation>() }
    var currentId by remember { mutableStateOf(0L) }
    var showChats by remember { mutableStateOf(false) }
    val json = remember { kotlinx.serialization.json.Json { ignoreUnknownKeys = true } }
    @Suppress("DEPRECATION") val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    LaunchedEffect(Unit) {
        apiKey = repo.getSetting(KEY_GEMINI)?.ifBlank { null }
        keyLoaded = true
        repo.getSetting(CHATS_KEY)?.let { raw -> runCatching { json.decodeFromString<List<Conversation>>(raw) }.getOrNull()?.let { chats.addAll(it) } }
        // Eski tek sohbeti listeye taşı
        repo.getSetting(CHAT_KEY)?.let { raw ->
            runCatching { json.decodeFromString<List<ChatMessage>>(raw) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { old ->
                chats.add(0, Conversation(1L, old.firstOrNull { it.fromUser }?.text?.take(60) ?: "Sohbet", Repository.now().toString(), old))
            }
            repo.setSetting(CHAT_KEY, "")
            repo.setSetting(CHATS_KEY, json.encodeToString(chats.toList()))
        }
        chats.firstOrNull()?.let { currentId = it.id; messages.addAll(it.messages) }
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
        messages += ChatMessage(true, q)
        question = ""
        loading = true
        scope.launch {
            val today = Repository.today()
            val since = today.minus(7, DateTimeUnit.DAY)
            runCatching {
                val useRecords = repo.getSetting("privacy_assistant_access")?.toBooleanStrictOrNull() ?: true
                val events = if (useRecords) repo.eventsSince(since.toString()) else emptyList()
                val growth = if (useRecords) repo.latestGrowth() else null
                GeminiClient(key).generate(buildAdvicePrompt(baby, today, events, growth, q))
            }.onSuccess { messages += ChatMessage(false, it, "Kaynak: ${trShortDate(since)} – ${trShortDate(today)} kayıtları") }
                .onFailure { messages += ChatMessage(false, it.message ?: "Bir şeyler ters gitti.") }
            loading = false
            persist()
        }
    }

    if (showChats) {
        fun save() { scope.launch { repo.setSetting(CHATS_KEY, json.encodeToString(chats.toList())) } }
        ChatList(
            chats.toList(), baby.name, modifier,
            onBack = { showChats = false },
            onNew = { newChat() },
            onOpen = { conv -> messages.clear(); messages.addAll(conv.messages); currentId = conv.id; showChats = false },
            onPin = { conv -> val i = chats.indexOfFirst { it.id == conv.id }; if (i >= 0) { chats[i] = conv.copy(pinned = !conv.pinned); save() } },
            onDelete = { conv ->
                chats.removeAll { it.id == conv.id }
                if (conv.id == currentId) { messages.clear(); currentId = 0L }
                save()
            },
            onAsk = { q -> newChat(); ask(q) },
        )
        return
    }

    val nowHour = Repository.now().hour
    val night = niniNight(nowHour)
    DetailPage(
        "Nini", onBack, modifier.imePadding(),
        subtitle = if (loading) "Kayıtlara bakıyor…" else "Çevrimiçi",
        action = "Sohbetler",
        onAction = { persist(); showChats = true },
        bottom = if (apiKey != null) ({
            Text("Nini tıbbi tavsiye vermez. Acil durumda 112.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(bottom = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (question.isEmpty()) Text("Nini’ye sorun…", fontSize = 15.sp, color = c.textMuted)
                    BasicTextField(
                        question, { question = it }, singleLine = true,
                        textStyle = TextStyle(fontSize = 15.sp, color = c.textStrong), cursorBrush = SolidColor(c.action),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.size(8.dp))
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(c.action).clickable { ask(question) },
                    contentAlignment = Alignment.Center,
                ) { BebekIcon(BebekIcons.Send, "Gönder", size = 20.dp, tint = c.actionContent) }
            }
        }) else null,
    ) {
        if (!keyLoaded) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.action) }
        } else if (apiKey == null) {
            Column(Modifier.padding(20.dp)) {
                Text("Tek seferlik kurulum", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                Text(
                    "Nini, Google Gemini'nin ücretsiz katmanını kullanır.\n\n" +
                        "1. aistudio.google.com adresine girin\n2. Google hesabınızla giriş yapın\n" +
                        "3. \"Get API key\" → \"Create API key\" deyin\n4. Anahtarı buraya yapıştırın",
                    fontSize = 14.sp, lineHeight = 21.sp, color = c.textMuted, modifier = Modifier.padding(top = 8.dp),
                )
                FieldLabel("API anahtarı")
                DesignInput(keyInput, { keyInput = it }, "AIza…", focused = true)
                Text("Anahtar yalnızca bu cihazda saklanır.", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
                PrimaryAction("Kaydet ve başla", enabled = keyInput.isNotBlank()) {
                    val k = keyInput.trim()
                    scope.launch { repo.setSetting(KEY_GEMINI, k); apiKey = k }
                }
                NoteBox("Nini bir sağlık uzmanı değildir. Yanıtları tanı, ilaç veya acil durum kararı için kullanmayın.", warning = true)
            }
        } else {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (messages.isEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        NiniOwl(96.dp, if (night) NiniMood.SLEEPY else NiniMood.HAPPY)
                        if (night) {
                            val n = Repository.now()
                            Text("Saat ${n.hour.toString().padStart(2, '0')}:${n.minute.toString().padStart(2, '0')}", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
                            Text("Kısık sesle konuşuyorum. Bir şey sormak isterseniz buradayım.", fontSize = 15.sp, lineHeight = 22.sp, color = c.textMuted,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp, start = 12.dp, end = 12.dp))
                        } else {
                            Text("Merhaba, ben Nini", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 16.dp))
                            Text("Uyku, beslenme ve bakım hakkında sorularınızı ${baby.name} için tutulan kayıtlara bakarak yanıtlarım. Doktorunuzun yerini tutmam.",
                                fontSize = 15.sp, lineHeight = 22.sp, color = c.textMuted,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp, start = 12.dp, end = 12.dp))
                        }
                    }
                    Spacer(Modifier.size(8.dp))
                    listOf("Bugün yeterince uyudu mu?", "Gece neden sık uyanıyor?", "Ne zaman ek gıdaya başlarız?").forEach { p ->
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(24.dp))
                                .clickable { ask(p) }.padding(horizontal = 16.dp, vertical = 13.dp),
                        ) { Text(p, fontSize = 15.sp, color = c.textStrong) }
                    }
                }
                messages.forEach { m ->
                    if (m.fromUser) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            Text(
                                m.text, fontSize = 14.sp, color = c.actionContent,
                                modifier = Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(12.dp)).background(c.action).padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    } else Row(verticalAlignment = Alignment.Top) {
                        NiniOwl(32.dp, if (m === messages.lastOrNull()) NiniMood.TALKING else NiniMood.HAPPY, Modifier.padding(end = 8.dp, top = 2.dp), animate = false)
                        Column {
                            androidx.compose.foundation.text.selection.SelectionContainer {
                                Text(
                                    m.text, fontSize = 14.sp, lineHeight = 20.sp, color = c.textStrong,
                                    modifier = Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(12.dp)).background(c.surface)
                                        .border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(14.dp),
                                )
                            }
                            var copied by remember(m) { mutableStateOf(false) }
                            Text(
                                if (copied) "✓ Kopyalandı" else "Kopyala", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                                modifier = Modifier.padding(top = 6.dp).clickable {
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(m.text)); copied = true
                                },
                            )
                            m.source?.let { Text(it, fontSize = 11.sp, color = c.textMuted, modifier = Modifier.padding(top = 4.dp)) }
                            val asked = messages.getOrNull(messages.indexOf(m) - 1)?.takeIf { it.fromUser }?.text
                            if (asked != null) {
                                var added by remember(m) { mutableStateOf(false) }
                                Text(
                                    if (added) "✓ Doktora sorulacaklara eklendi" else "+ Doktora sor",
                                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (added) c.success else c.action,
                                    modifier = Modifier.padding(top = 6.dp).clickable(enabled = !added) {
                                        added = true
                                        scope.launch { addDoctorQuestion(repo, asked, null, "Nini’den eklendi — ${m.text.take(180)}") }
                                    },
                                )
                            }
                        }
                    }
                }
                if (loading) Row(verticalAlignment = Alignment.CenterVertically) {
                    NiniOwl(32.dp, NiniMood.THINKING)
                    com.berkeozkul.babylog.ui.motion.TypingDots(c.textMuted, Modifier.padding(start = 10.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).padding(horizontal = 12.dp, vertical = 10.dp))
                    Text("Nini yazıyor", fontSize = 13.sp, color = c.textMuted, modifier = Modifier.padding(start = 8.dp))
                }
                if (messages.isNotEmpty() && !loading) {
                    Text(
                        "+ Yeni sohbet", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.action,
                        modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(20.dp))
                            .border(1.dp, c.border, RoundedCornerShape(20.dp)).clickable { newChat() }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

private fun chatTopic(t: String): String {
    val l = t.lowercase()
    return when {
        listOf("uyku", "uyan", "uyu", "gece").any { it in l } -> "Uyku"
        listOf("emzir", "beslen", "mama", "formül", "ek gıda", "süt").any { it in l } -> "Beslenme"
        listOf("bez", "kaka", "çiş").any { it in l } -> "Bez"
        listOf("ateş", "aşı", "hasta", "ilaç", "öksür").any { it in l } -> "Sağlık"
        else -> "Gelişim"
    }
}

private fun chatTopicIcon(t: String) = when (t) {
    "Uyku" -> BtIcons.Uyku; "Beslenme" -> BtIcons.Emzirme; "Bez" -> BtIcons.Bez; "Sağlık" -> BtIcons.Ates; else -> BtIcons.Gelisim
}

private const val PIN = "M9 3.5 h6 M10 3.5 v5 l-3 4 h10 l-3 -4 v-5 M12 12.5 v8"
private val DAY_SHORT = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

private fun chatWhen(at: String): Pair<Int, String> {
    val t = runCatching { kotlinx.datetime.LocalDateTime.parse(at) }.getOrNull() ?: return 3 to ""
    val today = Repository.today()
    val days = t.date.daysUntil(today)
    val hm = "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
    return when {
        days <= 0 -> 1 to hm
        days == 1 -> 2 to "Dün"
        days < 7 -> 2 to DAY_SHORT[t.date.dayOfWeek.ordinal]
        else -> 3 to trShortDate(t.date)
    }
}

@Composable
private fun ChatList(
    chats: List<Conversation>, babyName: String, modifier: Modifier,
    onBack: () -> Unit, onNew: () -> Unit, onOpen: (Conversation) -> Unit,
    onPin: (Conversation) -> Unit, onDelete: (Conversation) -> Unit, onAsk: (String) -> Unit,
) {
    val c = LocalBebekColors.current
    var query by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Conversation?>(null) }
    var swiped by remember { mutableStateOf<Long?>(null) }
    Box(modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                    Icon(LineIcons.ChevronLeft, "Geri", Modifier.size(22.dp), tint = c.textStrong)
                }
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text("Sohbetler", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Text(if (chats.isEmpty()) "Nini · henüz yok" else "Nini · ${chats.size} sohbet", fontSize = 13.sp, color = c.textMuted)
                }
                Row(
                    Modifier.padding(end = 12.dp).height(40.dp).clip(RoundedCornerShape(20.dp)).background(c.action).clickable(onClick = onNew).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(BtIcons.Ekle, null, Modifier.size(18.dp), tint = c.actionContent)
                    Spacer(Modifier.width(6.dp))
                    Text("Yeni", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.actionContent)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (chats.isEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(64.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape), contentAlignment = Alignment.Center) {
                            NiniOwl(56.dp)
                        }
                        Text("$babyName hakkında bir şey sorun", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
                        Text("Nini kayıtlarınıza bakarak yanıt verir. Tıbbi tavsiye vermez; gerektiğinde doktorunuza yönlendirir.",
                            fontSize = 16.sp, lineHeight = 24.sp, color = c.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                    }
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Son bir haftada gece kaç kez uyandı?", "Bugün kaç kez beslendi?", "Son ateş ölçümü ne zamandı?", "Bu hafta bez sayısı nasıl?").forEach { q ->
                            Row(
                                Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                                    .border(1.dp, c.border, RoundedCornerShape(10.dp)).clickable { onAsk(q) }.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(LineIcons.Chat, null, Modifier.size(18.dp), tint = c.action)
                                Text(q, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.padding(start = 10.dp))
                            }
                        }
                    }
                    return@Column
                }
                Row(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceSubtle).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(LineIcons.Search, null, Modifier.size(18.dp), tint = c.textMuted)
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(query, { query = it }, singleLine = true, cursorBrush = SolidColor(c.action),
                        textStyle = TextStyle(fontSize = 15.sp, color = c.textStrong), modifier = Modifier.weight(1f),
                        decorationBox = { inner -> Box { if (query.isEmpty()) Text("Sohbetlerde ara", fontSize = 15.sp, color = c.textMuted); inner() } })
                    if (query.isNotEmpty()) Icon(LineIcons.Close, "Temizle", Modifier.size(18.dp).clickable { query = "" }, tint = c.textMuted)
                }
                val q = query.trim().lowercase()
                val list = chats.filter { q.isEmpty() || it.title.lowercase().contains(q) || it.messages.any { m -> m.text.lowercase().contains(q) } }
                    .sortedByDescending { it.updatedAt }
                val groups = listOf(
                    "SABİTLENEN" to list.filter { it.pinned },
                    "BUGÜN" to list.filter { !it.pinned && chatWhen(it.updatedAt).first == 1 },
                    "BU HAFTA" to list.filter { !it.pinned && chatWhen(it.updatedAt).first == 2 },
                    "DAHA ÖNCE" to list.filter { !it.pinned && chatWhen(it.updatedAt).first == 3 },
                )
                if (list.isEmpty()) Text("Sonuç bulunamadı", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(20.dp))
                groups.forEach { (label, items) ->
                    if (items.isEmpty()) return@forEach
                    Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.7.sp, color = c.textMuted,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                    items.forEach { conv ->
                        SwipeChatRow(conv, open = swiped == conv.id, onSwipe = { o -> swiped = if (o) conv.id else null },
                            onClick = { if (swiped != null) swiped = null else onOpen(conv) },
                            onPin = { swiped = null; onPin(conv) }, onDelete = { swiped = null; confirm = conv })
                        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                    }
                }
                Text("Sola kaydırınca Sabitle / Sil. Aynı eylemler satıra basılı tutunca da açılır.", fontSize = 13.sp, lineHeight = 19.sp, color = c.textMuted, modifier = Modifier.padding(20.dp))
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

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SwipeChatRow(conv: Conversation, open: Boolean, onSwipe: (Boolean) -> Unit, onClick: () -> Unit, onPin: () -> Unit, onDelete: () -> Unit) {
    val c = LocalBebekColors.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val max = with(density) { 168.dp.toPx() }
    var drag by remember { mutableStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val target = if (dragging) drag else if (open) -max else 0f
    val x by androidx.compose.animation.core.animateFloatAsState(target, label = "swipe")
    val topic = chatTopic(conv.title)
    Box(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.End) {
            Column(Modifier.width(84.dp).fillMaxHeight().background(c.surfaceSubtle).clickable(onClick = onPin), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(BebekIcons.line(PIN), null, Modifier.size(20.dp), tint = c.textStrong)
                Text(if (conv.pinned) "Kaldır" else "Sabitle", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 4.dp))
            }
            Column(Modifier.width(84.dp).fillMaxHeight().background(c.error).clickable(onClick = onDelete), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(BtIcons.Sil, null, Modifier.size(20.dp), tint = Color.White)
                Text("Sil", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().offset { androidx.compose.ui.unit.IntOffset(x.toInt(), 0) }.background(c.background)
                .pointerInput(open) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true; drag = if (open) -max else 0f },
                        onDragEnd = { dragging = false; onSwipe(drag < -max / 2) },
                        onDragCancel = { dragging = false },
                    ) { _, d -> drag = (drag + d).coerceIn(-max, 0f) }
                }
                .combinedClickable(onClick = onClick, onLongClick = { onSwipe(!open) }).defaultMinSize(minHeight = 76.dp).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.padding(top = 2.dp).size(40.dp).clip(RoundedCornerShape(12.dp)).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
                Icon(chatTopicIcon(topic), null, Modifier.size(20.dp), tint = c.textStrong)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(conv.title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.textStrong, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (conv.pinned) Icon(BebekIcons.line(PIN), "Sabitlendi", Modifier.padding(start = 8.dp).size(14.dp), tint = c.textMuted)
                    Text(chatWhen(conv.updatedAt).second, fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(start = 8.dp))
                }
                conv.messages.lastOrNull { !it.fromUser }?.let { m ->
                    Text(m.text.replace("\n", " ").replace("*", ""), fontSize = 14.sp, lineHeight = 19.sp, color = c.textMuted, maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                }
                Text(topic, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textMuted,
                    modifier = Modifier.padding(top = 6.dp).border(1.dp, c.border, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 1.dp))
            }
        }
    }
}
