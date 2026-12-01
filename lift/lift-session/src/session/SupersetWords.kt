package dev.justinsmith.lift.session

import androidx.compose.runtime.Composable
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.MIN_SUPERSET
import dev.justinsmith.lift.domain.SupersetPlace
import dev.justinsmith.lift.domain.SupersetRest
import dev.justinsmith.lift.session.resources.Res
import dev.justinsmith.lift.session.resources.common_joined
import dev.justinsmith.lift.session.resources.giant_set_title
import dev.justinsmith.lift.session.resources.superset_rest_alternating
import dev.justinsmith.lift.session.resources.superset_rest_round
import dev.justinsmith.lift.session.resources.superset_rest_shared
import dev.justinsmith.lift.session.resources.superset_round
import dev.justinsmith.lift.session.resources.superset_straight_on
import dev.justinsmith.lift.session.resources.superset_switch_then
import dev.justinsmith.lift.session.resources.superset_title
import dev.justinsmith.lift.session.resources.superset_with
import dev.justinsmith.lift.session.resources.triset_title
import dev.justinsmith.lift.session.resources.words_and
import dev.justinsmith.lift.session.resources.words_list
import dev.justinsmith.lift.ui.exerciseName
import org.jetbrains.compose.resources.stringResource

/** The most blocks a triset holds; one more is a giant set. */
private const val TRISET = 3

/**
 * Where a set stands in its superset, in words: "A1 · straight on to Pull-up" when the next block's set follows it
 * ([toNext]) with no rest, "A1 · 0:15, then Pull-up" after a [switchRest], else "A2 · with Push-up · rest after the
 * pair", or "with Push-up and Row · rest after the round" in a triset. Given its [round] of [rounds], it says so
 * after its mark: "A1 · round 2 of 3 · straight on to Pull-up".
 */
@Composable
internal fun supersetLine(
    place: SupersetPlace,
    toNext: Boolean,
    switchRest: Int? = null,
    round: Int? = null,
    rounds: Int? = null,
): String {
    val next = place.next
    val mark = if (round != null && rounds != null) {
        joined(place.mark, stringResource(Res.string.superset_round, round, rounds))
    } else {
        place.mark
    }
    return if (toNext && next != null) {
        joined(
            mark,
            if (switchRest != null) {
                stringResource(Res.string.superset_switch_then, formatClock(switchRest), exerciseName(next))
            } else {
                stringResource(Res.string.superset_straight_on, exerciseName(next))
            },
        )
    } else {
        joined(
            joined(mark, stringResource(Res.string.superset_with, exerciseNames(place.others))),
            supersetRestWords(place.rest, place.size),
        )
    }
}

/** A block sheet's title for a superset with [others]: "Superset with Row", "Triset with Row and Press"…. */
@Composable
internal fun supersetTitle(others: List<Exercise>): String = stringResource(
    when (others.size + 1) {
        MIN_SUPERSET -> Res.string.superset_title
        TRISET -> Res.string.triset_title
        else -> Res.string.giant_set_title
    },
    exerciseNames(others),
)

/** How a superset of [size] blocks rests, as a line says it: "rest after the pair", "the round" or "each". */
@Composable
internal fun supersetRestWords(rest: SupersetRest, size: Int = MIN_SUPERSET): String = stringResource(
    when (rest) {
        SupersetRest.Shared ->
            if (size > MIN_SUPERSET) Res.string.superset_rest_round else Res.string.superset_rest_shared

        SupersetRest.Alternating -> Res.string.superset_rest_alternating
    },
)

/** Lifts' names as a list says them: "Row", "Row and Press", "Row, Press and Goblet squat". */
@Composable
internal fun exerciseNames(lifts: List<Exercise>): String {
    val names = lifts.map { exerciseName(it) }
    if (names.size < 2) return names.firstOrNull().orEmpty()
    var head = names.first()
    for (name in names.subList(1, names.lastIndex)) head = stringResource(Res.string.words_list, head, name)
    return stringResource(Res.string.words_and, head, names.last())
}

@Composable
private fun joined(first: String, second: String): String = stringResource(Res.string.common_joined, first, second)
