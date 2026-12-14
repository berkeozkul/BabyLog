package com.berkeozkul.babylog.notify

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.launch

private const val CHANNEL_ID = "babylog"
private const val ALARM_CHANNEL_ID = "babylog_feed_alarm"

actual class Notifier(private val context: Context) {

    init {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "BabyLog Hatırlatmaları",
                NotificationManager.IMPORTANCE_HIGH
            )
        )
        manager.createNotificationChannel(
            NotificationChannel(ALARM_CHANNEL_ID, "Beslenme alarmı", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(
                    android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM),
                    android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
            }
        )
    }

    actual fun requestPermission() {
        if (Build.VERSION.SDK_INT >= 33 && context is Activity &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            context.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
    }

    private fun pendingIntent(id: String, title: String? = null, body: String? = null, category: String? = null, payload: String? = null): PendingIntent {
        val intent = Intent(context, NotificationReceiver::class.java)
            .setAction("com.berkeozkul.babylog.NOTIFY_$id")
            .putExtra("id", id)
            .putExtra("title", title)
            .putExtra("body", body)
            .putExtra("category", category)
            .putExtra("payload", payload)
        return PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    actual fun schedule(id: String, title: String, body: String, atEpochMillis: Long, category: String?, payload: String?) {
        if (atEpochMillis <= System.currentTimeMillis()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(id, title, body, category, payload)
        val exactOk = Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()
        if (category == NotifyCategory.FEED_ALARM && exactOk) {
            // Saat simgesi görünen gerçek alarm; Doze'da bile tam zamanında.
            val show = PendingIntent.getActivity(
                context, 7, context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent(),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(atEpochMillis, show), pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atEpochMillis, pi)
        }
    }

    actual fun cancel(id: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(pendingIntent(id))
    }
}

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id") ?: return
        val title = intent.getStringExtra("title") ?: return
        val body = intent.getStringExtra("body") ?: ""
        val category = intent.getStringExtra("category")
        val payload = intent.getStringExtra("payload")
        val actions = NotifyCategory.buttons(category).mapIndexed { i, b ->
            val action = Intent(context, NotificationActionReceiver::class.java)
                .setAction("com.berkeozkul.babylog.NOTIFY_ACTION_${id}_${b.id}")
                .putExtras(intent)
                .putExtra("button", b.id)
            Notification.Action.Builder(
                null, b.title,
                PendingIntent.getBroadcast(context, id.hashCode() * 31 + i, action, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            ).build()
        }

        val isAlarm = category == NotifyCategory.FEED_ALARM
        val notification = Notification.Builder(context, if (isAlarm) ALARM_CHANNEL_ID else CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .apply { if (isAlarm) setCategory(Notification.CATEGORY_ALARM) }
            .apply { actions.forEach { addAction(it) } }
            .build().also { if (isAlarm) it.flags = it.flags or Notification.FLAG_INSISTENT }

        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            manager.notify(id.hashCode(), notification)
        }
    }
}

/** Bildirim düğmeleri (Uyuttum / 15 dk sonra, Verildi / Ertele): uygulamayı açmadan çalışır. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id") ?: return
        val button = intent.getStringExtra("button") ?: return
        val category = intent.getStringExtra("category")
        val payload = intent.getStringExtra("payload")
        context.getSystemService(NotificationManager::class.java)?.cancel(id.hashCode())
        if (button == "snooze") {
            Notifier(context).schedule(
                id, intent.getStringExtra("title") ?: return, intent.getStringExtra("body") ?: "",
                System.currentTimeMillis() + NotifyCategory.SNOOZE_MS, category, payload,
            )
            return
        }
        if (com.berkeozkul.babylog.live.LiveStatus.appContext == null) com.berkeozkul.babylog.live.LiveStatus.appContext = context.applicationContext
        val pending = goAsync()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default).launch {
            try {
                NotifyCategory.handle(com.berkeozkul.babylog.AppGraph.repository(context), category, button, payload)
                runCatching { com.berkeozkul.babylog.widget.BebekWidgetProvider.updateAll(context) }
            } finally { pending.finish() }
        }
    }
}
