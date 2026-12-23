@file:OptIn(ExperimentalLayoutApi::class)

package dev.justinsmith.interval.plan

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.justinsmith.interval.history.HistoryDay
import dev.justinsmith.interval.history.dayHeading
import dev.justinsmith.interval.history.resources.Res
import dev.justinsmith.interval.history.resources.common_joined
import dev.justinsmith.interval.history.resources.history_kind_strength
import dev.justinsmith.interval.history.resources.history_streak
import dev.justinsmith.interval.history.resources.history_week_conditioning
import dev.justinsmith.interval.history.resources.history_week_sports
import dev.justinsmith.interval.history.resources.history_week_strength
import dev.justinsmith.interval.history.resources.notice_plan_removed
import dev.justinsmith.interval.history.resources.notice_plan_removed_on
import dev.justinsmith.interval.history.resources.notice_undo
import dev.justinsmith.interval.history.resources.plan_add_on_date
import dev.justinsmith.interval.history.resources.plan_add_weekday_cd
import dev.justinsmith.interval.history.resources.plan_describe_cd
import dev.justinsmith.interval.history.resources.plan_every_week
import dev.justinsmith.interval.history.resources.plan_goal
import dev.justinsmith.interval.history.resources.plan_goal_less_cd
import dev.justinsmith.interval.history.resources.plan_goal_more_cd
import dev.justinsmith.interval.history.resources.plan_goal_off
import dev.justinsmith.interval.history.resources.plan_goal_text
import dev.justinsmith.interval.history.resources.plan_lift_day
import dev.justinsmith.interval.history.resources.plan_one_offs
import dev.justinsmith.interval.history.resources.plan_one_offs_empty
import dev.justinsmith.interval.history.resources.plan_program_caption
import dev.justinsmith.interval.history.resources.plan_program_cover
import dev.justinsmith.interval.history.resources.plan_program_cover_none
import dev.justinsmith.interval.history.resources.plan_program_pace
import dev.justinsmith.interval.history.resources.plan_reminder
import dev.justinsmith.interval.history.resources.plan_reminder_off
import dev.justinsmith.interval.history.resources.plan_reminder_on
import dev.justinsmith.interval.history.resources.plan_remove_cd
import dev.justinsmith.interval.history.resources.plan_remove_on_cd
import dev.justinsmith.interval.history.resources.plan_rest
import dev.justinsmith.interval.history.resources.plan_routine
import dev.justinsmith.interval.history.resources.plan_title
import dev.justinsmith.interval.model.AppSettings
import dev.justinsmith.interval.model.PlanWorkout
import dev.justinsmith.interval.model.Sport
import dev.justinsmith.interval.model.asPlan
import dev.justinsmith.interval.platform.AskToShowNotifications
import dev.justinsmith.interval.timer.DAYS_PER_WEEK
import dev.justinsmith.interval.timer.builtInPresets
import dev.justinsmith.interval.timer.weekdayOf
import dev.justinsmith.interval.ui.BackAction
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.GroupLabel
import dev.justinsmith.interval.ui.IconAction
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalSizes
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.LinkRow
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.LocalNotices
import dev.justinsmith.interval.ui.NoticeAction
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.RepeatButton
import dev.justinsmith.interval.ui.RollingText
import dev.justinsmith.interval.ui.RowDivider
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StripeMark
import dev.justinsmith.interval.ui.TabGrid
import dev.justinsmith.interval.ui.WeekdayForm
import dev.justinsmith.interval.ui.joined
import dev.justinsmith.interval.ui.longestWordWidth
import dev.justinsmith.interval.ui.rememberRising
import dev.justinsmith.interval.ui.surfaceButton
import dev.justinsmith.interval.ui.weekdayText
import dev.justinsmith.interval.ui.workoutDescription
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.domain.ProgramId
import dev.justinsmith.lift.domain.program
import dev.justinsmith.lift.ui.programDayLine
import dev.justinsmith.lift.ui.programName
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Resolves the plan's ViewModel and binds it to [PlanScreen]. */
@Composable
fun PlanRoute(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<PlanViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val notices = LocalNotices.current
    val undo = stringResource(Res.string.notice_undo)
    // Asked as the reminder is turned on, or on opening while it is, unless the app has asked before.
    if (state.reminder.on) AskToShowNotifications()
    PlanScreen(
        state = state,
        onBack = onBack,
        onStepGoal = viewModel::stepGoal,
        onPlanWeekly = viewModel::planWeekly,
        onPlanOnce = viewModel::planOnce,
        onPlanRoutine = viewModel::planDescribed,
        onRemove = { planId, removedText ->
            viewModel.removePlanned(planId)?.let { plan ->
                notices.show(removedText, NoticeAction(undo) { viewModel.restorePlanned(plan) })
            }
        },
        onSetReminder = viewModel::setReminder,
        modifier = modifier,
    )
}

