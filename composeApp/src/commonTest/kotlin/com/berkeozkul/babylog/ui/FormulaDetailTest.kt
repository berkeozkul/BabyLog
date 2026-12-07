package com.berkeozkul.babylog.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class FormulaDetailTest {
    @Test
    fun amountAndNoteAreBothSaved() {
        assertEquals("90 ml · Aptamil", formulaDetail(90, "  Aptamil  "))
    }

    @Test
    fun unknownAmountKeepsTheNote() {
        assertEquals("Miktar bilinmiyor · Gece kaydı", formulaDetail(null, "Gece kaydı"))
    }

    @Test
    fun blankNoteDoesNotAddASeparator() {
        assertEquals("60 ml", formulaDetail(60, "   "))
    }
}
