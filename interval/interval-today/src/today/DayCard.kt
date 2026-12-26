package dev.justinsmith.interval.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import dev.justinsmith.interval.history.StartPill
import dev.justinsmith.interval.history.UpNextItem
import dev.justinsmith.interval.history.UpNextLater
import dev.justinsmith.interval.history.dayHeading
import dev.justinsmith.interval.history.preview
import dev.justinsmith.interval.history.shortDay
import dev.justinsmith.interval.history.upNextFigure
import dev.justinsmith.interval.history.upNextMeta
import dev.justinsmith.interval.history.upNextName
import dev.justinsmith.interval.model.Sport
import dev.justinsmith.interval.plan.sportTitle
import dev.justinsmith.interval.timer.Activity
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.SparringSetup
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.interval.timer.formatElapsed
import dev.justinsmith.interval.timer.isSparring
import dev.justinsmith.interval.timer.restDayFlow
import dev.justinsmith.interval.today.resources.Res
import dev.justinsmith.interval.today.resources.common_joined
import dev.justinsmith.interval.today.resources.history_kind_conditioning
import dev.justinsmith.interval.today.resources.history_kind_mobility
import dev.justinsmith.interval.today.resources.history_kind_sparring
import dev.justinsmith.interval.today.resources.history_kind_strength
import dev.justinsmith.interval.today.resources.history_lift_any
import dev.justinsmith.interval.today.resources.history_lift_session
import dev.justinsmith.interval.today.resources.history_start
import dev.justinsmith.interval.today.resources.history_up_next
import dev.justinsmith.interval.today.resources.home_about_minutes
import dev.justinsmith.interval.today.resources.home_do_it_now
import dev.justinsmith.interval.today.resources.home_do_it_today
import dev.justinsmith.interval.today.resources.home_done_cd
import dev.justinsmith.interval.today.resources.home_done_logged
import dev.justinsmith.interval.today.resources.home_done_today
import dev.justinsmith.interval.today.resources.home_easier_title
import dev.justinsmith.interval.today.resources.home_easier_what
import dev.justinsmith.interval.today.resources.home_not_today
import dev.justinsmith.interval.today.resources.home_rest_move
import dev.justinsmith.interval.today.resources.home_rest_until
import dev.justinsmith.interval.today.resources.home_resume_session
import dev.justinsmith.interval.today.resources.home_spare
import dev.justinsmith.interval.today.resources.notice_program_put_off
import dev.justinsmith.interval.today.resources.notice_sport_logged
import dev.justinsmith.interval.today.resources.preview_open_cd
import dev.justinsmith.interval.today.resources.sport_counts
import dev.justinsmith.interval.today.resources.sport_log_it
import dev.justinsmith.interval.ui.AccentButton
import dev.justinsmith.interval.ui.BesideOrUnder
import dev.justinsmith.interval.ui.ChipButton
import dev.justinsmith.interval.ui.ExerciseRep
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalSizes
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.JoinedText
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.MiniTimeline
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StartButton
import dev.justinsmith.interval.ui.ToggleRow
import dev.justinsmith.interval.ui.glassCard
import dev.justinsmith.interval.ui.isLargeText
import dev.justinsmith.interval.ui.joined
import dev.justinsmith.interval.ui.longestWordWidth
import dev.justinsmith.interval.ui.rep
import dev.justinsmith.interval.ui.workoutDescription
import dev.justinsmith.lift.ui.demo.FigureStrip
import dev.justinsmith.lift.ui.demo.rep
import dev.justinsmith.lift.ui.estimateLine
import dev.justinsmith.lift.ui.programDayLine
import org.jetbrains.compose.resources.stringResource

// The day on Today, as a coach would lay it out: what is done ticked off, what is still to do in order under the
// one raised Start, and what can wait behind a quiet button.

