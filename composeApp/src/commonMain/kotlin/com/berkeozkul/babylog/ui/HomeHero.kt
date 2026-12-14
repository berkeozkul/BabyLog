package com.berkeozkul.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.ui.motion.PulseDot
import com.berkeozkul.babylog.ui.motion.TabularNums
import com.berkeozkul.babylog.ui.motion.RollingText
import com.berkeozkul.babylog.ui.motion.Alive
import com.berkeozkul.babylog.ui.motion.Motion
import com.berkeozkul.babylog.ui.motion.LocalReduceMotion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember

/* Ana sayfa · yeniden tasarım: üstteki tek durum kartı (uyanık / uyuyor / emziriyor / sağma / ilk gün) ve üç özet kutusu. */

private val HeroShape = RoundedCornerShape(18.dp)

@Composable
private fun HeroLabel(text: String, dot: Boolean, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (dot) PulseDot(color, 8.dp)
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, color = color.copy(alpha = 0.9f))
    }
}

@Composable
private fun HeroButton(text: String, filled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, height: Int = 52, icon: ImageVector? = null, onDark: Boolean = true) {
    val cs = MaterialTheme.colorScheme
    val bg = when { filled && onDark -> Color.White; filled -> cs.primary; else -> Color.Transparent }
    val fg = when { filled && onDark -> cs.primary; filled -> cs.onPrimary; onDark -> Color.White; else -> cs.primary }
    Row(
        modifier.height(height.dp).clip(RoundedCornerShape(14.dp)).background(bg)
            .then(if (!filled) Modifier.border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(14.dp)) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, fontSize = if (filled) 17.sp else 15.sp, fontWeight = if (filled) FontWeight.Bold else FontWeight.SemiBold, color = fg)
    }
}

/** Uyuyor: koyu kart, canlı sayaç, Uyandı / Düzenle. */
@Composable
internal fun HeroSleeping(elapsed: String, since: String, usual: String?, onWake: () -> Unit, onEdit: () -> Unit, tea: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(HeroShape).background(cs.primary).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { HeroLabel("UYUYOR", dot = true, color = Color.White) }
            // Ay ikonu: aşağıdan 16dp kayarak belirir (600 ms).
            val reduce = LocalReduceMotion.current
            val seen = remember { MutableTransitionState(reduce) }.apply { targetState = true }
            val rise = with(androidx.compose.ui.platform.LocalDensity.current) { 16.dp.roundToPx() }
            AnimatedVisibility(seen, enter = slideInVertically(tween(Alive.STATUS_ICON_MS)) { rise } + fadeIn(tween(Alive.STATUS_ICON_MS))) {
                NiniMascot(if (tea) NiniState.TEA else NiniState.SLEEP, 54.dp, fallback = { Icon(LineIcons.Moon, null, tint = Color.White, modifier = Modifier.size(22.dp)) })
            }
        }
        RollingText(elapsed, Color.White, 48.sp, Modifier.padding(top = 4.dp))
        if (tea) Text("Siz de bir çay molası verebilirsiniz.", fontSize = 13.sp, color = Color.White.copy(alpha = 0.85f))
        Text(listOfNotNull("$since’ten beri", usual?.let { "genelde $it uyur" }).joinToString(" · "), fontSize = 14.sp, color = Color.White.copy(alpha = 0.85f))
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroButton("Uyandı", true, onWake, Modifier.weight(1f))
            HeroButton("Düzenle", false, onEdit)
        }
    }
}

