package com.bebektakip.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.bebektakip.app.data.Repository
import com.bebektakip.app.photo.PhotoPicker
import com.bebektakip.app.photo.PhotoSource
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

private val PRESET_MILESTONES = listOf(
    "😊 İlk gülümseme",
    "🔄 İlk dönme",
    "🪑 İlk oturma",
    "🦷 İlk diş",
    "🥣 İlk ek gıda",
    "🐾 İlk adım",
    "🗣 İlk kelime",
    "🎂 İlk yaş günü",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MemoriesScreen(repo: Repository, picker: PhotoPicker, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val milestones by repo.milestones().collectAsState(initial = emptyList())
    var showSheet by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("Tümü") }
    val visibleMilestones = if (filter == "İlkler") milestones.filter { it.title.contains("ilk", ignoreCase = true) } else milestones

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(HeaderGradient)
                ) {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
                        Text(
                            "Anı Defteri",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "İlk gülümseme, ilk diş, ilk adım... Hepsi burada birikir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Tümü", "İlkler", "Aylık").forEach { option ->
                        OutlinedButton(onClick = { filter = option }, modifier = Modifier.weight(1f)) {
                            Text(option, fontWeight = if (filter == option) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }

            if (milestones.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Add,
                        title = "İlk anınızı saklayın",
                        message = "İlk gülümseme, diş veya adım… Sağ alttaki + düğmesiyle fotoğraflı bir anı ekleyin.",
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            items(visibleMilestones, key = { it.id }) { m ->
                Card(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column {
                        m.photoPath?.let { path ->
                            AsyncImage(
                                model = "file://$path",
                                contentDescription = m.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(
                                        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                                    )
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    m.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                val note = m.note
                                Text(
                                    if (note.isNullOrBlank()) m.date else "${m.date} · $note",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { scope.launch { repo.deleteMilestone(m.id) } }) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = "Sil",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showSheet = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Anı ekle")
        }
    }

    if (showSheet) {
        var title by remember { mutableStateOf("") }
        var date by remember { mutableStateOf(Repository.today().toString()) }
        var note by remember { mutableStateOf("") }
        var photoPath by remember { mutableStateOf<String?>(null) }

        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).background(BebekColors.FeedBg),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.Add, contentDescription = null, tint = BebekColors.FeedFg) }
                    Spacer(Modifier.size(12.dp))
                    Text(
                        "Yeni anı",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PRESET_MILESTONES.forEach { preset ->
                        val selected = title == preset
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) BebekColors.FeedFg else BebekColors.FeedBg)
                                .clickable { title = preset }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                preset,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else BebekColors.FeedFg
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Başlık") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Tarih") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Not") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f)
                    )
                }

                photoPath?.let { path ->
                    AsyncImage(
                        model = "file://$path",
                        contentDescription = "Seçilen fotoğraf",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            picker.pick(PhotoSource.CAMERA) { path ->
                                if (path != null) photoPath = path
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium
                    ) { Text("Kamera") }
                    OutlinedButton(
                        onClick = {
                            picker.pick(PhotoSource.GALLERY) { path ->
                                if (path != null) photoPath = path
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium
                    ) { Text("Galeri") }
                }
                if (photoPath != null) {
                    Text(
                        "Fotoğraf eklendi ✓ · değiştirmek için tekrar seç",
                        style = MaterialTheme.typography.labelSmall,
                        color = BebekColors.Success
                    )
                }

                Button(
                    onClick = {
                        val d = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
                        if (title.isNotBlank() && d != null) {
                            scope.launch {
                                repo.addMilestone(
                                    title.trim(),
                                    d.toString(),
                                    note.ifBlank { null },
                                    photoPath
                                )
                                showSheet = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        "💖 Kaydet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
