@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.lift.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import dev.justinsmith.interval.ui.runUiTest
import dev.justinsmith.interval.ui.setThemedContent
import dev.justinsmith.lift.domain.Block
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.Program
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.domain.ProgramKey
import kotlin.test.Test

class ProgramDayLiftsTest {
    private val lifts = listOf(
        BuiltInExercise.Press,
        BuiltInExercise.Row,
        BuiltInExercise.GobletSquat,
        BuiltInExercise.TwoHandSwing,
        BuiltInExercise.Plank,
    )

    @Test
    fun `a day of four lifts names them all at a glance`() =
        shows(lifts.take(4), "Press · Row · Goblet squat · Two-hand swing")

    @Test
    fun `a day of more names three and says how many are left`() =
        shows(lifts, "Press · Row · Goblet squat · 2 more")

    @Test
    fun `a lift done in two blocks counts once`() =
        shows(lifts.take(4) + lifts.first(), "Press · Row · Goblet squat · Two-hand swing")

    private fun shows(exercises: List<BuiltInExercise>, line: String) = runUiTest {
        val blocks = exercises.map { Block(it, rounds = 3, reps = 5) }
        val day = ProgramDay(Program(ProgramKey.Custom("p"), listOf(blocks), 3, 4, "Mine"), 1, 1, blocks)
        setThemedContent { Text(programDayLiftsShort(day)) }
        onNodeWithText(line).assertExists()
    }
}
