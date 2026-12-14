package com.berkeozkul.babylog.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

// ---------------------------------------------------------------------------
// Sesle kayıt · panel: başlangıç, dinliyor, kontrol, belirsiz, izin yok
// ---------------------------------------------------------------------------

/** Konuşmadan anlaşılan tek kayıt. [action] doluysa eski tek-eylem akışıyla işlenir. */
internal data class VoiceRecord(
    val type: String,
    val detail: String?,
    val title: String,
    val sub: String,
    val minutesAgo: Int = 0,
    val action: String? = null,
    /** Doluysa kayıt belirsizdir; kullanıcı bunlardan birini seçmeden kaydedilmez. */
    val options: List<String> = emptyList(),
)

internal class VoiceParse(val records: List<VoiceRecord>, val ambiguous: Boolean)

private fun numberBefore(t: String, side: String): Int? {
    val m = Regex("""$side\w*\s+(?:memeden\s+|taraftan\s+|göğüsten\s+)?(.{1,24}?)\s*(dakika|dk)""").find(t) ?: return null
    return firstNumber(m.groupValues[1])?.toInt()?.takeIf { it in 1..90 }
}

private fun minutesAgo(t: String): Int {
    if (t.contains("yarım saat önce")) return 30
    Regex("""(\S+(?:\s\S+)?)\s+saat önce""").find(t)?.let { m -> firstNumber(m.groupValues[1])?.let { return (it * 60).toInt() } }
    Regex("""(\S+(?:\s\S+)?)\s+(dakika|dk) önce""").find(t)?.let { m -> firstNumber(m.groupValues[1])?.let { return it.toInt() } }
    return 0
}

/** Bir cümleden birden çok kayıt çıkarır (ör. emzirme + bez). */
internal fun parseVoiceRecords(raw: String, now: LocalDateTime = com.berkeozkul.babylog.data.Repository.now()): VoiceParse {
    val t = " " + trLower(raw).replace(Regex("""[!?;"“”']"""), " ").replace(Regex("""(?<!\d)[.:](?!\d)"""), " ").replace(Regex("""\s+"""), " ").trim() + " "
    fun has(vararg w: String) = w.any { t.contains(it) }
    val ago = minutesAgo(t).takeIf { it > 0 } ?: clockMinutesAgo(t, now) ?: 0
    val out = mutableListOf<VoiceRecord>()
    var ambiguous = false

    if (has("emzir", "meme")) {
        val l = numberBefore(t, "sol"); val r = numberBefore(t, "sağ")
        if (l != null || r != null) {
            val d = listOfNotNull(l?.let { "Sol $it dk" }, r?.let { "Sağ $it dk" }).joinToString(" · ")
            out += VoiceRecord("NURSE", d, "Emzirme", d, ago)
        }
    }
    val ml = Regex("""(\d+)\s*(ml|mililitre)""").find(t)?.groupValues?.get(1)?.toIntOrNull()
        ?: if (has(" ml ", "mililitre")) firstNumber(t)?.toInt() else null
    val all = has("hepsini", "tamamını", "bitirdi")
    when {
        has("formül", "biberon") || (has("mama") && ml != null) -> {
            val d = formulaDetail(ml?.takeIf { it in 5..400 }, if (all) "Tamamını içti" else "")
            out += VoiceRecord("FEED", d, "Formül", d, ago)
        }
        has("anne sütü") && ml != null -> out += VoiceRecord("FEED", formulaDetail(ml, "Anne sütü"), "Anne sütü", "$ml ml", ago)
        has("mama") -> { ambiguous = true; out += VoiceRecord("FEED", null, "Mama", raw.trim().take(40), ago, options = VOICE_OPTIONS) }
    }
    val pee = has("çiş", "ıslak", "işedi", "işemiş", "sidik", "pipi")
    val poop = has("kaka", "kirli", "dışkı", "büyük tuvalet", "ikisi de", "ikisini de").let { it || (pee && has(" ikisi")) }
    if (pee || poop) {
        val (d, s) = when { pee && poop -> "Çiş + kaka" to "Islak + kirli"; poop -> "Kaka" to "Kirli"; else -> "Çiş" to "Islak" }
        out += VoiceRecord("DIAPER", d, "Bez", s, ago)
    }
    if (out.isEmpty() && !ambiguous) {
        parseVoiceCommand(raw)?.let { a ->
            val title = when {
                a == "voice_sleep" -> "Uyudu"; a == "voice_wake" -> "Uyandı"
                a.startsWith("voice_nurse_left") -> "Sol emzirme başlat"; a.startsWith("voice_nurse_right") -> "Sağ emzirme başlat"
                a == "voice_nurse_end" -> "Emzirmeyi bitir"; a.startsWith("voice_temp_") -> "Ateş"
                else -> eventStyle(a.removePrefix("voice_").uppercase()).label
            }
            val sub = if (a.startsWith("voice_temp_")) "${a.removePrefix("voice_temp_").replace('.', ',')} °C" else "Şimdi"
            out += when {
                // Saat söylendiyse uyku o saatte başlar / biter.
                a == "voice_sleep" && ago > 0 -> VoiceRecord("SLEEP", null, "Uyudu", "Uyku başladı", ago)
                a == "voice_wake" && ago > 0 -> VoiceRecord("WAKE", null, "Uyandı", "Uyku bitti", ago)
                else -> VoiceRecord("", null, title, sub, 0, a)
            }
        }
    }
    return VoiceParse(out, ambiguous)
}

