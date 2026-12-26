@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.lift.programs

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.justinsmith.interval.ui.Window
import dev.justinsmith.interval.ui.runUiTest
import dev.justinsmith.interval.ui.scrollToText
import dev.justinsmith.interval.ui.setThemedContent
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.Followed
import dev.justinsmith.lift.domain.Gear
import dev.justinsmith.lift.domain.LiftSession
import dev.justinsmith.lift.domain.PerceivedEffort
import dev.justinsmith.lift.domain.Program
import dev.justinsmith.lift.domain.ProgramId
import dev.justinsmith.lift.domain.ProgramKey
import dev.justinsmith.lift.domain.SetLog
import dev.justinsmith.lift.domain.Side
import dev.justinsmith.lift.domain.program
import dev.justinsmith.lift.domain.programProgress
import dev.justinsmith.lift.domain.programRecap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Program page over fixed state: the map, the days done, and the end of a program. Following it again over
 * the real ViewModel is lift-nav's `ProgramProgressFlowTest`.
 */
class ProgramProgressScreenTest {
    private val goblets: Program = program(ProgramId.GobletSquatRow)

    /** Day [day] of Goblet squat and row, every set done: 3 goblet squats, then 3 rows a side. */
    private fun dayDone(day: Int, program: ProgramKey = goblets.key): LiftSession {
        val at = day * 1_000L
        val sets = List(3) { SetLog.of(it + 1L, BuiltInExercise.GobletSquat, 16.0, 10, null, at) } +
            Side.entries.flatMap { side -> List(3) { SetLog.of(it + 4L, BuiltInExercise.Row, 16.0, 10, side, at) } }
        return LiftSession("s$day", at, at + 1, "Goblet squat and row", sets, program, day = day)
    }

    private fun state(vararg days: Int, followed: Followed = Followed(goblets, 0)): ProgramProgressUiState {
        val sessions = days.map { dayDone(it, followed.program.key) }.sortedByDescending { it.startedAtEpochMillis }
        val progress = programProgress(followed, sessions)
        return ProgramProgressUiState(
            progress,
            progress.done.map {
                DoneRow(
                    it,
                    if (it.session ==
                        null
                    ) {
                        ""
                    } else {
                        "Mon"
                    },
                )
            },
            programRecap(progress, Gear(bells = listOf(16.0)), restSeconds = 60),
        )
    }

    @Test
    fun `in progress the page maps the days done and next and lists each day done`() = runUiTest {
        setThemedContent(dark = true) { ProgramProgressScreen(state(1, 2), ProgramProgressActions()) }
        onNodeWithText("2").assertIsDisplayed()
        onNodeWithText("6").assertIsDisplayed()
        onNodeWithText("Start day 3").assertIsDisplayed()
        onNodeWithContentDescription("Day 1: done").assertIsDisplayed()
        onNodeWithContentDescription("Day 3: next").assertIsDisplayed()
        onNodeWithContentDescription("Day 8: to come").assertIsDisplayed()
        onNodeWithText("Day 2").assertIsDisplayed()
        onAllNodesWithText("Mon · 9 of 9 sets").assertCountEquals(2)
        onNodeWithText("Follow again").assertDoesNotExist()
    }

    @Test
    fun `a day done says how hard it felt once that was said`() = runUiTest {
        val shown = state(1, 2).let { st ->
            st.copy(
                rows = st.rows.map { row ->
                    val session = row.day.session?.takeIf { row.day.number == 2 }
                    if (session ==
                        null
                    ) {
                        row
                    } else {
                        row.copy(day = row.day.copy(session = session.copy(effort = PerceivedEffort.VeryHard)))
                    }
                },
            )
        }
        setThemedContent(dark = true) { ProgramProgressScreen(shown, ProgramProgressActions()) }
        onNodeWithText("Mon · 9 of 9 sets · Very hard").assertExists()
        onAllNodesWithText("Mon · 9 of 9 sets").assertCountEquals(1)
    }

    @Test
    fun `a done day opens its session and a deleted one reads as not logged`() = runUiTest {
        val opened = mutableListOf<String>()
        setThemedContent(dark = true) {
            ProgramProgressScreen(state(1, 3), ProgramProgressActions(onOpenSession = { opened += it }))
        }
        onNodeWithContentDescription("Day 2: not logged").assertIsDisplayed()
        onNodeWithText("Day 3").performClick()
        assertEquals(listOf("s3"), opened)
    }

    @Test
    fun `a copy's days before show done with nothing to open`() = runUiTest {
        val copy = goblets.copy(key = ProgramKey.Custom("c"), name = "Goblet squat and row (yours)")
        setThemedContent(dark = true) {
            ProgramProgressScreen(state(3, followed = Followed(copy, 0, daysBefore = 2)), ProgramProgressActions())
        }
        onNodeWithText("Days 1 to 2").assertIsDisplayed()
        onNodeWithText("Done before the copy").assertIsDisplayed()
        onNodeWithContentDescription("Day 1: done before").assertIsDisplayed()
        onNodeWithContentDescription("Day 3: done").assertIsDisplayed()
        onNodeWithText("Day 3").assertIsDisplayed()
    }

    @Test
    fun `the next day shows its lifts and starts from the page`() = runUiTest {
        var started = 0
        setThemedContent(dark = true) {
            ProgramProgressScreen(state(), ProgramProgressActions(onStart = { started++ }))
        }
        onNodeWithText("Up next · Day 1").assertIsDisplayed()
        onNodeWithText("Goblet squat").assertIsDisplayed()
        onNodeWithText("Start day 1").performClick()
        assertEquals(1, started)
    }

    @Test
    fun `with a session in progress the page goes back to it`() = runUiTest {
        setThemedContent(dark = true) {
            ProgramProgressScreen(state(1).copy(inProgress = true), ProgramProgressActions())
        }
        onNodeWithText("Resume session").assertIsDisplayed()
        onNodeWithText("Start day 2").assertDoesNotExist()
    }

    @Test
    fun `finished the page sums the program and offers Follow again`() = runUiTest {
        val chosen = mutableListOf<String>()
        setThemedContent(dark = true) {
            ProgramProgressScreen(
                state(1, 2, 3, 4, 5, 6, 7, 8),
                ProgramProgressActions(onFollowAgain = { chosen += "again" }, onPickAnother = { chosen += "another" }),
            )
        }
        onNodeWithText("Finished").assertIsDisplayed()
        onNodeWithText("8").assertIsDisplayed()
        onNodeWithText("Reps").assertIsDisplayed()
        onNodeWithText("720").assertIsDisplayed()
        onNodeWithText("Moved").assertIsDisplayed()
        scrollToText("Next cycle")
        scrollToText("Follow again")
        onNodeWithText("Follow again").performClick()
        scrollToText("Pick another program")
        onNodeWithText("Pick another program").performClick()
        assertEquals(listOf("again", "another"), chosen)
    }

    @Test
    fun `on a tablet the next day sits beside the map`() = runUiTest(Window.Tablet) {
        setThemedContent(dark = true) { ProgramProgressScreen(state(1), ProgramProgressActions()) }
        val week = onNodeWithText("Week 1").getBoundsInRoot()
        val next = onNodeWithText("Up next · Day 2").getBoundsInRoot()
        assertTrue(next.left >= week.right || next.right <= week.left, "the next day should sit beside the map")
    }
}
