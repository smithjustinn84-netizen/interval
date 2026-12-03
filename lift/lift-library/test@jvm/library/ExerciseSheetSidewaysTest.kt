@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.lift.library

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Window
import dev.justinsmith.interval.ui.runUiTest
import dev.justinsmith.interval.ui.setThemedContent
import dev.justinsmith.lift.domain.BuiltInExercise
import kotlin.test.Test
import kotlin.test.assertTrue

/** An exercise's sheet on a phone on its side. */
class ExerciseSheetSidewaysTest {
    @Test
    fun `the figure and its scrubber are whole in the sheet's first view`() = runUiTest(Window.PhoneSideways) {
        setThemedContent(dark = true) {
            ExerciseDetailSheet(
                ExerciseDetailUiState(BuiltInExercise.Deadlift),
                onOpenSession = null,
                onDismiss = {},
            )
        }
        val figure = onNodeWithContentDescription("Deadlift", substring = true, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        // The scrubber's row under the figure, a button high. The test's window has no system bars: on a phone
        // the drawing gives up their height too (drawingHeight, lift-ui's Demonstration.kt).
        val room = Window.PhoneSideways.height.dp - Sizes.iconButton
        assertTrue(figure.bottom <= room, "The figure runs to ${figure.bottom}, under the fold at $room")
    }
}
