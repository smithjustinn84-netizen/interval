package dev.justinsmith.interval.platform

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import org.koin.core.module.Module

/**
 * What both sides take from Android (Health Connect, the text-to-speech engine, the tones' audio tracks, the
 * launcher's aliases an app icon is picked by, the app's battery setting and whether it may notify), over the application's [context]
 * (any context is narrowed to it). The voice and the tones share one [Ducker], which turns other apps' sound down
 * under both.
 */
fun corePlatformModule(context: Context): Module = context.applicationContext.let { app ->
    // Made on first use, on the main thread, as the voice and the tones are.
    val ducker by lazy { Ducker(AndroidAudioFocus(app)) }
    sharedCorePlatformModule(
        appInfo = { AndroidAppInfo(app) },
        sharer = { AndroidSharer(app) },
        health = { HealthConnectStore(app) },
        speaker = { AndroidSpeaker(app, ducker) },
        tones = { DuckingTonePlayer(AndroidTonePlayer(), ducker) },
        appIcons = { AndroidAppIconSwitcher(app) },
        battery = { AndroidBatteryCheck(app) },
        notifications = { AndroidNotificationCheck(app) },
    )
}

/** The `versionName` of the installed package: `versionName` in `apps/androidApp/module.yaml`. */
private class AndroidAppInfo(context: Context) : AppInfo {
    override val version: String? = runCatching {
        val manager = context.packageManager
        val name = context.packageName
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.getPackageInfo(name, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            manager.getPackageInfo(name, 0)
        }.versionName
    }.getOrNull()
}
