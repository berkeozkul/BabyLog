package com.bebektakip.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.bebektakip.app.data.Repository
import com.bebektakip.app.notify.NotificationPreferences
import com.bebektakip.app.notify.NotificationSettingKeys
import com.bebektakip.app.notify.Notifier
import com.bebektakip.app.notify.notificationPreferences
import kotlinx.coroutines.launch

@Composable
fun NotificationSettingsScreen(repo: Repository, notifier: Notifier, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var prefs by remember { mutableStateOf(NotificationPreferences()) }
    var loaded by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var familyNotifications by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        prefs = repo.notificationPreferences()
        familyNotifications = repo.getSetting("family_notifications")?.toBooleanStrictOrNull() ?: true
        loaded = true
    }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Text("Bildirim Ayarları", style = MaterialTheme.typography.headlineMedium)
            Text("Hatırlatmaların türünü ve zamanını kendine göre düzenle.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { ToggleRow("Uyku penceresi", "Tahmini uyku saati yaklaşınca", prefs.sleepEnabled) { prefs = prefs.copy(sleepEnabled = it) } }
        item {
            NumberField("Kaç dakika önce?", prefs.sleepLeadMinutes, 0..60) { prefs = prefs.copy(sleepLeadMinutes = it) }
        }
        item { ToggleRow("Aşı hatırlatması", "Planlanan aşı tarihinden önce", prefs.vaccineEnabled) { prefs = prefs.copy(vaccineEnabled = it) } }
        item { ToggleRow("Aile hareketleri", "Eşiniz yeni kayıt eklediğinde veya düzenlediğinde", familyNotifications) { familyNotifications = it } }
        item {
            NumberField("Kaç gün önce?", prefs.vaccineLeadDays, 0..7) { prefs = prefs.copy(vaccineLeadDays = it) }
        }
        item { ToggleRow("Sessiz saatler", "Bu aralıktaki bildirimleri sabaha ertele", prefs.quietEnabled) { prefs = prefs.copy(quietEnabled = it) } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField("Başlangıç", prefs.quietStartHour, 0..23, Modifier.weight(1f)) { prefs = prefs.copy(quietStartHour = it) }
                NumberField("Bitiş", prefs.quietEndHour, 0..23, Modifier.weight(1f)) { prefs = prefs.copy(quietEndHour = it) }
            }
        }
        item {
            Button(
                onClick = {
                    notifier.requestPermission()
                    scope.launch {
                        repo.setSetting(NotificationSettingKeys.SLEEP, prefs.sleepEnabled.toString())
                        repo.setSetting(NotificationSettingKeys.VACCINE, prefs.vaccineEnabled.toString())
                        repo.setSetting(NotificationSettingKeys.SLEEP_LEAD, prefs.sleepLeadMinutes.toString())
                        repo.setSetting(NotificationSettingKeys.VACCINE_LEAD, prefs.vaccineLeadDays.toString())
                        repo.setSetting(NotificationSettingKeys.QUIET, prefs.quietEnabled.toString())
                        repo.setSetting(NotificationSettingKeys.QUIET_START, prefs.quietStartHour.toString())
                        repo.setSetting(NotificationSettingKeys.QUIET_END, prefs.quietEndHour.toString())
                        repo.setSetting("family_notifications", familyNotifications.toString())
                        saved = true
                    }
                },
                enabled = loaded,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (saved) "Kaydedildi ✓" else "Ayarları kaydet") }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onCheckedChange = onChange)
    }
}

@Composable
private fun NumberField(label: String, value: Int, range: IntRange, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { text -> text.toIntOrNull()?.coerceIn(range)?.let(onChange) },
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
    )
}
