package com.bebektakip.app.live

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.bebektakip.app.MainActivity

actual object LiveStatus {
    private const val CHANNEL = "live_status"
    private const val ID = 4201
    var appContext: Context? = null

    actual fun update(state: LiveState?) {
        val ctx = appContext ?: return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (state == null) { nm.cancel(ID); return }
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Canlı durum", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Uyanıklık, uyku ve emzirme süresini kilit ekranında gösterir"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(false)
            },
        )
        fun action(label: String, action: String, req: Int) = Notification.Action.Builder(
            null, label,
            PendingIntent.getActivity(
                ctx, req, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_ACTION, action)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        ).build()
        val (title, text, actions) = when (state.kind) {
            LiveState.Kind.AWAKE -> Triple(
                "${state.babyName} · uyanık",
                state.windowStart?.let { "Uyku penceresi $it – ${state.windowEnd}" } ?: "Uyanık",
                listOf(action("Uyudu", "sleep", 1)),
            )
            LiveState.Kind.SLEEP -> Triple("${state.babyName} · uyuyor", "Uyku sürüyor", listOf(action("Uyandı", "wake", 2)))
            LiveState.Kind.NURSE -> Triple(
                "${state.babyName} · emzirme",
                state.side?.let { "$it taraf aktif" } ?: "Emzirme sürüyor",
                listOf(action("Bitir", "nurse_end", 3)),
            )
        }
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setWhen(state.startEpochMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_STATUS)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .apply { actions.forEach { addAction(it) } }
            .build()
        runCatching { nm.notify(ID, n) }
    }
}
