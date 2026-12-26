package dev.justinsmith.lift.session

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.justinsmith.interval.ui.ChipButton
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.JoinedText
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.LocalNotices
import dev.justinsmith.interval.ui.NoticeAction
import dev.justinsmith.interval.ui.QuietTextButton
import dev.justinsmith.interval.ui.RowDivider
import dev.justinsmith.interval.ui.SecondaryButton
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.fadeThroughContent
import dev.justinsmith.lift.domain.DEFAULT_BAR_KG
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.session.resources.Res
import dev.justinsmith.lift.session.resources.common_joined
import dev.justinsmith.lift.session.resources.density_cap
import dev.justinsmith.lift.session.resources.hold_time_it
import dev.justinsmith.lift.session.resources.log_fewer_reps
import dev.justinsmith.lift.session.resources.log_less_time
import dev.justinsmith.lift.session.resources.log_more_reps
import dev.justinsmith.lift.session.resources.log_more_time
import dev.justinsmith.lift.session.resources.next_change
import dev.justinsmith.lift.session.resources.next_day_done
import dev.justinsmith.lift.session.resources.next_emom_log
import dev.justinsmith.lift.session.resources.next_plan
import dev.justinsmith.lift.session.resources.next_progress
import dev.justinsmith.lift.session.resources.next_skip
import dev.justinsmith.lift.session.resources.next_title
import dev.justinsmith.lift.session.resources.notice_block_skipped
import dev.justinsmith.lift.session.resources.session_undo
import dev.justinsmith.lift.ui.BarbellDiagram
import dev.justinsmith.lift.ui.Stepper
import dev.justinsmith.lift.ui.countLine
import dev.justinsmith.lift.ui.emomLine
import dev.justinsmith.lift.ui.liftName
import dev.justinsmith.lift.ui.sideName
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * In a program day: the next planned set under a figure doing its lift ([NextFigure]), its load a tap a step
 * lighter or heavier for the rest of its block, its reps for this set alone, and what was lifted last time; the
 * session's foot logs the set or starts its EMOM, which the card can also log as done without its clock. How to (or a
 * tap on the figure) opens the exercise's page; Change opens its block to change for today, Skip lift skips the rest
 * of it, and Today's plan lists every block.
 */
@Composable
internal fun UpNextCard(
    state: SessionUiState,
    actions: SessionActions,
    onChange: (Int) -> Unit,
    onPlan: () -> Unit,
    modifier: Modifier = Modifier,
    onTimeIt: (() -> Unit)? = null,
    celebrating: Long? = null,
) {
    val palette = IntervalTheme.palette
    // Each set logged fades the card through to the next; the last fades it through to the day's done.
    AnimatedContent(
        targetState = state.upNext,
        modifier = modifier,
        transitionSpec = { fadeThroughContent() },
        contentKey = { it?.number ?: NO_NEXT },
        label = "upNext",
    ) { next ->
        if (next == null) {
            Column {
                if (state.dayDone) {
                    Text(
                        stringResource(Res.string.next_day_done),
                        style = IntervalTheme.type.body,
                        color = palette.textDim,
                        modifier = Modifier.padding(vertical = Spacing.space8),
                    )
                    if (state.plan.any { it.open }) ChipButton(stringResource(Res.string.next_plan), onPlan)
                }
            }
        } else {
            NextSetCard(next, state, actions, onChange, onPlan, onTimeIt, celebrating)
        }
    }
}

/** The key of [UpNextCard]'s content once nothing is next. */
private const val NO_NEXT = -1

