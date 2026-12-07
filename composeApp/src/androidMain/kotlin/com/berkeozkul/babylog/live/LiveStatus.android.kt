package com.berkeozkul.babylog.live

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.berkeozkul.babylog.MainActivity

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
            if (action in LiveBackground.ACTIONS) PendingIntent.getBroadcast(
                ctx, req, Intent(ctx, LiveActionReceiver::class.java).putExtra(LiveActionReceiver.EXTRA, action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ) else PendingIntent.getActivity(
                ctx, req, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_ACTION, action)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        ).build()
        fun hm(ms: Long) = java.text.SimpleDateFormat("HH:mm", java.util.Locale("tr")).format(java.util.Date(ms))
        val now = System.currentTimeMillis()
        val elapsedMin = ((state.pausedElapsedMs ?: (now - state.startEpochMs)) / 60_000).toInt().coerceAtLeast(0)
        val elapsed = "${elapsedMin / 60}:${(elapsedMin % 60).toString().padStart(2, '0')}"
        val since = "${hm(state.startEpochMs)}'${if (state.kind == LiveState.Kind.SLEEP) "ten" else "den"} beri"
        val title: String
        val text: String
        val actions: List<Notification.Action>
        when (state.kind) {
            LiveState.Kind.AWAKE -> {
                title = "Uyanık · $elapsed"
                text = listOfNotNull(since, state.windowStart?.let { "Uyku penceresi $it – ${state.windowEnd}" }).joinToString(" · ")
                actions = listOf(action("Uyudu", "sleep", 1), action("Emzirme", "nurse", 2))
            }
            LiveState.Kind.SLEEP -> {
                title = "Uyuyor · $elapsed"
                text = listOfNotNull(since, state.note).joinToString(" · ")
                actions = listOf(action("Uyandı", "wake", 3), action("Başlangıcı düzelt", "edit_sleep", 4))
            }
            LiveState.Kind.NURSE -> {
                val other = if (state.side == "Sol") "Sağ" else "Sol"
                title = "Emzirme · $elapsed"
                text = listOfNotNull(state.side?.let { "${it.uppercase(java.util.Locale("tr"))} aktif" }, if (state.pausedElapsedMs != null) "Duraklatıldı" else since).joinToString(" · ")
                actions = listOf(
                    action(other, if (other == "Sol") "nurse_left" else "nurse_right", 5),
                    action(if (state.pausedElapsedMs != null) "Devam" else "Duraklat", "nurse_pause", 6),
                    action("Bitir", "nurse_end", 7),
                )
            }
        }
        // İlerleme: uyanıkken pencere sonuna, uykuda ortalama süreye göre
        val progressEnd = state.windowEndMs
        val progress = progressEnd?.takeIf { it > state.startEpochMs }?.let {
            (((now - state.startEpochMs).toDouble() / (it - state.startEpochMs)) * 100).toInt().coerceIn(0, 100)
        }
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(com.berkeozkul.babylog.R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setSubText(state.babyName)
            .setColor(0xFF3A594A.toInt())
            .setShowWhen(false)
            .apply { if (progress != null) setProgress(100, progress, false) }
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
actual val IS_IOS: Boolean = false
