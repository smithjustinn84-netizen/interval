package dev.justinsmith.interval.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.justinsmith.interval.history.resources.Res
import dev.justinsmith.interval.history.resources.history_add_cd
import dev.justinsmith.interval.history.resources.history_log_workout
import dev.justinsmith.interval.history.resources.history_plan_workout
import dev.justinsmith.interval.plan.AddToPlanSheet
import dev.justinsmith.interval.plan.LiftChoices
import dev.justinsmith.interval.plan.PlanRepeat
import dev.justinsmith.interval.plan.dayChoices
import dev.justinsmith.interval.timer.DAYS_PER_WEEK
import dev.justinsmith.interval.timer.weekdayOf
import dev.justinsmith.interval.ui.IconAction
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalMenu
import dev.justinsmith.interval.ui.IntervalMenuItem
import org.jetbrains.compose.resources.stringResource

/** The title bar's +: a menu of its two ways to add, a workout done to log or one to come to plan. */
@Composable
internal fun AddAction(onLog: () -> Unit, onPlan: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    IntervalMenu(
        expanded = open,
        onExpandedChange = { open = it },
        items = {
            IntervalMenuItem(
                stringResource(Res.string.history_log_workout),
                onClick = {
                    open = false
                    onLog()
                },
            )
            IntervalMenuItem(
                stringResource(Res.string.history_plan_workout),
                onClick = {
                    open = false
                    onPlan()
                },
            )
        },
    ) {
        IconAction(IntervalIcons.Add, stringResource(Res.string.history_add_cd), { open = true }, bordered = true)
    }
}

/**
 * Log a workout, on [day]: the day whose sheet it was asked from, or with [recent], from the title bar's +, any of the
 * last seven, picked through [onDay].
 */
@Composable
internal fun LogOnDaySheet(
    state: HistoryUiState,
    actions: HistoryActions,
    day: Long,
    recent: Boolean,
    onDay: (Long) -> Unit,
    onDismiss: () -> Unit,
) = LogWorkoutSheet(
    choices = state.choices,
    flows = state.flows,
    epochDay = day,
    days = if (recent) dayChoices(state.today - (DAYS_PER_WEEK - 1), DAYS_PER_WEEK) else emptyList(),
    onDay = onDay,
    liftDay = state.liftLog?.on(day),
    onLogWorkout = actions.onLogWorkout,
    onLogSport = actions.onLogSport,
    onLogLift = actions.onLogLift,
    onDismiss = onDismiss,
)

/** The day sheet's Add workout: the add sheet for [day] alone, once. */
@Composable
internal fun PlanOnDaySheet(state: HistoryUiState, actions: HistoryActions, day: Long, onDismiss: () -> Unit) =
    AddToPlanSheet(
        choices = state.choices,
        days = dayChoices(day, count = 1),
        onPlanWeekly = actions.onPlanWeekly,
        onPlanOnce = actions.onPlanOnce,
        onDismiss = onDismiss,
        repeat = PlanRepeat.Once,
        weekday = weekdayOf(day),
        epochDay = day,
        lift = LiftChoices(state.programDay),
        sports = true,
    )

/** A row of Coming up looked at before Start, by its place, and the title bar's + planning a workout. */
@Composable
internal fun LookAndPlanSheets(
    state: HistoryUiState,
    actions: HistoryActions,
    looking: Int?,
    onCloseLook: () -> Unit,
    planning: Boolean,
    onClosePlan: () -> Unit,
) {
    looking?.let { state.upNext.getOrNull(it)?.preview() }?.let { preview ->
        PreviewHost(
            preview,
            today = state.today,
            onStartWorkout = { actions.onStart(it.name, it.config) },
            onStartLift = { actions.onStartLift(it?.program?.key) },
            onPlanWeekly = actions.onPlanWeekly,
            onPlanOnce = actions.onPlanOnce,
            onDone = onCloseLook,
        )
    }
    if (planning) {
        AddToPlanSheet(
            choices = state.choices,
            days = dayChoices(state.today),
            onPlanWeekly = actions.onPlanWeekly,
            onPlanOnce = actions.onPlanOnce,
            onDismiss = onClosePlan,
            weekday = weekdayOf(state.today),
            lift = LiftChoices(state.programDay),
            sports = true,
        )
    }
}