// What the add sheet opens on: closed, a weekday's + (1 to 7), or a date.
private const val ADD_CLOSED = 0
private const val ADD_ON_DATE = -1

/**
 * The plan: the weekly goal's stepper, the reminder's time (its sheet sets it through [onSetReminder], null
 * turning it off), the routine as a row per weekday with its workouts and a + to add one, and the one-offs
 * still to come. Each planned workout comes off with its own remove button, which hands [onRemove] its id and
 * the line saying what went ("Removed Tabata from Monday").
 */
@Suppress("detekt.LongParameterList") // One callback per action, as the screen takes them.
@Composable
fun PlanScreen(
    state: PlanUiState,
    onBack: () -> Unit,
    onStepGoal: (Int) -> Unit,
    onPlanWeekly: (PlanWorkout, Set<Int>) -> Unit,
    onPlanOnce: (PlanWorkout, Long) -> Unit,
    onPlanRoutine: (DescribedRoutine) -> Unit,
    onRemove: (planId: Long, removedText: String) -> Unit,
    onSetReminder: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var adding by rememberSaveable { mutableIntStateOf(ADD_CLOSED) }
    var describing by rememberSaveable { mutableStateOf(false) }
    var editingReminder by rememberSaveable { mutableStateOf(false) }
    // One column on a phone; wider, the routine beside the goal and the one-offs.
    TabGrid(
        stringResource(Res.string.plan_title),
        modifier,
        navigation = { BackAction(onBack) },
        actions = {
            IconAction(IntervalIcons.Describe, stringResource(Res.string.plan_describe_cd), { describing = true })
        },
    ) {
        // Nothing until the first state is built, rather than an empty plan for a moment.
        if (state.loading) return@TabGrid
        item(key = "goal") { GoalCard(state, onStepGoal, Modifier.padding(horizontal = Spacing.space16)) }
        item(key = "reminder") {
            ReminderCard(state.reminder, { editingReminder = true }, CardBelow)
        }
        state.programDay?.let { programDay ->
            item(key = "program") {
                ProgramCard(programDay, state.programWeekdays, CardBelow)
            }
        }
        item(key = "routine") {
            Column(Modifier.padding(horizontal = Spacing.space16)) {
                // What it holds at the label's end, or under it where the two don't fit across.
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.Bottom,
                ) {
                    GroupLabel(stringResource(Res.string.plan_routine))
                    Text(
                        routineCaption(state),
                        style = IntervalTheme.type.caption,
                        color = IntervalTheme.palette.textDim,
                        modifier = Modifier.padding(horizontal = Spacing.space4).padding(bottom = Spacing.space8),
                    )
                }
                val dayWidth = weekdayColumn()
                ListCard {
                    state.routine.forEachIndexed { index, day ->
                        if (index > 0) RowDivider()
                        RoutineRow(day, dayWidth, onAdd = { adding = day.weekday }, onRemove = onRemove)
                    }
                }
            }
        }
        item(key = "oneOffs") {
            OneOffsSection(
                state.oneOffs,
                onAdd = { adding = ADD_ON_DATE },
                onRemove = onRemove,
                modifier = Modifier.padding(horizontal = Spacing.space16),
            )
        }
    }
    if (adding != ADD_CLOSED) {
        AddToPlanSheet(
            choices = state.choices,
            days = state.days,
            onPlanWeekly = onPlanWeekly,
            onPlanOnce = onPlanOnce,
            onDismiss = { adding = ADD_CLOSED },
            repeat = if (adding == ADD_ON_DATE) PlanRepeat.Once else PlanRepeat.Weekly,
            weekday = if (adding == ADD_ON_DATE) state.todayWeekday else adding,
            lift = LiftChoices(state.programDay),
            sports = true,
        )
    }
    if (describing) DescribeRoutineSheet(state, onPlanRoutine, onDismiss = { describing = false })
    if (editingReminder) ReminderSheet(state.reminder, onSetReminder, onDismiss = { editingReminder = false })
}

