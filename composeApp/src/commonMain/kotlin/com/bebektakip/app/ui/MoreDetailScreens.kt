package com.bebektakip.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bebektakip.app.data.BackupIo
import com.bebektakip.app.data.Repository
import kotlinx.coroutines.launch

@Composable
fun DataAndBackupScreen(repo: Repository, backupIo: BackupIo, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Veri ve yedekleme", style = MaterialTheme.typography.headlineLarge)
        Text(
            "Yedeği paylaşabilir, başka bir cihazdan geri yükleyebilir veya verilerinizi JSON dosyası olarak dışa aktarabilirsiniz.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BackupSection(repo, backupIo)
    }
}

@Composable
fun PrivacyInfoScreen(repo: Repository, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var momLock by remember { mutableStateOf(false) }
    var appLock by remember { mutableStateOf(false) }
    var analytics by remember { mutableStateOf(false) }
    var assistantAccess by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        momLock = repo.getSetting("privacy_mom_lock")?.toBooleanStrictOrNull() ?: false
        appLock = repo.getSetting("privacy_app_lock")?.toBooleanStrictOrNull() ?: false
        analytics = repo.getSetting("privacy_analytics")?.toBooleanStrictOrNull() ?: false
        assistantAccess = repo.getSetting("privacy_assistant_access")?.toBooleanStrictOrNull() ?: true
    }
    fun save(key: String, value: Boolean) { scope.launch { repo.setSetting(key, value.toString()) } }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("Gizlilik ve kilit", style = MaterialTheme.typography.headlineLarge)
        Text("KİLİT", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PrivacyToggle("Anne bölümünü kilitle", "Yüz / parmak izi ile açılır", momLock) { momLock = it; save("privacy_mom_lock", it) }
        PrivacyToggle("Uygulamayı kilitle", "Açılışta kimlik doğrulama", appLock) { appLock = it; save("privacy_app_lock", it) }
        Text("PAYLAŞIM", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PrivacyToggle("Kullanım istatistikleri", "Anonim; kayıt içeriği gönderilmez", analytics) { analytics = it; save("privacy_analytics", it) }
        PrivacyToggle("Asistan kayıtlarımı kullansın", "Yalnız soru sorduğunuzda", assistantAccess) { assistantAccess = it; save("privacy_assistant_access", it) }
        Text("VERİLERİM", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Bebek ve anne kayıtları bu cihazdaki uygulama veritabanında tutulur.")
        Text("Anne duygu durumu ve EPDS sonuçları aile eşitlemesine dahil edilmez.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Verileri silme talebi 30 gün geri alınabilir; ardından kalıcı hale gelir.", color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun PrivacyToggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium); Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun HelpScreen(modifier: Modifier = Modifier) {
    MoreInfoScreen(
        title = "Yardım ve geri bildirim",
        paragraphs = listOf(
            "Kayıt eklemek için Bugün ekranının altındaki hızlı işlemleri kullanın.",
            "Yanlış bir kaydı Son kayıtlar bölümünden açıp düzenleyebilirsiniz.",
            "Verilerinizi korumak için Veri ve yedekleme ekranından düzenli yedek alın.",
            "Sağlık ekranındaki bilgiler genel bilgilendirme amaçlıdır; acil durumda 112’yi arayın.",
        ),
        modifier = modifier,
    )
}

@Composable
private fun MoreInfoScreen(title: String, paragraphs: List<String>, modifier: Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        paragraphs.forEach { paragraph ->
            Text(
                paragraph,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Normal,
            )
        }
    }
}
