package com.berkeozkul.babylog.notify

import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationAction
import platform.UserNotifications.UNNotificationCategory
import platform.UserNotifications.UNNotificationResponse
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject

/** Bildirim düğmelerine dokunulunca (uygulama açılmadan) çalışır. */
private class NotifyActionDelegate : NSObject(), UNUserNotificationCenterDelegateProtocol {
    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        didReceiveNotificationResponse: UNNotificationResponse,
        withCompletionHandler: () -> Unit,
    ) {
        val request = didReceiveNotificationResponse.notification.request
        val content = request.content
        val button = didReceiveNotificationResponse.actionIdentifier
        val category = content.categoryIdentifier.ifBlank { null }
        val payload = content.userInfo["payload"] as? String
        if (button == "snooze") {
            Notifier().schedule(
                request.identifier, content.title, content.body,
                (NSDate().timeIntervalSince1970 * 1000).toLong() + NotifyCategory.SNOOZE_MS, category, payload,
            )
            withCompletionHandler(); return
        }
        if (NotifyCategory.buttons(category).none { it.id == button }) { withCompletionHandler(); return }
        MainScope().launch {
            runCatching { NotifyCategory.handle(com.berkeozkul.babylog.repository, category, button, payload) }
            withCompletionHandler()
        }
    }
}

private object NotifySetup {
    private var delegate: NotifyActionDelegate? = null
    fun ensure(center: UNUserNotificationCenter) {
        if (delegate != null) return
        delegate = NotifyActionDelegate().also { center.delegate = it }
        center.setNotificationCategories(
            listOf(NotifyCategory.WAKE_WINDOW, NotifyCategory.MED, NotifyCategory.FEED, NotifyCategory.FEED_ALARM).map { cat ->
                UNNotificationCategory.categoryWithIdentifier(
                    cat,
                    NotifyCategory.buttons(cat).map { UNNotificationAction.actionWithIdentifier(it.id, it.title, 0u) },
                    emptyList<String>(),
                    0u,
                )
            }.toSet(),
        )
    }
}

actual class Notifier {
    private val center = UNUserNotificationCenter.currentNotificationCenter()

    init { NotifySetup.ensure(center) }

    actual fun requestPermission() {
        if (com.berkeozkul.babylog.DemoArgs.seed != null) return // CI screenshot mode
        center.requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
        ) { _, _ -> }
    }

    actual fun schedule(id: String, title: String, body: String, atEpochMillis: Long, category: String?, payload: String?) {
        val nowMillis = (NSDate().timeIntervalSince1970 * 1000).toLong()
        val intervalSeconds = (atEpochMillis - nowMillis) / 1000.0
        if (intervalSeconds <= 1.0) return

        val content = UNMutableNotificationContent().apply {
            setTitle(title)
            setBody(body)
            setSound(UNNotificationSound.defaultSound)
            if (category != null) setCategoryIdentifier(category)
            if (payload != null) setUserInfo(mapOf<Any?, Any?>("payload" to payload))
        }
        val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(
            timeInterval = intervalSeconds,
            repeats = false
        )
        val request = UNNotificationRequest.requestWithIdentifier(id, content, trigger)
        center.addNotificationRequest(request, withCompletionHandler = null)
    }

    actual fun cancel(id: String) {
        center.removePendingNotificationRequestsWithIdentifiers(listOf(id))
    }
}
