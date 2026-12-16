package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.model.CARE_ITEMS
import com.berkeozkul.babylog.model.CareItem
import kotlinx.coroutines.launch

/** Kullanıcının eklediği günlük takviyeler (probiyotik vb.). Aileyle eşitlenen "custom_care" ayarında "anahtar|ad" satırları. */
object CustomCare {
    private const val KEY = "custom_care"
    val items = mutableStateListOf<CareItem>()

    suspend fun load(repo: Repository) {
        val list = repo.getSetting(KEY).orEmpty().lines().mapNotNull { l ->
            val k = l.substringBefore('|'); val n = l.substringAfter('|', "")
            if (k.isBlank() || n.isBlank()) null else CareItem(k, "💊", n)
        }
        items.clear(); items.addAll(list)
    }

    private suspend fun save(repo: Repository) = repo.setSetting(KEY, items.joinToString("\n") { "${it.key}|${it.name.replace("\n", " ")}" })

    suspend fun add(repo: Repository, name: String) {
        items.add(CareItem("c_${kotlinx.datetime.Clock.System.now().toEpochMilliseconds()}", "💊", name.trim())); save(repo)
    }

    suspend fun remove(repo: Repository, key: String) { items.removeAll { it.key == key }; save(repo) }

    /** Bebeğin yaşına uygun hazır takviyeler + özel olanlar. */
    fun forBaby(ageMonths: Int): List<CareItem> = CARE_ITEMS.filter { !it.forMom && ageMonths in it.monthFrom..it.monthTo } + items
}

@Composable
internal fun AddCareSheet(repo: Repository, onDismiss: () -> Unit) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    DesignSheet("Takviye ekle", onDismiss, subtitle = "Her gün işaretleyeceğin bir takviye") {
        DesignInput(name, { name = it }, "Örn. Probiyotik damla · 5 damla", focused = true)
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Probiyotik", "Omega-3", "Multivitamin").forEach { s ->
                Text(s, fontSize = 14.sp, color = c.textStrong, modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(c.surfaceSubtle)
                    .clickable { name = s }.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
        Box(
            Modifier.padding(top = 16.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp))
                .background(if (name.isBlank()) c.border else c.action)
                .clickable(enabled = name.isNotBlank()) { scope.launch { CustomCare.add(repo, name); onDismiss() } },
            contentAlignment = Alignment.Center,
        ) { Text("Ekle", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.actionContent) }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
internal fun LoadCustomCare(repo: Repository) { LaunchedEffect(repo) { CustomCare.load(repo) } }
