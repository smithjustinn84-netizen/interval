@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.lift.session

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import dev.justinsmith.interval.ui.Celebration
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.RecordingHaptics
import dev.justinsmith.interval.ui.WithHaptics
import dev.justinsmith.interval.ui.runUiTest
import dev.justinsmith.interval.ui.setThemedContent
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.CustomExercise
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.Focus
import dev.justinsmith.lift.domain.LiftSession
import dev.justinsmith.lift.domain.Measure
import dev.justinsmith.lift.domain.RestState
import dev.justinsmith.lift.domain.SetLog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The session screen over fixed state: the rest's band at the foot, and the next lift's figure on its card. */
class SessionScreenTest {
    private val free = SessionUiState(free = true)

    @Test
    fun `a rest counts down in a band just over Log set while the numbers stay where they are`() = runUiTest {
        var clocks by mutableStateOf(SessionClocks(elapsed = "1:40", sinceLast = "0:10"))
        setThemedContent(dark = true) { SessionScreen(free, { clocks }, SessionActions()) }
        onNodeWithText("Since last set").assertIsDisplayed()
        val moved = onNodeWithText("Moved").getUnclippedBoundsInRoot()

        clocks = clocks.copy(rest = RestState(90, 80, 0.11f))
        waitForIdle()
        // One clock for a rest, the band's: the count since the set gives way, and its place is kept.
        onNodeWithText("Since last set").assertDoesNotExist()
        assertEquals(moved, onNodeWithText("Moved").getUnclippedBoundsInRoot())
        val rest = onNodeWithText("Rest").assertIsDisplayed().getUnclippedBoundsInRoot()
        onNodeWithText("1:20").assertIsDisplayed()
        onNodeWithText("Skip").assertIsDisplayed()
        val log = onNodeWithText("Log set").assertIsDisplayed().getUnclippedBoundsInRoot()
        val next = onNodeWithText("Next set").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(rest.top > next.bottom && log.top >= rest.bottom, "the band between the card and Log set")
    }

    @Test
    fun `a rest says the set it leads to under its clock once the set's card is scrolled away`() = runUiTest {
        val clocks = SessionClocks(elapsed = "1:40", sinceLast = "0:10", rest = RestState(90, 80, 0.11f))
        val sets = (1L..20L).map { SetLog.of(it, BuiltInExercise.GobletSquat, 16.0, 10, null, 0) }
        val long = free.copy(session = LiftSession("s", 0, null, "Squats", sets))
        setThemedContent(dark = true) { SessionScreen(long, { clocks }, SessionActions()) }
        onNodeWithText("Next set").assertIsDisplayed()
        onNodeWithText("Next:", substring = true).assertDoesNotExist()
        onNode(hasScrollAction()).performTouchInput { swipeUp() }
        waitForIdle()
        val next = onNodeWithText("Next: Two-hand swing · 16 kg × 10").assertIsDisplayed().getUnclippedBoundsInRoot()
        val clock = onNodeWithText("1:20").getUnclippedBoundsInRoot()
        val log = onNodeWithText("Log set").getUnclippedBoundsInRoot()
        assertTrue(next.top >= clock.bottom && log.top >= next.bottom, "Next between the clock and Log set")
    }

