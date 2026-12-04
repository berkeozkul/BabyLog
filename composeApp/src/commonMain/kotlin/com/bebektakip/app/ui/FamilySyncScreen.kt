package com.bebektakip.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.bebektakip.app.data.Repository
import com.bebektakip.app.sync.FamilySyncController
import com.bebektakip.app.sync.normalizeInviteCode
import kotlinx.coroutines.launch

@Composable
fun FamilySyncScreen(repo: Repository, modifier: Modifier = Modifier) {
    val controller = remember(repo) { FamilySyncController(repo) }
    val scope = rememberCoroutineScope()
    var projectUrl by remember { mutableStateOf("") }
    var anonKey by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }
    var connectedCode by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var role by remember { mutableStateOf("Ebeveyn") }

    LaunchedEffect(Unit) { connectedCode = controller.familyCode()?.takeIf { it.isNotBlank() } }

    fun run(action: suspend () -> String) {
        scope.launch {
            busy = true
            message = null
            runCatching { action() }
                .onSuccess { connectedCode = it; message = "Bağlantı kuruldu. Kayıtlar otomatik eşitlenecek." }
                .onFailure { message = it.message ?: "Bağlantı kurulamadı." }
            busy = false
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Aile Senkronizasyonu", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Sen ve eşin aynı kayıtları iki telefondan görebilirsiniz.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        connectedCode?.let { code ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Bağlı aile", style = MaterialTheme.typography.labelLarge)
                        Text(code, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                        Text("Eşitleme etkin · Bu kodu yalnızca güvendiğin kişiyle paylaş.", style = MaterialTheme.typography.bodySmall)
                        Text("Anne bölümü ve EPDS yanıtları aile eşitlemesine hiçbir zaman dahil edilmez.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (connectedCode == null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Ücretsiz Supabase projesi", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = projectUrl,
                        onValueChange = { projectUrl = it },
                        label = { Text("Proje URL'si") },
                        placeholder = { Text("https://….supabase.co") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = anonKey,
                        onValueChange = { anonKey = it },
                        label = { Text("Anonim API anahtarı") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Davet rolü", style = MaterialTheme.typography.titleMedium)
                    listOf("Ebeveyn", "Bakıcı", "Görüntüleme").forEach { option ->
                        OutlinedButton(onClick = { role = option }, modifier = Modifier.fillMaxWidth()) { Text(if (role == option) "$option ✓" else option) }
                    }
                    Text("Davet tek kullanımlıktır ve 48 saat geçerlidir.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Button(
                    onClick = { run { controller.createFamily(projectUrl, anonKey) } },
                    enabled = !busy && projectUrl.isNotBlank() && anonKey.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("$role daveti oluştur") }
            }
            item {
                OutlinedTextField(
                    value = inviteCode,
                    onValueChange = { inviteCode = normalizeInviteCode(it) },
                    label = { Text("Eşinden gelen 6 haneli kod") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedButton(
                    onClick = { run { controller.joinFamily(projectUrl, anonKey, inviteCode) } },
                    enabled = !busy && projectUrl.isNotBlank() && anonKey.isNotBlank() && inviteCode.length == 6,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                ) { Text("Aileye katıl") }
            }
        }
        if (busy) item { CircularProgressIndicator() }
        message?.let { item { Text(it, color = MaterialTheme.colorScheme.primary) } }
    }
}
