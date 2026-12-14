package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.ui.motion.AliveMods

enum class EmptySection { SLEEP, FEED, GROWTH, TEETH, HEALTH, MEMORIES }

/**
 * Boş durum çizimi: Nini + bölümün tek nesnesi (hilal, şişe, cetvel, diş, kalp, çerçeve).
 * Vektör (Canvas path), renkler temadan; 4 sn'lik nefes (1 ↔ 1.04), hareketi azaltta durur.
 */
@Composable
fun EmptyIllustration(section: EmptySection, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val c = LocalBebekColors.current
    val fill = cs.primaryContainer; val ink = cs.primary; val paper = c.surface
    Box(modifier.size(160.dp, 120.dp).then(with(AliveMods) { Modifier.breathing() }), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(150.dp, 110.dp)) {
            val s = size.width / 150f
            fun o(x: Float, y: Float) = Offset(x * s, y * s)
            drawCircle(fill.copy(alpha = 0.6f), 50 * s, o(84f, 56f))
            val st = Stroke(3.2f * s, cap = StrokeCap.Round)
            when (section) {
                EmptySection.SLEEP -> {
                    val moon = Path().apply {
                        moveTo(98 * s, 22 * s)
                        cubicTo(70 * s, 22 * s, 58 * s, 50 * s, 70 * s, 72 * s)
                        cubicTo(80 * s, 90 * s, 106 * s, 94 * s, 122 * s, 80 * s)
                        cubicTo(100 * s, 82 * s, 84 * s, 64 * s, 86 * s, 46 * s)
                        cubicTo(87 * s, 36 * s, 92 * s, 28 * s, 98 * s, 22 * s)
                        close()
                    }
                    drawPath(moon, ink)
                    drawCircle(ink, 2.4f * s, o(118f, 34f)); drawCircle(ink, 1.6f * s, o(128f, 50f))
                }
                EmptySection.FEED -> {
                    drawRoundRect(paper, o(70f, 36f), Size(30 * s, 56 * s), CornerRadius(9 * s))
                    drawRoundRect(ink, o(70f, 36f), Size(30 * s, 56 * s), CornerRadius(9 * s), style = st)
                    drawRoundRect(ink.copy(alpha = 0.35f), o(72f, 62f), Size(26 * s, 28 * s), CornerRadius(7 * s))
                    drawRoundRect(ink, o(76f, 28f), Size(18 * s, 9 * s), CornerRadius(3 * s))
                    drawRoundRect(ink, o(81f, 16f), Size(8 * s, 13 * s), CornerRadius(4 * s))
                    listOf(48f, 56f).forEach { y -> drawLine(ink, o(70f, y), o(78f, y), 2.4f * s, StrokeCap.Round) }
                }
                EmptySection.GROWTH -> {
                    drawRoundRect(paper, o(56f, 44f), Size(70 * s, 22 * s), CornerRadius(4 * s))
                    drawRoundRect(ink, o(56f, 44f), Size(70 * s, 22 * s), CornerRadius(4 * s), style = st)
                    for (i in 0..6) { val x = 63f + i * 10f; drawLine(ink, o(x, 44f), o(x, if (i % 2 == 0) 56f else 51f), 2.2f * s, StrokeCap.Round) }
                }
                EmptySection.TEETH -> {
                    val tooth = Path().apply {
                        moveTo(70 * s, 34 * s)
                        cubicTo(78 * s, 26 * s, 90 * s, 34 * s, 92 * s, 34 * s)
                        cubicTo(94 * s, 34 * s, 106 * s, 26 * s, 114 * s, 34 * s)
                        cubicTo(122 * s, 44 * s, 114 * s, 60 * s, 110 * s, 82 * s)
                        cubicTo(108 * s, 90 * s, 100 * s, 90 * s, 99 * s, 80 * s)
                        cubicTo(97 * s, 70 * s, 87 * s, 70 * s, 85 * s, 80 * s)
                        cubicTo(84 * s, 90 * s, 76 * s, 90 * s, 74 * s, 82 * s)
                        cubicTo(70 * s, 60 * s, 62 * s, 44 * s, 70 * s, 34 * s)
                        close()
                    }
                    drawPath(tooth, paper); drawPath(tooth, ink, style = st)
                }
                EmptySection.HEALTH -> {
                    val heart = Path().apply {
                        moveTo(92 * s, 84 * s)
                        cubicTo(60 * s, 62 * s, 62 * s, 34 * s, 80 * s, 32 * s)
                        cubicTo(86 * s, 31 * s, 90 * s, 35 * s, 92 * s, 40 * s)
                        cubicTo(94 * s, 35 * s, 98 * s, 31 * s, 104 * s, 32 * s)
                        cubicTo(122 * s, 34 * s, 124 * s, 62 * s, 92 * s, 84 * s)
                        close()
                    }
                    drawPath(heart, ink)
                    drawLine(paper, o(84f, 54f), o(100f, 54f), 3.4f * s, StrokeCap.Round)
                    drawLine(paper, o(92f, 46f), o(92f, 62f), 3.4f * s, StrokeCap.Round)
                }
                EmptySection.MEMORIES -> {
                    drawRoundRect(paper, o(64f, 28f), Size(56 * s, 52 * s), CornerRadius(5 * s))
                    drawRoundRect(ink, o(64f, 28f), Size(56 * s, 52 * s), CornerRadius(5 * s), style = st)
                    val hill = Path().apply { moveTo(70 * s, 72 * s); lineTo(84 * s, 56 * s); lineTo(94 * s, 66 * s); lineTo(102 * s, 58 * s); lineTo(114 * s, 72 * s); close() }
                    drawPath(hill, ink.copy(alpha = 0.45f))
                    drawCircle(ink.copy(alpha = 0.45f), 4.5f * s, o(104f, 40f))
                }
            }
        }
        NiniMascot(NiniState.PEEK, 44.dp, Modifier.align(Alignment.BottomStart).offset(x = 6.dp, y = (-2).dp), fallback = { NiniOwl(44.dp, animate = false, modifier = Modifier.align(Alignment.BottomStart).offset(x = 6.dp, y = (-2).dp)) })
    }
}

/** Boş durum düzeni: çizim, başlık, tek cümle açıklama, tek düğme. */
@Composable
fun EmptyLayout(section: EmptySection, title: String, body: String, button: String?, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    val c = LocalBebekColors.current
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        EmptyIllustration(section)
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
        Text(body, fontSize = 15.sp, lineHeight = 22.sp, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        if (button != null) PrimaryAction(button, top = 16.dp, onClick = onClick)
    }
}
