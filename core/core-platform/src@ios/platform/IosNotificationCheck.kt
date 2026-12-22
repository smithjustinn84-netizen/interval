package dev.justinsmith.interval.platform

import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenNotificationSettingsURLString
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.coroutines.resume

/**
 * Whether iOS shows the app's notifications: only a refusal counts as off. Before the app has asked, the system's
 * page has no switch for them to turn on.
 */
class IosNotificationCheck : NotificationCheck {
    override suspend fun allowed(): Boolean = suspendCancellableCoroutine { answer ->
        UNUserNotificationCenter.currentNotificationCenter().getNotificationSettingsWithCompletionHandler { settings ->
            answer.resume(settings?.authorizationStatus != UNAuthorizationStatusDenied)
        }
    }

    override fun openSettings() {
        val page = NSURL.URLWithString(UIApplicationOpenNotificationSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(page, options = emptyMap<Any?, Any>(), completionHandler = null)
    }
}
