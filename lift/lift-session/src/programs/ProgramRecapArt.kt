package dev.justinsmith.lift.programs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.interval.ui.Angles
import dev.justinsmith.interval.ui.Burst
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.LiftChange
import dev.justinsmith.lift.domain.NextCycle
import dev.justinsmith.lift.domain.ProgramRecap
import dev.justinsmith.lift.domain.SetLog
import dev.justinsmith.lift.session.resources.Res
import dev.justinsmith.lift.session.resources.recap_gain_down
import dev.justinsmith.lift.session.resources.recap_gain_reps
import dev.justinsmith.lift.session.resources.recap_gain_up
import dev.justinsmith.lift.session.resources.recap_share
import dev.justinsmith.lift.ui.LiftSizes
import dev.justinsmith.lift.ui.iconRes
import dev.justinsmith.lift.ui.weightValue
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * How much of the program was done, as a ring with its share inside, beside what to do next: it bursts once as the
 * page opens, but for a run to ease off from. Decorative: the sets done are said beside it.
 */
@Composable
internal fun CompletionDial(recap: ProgramRecap, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val easing = recap.next is NextCycle.EaseOff
    val tone = if (easing) palette.restMark else palette.accent
    val track = palette.surfaceVariant
    val completion = recap.completion.toFloat().coerceIn(0f, 1f)
    Box(modifier.size(LiftSizes.recapDial).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        if (!easing) Burst(listOf(tone), Modifier.matchParentSize(), stroke = Sizes.rowBurstStroke)
        Spacer(
            Modifier.matchParentSize().drawWithCache {
                val strokePx = LiftSizes.recapDialStroke.toPx()
                val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                onDrawBehind {
                    drawArc(track, 0f, Angles.FULL_TURN, false, topLeft, arcSize, style = stroke)
                    if (completion > 0f) {
                        val sweep = Angles.FULL_TURN * completion
                        drawArc(tone, Angles.TWELVE_O_CLOCK, sweep, false, topLeft, arcSize, style = stroke)
                    }
                }
            },
        )
        Text(
            stringResource(Res.string.recap_share, (completion * PERCENT).roundToInt()),
            style = IntervalTheme.type.section,
            color = palette.text,
            maxLines = 1,
        )
    }
}

/** The glyph of an [exercise] with no figure, in the room a figure takes. */
@Composable
internal fun RecapLiftTile(exercise: Exercise, doubleBell: Boolean, modifier: Modifier = Modifier) {
    val icon = exercise.iconRes(doubleBell)
    val palette = IntervalTheme.palette
    Box(
        modifier
            .size(Sizes.figureThumbWidth, Sizes.figureThumbHeight)
            .clip(Corners.radius12)
            .background(palette.surfaceVariant)
            .border(Sizes.hairline, palette.line, Corners.radius12)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            vectorResource(icon),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(Sizes.iconInline),
        )
    }
}

/** What a lift changed by most over the program, [by] it, down where negative. */
internal sealed interface LiftGain {
    val by: Double

    data class Weight(override val by: Double) : LiftGain

    data class Reps(override val by: Double) : LiftGain

    data class Seconds(override val by: Double) : LiftGain
}

/**
 * How far a lift came from [first] to [last]: its weight if that moved, else its reps, else how long it was held. Null
 * where none of them did, or where its band changed, which has no number.
 */
internal fun liftGain(first: SetLog, last: SetLog): LiftGain? {
    val weight = last.load.kg - first.load.kg
    val reps = last.reps - first.reps
    val seconds = (last.seconds ?: 0) - (first.seconds ?: 0)
    return when {
        weight != 0.0 -> LiftGain.Weight(weight)
        first.load != last.load -> null
        reps != 0 -> LiftGain.Reps(reps.toDouble())
        seconds != 0 -> LiftGain.Seconds(seconds.toDouble())
        else -> null
    }
}

/** How far [lift] came, large, at its row's end: "+12 kg" in the accent, less of it quiet. Nothing where it held. */
@Composable
internal fun LiftGainText(lift: LiftChange, modifier: Modifier = Modifier) {
    val gain = liftGain(lift.first, lift.last) ?: return
    val size = abs(gain.by)
    val amount = when (gain) {
        is LiftGain.Weight -> weightValue(size, lift.exercise.equipment)
        is LiftGain.Reps -> pluralStringResource(Res.plurals.recap_gain_reps, size.toInt(), size.toInt())
        is LiftGain.Seconds -> formatClock(size.toInt())
    }
    Text(
        stringResource(if (gain.by > 0) Res.string.recap_gain_up else Res.string.recap_gain_down, amount),
        style = IntervalTheme.type.value,
        color = if (gain.by > 0) IntervalTheme.palette.accent else IntervalTheme.palette.textDim,
        modifier = modifier,
    )
}

private const val PERCENT = 100
