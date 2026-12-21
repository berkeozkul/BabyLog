package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus

/** Sekme ekranlarının üst barındaki düğmelerin hedefleri; App sağlar. */
internal data class TabBarActions(
    val onBaby: () -> Unit = {},
    val onNotifications: () -> Unit = {},
    val onAssistant: () -> Unit = {},
    val onVoice: () -> Unit = {},
)

/** Üst bardaki mikrofon düğmesinden Bugün'deki sesle kayıt ekranını açma isteği. */
internal object VoiceRequest {
    var pending by mutableStateOf(false)
    /** Bas-konuş ile anlaşılan metin; Bugün ekranı kaydeder ya da belirsizse paneli açar. */
    var pttText by mutableStateOf<String?>(null)
}

/** Sayfaya özel ek üst bar düğmesi (Nini düğmesinin yanına eklenir). */
internal class TopBarAction(val icon: ImageVector, val label: String, val onClick: () -> Unit)

internal val LocalTabBarActions = compositionLocalOf { TabBarActions() }

/** Sağlık sekmesine "rapor aç" isteği (üst bardaki rapor düğmesi). */
internal object HealthDeepLink { var openReport by mutableStateOf(false); var openDoctor by mutableStateOf(false)
    /** Diğer'deki aramadan açılan Sağlık özelliği (FeatureRegistry id). */
    var openFeature by mutableStateOf<String?>(null) }

internal fun babyAgeText(birthDate: String): String {
    val birth = runCatching { LocalDate.parse(birthDate) }.getOrNull() ?: return ""
    val m = birth.monthsUntil(Repository.today()).coerceAtLeast(0)
    val d = birth.plus(DatePeriod(months = m)).daysUntil(Repository.today()).coerceAtLeast(0)
    return when { m == 0 -> "$d gün"; d == 0 -> "$m ay"; else -> "$m ay $d gün" }
}

/**
 * Sekme üst barı (tasarım: Sağlık · yeniden tasarım): bebek fotoğrafı, ad ▾ ve yaş,
 * Nini düğmesi (+ sayfaya özel [extra]); altında büyük başlık ve sağda isteğe bağlı kısa bilgi.
 */
@Composable
internal fun TabTopBar(
    repo: Repository,
    baby: Baby,
    title: String?,
    modifier: Modifier = Modifier,
    meta: (@Composable () -> Unit)? = null,
    extra: List<TopBarAction> = emptyList(),
    onBaby: (() -> Unit)? = null,
) {
    val c = LocalBebekColors.current
    val base = LocalTabBarActions.current
    val actions = if (onBaby != null) base.copy(onBaby = onBaby) else base
    Column(modifier.fillMaxWidth().background(c.background).padding(start = 20.dp, end = 20.dp, top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.clip(CircleShape).clickable(onClick = actions.onBaby)) {
                // Bebek değişince avatar yatay kayar.
                val reduceAv = com.berkeozkul.babylog.ui.motion.LocalReduceMotion.current
                androidx.compose.animation.AnimatedContent(baby, transitionSpec = {
                    val ms = if (reduceAv) 0 else com.berkeozkul.babylog.ui.motion.Motion.Medium
                    val dir = if (targetState.id > initialState.id) 1 else -1
                    (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(ms)) { it * dir } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(ms)))
                        .togetherWith(androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(ms)) { -it * dir } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(ms)))
                }, label = "avatar") { b -> BabyAvatar(repo, b.id, b.name, size = 44) }
            }
            Column(Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).clickable(onClick = actions.onBaby)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(baby.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, maxLines = 1)
                    Icon(LineIcons.ChevronDown, "Bebek seç", tint = c.textStrong, modifier = Modifier.size(16.dp))
                }
                Text(babyAgeText(baby.birthDate), fontSize = 13.sp, color = c.textMuted)
            }
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape)
                    .clickable(onClickLabel = "Nini'ye sor", onClick = actions.onAssistant)
                    .semantics { contentDescription = "Nini'ye sor" },
                contentAlignment = Alignment.Center,
            ) {
                val hr = Repository.now().hour
                val ss = com.berkeozkul.babylog.ui.motion.SyncStatus
                // Bağlantı dönünce 3 sn sevinir; yeni aile üyesinde 8 sn el sallar.
                var happyUntil by remember { mutableStateOf(0L) }
                var wasOffline by remember { mutableStateOf(false) }
                LaunchedEffect(ss.offline) {
                    if (wasOffline && !ss.offline) { happyUntil = kotlinx.datetime.Clock.System.now().toEpochMilliseconds() + 3_000; kotlinx.coroutines.delay(3_000); happyUntil = 0 }
                    wasOffline = ss.offline
                }
                LaunchedEffect(ss.welcome) { if (ss.welcome != null) { kotlinx.coroutines.delay(8_000); ss.welcome = null } }
                val st = when {
                    ss.welcome != null -> NiniState.WELCOME
                    ss.offline -> NiniState.OFFLINE
                    happyUntil > 0 -> NiniState.HAPPY
                    ss.syncing && ss.hasFamily -> NiniState.THINK
                    birthState(baby.birthDate) != null -> birthState(baby.birthDate)!!
                    hr >= 22 || hr < 6 -> NiniState.NIGHT
                    else -> NiniState.IDLE
                }
                NiniMascot(st, 34.dp, Modifier.clearAndSetSemantics { }, priority = 0, onLongPress = actions.onAssistant,
                    fallback = { NiniOwl(34.dp, animate = false, modifier = Modifier.clearAndSetSemantics { }) })
            }
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = "Sesle kaydet", onClick = actions.onVoice)
                    .pushToTalk()
                    .semantics { contentDescription = "Sesle kaydet · basılı tutarak konuşun" },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(c.surface).border(1.dp, androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(BtIcons.Mikrofon, null, tint = c.textStrong, modifier = Modifier.size(20.dp))
                }
            }
            extra.forEach { RoundIconButton(it.icon, it.label, it.onClick) }
        }
        // Sekme sayfalarında büyük başlık gösterilmez; yalnızca varsa küçük bilgi satırı.
        if (meta != null) Box(Modifier.fillMaxWidth().padding(top = 10.dp)) { meta() }
    }
}

@Composable
internal fun TopBarMeta(text: String, icon: ImageVector? = null, color: androidx.compose.ui.graphics.Color = LocalBebekColors.current.textMuted) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, fontSize = 13.sp, color = color)
    }
}

@Composable
private fun RoundIconButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    val c = LocalBebekColors.current
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = c.textStrong, modifier = Modifier.size(20.dp)) }
}

/** Doğum gününe göre top bar durumu: 1. yaş → Birthday, 100. gün / 6. ay → Balloon, ay dönümü → PartyHat. */
internal fun birthState(birthDate: String): NiniState? {
    val b = runCatching { LocalDate.parse(birthDate) }.getOrNull() ?: return null
    val t = Repository.today()
    val days = b.daysUntil(t)
    val m = b.monthsUntil(t)
    val onMonth = m > 0 && b.plus(DatePeriod(months = m)) == t
    return when {
        onMonth && m == 12 -> NiniState.BIRTHDAY
        days == 100 || (onMonth && m == 6) -> NiniState.BALLOON
        onMonth -> NiniState.PARTY_HAT
        else -> null
    }
}
