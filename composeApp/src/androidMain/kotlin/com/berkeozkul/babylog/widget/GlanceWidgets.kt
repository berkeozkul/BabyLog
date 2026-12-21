package com.berkeozkul.babylog.widget

import android.content.Context
import android.os.Build
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.berkeozkul.babylog.AppGraph
import com.berkeozkul.babylog.MainActivity
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.ui.AccentStore
import com.berkeozkul.babylog.ui.AppAccent
import com.berkeozkul.babylog.ui.formatMinutes
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/*
 * Glance widget'ları: Bugün, Hızlı kayıt (ActionCallback + Geri al) ve Süt stoğu.
 * Renk: Android 12+ Material You dinamik renk; daha eskilerde kullanıcının seçtiği aksan.
 */

private suspend fun accentOf(repo: Repository): AppAccent =
    repo.getSetting(AccentStore.KEY)?.let { v -> AppAccent.entries.firstOrNull { it.name == v } } ?: AppAccent.Green

private fun accentColors(a: AppAccent) = ColorProviders(
    light = lightColorScheme(primary = a.primary, onPrimary = a.onPrimary, primaryContainer = a.primaryContainer, onPrimaryContainer = a.onPrimaryContainer,
        surface = Color(0xFFFBFCFB), onSurface = Color(0xFF1A1C1B), surfaceVariant = a.primaryContainer, onSurfaceVariant = a.onPrimaryContainer),
    dark = darkColorScheme(primary = a.primaryContainer, onPrimary = a.onPrimaryContainer, primaryContainer = a.onPrimaryContainer, onPrimaryContainer = a.primaryContainer,
        surface = Color(0xFF151918), onSurface = Color(0xFFE2E5E3), surfaceVariant = Color(0xFF24302D), onSurfaceVariant = Color(0xFFC8D0CD)),
)

@Composable
private fun Themed(accent: AppAccent, content: @Composable () -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) GlanceTheme(content = content)
    else GlanceTheme(colors = accentColors(accent), content = content)
}

private fun minutesSince(at: String): Int = runCatching {
    val tz = TimeZone.currentSystemDefault()
    ((Repository.now().toInstant(tz) - LocalDateTime.parse(at).toInstant(tz)).inWholeMinutes).toInt().coerceAtLeast(0)
}.getOrDefault(0)

private fun sleepingOf(events: List<Event>): Event? =
    events.lastOrNull { it.type == "SLEEP" || it.type == "WAKE" }?.takeIf { it.type == "SLEEP" && it.detail == null }

private val openApp get() = actionStartActivity<MainActivity>()

/** Glance widget'larını yeniler (BebekWidgetProvider.updateAll da bunu çağırır). */
suspend fun refreshGlance(context: Context) {
    runCatching { TodayGlance().updateAll(context) }
    runCatching { QuickGlance().updateAll(context) }
    runCatching { MilkGlance().updateAll(context) }
    runCatching { EmergencyGlance().updateAll(context) }
}

// ---------- Bugün ----------
class TodayGlance : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = AppGraph.repository(context)
        val accent = accentOf(repo)
        val name = repo.baby().first()?.name.orEmpty()
        val ev = repo.eventsSince(Repository.today().toString())
        val sleeping = sleepingOf(ev)
        val feeds = ev.count { it.type == "FEED" || it.type == "NURSE" || it.type == "BOTTLE" || it.type == "FOOD" }
        val diapers = ev.count { it.type == "DIAPER" || it.type == "PEE" || it.type == "POOP" }
        val last = ev.lastOrNull()
        provideContent {
            Themed(accent) {
                Column(GlanceModifier.fillMaxSize().background(GlanceTheme.colors.surface).cornerRadius(20.dp).padding(14.dp).clickable(openApp)) {
                    Text(if (name.isBlank()) "Bugün" else "$name · bugün", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp))
                    Text(
                        if (sleeping != null) "Uyuyor · ${formatMinutes(minutesSince(sleeping.at))}" else last?.let { "Son kayıt ${it.at.drop(11).take(5)}" } ?: "Henüz kayıt yok",
                        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier.padding(top = 2.dp),
                    )
                    Spacer(GlanceModifier.height(10.dp))
                    Row(GlanceModifier.fillMaxWidth()) {
                        Stat("Beslenme", "$feeds", GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(8.dp))
                        Stat("Bez", "$diapers", GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(8.dp))
                        Stat("Kayıt", "${ev.size}", GlanceModifier.defaultWeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: GlanceModifier) {
    Column(modifier.background(GlanceTheme.colors.primaryContainer).cornerRadius(12.dp).padding(10.dp)) {
        Text(value, style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 18.sp, fontWeight = FontWeight.Bold))
        Text(label, style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 12.sp))
    }
}

class TodayGlanceReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = TodayGlance() }

