package com.berkeozkul.babylog.ai

import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.db.Growth
import kotlinx.datetime.LocalDate
import kotlinx.datetime.monthsUntil

private fun typeName(type: String): String = when (type) {
    "WAKE" -> "uyanma"
    "SLEEP" -> "uyku"
    "NURSE" -> "emzirme"
    "FEED" -> "mama"
    "DIAPER" -> "bez"
    "FOOD" -> "ek gıda"
    "TEMP" -> "ateş ölçümü"
    "MED" -> "ilaç"
    "SYMPTOM" -> "belirti"
    "PUMP" -> "süt sağma"
    "MOOD" -> "anne ruh hali"
    "WATER" -> "anne su (bardak)"
    "MOMSLEEP" -> "anne uykusu"
    "PERIOD" -> "anne döngüsü"
    "SIZE" -> "beden"
    "EPDS" -> "anne ruh hali testi skoru (0-30)"
    else -> type.lowercase()
}

/** Son 7 günün kayıtlarını gün gün kompakt Türkçe özete çevirir. */
fun summarizeEvents(events: List<Event>): String {
    if (events.isEmpty()) return "Kayıt yok."
    return events
        .groupBy { it.at.take(10) }
        .entries
        .sortedBy { it.key }
        .joinToString("\n") { (day, dayEvents) ->
            val counts = dayEvents.groupBy { it.type }
                .entries.joinToString(", ") { (t, list) -> "${typeName(t)} ${list.size}" }
            val details = dayEvents.mapNotNull { e ->
                e.detail?.let { "${typeName(e.type)} ${e.at.substring(11, 16)}: $it" }
            }
            buildString {
                append("$day: $counts")
                if (details.isNotEmpty()) append(" (${details.joinToString("; ")})")
            }
        }
}

fun buildAdvicePrompt(
    baby: Baby,
    today: LocalDate,
    events: List<Event>,
    latestGrowth: Growth?,
    question: String?,
    history: List<Pair<Boolean, String>> = emptyList(),
): String {
    val historyText = if (history.isEmpty()) "" else
        "\nBu sohbette şimdiye kadar konuşulanlar (eskiden yeniye):\n" + history.takeLast(10).joinToString("\n") { (user, t) ->
            (if (user) "Ebeveyn: " else "Sen: ") + t.replace("\n", " ").take(600)
        } + "\n"
    val ageMonths = runCatching { LocalDate.parse(baby.birthDate).monthsUntil(today) }.getOrNull()
    val growthText = latestGrowth?.let { g ->
        buildList {
            g.heightCm?.let { add("boy $it cm") }
            g.weightKg?.let { add("kilo $it kg") }
        }.joinToString(", ") + " (${g.date} tarihli ölçüm)"
    } ?: "Ölçüm kaydı yok."

    return """
Sen bebek bakımı konusunda ebeveynlere destek olan samimi bir asistansın. Doktor değilsin: teşhis koyma, ilaç önerme; endişe verici bir durum görürsen mutlaka çocuk doktoruna yönlendir.
Nefes almada güçlük, morarma, nöbet, uyandırılamama veya hızla kötüleşme anlatılıyorsa genel öneri verme; Türkiye'de 112'yi aramasını veya acile başvurmasını açıkça söyle.

Bebek: ${baby.name}${if (ageMonths != null) ", $ageMonths aylık" else ""} (doğum: ${baby.birthDate})
Son ölçüm: $growthText

Son 7 günün kayıtları (uygulamadan):
${summarizeEvents(events)}

$historyText
Ebeveynin sorusu: ${question?.ifBlank { null } ?: "Genel bir değerlendirme yap: uyku, beslenme ve bez düzeninde dikkat çeken bir şey var mı? Yaşına göre neler önerirsin?"}

Kurallar:
- Türkçe yanıtla, sıcak ama net ol.
- Selamlama yapma: "Merhaba", "Hoş geldin", "Minik …" gibi açılışlar ve bebeğe hitap etme yok; doğrudan soruya yanıt ver.
- Sohbet geçmişi varsa onu sürdür; daha önce söylediklerini tekrarlama.
- En fazla 250 kelime, kısa madde işaretleri kullan.
- Verilerdeki somut örüntülere atıf yap (ör. "son 3 gün mama sayısı düşmüş").
- Yaşa uygun genel bilgi ver; kesin tıbbi iddia kurma.
- İlaç adı, doz, doz aralığı veya tedavi planı önerme.
- Kayıtlardan kesin olarak "normal", "güvenli" ya da "yeterli" sonucu çıkarma.
""".trimIndent()
}
