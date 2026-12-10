package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.security.Biometric
import kotlinx.coroutines.launch

/** Kilit ekranı: açılınca doğrulamayı kendiliğinden ister. */
@Composable
internal fun LockGate(title: String, body: String, reason: String, modifier: Modifier = Modifier, autoPrompt: Boolean = true, onUnlocked: () -> Unit) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    val available = remember { Biometric.available() }
    fun tryUnlock() {
        scope.launch {
            if (!Biometric.available()) { onUnlocked(); return@launch } // cihaz kilidi kaldırıldıysa kullanıcıyı dışarıda bırakma
            if (Biometric.authenticate(reason)) onUnlocked() else failed = true
        }
    }
    LaunchedEffect(Unit) { if (autoPrompt) tryUnlock() }
    Box(modifier.fillMaxSize().background(c.background), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(c.actionContainer), contentAlignment = Alignment.Center) {
                Icon(LineIcons.Lock, null, tint = c.action, modifier = Modifier.size(32.dp))
            }
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong, textAlign = TextAlign.Center)
            Text(
                if (failed) "Doğrulama tamamlanmadı. Tekrar deneyin." else body,
                fontSize = 15.sp, lineHeight = 21.sp, color = if (failed) c.error else c.textMuted, textAlign = TextAlign.Center,
            )
            PrimaryAction(if (available) "Kilidi aç" else "Devam et", modifier = Modifier.fillMaxWidth()) { failed = false; tryUnlock() }
        }
    }
}
