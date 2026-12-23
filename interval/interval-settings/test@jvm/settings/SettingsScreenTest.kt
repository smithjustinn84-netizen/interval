@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.interval.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import dev.justinsmith.interval.model.AppSettings
import dev.justinsmith.interval.model.BodySettings
import dev.justinsmith.interval.model.CueSettings
import dev.justinsmith.interval.model.ThemeMode
import dev.justinsmith.interval.platform.AppIcon
import dev.justinsmith.interval.platform.BatteryUse
import dev.justinsmith.interval.platform.HealthStatus
import dev.justinsmith.interval.platform.NearbySensor
import dev.justinsmith.interval.platform.SensorStatus
import dev.justinsmith.interval.timer.Effort
import dev.justinsmith.interval.timer.WeightUnit
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.Window
import dev.justinsmith.interval.ui.runUiTest
import dev.justinsmith.interval.ui.scrollToText
import dev.justinsmith.interval.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val defaults = SettingsUiState(
    cues = CueSettings(vibrate = false),
    prepSeconds = 10,
    app = AppSettings(theme = ThemeMode.Dark),
)

/** Calorie estimates turned off: no weight. */
private val caloriesOff = defaults.copy(app = defaults.app.copy(body = BodySettings(weightKg = null)))

class SettingsScreenTest {
    private val calls = mutableListOf<Any>()

    @Composable
    private fun Screen(
        state: SettingsUiState = defaults,
        inPane: Boolean = false,
        sensor: SensorStatus = SensorStatus.Unavailable,
        choices: List<NearbySensor> = emptyList(),
        appIcon: AppIcon? = null,
        iconClosesApp: Boolean = false,
        battery: BatteryUse? = null,
        notificationsOff: Boolean = false,
    ) {
        SettingsScreen(
            state = state,
            onBack = { calls += "back" },
            onToggle = { calls += it },
            onStepPrep = { calls += "step $it" },
            onSetPrep = { calls += "set $it" },
            onToggleKeepScreenOn = { calls += "keep screen on" },
            onSetTheme = { calls += it },
            onShowAbout = { calls += "about" },
            inPane = inPane,
            appIcon = AppIconRow(appIcon, iconClosesApp, onPick = { calls += it }),
            battery = BatteryRow(battery, onOpen = { calls += "battery" }),
            notifications = NotificationsRow(notificationsOff, onOpen = { calls += "notifications" }),
            onShowPlan = { calls += "plan" },
            onShowSetup = { calls += "set up" },
            onSetWeight = { calls += "weight $it" },
            onSetWeightUnit = { calls += it },
            onClearWeight = { calls += "clear weight" },
            onUseHealthWeight = { calls += "use health weight" },
            onSetEffort = { calls += it },
            onExport = { calls += "export" },
            onClearLog = { calls += "clear" },
            onConnectHealth = { calls += "connect health" },
            onDisconnectHealth = { calls += "disconnect health" },
            onInstallHealth = { calls += "install health" },
            sensor = SensorRow(
                sensor,
                onPair = { calls += "pair" },
                onForget = { calls += "forget" },
                choices = choices,
                onChoose = { calls += "choose ${it?.name}" },
            ),
        )
    }

    @Test
    fun `the health group shows only where there is a store and connects or disconnects it`() = runUiTest {
        var state by mutableStateOf(defaults)
        setThemedContent { Screen(state) }
        // Its place is under the body's card: nothing there without a store.
        scrollToText("Appearance")
        onNodeWithText("Health Connect").assertDoesNotExist()

        state = defaults.copy(health = HealthStatus.Disconnected)
        scrollToText("Health Connect")
        onNodeWithText("Health Connect").assertIsOff()
        onNodeWithText("Health Connect").performClick()

        state = defaults.copy(health = HealthStatus.Connected)
        onNodeWithText("Health Connect").assertIsOn()
        onNodeWithText("Finished workouts and strength sessions are saved there").assertExists()
        onNodeWithText("Health Connect").performClick()

        state = defaults.copy(health = HealthStatus.NotInstalled)
        onNodeWithText("Health Connect").performClick()
        assertEquals(listOf<Any>("connect health", "disconnect health", "install health"), calls)
    }