    @Test
    fun `a rest after the day's last set leads to nothing`() = runUiTest {
        val clocks = SessionClocks(elapsed = "1:40", sinceLast = "0:10", rest = RestState(90, 80, 0.11f))
        setThemedContent(dark = true) { SessionScreen(SessionUiState(dayDone = true), { clocks }, SessionActions()) }
        onNodeWithText("1:20").assertIsDisplayed()
        onNodeWithText("Next:", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the last seconds of a rest tick under the thumb`() = runUiTest {
        val haptics = RecordingHaptics()
        var clocks by mutableStateOf(
            SessionClocks(elapsed = "1:40", sinceLast = "0:10", rest = RestState(90, 4, 0.95f)),
        )
        setThemedContent(dark = true) { WithHaptics(haptics) { SessionScreen(free, { clocks }, SessionActions()) } }
        onNodeWithText("0:04").assertIsDisplayed()
        assertTrue(haptics.performed.isEmpty())
        for (left in 3 downTo 1) {
            clocks = SessionClocks(elapsed = "1:40", sinceLast = "0:10", rest = RestState(90, left, 1f - left / 90f))
            waitForIdle()
        }
        onNodeWithText("0:01").assertIsDisplayed()
        assertEquals(List(3) { HapticFeedbackType.SegmentTick }, haptics.performed)
    }

    @Test
    fun `a record set logged while the screen is up lands with two beats and the figure raises the bell`() = runUiTest {
        val haptics = RecordingHaptics()
        val open = LiftSession("s", 0, null, "Swings", emptyList())
        var state by mutableStateOf(free.copy(session = open))
        setThemedContent(dark = true) {
            WithHaptics(haptics) { SessionScreen(state, { SessionClocks() }, SessionActions()) }
        }
        onNodeWithText("Record").assertDoesNotExist()
        onNode(figure("Raising the bell")).assertDoesNotExist()
        mainClock.autoAdvance = false
        val set = SetLog.of(1, BuiltInExercise.TwoHandSwing, 24.0, 10, null, 0)
        state = state.copy(session = open.copy(sets = listOf(set)), recordSetIds = setOf(1), latestRecord = set)
        mainClock.advanceTimeBy(Motion.ENTER_MILLIS + Motion.RECORD_BEAT_GAP_MILLIS + Motion.CONTENT_MILLIS)
        onNodeWithText("Record").assertExists()
        assertEquals(listOf(HapticFeedbackType.LongPress, HapticFeedbackType.Confirm), haptics.performed)
        // The figure is still up with the bell: its gesture outlasts the tag's landing.
        onNode(figure("Raising the bell")).assertExists()
        mainClock.advanceTimeBy(Celebration.MILLIS.toLong())
        onNode(figure("Raising the bell")).assertDoesNotExist()
    }

    @Test
    fun `a record standing as the screen opens is tagged without a beat`() = runUiTest {
        val haptics = RecordingHaptics()
        val set = SetLog.of(1, BuiltInExercise.TwoHandSwing, 24.0, 10, null, 0)
        val state = free.copy(
            session = LiftSession("s", 0, null, "Swings", listOf(set)),
            recordSetIds = setOf(1),
            latestRecord = set,
        )
        setThemedContent(dark = true) {
            WithHaptics(haptics) { SessionScreen(state, { SessionClocks() }, SessionActions()) }
        }
        mainClock.advanceTimeBy(Motion.ENTER_MILLIS + Motion.RECORD_BEAT_GAP_MILLIS)
        onNodeWithText("Record").assertExists()
        assertTrue(haptics.performed.isEmpty(), "beat ${haptics.performed}")
        onNode(figure("Raising the bell")).assertDoesNotExist()
    }

    private fun figure(doing: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, doing)

    @Test
    fun `with no rest running the band is gone`() = runUiTest {
        val clocks = SessionClocks(elapsed = "1:40", sinceLast = "0:10")
        setThemedContent(dark = true) { SessionScreen(free, { clocks }, SessionActions()) }
        onNodeWithText("Since last set").assertIsDisplayed()
        onNodeWithText("Rest").assertDoesNotExist()
    }

    @Test
    fun `the Next set card shows a figure doing a built-in lift and none for one of the user's own`() = runUiTest {
        setThemedContent(dark = true) { SessionScreen(free, { SessionClocks() }, SessionActions()) }
        onNodeWithContentDescription("A figure doing Two-hand swing").assertIsDisplayed()
    }

    @Test
    fun `an exercise of the user's own has no figure on the card`() = runUiTest {
        val plank = CustomExercise("e1", "Copenhagen plank", Equipment.Bodyweight, Measure.Time, true, Focus.Core)
        val state = free.copy(draft = SetDraft(exercise = plank))
        setThemedContent(dark = true) { SessionScreen(state, { SessionClocks() }, SessionActions()) }
        onNodeWithText("Copenhagen plank").assertIsDisplayed()
        onNodeWithContentDescription("A figure doing", substring = true).assertDoesNotExist()
    }

    @Test
    fun `with the system's text at twice the size no word on the session breaks inside itself`() = runUiTest {
        val state = free.copy(
            draft = SetDraft(exercise = BuiltInExercise.TwoHandSwing, bellKg = 24.0),
            ownsBells = true,
            bells = listOf(16.0, 24.0),
        )
        val clocks = SessionClocks(elapsed = "14:32", sinceLast = "0:38", rest = RestState(90, 52, 0.42f))
        setThemedContent(dark = true) {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                SessionScreen(state, { clocks }, SessionActions())
            }
        }
        // "Finis / h" and "Two-ha / nd swing" were each a word squeezed narrower than itself.
        listOf("Finish", "Two-hand swing", "How to", "Change").forEach { words ->
            val layout = textLayout(words)
            val shown = layout.getLineEnd(layout.lineCount - 1, visibleEnd = true)
            assertEquals(words.length, shown, "\"$words\" is shown whole, not cut after ${words.take(shown)}")
            for (line in 0 until layout.lineCount - 1) {
                val end = layout.getLineEnd(line)
                assertTrue(words[end - 1] == ' ' || words[end] == ' ', "\"$words\" breaks between words")
            }
        }
    }

    @Test
    fun `with the system's text at twice the size the next set stands whole over the rest`() = runUiTest {
        val state = free.copy(
            draft = SetDraft(exercise = BuiltInExercise.GobletSquat, bellKg = 24.0),
            ownsBells = true,
            bells = listOf(16.0, 24.0),
        )
        val clocks = SessionClocks(elapsed = "14:32", sinceLast = "0:38", rest = RestState(90, 52, 0.42f))
        setThemedContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                SessionScreen(state, { clocks }, SessionActions())
            }
        }
        val rest = onNodeWithText("Rest").fetchSemanticsNode().boundsInRoot.top
        listOf("Goblet squat", "24 kg", "× 10").forEach { words ->
            val node = onNodeWithText(words).assertIsDisplayed().fetchSemanticsNode()
            val bottom = node.positionInRoot.y + node.size.height
            assertTrue(bottom <= rest, "\"$words\" ends at $bottom, over the rest at $rest")
        }
    }

    private fun DesktopComposeUiTest.textLayout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        onNodeWithText(text).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }
}
