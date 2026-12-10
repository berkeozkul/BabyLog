package com.berkeozkul.babylog.ui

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
private data class Conversation(val id: Long, val title: String, val updatedAt: String, val messages: List<ChatMessage>)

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
            val conv = Conversation(currentId, messages.firstOrNull { it.fromUser }?.text?.take(60) ?: "Sohbet", Repository.now().toString(), messages.toList().takeLast(80))
            chats.removeAll { it.id == currentId }
            chats.add(0, conv)
        }
        val all = chats.toList().take(50)
        scope.launch { repo.setSetting(CHATS_KEY, json.encodeToString(all)) }
    }

    fun newChat() { persist(); messages.clear(); currentId = 0L; showChats = false }

    if (showChats) {
        DetailPage("Sohbetler", { showChats = false }, modifier, subtitle = "${chats.size} sohbet", action = "Yeni sohbet", onAction = { newChat() }) {
            if (chats.isEmpty()) Text("Henüz kayıtlı sohbet yok.", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(20.dp))
            chats.toList().forEach { conv ->
                val selected = conv.id == currentId
                Row(
                    Modifier.fillMaxWidth().background(if (selected) c.actionContainer else c.background)
                        .clickable { messages.clear(); messages.addAll(conv.messages); currentId = conv.id; showChats = false }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(conv.title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.textStrong, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(trShortDateTime(conv.updatedAt) + " · ${conv.messages.size} mesaj", fontSize = 13.sp, color = c.textMuted)
                    }
                    Text("Sil", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.error,
                        modifier = Modifier.clickable {
                            chats.removeAll { it.id == conv.id }
                            if (conv.id == currentId) { messages.clear(); currentId = 0L }
                            scope.launch { repo.setSetting(CHATS_KEY, json.encodeToString(chats.toList())) }
                        }.padding(8.dp))
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            }
        }
        return
    }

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

    DetailPage(
        "Asistan", onBack, modifier.imePadding(),
        subtitle = "${baby.name}'in kayıtlarını kullanır",
        action = if (messages.isNotEmpty() || chats.isNotEmpty()) "Sohbetler" else null,
        onAction = { persist(); showChats = true },
        bottom = if (apiKey != null) ({
            Text("Asistan tıbbi tavsiye vermez. Acil durumda 112.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(bottom = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (question.isEmpty()) Text("Bir şey sorun…", fontSize = 15.sp, color = c.textMuted)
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
                    "Asistan, Google Gemini'nin ücretsiz katmanını kullanır.\n\n" +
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
                NoteBox("Asistan bir sağlık uzmanı değildir. Yanıtları tanı, ilaç veya acil durum kararı için kullanmayın.", warning = true)
            }
        } else {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (messages.isEmpty()) {
                    var topic by remember { mutableStateOf("Uyku") }
                    Text("Merhaba,", fontSize = 15.sp, color = c.textMuted, modifier = Modifier.padding(top = 12.dp))
                    Text("${baby.name} hakkında bugün neyi merak ediyorsunuz?", fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TOPIC_PROMPTS.keys.forEach { k ->
                            val sel = k == topic
                            Text(k, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (sel) c.actionContent else c.textStrong,
                                modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (sel) c.action else c.surface)
                                    .border(1.dp, if (sel) c.action else c.border, RoundedCornerShape(20.dp)).clickable { topic = k }
                                    .padding(horizontal = 14.dp, vertical = 9.dp))
                        }
                    }
                    (TOPIC_PROMPTS[topic] ?: PRESETS).forEach { p ->
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, c.border, RoundedCornerShape(10.dp))
                                .clickable { ask(p) }.padding(horizontal = 14.dp, vertical = 12.dp),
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
                    } else {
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
                                        scope.launch { addDoctorQuestion(repo, asked, null, "Asistandan eklendi — ${m.text.take(180)}") }
                                    },
                                )
                            }
                        }
                    }
                }
                if (loading) CircularProgressIndicator(color = c.action, modifier = Modifier.size(24.dp))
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
