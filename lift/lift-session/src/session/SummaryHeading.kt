package dev.justinsmith.lift.session

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import dev.justinsmith.interval.platform.prefersReducedMotion
import dev.justinsmith.interval.timer.WeekStanding
import dev.justinsmith.interval.ui.EnterEasing
import dev.justinsmith.interval.ui.FigureText
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.ProgressRing
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StreakBadge
import dev.justinsmith.interval.ui.weekLaps
import dev.justinsmith.lift.session.resources.Res
import dev.justinsmith.lift.session.resources.summary_done
import dev.justinsmith.lift.session.resources.summary_program_finished
import dev.justinsmith.lift.session.resources.summary_shared
import dev.justinsmith.lift.session.resources.summary_streak
import dev.justinsmith.lift.session.resources.summary_week_count
import dev.justinsmith.lift.session.resources.summary_week_of_goal
import dev.justinsmith.lift.session.resources.today_goal_met
import dev.justinsmith.lift.ui.LiftSizes
import dev.justinsmith.lift.ui.programName
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Done in the done colour, in a ring that sweeps closed where there is room for one ([ring]), as a workout's is; round
 * it, with a goal, the week's own lane, a segment a day of it. Under it the session's title and where the week stands.
 */
@Composable
internal fun SummaryHeading(finished: Finished, modifier: Modifier = Modifier, ring: Boolean = true) {
    val week = finished.week
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (ring) {
            DoneRing(week, Modifier.padding(bottom = Spacing.space12))
        } else {
            Text(
                stringResource(Res.string.summary_done),
                style = IntervalTheme.type.display,
                color = IntervalTheme.workout.done,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            finished.session.title,
            style = IntervalTheme.type.section,
            color = IntervalTheme.palette.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        SummaryStanding(finished, Modifier.padding(top = Spacing.space8))
    }
}

/** The ring round Done, closing as the page arrives, in the [week]'s lane; the line under it says the week too. */
@Composable
private fun DoneRing(week: WeekStanding?, modifier: Modifier = Modifier) {
    val done = IntervalTheme.workout.done
    val reduced = prefersReducedMotion()
    val sweep = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reduced) {
        if (reduced) {
            sweep.snapTo(1f)
        } else {
            sweep.animateTo(1f, tween(Motion.SUMMARY_RING_MILLIS, easing = EnterEasing))
        }
    }
    val laps = remember(week) { weekLaps(week) }
    Box(modifier.size(LiftSizes.summaryRing), contentAlignment = Alignment.Center) {
        ProgressRing({ sweep.value }, { done }, Modifier.fillMaxSize(), glide = false, laps = { laps })
        FigureText(
            stringResource(Res.string.summary_done),
            IntervalTheme.type.display,
            Modifier.padding(horizontal = LiftSizes.summaryRingInset),
            color = done,
        )
    }
}

/** Where the week stands with the session in it, and the program it finished if it did. */
@Composable
private fun SummaryStanding(finished: Finished, modifier: Modifier = Modifier) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        val week = finished.week
        // With no week to show, that the session counts; the week's line, the session in it, says it already.
        Text(
            week?.let { weekText(it) } ?: stringResource(Res.string.summary_shared),
            style = IntervalTheme.type.meta,
            color = IntervalTheme.palette.textDim,
            textAlign = TextAlign.Center,
        )
        if (week != null && week.streak > 1) {
            StreakBadge(
                week.streak,
                label = { pluralStringResource(Res.plurals.summary_streak, it, it) },
                grew = week.justMet,
            )
        }
        finished.lastDayOf?.let { program ->
            Text(
                stringResource(Res.string.summary_program_finished, programName(program)),
                style = IntervalTheme.type.label,
                color = IntervalTheme.palette.accent,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * "3 of 4 days this week", "Goal met this week", or with no goal set, the count; the streak is a [StreakBadge]
 * under it.
 */
@Composable
private fun weekText(week: WeekStanding): String {
    val goal = week.goal
    return when {
        goal == null -> pluralStringResource(Res.plurals.summary_week_count, week.count, week.count)
        week.goalMet -> stringResource(Res.string.today_goal_met)
        else -> stringResource(Res.string.summary_week_of_goal, week.count, goal)
    }
}
