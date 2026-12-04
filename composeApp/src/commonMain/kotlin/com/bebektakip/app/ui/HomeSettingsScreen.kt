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
import kotlinx.coroutines.launch

@Composable
fun HomeSettingsScreen(repo: Repository, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var visible by remember { mutableStateOf(HomeSection.entries.toSet()) }
    var loaded by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = repo.homeSections(); loaded = true }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Text("Ana Ekranı Düzenle", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Sana gerekli kartları göster, kullanmadıklarını gizle.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HomeSection.entries.forEach { section ->
            item(section.key) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(section.title, style = MaterialTheme.typography.titleMedium)
                        Text(section.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = section in visible,
                        onCheckedChange = { checked ->
                            visible = if (checked) visible + section else visible - section
                            saved = false
                        },
                    )
                }
            }
        }
        item {
            Button(
                onClick = { scope.launch { repo.setHomeSections(visible); saved = true } },
                enabled = loaded,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (saved) "Kaydedildi ✓" else "Ana ekranı kaydet") }
        }
    }
}