/**
 * Today in order, under the one thing worth saying of it ([note]), a row a step with a hairline between: what is
 * done, ticked, then each step still to do, numbered where there is more than one thing to the day. The first step
 * is the one to do now: what it is, opening a look at it, over its Start (the tab's one raised button, in the day's
 * colour, [TodayPlan.kind]'s tone, with how long it runs), its Log it for a sport, and on a taxed day ([easier]) the
 * easier plan to start the program's day with. The steps after it are rows with a quiet button each, the buttons one
 * width; the program's day stood back behind a class says it is for spare time. Under them, past a hairline, the
 * sparring timer on a BJJ day ([sparring], opening its sheet through [onSparring]), then past a last hairline the
 * one thing after today.
 */
@Composable
internal fun DayCard(
    plan: TodayPlan,
    note: CoachNote?,
    easier: Boolean,
    actions: HomeActions,
    onLook: () -> Unit,
    modifier: Modifier = Modifier,
    sparring: SparringSetup? = null,
    onSparring: () -> Unit = {},
) {
    val numbered = plan.done.size + plan.steps.size > 1
    val tone = toneColor(plan.kind.tone)
    // One lane runs down the marks, in the day's tone up to the step to do now and a hairline after it.
    val line = IntervalTheme.palette.line
    fun lane(above: Color?, below: Color?) = Lane(above, below).takeIf { numbered }
    val said = note?.let { coachText(it) }
    // Why to ease off runs to two sentences, so it takes the smaller heading.
    val style = if (note is CoachNote.Taxed) IntervalTheme.type.section else IntervalTheme.type.value
    val header = @Composable { DayHeroBand(plan.kind.art, tone, said, style = style) }
    DayColumn(modifier, header = header) {
        plan.done.forEachIndexed { index, step ->
            DoneRow(step, rail = numbered, last = false, lane = lane(tone.takeIf { index > 0 }, tone))
        }
        plan.steps.forEachIndexed { index, item ->
            val last = index == plan.steps.lastIndex
            val number = (plan.done.size + index + 1).takeIf { numbered }
            val below = line.takeUnless { last }
            if (index == 0) {
                val lead = lane(tone.takeIf { plan.done.isNotEmpty() }, below)
                LeadStep(item, number, last, easier, tone, actions, onLook, lead)
            } else {
                LaterStep(item, number, last, plan.spare(item), actions, lane(line, below))
            }
        }
        sparring?.let { SparringRow(it, onSparring) }
        ThenLine(listOfNotNull(plan.next) + plan.later)
    }
}

/** The one thing after what the card holds, under a hairline: "Then Sat · HIIT 30/30". Nothing with none. */
@Composable
private fun ThenLine(later: List<UpNextItem>) {
    if (later.isEmpty()) return
    Column {
        HorizontalDivider(color = IntervalTheme.palette.line)
        UpNextLater(later, Modifier.padding(vertical = Spacing.space12), count = 1)
    }
}

/**
 * Everything today asked for, done: "Done for today" and what the coach makes of it ([note]) over the ticks, and on
 * a BJJ day the sparring timer still ([sparring]), for the open mat after class.
 */
@Composable
internal fun DoneCard(
    done: List<DoneStep>,
    note: CoachNote?,
    modifier: Modifier = Modifier,
    sparring: SparringSetup? = null,
    onSparring: () -> Unit = {},
) {
    val title = stringResource(Res.string.home_done_today)
    val said = note?.let { coachText(it) }
    val tone = toneColor(DayKind.Done.tone)
    DayColumn(modifier, header = { DayHeroBand(DayArt.Done, tone, title, detail = said) }) {
        done.forEachIndexed { index, step -> DoneRow(step, rail = true, last = index == done.lastIndex) }
        sparring?.let { SparringRow(it, onSparring) }
    }
}

/**
 * A day with nothing asked of it: until when, under it the coach's line ([note]), and the one flow worth doing on a
 * day off behind a quiet Start.
 */
