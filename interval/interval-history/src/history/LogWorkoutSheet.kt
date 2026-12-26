package dev.justinsmith.interval.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.justinsmith.interval.history.resources.Res
import dev.justinsmith.interval.history.resources.history_kind_conditioning
import dev.justinsmith.interval.history.resources.history_kind_mobility
import dev.justinsmith.interval.history.resources.history_kind_sport
import dev.justinsmith.interval.history.resources.history_kind_strength
import dev.justinsmith.interval.history.resources.history_log_workout
import dev.justinsmith.interval.history.resources.log_flow_which
import dev.justinsmith.interval.history.resources.log_lift_day
import dev.justinsmith.interval.history.resources.log_lift_text
import dev.justinsmith.interval.history.resources.log_lift_which
import dev.justinsmith.interval.history.resources.log_workout_confirm
import dev.justinsmith.interval.history.resources.log_workout_text
import dev.justinsmith.interval.history.resources.notice_sport_logged
import dev.justinsmith.interval.history.resources.notice_workout_logged
import dev.justinsmith.interval.history.resources.plan_when
import dev.justinsmith.interval.model.Sport
import dev.justinsmith.interval.plan.Caption
import dev.justinsmith.interval.plan.DayChoice
import dev.justinsmith.interval.plan.DayPicker
import dev.justinsmith.interval.plan.IntervalChoiceList
import dev.justinsmith.interval.plan.PickRow
import dev.justinsmith.interval.plan.PlanChoice
import dev.justinsmith.interval.plan.SportChoiceList
import dev.justinsmith.interval.plan.dayChoices
import dev.justinsmith.interval.plan.sportTitle
import dev.justinsmith.interval.timer.DAYS_PER_WEEK
import dev.justinsmith.interval.timer.Flow
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.builtInFlows
import dev.justinsmith.interval.timer.builtInPresets
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.interval.ui.AccentButton
import dev.justinsmith.interval.ui.IntervalSheet
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.RowDivider
import dev.justinsmith.interval.ui.SegmentedPicker
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.workoutDescription
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.domain.ProgramId
import dev.justinsmith.lift.domain.program
import dev.justinsmith.lift.ui.programDayLifts
import dev.justinsmith.lift.ui.programDayLine
import dev.justinsmith.lift.ui.programName
import dev.justinsmith.lift.ui.sessionTitle
import org.jetbrains.compose.resources.stringResource

/**
 * What the log sheet offers: the followed program's next day, an interval workout (the Timer's or a preset), a
 * mobility flow, or a day of a sport.
 */
private enum class LogKind { Strength, Interval, Mobility, Sport }

/**
 * Logs a workout done away from the app, or without the Timer, on [epochDay]: one of [choices] or of [flows] through
 * [onLogWorkout], a day of a sport through [onLogSport], or [liftDay], the followed program's next day while it can be
 * logged then, done as planned through [onLogLift] (every set at its load, under the title a session of its lifts
 * takes), each with the line the notice says ("Tabata logged"). Nothing about when: the day is all that is known, so
 * it goes on in full. With a day to log, it leads. With [days] the day is picked here too, through [onDay], as from
 * the title bar's +, where no day was tapped first.
 */
