package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class MorePalette(
    val background: Color, val surface: Color, val border: Color, val text: Color,
    val muted: Color, val success: Color, val warning: Color, val button: Color,
)

private val MoreDark = MorePalette(
    BebekDarkColors.background, BebekDarkColors.surface, BebekDarkColors.border, BebekDarkColors.textStrong,
    BebekDarkColors.textMuted, BebekDarkColors.success, BebekDarkColors.warning, BebekDarkColors.surfaceRaised,
)
private val MoreLight = MorePalette(
    BebekLightColors.background, BebekLightColors.surface, BebekLightColors.border, BebekLightColors.textStrong,
    BebekLightColors.textMuted, BebekLightColors.success, BebekLightColors.warning, BebekLightColors.surfaceSubtle,
)

@Composable
fun MoreScreen(
    modifier: Modifier = Modifier,
    onMemories: () -> Unit,
    onSounds: () -> Unit,
    onAssistant: () -> Unit,
    onFamilySync: () -> Unit,
    onDataAndBackup: () -> Unit,
    onPrivacy: () -> Unit,
    onHelp: () -> Unit,
    onNotifications: () -> Unit,
    onHomeSettings: () -> Unit,
    onBabyProfiles: () -> Unit,
    onShift: () -> Unit = {},
    onVoice: () -> Unit = {},
    onExplore: () -> Unit = {},
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    repo: com.berkeozkul.babylog.data.Repository? = null,
    baby: com.berkeozkul.babylog.db.Baby? = null,
) {
    val colors = if (darkMode) MoreDark else MoreLight
    LazyColumn(modifier.fillMaxSize().background(colors.background), contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            if (repo != null && baby != null) Column(Modifier.padding(bottom = 12.dp)) { TabTopBar(repo, baby, "Diğer") }
            else Text(
                "Diğer", fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold,
                color = colors.text, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
            )
        }
        item { MoreStatusCard(colors, onFamilySync, onDataAndBackup) }
        item {
            MoreSection("AİLE", colors, listOf(
                MoreItem(LineIcons.Baby, "Bebek profilleri", "", onBabyProfiles),
                MoreItem(LineIcons.Family, "Aile ve bakıcılar", "", onFamilySync),
                MoreItem(LineIcons.Moon, "Nöbet planı", "", onShift),
            ))
        }
        item {
            MoreSection("ARAÇLAR", colors, listOf(
                MoreItem(BtIcons.Kesfet, "Keşfet", "", onExplore),
                MoreItem(LineIcons.Image, "Anılar", "", onMemories),
                MoreItem(LineIcons.Sound, "Uyku sesleri", "", onSounds),
                MoreItem(LineIcons.Assistant, "Asistan", "", onAssistant),
                MoreItem(LineIcons.Mic, "Sesle kayıt", "", onVoice),
            ))
        }
        item {
            MoreAppearanceSection(colors, listOf(
                MoreItem(LineIcons.Bell, "Bildirimler", "", onNotifications),
                MoreItem(LineIcons.Grid, "Ana ekran ve widget", "", onHomeSettings),
            ), darkMode, onDarkModeChange)
        }
        item {
            MoreSection("VERİ VE GİZLİLİK", colors, listOf(
                MoreItem(LineIcons.Cloud, "Yedekleme ve geri yükleme", "", onDataAndBackup),
                MoreItem(LineIcons.Lock, "Gizlilik ve kilit", "Bu cihazda", onPrivacy),
                MoreItem(LineIcons.Report, "Verileri dışa aktar", "", onDataAndBackup),
            ))
        }
        item { MoreSection("YARDIM", colors, listOf(MoreItem(LineIcons.Help, "Yardım ve geri bildirim", "", onHelp))) }
        item { Text("BabyLog", fontSize = 13.sp, color = colors.muted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) }
    }
}

private data class MoreItem(val icon: ImageVector, val label: String, val value: String, val onClick: () -> Unit)

@Composable
private fun MoreStatusCard(colors: MorePalette, onSync: () -> Unit, onBackup: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(colors.surface).border(1.dp, colors.border, RoundedCornerShape(14.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onSync).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Family, null, tint = colors.muted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Aile eşitlemesi", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = colors.text)
                Text("Kayıtları eşinizle ve bakıcınızla paylaşın", fontSize = 14.sp, color = colors.muted)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(LineIcons.Cloud, null, tint = colors.muted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Yedekleme", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = colors.text)
                Text("Verilerinizi güvende tutun", fontSize = 14.sp, color = colors.muted)
            }
            Box(
                Modifier.height(44.dp).clip(RoundedCornerShape(10.dp)).background(colors.button)
                    .border(1.dp, colors.border, RoundedCornerShape(10.dp)).clickable(onClick = onBackup).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Şimdi yedekle", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.text, maxLines = 1) }
        }
    }
}

@Composable
private fun MoreSection(title: String, colors: MorePalette, items: List<MoreItem>) {
    Column(Modifier.padding(top = 24.dp)) {
        Text(title, fontSize = 12.sp, letterSpacing = .5.sp, fontWeight = FontWeight.SemiBold, color = colors.muted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
        items.forEach { item -> MoreRow(item, colors) }
    }
}

@Composable
private fun MoreAppearanceSection(
    colors: MorePalette,
    items: List<MoreItem>,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
) {
    Column(Modifier.padding(top = 24.dp)) {
        Text("KİŞİSELLEŞTİRME", fontSize = 12.sp, letterSpacing = .5.sp, fontWeight = FontWeight.SemiBold, color = colors.muted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
        items.forEach { item -> MoreRow(item, colors) }
        Row(
            Modifier.fillMaxWidth().height(56.dp)
                .toggleable(value = darkMode, role = Role.Switch, onValueChange = onDarkModeChange)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(LineIcons.Moon, null, tint = colors.muted, modifier = Modifier.size(20.dp))
            Text("Koyu görünüm", fontSize = 16.sp, color = colors.text, modifier = Modifier.weight(1f))
            Text(if (darkMode) "Açık" else "Kapalı", fontSize = 14.sp, color = colors.muted)
            Switch(
                checked = darkMode,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = BebekDarkColors.actionContent,
                    checkedTrackColor = BebekDarkColors.action,
                    uncheckedThumbColor = colors.muted,
                    uncheckedTrackColor = colors.button,
                    uncheckedBorderColor = colors.border,
                ),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
    }
}

@Composable
private fun MoreRow(item: MoreItem, colors: MorePalette) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).clickable(onClick = item.onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(item.icon, null, tint = colors.muted, modifier = Modifier.size(20.dp))
        Text(item.label, fontSize = 16.sp, color = colors.text, modifier = Modifier.weight(1f), maxLines = 1)
        if (item.value.isNotEmpty()) Text(item.value, fontSize = 14.sp, color = colors.muted, maxLines = 1)
        Icon(LineIcons.ChevronRight, null, tint = colors.muted, modifier = Modifier.size(16.dp))
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
}