/** A card under another, with no label of its own to part them. */
private val CardBelow = Modifier.padding(horizontal = Spacing.space16).padding(top = Spacing.space12)

/** The one-offs still to come under their label and "Add on a date", or a line saying there are none. */
@Composable
private fun OneOffsSection(
    oneOffs: List<OneOff>,
    onAdd: () -> Unit,
    onRemove: (Long, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GroupLabel(stringResource(Res.string.plan_one_offs), Modifier.weight(1f))
            val interaction = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .heightIn(min = Sizes.pillHeight)
                    .surfaceButton(interaction, Corners.radius12, Color.Transparent, onAdd)
                    .padding(horizontal = Spacing.space12),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(Res.string.plan_add_on_date),
                    style = IntervalTheme.type.label,
                    color = IntervalTheme.palette.accent,
                )
            }
        }
        ListCard {
            if (oneOffs.isEmpty()) {
                Text(
                    stringResource(Res.string.plan_one_offs_empty),
                    style = IntervalTheme.type.meta,
                    color = IntervalTheme.palette.textDim,
                    modifier = Modifier.padding(Spacing.space16),
                )
            }
            oneOffs.forEachIndexed { index, oneOff ->
                if (index > 0) RowDivider()
                OneOffRow(oneOff, onRemove)
            }
        }
    }
}

/**
 * The program followed on Lift: its name, where it stands and how many days a week it asks for, and how many of
 * those the routine holds a day of it on.
 */
@Composable
private fun ProgramCard(programDay: ProgramDay, weekdays: Int, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val pace = programDay.program.daysPerWeek
    ListCard(modifier) {
        Row(
            Modifier.padding(Spacing.space16),
            verticalAlignment = Alignment.CenterVertically,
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
                    if (weekdays == 0) {
                        stringResource(Res.string.plan_program_cover_none)
                    } else {
                        stringResource(Res.string.plan_program_cover, weekdays, pace)
                    },
                    style = IntervalTheme.type.meta,
                    color = if (weekdays >= pace) palette.text else palette.textDim,
                )
            }
        }
    }
}

/** The reminder: its time on days with a workout planned, or how to set one; tapping opens its sheet. */
@Composable
private fun ReminderCard(reminder: ReminderUi, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    ListCard(modifier) {
        LinkRow(
            stringResource(Res.string.plan_reminder),
            if (reminder.on) {
                stringResource(Res.string.plan_reminder_on, reminder.text)
            } else {
                stringResource(Res.string.plan_reminder_off)
            },
            onClick = onEdit,
        )
    }
}

/**
 * The weekly goal: its name over what counts, the streak beside that while there is one, and under them the goal
 * between − and +, "Off" below one. The stepper has a line of its own so the words take the card's width.
 */
@Composable
private fun GoalCard(state: PlanUiState, onStepGoal: (Int) -> Unit, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val goal = state.goal
    ListCard(modifier) {
        Column(
            Modifier.padding(
                start = Spacing.space20,
                end = Spacing.space12,
                top = Spacing.space12,
                bottom = Spacing.space12,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.space8),
        ) {
            Column(Modifier.padding(end = Spacing.space8)) {
                Text(stringResource(Res.string.plan_goal), style = IntervalTheme.type.label, color = palette.text)
                val detail = if (goal != null && state.streak > 0) {
                    stringResource(
                        Res.string.common_joined,
                        stringResource(Res.string.plan_goal_text),
                        pluralStringResource(Res.plurals.history_streak, state.streak, state.streak),
                    )
                } else {
                    stringResource(Res.string.plan_goal_text)
                }
                Text(detail, style = IntervalTheme.type.meta, color = palette.textDim)
            }
            GoalStepper(goal, onStepGoal)
        }
    }
}

