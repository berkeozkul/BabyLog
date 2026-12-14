package com.berkeozkul.babylog.ui

import com.berkeozkul.babylog.ai.GeminiClient
import com.berkeozkul.babylog.data.Repository
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * Konuşmadaki saat ifadesini "kaç dakika önce"ye çevirir:
 * "11:30'da", "saat 11.30", "on bir buçukta", "saat 3'te", "1'de".
 * Saat 12'den küçükse sabah/akşamdan hangisi en yakın geçmişse o seçilir.
 */
internal fun clockMinutesAgo(t: String, now: LocalDateTime): Int? {
    var h: Int? = null; var m = 0
    Regex("""(?<![\d,])(\d{1,2})[:.](\d{2})(?!\d)""").find(t)?.let { h = it.groupValues[1].toInt(); m = it.groupValues[2].toInt() }
    if (h == null) Regex("""saat\s+(\S+(?:\s(?:bir|iki|üç|dört|beş|altı|yedi|sekiz|dokuz))?)(\s+buçuk)?""").find(t)?.let { r ->
        val w = r.groupValues[1].replace(Regex("(de|da|te|ta|deki|daki)$"), "")
        firstNumber(w)?.toInt()?.let { h = it; if (r.groupValues[2].isNotEmpty()) m = 30 }
    }
    if (h == null) Regex("""(?<![\d,])(\d{1,2})\s*(?:de|da|te|ta)\s""").find(t)?.let { h = it.groupValues[1].toInt() }
    if (h == null) Regex("""((?:on\s)?(?:bir|iki|üç|dört|beş|altı|yedi|sekiz|dokuz)|on)\s+buçukta""").find(t)?.let { r ->
        firstNumber(r.groupValues[1])?.toInt()?.let { h = it; m = 30 }
    }
    val hour = h ?: return null
    if (hour !in 0..23 || m !in 0..59) return null
    val nowMin = now.hour * 60 + now.minute
    val candidates = if (hour < 12) listOf(hour * 60 + m, (hour + 12) * 60 + m) else listOf(hour * 60 + m)
    // En yakın geçmiş an (dünden de olabilir)
    return candidates.map { ((nowMin - it) + 1440) % 1440 }.min().takeIf { it <= 16 * 60 }
}

private const val VOICE_PROMPT = """Sen bir bebek takip uygulamasının sesli kayıt yorumlayıcısısın. Ebeveynin Türkçe konuşmasını (konuşma tanıma hatalı yazmış olabilir, en olası anlamı çıkar) kayıtlara çevir.
YALNIZCA JSON dizi döndür, başka hiçbir metin yazma. Her öğe:
{"kind": "...", "time": "HH:mm" veya null, "pee": bool, "poop": bool, "ml": sayı veya null, "left_min": sayı veya null, "right_min": sayı veya null, "temp": sayı veya null, "text": "kısa ayrıntı" veya null}
kind değerleri:
SLEEP_START (uyudu/yattı/uyuttum), WAKE (uyandı/kalktı), NURSE_START_LEFT, NURSE_START_RIGHT (emzirmeye başladım), NURSE_END (emzirme bitti), NURSE_DONE (geçmiş emzirme, dakikalarıyla),
DIAPER (çiş ve/veya kaka; pee/poop doldur; "çiş + kaka", "çiş artı kaka", "ikisi de" ise ikisi true), FORMULA (mama/formül/biberon, ml), BREAST_MILK (biberonla anne sütü, ml),
FOOD (ek gıda), TEMP (ateş derecesi), MED (ilaç/vitamin, text'e adı), PUMP (süt sağma, ml), NOTE (diğer, text'e not).
time: söylenen saat ("11:30'da", "on bir buçukta", "yarım saat önce", "20 dakika önce") şu anki saate göre HH:mm olarak; saat söylenmediyse null. Gelecekteki saat değil, en yakın geçmiş saat.
Bir cümlede birden çok kayıt olabilir. Anlaşılmazsa [] döndür.
Şu an saat: """

/** Gemini anahtarı varsa konuşmayı yapay zekâyla, yoksa/başarısızsa kurallarla yorumlar. */
internal suspend fun smartVoiceParse(repo: Repository, raw: String): VoiceParse {
    val now = Repository.now()
    val rules = parseVoiceRecords(raw, now)
    val key = repo.getSetting("gemini_api_key")?.trim()?.takeIf { it.isNotEmpty() } ?: return rules
    val ai = withTimeoutOrNull(7_000) {
        runCatching {
            val hm = "${now.hour.toString().padStart(2, '0')}:${now.minute.toString().padStart(2, '0')}"
            val out = GeminiClient(key).generate("$VOICE_PROMPT$hm\nKonuşma: \"$raw\"")
            aiRecords(out, now)
        }.getOrNull()
    }
    // Belirsiz kural sonucu varsa ve yapay zekâ netleştirdiyse onu kullan; boş döndüyse kurallara düş.
    return if (!ai.isNullOrEmpty()) VoiceParse(ai, false) else rules
}

