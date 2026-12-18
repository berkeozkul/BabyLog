package com.berkeozkul.babylog.report

import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.DoctorItem
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.db.Growth
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReportPdfTest {
    private fun sample(span: Int): ReportInput {
        val today = LocalDate(2026, 12, 16)
        val from = today.minus(span - 1, DateTimeUnit.DAY)
        val ev = mutableListOf<Event>(); var id = 1L
        fun add(type: String, d: LocalDate, hm: String, detail: String?, who: String = "Anne") { ev += Event(id++, 1, type, "${d}T$hm", detail, who) }
        for (i in -span until span) {
            val d = from.plus(i, DateTimeUnit.DAY)
            if (d >= today) continue
            add("SLEEP", d, "00:10", "${3 + i % 2} sa ${10 + i} dk")
            add("SLEEP", d, "09:30", "1 sa 20 dk", "Baba")
            add("SLEEP", d, "13:00", "2 sa")
            add("SLEEP", d, "20:30", "3 sa 40 dk")
            listOf("02:30", "06:00", "09:00", "12:10", "15:20", "18:30", "22:00").forEachIndexed { k, t ->
                if (k % 3 == 2) add("FEED", d, t, "${60 + i * 5} ml") else add("NURSE", d, t, "${if (k % 2 == 0) "Sol" else "Sağ"} · 18 dk · Sol 10 · Sağ 8 dakika")
            }
            repeat(6) { add("DIAPER", d, "1${it}:00", if (it % 3 == 0) "Karışık" else "Islak") }
            if (i == 3) { add("TEMP", d, "22:40", "38,4 °C"); add("SYMPTOM", d, "22:45", "Huzursuz, ateş. Parasetamol verildi.") }
            if (i % 2 == 0) add("TEMP", d, "10:00", "36,8 °C")
            if (i == 3) add("MED", d, "22:50", "Parasetamol şurup · 2,5 ml")
        }
        return ReportInput(
            Baby(1, "Bertuğ Yılmaz", "2026-11-09", "M"), from, today,
            ev.filter { it.at >= "${from}T00:00" }, listOf(
                Growth(1, 1, "2026-11-09", 50.0, 3.40, 34.5, null), Growth(2, 1, "2026-11-12", null, 3.12, null, null),
                Growth(3, 1, "2026-11-16", null, 3.30, null, null), Growth(4, 1, "2026-11-30", 52.5, 3.95, 36.0, null),
                Growth(5, 1, "2026-12-14", 54.0, 4.62, 37.5, null),
            ), mapOf("hepb_0" to "2026-11-09"),
            listOf(DoctorItem(1, 1, "QUESTION", "Gece 02:00 uyanmaları normal mi, beslenme saatini değiştirmeli miyiz?", "2026-12-15", 0, null),
                DoctorItem(2, 1, "QUESTION", "D vitamini dozunu artırmamız gerekiyor mu?", "2026-12-15", 0, null)),
            today, prevEvents = ev.filter { it.at < "${from}T00:00" },
            careDone = mapOf("dvit" to (0 until span).map { from.plus(it, DateTimeUnit.DAY).toString() }.toSet()), careNames = mapOf("dvit" to "D vitamini · 400 IU"),
        )
    }

    @Test fun fivePagesWithPageNumbers() {
        listOf(7, 14, 30).forEach { span ->
            val doc = buildReportPdf(sample(span))
            assertEquals(5, doc.pages.size)
            doc.pages.forEachIndexed { i, ops -> assertTrue(ops.any { it is PdfOp.Text && it.text == "Sayfa ${i + 1} / 5" }) }
            // Görsel kontrol için: ops.forEach { println("OP|$span|$i|" + enc(it)) }
            assertTrue(doc.pages.all { ops -> ops.isNotEmpty() && ops.map(::enc).isNotEmpty() })
        }
    }

    @Test fun turkishDecimal() { assertEquals("38,4", trNum(38.4)); assertEquals("4,62", trNum(4.62, 2)); assertEquals("3", trNum(3.0)) }

    private fun enc(o: PdfOp): String = when (o) {
        is PdfOp.Text -> "T|${o.x}|${o.y}|${o.size}|${o.weight}|${o.color}|${if (o.center) "c" else if (o.alignRight) "r" else "l"}|${o.text}"
        is PdfOp.Line -> "L|${o.x1}|${o.y1}|${o.x2}|${o.y2}|${o.width}|${o.color}|${o.dashed}"
        is PdfOp.Poly -> "P|${o.width}|${o.color}|" + o.points.joinToString(";") { "${it.first},${it.second}" }
        is PdfOp.Fill -> "F|${o.color}|" + o.points.joinToString(";") { "${it.first},${it.second}" }
        is PdfOp.Dot -> "D|${o.x}|${o.y}|${o.r}|${o.color}"
        is PdfOp.Arc -> "A|${o.cx}|${o.cy}|${o.r}|${o.startDeg}|${o.sweepDeg}|${o.width}|${o.color}"
        is PdfOp.Image -> "I|${o.x}|${o.y}|${o.w}|${o.h}"
        is PdfOp.Rect -> "R|${o.x}|${o.y}|${o.w}|${o.h}|${o.color}|${o.fill}|${o.stroke}|${o.r}|${o.dashed}"
    }
}
