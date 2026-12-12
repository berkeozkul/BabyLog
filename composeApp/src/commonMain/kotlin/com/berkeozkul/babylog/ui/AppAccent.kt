package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository

/** Uygulamanın renk aksanı. Durum renkleri (başarı, uyarı, hata) aksandan bağımsızdır. */
enum class AppAccent(
    val label: String,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val logo: Color,
) {
    Green("Yeşil", Color(0xFF2E6F68), Color.White, Color(0xFFD5E7E2), Color(0xFF173F3B), Color(0xFF3A594A)),
    Blue("Mavi", Color(0xFF496489), Color.White, Color(0xFFD8E4EF), Color(0xFF28384F), Color(0xFF385666)),
    Pink("Pembe", Color(0xFF815264), Color.White, Color(0xFFEDDDE5), Color(0xFF4A2D38), Color(0xFF60485C)),
}

/** Cinsiyete göre sunulan aksanlar. Cinsiyet yoksa yalnızca Yeşil (seçim gösterilmez). */
fun accentsFor(gender: String?): List<AppAccent> = when (gender) {
    "BOY", "M" -> listOf(AppAccent.Green, AppAccent.Blue)
    "GIRL", "F" -> listOf(AppAccent.Green, AppAccent.Pink)
    else -> listOf(AppAccent.Green)
}

/** Seçili aksan; değişiklik anında tüm uygulamaya yansır. Ayar yalnızca bu telefonda tutulur. */
object AccentStore {
    // "sync_" önekli ayarlar aile eşitlemesine gönderilmez.
    const val KEY = "sync_ui_accent"
    var current by mutableStateOf(AppAccent.Green)
        private set

    /** Kayıtlı aksanı olduğu gibi yükler (açılışta, bebek bilgisi gelmeden önce splash için). */
    suspend fun restore(repo: Repository) {
        current = repo.getSetting(KEY)?.let { v -> AppAccent.entries.firstOrNull { it.name == v } } ?: AppAccent.Green
        ready = true
    }

    /** Kayıtlı aksan okundu mu? Okunmadan açılış ekranı çizilmez (önce yeşil görünüp sonra değişmesin). */
    var ready by mutableStateOf(false)
        private set

    /** Bebeğin cinsiyetine göre denetler; kayıtlı aksan listede yoksa Yeşil'e döner. Bebek yüklendikten sonra çağrılır. */
    suspend fun load(repo: Repository, gender: String?) {
        val saved = repo.getSetting(KEY)?.let { v -> AppAccent.entries.firstOrNull { it.name == v } } ?: AppAccent.Green
        val valid = if (saved in accentsFor(gender)) saved else AppAccent.Green
        current = valid
        if (valid != saved) repo.setSetting(KEY, valid.name)
        applyLauncherIcon(valid)
    }

    suspend fun set(repo: Repository, accent: AppAccent) {
        current = accent
        repo.setSetting(KEY, accent.name)
        applyLauncherIcon(accent)
    }

    /** Onboarding gibi henüz kaydedilmemiş durumlarda yalnızca önizleme için. */
    fun preview(accent: AppAccent) { current = accent }
}

val LocalAppAccent = staticCompositionLocalOf { AppAccent.Green }

/** "Uygulama rengi" satırı: 40dp daireler, altında ad; seçili dairede çerçeve + onay ikonu. */
@Composable
fun AccentPicker(options: List<AppAccent>, selected: AppAccent, modifier: Modifier = Modifier, showTitle: Boolean = true, onSelect: (AppAccent) -> Unit) {
    if (options.size < 2) return
    val c = LocalBebekColors.current
    Column(modifier.fillMaxWidth()) {
        if (showTitle) {
            Text("Uygulama rengi", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textStrong)
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            options.forEach { a ->
                val isSel = a == selected
                Column(
                    Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(MaterialTheme.shapes.small)
                        .selectable(selected = isSel, role = Role.RadioButton) { onSelect(a) }
                        .padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(48.dp).then(if (isSel) Modifier.border(2.dp, c.textStrong, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(a.primary), contentAlignment = Alignment.Center) {
                            if (isSel) Icon(Icons.Default.Check, contentDescription = null, tint = a.onPrimary, modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(a.label, fontSize = 13.sp, fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal, color = if (isSel) c.textStrong else c.textMuted)
                }
            }
        }
    }
}
