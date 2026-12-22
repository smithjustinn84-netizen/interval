package dev.justinsmith.interval.platform

/**
 * Reads whether the system lets the app show notifications and opens the system's page where that is changed. The
 * app asks once (`AskToShowNotifications`) and never again by itself, so after a no Settings says they are off and
 * leads there. Injected, so tests say which it is.
 */
interface NotificationCheck {
    /** Whether notifications may show as it stands now. Waited for, as iOS answers in a callback. */
    suspend fun allowed(): Boolean

    /** Opens the system's page for the app's notifications. */
    fun openSettings()
}

/** The check of a platform that needs no leave to notify: the desktop. */
object NotificationsAllowed : NotificationCheck {
    override suspend fun allowed(): Boolean = true

    override fun openSettings() = Unit
}
