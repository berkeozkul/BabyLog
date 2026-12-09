package com.berkeozkul.babylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.model.VACCINE_SCHEDULE
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** Sağlık sekmesinin "Aşılar" bölümü. */
@Composable
fun VaccineSection(repo: Repository, baby: Baby, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val done by repo.vaccinesDone().collectAsState(initial = emptyList())
    val doneKeys = done.associate { it.vaccineKey to it.doneDate }
    val birth = runCatching { LocalDate.parse(baby.birthDate) }.getOrNull()
    val today = Repository.today()
    val doneCount = VACCINE_SCHEDULE.count { doneKeys.containsKey(it.key) }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "$doneCount / ${VACCINE_SCHEDULE.size} tamamlandı",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { doneCount.toFloat() / VACCINE_SCHEDULE.size },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    )
                }
            }
        }

        items(VACCINE_SCHEDULE, key = { it.key }) { vaccine ->
            val dueDate = birth?.plus(DatePeriod(months = vaccine.monthDue))
            val isDone = doneKeys.containsKey(vaccine.key)
            val isOverdue = !isDone && dueDate != null && dueDate < today

            val statusBg = when {
                isDone -> BebekColors.DiaperBg
                isOverdue -> Color(0xFFFDE3E3)
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val statusFg = when {
                isDone -> BebekColors.Success
                isOverdue -> BebekColors.Danger
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Card(
                Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clickable { scope.launch { repo.setVaccineDone(vaccine.key, !isDone) } },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(statusBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            when {
                                isDone -> "✓"
                                isOverdue -> "!"
                                else -> "•"
                            },
                            fontSize = if (isDone || isOverdue) 20.sp else 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusFg
                        )
                    }
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            vaccine.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        val monthText =
                            if (vaccine.monthDue == 0) "Doğumda" else "${vaccine.monthDue}. ay"
                        val statusText = when {
                            isDone -> "Yapıldı: ${doneKeys[vaccine.key]}"
                            isOverdue -> "Gecikti · plan: $dueDate"
                            dueDate != null -> "Planlanan: $dueDate"
                            else -> monthText
                        }
                        Text(
                            "$monthText · $statusText",
                            style = MaterialTheme.typography.bodySmall,
                            color = statusFg
                        )
                    }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(statusBg)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            when {
                                isDone -> "Tamam"
                                isOverdue -> "Gecikti"
                                else -> "Bekliyor"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusFg
                        )
                    }
                }
            }
        }

        item {
            Text(
                "Karta dokunarak yapıldı olarak işaretleyebilirsin.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}