private fun aiRecords(text: String, now: LocalDateTime): List<VoiceRecord> {
    val s0 = text.indexOf('['); val e0 = text.lastIndexOf(']')
    val json = if (s0 >= 0 && e0 > s0) text.substring(s0, e0 + 1) else return emptyList()
    val arr = runCatching { Json.parseToJsonElement(json).jsonArray }.getOrNull() ?: return emptyList()
    val nowMin = now.hour * 60 + now.minute
    return arr.mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        fun s(k: String) = o[k]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
        fun i(k: String) = o[k]?.jsonPrimitive?.intOrNull
        fun b(k: String) = o[k]?.jsonPrimitive?.booleanOrNull == true
        val ago = s("time")?.let { tm ->
            val p = tm.split(":"); val hh = p.getOrNull(0)?.toIntOrNull(); val mm = p.getOrNull(1)?.toIntOrNull()
            if (hh == null || mm == null) 0 else (((nowMin - (hh * 60 + mm)) + 1440) % 1440).takeIf { it <= 16 * 60 } ?: 0
        } ?: 0
        val at = if (ago > 0) "Saat" else "Şimdi"
        when (s("kind")) {
            "SLEEP_START" -> if (ago > 0) VoiceRecord("SLEEP", null, "Uyudu", "Uyku başladı", ago) else VoiceRecord("", null, "Uyudu", at, 0, "voice_sleep")
            "WAKE" -> if (ago > 0) VoiceRecord("WAKE", null, "Uyandı", "Uyku bitti", ago) else VoiceRecord("", null, "Uyandı", at, 0, "voice_wake")
            "NURSE_START_LEFT" -> VoiceRecord("", null, "Sol emzirme başlat", "Şimdi", 0, "voice_nurse_left")
            "NURSE_START_RIGHT" -> VoiceRecord("", null, "Sağ emzirme başlat", "Şimdi", 0, "voice_nurse_right")
            "NURSE_END" -> VoiceRecord("", null, "Emzirmeyi bitir", "Şimdi", 0, "voice_nurse_end")
            "NURSE_DONE" -> {
                val d = listOfNotNull(i("left_min")?.let { "Sol $it dk" }, i("right_min")?.let { "Sağ $it dk" }).joinToString(" · ").ifEmpty { s("text") ?: "Emzirme" }
                VoiceRecord("NURSE", d, "Emzirme", d, ago)
            }
            "DIAPER" -> {
                val pee = b("pee"); val poop = b("poop")
                val (d, sub) = when { pee && poop -> "Çiş + kaka" to "Islak + kirli"; poop -> "Kaka" to "Kirli"; pee -> "Çiş" to "Islak"; else -> "Kuru" to "Kuru" }
                VoiceRecord("DIAPER", d, "Bez", sub, ago)
            }
            "FORMULA" -> { val d = formulaDetail(i("ml")?.takeIf { it in 5..400 }, ""); VoiceRecord("FEED", d, "Formül", d, ago) }
            "BREAST_MILK" -> { val ml = i("ml"); VoiceRecord("FEED", formulaDetail(ml, "Anne sütü"), "Anne sütü", ml?.let { "$it ml" } ?: "Anne sütü", ago) }
            "FOOD" -> VoiceRecord("FOOD", s("text"), "Ek gıda", s("text") ?: "", ago)
            "TEMP" -> o["temp"]?.jsonPrimitive?.doubleOrNull?.takeIf { it in 34.0..43.0 }?.let { d ->
                val txt = ((d * 10).toInt() / 10.0).toString().replace('.', ',') + " °C"
                VoiceRecord("TEMP", txt, "Ateş", txt, ago)
            }
            "MED" -> VoiceRecord("MED", s("text"), "İlaç", s("text") ?: "", ago)
            "PUMP" -> { val d = i("ml")?.let { "$it ml" } ?: s("text"); VoiceRecord("PUMP", d, "Süt sağma", d ?: "", ago) }
            "NOTE" -> s("text")?.let { VoiceRecord("NOTE", it, "Not", it, ago) }
            else -> null
        }
    }
}
