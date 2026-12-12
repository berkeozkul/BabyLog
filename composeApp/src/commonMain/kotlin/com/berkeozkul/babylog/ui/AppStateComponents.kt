package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import com.berkeozkul.babylog.ui.motion.shimmer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val StateBg = BebekLightColors.background
private val StateSurface = BebekLightColors.surface
private val StateSkeleton = Color(0xFFECE9E2)
private val StateOutline = BebekLightColors.border
private val StateInk = BebekLightColors.textStrong
private val StateMuted = BebekLightColors.textMuted
private val StateTeal: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = androidx.compose.material3.MaterialTheme.colorScheme.primary
private val StateTealSoft: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer
private val StateError = BebekLightColors.error

@Composable
fun AppLoadingState(name: String? = null, modifier: Modifier = Modifier) {
    // 300 ms'den kısa yüklemelerde iskelet hiç görünmez.
    Box(modifier.fillMaxSize().background(StateBg)) { com.berkeozkul.babylog.ui.motion.DelayedVisible { AppLoadingSkeleton(name) } }
}

@Composable
private fun AppLoadingSkeleton(name: String?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(StateBg).padding(horizontal = 20.dp, vertical = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            Box(Modifier.size(40.dp).background(StateTealSoft, CircleShape), contentAlignment = Alignment.Center) {
                Text(name?.take(1)?.uppercase() ?: "B", fontWeight = FontWeight.SemiBold, color = StateTeal)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(name ?: "BabyLog", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = StateInk)
                Text("Kayıtlar hazırlanıyor", fontSize = 13.sp, color = StateMuted)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(StateOutline))
        Skeleton(Modifier.fillMaxWidth().height(140.dp).padding(top = 16.dp))
        Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) { Skeleton(Modifier.weight(1f).height(56.dp)) }
        }
        Skeleton(Modifier.fillMaxWidth().height(96.dp).padding(top = 24.dp))
        Skeleton(Modifier.fillMaxWidth(.60f).height(20.dp).padding(top = 24.dp))
        Skeleton(Modifier.fillMaxWidth(.80f).height(20.dp).padding(top = 12.dp))
        Text("Kayıtlar yükleniyor. Hızlı kayıt birazdan kullanılabilir.", fontSize = 14.sp, color = StateMuted, modifier = Modifier.padding(top = 24.dp))
    }
}

@Composable
private fun Skeleton(modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(6.dp)).shimmer(StateSkeleton))
}

@Composable
fun OfflineStatusBanner(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(Color(0xFFF0EEE8)).semantics { liveRegion = LiveRegionMode.Polite }
            .clickable(onClick = onRetry).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(LineIcons.Offline, contentDescription = null, tint = StateMuted, modifier = Modifier.size(17.dp))
        Text("Eşitleme bekliyor · kayıtlar bu cihazda tutuluyor", fontSize = 13.sp, color = StateInk, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
        Text("Tekrar dene", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StateTeal)
    }
}

@Composable
fun StartupErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(StateBg).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(LineIcons.Info, contentDescription = null, tint = StateError, modifier = Modifier.size(32.dp))
        Text("Uygulama başlatılamadı", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = StateInk, modifier = Modifier.padding(top = 12.dp))
        Text(message, fontSize = 14.sp, lineHeight = 20.sp, color = StateMuted, modifier = Modifier.padding(top = 6.dp))
        Button(
            onClick = onRetry, modifier = Modifier.padding(top = 16.dp).height(48.dp), shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StateTeal, contentColor = Color.White),
        ) { Text("Tekrar dene", fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
fun SaveFailureMessage(message: String, onRetry: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(StateSurface, RoundedCornerShape(10.dp)).border(1.dp, StateError, RoundedCornerShape(10.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(LineIcons.Info, contentDescription = null, tint = StateError, modifier = Modifier.size(20.dp))
            Text("Kaydedilemedi. Girdiğiniz değerler korunuyor. $message", fontSize = 14.sp, lineHeight = 20.sp, color = StateInk, modifier = Modifier.padding(start = 9.dp))
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = StateTeal), shape = RoundedCornerShape(8.dp)) { Text("Tekrar dene") }
            Box(Modifier.height(40.dp).clickable(onClick = onDismiss).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { Text("Kapat", color = StateInk) }
        }
    }
}

data class ConflictVersion(val owner: String, val time: String, val detail: String)

@Composable
fun SyncConflictChooser(first: ConflictVersion, second: ConflictVersion, onUse: (ConflictVersion) -> Unit, onKeepBoth: () -> Unit, modifier: Modifier = Modifier) {
    var selected by remember(first, second) { mutableStateOf(first) }
    Column(modifier.fillMaxWidth().background(Color(0xFF192122), RoundedCornerShape(14.dp)).border(1.dp, Color(0xFF34403D), RoundedCornerShape(14.dp)).padding(20.dp)) {
        Text("Aynı kayıt iki kez düzenlendi", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFE7ECE8))
        Text("Hangi sürümün doğru olduğunu seçin.", fontSize = 15.sp, color = Color(0xFFA9B3AD), modifier = Modifier.padding(top = 8.dp))
        listOf(first, second).forEach { version ->
            Column(
                Modifier.padding(top = 8.dp).fillMaxWidth().border(if (selected == version) 2.dp else 1.dp, if (selected == version) Color(0xFF79B7AD) else Color(0xFF34403D), RoundedCornerShape(10.dp))
                    .clickable { selected = version }.padding(12.dp),
            ) {
                Text("${version.owner} · ${version.time}", fontSize = 13.sp, color = Color(0xFFA9B3AD))
                Text(version.detail, fontSize = 15.sp, color = Color(0xFFE7ECE8))
            }
        }
        Button(onClick = { onUse(selected) }, modifier = Modifier.padding(top = 16.dp).fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF79B7AD), contentColor = Color(0xFF0B2622))) { Text("Seçileni kullan", fontWeight = FontWeight.SemiBold) }
        Box(Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onKeepBoth), contentAlignment = Alignment.Center) { Text("İkisini de sakla", color = Color(0xFF79B7AD)) }
    }
}
