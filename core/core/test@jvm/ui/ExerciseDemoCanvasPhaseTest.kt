@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.interval.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The part of the rep a figure reports follows it once it is let go, however long it was held. */
class ExerciseDemoCanvasPhaseTest {
    @Test
    fun `a figure held from the start reports its part again once it is let go and moves`() = runComposeUiTest {
        val rep = KettlebellReps.Swing
        val position = RepPosition(rep.still)
        var held: Float? by mutableStateOf(HIKE)
        val reported = mutableListOf<RepPhase?>()
        setContent {
            // Held as it is first drawn, as a figure is when a fault is shown or hidden on a paused rep.
            ExerciseDemoCanvas(rep, progress = held, position = position, onPhase = { reported += it })
        }
        waitForIdle()
        assertEquals(rep.phaseAt(HIKE), reported.last())
        held = null
        waitForIdle()
        runOnIdle { position.share = SNAP }
        waitForIdle()
        assertEquals(rep.phaseAt(SNAP), reported.last(), "The part it was held in was reported for good")
    }

    private companion object {
        const val HIKE = 0.9f
        const val SNAP = 0.05f
    }
}