    @Test
    fun `the health store and the sensor sit under the body's settings`() = runUiTest {
        setThemedContent { Screen(defaults.copy(health = HealthStatus.Connected), sensor = SensorStatus.Unpaired) }
        scrollToText("Pair a sensor")
        fun top(text: String) = onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top
        val effort = top("Effort")
        val store = top("Health Connect")
        val sensor = top("Pair a sensor")
        assertTrue(
            effort < store && store < sensor,
            "Effort, then the store, then the sensor: $effort, $store, $sensor",
        )
    }

    @Test
    fun `the sensor's row pairs one and its Forget forgets a paired one`() = runUiTest {
        var sensor by mutableStateOf<SensorStatus>(SensorStatus.Unavailable)
        setThemedContent { Screen(sensor = sensor) }
        scrollToText("Appearance")
        onNodeWithText("Pair a sensor").assertDoesNotExist()

        sensor = SensorStatus.Unpaired
        scrollToText("Pair a sensor")
        onNodeWithText("Pair a sensor").performClick()

        sensor = SensorStatus.Paired("Polar Sense 1A2B3C4D")
        // The row itself goes nowhere: only its Forget forgets.
        onNode(hasText("Polar Sense 1A2B3C4D")).performClick()
        assertEquals(listOf<Any>("pair"), calls)
        onNodeWithText("Forget").performClick()
        assertEquals(listOf<Any>("pair", "forget"), calls)
    }

    @Test
    fun `with two sensors nearby a sheet asks which and hands on the one tapped`() = runUiTest {
        val choices = listOf(NearbySensor("1", "Polar Sense 1A2B3C4D"), NearbySensor("2", "Polar H10 5E6F7A8B"))
        setThemedContent { Screen(sensor = SensorStatus.Unpaired, choices = choices) }
        // A tap while the sheet still rises reaches nothing, so let it settle open first: on a slow machine the
        // tap otherwise came during the rise, was lost, and the choice never came.
        mainClock.advanceTimeBy(Motion.ENTER_MILLIS.toLong())

        onNodeWithText("Which sensor?").assertExists()
        onNodeWithText("Polar H10 5E6F7A8B").assertExists()
        onNodeWithText("Polar Sense 1A2B3C4D").performClick()

        // The choice is heard once the sheet is away, which the test's clock runs to.
        waitForIdle()
        assertEquals(listOf<Any>("choose Polar Sense 1A2B3C4D"), calls)
    }

    @Test
    fun `a sensor with a class on it is forgotten only once that is confirmed`() = runUiTest {
        setThemedContent { Screen(sensor = SensorStatus.Recording("Polar H10 1A2B3C4D", sinceEpochMillis = 1)) }
        scrollToText("Polar H10 1A2B3C4D")

        onNodeWithText("Forget").performClick()
        onNodeWithText("Forget the sensor?").assertExists()
        onNodeWithText("Cancel").performClick()
        assertEquals(emptyList<Any>(), calls)

        onNodeWithText("Forget").performClick()
        onNode(hasText("Forget") and hasAnyAncestor(isDialog())).performClick()
        onNodeWithText("Forget the sensor?").assertDoesNotExist()
        assertEquals(listOf<Any>("forget"), calls)
    }

    @Test
    fun `the plan's goal and reminder show as they stand and both lead to the plan`() = runUiTest {
        var state by mutableStateOf(defaults)
        setThemedContent { Screen(state) }
        scrollToText("Weekly goal")
        onNode(hasText("Weekly goal") and hasText("Off")).assertExists()
        onNode(hasText("Reminder") and hasText("Off")).assertExists()

        state = defaults.copy(app = defaults.app.copy(weeklyGoal = 4), reminderTime = "6:15 PM")
        onNode(hasText("Weekly goal") and hasText("4")).performScrollTo().performClick()
        onNode(hasText("Reminder") and hasText("6:15 PM")).performScrollTo().performClick()
        assertEquals(listOf<Any>("plan", "plan"), calls)
    }

    @Test
    fun `set up is a row under the plan's and opens it`() = runUiTest {
        setThemedContent { Screen() }
        scrollToText("Set up")
        onNode(hasText("Set up") and hasText("Your sport, its days, your bells and how long a session is"))
            .performScrollTo()
            .performClick()
        assertEquals(listOf<Any>("set up"), calls)
    }