@Composable
private fun NextSetCard(
    next: UpNext,
    state: SessionUiState,
    actions: SessionActions,
    onChange: (Int) -> Unit,
    onPlan: () -> Unit,
    onTimeIt: (() -> Unit)?,
    celebrating: Long?,
) {
    val palette = IntervalTheme.palette
    val notices = LocalNotices.current
    val set = next.set
    val undo = stringResource(Res.string.session_undo)
    val skipped = stringResource(Res.string.notice_block_skipped, liftName(set.exercise, set.double))
    ListCard(Modifier.padding(top = Spacing.space8)) {
        NextFigure(set.exercise, set.double, actions.onOpenExercise, celebrating)
        Column(Modifier.padding(Spacing.space16), verticalArrangement = Arrangement.spacedBy(Spacing.space4)) {
            Text(
                stringResource(
                    Res.string.common_joined,
                    stringResource(Res.string.next_title),
                    // A density block's one planned set is its whole cap: its minutes, not "1 of 1 sets".
                    next.densityMinutes?.let { stringResource(Res.string.density_cap, it) }
                        ?: stringResource(Res.string.next_progress, next.number, next.total),
                ),
                style = IntervalTheme.type.caption,
                color = palette.textDim,
            )
            LiftHeading(set.exercise, set.double, actions.onOpenExercise)
            FaultsNote(set.exercise)
            next.superset?.let { place ->
                JoinedText(
                    supersetLine(place, next.toPartner, next.switchRest, next.round, next.rounds),
                    style = IntervalTheme.type.meta,
                    color = palette.accent,
                )
            }
            NextLoad(next, state, actions)
            LastTimeLine(next.lastTime)
            if (set.held && onTimeIt != null) {
                SecondaryButton(
                    stringResource(Res.string.hold_time_it),
                    onTimeIt,
                    Modifier.fillMaxWidth().padding(top = Spacing.space4),
                )
            }
            NextOptions(
                onChange = { onChange(next.block) },
                onSkip = {
                    val blockIndex = next.block
                    actions.onSkipBlock(blockIndex)
                    notices.show(skipped, NoticeAction(undo) { actions.onUnskipBlock(blockIndex) })
                },
                onPlan = onPlan,
            )
        }
        next.emomMinutes?.let { minutes ->
            // The EMOM done with its clock off, or run on it without Set done: its sets, logged in one go. Across the
            // card's foot, apart from what changes the set, as it is a way round the clock Start EMOM runs.
            RowDivider()
            QuietTextButton(
                pluralStringResource(Res.plurals.next_emom_log, minutes, minutes),
                actions.onLogPlannedEmom,
                Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * What else can be done about the next set, all of it rarer than doing it: small pills in a row, so the set and its
 * action at the foot stay the page's.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NextOptions(onChange: () -> Unit, onSkip: () -> Unit, onPlan: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = Spacing.space12),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
        verticalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        ChipButton(stringResource(Res.string.next_change), onChange)
        ChipButton(stringResource(Res.string.next_skip), onSkip)
        ChipButton(stringResource(Res.string.next_plan), onPlan)
    }
}

/**
 * The next set's load, large, with Lighter and Heavier a step either way ([LoadStep]), then how much of it, "× 10 ·
 * Left", with fewer and more for a set that came out short or went over: for that set alone, where the load's step
 * is the rest of its block's. With no load to change, the mat or a band not yet known, only how much; an EMOM's or a
 * density block's reps are every round's, so they don't step, and an EMOM says its minutes with them.
 */
@Composable
private fun ColumnScope.NextLoad(next: UpNext, state: SessionUiState, actions: SessionActions) {
    val set = next.set
    LoadStep(next.load, state, actions.onStepLoad)
    (next.load as? Load.Bar)?.let { barLoad ->
        BarbellDiagram(barLoad.kg, state.bar ?: DEFAULT_BAR_KG, Modifier.padding(vertical = Spacing.space4))
    }
    val count = countLine(if (set.held) 0 else set.reps, set.side, set.reps.takeIf { set.held })
    if (next.countSteps) {
        val (least, most) = if (set.held) {
            SetDraft.SECONDS_STEP to SetDraft.MAX_SECONDS
        } else {
            1 to SetDraft.MAX_REPS
        }
        Stepper(
            count,
            fewer = stringResource(if (set.held) Res.string.log_less_time else Res.string.log_fewer_reps),
            more = stringResource(if (set.held) Res.string.log_more_time else Res.string.log_more_reps),
            canLower = set.reps > least,
            canRaise = set.reps < most,
            onStep = actions.onStepCount,
            modifier = Modifier.padding(top = Spacing.space8),
            compact = true,
        )
    } else {
        // An EMOM says what its Start runs: "× 10" alone left its minutes to a line of sets.
        val words = next.emomMinutes?.let { minutes ->
            val line = emomLine(minutes, set.reps)
            set.side?.let { stringResource(Res.string.common_joined, line, sideName(it)) } ?: line
        }
        Text(
            words ?: count,
            style = if (words == null) IntervalTheme.type.value else IntervalTheme.type.label,
            color = IntervalTheme.palette.text,
        )
    }
}
