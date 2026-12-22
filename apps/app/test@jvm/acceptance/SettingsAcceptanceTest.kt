package dev.justinsmith.interval.acceptance

import dev.justinsmith.interval.fakes.FakeStorage
import kotlin.test.Test

/** `journeys/settings.xml`: change a cue and the theme, see both kept, then put the theme back. */
class SettingsAcceptanceTest {
    @Test
    fun `settings opens from every tab and the timer and back returns to where it was opened`() = acceptanceScenario {
        openSettings()
        goBack()
        seeTodayTab()

        openTab("Train")
        seeStrength()
        openSettings()
        goBack()
        seeStrength()

        pickPillar("Conditioning")
        seeConditioning()
        openSettings()
        goBack()
        seeConditioning()

        openTimerFromPresets()
        openSettings()
        goBack()
        seeTimer()
        leaveTimer()

        openTab("Log")
        seeLogTab()
        openSettings()
        goBack()
        seeLogTab()
    }

    @Test
    fun `settings shows the plan's goal and reminder and changes them on the plan`() = acceptanceScenario {
        openSettings()
        seeGoalInSettings(null)
        seeReminderInSettings(null)

        openPlanFromSettings()
        raiseWeeklyGoal()
        seeWeeklyGoal(3)
        remindAt("18:00")
        goBack()

        seeGoalInSettings(3)
        seeReminderInSettings("18:00")
    }

    @Test
    fun `settings says how the system holds the app off screen and leads to where it is changed`() =
        acceptanceScenario {
            batteryUseIs("Optimized")
            openSettings()
            seeBatteryUse("Optimized. If a timer ever stops with the screen off, set this to Unrestricted")
            openBatterySettings()
            seeSystemSettingsOpened()
        }

    @Test
    fun `settings says while notifications are off and leads to where they are turned on`() = acceptanceScenario {
        notificationsAre(on = false)
        openSettings()
        seeNotificationsOff()
        openNotificationSettings()
        seeNotificationSettingsOpened()
        goBack()

        notificationsAre(on = true)
        openSettings()
        seeNoNotificationsRow()
    }

    @Test
    fun `the app icon picked in settings is the one put on the home screen`() = acceptanceScenario {
        openSettings()
        seeAppIcon("Kettlebell")
        pickAppIcon("Ring")
        seeAppIcon("Ring")
        pickAppIcon("Kettlebell")
        seeAppIcon("Kettlebell")
    }

    @Test
    fun `a cue and the theme changed in settings are kept after a restart`() {
        val storage = FakeStorage()
        acceptanceScenario(storage = storage) {
            openSettings()
            seeVoice(on = true)
            seeTheme("Dark")
            toggleVoice()
            seeVoice(on = false)
            pickTheme("Light")
            seeTheme("Light")
            // The theme is down the page, its title bar and Back scrolled away above it.
            pressSystemBack()
            seeTodayTab()
        }
        acceptanceScenario(storage = storage) {
            openSettings()
            seeVoice(on = false)
            seeTheme("Light")
            toggleVoice()
            pickTheme("Dark")
            pressSystemBack()
            seeTodayTab()
        }
        acceptanceScenario(storage = storage) {
            openSettings()
            seeVoice(on = true)
            seeTheme("Dark")
        }
    }
}