    @Test
    fun `full screen on a tablet the groups sit side by side`() = runUiTest(Window.TabletPortrait) {
        setThemedContent { Screen() }
        val workout = onNodeWithText("Workout and cues").fetchSemanticsNode().boundsInRoot
        val body = onNodeWithText("Body and heart rate").fetchSemanticsNode().boundsInRoot
        assertTrue(body.left > workout.right, "Body beside Workout: $workout, $body")
    }

    @Test
    fun `beside the timer the groups stay in one column`() = runUiTest(Window.TabletPortrait) {
        setThemedContent { Screen(inPane = true) }
        val workout = onNodeWithText("Workout and cues").fetchSemanticsNode().boundsInRoot
        val body = onNodeWithText("Body and heart rate").fetchSemanticsNode().boundsInRoot
        assertEquals(workout.left, body.left)
        assertTrue(body.top > workout.bottom, "Body under Workout: $workout, $body")
    }

    @Test
    fun `clearing the log asks first`() = runUiTest {
        setThemedContent { Screen() }
        scrollToText("Clear the log")
        onNodeWithText("Clear the log").performClick()
        onNodeWithText("Clear the log?").assertExists()
        onNodeWithText("Every finished workout is removed. This can't be undone.").assertExists()
        onNodeWithText("Cancel").performClick()
        assertEquals(emptyList<Any>(), calls)

        onNodeWithText("Clear the log").performClick()
        onNodeWithText("Clear").performClick()
        waitForIdle()
        assertEquals(listOf<Any>("clear"), calls)
        onNodeWithText("Clear the log?").assertDoesNotExist()
    }

    @Test
    fun `the export row asks for the export and the about row opens about`() = runUiTest {
        setThemedContent { Screen() }
        scrollToText("Export")
        onNodeWithText("Export").performClick()
        scrollToText("About Interval")
        // The page's foot, not a group: no heading over it.
        onNodeWithText("About").assertDoesNotExist()
        onNodeWithText("About Interval").performClick()
        assertEquals(listOf<Any>("export", "about"), calls)
    }