/** The goal between − and +, "Off" below one. */
@Composable
private fun GoalStepper(goal: Int?, onStepGoal: (Int) -> Unit) {
    val palette = IntervalTheme.palette
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        RepeatButton(
            "−",
            stringResource(Res.string.plan_goal_less_cd),
            enabled = goal != null,
            onStep = { onStepGoal(-1) },
            modifier = Modifier.size(Sizes.segment),
        )
        Box(
            Modifier.width(Sizes.pillWidth).semantics { liveRegion = LiveRegionMode.Polite },
            contentAlignment = Alignment.Center,
        ) {
            RollingText(
                goal?.toString() ?: stringResource(Res.string.plan_goal_off),
                rising = rememberRising(goal ?: 0),
                style = IntervalTheme.type.value,
                color = if (goal == null) palette.textDim else palette.text,
            )
        }
        RepeatButton(
            "+",
            stringResource(Res.string.plan_goal_more_cd),
            enabled = goal == null || goal < AppSettings.WEEKLY_GOAL_RANGE.last,
            onStep = { onStepGoal(1) },
            modifier = Modifier.size(Sizes.segment),
        )
    }
}

/** The width the routine's day names share: a touch target's, or the widest name's where large text makes it more. */
@Composable
private fun weekdayColumn(): Dp {
    val widest = (1..DAYS_PER_WEEK).maxOf {
        longestWordWidth(weekdayText(it, WeekdayForm.Short), IntervalTheme.type.label)
    }
    return maxOf(Sizes.pillHeight, with(LocalDensity.current) { widest.toDp() })
}

/** A weekday: its short name, a chip per workout planned on it every week (tap to remove), and +. */
@Composable
private fun RoutineRow(day: RoutineDay, dayWidth: Dp, onAdd: () -> Unit, onRemove: (Long, String) -> Unit) {
    val palette = IntervalTheme.palette
    val dayName = weekdayText(day.weekday)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.listRow)
            .padding(start = Spacing.space16, end = Spacing.space4, top = Spacing.space8, bottom = Spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        Text(
            weekdayText(day.weekday, WeekdayForm.Short),
            style = IntervalTheme.type.label,
            color = palette.textDim,
            modifier = Modifier.width(dayWidth).semantics { contentDescription = dayName },
        )
        FlowRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
            verticalArrangement = Arrangement.spacedBy(Spacing.space8),
        ) {
            if (day.plans.isEmpty()) {
                Text(stringResource(Res.string.plan_rest), style = IntervalTheme.type.meta, color = palette.textDim)
            }
            day.plans.forEach { plan ->
                val name = planName(plan.workout)
                val removed = stringResource(Res.string.notice_plan_removed_on, name, dayName)
                PlanChip(plan, stringResource(Res.string.plan_remove_on_cd, name, dayName)) {
                    onRemove(plan.planId, removed)
                }
            }
        }
        IconAction(IntervalIcons.Add, stringResource(Res.string.plan_add_weekday_cd, dayName), onAdd)
    }
}

/**
 * A planned workout as a pill with ×, its kind's icon in its kind's colour: an interval workout by name, a session
 * on Lift as such, with the day of the program it comes to. The pill is the remove button, read by [description].
 */
@Composable
private fun PlanChip(plan: PlanEntry, description: String, onRemove: () -> Unit) {
    val palette = IntervalTheme.palette
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .heightIn(min = Sizes.segment)
            .surfaceButton(
                interaction,
                Corners.full,
                palette.surfaceVariant,
                onRemove,
                haptic = HapticFeedbackType.SegmentTick,
            )
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(start = Spacing.space12, end = Spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        Icon(planIcon(plan.workout), null, tint = planMark(plan.workout), modifier = Modifier.size(Sizes.chipIcon))
        // The program's day beside the name, or under it, whole, where the chip has no room across.
        FlowRow(
            Modifier.weight(1f, fill = false),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(chipName(plan.workout), style = IntervalTheme.type.label, color = palette.text)
            plan.programDay?.let {
                Text(
                    stringResource(Res.string.plan_lift_day, it),
                    style = IntervalTheme.type.meta,
                    color = palette.textDim,
                )
            }
        }
        Icon(IntervalIcons.Close, null, tint = palette.textDim, modifier = Modifier.size(Sizes.chipIcon))
    }
}

/** A chip's name: short for a plan of the program's next day, whose day follows it. */
@Composable
private fun chipName(workout: PlanWorkout): String =
    if (workout == PlanWorkout.Lift.ProgramDay) stringResource(Res.string.history_kind_strength) else planName(workout)

/**
 * The routine's caption: "Every week", then what it plans by kind once it holds more than interval workouts,
 * "3 strength · 2 conditioning · 2 sport days".
 */
