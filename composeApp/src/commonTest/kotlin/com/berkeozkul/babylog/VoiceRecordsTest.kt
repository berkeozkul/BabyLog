package com.berkeozkul.babylog

import com.berkeozkul.babylog.ui.parseVoiceRecords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VoiceRecordsTest {
    @Test fun nurseAndDiaper() {
        val p = parseVoiceRecords("Sol memeden 12 dakika, sonra sağdan 8 dakika emzirdim. Bez de değiştirdim, ıslak.")
        assertEquals(listOf("NURSE", "DIAPER"), p.records.map { it.type })
        assertEquals("Sol 12 dk · Sağ 8 dk", p.records[0].detail)
        assertEquals("Çiş", p.records[1].detail)
    }
    @Test fun wordNumbers() {
        val p = parseVoiceRecords("Sol memeden on iki dakika emzirdim")
        assertEquals("Sol 12 dk", p.records.single().detail)
    }
    @Test fun formula() {
        val p = parseVoiceRecords("120 ml formül, hepsini içti")
        assertEquals("120 ml · Tamamını içti", p.records.single().detail)
    }
    @Test fun ambiguous() { assertTrue(parseVoiceRecords("Mama verdim").ambiguous) }
    @Test fun ago() { assertEquals(20, parseVoiceRecords("20 dakika önce ıslak bez").records.single().minutesAgo) }
    @Test fun legacy() { assertEquals("voice_sleep", parseVoiceRecords("uyudu").records.single().action) }
}
