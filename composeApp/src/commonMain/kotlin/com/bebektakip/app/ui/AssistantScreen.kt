package com.bebektakip.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bebektakip.app.ai.GeminiClient
import com.bebektakip.app.ai.buildAdvicePrompt
import com.bebektakip.app.data.Repository
import com.bebektakip.app.db.Baby
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus

private const val KEY_GEMINI = "gemini_api_key"

private val PRESETS = listOf(
    "😴 Uyku düzeni nasıl gidiyor?",
    "🍼 Beslenmesi yeterli mi?",
    "📈 Bu yaşta neler beklemeliyim?",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(repo: Repository, baby: Baby, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf<String?>(null) }
    var keyLoaded by remember { mutableStateOf(false) }
    var keyInput by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        apiKey = repo.getSetting(KEY_GEMINI)?.ifBlank { null }
        keyLoaded = true
    }

    fun ask(q: String?) {
        val key = apiKey ?: return
        loading = true
        error = null
        answer = null
        scope.launch {
            runCatching {
                val today = Repository.today()
                val since = today.minus(7, DateTimeUnit.DAY).toString()
                val events = repo.eventsSince(since)
                val growth = repo.latestGrowth()
                val prompt = buildAdvicePrompt(baby, today, events, growth, q)
                GeminiClient(key).generate(prompt)
            }.onSuccess { answer = it }
                .onFailure { error = it.message ?: "Bir şeyler ters gitti." }
            loading = false
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(HeaderGradient)
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
                Text(
                    "Asistan",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Son 7 günün kayıtlarına bakarak ${baby.name} için kişisel öneriler verir. Doktor tavsiyesinin yerini tutmaz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        MedicalSafetyBanner(
            title = "AI sağlık uzmanı değildir",
            message = "Yanıtları tanı, ilaç veya acil durum kararı için kullanma. Ciddi ya da hızla kötüleşen belirtilerde 112'yi ara veya sağlık kuruluşuna başvur.",
            critical = true,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        if (!keyLoaded) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (apiKey == null) {
            // ---- Kurulum: ücretsiz Gemini anahtarı ----
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "🔑 Tek seferlik kurulum",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        "Asistan, Google Gemini'nin ücretsiz katmanını kullanır:\n\n" +
                            "1. aistudio.google.com adresine gir\n" +
                            "2. Google hesabınla giriş yap\n" +
                            "3. \"Get API key\" → \"Create API key\" de\n" +
                            "4. Anahtarı buraya yapıştır\n\n" +
                            "Anahtar sadece bu cihazda saklanır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("API anahtarı (AIza...)") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val k = keyInput.trim()
                            if (k.isNotBlank()) {
                                scope.launch {
                                    repo.setSetting(KEY_GEMINI, k)
                                    apiKey = k
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = MaterialTheme.shapes.large
                    ) { Text("Kaydet ve başla", fontWeight = FontWeight.Bold) }
                }
            }
        } else {
            // ---- Soru sorma ----
            Column(
                Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PRESETS.forEach { preset ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(BebekColors.SleepBg)
                                .clickable(enabled = !loading) { ask(preset) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                preset,
                                style = MaterialTheme.typography.labelLarge,
                                color = BebekColors.SleepFg,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Ya da kendi sorunu yaz...") },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { ask(question) },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        if (loading) "Düşünüyor..." else "✨ Analiz et",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                error?.let {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFDE3E3))) {
                        Text(
                            "⚠️ $it",
                            style = MaterialTheme.typography.bodySmall,
                            color = BebekColors.Danger,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                answer?.let { text ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(34.dp).clip(CircleShape).background(BebekColors.SleepBg),
                                    contentAlignment = Alignment.Center
                                ) { Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = BebekColors.SleepFg, modifier = Modifier.size(18.dp)) }
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    "Asistanın yorumu",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(text, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Kaynak: Son 7 günün bakım, uyku, beslenme ve büyüme kayıtları",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Bu içerik bilgilendirme amaçlıdır; tıbbi tavsiye değildir.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { scope.launch { repo.addDoctorItem("QUESTION", question.ifBlank { "Asistan yanıtını doktorla değerlendirin: $text" }, Repository.today().toString()) } },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Doktor sorularına ekle") }
                        }
                    }
                }

                TextButton(onClick = {
                    scope.launch {
                        repo.setSetting(KEY_GEMINI, "")
                        apiKey = null
                        keyInput = ""
                    }
                }) {
                    Text("API anahtarını değiştir", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