@Composable
private fun routineCaption(state: PlanUiState): String {
    val mixed = state.routineLifts > 0 || state.routineSports > 0
    val parts = listOfNotNull(
        stringResource(Res.string.plan_every_week),
        state.routineLifts.takeIf { it > 0 }?.let { stringResource(Res.string.history_week_strength, it) },
        state.routineIntervals.takeIf { it > 0 && mixed }
            ?.let { stringResource(Res.string.history_week_conditioning, it) },
        state.routineSports.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.history_week_sports, it, it) },
    )
    return joined(parts)
}

@Composable
private fun OneOffRow(oneOff: OneOff, onRemove: (Long, String) -> Unit) {
    val palette = IntervalTheme.palette
    val workout = oneOff.entry.workout
    val name = planName(workout)
    val removed = stringResource(Res.string.notice_plan_removed, name)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.listRow)
            .padding(start = Spacing.space16, end = Spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
    ) {
        StripeMark(planMark(workout), height = IntervalSizes.historyMarkHeight)
        Column(Modifier.weight(1f)) {
            Text(name, style = IntervalTheme.type.label, color = palette.text)
            val what = when (workout) {
                is PlanWorkout.Interval -> workoutDescription(workout.config)
                is PlanWorkout.Lift -> oneOff.entry.programDay?.let { stringResource(Res.string.plan_lift_day, it) }
                is PlanWorkout.SportDay -> null
            }
            Text(
                joined(listOfNotNull(dayHeading(oneOff.day), what)),
                style = IntervalTheme.type.meta,
                color = palette.textDim,
            )
        }
        IconAction(
            IntervalIcons.Close,
            stringResource(Res.string.plan_remove_cd, name, dayHeading(oneOff.day)),
            { onRemove(oneOff.entry.planId, removed) },
            haptic = HapticFeedbackType.SegmentTick,
        )
    }
}

/** The preview's today, a Thursday the 15th, and how far into its program the lift days are. */
private const val PREVIEW_TODAY = 20_741L
private const val PREVIEW_DAYS_DONE = 3

/** What the preview's routine holds on each weekday, Monday first; the weekdays left out rest. */
private val PreviewRoutine: Map<Int, PlanEntry> = mapOf(
    1 to PlanEntry(1, builtInPresets[0].asPlan()),
    2 to PlanEntry(2, PlanWorkout.SportDay(Sport.Bjj)),
    3 to PlanEntry(3, PlanWorkout.Lift.ProgramDay, programDay = PREVIEW_DAYS_DONE + 1),
    4 to PlanEntry(4, PlanWorkout.SportDay(Sport.Bjj)),
    6 to PlanEntry(5, PlanWorkout.Lift.ProgramDay, programDay = PREVIEW_DAYS_DONE + 2),
)

@PreviewFormFactors
@Composable
private fun PlanScreenPreview() {
    val hiit = builtInPresets[1]
    val state = PlanUiState(
        goal = 4,
        streak = 5,
        routine = (1..7).map { RoutineDay(it, listOfNotNull(PreviewRoutine[it])) },
        oneOffs = listOf(OneOff(PlanEntry(6, hiit.asPlan()), PREVIEW_TODAY + 1, HistoryDay.Tomorrow)),
        choices = builtInPresets.map { PlanChoice(it) },
        days = (0 until 14).map { DayChoice(PREVIEW_TODAY + it, weekdayOf(PREVIEW_TODAY + it), 15 + it) },
        todayWeekday = 4,
        today = PREVIEW_TODAY,
        reminder = ReminderUi(
            on = true,
            minuteOfDay = 7 * 60,
            text = "7:00 AM",
            picks = REMINDER_PICKS.map { ReminderPick(it, "${it / 60}:00") },
        ),
        programDay = program(ProgramId.EasyStrength).dayAfter(PREVIEW_DAYS_DONE),
        programWeekdays = 2,
        routineLifts = 2,
        routineIntervals = 1,
        routineSports = 2,
    )
    IntervalTheme {
        PlanScreen(
            state = state,
            onBack = {},
            onStepGoal = {},
            onPlanWeekly = { _, _ -> },
            onPlanOnce = { _, _ -> },
            onPlanRoutine = {},
            onRemove = { _, _ -> },
            onSetReminder = {},
        )
    }
}
