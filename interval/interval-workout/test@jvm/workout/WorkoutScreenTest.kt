@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.interval.workout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Density
import dev.justinsmith.interval.model.PerceivedEffort
import dev.justinsmith.interval.model.SnatchCount
import dev.justinsmith.interval.platform.HeartRate
import dev.justinsmith.interval.platform.LiveHeartRateState
import dev.justinsmith.interval.timer.Activity
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.Phase
import dev.justinsmith.interval.timer.WeekStanding
import dev.justinsmith.interval.timer.WorkoutEngine
import dev.justinsmith.interval.timer.WorkoutState
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.SnatchAsk
import dev.justinsmith.interval.ui.Window
import dev.justinsmith.interval.ui.runUiTest
import dev.justinsmith.interval.ui.setThemedContent
import org.jetbrains.skia.Image
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The engine's states from start to done, as the previews build them. */
private val states: List<WorkoutState> = generateSequence(WorkoutEngine.start(IntervalConfig()).state) { state ->
    if (state.isDone) null else WorkoutEngine.advance(state).state
}.toList()

private val firstWork = states.first { it.phase == Phase.Work }
private val firstRest = states.first { it.phase == Phase.Rest }
private val done = states.last()

/** How far a pixel's blue stands over its red and its green to count as blue: zone 1's, on the workout's ground. */
private const val BLUE_OVER_RED = 0.12f
private const val BLUE_OVER_GREEN = 0.04f

class WorkoutScreenTest {
    private val calls = mutableListOf<String>()

    /** The picture Share picture handed on, as a PNG's bytes. */
    private var picture: ByteArray? = null

    /** The words the summary handed on for the health store, each time they changed. */
    private val healthNotes = mutableListOf<String?>()

    @Composable
    private fun Screen(state: WorkoutUiState) {
        WorkoutScreen(
            state = state,
            onTogglePause = { calls += "toggle pause" },
            onSkip = { calls += "skip" },
            onBack = { calls += "back" },
            onAddTime = { calls += "add time" },
            onRestart = { calls += "restart" },
            onEndEarly = { calls += "end early" },
            onSavePreset = { calls += "save ${it.name}" },
            onExit = { calls += "exit" },
            onShare = { calls += "share $it" },
            onSharePicture = { picture = it },
            reflection = SummaryReflection(
                onEffortChange = { calls += "effort $it" },
                onNoteChange = { calls += "note $it" },
                onDescribeForHealth = { healthNotes += it },
                onCountSnatches = { calls += "snatches ${it?.perSet} at ${it?.bellKg}" },
            ),
        )
    }

    @Test
    fun `a heart rate sensor in use says the zone by name and the last reading once it is lost`() = runUiTest {
        var state by mutableStateOf(firstWork.toUiState(running = true))
        setThemedContent { Screen(state) }
        onNodeWithText("No signal").assertDoesNotExist()

        state = state.copy(liveHeartRate = LiveHeartRateState.Connecting)
        onNodeWithText("Sensor…").assertExists()

        state = state.copy(liveHeartRate = LiveHeartRateState.Reading(bpm = 158), maxHeartRate = 190)
        onNodeWithContentDescription("158 beats per minute, Zone 4, Threshold").assertExists()
        state = state.copy(liveHeartRate = LiveHeartRateState.Reading(bpm = 120))
        onNodeWithContentDescription("120 beats per minute, Zone 2, Aerobic").assertExists()

        state = state.copy(liveHeartRate = LiveHeartRateState.Disconnected)
        onNodeWithText("No signal").assertExists()
        onNodeWithText("Last 120 bpm").assertExists()
    }

    @Test
    fun `a heart read by the sensor rings the dial in its zone's colour`() = runUiTest {
        var state by mutableStateOf(firstWork.toUiState(running = true))
        setThemedContent { Screen(state) }
        assertEquals(0, blueOverTheClock(state.clock), "nothing of the workout's own is blue")

        // Zone 1's blue: the bezel round the band, where no other colour of a work interval is.
        state = state.copy(liveHeartRate = LiveHeartRateState.Reading(bpm = 100), maxHeartRate = 190)
        waitForIdle()
        assertTrue(blueOverTheClock(state.clock) > 0, "the bezel is drawn in the zone's colour")

        state = state.copy(liveHeartRate = LiveHeartRateState.Disconnected)
        waitForIdle()
        assertEquals(0, blueOverTheClock(state.clock), "a sensor lost leaves no bezel")
    }

