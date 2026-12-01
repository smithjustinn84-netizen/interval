package dev.justinsmith.interval.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.QuietTextButton
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.workout.resources.Res
import dev.justinsmith.interval.workout.resources.workout_class_logged
import dev.justinsmith.interval.workout.resources.workout_class_undo
import dev.justinsmith.interval.workout.resources.workout_saved
import org.jetbrains.compose.resources.stringResource

// What the summary says was kept of the workout: its entry in the log, and for sparring the day's class.

/** "Saved to your log", under the stats. */
@Composable
internal fun SavedLine() {
    Row(
        Modifier.padding(top = Spacing.space20),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        Icon(
            IntervalIcons.Check,
            contentDescription = null,
            tint = IntervalTheme.workout.onGroundDim,
            modifier = Modifier.size(Sizes.icon),
        )
        Text(
            stringResource(Res.string.workout_saved),
            style = IntervalTheme.type.meta,
            color = IntervalTheme.workout.onGroundDim,
        )
    }
}

/** A workout of sparring was the day's class: said, with the way to take the class back and keep the workout. */
@Composable
internal fun ClassLoggedLine(onUndo: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.workout_class_logged),
            style = IntervalTheme.type.meta,
            color = IntervalTheme.workout.onGroundDim,
        )
        QuietTextButton(stringResource(Res.string.workout_class_undo), onUndo)
    }
}
