package dev.justinsmith.interval.workout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** What the running workout's controls do, passed down as one value rather than five same-typed lambdas. */
@Immutable
internal class WorkoutActions(
    val onTogglePause: () -> Unit,
    val onSkip: () -> Unit,
    val onBack: () -> Unit,
    val onAddTime: () -> Unit,
    /** Asks before ending: pauses, then shows the confirmation. */
    val onEnd: () -> Unit,
    /** Opens the page of the flow's move held or coming, over the running workout. */
    val onOpenMove: () -> Unit = {},
    /** A round of the time cap is done, and the last one taken back. */
    val onFinishRound: () -> Unit = {},
    val onUndoRound: () -> Unit = {},
    /** Turns the heart rate under the ring between the zones' scale and its trace so far. */
    val onToggleHeart: () -> Unit = {},
)

/**
 * One [WorkoutActions] for the screen's life that calls [latest]'s, the ones of the last composition: handed down
 * as the same value at each second, nothing given it recomposes for a new one.
 */
@Composable
internal fun rememberWorkoutActions(latest: WorkoutActions): WorkoutActions {
    val current by rememberUpdatedState(latest)
    return remember {
        WorkoutActions(
            onTogglePause = { current.onTogglePause() },
            onSkip = { current.onSkip() },
            onBack = { current.onBack() },
            onAddTime = { current.onAddTime() },
            onEnd = { current.onEnd() },
            onOpenMove = { current.onOpenMove() },
            onFinishRound = { current.onFinishRound() },
            onUndoRound = { current.onUndoRound() },
            onToggleHeart = { current.onToggleHeart() },
        )
    }
}
