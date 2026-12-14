package com.berkeozkul.babylog.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.berkeozkul.babylog.AppGraph
import com.berkeozkul.babylog.MainActivity
import com.berkeozkul.babylog.R
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.ui.formatMinutes
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.minus
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/**
 * Ana ekran widget'ı: durum özeti + tek dokunuş kayıt.
 * Uygulamayla aynı Repository örneğini kullandığı için (AppGraph),
 * widget'tan eklenen kayıt açık uygulamaya anında yansır.
 */
class BebekWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_SLEEP = "com.berkeozkul.babylog.widget.SLEEP_TOGGLE"
        const val ACTION_FEED = "com.berkeozkul.babylog.widget.ADD_FEED"
        const val ACTION_DIAPER = "com.berkeozkul.babylog.widget.ADD_DIAPER"
        const val ACTION_NURSE = "com.berkeozkul.babylog.widget.ADD_NURSE"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, BebekWidgetProvider::class.java)
            )
            ids.forEach { manager.updateAppWidget(it, buildViews(context)) }
            @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
            kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.Default) { refreshGlance(context.applicationContext) }
        }

        private fun todayEvents(repo: Repository): List<Event> = runBlocking {
            repo.eventsSince(Repository.today().toString())
        }

        private fun sleepingEvent(events: List<Event>): Event? {
            val last = events.lastOrNull { it.type == "SLEEP" || it.type == "WAKE" }
            return last?.takeIf { it.type == "SLEEP" && it.detail == null }
        }

        private fun buildViews(context: Context): RemoteViews {
            val repo = AppGraph.repository(context)
            val events = todayEvents(repo)
            val sleeping = sleepingEvent(events)
            val babyName = runBlocking { repo.baby().first()?.name }.orEmpty()

            val views = RemoteViews(context.packageName, R.layout.widget_bebek)
            views.setTextViewText(R.id.widget_baby_name, if (babyName.isBlank()) "BabyLog" else babyName)

            // Durum satırları
            if (sleeping != null) {
                val mins = runCatching {
                    val tz = TimeZone.currentSystemDefault()
                    val start = LocalDateTime.parse(sleeping.at).toInstant(tz)
                    val now = Repository.now().toInstant(tz)
                    ((now - start).inWholeMinutes).toInt().coerceAtLeast(0)
                }.getOrDefault(0)
                views.setTextViewText(R.id.widget_status_label, "UYUYOR")
                views.setTextViewText(R.id.widget_timer, formatMinutes(mins))
                views.setViewVisibility(R.id.widget_timer, View.VISIBLE)
                views.setTextViewText(R.id.widget_btn_sleep, "Uyandı")
            } else {
                views.setTextViewText(R.id.widget_status_label, "SON KAYIT")
                views.setTextViewText(R.id.widget_timer, "")
                views.setViewVisibility(R.id.widget_timer, View.GONE)
                views.setTextViewText(R.id.widget_btn_sleep, "Uyudu")
            }
            val lastFeed = events.lastOrNull { it.type == "FEED" || it.type == "NURSE" }
            views.setTextViewText(
                R.id.widget_summary,
                if (sleeping != null && lastFeed != null) "Son: ${if (lastFeed.type == "NURSE") "Emzirme" else "Formül"} ${lastFeed.at.substring(11, 16)}"
                else "Zamanlayıcı yok"
            )
            views.setTextViewText(
                R.id.widget_status2,
                if (lastFeed != null) "${if (lastFeed.type == "NURSE") "Emzirme" else "Formül"} · ${lastFeed.at.substring(11, 16)}"
                else "Bugün henüz beslenme kaydı yok"
            )
            fun action(actionName: String, requestCode: Int): PendingIntent =
                PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    Intent(context, BebekWidgetProvider::class.java).setAction(actionName),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

            views.setOnClickPendingIntent(R.id.widget_btn_sleep, action(ACTION_SLEEP, 1))
            views.setOnClickPendingIntent(R.id.widget_btn_feed, action(ACTION_FEED, 2))
            views.setOnClickPendingIntent(R.id.widget_btn_diaper, action(ACTION_DIAPER, 3))
            views.setOnClickPendingIntent(R.id.widget_btn_nurse, action(ACTION_NURSE, 5))

            // Hiç kayıt yoksa boş durum: dokununca hızlı ekle menüsü açılır.
            val empty = events.isEmpty() && runBlocking { repo.eventsSince(Repository.today().minus(kotlinx.datetime.DatePeriod(days = 30)).toString()) }.isEmpty()
            if (empty && sleeping == null) {
                views.setTextViewText(R.id.widget_status_label, "—")
                views.setTextViewText(R.id.widget_summary, "İlk kaydı ekleyin")
                views.setTextViewText(R.id.widget_status2, "İlk kaydı ekleyin")
            }
            // Durum yazısına dokununca uygulama açılsın
            views.setOnClickPendingIntent(
                R.id.widget_status_block,
                PendingIntent.getActivity(
                    context, 4,
                    Intent(context, MainActivity::class.java).apply { if (empty) putExtra(MainActivity.EXTRA_ACTION, "quick") },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            return views
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { appWidgetManager.updateAppWidget(it, buildViews(context)) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val repo = AppGraph.repository(context)
        when (intent.action) {
            ACTION_FEED -> runBlocking { repo.addEvent("FEED", null) }
            ACTION_DIAPER -> runBlocking { repo.addEvent("DIAPER", null) }
            ACTION_NURSE -> runBlocking { repo.addEvent("NURSE", "Hızlı kayıt") }
            ACTION_SLEEP -> runBlocking {
                val sleeping = sleepingEvent(todayEvents(repo))
                if (sleeping == null) {
                    repo.addEvent("SLEEP", null)
                } else {
                    val mins = runCatching {
                        val tz = TimeZone.currentSystemDefault()
                        val start = LocalDateTime.parse(sleeping.at).toInstant(tz)
                        val now = Repository.now().toInstant(tz)
                        ((now - start).inWholeMinutes).toInt().coerceAtLeast(1)
                    }.getOrDefault(1)
                    repo.updateEventDetail(sleeping.id, formatMinutes(mins))
                    repo.addEvent("WAKE", "Uyku: ${formatMinutes(mins)}")
                }
            }
            else -> return
        }
        updateAll(context)
    }
}
