package dev.justinsmith.interval.platform

import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSBundle

/**
 * What both sides take from iOS: Apple Health is the health store, the speech synthesizer the voice, AVAudio the
 * tones, its alternate icons the app icon's choice. The voice and the tones share one [Ducker], which turns
 * other apps' sound down under both. The Live Activities are a [LiveActivityRelay] the app points
 * at Swift's once it starts (`WidgetFeed.kt`).
 */
fun corePlatformModule(): Module = module {
    // Made on first use, on the main thread, as the voice and the tones are.
    val ducker by lazy { Ducker(IosAudioFocus()) }
    includes(
        sharedCorePlatformModule(
            appInfo = { IosAppInfo() },
            sharer = { IosSharer() },
            health = { HealthKitStore() },
            speaker = { IosSpeaker(ducker) },
            tones = { DuckingTonePlayer(IosTonePlayer(), ducker) },
            appIcons = { IosAppIconSwitcher() },
            notifications = { IosNotificationCheck() },
        ),
    )
    single { LiveActivityRelay() }
    single<LiveActivities> { get<LiveActivityRelay>() }
}

/** The bundle's short version string: `MARKETING_VERSION` in the Xcode project. */
private class IosAppInfo : AppInfo {
    override val version: String? =
        NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String
}