@Composable
internal fun RestCard(next: UpNextItem, note: CoachNote?, actions: HomeActions, modifier: Modifier = Modifier) {
    val flow = restDayFlow
    ListCard(modifier) {
        DayHeroBand(
            DayArt.Rest,
            toneColor(DayKind.Rest.tone),
            stringResource(Res.string.home_rest_until, shortDay(next.day, next.epochDay, midSentence = true)),
            detail = note?.let { coachText(it) },
        )
        QuietRow(
            caption = stringResource(Res.string.home_rest_move),
            name = flow.name,
            detail = joined(listOfNotNull(workoutDescription(flow.config), flow.note)),
            modifier = Modifier.padding(Spacing.space16),
        ) { StartPill(primary = false, onClick = { actions.onStart(flow.name, flow.config) }) }
    }
}

/**
 * What comes after today, with nothing left to today: named under its day, opening a look at it, with a quiet
 * button to do it today all the same, and the one thing after it. The program's day stood back behind a class
 * already logged ([waiting]) is today's still, for spare time. A sport's day has no button: it is logged on its day.
 */
@Composable
internal fun NextCard(
    next: UpNextItem,
    later: List<UpNextItem>,
    waiting: Boolean,
    actions: HomeActions,
    onLook: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DayColumn(modifier) {
        val look = next.preview()?.let { onLook }
        val described = stringResource(Res.string.preview_open_cd, upNextName(next))
        QuietRow(
            caption = if (waiting) {
                stringResource(Res.string.home_spare)
            } else {
                stringResource(Res.string.history_up_next, dayHeading(next.day))
            },
            name = upNextName(next),
            detail = joined(listOfNotNull(upNextMeta(next), upNextFigure(next))),
            modifier = Modifier.padding(vertical = Spacing.space12),
            onClick = look,
            onClickLabel = described,
        ) {
            val label = stringResource(if (waiting) Res.string.home_do_it_now else Res.string.home_do_it_today)
            when (next) {
                is UpNextItem.Planned ->
                    StartPill(primary = false, onClick = { actions.onStart(next.name, next.config) }, label = label)

                is UpNextItem.Flow -> StartPill(
                    primary = false,
                    onClick = { actions.onStart(next.flow.name, next.flow.config) },
                    label = label,
                )

                is UpNextItem.Lift -> StartPill(
                    primary = false,
                    onClick = { actions.onStartLift(next.programDay?.program?.key.takeUnless { next.resume }) },
                    label = label,
                )

                is UpNextItem.SportDay -> Unit
            }
        }
        ThenLine(later)
    }
}

/** The lead's own Log it, under a class that leads the day. */
@Composable
internal fun LogSportButton(sport: Sport, actions: HomeActions, modifier: Modifier = Modifier) {
    AccentButton(stringResource(Res.string.sport_log_it), logSport(sport, actions), modifier)
}

/** Logging [sport] today, with the words the notice says it in: "BJJ class logged". */
@Composable
private fun logSport(sport: Sport, actions: HomeActions): () -> Unit {
    val logged = stringResource(Res.string.notice_sport_logged, sportTitle(sport))
    return { actions.onLogSport(sport, logged) }
}

/**
 * The card the day is laid out on: an optional full-bleed [header] plate at its top, then its rows keeping their
 * own room above and below so a hairline sits between.
 */
@Composable
private fun DayColumn(
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .glassCard(hero = header != null),
    ) {
        header?.invoke()
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.space16, vertical = Spacing.space4),
            content = content,
        )
    }
}

/**
 * The step to do now: its caption, name and what it is, opening a look at it; on a taxed day the easier plan, on
 * unless switched off; and its button, which names no more than the card does: "Start", "Start day 3", "Start day
 * 3, easier", "Resume session", "Log it".
 */
