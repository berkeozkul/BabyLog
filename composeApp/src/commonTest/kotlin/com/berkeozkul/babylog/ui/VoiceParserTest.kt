package com.berkeozkul.babylog.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class VoiceParserTest {
    @Test fun phrases() {
        assertEquals("diaper", parseVoiceCommand("Bebeğin bezini kaydet"))
        assertEquals("voice_poop", parseVoiceCommand("kaka yaptı"))
        assertEquals("voice_pee", parseVoiceCommand("Çiş yaptı"))
        assertEquals("voice_diaper_both", parseVoiceCommand("hem çiş hem kaka"))
        assertEquals("voice_feed_120", parseVoiceCommand("120 ml mama verdim"))
        assertEquals("voice_feed_120", parseVoiceCommand("yüz yirmi ml mama"))
        assertEquals("voice_nurse_right", parseVoiceCommand("sağ memeden emziriyorum"))
        assertEquals("voice_nurse_end", parseVoiceCommand("emzirme bitti"))
        assertEquals("voice_sleep", parseVoiceCommand("bebek uyudu"))
        assertEquals("voice_wake", parseVoiceCommand("Uyandı"))
        assertEquals("voice_temp_38.2", parseVoiceCommand("ateş 38,2"))
        assertEquals("pump", parseVoiceCommand("süt sağdım"))
        assertEquals("med", parseVoiceCommand("ilaç verdim"))
        assertEquals(null, parseVoiceCommand("merhaba"))
    }
}
