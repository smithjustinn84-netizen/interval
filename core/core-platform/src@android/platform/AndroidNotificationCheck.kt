package dev.justinsmith.interval.platform

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import co.touchlab.kermit.Logger

/**
 * Whether Android shows the app's notifications: off until the permission is given (Android 13 and up), and off
 * wherever the user turned them off for the app. A single channel turned off is theirs to have, and isn't read.
 */
class AndroidNotificationCheck(context: Context) : NotificationCheck {
    private val log = Logger.withTag("AndroidNotificationCheck")
    private val app = context.applicationContext

    override suspend fun allowed(): Boolean =
        app.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    override fun openSettings() {
        val page = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, app.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(page) }.onFailure { log.w(it) { "No notification settings for the app" } }
    }
}