@Composable
private fun LeadStep(
    item: UpNextItem,
    number: Int?,
    last: Boolean,
    easier: Boolean,
    tone: Color,
    actions: HomeActions,
    onLook: () -> Unit,
    lane: Lane? = null,
) {
    val palette = IntervalTheme.palette
    // The easier plan is Lift's to offer for the program's day, before it starts.
    val day = (item as? UpNextItem.Lift)?.takeUnless { it.resume }?.programDay
    val offered = easier && day != null
    var eased by rememberSaveable { mutableStateOf(true) }
    Step(number?.let { StepState.Now(it) }, last, tone = tone, lane = lane) {
        LeadHeading(item, tone, item.preview()?.let { onLook })
        if (offered) {
            ListCard(Modifier.padding(top = Spacing.space8), fill = palette.surfaceVariant) {
                ToggleRow(
                    stringResource(Res.string.home_easier_title),
                    stringResource(Res.string.home_easier_what),
                    checked = eased,
                    onToggle = { eased = !eased },
                )
            }
        }
        val button = Modifier.fillMaxWidth().padding(top = Spacing.space12)
        val start = stringResource(Res.string.history_start)
        when (item) {
            is UpNextItem.Planned -> StartButton(
                { actions.onStart(item.name, item.config) },
                button,
                label = start,
                trailing = upNextLength(item),
                color = palette.fillOf(tone),
            )

            is UpNextItem.Lift -> {
                val program = item.programDay?.program?.key
                StartButton(
                    {
                        if (offered && eased && program != null) {
                            actions.onStartLiftEasier(program)
                        } else {
                            actions.onStartLift(program.takeUnless { item.resume })
                        }
                    },
                    button,
                    label = liftStartLabel(item, day, eased = offered && eased),
                    trailing = item.minutes?.let { stringResource(Res.string.home_about_minutes, it) },
                    color = palette.fillOf(tone),
                )
            }

            is UpNextItem.SportDay -> LogSportButton(item.sport, actions, button)

            // Started as any workout is, and known for the flow it is by its shape.
            is UpNextItem.Flow -> StartButton(
                { actions.onStart(item.flow.name, item.flow.config) },
                button,
                label = start,
                trailing = upNextLength(item),
                color = palette.fillOf(tone),
            )
        }
        // What is coming, to scan before Start. Left out with large text, as the plate is, so Start stays in view.
        val figures = item.figures
        if (figures.size >= MIN_FIGURES && !isLargeText()) {
            FigureStrip(figures, Modifier.padding(top = Spacing.space12))
        }
        val planId = item.movablePlan
        val putOff = stringResource(Res.string.notice_program_put_off, upNextTitle(item))
        when {
            planId != null -> ChipButton(
                stringResource(Res.string.home_not_today),
                onClick = { actions.onNotToday(planId) },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = Spacing.space12),
            )

            // The program's day with no plan has no day to move: it is put off to tomorrow.
            item.isProgramUnplanned -> ChipButton(
                stringResource(Res.string.home_not_today),
                onClick = { actions.onPutOffProgram(putOff) },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = Spacing.space12),
            )
        }
    }
}

/** A strip of fewer stills than this is a stray picture or two, so the step shows none. */
private const val MIN_FIGURES = 2

/**
 * The stills of what the step holds, in order, each figure once: a flow's moves that are Lift's exercises, the
 * lifts of a program's day. None for a workout of intervals, a sport, or a free session.
 */
private val UpNextItem.figures: List<ExerciseRep>
    get() = when (this) {
        is UpNextItem.Flow -> flow.moves.mapNotNull { it.rep }
        is UpNextItem.Lift -> programDay?.takeUnless { resume }?.blocks.orEmpty().mapNotNull { it.exercise.rep }
        is UpNextItem.Planned, is UpNextItem.SportDay -> emptyList()
    }.distinct()

/**
 * The followed program's day with no plan of a session on Lift behind it, and none under way: "Not today" puts it
 * off.
 */
private val UpNextItem.isProgramUnplanned: Boolean
    get() = this is UpNextItem.Lift && planId == null && !resume && programDay != null

/**
 * The plan behind a step that "Not today" can move to a day after: an interval workout planned or a session on
 * Lift planned, not one under way. A sport keeps its day, and the program's day unplanned and a flow have no plan.
 */
private val UpNextItem.movablePlan: Long?
    get() = when (this) {
        is UpNextItem.Planned -> planId
        is UpNextItem.Lift -> planId.takeUnless { resume }
        is UpNextItem.SportDay, is UpNextItem.Flow -> null
    }

/**
 * A step after the first: its name over what it is, with a quiet button of its own. The program's day stood back
 * behind a class ([spare]) says it is for spare time, and is done now from "Do it now".
 */
