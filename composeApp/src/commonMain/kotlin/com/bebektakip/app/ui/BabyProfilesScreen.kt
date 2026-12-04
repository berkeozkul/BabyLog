package com.bebektakip.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bebektakip.app.data.Repository
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

@Composable
fun BabyProfilesScreen(repo: Repository, modifier: Modifier = Modifier) {
    val babies by repo.babies().collectAsState(initial = emptyList())
    val active by repo.baby().collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Çocuk Profilleri", style = MaterialTheme.typography.headlineMedium)
            Text("Kayıtlar, büyüme ve sağlık bilgileri seçili çocuğa göre ayrılır.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(babies, key = { it.id }) { baby ->
            val selected = active?.id == baby.id
            Card(
                modifier = Modifier.fillMaxWidth().clickable { scope.launch { repo.selectBaby(baby.id) } },
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(if (selected) 0.dp else 1.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(baby.name, style = MaterialTheme.typography.titleMedium)
                        Text(baby.birthDate, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(if (selected) "Aktif ✓" else "Seç", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item {
            if (!adding) {
                Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text("Yeni çocuk ekle") }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Yeni profil", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(name, { name = it }, label = { Text("Adı") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(birthDate, { birthDate = it }, label = { Text("Doğum tarihi (YYYY-AA-GG)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("GIRL" to "Kız", "BOY" to "Erkek").forEach { (value, label) ->
                            Button(onClick = { gender = value }, modifier = Modifier.weight(1f)) {
                                Text(if (gender == value) "$label ✓" else label)
                            }
                        }
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Button(
                        onClick = {
                            val date = runCatching { LocalDate.parse(birthDate.trim()) }.getOrNull()
                            when {
                                name.isBlank() -> error = "İsim boş olamaz."
                                date == null -> error = "Geçerli bir doğum tarihi gir."
                                else -> scope.launch {
                                    repo.addBaby(name.trim(), date.toString(), gender)
                                    name = ""; birthDate = ""; gender = null; adding = false; error = null
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Profili oluştur") }
                }
            }
        }
    }
}