internal enum class VoiceStage { IDLE, LISTENING, RESULT, NO_PERMISSION }

internal val VOICE_OPTIONS = listOf("Formül", "Ek gıda", "Anne sütü")

/** Belirsiz kaydı seçilen seçenekle netleştirir. */
internal fun VoiceRecord.resolve(option: String): VoiceRecord = when (option) {
    "Formül" -> copy(type = "FEED", detail = formulaDetail(null, ""), title = "Formül", sub = "Miktar yok", options = emptyList())
    "Anne sütü" -> copy(type = "FEED", detail = formulaDetail(null, "Anne sütü"), title = "Anne sütü", sub = "Miktar yok", options = emptyList())
    else -> copy(type = "FOOD", detail = null, title = "Ek gıda", sub = "Ek gıda", options = emptyList())
}

private fun voiceIcon(r: VoiceRecord): androidx.compose.ui.graphics.vector.ImageVector = when {
    r.type == "NURSE" || r.action?.startsWith("voice_nurse") == true -> BtIcons.Emzirme
    r.type == "FEED" || r.options.isNotEmpty() -> BtIcons.Biberon
    r.type == "FOOD" -> BtIcons.EkGida
    r.type == "DIAPER" -> BtIcons.Bez
    r.action == "voice_sleep" -> BtIcons.Uyku
    r.action == "voice_wake" -> BtIcons.Uyandi
    r.action?.startsWith("voice_temp") == true -> BtIcons.Ates
    else -> LineIcons.Plus
}

