package dev.justinsmith.lift.ui.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.DemoDisplayMode
import dev.justinsmith.interval.ui.ExerciseDemoCanvas
import dev.justinsmith.interval.ui.ExerciseDemoColors
import dev.justinsmith.interval.ui.ExerciseRep
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.Spacing

/**
 * What is coming, at a glance: the first [FIGURE_STRIP_COUNT] of [reps] as stills in a row of squares, each a
 * dark figure on a warm plate ([ExerciseDemoColors.paper]), or in the dark theme its own chalk figure on a quiet one,
 * so four bright squares don't outshine the Start over them. With fewer the squares keep their
 * size and the row ends early. Decoration under words that name the workout, so a screen reader hears none of it.
 */
@Composable
fun FigureStrip(reps: List<ExerciseRep>, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        val palette = IntervalTheme.palette
        val dark = palette.background.luminance() < DARK_LUMINANCE
        val shown = reps.take(FIGURE_STRIP_COUNT)
        shown.forEach { rep ->
            ExerciseDemoCanvas(
                rep = rep,
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(Corners.radius12)
                    .background(if (dark) palette.surfaceVariant else ExerciseDemoColors.paperGround)
                    .padding(Spacing.space4),
                progress = rep.still,
                colors = if (dark) ExerciseDemoColors.theme() else ExerciseDemoColors.paper,
                contentDescription = null,
                mode = DemoDisplayMode.Thumb,
                tracksView = false,
            )
        }
        repeat(FIGURE_STRIP_COUNT - shown.size) { Spacer(Modifier.weight(1f)) }
    }
}

private const val DARK_LUMINANCE = 0.5f

/** How many stills a [FigureStrip] shows. */
const val FIGURE_STRIP_COUNT = 4