    @Test
    fun `switches show their state and report toggles`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Sound cues").assertIsOn()
        onNodeWithText("Vibrate").assertIsOff()
        onNodeWithText("Sound cues").performClick()
        onNodeWithText("Voice").performClick()
        onNodeWithText("Halfway alert").performClick()
        onNodeWithText("Vibrate").performClick()
        onNodeWithText("Keep screen on").performClick()
        assertEquals(
            listOf<Any>(CueToggle.Sound, CueToggle.Voice, CueToggle.Halfway, CueToggle.Vibrate, "keep screen on"),
            calls,
        )
    }

    @Test
    fun `halfway dims while sound and voice are both off`() = runUiTest {
        var cues by mutableStateOf(CueSettings(sound = false, voice = false))
        setThemedContent { Screen(defaults.copy(cues = cues)) }
        onNodeWithText("Halfway alert").assertIsNotEnabled().assertIsOff()
        onNodeWithText("Turn on sound or voice to hear it").assertExists()
        onNodeWithText("Halfway alert").performClick()
        assertEquals(emptyList(), calls)
        cues = cues.copy(voice = true)
        onNodeWithText("Halfway alert").assertIsEnabled().assertIsOn()
    }

    @Test
    fun `a line warns when every cue is off`() = runUiTest {
        val warning = "Workouts will run without any cues"
        var cues by mutableStateOf(CueSettings(sound = false, voice = false, vibrate = false))
        setThemedContent { Screen(defaults.copy(cues = cues)) }
        onNodeWithText(warning).assertExists()
        cues = cues.copy(vibrate = true)
        onAllNodesWithText(warning).assertCountEquals(0)
    }

    @Test
    fun `the theme picker shows and changes the theme`() = runUiTest {
        setThemedContent { Screen() }
        scrollToText("Theme")
        onNodeWithText("Dark").assertIsSelected()
        onNodeWithText("Light").performScrollTo().performClick()
        assertEquals(listOf<Any>(ThemeMode.Light), calls)
    }

    @Test
    fun `the battery row says what the setting means for a timer and opens the system's page`() = runUiTest {
        setThemedContent { Screen(battery = BatteryUse.Optimized) }
        scrollToText("Battery use")
        onNodeWithText("Optimized. If a timer ever stops with the screen off, set this to Unrestricted")
            .assertExists()
        onNodeWithText("Battery use").performScrollTo().performClick()
        assertEquals(listOf<Any>("battery"), calls)
    }

    @Test
    fun `a restricted app is told its timers stop`() = runUiTest {
        setThemedContent { Screen(battery = BatteryUse.Restricted) }
        scrollToText("Battery use")
        onNodeWithText("Restricted. Timers stop with the screen off: set this to Unrestricted").assertExists()
    }

    @Test
    fun `no battery row is shown where the platform has no such setting`() = runUiTest {
        setThemedContent { Screen() }
        onAllNodesWithText("Battery use").assertCountEquals(0)
    }

    @Test
    fun `while notifications are off a row says what is missed and opens the system's page`() = runUiTest {
        setThemedContent { Screen(notificationsOff = true) }
        scrollToText("Notifications")
        onNodeWithText("Off. Timers still run, but their alerts and the plan’s reminders don’t show").assertExists()
        onNodeWithText("Notifications").performScrollTo().performClick()
        assertEquals(listOf<Any>("notifications"), calls)
    }

    @Test
    fun `no notifications row is shown while they are on`() = runUiTest {
        setThemedContent { Screen() }
        onAllNodesWithText("Notifications").assertCountEquals(0)
    }

    @Test
    fun `the app icon picker shows the icon worn and picks another`() = runUiTest {
        setThemedContent { Screen(appIcon = AppIcon.Kettlebell) }
        scrollToText("App icon")
        onNodeWithText("Kettlebell").assertIsSelected()
        onNodeWithText("Ring").assertIsNotSelected()
        onAllNodesWithText("Interval closes to change its icon").assertCountEquals(0)
        onNodeWithText("Ring").performScrollTo().performClick()
        assertEquals(listOf<Any>(AppIcon.Ring), calls)
    }

    @Test
    fun `a finger dragged across an icon's card leans it and picks nothing`() = runUiTest {
        setThemedContent { Screen(appIcon = AppIcon.Kettlebell) }
        scrollToText("App icon")
        onNodeWithText("Ring").performScrollTo().performTouchInput {
            down(center)
            moveTo(topRight)
            moveTo(bottomLeft)
            cancel()
        }
        waitForIdle()
        assertEquals(emptyList<Any>(), calls)
        onNodeWithText("Kettlebell").assertIsSelected()
    }

    @Test
    fun `where the app closes to change its icon the pick is asked about first`() = runUiTest {
        setThemedContent { Screen(appIcon = AppIcon.Kettlebell, iconClosesApp = true) }
        scrollToText("App icon")
        // Said on the card before anything is picked, and asked again as one is.
        onNodeWithText("Interval closes to change its icon").assertExists()
        onNodeWithText("Ring").performScrollTo().performClick()
        onNodeWithText("Change the app icon?").assertExists()
        onNodeWithText("Cancel").performClick()
        assertEquals(emptyList<Any>(), calls)

        onNodeWithText("Ring").performScrollTo().performClick()
        onNodeWithText("Change").performClick()
        waitForIdle()
        assertEquals(listOf<Any>(AppIcon.Ring), calls)
        onAllNodesWithText("Change the app icon?").assertCountEquals(0)
    }

    @Test
    fun `no app icon is offered where the platform has one`() = runUiTest {
        setThemedContent { Screen() }
        scrollToText("Theme")
        onAllNodesWithText("App icon").assertCountEquals(0)
        onAllNodesWithText("Kettlebell").assertCountEquals(0)
    }

    @Test
    fun `each picker's options are named by what they choose`() = runUiTest {
        setThemedContent { Screen() }
        val group = SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)
        scrollToText("Effort")
        onNode(hasContentDescription("Effort") and group).assertExists()
        scrollToText("Theme")
        onNode(hasContentDescription("Theme") and group).assertExists()
    }

    @Test
    fun `get ready opens its sheet`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Countdown before the first round").performClick()
        onNodeWithContentDescription("More get ready time").performClick()
        onNodeWithText("0:45").performClick()
        assertEquals(listOf<Any>("step 1", "set 45"), calls)
    }

    @Test
    fun `full screen it goes back, beside the timer it closes`() = runUiTest {
        var inPane by mutableStateOf(false)
        setThemedContent { Screen(inPane = inPane) }
        onNodeWithContentDescription("Back").performClick()
        onNodeWithContentDescription("Close settings").assertDoesNotExist()

        inPane = true
        onNodeWithContentDescription("Back").assertDoesNotExist()
        onNodeWithContentDescription("Close settings").performClick()
        assertEquals(listOf<Any>("back", "back"), calls)
    }

    @Test
    fun `the weight starts at the default`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("${WeightUnit.Kg.default} kg").performScrollTo().assertExists()
    }

    @Test
    fun `with calories off the row asks for a weight and Done sets the default`() = runUiTest {
        setThemedContent { Screen(caloriesOff) }
        onNodeWithText("Set it to see calorie estimates").performScrollTo().performClick()
        onNodeWithText("Turn off calorie estimates").assertDoesNotExist()
        onNodeWithText("Done").performClick()
        assertEquals(listOf<Any>("weight ${WeightUnit.Kg.default}"), calls)
    }

    @Test
    fun `the weight sheet steps switches unit and clears`() = runUiTest {
        val state = defaults.copy(app = defaults.app.copy(body = BodySettings(weightKg = 80.0)))
        setThemedContent { Screen(state) }
        onNodeWithText("80 kg").performScrollTo().performClick()
        onNodeWithContentDescription("More weight").performClick()
        onNodeWithText("lb").performClick()
        onNodeWithText("Turn off calorie estimates").performClick()
        assertEquals(listOf<Any>("weight 81", WeightUnit.Lb, "clear weight"), calls)
    }

    @Test
    fun `the weight sheet offers Health Connect's weight and says when it is the one set`() = runUiTest {
        val body = BodySettings(weightKg = 80.0)
        var state by mutableStateOf(defaults.copy(app = defaults.app.copy(body = body)))
        setThemedContent { Screen(state) }
        onNodeWithText("80 kg").performScrollTo().performClick()
        onNodeWithText("Use Health Connect's", substring = true).assertDoesNotExist()

        state = state.copy(healthWeightKg = 82.0)
        onNodeWithText("Use Health Connect's: 82 kg").performClick()
        assertEquals(listOf<Any>("use health weight"), calls)

        state = state.copy(app = state.app.copy(body = BodySettings(weightKg = 82.0)))
        onNodeWithText("Use Health Connect's", substring = true).assertDoesNotExist()
        onNodeWithText("From Health Connect: 82 kg").assertIsNotEnabled()
    }

    @Test
    fun `the weight unit picker switches between kilograms and pounds`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Kilograms").performScrollTo().assertIsSelected()
        onNodeWithText("Pounds").performClick()
        assertEquals(listOf<Any>(WeightUnit.Lb), calls)
    }

    @Test
    fun `the effort picker shows and changes the effort`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Hard").performScrollTo().assertIsSelected()
        onNodeWithText("Easy").performClick()
        assertEquals(listOf<Any>(Effort.Easy), calls)
    }

    @Test
    fun `setting a first weight does not move the sheet's buttons`() = runUiTest {
        var state by mutableStateOf(caloriesOff)
        setThemedContent {
            SettingsScreen(
                state = state,
                onBack = {},
                onToggle = {},
                onStepPrep = {},
                onSetPrep = {},
                onToggleKeepScreenOn = {},
                onSetTheme = {},
                onShowAbout = {},
                onSetWeight = { kg ->
                    calls += "weight $kg"
                    state = state.copy(app = state.app.copy(body = BodySettings(weightKg = kg.toDouble())))
                },
            )
        }
        onNodeWithText("Set it to see calorie estimates").performScrollTo().performClick()
        onNodeWithContentDescription("More weight").performClick()
        onNodeWithText("Turn off calorie estimates").assertDoesNotExist()
        onNodeWithText("Done").performClick()
        assertEquals(listOf<Any>("weight 71"), calls)
    }
}
