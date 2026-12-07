package com.berkeozkul.babylog.report

import com.berkeozkul.babylog.db.Event

data class DoctorReport(
    val title: String,
    val subtitle: String,
    val lines: List<String>,
    val csv: String,
    val printableHtml: String,
)

fun csvCell(value: String): String =
    if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' })
        "\"${value.replace("\"", "\"\"")}\"" else value

fun buildDoctorReportText(
    babyName: String,
    from: String,
    to: String,
    events: List<Event>,
): DoctorReport {
    val labels = mapOf(
        "TEMP" to "Ates", "MED" to "Ilac", "SYMPTOM" to "Belirti",
        "SLEEP" to "Uyku", "WAKE" to "Uyanma", "NURSE" to "Emzirme",
        "FEED" to "Mama", "FOOD" to "Ek gida", "DIAPER" to "Bez",
    )
    val ordered = events.sortedByDescending { it.at }
    val lines = ordered.map { event ->
        val date = event.at.substringBefore('T')
        val time = event.at.substringAfter('T', "").take(5)
        "$date $time  ${labels[event.type] ?: event.type}${event.detail?.let { " - $it" } ?: ""}"
    }
    val csv = buildString {
        appendLine("Bebek,${csvCell(babyName)}")
        appendLine("Tarih araligi,${csvCell("$from - $to")}")
        appendLine()
        appendLine("Tarih,Saat,Tur,Detay")
        ordered.forEach { event ->
            appendLine(listOf(
                event.at.substringBefore('T'),
                event.at.substringAfter('T', "").take(5),
                labels[event.type] ?: event.type,
                event.detail.orEmpty(),
            ).joinToString(",") { csvCell(it) })
        }
    }
    val safeLines = lines.ifEmpty { listOf("Bu tarih araliginda kayit bulunamadi.") }
    return DoctorReport(
        title = "$babyName - Saglik Raporu",
        subtitle = "$from - $to | ${ordered.size} kayit",
        lines = safeLines,
        csv = csv,
        printableHtml = """<!doctype html><html lang="tr"><head><meta charset="utf-8"><title>${html(babyName)} - Sağlık Raporu</title><style>@page{margin:20mm}body{font-family:-apple-system,Arial,sans-serif;color:#292631;line-height:1.45}h1{color:#5a4d91;margin-bottom:4px}.meta{color:#686371;margin-bottom:24px}.row{padding:9px 0;border-bottom:1px solid #e8e3ee;font-size:13px}.note{margin-top:24px;padding:12px;background:#f3f0f8;border-radius:8px;font-size:11px}</style></head><body><h1>${html(babyName)} - Sağlık Raporu</h1><div class="meta">${html(from)} - ${html(to)} · ${ordered.size} kayıt</div>${safeLines.joinToString("") { "<div class=\"row\">${html(it)}</div>" }}<div class="note">Bu rapor ebeveyn kayıtlarından oluşturulmuştur ve tıbbi tanı yerine geçmez.</div></body></html>""",
    )
}

private fun html(value: String): String = value
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