@Composable
private fun LaterStep(
    item: UpNextItem,
    number: Int?,
    last: Boolean,
    spare: Boolean,
    actions: HomeActions,
    lane: Lane? = null,
) {
    Step(number?.let { StepState.Later(it) }, last, lane = lane) {
        QuietRow(
            caption = stringResource(Res.string.home_spare).takeIf { spare },
            name = upNextName(item),
            detail = when (item) {
                is UpNextItem.SportDay -> stringResource(Res.string.sport_counts)

                is UpNextItem.Lift -> item.programDay?.let { day ->
                    joined(listOfNotNull(item.minutes?.let { estimateLine(it) }, programDayLine(day)))
                } ?: stringResource(Res.string.history_lift_any)

                is UpNextItem.Planned -> stringResource(
                    Res.string.common_joined,
                    workoutDescription(item.config),
                    formatClock(item.config.totalSeconds),
                )

                is UpNextItem.Flow -> workoutDescription(item.flow.config)
            },
            shape = item.shape,
        ) {
            // One width, so the buttons down the card end level and start level.
            val pill = Modifier.widthIn(min = IntervalSizes.stepButton)
            when (item) {
                is UpNextItem.SportDay -> StartPill(
                    primary = false,
                    onClick = logSport(item.sport, actions),
                    modifier = pill,
                    label = stringResource(Res.string.sport_log_it),
                )

                is UpNextItem.Lift -> StartPill(
                    primary = false,
                    onClick = { actions.onStartLift(item.programDay?.program?.key.takeUnless { item.resume }) },
                    modifier = pill,
                    label = stringResource(
                        when {
                            item.resume -> Res.string.home_resume_session
                            spare -> Res.string.home_do_it_now
                            else -> Res.string.history_start
                        },
                    ),
                )

                is UpNextItem.Planned ->
                    StartPill(primary = false, onClick = { actions.onStart(item.name, item.config) }, modifier = pill)

                is UpNextItem.Flow -> StartPill(
                    primary = false,
                    onClick = { actions.onStart(item.flow.name, item.flow.config) },
                    modifier = pill,
                )
            }
        }
    }
}

/** Something done today: its tick, its name over its kind, and how long it ran. Read as one row, done. */
@Composable
private fun DoneRow(step: DoneStep, rail: Boolean, last: Boolean, lane: Lane? = null) {
    val palette = IntervalTheme.palette
    val done = stringResource(Res.string.home_done_cd)
    val name = when (step) {
        is DoneStep.Workout -> step.name ?: workoutDescription(step.config)
        is DoneStep.Session -> step.title.ifBlank { stringResource(Res.string.history_lift_session) }
        is DoneStep.SportLogged -> sportTitle(step.sport)
    }
    val detail = when (step) {
        is DoneStep.Workout -> stringResource(
            when {
                step.config.activity == Activity.Mobility -> Res.string.history_kind_mobility
                step.config.isSparring -> Res.string.history_kind_sparring
                else -> Res.string.history_kind_conditioning
            },
        )

        is DoneStep.Session -> stringResource(Res.string.history_kind_strength)

        is DoneStep.SportLogged -> joined(
            listOf(stringResource(Res.string.home_done_logged), stringResource(Res.string.sport_counts)),
        )
    }
    val total = when (step) {
        is DoneStep.Workout -> formatClock(step.elapsedSeconds)
        is DoneStep.Session -> formatElapsed(step.elapsedSeconds)
        is DoneStep.SportLogged -> null
    }
    Step(
        StepState.Done.takeIf { rail },
        last,
        Modifier.semantics(mergeDescendants = true) { stateDescription = done },
        lane = lane,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, style = IntervalTheme.type.label, color = palette.text)
                JoinedText(detail, style = IntervalTheme.type.meta, color = palette.textDim)
            }
            // Under the label's weight, so a time done never outweighs the name of the step to do now.
            total?.let { Text(it, style = IntervalTheme.type.label, color = palette.textDim) }
        }
    }
}

/**
 * A quiet row: an optional [caption] over a [name], a line of [detail] and an interval workout's [shape], which
 * open a look where [onClick] is given, and the row's own [button] at its end.
 */