/** Emziriyor: iki taraf kutusu (etkin taraf beyaz), Taraf değiştir / Bitir. Diğer tarafın süresi tutulmadığı için "—". */
@Composable
internal fun HeroNursing(startHm: String, side: String, elapsed: String, paused: Boolean, otherElapsed: String? = null, activeElapsed: String? = null, onSwitch: () -> Unit, onPause: () -> Unit, onEnd: () -> Unit, onEdit: (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    val reduce = LocalReduceMotion.current
    val bg by animateColorAsState(if (paused) cs.primary.copy(alpha = 0.78f) else cs.primary, tween(if (reduce) 0 else Alive.STATUS_COLOR_MS), label = "heroBg")
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(HeroShape).background(bg).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { HeroLabel(if (paused) "DURAKLATILDI · $startHm" else "EMZİRİYOR · $startHm", dot = !paused, color = Color.White) }
            if (onEdit != null) Text("Düzenle", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Başlangıç saatini düzenle", onClick = onEdit).padding(horizontal = 8.dp, vertical = 10.dp))
            Text(if (paused) "Devam et" else "Duraklat", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onPause).padding(horizontal = 8.dp, vertical = 10.dp))
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (!paused) NiniMascot(NiniState.NURSE, 44.dp, side = side)
        }
        // Taraf değişince beyaz çerçeve 350 ms'de diğer kutuya kayar; değişimde titreşim.
        val haptics = com.berkeozkul.babylog.ui.motion.rememberHaptics()
        var firstSide by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }
        androidx.compose.runtime.LaunchedEffect(side) { if (firstSide) firstSide = false else haptics.timer() }
        val slide by androidx.compose.animation.core.animateFloatAsState(if (side == "Sol") 0f else 1f,
            tween(if (reduce) 0 else com.berkeozkul.babylog.ui.motion.Alive2.SIDE_MS, easing = Motion.Emphasized), label = "side")
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.padding(top = 8.dp).fillMaxWidth()) {
            val boxW = (maxWidth - 8.dp) / 2
            Box(Modifier.matchParentSize().padding(end = 0.dp)) {
                Box(Modifier.width(boxW).fillMaxHeight().offset(x = (boxW + 8.dp) * slide).clip(RoundedCornerShape(12.dp)).background(Color.White))
            }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Sol", "Sağ").forEach { s ->
                val active = s == side
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (active) Color.Transparent else Color.White.copy(alpha = 0.15f)).padding(12.dp),
                ) {
                    Text(if (active) "$s · aktif" else s, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (active) cs.primary else Color.White)
                    RollingText(if (active) (activeElapsed ?: elapsed) else (otherElapsed ?: "—"),
                        (if (active) cs.primary else Color.White).copy(alpha = if (active && paused) 0.6f else 1f), 24.sp)
                }
            }
        }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroButton("Taraf değiştir", false, onSwitch, Modifier.weight(1f), height = 48)
            HeroButton("Bitir", true, onEnd, Modifier.weight(1f), height = 48)
        }
    }
}

/** Süt sağma: koyu kart, sayaç, hedef, Bitir ve ml gir. */
@Composable
internal fun HeroPump(elapsed: String, target: String, onEnd: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(HeroShape).background(cs.primary).padding(18.dp)) {
        HeroLabel("SÜT SAĞMA", dot = true, color = Color.White)
        RollingText(elapsed, Color.White, 48.sp, Modifier.padding(top = 4.dp))
        Text("Hedef $target", fontSize = 14.sp, color = Color.White.copy(alpha = 0.85f))
        HeroButton("Bitir ve ml gir", true, onEnd, Modifier.padding(top = 14.dp).fillMaxWidth())
    }
}

/**
 * Uyanık: açık kart, uyanıklık süresi, pencereye doğru dolan çubuk (kesik çizgili kutu = uyku penceresi),
 * "Uyandı HH:mm" / "Sıradaki uyku ~HH:mm", Uyku başlat.
 */
