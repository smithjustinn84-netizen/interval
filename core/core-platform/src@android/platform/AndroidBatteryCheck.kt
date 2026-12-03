package dev.justinsmith.interval.platform

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import co.touchlab.kermit.Logger

/**
 * The app's battery setting as Android tells it: restricted when the system says the app's background work is
 * (from Android 9), unrestricted when it is left out of battery optimization, else optimized. A maker's own
 * killer on top of these (a list of sleeping apps, an autostart switch) can't be read; unrestricted is the setting
 * they honour. Changing it is the user's, on the app's page in the system's settings: the app holds no
 * permission to ask for the exemption, which Play keeps to a few kinds of app.
 */
class AndroidBatteryCheck(context: Context) : BatteryCheck {
    private val log = Logger.withTag("AndroidBatteryCheck")
    private val app = context.applicationContext

    override fun read(): BatteryUse? = runCatching {
        val restricted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            app.getSystemService(ActivityManager::class.java).isBackgroundRestricted
        val exempt = app.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(app.packageName)
        when {
            restricted -> BatteryUse.Restricted
            exempt -> BatteryUse.Unrestricted
            else -> BatteryUse.Optimized
        }
    }.getOrNull()

    override fun openSettings() {
        val page = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(page) }.onFailure { log.w(it) { "No settings page for the app" } }
    }
}