@Composable
internal fun QuietRow(
    caption: String?,
    name: String,
    detail: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    shape: IntervalConfig? = null,
    button: @Composable () -> Unit,
) {
    val palette = IntervalTheme.palette
    // With large text the button goes under the words rather than squeeze them to a few letters a line.
    BesideOrUnder(
        main = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (onClick != null) {
                            Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                caption?.let { Text(it, style = IntervalTheme.type.caption, color = palette.textDim) }
                Text(name, style = IntervalTheme.type.label, color = palette.text)
                JoinedText(detail, style = IntervalTheme.type.meta, color = palette.textDim)
                shape?.let { MiniTimeline(it, Modifier.padding(top = Spacing.space8), work = palette.workMark) }
            }
        },
        trailing = button,
        gap = Spacing.space12,
        modifier = modifier.fillMaxWidth(),
        mainMinWidth = longestWordWidth(name, IntervalTheme.type.label),
        under = isLargeText(),
    )
}

/** How a step's mark is drawn: ticked, the one to do now, or one for later; the last two by their number. */
private sealed interface StepState {
    data object Done : StepState

    data class Now(val number: Int) : StepState

    data class Later(val number: Int) : StepState
}

/**
 * One step of the day: its mark at the start and its content beside it, with a hairline under it unless it is the
 * [last]. With no [state] the day has one thing to it, and the step is its content alone. [tone] is the day's
 * colour, which the step to do now wears.
 */
@Composable
private fun Step(
    state: StepState?,
    last: Boolean,
    modifier: Modifier = Modifier,
    tone: Color = IntervalTheme.palette.accent,
    lane: Lane? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val mark = stepMarkSize()
    val laneModifier = if (lane == null) {
        Modifier
    } else {
        Modifier.drawBehind {
            val x = mark.width.toPx() / 2
            val stroke = Sizes.border.toPx()
            val gap = Spacing.space4.toPx()
            val top = Spacing.space12.toPx()
            lane.above?.let { drawLine(it, Offset(x, 0f), Offset(x, top - gap), stroke) }
            lane.below?.let { drawLine(it, Offset(x, top + mark.height.toPx() + gap), Offset(x, size.height), stroke) }
        }
    }
    Column(modifier.fillMaxWidth().then(laneModifier)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = Spacing.space12),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
        ) {
            state?.let { StepMark(it, tone) }
            Column(Modifier.weight(1f), content = content)
        }
        // Beside the lane, never through it.
        if (!last) {
            HorizontalDivider(
                Modifier.padding(start = if (lane == null) 0.dp else mark.width + Spacing.space12),
                color = IntervalTheme.palette.line,
            )
        }
    }
}

/**
 * A step's mark, in the room two digits take: a check on the accent once done, its number in the day's colour for
 * the one to do now ("01"), dim for one after. The room is the wider of [IntervalSizes.stepNumber] and "00" as the
 * number is set, so with large text the digits stay on one line and every row's words still start level.
 */
@Composable
private fun StepMark(state: StepState, tone: Color, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val style = IntervalTheme.type.value
    // The order is read from the rows themselves; a done row says so as its state.
    Box(modifier.width(stepMarkSize().width).clearAndSetSemantics {}, contentAlignment = Alignment.TopCenter) {
        when (state) {
            StepState.Done -> Box(
                Modifier
                    .size(Sizes.icon)
                    .clip(CircleShape)
                    .background(palette.tint(palette.restMark))
                    .border(Sizes.hairline, palette.line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    IntervalIcons.Check,
                    null,
                    tint = palette.restMark,
                    modifier = Modifier.size(Sizes.chipIcon),
                )
            }

            is StepState.Now -> Text(stepNumber(state.number), style = style, color = tone, maxLines = 1)

            is StepState.Later -> Text(stepNumber(state.number), style = style, color = palette.textDim, maxLines = 1)
        }
    }
}

/** A step's number in two digits, so the ninth and the tenth take the same room. */
internal fun stepNumber(number: Int): String = number.toString().padStart(2, '0')
