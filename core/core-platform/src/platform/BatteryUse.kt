package dev.justinsmith.interval.platform

/**
 * How the system holds the app once it leaves the screen, as Android's battery setting for an app has it:
 * [Unrestricted], left to run; [Optimized], the setting every install starts on, which Android itself leaves a
 * running timer's service alone under but some makers' phones (Samsung, Xiaomi, OnePlus among them) stop one
 * anyway; [Restricted], where the system stops the app's work in the background, a timer's with it.
 */
enum class BatteryUse { Unrestricted, Optimized, Restricted }

/**
 * Reads the app's [BatteryUse] and opens the system's page where it is changed. The app asks for no exemption
 * itself: the setting is the user's, shown them with what it means for a timer with the screen off. Injected, so
 * tests say which it is.
 */
interface BatteryCheck {
    /** The setting as it stands now; null where the platform has none (iOS, the desktop), and no row is shown. */
    fun read(): BatteryUse?

    /** Opens the system's settings for the app, where its battery use is set. */
    fun openSettings()
}

/** The check of a platform with no such setting. */
object NoBatteryCheck : BatteryCheck {
    override fun read(): BatteryUse? = null

    override fun openSettings() = Unit
}
