@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.interval.workout

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.WorkoutEngine
import dev.justinsmith.interval.timer.WorkoutState
import dev.justinsmith.interval.ui.RingLaps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The ring builds its draw cache round what it is handed, so a new laps lambda each second has it recompose and
 * build the cache again every second of a workout. The readout hands it one provider for as long as it is up.
 */
class RingLapsTest {
    @Test
    fun `the readout hands the ring one laps provider that reads the latest laps`() = runComposeUiTest {
        val states: List<WorkoutState> = generateSequence(WorkoutEngine.start(IntervalConfig()).state) { state ->
            if (state.isDone) null else WorkoutEngine.advance(state).state
        }.toList()
        var state by mutableStateOf(states.first().toUiState(running = true))
        val seen = mutableListOf<() -> RingLaps?>()
        setContent { seen += rememberRingLaps(state) }

        states.drop(1).forEach {
            state = it.toUiState(running = true)
            waitForIdle()
        }

        assertTrue(seen.size > states.size / 2, "The states recomposed the readout ${seen.size} times")
        seen.forEach { assertSame(seen.first(), it) }
        assertEquals(ringLaps(state), seen.last()())
    }
}
