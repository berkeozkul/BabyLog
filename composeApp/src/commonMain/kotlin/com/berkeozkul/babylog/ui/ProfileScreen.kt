package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.BackupIo
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.periodUntil

@Composable
fun ProfileScreen(
    repo: Repository,
    baby: Baby?,
    modifier: Modifier = Modifier,
    backupIo: BackupIo? = null,
) {
    val scope = rememberCoroutineScope()
    var name by remember(baby) { mutableStateOf(baby?.name ?: "") }
    var birthDate by remember(baby) { mutableStateOf(baby?.birthDate ?: "") }
    var gender by remember(baby) { mutableStateOf(baby?.gender) }
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(24.dp))

        // Avatar
        Box(
            Modifier.size(96.dp).clip(CircleShape).background(HeaderGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(LineIcons.Baby, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
        }

        Text(
            if (baby == null) "Hoş geldin!" else baby.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        if (baby == null) {
            Text(
                "Bebeğinin bilgilerini girerek başlayalım.\nTüm veriler yalnızca bu cihazda saklanır.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()
            if (birth != null) {
                val age = birth.periodUntil(Repository.today())
                val parts = buildList {
                    if (age.years > 0) add("${age.years} yaş")
                    if (age.months > 0) add("${age.months} ay")
                    add("${age.days} gün")
                }
                Text(
                    "Bugün ${parts.joinToString(" ")}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it; saved = false },
            label = { Text("Bebeğin adı") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
        OutlinedTextField(
            value = birthDate,
            onValueChange = { birthDate = it; saved = false },
            label = { Text("Doğum tarihi (YYYY-AA-GG)") },
            placeholder = { Text("2026-01-15") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf("GIRL" to "Kız", "BOY" to "Erkek").forEach { (value, label) ->
                val selected = gender == value
                Box(
                    Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { gender = value; saved = false }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Text(
            "Cinsiyet, büyüme grafiğindeki DSÖ persentil bandı için kullanılır.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (saved) {
            Text(
                "Kaydedildi ✓",
                color = BebekColors.Success,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold
            )
        }

        Button(
            onClick = {
                val parsed = runCatching { LocalDate.parse(birthDate.trim()) }.getOrNull()
                when {
                    name.isBlank() -> error = "İsim boş olamaz."
                    parsed == null -> error = "Tarih formatı YYYY-AA-GG olmalı (örn. 2026-01-15)."
                    else -> {
                        error = null
                        scope.launch {
                            repo.saveBaby(name.trim(), parsed.toString(), gender)
                            saved = true
                        }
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
                if (baby == null) "Başla" else "Kaydet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (baby != null && backupIo != null) {
            BackupSection(repo, backupIo)
        }
    }
}

@Composable
internal fun BackupSection(repo: Repository, backupIo: BackupIo) {
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var confirmImport by remember { mutableStateOf<String?>(null) }

    Spacer(Modifier.height(8.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Yedekleme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Tüm veriler yalnızca bu cihazda. Telefon değişir/bozulursa kaybolmasın diye ara sıra yedek al; " +
                "yedeği güvenli bir konuma gönderebilir, yeni telefonda geri yükleyebilirsin. " +
                "Anı fotoğrafları yedeğe dahil edilir. JSON yedek dosyasının kendisi parola ile şifrelenmez; paylaşırken güvenli bir konum seç.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    scope.launch {
                        val json = repo.exportJson()
                        val name = "babylog-yedek-${Repository.today()}.json"
                        backupIo.shareBackup(name, json)
                    }
                },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = MaterialTheme.shapes.large
            ) { Text("Yedekle", fontWeight = FontWeight.Bold) }

            Button(
                onClick = {
                    backupIo.pickBackup { content ->
                        if (content != null) confirmImport = content
                        else message = "İçe alma iptal edildi."
                    }
                },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) { Text("Geri yükle", fontWeight = FontWeight.Bold) }
        }
        message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = BebekColors.Success, fontWeight = FontWeight.Bold)
        }
    }

    confirmImport?.let { content ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmImport = null },
            title = { Text("Geri yüklensin mi?") },
            text = {
                Text(
                    "Yedekteki kayıtlar bu cihazdakilerle birleştirilir; mevcut kayıtlar silinmez. Devam edilsin mi?"
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    val json = content
                    confirmImport = null
                    scope.launch {
                        val result = repo.importJson(json)
                        message = result.fold(
                            onSuccess = { "Geri yüklendi ✓ ($it kayıt)" },
                            onFailure = { "Dosya okunamadı — geçerli bir yedek mi?" }
                        )
                    }
                }) { Text("Birleştir ve geri yükle", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmImport = null }) {
                    Text("Vazgeç")
                }
            }
        )
    }
}