    /**
     * How many pixels from the top of the screen to the foot of the [clock] are blue: the ring's upper half and all
     * over it, clear of the zone scale under the ring, which has every zone's colour on it.
     */
    private fun ComposeUiTest.blueOverTheClock(clock: String): Int {
        val foot = onNodeWithText(clock).fetchSemanticsNode().boundsInRoot.bottom.toInt()
        val pixels = onRoot().captureToImage().toPixelMap()
        var blue = 0
        for (y in 0 until minOf(foot, pixels.height)) {
            for (x in 0 until pixels.width) {
                val color = pixels[x, y]
                if (color.blue > color.red + BLUE_OVER_RED && color.blue > color.green + BLUE_OVER_GREEN) blue++
            }
        }
        return blue
    }

    @Test
    fun `the summary asks how it was and hands on the effort and the note`() = runUiTest {
        var state by mutableStateOf(done.toUiState(running = false))
        setThemedContent { Screen(state) }
        onNodeWithText("How was it?").assertExists()
        onNodeWithText("Hard").performClick()
        onNode(hasSetTextAction()).performTextInput("Felt strong")
        waitForIdle()
        assertEquals(listOf("effort Hard", "note Felt strong"), calls)

        // The words for the health store follow what the summary holds.
        assertEquals(null, healthNotes.last())
        state = state.copy(effort = PerceivedEffort.Hard, note = "Felt strong")
        waitForIdle()
        assertEquals("Hard · Felt strong", healthNotes.last())
    }

