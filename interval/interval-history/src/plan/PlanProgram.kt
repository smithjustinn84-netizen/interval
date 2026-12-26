package dev.justinsmith.interval.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.justinsmith.interval.history.resources.Res
import dev.justinsmith.interval.history.resources.common_joined
import dev.justinsmith.interval.history.resources.plan_program_caption
import dev.justinsmith.interval.history.resources.plan_program_cover
import dev.justinsmith.interval.history.resources.plan_program_cover_none
import dev.justinsmith.interval.history.resources.plan_program_pace
import dev.justinsmith.interval.history.resources.plan_program_place
import dev.justinsmith.interval.history.resources.plan_program_unplaced
import dev.justinsmith.interval.ui.AccentButton
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.domain.program
import dev.justinsmith.lift.ui.programDayLine
import dev.justinsmith.lift.ui.programName
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Whether the program followed asks for more days a week than the routine holds of it. */
internal val PlanUiState.unplaced: Boolean
    get() = programDay?.let { it.program.daysPerWeek > programWeekdays } == true

/** The program followed and the days it has in the week, while one is. */
internal fun LazyStaggeredGridScope.programItem(state: PlanUiState, onPlace: () -> Unit, modifier: Modifier) {
    val day = state.programDay ?: return
    item(key = "program") { ProgramCard(day, state.programWeekdays, onPlace, modifier) }
}

/**
 * The program followed on Lift: its name, where it stands and how many days a week it asks for, and how many of
 * those the routine holds a day of it on. Short of them all, it says how many have no day yet, with the way to give
 * them one ([onPlace]).
 */
@Composable
private fun ProgramCard(
    programDay: ProgramDay,
    weekdays: Int,
    onPlace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = IntervalTheme.palette
    val pace = programDay.program.daysPerWeek
    val left = pace - weekdays
    ListCard(modifier) {
        Row(
            Modifier.padding(Spacing.space16),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
        ) {
            Icon(IntervalIcons.Bell, null, tint = palette.accent, modifier = Modifier.size(Sizes.icon))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.plan_program_caption),
                    style = IntervalTheme.type.caption,
                    color = palette.textDim,
                )
                Text(programName(programDay.program), style = IntervalTheme.type.label, color = palette.text)
                Text(
                    stringResource(
                        Res.string.common_joined,
                        programDayLine(programDay),
                        pluralStringResource(Res.plurals.plan_program_pace, pace, pace),
                    ),
                    style = IntervalTheme.type.meta,
                    color = palette.textDim,
                )
                Text(
                    when {
                        weekdays == 0 -> stringResource(Res.string.plan_program_cover_none)
                        left > 0 -> pluralStringResource(Res.plurals.plan_program_unplaced, left, left, pace)
                        else -> stringResource(Res.string.plan_program_cover, weekdays, pace)
                    },
                    style = IntervalTheme.type.meta,
                    color = palette.text,
                )
            }
        }
        if (left > 0) {
            AccentButton(
                pluralStringResource(Res.plurals.plan_program_place, left, left),
                onPlace,
                Modifier.fillMaxWidth().padding(horizontal = Spacing.space16).padding(bottom = Spacing.space16),
                paired = true,
            )
        }
    }
}