@Composable
internal fun HeroAwake(elapsed: String, windowLabel: String?, wakeHm: String, nextHm: String?, progress: Float, windowFrom: Float, onClick: () -> Unit = {}, onSleep: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ink = cs.onPrimaryContainer
    val track = LocalBebekColors.current.surface
    val fill = cs.primary
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(HeroShape).background(cs.primaryContainer).clickable(onClick = onClick).padding(18.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("UYANIK", fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, color = ink, modifier = Modifier.weight(1f))
            if (windowLabel != null) Text("uyku penceresi $windowLabel", fontSize = 13.sp, color = ink)
        }
        RollingText(elapsed, ink, 44.sp, Modifier.padding(top = 2.dp))
        // Gösterge: ilk gösterimde 800 ms'de dolar, sonra yalnız fark kadar ilerler.
        val reduceBar = LocalReduceMotion.current
        val bar = remember { androidx.compose.animation.core.Animatable(if (reduceBar) progress.coerceIn(0f, 1f) else 0f) }
        androidx.compose.runtime.LaunchedEffect(progress) {
            val target = progress.coerceIn(0f, 1f)
            if (reduceBar) bar.snapTo(target)
            else bar.animateTo(target, tween(if (bar.value == 0f) Alive.RING_FILL_MS else Motion.Medium, easing = Motion.Emphasized))
        }
        if (nextHm != null) {
            Canvas(Modifier.padding(top = 10.dp).fillMaxWidth().height(18.dp)) {
                val h = 10.dp.toPx(); val top = (size.height - h) / 2; val r = CornerRadius(h / 2)
                drawRoundRect(track, Offset(0f, top), Size(size.width, h), r)
                drawRoundRect(fill, Offset(0f, top), Size(size.width * bar.value, h), r)
                val x = size.width * windowFrom.coerceIn(0f, 1f)
                drawRoundRect(fill, Offset(x, 0f), Size(size.width - x, size.height), CornerRadius(7.dp.toPx()),
                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
            }
        }
        Row(Modifier.padding(top = 6.dp)) {
            Text("Uyandı $wakeHm", fontSize = 13.sp, color = ink, modifier = Modifier.weight(1f))
            if (nextHm != null) Text("Sıradaki uyku ~$nextHm", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ink)
        }
        HeroButton("Uyku başlat", true, onSleep, Modifier.padding(top = 14.dp).fillMaxWidth(), icon = LineIcons.Sleep, onDark = false)
    }
}

/** İlk gün: hoş geldin + üç büyük kayıt düğmesi. */
@Composable
internal fun HeroWelcome(name: String, onSleep: () -> Unit, onNurse: () -> Unit, onDiaper: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val c = LocalBebekColors.current
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth().clip(HeroShape).background(cs.primaryContainer).padding(20.dp)) {
        Text("Hoş geldin $name", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = cs.onPrimaryContainer)
        Text("İlk kaydı ekleyin; uyku ve beslenme tahminleri birkaç kayıttan sonra başlar.", fontSize = 15.sp, lineHeight = 22.sp,
            color = cs.onPrimaryContainer, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple("Uyku", LineIcons.Sleep, onSleep), Triple("Emzirme", LineIcons.Nurse, onNurse), Triple("Bez", LineIcons.Diaper, onDiaper)).forEach { (t, ic, go) ->
                Column(
                    Modifier.weight(1f).heightIn(min = 72.dp).clip(RoundedCornerShape(12.dp)).background(c.surface).clickable(onClick = go).padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                ) {
                    Icon(ic, null, tint = c.textStrong, modifier = Modifier.size(22.dp))
                    Text(t, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
                }
            }
        }
    }
}

/** Üç özet kutusu: Uyku · Beslenme · Bez. Değer yoksa "—" / "kayıt yok". */
@Composable
internal fun HomeStats(sleep: String?, sleepMeta: String, feeds: Int, feedMeta: String?, diapers: Int, diaperMeta: String?, onClick: (() -> Unit)? = null) {
    val c = LocalBebekColors.current
    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple("Uyku", sleep ?: "—", if (sleep == null) "kayıt yok" else sleepMeta),
            Triple("Beslenme", if (feeds == 0) "—" else "$feeds kez", feedMeta ?: "kayıt yok"),
            Triple("Bez", if (diapers == 0) "—" else "$diapers", diaperMeta ?: "kayıt yok"),
        ).forEach { (label, value, meta) ->
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp)).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(12.dp)) {
                Text(label, fontSize = 12.sp, color = c.textMuted)
                RollingText(value, c.textStrong, 17.sp, Modifier.padding(top = 2.dp))
                Text(meta, fontSize = 11.sp, color = c.textMuted, maxLines = 1)
            }
        }
    }
}

/** Bölüm başlığı: "Bu hafta" · "1. hafta". */
@Composable
internal fun HomeSectionHeader(title: String, meta: String? = null) {
    val c = LocalBebekColors.current
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, modifier = Modifier.weight(1f))
        if (meta != null) Text(meta, fontSize = 13.sp, color = c.textMuted)
    }
}
