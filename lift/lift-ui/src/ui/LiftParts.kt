package dev.justinsmith.lift.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.stampIn
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.CustomExercise
import dev.justinsmith.lift.domain.Doubles
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.Side
import dev.justinsmith.lift.domain.UnknownExercise
import dev.justinsmith.lift.ui.resources.Res
import dev.justinsmith.lift.ui.resources.common_joined
import dev.justinsmith.lift.ui.resources.exercise_unknown
import dev.justinsmith.lift.ui.resources.lift_double
import dev.justinsmith.lift.ui.resources.lift_double_dumbbells
import dev.justinsmith.lift.ui.resources.record_tag
import dev.justinsmith.lift.ui.resources.session_title_more
import dev.justinsmith.lift.ui.resources.session_title_two
import dev.justinsmith.lift.ui.resources.side_left
import dev.justinsmith.lift.ui.resources.side_right
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** An exercise's name: "Two-hand swing". */
@Composable
fun exerciseName(exercise: Exercise): String = when (exercise) {
    is BuiltInExercise -> stringResource(exercise.label())
    is CustomExercise -> exercise.name
    is UnknownExercise -> stringResource(Res.string.exercise_unknown)
}

/** An exercise's name read outside a composition, as [exerciseName] says it: a spreadsheet's. */
suspend fun exerciseNameOf(exercise: Exercise): String = when (exercise) {
    is BuiltInExercise -> getString(exercise.label())
    is CustomExercise -> exercise.name
    is UnknownExercise -> getString(Res.string.exercise_unknown)
}

/** A lift's name read outside a composition, as [liftName] says it: "Press · Two bells". */
suspend fun liftNameOf(exercise: Exercise, double: Boolean): String = if (double &&
    exercise.doubles == Doubles.Optional
) {
    getString(Res.string.common_joined, exerciseNameOf(exercise), getString(exercise.equipment.doubleWords()))
} else {
    exerciseNameOf(exercise)
}

private fun Equipment.doubleWords(): StringResource =
    if (this == Equipment.Dumbbell) Res.string.lift_double_dumbbells else Res.string.lift_double

/** What a lift done with two of [equipment] is said to be done with: "Two bells", or "Two dumbbells". */
@Composable
fun doubleLabel(equipment: Equipment): String = stringResource(equipment.doubleWords())

/**
 * A lift's name, saying when it is done with two bells: "Press · Two bells". A lift only done with two, like
 * the Armor Building Complex, says so in its name already.
 */
@Composable
fun liftName(exercise: Exercise, double: Boolean): String = if (double && exercise.doubles == Doubles.Optional) {
    stringResource(Res.string.common_joined, exerciseName(exercise), doubleLabel(exercise.equipment))
} else {
    exerciseName(exercise)
}

@Composable
fun sideName(side: Side): String = stringResource(
    if (side ==
        Side.Left
    ) {
        Res.string.side_left
    } else {
        Res.string.side_right
    },
)

/**
 * A session's name from the lifts in it, in the order done: "Press", "Two-hand swing and Turkish get-up",
 * "Clean and 2 more". Empty for a session with none.
 */
@Composable
fun sessionTitle(exercises: List<Exercise>): String = when (exercises.size) {
    0 -> ""
    1 -> exerciseName(exercises[0])
    2 -> stringResource(Res.string.session_title_two, exerciseName(exercises[0]), exerciseName(exercises[1]))
    else -> stringResource(Res.string.session_title_more, exerciseName(exercises[0]), exercises.size - 1)
}

/**
 * The tag on a set, or a record on the summary, that beat a record standing: "Record" on the accent's tint.
 * On a set logged while the session is up it [stamp]s in, once the row has risen into place; a record
 * already standing as the screen opened is simply tagged.
 */
@Composable
fun RecordTag(modifier: Modifier = Modifier, stamp: Boolean = false) {
    val palette = IntervalTheme.palette
    Text(
        stringResource(Res.string.record_tag),
        style = IntervalTheme.type.caption,
        color = palette.accent,
        modifier = modifier
            .stampIn(stamp, delayMillis = Motion.ENTER_MILLIS)
            .clip(Corners.full)
            .background(palette.accentTint)
            .padding(horizontal = Spacing.space8, vertical = Spacing.space4),
    )
}