@Composable
internal fun LogWorkoutSheet(
    choices: List<PlanChoice>,
    flows: List<Flow>,
    epochDay: Long,
    onLogWorkout: (config: IntervalConfig, epochDay: Long, loggedText: String) -> Unit,
    onLogSport: (sport: Sport, epochDay: Long, loggedText: String) -> Unit,
    onDismiss: () -> Unit,
    liftDay: ProgramDay? = null,
    days: List<DayChoice> = emptyList(),
    onDay: (Long) -> Unit = {},
    onLogLift: (title: String, epochDay: Long, loggedText: String) -> Unit = { _, _, _ -> },
) {
    val palette = IntervalTheme.palette
    // The first choice is the Timer's; a preset is the likelier pick when there is one.
    var picked by rememberSaveable { mutableIntStateOf(if (choices.size > 1) 1 else 0) }
    var flow by rememberSaveable { mutableIntStateOf(0) }
    var sport by rememberSaveable { mutableIntStateOf(0) }
    val sportName = rememberTextFieldState()
    val kinds = logKinds(choices, flows, liftDay)
    var pickedKind by rememberSaveable { mutableStateOf(kinds.first()) }
    // Another day picked can take the program's day off the choices: the sheet goes on with the first there is.
    val kind = pickedKind.takeIf { it in kinds } ?: kinds.first()
    val title = stringResource(Res.string.history_log_workout)
    // Null while there is nothing to log: no workout to pick from, or a sport still to be named.
    val log: (() -> Unit)? = when (kind) {
        LogKind.Strength -> liftDay?.let { day ->
            val sessionTitle = liftDayTitle(day)
            val logged = stringResource(Res.string.notice_workout_logged, programName(day.program))
            ({ onLogLift(sessionTitle, epochDay, logged) })
        }

        LogKind.Interval -> choices.getOrNull(picked.coerceAtMost(choices.lastIndex))?.preset?.let { preset ->
            val logged = stringResource(Res.string.notice_workout_logged, preset.name)
            ({ onLogWorkout(preset.config, epochDay, logged) })
        }

        LogKind.Mobility -> flows.getOrNull(flow.coerceAtMost(flows.lastIndex))?.let { picked ->
            val logged = stringResource(Res.string.notice_workout_logged, picked.name)
            ({ onLogWorkout(picked.config, epochDay, logged) })
        }

        LogKind.Sport -> Sport.picked(sport, sportName.text.toString())?.let { picked ->
            val logged = stringResource(Res.string.notice_sport_logged, sportTitle(picked))
            ({ onLogSport(picked, epochDay, logged) })
        }
    }
    IntervalSheet(
        title = title,
        onDismiss = onDismiss,
        foot = { hide ->
            AccentButton(
                stringResource(Res.string.log_workout_confirm),
                onClick = {
                    if (log != null) {
                        log()
                        hide()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = log != null,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.space16)) {
            Text(
                title,
                style = IntervalTheme.type.title,
                color = palette.text,
                modifier = Modifier.semantics { heading() },
            )
            if (kinds.size > 1) KindPicker(kinds, kind, onPick = { pickedKind = it })
            WhenItWas(days, epochDay, onDay)
            when (kind) {
                LogKind.Strength -> liftDay?.let { LiftDayAsPlanned(it) }
                LogKind.Interval -> IntervalChoiceList(choices, picked, onPick = { picked = it })
                LogKind.Mobility -> FlowChoiceList(flows, flow, onPick = { flow = it })
                LogKind.Sport -> SportChoiceList(sport, sportName, onPick = { sport = it })
            }
            HowItCounts(kind)
        }
    }
}

/** The day it was, where one of [days] is still to be picked. */
@Composable
private fun WhenItWas(days: List<DayChoice>, epochDay: Long, onDay: (Long) -> Unit) {
    if (days.isEmpty()) return
    Caption(stringResource(Res.string.plan_when))
    DayPicker(days, epochDay, onPick = onDay)
}

/** What logging a workout or a flow does; the Sport and Strength sides say their own word on counting. */
@Composable
private fun HowItCounts(kind: LogKind) {
    if (kind == LogKind.Sport || kind == LogKind.Strength) return
    Text(
        stringResource(Res.string.log_workout_text),
        style = IntervalTheme.type.meta,
        color = IntervalTheme.palette.textDim,
    )
}

/** What there is to log: a sport always, and each other kind while it has something to pick. */
private fun logKinds(choices: List<PlanChoice>, flows: List<Flow>, liftDay: ProgramDay?): List<LogKind> =
    LogKind.entries.filter {
        when (it) {
            LogKind.Strength -> liftDay != null
            LogKind.Interval -> choices.isNotEmpty()
            LogKind.Mobility -> flows.isNotEmpty()
            LogKind.Sport -> true
        }
    }

/** Strength, Conditioning, Mobility or Sport, as Train names them: the [kinds] this sheet offers. */
@Composable
private fun KindPicker(kinds: List<LogKind>, kind: LogKind, onPick: (LogKind) -> Unit) {
    SegmentedPicker(
        options = kinds,
        selected = kind,
        label = {
            when (it) {
                LogKind.Strength -> stringResource(Res.string.history_kind_strength)
                LogKind.Interval -> stringResource(Res.string.history_kind_conditioning)
                LogKind.Mobility -> stringResource(Res.string.history_kind_mobility)
                LogKind.Sport -> stringResource(Res.string.history_kind_sport)
            }
        },
        onSelect = onPick,
    )
}

/** The program's next [day], to log done as planned: the program, where the day falls in it, and what that means. */
@Composable
private fun LiftDayAsPlanned(day: ProgramDay) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.space16)) {
        Caption(stringResource(Res.string.log_lift_which))
        ListCard(Modifier.selectableGroup()) {
            PickRow(
                name = programName(day.program),
                detail = stringResource(Res.string.log_lift_day, programDayLine(day), programDayLifts(day)),
                selected = true,
                onPick = {},
            )
        }
        Text(
            stringResource(Res.string.log_lift_text),
            style = IntervalTheme.type.meta,
            color = IntervalTheme.palette.textDim,
        )
    }
}

/** The flows to pick from, the shipped ones then the user's own, the [picked] one checked. */
@Composable
private fun FlowChoiceList(flows: List<Flow>, picked: Int, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.space16)) {
        Caption(stringResource(Res.string.log_flow_which))
        ListCard(Modifier.selectableGroup()) {
            flows.forEachIndexed { index, flow ->
                if (index > 0) RowDivider()
                PickRow(
                    name = flow.name,
                    detail = workoutDescription(flow.config),
                    selected = index == picked,
                    onPick = { onPick(index) },
                    figure = formatClock(flow.config.offeredSeconds),
                )
            }
        }
    }
}

/** The title a session of [day]'s lifts takes, as one run on Lift would: "Press", "Swing and get-up". */
@Composable
internal fun liftDayTitle(day: ProgramDay): String = sessionTitle(day.plannedSets().map { it.exercise }.distinct())

private const val PREVIEW_TODAY = 20_741L

/** The sheet as the Log's + opens it, with all it can log: the week's days to pick from, today picked. */
@PreviewFormFactors
@Composable
private fun LogWorkoutSheetPreview() {
    IntervalTheme {
        // A page for it to open over.
        Spacer(Modifier.fillMaxSize())
        LogWorkoutSheet(
            choices = builtInPresets.map { PlanChoice(it) },
            flows = builtInFlows,
            epochDay = PREVIEW_TODAY,
            days = dayChoices(PREVIEW_TODAY - (DAYS_PER_WEEK - 1), DAYS_PER_WEEK),
            onLogWorkout = { _, _, _ -> },
            onLogSport = { _, _, _ -> },
            onDismiss = {},
            liftDay = program(ProgramId.PressLadders).day(1),
        )
    }
}
