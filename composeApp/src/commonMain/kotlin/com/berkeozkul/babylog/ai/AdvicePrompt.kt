package com.berkeozkul.babylog.ai

import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.db.Growth
import kotlinx.datetime.LocalDate
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.daysUntil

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
    withPhoto: Boolean = false,
): String {
    val ageDays = runCatching { LocalDate.parse(baby.birthDate).daysUntil(today) }.getOrNull()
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
""".trimIndent() + if (withPhoto) "\n\n" + photoRules(ageDays) else ""
}

/** Fotoğraflı sorular için ek kurallar. */
private fun photoRules(ageDays: Int?): String {
    val age = when {
        ageDays == null -> "yaşı bilinmiyor"
        ageDays < 90 -> "$ageDays günlük — 3 aydan küçük"
        else -> "${ageDays / 30} aylık"
    }
    return """
Ebeveyn bu soruyla birlikte bir FOTOĞRAF gönderdi. Bebeğin yaşı: $age.
Fotoğraflı sorularda şu düzene kesinlikle uy:
1. ACİL İŞARET: Fotoğrafta veya soruda morarma (dudak/yüz/tırnaklarda mavi-mor renk), nefes zorluğu (göğüs içe çekilmesi, hırıltı, hızlı nefes) ya da ${if (ageDays != null && ageDays < 90) "38 °C veya üzeri ateş (bu bebek 3 aydan küçük)" else "3 aydan küçük bebekte 38 °C veya üzeri ateş"} işareti varsa yanıtın İLK satırı tam olarak şu olsun: "⚠️ Hemen 112’yi arayın veya en yakın acile / doktora başvurun." Sonra kısaca nedenini yaz.
2. "Gördüğüm:" başlığıyla fotoğrafta gördüğünü tarafsızca tarif et (renk, büyüklük, yer, doku). Fotoğraf net değilse bunu söyle.
3. "Olabilecekler:" başlığıyla bu yaşta sık görülen olası nedenleri yalnızca "… olabilir" diliyle say. TANI KOYMA; "bu kesinlikle …", "bu … hastalığıdır" gibi ifadeler kullanma. İlaç, krem adı veya doz önerme.
4. Her yanıtı "Doktora danışın, eğer…" başlığıyla bitir ve altında bu yaşa uygun 3–5 maddelik somut bir liste ver (ör. ateş eşiği, yayılma, beslenmeyi reddetme, ıslak bez azalması, halsizlik).
5. Fotoğraftaki kişiyi tanımlamaya çalışma; bebeğin dışındaki ayrıntılara (yüz, ortam, belge) değinme.
""".trimIndent()
}