/**
 * Sesle kayıt paneli (ModalBottomSheet). Dinlerken canlı metin, dalga ve anlaşılan kayıtlar;
 * bitince 2 sn geri sayımla otomatik kayıt. Belirsiz kayıtta otomatik kayıt yok, seçenek sunulur.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun VoiceSheet(
    stage: VoiceStage,
    partial: String,
    level: Float,
    said: String,
    records: List<VoiceRecord>,
    now: LocalDateTime,
    onDismiss: () -> Unit,
    onMic: () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    onRetry: () -> Unit,
    onSave: () -> Unit,
    onEdit: (Int) -> Unit,
    onChoose: (Int, String) -> Unit,
    onManual: () -> Unit,
) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    var paused by remember(said) { mutableStateOf(false) }
    var count by remember(said) { mutableStateOf(2) }
    val ambiguous = records.any { it.options.isNotEmpty() }
    val canSave = stage == VoiceStage.RESULT && records.isNotEmpty() && !ambiguous
    LaunchedEffect(said, canSave, paused, records) {
        if (canSave && !paused) {
            count = 2
            while (count > 0) { kotlinx.coroutines.delay(1000); count-- }
            onSave()
        }
    }
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.background,
        scrimColor = Color.Black.copy(alpha = com.berkeozkul.babylog.ui.motion.Motion.SCRIM_ALPHA),
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        dragHandle = { Box(Modifier.padding(top = 8.dp, bottom = 4.dp).width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.border)) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                    BebekIcon(BebekIcons.Close, "Kapat", size = 22.dp, tint = c.textStrong)
                }
                Text(if (stage == VoiceStage.RESULT && records.isNotEmpty()) "Kontrol edin" else "Sesle kayıt", fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    color = c.textStrong, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(48.dp))
            }
            when (stage) {
                VoiceStage.NO_PERMISSION -> {
                    Column(Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(BtIcons.Mikrofon, null, tint = cs.primary, modifier = Modifier.size(40.dp))
                        Text("Mikrofon izni gerekli", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 14.dp))
                        Text("Ses yalnızca kayıt anında dinlenir, telefonunuzda yazıya çevrilir ve saklanmaz.",
                            fontSize = 15.sp, lineHeight = 22.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                    }
                    Column(Modifier.padding(20.dp)) {
                        PrimaryAction("İzin ver", top = 0.dp, onClick = onRetry)
                        SecondaryAction("Elle kaydet", Modifier.padding(top = 8.dp).fillMaxWidth(), onClick = onManual)
                    }
                }
                VoiceStage.IDLE -> {
                    MicButton(false, "Dokunun ve konuşun", onMic)
                    Examples()
                    Spacer(Modifier.height(24.dp))
                }
                VoiceStage.LISTENING -> {
                    MicButton(true, "Dinliyorum… bitince dokunun", onDone)
                    VoiceWave(level)
                    Text(
                        androidx.compose.ui.text.buildAnnotatedString { append(partial.ifBlank { "…" }) },
                        fontSize = 20.sp, lineHeight = 28.sp, color = c.textStrong, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp),
                    )
                    val live = remember(partial) { if (partial.isBlank()) emptyList() else parseVoiceRecords(partial).records }
                    if (live.isNotEmpty()) FlowRow(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        live.forEach { r ->
                            Row(
                                Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(cs.primaryContainer).padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(voiceIcon(r), null, tint = cs.onPrimaryContainer, modifier = Modifier.size(16.dp))
                                Text(if (r.options.isNotEmpty()) "${r.title} ?" else "${r.title} · ${r.sub}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimaryContainer, maxLines = 1)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryAction("Vazgeç", Modifier.weight(1f), onClick = onCancel)
                        PrimaryAction("Bitti", modifier = Modifier.weight(1f), top = 0.dp, onClick = onDone)
                    }
                }
                VoiceStage.RESULT -> {
                    if (said.isNotBlank()) Text("“$said”", fontSize = 20.sp, lineHeight = 28.sp, color = c.textStrong, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp))
                    if (records.isEmpty()) {
                        Column(
                            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
                                .border(1.5.dp, c.warning, RoundedCornerShape(14.dp)).padding(16.dp),
                        ) {
                            Text("Tam anlayamadım", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            Text("Örn. “sol memeden 12 dakika”, “120 ml formül”, “ıslak bez” diyebilirsiniz.", fontSize = 14.sp, lineHeight = 20.sp, color = c.textStrong, modifier = Modifier.padding(top = 6.dp))
                        }
                        MicButton(false, "Dokunun ve konuşun", onMic)
                        SecondaryAction("Elle kaydet", Modifier.padding(20.dp).fillMaxWidth(), onClick = onManual)
                    } else {
                        val clear = records.count { it.options.isEmpty() }
                        Column(
                            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
                                .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            if (clear > 0) Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(LineIcons.Check, null, tint = c.success, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                                Text("$clear kayıt anlaşıldı", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.success)
                            }
                            records.forEachIndexed { i, r ->
                                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                                if (r.options.isNotEmpty()) {
                                    Column(
                                        Modifier.padding(vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                            .border(1.5.dp, c.warning, RoundedCornerShape(12.dp)).padding(12.dp)
                                            .semantics { contentDescription = "Belirsiz kayıt, seçim gerekli" },
                                    ) {
                                        Text("Tam anlayamadım", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                                        Text(
                                            buildAnnotatedString {
                                                append("“"); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(r.sub) }
                                                append("” — formül mü, ek gıda mı? Miktarı da söylerseniz daha doğru kaydederim.")
                                            },
                                            fontSize = 14.sp, lineHeight = 20.sp, color = c.textStrong, modifier = Modifier.padding(top = 6.dp),
                                        )
                                        FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            r.options.forEach { o ->
                                                Text(o, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
                                                    modifier = Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(c.surface)
                                                        .border(1.dp, c.border, RoundedCornerShape(20.dp)).clickable { onChoose(i, o) }
                                                        .wrapContentHeight(Alignment.CenterVertically).padding(horizontal = 14.dp))
                                            }
                                        }
                                    }
                                } else {
                                    val at = now.toInstantTr().minusMinutes(r.minutesAgo)
                                    Row(
                                        Modifier.fillMaxWidth().clickable { paused = true; onEdit(i) }.padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(Modifier.size(40.dp).clip(CircleShape).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                                            Icon(voiceIcon(r), null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(r.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                                            Text(if (r.action == null) "${r.sub} · $at" else r.sub, fontSize = 14.sp, color = c.textMuted)
                                        }
                                        Text("Düzenle", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
                                            modifier = Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).border(1.dp, c.border, RoundedCornerShape(18.dp))
                                                .wrapContentHeight(Alignment.CenterVertically).padding(horizontal = 12.dp))
                                    }
                                }
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(top = 16.dp).border(top = 1.dp, color = c.border).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SecondaryAction("Tekrar", onClick = onRetry)
                            val label = when {
                                ambiguous -> "Seçim yapın"
                                !paused -> "Kaydediliyor · $count"
                                else -> "${records.size} kaydı ekle"
                            }
                            PrimaryAction(label, enabled = !ambiguous, modifier = Modifier.weight(1f), top = 0.dp, onClick = onSave)
                        }
                    }
                }
            }
        }
    }
}

private fun LocalDateTime.toInstantTr() = this
private fun LocalDateTime.minusMinutes(m: Int): String {
    val tz = kotlinx.datetime.TimeZone.currentSystemDefault()
    val t = kotlinx.datetime.Instant.fromEpochMilliseconds(toInstant(tz).toEpochMilliseconds() - m * 60_000L).toLocalDateTime(tz)
    return "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
}

private fun Modifier.border(top: androidx.compose.ui.unit.Dp, color: Color) = drawBehind {
    drawLine(color, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), top.toPx())
}

@Composable
private fun MicButton(listening: Boolean, label: String, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(148.dp), contentAlignment = Alignment.Center) {
            if (listening) {
                Box(Modifier.size(148.dp).clip(CircleShape).background(c.surfaceSubtle))
                Box(Modifier.size(120.dp).clip(CircleShape).background(cs.primaryContainer))
            }
            Box(
                Modifier.size(96.dp).clip(CircleShape).background(if (listening) c.warning else cs.primary).clickable(onClickLabel = label, onClick = onClick)
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                if (listening) Box(Modifier.size(24.dp).clip(RoundedCornerShape(5.dp)).background(Color.White))
                else Icon(BtIcons.Mikrofon, null, tint = cs.onPrimary, modifier = Modifier.size(36.dp))
            }
        }
        Text(label, fontSize = 15.sp, color = c.textMuted)
    }
}

@Composable
private fun Examples() {
    val c = LocalBebekColors.current
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 32.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp),
    ) {
        Text("Şöyle söyleyebilirsiniz", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
        listOf("“Sol memeden 12 dakika emzirdim”", "“120 ml formül, hepsini içti”", "“Islak ve kirli bez”", "“Uyudu” · “Uyandı”").forEachIndexed { i, s ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Text(s, fontSize = 15.sp, color = c.textStrong, modifier = Modifier.padding(vertical = 10.dp))
        }
        Text("Saat söylemezseniz şu an kullanılır. “20 dakika önce” de diyebilirsiniz.", fontSize = 12.sp, color = c.textMuted, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Ses seviyesine göre oynayan 15 çubuklu dalga. */
@Composable
internal fun VoiceWave(level: Float) {
    val cs = MaterialTheme.colorScheme
    val base = listOf(6, 10, 18, 26, 14, 30, 22, 12, 28, 20, 8, 16, 24, 10, 6)
    val t = rememberInfiniteTransition(label = "wave")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "p")
    val lv by androidx.compose.animation.core.animateFloatAsState(level.coerceIn(0.15f, 1f), label = "lv")
    Row(Modifier.fillMaxWidth().height(36.dp).padding(top = 0.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        base.forEachIndexed { i, h ->
            val wob = if (i % 2 == 0) phase else 1f - phase
            val hh = (h * (0.5f + 0.5f * wob) * (0.4f + lv)).coerceIn(4f, 34f)
            Box(Modifier.width(4.dp).height(hh.dp).clip(RoundedCornerShape(2.dp)).background(cs.primary))
        }
    }
}
