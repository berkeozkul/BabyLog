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

// ---------------------------------------------------------------------------
// Sesle kayıt · tam ekran: başlangıç, dinliyor, kontrol, belirsiz, izin yok
// ---------------------------------------------------------------------------

/** Konuşmadan anlaşılan tek kayıt. [action] doluysa eski tek-eylem akışıyla işlenir. */
internal data class VoiceRecord(
    val type: String,
    val detail: String?,
    val title: String,
    val sub: String,
    val minutesAgo: Int = 0,
    val action: String? = null,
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
internal fun parseVoiceRecords(raw: String): VoiceParse {
    val t = " " + trLower(raw).replace(Regex("""[!?.;:"“”']"""), " ").replace(Regex("""\s+"""), " ").trim() + " "
    fun has(vararg w: String) = w.any { t.contains(it) }
    val ago = minutesAgo(t)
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
        has("mama") -> ambiguous = true
    }
    val pee = has("çiş", "ıslak", "işedi", "işemiş")
    val poop = has("kaka", "kirli", "dışkı")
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
            out += VoiceRecord("", null, title, sub, 0, a)
        }
    }
    return VoiceParse(out, ambiguous)
}

internal enum class VoiceStage { IDLE, LISTENING, RESULT, NO_PERMISSION }

@Composable
internal fun VoiceCaptureScreen(
    stage: VoiceStage,
    partial: String,
    said: String,
    parse: VoiceParse?,
    now: LocalDateTime,
    onClose: () -> Unit,
    onMic: () -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Int) -> Unit,
    onChoose: (String) -> Unit,
    onManual: () -> Unit,
) {
    val c = LocalBebekColors.current
    val cs = MaterialTheme.colorScheme
    val resultReady = stage == VoiceStage.RESULT && parse != null && parse.records.isNotEmpty()
    Column(Modifier.fillMaxSize().background(c.background).clickable(enabled = false) {}.statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                BebekIcon(BebekIcons.Close, "Kapat", size = 22.dp, tint = c.textStrong)
            }
            Text(if (resultReady) "Kontrol edin" else "Sesle kayıt", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(48.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            when {
                stage == VoiceStage.NO_PERMISSION -> {
                    Column(Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(LineIcons.Mic, null, tint = cs.primary, modifier = Modifier.size(40.dp))
                        Text("Mikrofon izni gerekli", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.padding(top = 14.dp))
                        Text(
                            "Ses yalnızca kayıt anında dinlenir, telefonunuzda yazıya çevrilir ve saklanmaz. İzin verdiyseniz tekrar deneyin; ses anlaşılmamış da olabilir.",
                            fontSize = 15.sp, lineHeight = 22.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    Column(Modifier.padding(20.dp)) {
                        PrimaryAction("Tekrar dene", top = 0.dp, onClick = onRetry)
                        SecondaryAction("Elle kaydet", Modifier.padding(top = 8.dp).fillMaxWidth(), onClick = onManual)
                    }
                }
                stage == VoiceStage.LISTENING -> {
                    Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Box(Modifier.size(148.dp).clip(CircleShape).background(c.surfaceSubtle), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(120.dp).clip(CircleShape).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                                Box(Modifier.size(96.dp).clip(CircleShape).background(c.warning).clickable(onClick = onStop), contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(24.dp).clip(RoundedCornerShape(5.dp)).background(Color.White))
                                }
                            }
                        }
                        Text("Dinliyorum… bitince dokunun", fontSize = 15.sp, color = c.textMuted)
                    }
                    VoiceWave()
                    Text(
                        partial.ifBlank { "…" }, fontSize = 20.sp, lineHeight = 28.sp, color = c.textStrong, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp),
                    )
                }
                resultReady -> {
                    Text("“$said”", fontSize = 20.sp, lineHeight = 28.sp, color = c.textStrong, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp))
                    Column(
                        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
                            .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                            Icon(LineIcons.Check, null, tint = c.success, modifier = Modifier.size(14.dp))
                            Text("${parse!!.records.size} kayıt anlaşıldı", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.success)
                        }
                        parse.records.forEachIndexed { i, r ->
                            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.size(40.dp).clip(CircleShape).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                                    val type = r.type.ifEmpty { r.action.orEmpty().removePrefix("voice_").substringBefore('_').uppercase().let { if (it == "WAKE") "WAKE" else it } }
                                    Icon(eventStyle(type).icon, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(r.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                                    val at = now.let { n -> val m = (n.hour * 60 + n.minute - r.minutesAgo + 1440) % 1440; "${(m / 60).toString().padStart(2, '0')}:${(m % 60).toString().padStart(2, '0')}" }
                                    Text("${r.sub} · $at", fontSize = 14.sp, color = c.textMuted)
                                }
                                if (r.action == null) Text(
                                    "Düzenle", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
                                    modifier = Modifier.clip(RoundedCornerShape(18.dp)).border(1.dp, c.border, RoundedCornerShape(18.dp)).clickable { onEdit(i) }.padding(horizontal = 12.dp, vertical = 9.dp),
                                )
                            }
                        }
                    }
                }
                else -> {
                    if (stage == VoiceStage.RESULT && said.isNotBlank()) {
                        Text("“$said”", fontSize = 20.sp, lineHeight = 28.sp, color = c.textStrong, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp))
                        Column(
                            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
                                .border(1.5.dp, c.warning, RoundedCornerShape(14.dp)).padding(16.dp),
                        ) {
                            Text("Tam anlayamadım", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                            val amb = parse?.ambiguous == true
                            Text(
                                buildAnnotatedString {
                                    append("“"); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(said) }; append("” — ")
                                    append(if (amb) "formül mü, ek gıda mı? Miktarı da söylerseniz daha doğru kaydederim." else "ne kaydedeyim? Aşağıdan seçin ya da tekrar söyleyin.")
                                },
                                fontSize = 14.sp, lineHeight = 20.sp, color = c.textStrong, modifier = Modifier.padding(top = 6.dp),
                            )
                            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (if (amb) listOf("Formül", "Ek gıda", "Anne sütü") else listOf("Emzirme", "Bez", "Uyku")).forEach { o ->
                                    Text(
                                        o, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong,
                                        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(20.dp))
                                            .clickable { onChoose(o) }.padding(horizontal = 14.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Box(Modifier.size(96.dp).clip(CircleShape).background(cs.primary).clickable(onClick = onMic), contentAlignment = Alignment.Center) {
                            Icon(LineIcons.Mic, "Konuş", tint = cs.onPrimary, modifier = Modifier.size(36.dp))
                        }
                        Text("Dokunun ve konuşun", fontSize = 15.sp, color = c.textMuted)
                    }
                    if (stage == VoiceStage.IDLE) Column(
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
            }
        }
        if (resultReady) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryAction("Tekrar", onClick = onRetry)
                PrimaryAction(if (parse!!.records.size == 1) "Kaydı ekle" else "${parse.records.size} kaydı ekle", modifier = Modifier.weight(1f), top = 0.dp, onClick = onAdd)
            }
        }
    }
}

@Composable
private fun VoiceWave() {
    val cs = MaterialTheme.colorScheme
    val tr = rememberInfiniteTransition()
    val phase by tr.animateFloat(0f, 6.283f, infiniteRepeatable(tween(1200), RepeatMode.Restart))
    val base = listOf(6, 10, 18, 26, 14, 30, 22, 12, 28, 20, 8, 16, 24, 10, 6)
    Row(Modifier.fillMaxWidth().padding(top = 20.dp).height(36.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        base.forEachIndexed { i, h ->
            val k = 0.6f + 0.4f * kotlin.math.sin(phase + i * 0.7f)
            Box(Modifier.width(4.dp).height((h * k).coerceAtLeast(4f).dp).clip(RoundedCornerShape(2.dp)).background(cs.primary))
        }
    }
}