// ---------- Hızlı kayıt ----------
private const val UNDO_KEY = "sync_widget_undo_id"
private val TypeKey = ActionParameters.Key<String>("type")

class QuickGlance : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = AppGraph.repository(context)
        val accent = accentOf(repo)
        val sleeping = sleepingOf(repo.eventsSince(Repository.today().toString()))
        val undoId = repo.getSetting(UNDO_KEY)?.toLongOrNull()
        provideContent {
            Themed(accent) {
                Column(GlanceModifier.fillMaxSize().background(GlanceTheme.colors.surface).cornerRadius(20.dp).padding(12.dp)) {
                    Row(GlanceModifier.fillMaxWidth()) {
                        QuickBtn(if (sleeping != null) "Uyandı" else "Uyudu", "SLEEP", GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(8.dp))
                        QuickBtn("Mama", "FEED", GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(8.dp))
                        QuickBtn("Bez", "DIAPER", GlanceModifier.defaultWeight())
                    }
                    if (undoId != null) {
                        Spacer(GlanceModifier.height(8.dp))
                        Box(
                            GlanceModifier.fillMaxWidth().cornerRadius(12.dp).background(GlanceTheme.colors.surfaceVariant).padding(8.dp)
                                .clickable(actionRunCallback<UndoAction>()),
                            contentAlignment = Alignment.Center,
                        ) { Text("Kaydedildi · Geri al", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Medium)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickBtn(label: String, type: String, modifier: GlanceModifier) {
    Box(
        modifier.height(52.dp).cornerRadius(14.dp).background(GlanceTheme.colors.primary)
            .clickable(actionRunCallback<QuickAddAction>(actionParametersOf(TypeKey to type))),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = TextStyle(color = GlanceTheme.colors.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)) }
}

class QuickAddAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = AppGraph.repository(context)
        val type = parameters[TypeKey] ?: return
        val id: Long = when (type) {
            "SLEEP" -> {
                val s = sleepingOf(repo.eventsSince(Repository.today().toString()))
                if (s == null) repo.addEventReturningId("SLEEP", null)
                else {
                    val m = minutesSince(s.at).coerceAtLeast(1)
                    repo.updateEventDetail(s.id, formatMinutes(m))
                    repo.addEventReturningId("WAKE", "Uyku: ${formatMinutes(m)}")
                }
            }
            else -> repo.addEventReturningId(type, null)
        }
        repo.setSetting(UNDO_KEY, "$id")
        BebekWidgetProvider.updateAll(context)
    }
}

class UndoAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = AppGraph.repository(context)
        repo.getSetting(UNDO_KEY)?.toLongOrNull()?.let { repo.deleteEvent(it) }
        repo.setSetting(UNDO_KEY, "")
        BebekWidgetProvider.updateAll(context)
    }
}

class QuickGlanceReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = QuickGlance() }

// ---------- Süt stoğu ----------
class MilkGlance : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = AppGraph.repository(context)
        val accent = accentOf(repo)
        val bags = repo.milkBags().first()
        val total = bags.sumOf { it.ml }
        val freezer = bags.count { it.location == "FREEZER" }
        provideContent {
            Themed(accent) {
                Column(GlanceModifier.fillMaxSize().background(GlanceTheme.colors.primaryContainer).cornerRadius(20.dp).padding(14.dp).clickable(openApp)) {
                    Text("Süt stoğu", style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 13.sp))
                    Text("$total ml", style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 24.sp, fontWeight = FontWeight.Bold))
                    Text("${bags.size} poşet · $freezer dondurucuda", style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 12.sp))
                }
            }
        }
    }
}

class MilkGlanceReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = MilkGlance() }

// ---------- Acil durum kartı ----------
// Android telefonlarda kilit ekranına widget konamaz; ana ekran widget'ı olarak sunulur.
class EmergencyGlance : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = AppGraph.repository(context)
        val accent = accentOf(repo)
        val name = repo.babies().first().firstOrNull()?.name.orEmpty()
        val blood = repo.getSetting("emergency_blood").orEmpty()
        val allergy = repo.getSetting("emergency_allergy").orEmpty()
        val parent = repo.getSetting("emergency_parent").orEmpty()
        val phone = repo.getSetting("emergency_parent_phone").orEmpty()
        provideContent {
            Themed(accent) {
                Column(GlanceModifier.fillMaxSize().background(GlanceTheme.colors.surface).cornerRadius(20.dp).padding(14.dp).clickable(openApp)) {
                    Text("ACİL DURUM", style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                    Text(name.ifBlank { "Bebek" } + if (blood.isNotBlank()) " · $blood" else "", style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold))
                    Text("Alerji: " + allergy.ifBlank { "girilmedi" }, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp), maxLines = 2)
                    if (phone.isNotBlank()) Text("${parent.ifBlank { "Ebeveyn" }}: $phone", style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                }
            }
        }
    }
}

class EmergencyGlanceReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = EmergencyGlance() }