    @Test
    fun `with large text the summary's efforts take two rows and each is picked whole`() = runUiTest {
        setThemedContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                Screen(done.toUiState(running = false))
            }
        }
        onNode(hasText("Done") and isHeading()).assertExists()
        onNodeWithText("Steady").performScrollTo()
        onNodeWithText("All out").performScrollTo().performClick()
        assertEquals(listOf("effort AllOut"), calls)
    }

    @Test
    fun `a summary of snatches asks how many a set and counts them on a step or a bell`() = runUiTest {
        val asked = SnatchAsk(count = null, opensOn = SnatchCount(8, 16.0), bells = listOf(12.0, 16.0, 20.0))
        var state by mutableStateOf(done.toUiState(running = false).copy(snatches = asked))
        setThemedContent { Screen(state) }
        onNodeWithText("About how many snatches a set?").performScrollTo().assertExists()
        onNodeWithText("8 a set").assertExists()
        onNodeWithText("Pick the bell to count them").assertExists()

        onNodeWithText("20 kg").performScrollTo().performClick()
        onNodeWithContentDescription("More snatches").performClick()
        waitForIdle()
        assertEquals(listOf("snatches 8 at 20.0", "snatches 9 at 16.0"), calls)

        state = state.copy(snatches = asked.copy(count = SnatchCount(9, 20.0)))
        onNodeWithText("9 a set").assertExists()
        onNodeWithText("Not counted").performScrollTo().performClick()
        waitForIdle()
        assertEquals("snatches null at null", calls.last())
    }

    @Test
    fun `a summary of a hundred snatches in the day says to look after the hands`() = runUiTest {
        val counted = SnatchAsk(count = SnatchCount(20, 16.0), opensOn = SnatchCount(8, 16.0), bells = listOf(16.0))
        var state by mutableStateOf(done.toUiState(running = false).copy(snatches = counted))
        setThemedContent { Screen(state) }
        onNodeWithText("Look after your hands", substring = true).assertDoesNotExist()

        state = state.copy(handCare = true)
        onNodeWithText("Look after your hands", substring = true).performScrollTo().assertExists()
    }

    @Test
    fun `a summary of anything else asks nothing of snatches`() = runUiTest {
        setThemedContent { Screen(done.toUiState(running = false)) }
        onNodeWithText("How was it?").assertExists()
        onNodeWithText("About how many snatches a set?").assertDoesNotExist()
    }

    @Test
    fun `the summary shares the workout in words`() = runUiTest {
        setThemedContent { Screen(done.toUiState(running = false).copy(elapsedSeconds = 355, calories = 62)) }
        onNodeWithText("Share").performClick()
        onNodeWithText("Share as text").performClick()
        assertEquals(listOf("share Custom · 30s on · 15s off · ×8\n8/8 rounds · 5:55 · 62 kcal"), calls)
    }

    @Test
    fun `the summary shares the workout as a picture of the card it shows`() = runUiTest {
        setThemedContent { Screen(done.toUiState(running = false).copy(elapsedSeconds = 355, calories = 62)) }
        onNodeWithText("Share").performClick()
        onNodeWithContentDescription("The picture that will be shared").assertExists()
        onNodeWithText("Share picture").performClick()
        waitUntil { picture != null }
        val image = Image.makeFromEncoded(checkNotNull(picture))
        assertEquals(1080 to 1350, image.width to image.height)
        assertEquals(emptyList(), calls)
    }

    @Test
    fun `sideways the share sheet keeps both its buttons on screen`() = runUiTest(Window.PhoneSideways) {
        val rich = done.toUiState(running = false, week = WeekStanding(3, goal = 4, streak = 2)).copy(
            elapsedSeconds = 355,
            workSeconds = 240,
            calories = 62,
            heartRateSamples = listOf(112, 138, 156, 172, 164, 148),
            config = IntervalConfig(workSeconds = 15, restSeconds = 15, rounds = 10, activity = Activity.Kettlebell),
        )
        setThemedContent { Screen(rich) }
        onNodeWithText("Share").performClick()
        onNodeWithText("HR").assertIsDisplayed()
        onNodeWithText("Week").assertIsDisplayed()
        // The figure stands where the heart rate does, and is offered once that is off.
        onNodeWithText("Figure").assertDoesNotExist()
        onNodeWithText("HR").performClick()
        onNodeWithText("Figure").assertIsDisplayed()
        onNodeWithText("Pose").assertIsDisplayed()
        onNodeWithText("Share picture").assertIsDisplayed()
        onNodeWithText("Share as text").assertIsDisplayed()
    }

    @Test
    fun `interactive share layer toggles update the preview and still export a 4 to 5 PNG`() = runUiTest {
        val rich = done.toUiState(running = false, week = WeekStanding(3, goal = 4, streak = 2)).copy(
            elapsedSeconds = 355,
            workSeconds = 240,
            heartRateSamples = listOf(112, 138, 156, 172, 164, 148),
            config = IntervalConfig(workSeconds = 15, restSeconds = 15, rounds = 10, activity = Activity.Kettlebell),
        )
        setThemedContent { Screen(rich) }
        onNodeWithText("Share").performClick()
        onNodeWithText("HR").performClick()
        onNodeWithText("Pose").performClick()
        onNodeWithText("Week").performClick()
        onNodeWithText("Figure").performClick()
        onNodeWithText("Pose").assertDoesNotExist()
        onNodeWithText("Share picture").performClick()
        waitUntil { picture != null }
        val image = Image.makeFromEncoded(checkNotNull(picture))
        assertEquals(1080 to 1350, image.width to image.height)
    }

    @Test
    fun `the controls report their actions`() = runUiTest {
        setThemedContent { Screen(firstWork.toUiState(running = true)) }
        onNodeWithText("Work").assertExists()
        onNodeWithText("Pause").performClick()
        onNodeWithContentDescription("Skip to next interval").performClick()
        onNodeWithContentDescription("Back to previous interval").performClick()
        onNodeWithContentDescription("Add ten seconds").performClick()
        assertEquals(listOf("toggle pause", "skip", "back", "add time"), calls)
    }

    @Test
    fun `a change of phase brings the new word in over its ring`() = runUiTest {
        var state by mutableStateOf(firstWork.toUiState(running = true))
        setThemedContent { Screen(state) }
        onNodeWithText("Work").assertExists()
        state = firstRest.toUiState(running = true)
        mainClock.advanceTimeBy(Motion.BURST_MILLIS.toLong() + Motion.CONTENT_MILLIS)
        onNodeWithText("Rest").assertExists()
        onNodeWithText("Work").assertDoesNotExist()
    }

    @Test
    fun `paused, it says so and offers to resume`() = runUiTest {
        setThemedContent { Screen(firstWork.toUiState(running = false)) }
        onNodeWithText("Paused").assertExists()
        onNodeWithText("Tap anywhere to resume").assertExists()
        onNodeWithText("Resume").performClick()
        assertEquals(listOf("toggle pause"), calls)
    }

    @Test
    fun `ending before a round is done saves nothing`() = runUiTest {
        setThemedContent { Screen(firstWork.toUiState(running = true)) }
        onNodeWithContentDescription("End workout").performClick()
        onNodeWithText("No round is finished yet, so nothing is saved.").assertExists()
        onNodeWithText("End workout").performClick()
        waitForIdle()
        assertEquals(listOf("toggle pause", "exit"), calls)
    }

    @Test
    fun `ending after a round keeps what was done`() = runUiTest {
        setThemedContent { Screen(firstRest.toUiState(running = false)) }
        onNodeWithContentDescription("End workout").performClick()
        onNodeWithText("1 of 8 rounds done. What you finished is saved to your log.").assertExists()
        onNodeWithText("End workout").performClick()
        waitForIdle()
        assertEquals(listOf("end early"), calls)
    }

    @Test
    fun `resuming from the end dialog carries on`() = runUiTest {
        val secondRound = states.first { it.phase == Phase.Work && it.round == 2 }
        var running by mutableStateOf(true)
        setThemedContent {
            WorkoutScreen(
                state = secondRound.toUiState(running = running),
                onTogglePause = { running = !running },
                onSkip = {},
                onBack = {},
                onAddTime = {},
                onRestart = {},
                onEndEarly = { calls += "end early" },
                onSavePreset = {},
                onExit = { calls += "exit" },
            )
        }
        onNodeWithContentDescription("End workout").performClick()
        assertFalse(running, "End pauses while it asks")
        onNode(hasText("Resume") and hasAnyAncestor(isDialog())).performClick()
        onNodeWithText("End workout?").assertDoesNotExist()
        assertTrue(running, "Resume carries on")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun `a workout paused before end stays paused when the dialog is dismissed`() = runUiTest {
        val secondRound = states.first { it.phase == Phase.Work && it.round == 2 }
        var running by mutableStateOf(false)
        setThemedContent {
            WorkoutScreen(
                state = secondRound.toUiState(running = running),
                onTogglePause = { running = !running },
                onSkip = {},
                onBack = {},
                onAddTime = {},
                onRestart = {},
                onEndEarly = { calls += "end early" },
                onSavePreset = {},
                onExit = { calls += "exit" },
            )
        }
        onNodeWithContentDescription("End workout").performClick()
        onNode(hasText("Resume") and hasAnyAncestor(isDialog())).assertDoesNotExist()
        onNode(hasText("Keep paused") and hasAnyAncestor(isDialog())).performClick()
        onNodeWithText("End workout?").assertDoesNotExist()
        assertFalse(running, "Paused by hand, it stays paused")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun `the keyboard drives the workout`() = runUiTest {
        setThemedContent { Screen(firstWork.toUiState(running = true)) }
        onNode(isFocused()).performKeyInput {
            pressKey(Key.Spacebar)
            pressKey(Key.DirectionRight)
            pressKey(Key.DirectionLeft)
        }
        assertEquals(listOf("toggle pause", "skip", "back"), calls)
    }

    @Test
    fun `the readout says where the workout is and what comes next`() = runUiTest {
        var state by mutableStateOf(states.first().toUiState(running = true))
        setThemedContent { Screen(state) }
        onNodeWithText("Get ready").assertExists()
        onNodeWithText("Next: work 0:30").assertExists()
        state = firstWork.toUiState(running = true)
        onNodeWithText("Round 1 of 8 · 5:45 left").assertExists()
        onNodeWithText("Next: rest 0:15").assertExists()
        state = firstRest.toUiState(running = true)
        onNodeWithText("Rest").assertExists()
        onNodeWithText("Next: round 2 of 8").assertExists()
        state = states.last { it.phase == Phase.Work }.toUiState(running = true)
        onNodeWithText("Last round — finish strong").assertExists()
    }

    @Test
    fun `a finished workout shows its summary`() = runUiTest {
        setThemedContent { Screen(done.toUiState(running = false)) }
        onNodeWithText("Saved to your log").assertExists()
        onNodeWithText("8/8").assertExists()
        onNodeWithText("Custom · 30s on · 15s off · ×8").assertExists()
        onNodeWithText("Repeat").performClick()
        onNodeWithText("Close").performClick()
        onNodeWithText("Save as preset").performClick()
        // The editor's name field, over the summary's note.
        onAllNodes(hasSetTextAction()).onLast().performTextInput("Classic")
        onNodeWithText("Save").performClick()
        assertEquals(listOf("restart", "exit", "save Classic"), calls)
    }

    @Test
    fun `on a phone the summary's how was it fits above its actions`() = runUiTest(Window.Phone) {
        // The fullest summary: calories, a watch's heart rate and the week's line under the stats.
        setThemedContent {
            Screen(
                done.toUiState(running = false, calories = 64, week = WeekStanding(3, goal = 4, streak = 2))
                    .copy(heartRate = HeartRate(averageBpm = 148, peakBpm = 175)),
            )
        }
        waitForIdle()
        // Where each is laid out, not the part of it on show: a field scrolled under the actions is clipped to nothing.
        val note = onNode(hasSetTextAction()).fetchSemanticsNode().let { it.positionInRoot.y + it.size.height }
        val repeat = onNodeWithText("Repeat").fetchSemanticsNode().positionInRoot.y
        assertTrue(note <= repeat, "the note field ends at $note px, under Repeat at $repeat px")
    }

    @Test
    fun `the summary shows calories only when there is an estimate`() = runUiTest {
        var state by mutableStateOf(done.toUiState(running = false))
        setThemedContent { Screen(state) }
        onNodeWithText("Calories").assertDoesNotExist()
        state = done.toUiState(running = false, calories = 64)
        onNodeWithText("Calories").assertExists()
        onNodeWithText("64").assertExists()
    }

    @Test
    fun `the summary shows a watch's heart rate once it is read`() = runUiTest {
        var state by mutableStateOf(done.toUiState(running = false))
        setThemedContent { Screen(state) }
        onNodeWithText("Average · ", substring = true).assertDoesNotExist()
        state = state.copy(heartRate = HeartRate(averageBpm = 148, peakBpm = 175))
        onNodeWithContentDescription("148 beats per minute", substring = true).assertExists()
        onNodeWithText("Average · 175 peak").assertExists()
    }

    @Test
    fun `the summary says where the week stands`() = runUiTest {
        var state by mutableStateOf(done.toUiState(running = false, week = WeekStanding(3, goal = 4, streak = 0)))
        setThemedContent { Screen(state) }
        onNodeWithText("3 of 4 days this week").assertExists()
        state = done.toUiState(running = false, week = WeekStanding(4, goal = 4, streak = 2))
        onNodeWithText("Goal met this week").assertExists()
        // The streak grew with this workout: its badge arrives a week short and rolls up.
        onNodeWithText("1-week streak").assertExists()
        mainClock.advanceTimeBy(Motion.ENTER_MILLIS + Motion.CONTENT_MILLIS + Motion.EXIT_MILLIS.toLong())
        onNodeWithText("2-week streak").assertExists()
        state = done.toUiState(running = false, week = WeekStanding(3, goal = null, streak = 0))
        onNodeWithText("3 days trained this week").assertExists()
    }

    @Test
    fun `a workout ended early says how far it got`() = runUiTest {
        setThemedContent { Screen(firstRest.toUiState(running = false, ended = true, elapsedSeconds = 50)) }
        onNodeWithText("Ended").assertExists()
        onNodeWithText("0:50").assertExists()
        onNodeWithText("1/8").assertExists()
    }

    @Test
    fun `sideways, the controls move to the rails`() = runUiTest(Window.PhoneSideways) {
        setThemedContent { Screen(firstWork.toUiState(running = true)) }
        onNodeWithContentDescription("End workout").assertExists()
        onNodeWithContentDescription("Skip to next interval").assertExists()
        onNodeWithText("Pause").performClick()
        assertEquals(listOf("toggle pause"), calls)
    }

    @Test
    fun `Escape exits from the workout summary`() = runUiTest {
        setThemedContent { Screen(done.toUiState(running = false)) }
        onNode(isFocused()).performKeyInput { pressKey(Key.Escape) }
        assertEquals(listOf("exit"), calls)
    }
}
