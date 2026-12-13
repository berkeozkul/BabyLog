package com.berkeozkul.babylog.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Bugün · hızlı başlatma satırı: uyanık, uyku sürüyor, emzirme sürüyor. */
@Composable
private fun QuickPreview(running: QuickKind?) = AppTheme(AppAccent.Green) {
    QuickStartRow(setOfNotNull(running), nurseSide = "Sağ", lastMl = 120, onTap = {}, onLong = {}, modifier = Modifier.padding(20.dp))
}

@Preview(name = "Bugün · uyanık", widthDp = 390, showBackground = true)
@Composable fun TodayQuickAwakePreview() = QuickPreview(null)

@Preview(name = "Bugün · uyku sürüyor", widthDp = 390, showBackground = true)
@Composable fun TodayQuickSleepingPreview() = QuickPreview(QuickKind.SLEEP)

@Preview(name = "Bugün · emzirme sürüyor", widthDp = 390, showBackground = true)
@Composable fun TodayQuickNursingPreview() = QuickPreview(QuickKind.NURSE)
