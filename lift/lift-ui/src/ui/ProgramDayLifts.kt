package dev.justinsmith.lift.ui

import androidx.compose.runtime.Composable
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.ui.resources.Res
import dev.justinsmith.lift.ui.resources.common_joined
import dev.justinsmith.lift.ui.resources.program_day_more_lifts
import org.jetbrains.compose.resources.stringResource

/** The lifts a program day does, in its order: "Two-hand swing · Press · Two bells". */
@Composable
fun programDayLifts(day: ProgramDay): String = joinedLifts(dayLiftNames(day))

/**
 * [programDayLifts] for a row to be read at a glance: past [LIFTS_AT_A_GLANCE] lifts, the first three and how many
 * more, "Press · Row · Goblet squat · 3 more". The day's own page and sheets list them all.
 */
@Composable
fun programDayLiftsShort(day: ProgramDay): String {
    val lifts = dayLiftNames(day)
    if (lifts.size <= LIFTS_AT_A_GLANCE) return joinedLifts(lifts)
    val shown = lifts.take(LIFTS_AT_A_GLANCE - 1)
    return joinedLifts(shown + stringResource(Res.string.program_day_more_lifts, lifts.size - shown.size))
}

/** The most lifts [programDayLiftsShort] takes: with one more, the last gives its place to how many are left. */
private const val LIFTS_AT_A_GLANCE = 4

@Composable
private fun dayLiftNames(day: ProgramDay): List<String> =
    day.blocks.map { liftName(it.exercise, it.double) }.distinct()

@Composable
private fun joinedLifts(names: List<String>): String =
    names.reduceOrNull { line, lift -> stringResource(Res.string.common_joined, line, lift) }.orEmpty()
