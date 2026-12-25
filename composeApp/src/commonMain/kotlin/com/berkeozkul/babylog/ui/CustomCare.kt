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
    /** Kaldırılan hazır takviyeler (ör. D vitamini); aileyle eşitlenir. */
    private const val HIDDEN_KEY = "custom_care_hidden"
    val items = mutableStateListOf<CareItem>()
    val hidden = mutableStateListOf<String>()
    /** Günde kaç defa verileceği (yazılmayan 1); aileyle eşitlenir. */
    private const val TIMES_KEY = "custom_care_times"
    private var times by mutableStateOf(emptyMap<String, Int>())
    fun timesOf(key: String): Int = times[key] ?: 1

    suspend fun setTimes(repo: Repository, key: String, n: Int) {
        // Diskten oku: açık ekranda henüz görünmeyen, aileden gelmiş değişiklik ezilmesin.
        times = com.berkeozkul.babylog.model.parseCareTimes(repo.getSetting(TIMES_KEY).orEmpty()) + (key to n)
        repo.setSetting(TIMES_KEY, com.berkeozkul.babylog.model.formatCareTimes(times))
    }

    suspend fun load(repo: Repository) {
        val list = repo.getSetting(KEY).orEmpty().lines().mapNotNull { l ->
            val k = l.substringBefore('|'); val n = l.substringAfter('|', "")
            if (k.isBlank() || n.isBlank()) null else CareItem(k, "💊", n)
        }
        items.clear(); items.addAll(list)
        times = com.berkeozkul.babylog.model.parseCareTimes(repo.getSetting(TIMES_KEY).orEmpty())
        hidden.clear(); hidden.addAll(repo.getSetting(HIDDEN_KEY).orEmpty().split(",").filter { it.isNotBlank() })
    }

    /** Hazır listeden kaldırılmış olanlar (yeniden eklenebilir). */
    fun hiddenBuiltIns(): List<CareItem> = CARE_ITEMS.filter { !it.forMom && it.key in hidden }

    suspend fun restore(repo: Repository, key: String) { hidden.remove(key); repo.setSetting(HIDDEN_KEY, hidden.joinToString(",")) }

    private suspend fun save(repo: Repository) = repo.setSetting(KEY, items.joinToString("\n") { "${it.key}|${it.name.replace("\n", " ")}" })

    suspend fun add(repo: Repository, name: String, timesPerDay: Int = 1) {
        val key = "c_${kotlinx.datetime.Clock.System.now().toEpochMilliseconds()}"
        if (timesPerDay > 1) setTimes(repo, key, timesPerDay)
        items.add(CareItem(key, "💊", name.trim())); save(repo)
    }

    suspend fun remove(repo: Repository, key: String) {
        if (CARE_ITEMS.any { it.key == key }) { if (key !in hidden) hidden.add(key); repo.setSetting(HIDDEN_KEY, hidden.joinToString(",")) }
        else { items.removeAll { it.key == key }; save(repo) }
    }

    /** Bebeğin yaşına uygun hazır takviyeler + özel olanlar. */
    fun forBaby(ageMonths: Int): List<CareItem> = CARE_ITEMS.filter { !it.forMom && it.key !in hidden && ageMonths in it.monthFrom..it.monthTo } + items
}

@Composable
internal fun AddCareSheet(repo: Repository, onDismiss: () -> Unit) {
    val c = LocalBebekColors.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var times by remember { mutableStateOf(1) }
    DesignSheet("İlaç veya takviye ekle", onDismiss, subtitle = "Her gün işaretleyeceğin bir ilaç ya da takviye") {
        DesignInput(name, { name = it }, "Örn. Probiyotik damla · 5 damla", focused = true)
        // Daha önce kaldırılan hazır takviyeler tek dokunuşla geri eklenir.
        CustomCare.hiddenBuiltIns().takeIf { it.isNotEmpty() }?.let { list ->
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                list.forEach { it2 ->
                    Text("+ ${it2.name}", fontSize = 14.sp, color = c.textStrong, modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(c.surfaceSubtle)
                        .clickable { scope.launch { CustomCare.restore(repo, it2.key); onDismiss() } }.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Probiyotik", "Omega-3", "Multivitamin").forEach { s ->
                Text(s, fontSize = 14.sp, color = c.textStrong, modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(c.surfaceSubtle)
                    .clickable { name = s }.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
        CareTimesPicker(times) { times = it }
        Box(
            Modifier.padding(top = 16.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp))
                .background(if (name.isBlank()) c.border else c.action)
                .clickable(enabled = name.isNotBlank()) { scope.launch { CustomCare.add(repo, name, times); onDismiss() } },
            contentAlignment = Alignment.Center,
        ) { Text("Ekle", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.actionContent) }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
internal fun LoadCustomCare(repo: Repository) { LaunchedEffect(repo) { CustomCare.load(repo) } }
