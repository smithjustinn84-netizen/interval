package dev.justinsmith.lift.programs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.justinsmith.interval.ui.AccentButton
import dev.justinsmith.interval.ui.Arrival
import dev.justinsmith.interval.ui.BackAction
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.GroupLabel
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.LocalNotices
import dev.justinsmith.interval.ui.LocalWeightUnit
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.RowDivider
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StandardEasing
import dev.justinsmith.interval.ui.StatFigure
import dev.justinsmith.interval.ui.StatTiles
import dev.justinsmith.interval.ui.TabGrid
import dev.justinsmith.interval.ui.TextScaleAtMost
import dev.justinsmith.interval.ui.effortWord
import dev.justinsmith.interval.ui.pressScale
import dev.justinsmith.interval.ui.rememberEntrance
import dev.justinsmith.lift.domain.DayStanding
import dev.justinsmith.lift.domain.Followed
import dev.justinsmith.lift.domain.NextCycle
import dev.justinsmith.lift.domain.Program
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.domain.ProgramProgress
import dev.justinsmith.lift.domain.builtInPrograms
import dev.justinsmith.lift.domain.formatGroupedNumber
import dev.justinsmith.lift.domain.programProgress
import dev.justinsmith.lift.session.resources.Res
import dev.justinsmith.lift.session.resources.common_joined
import dev.justinsmith.lift.session.resources.notice_program_followed
import dev.justinsmith.lift.session.resources.program_day_before_copy
import dev.justinsmith.lift.session.resources.program_day_cd
import dev.justinsmith.lift.session.resources.program_day_done
import dev.justinsmith.lift.session.resources.program_day_done_before
import dev.justinsmith.lift.session.resources.program_day_missed
import dev.justinsmith.lift.session.resources.program_day_next
import dev.justinsmith.lift.session.resources.program_day_to_come
import dev.justinsmith.lift.session.resources.program_days_before_copy
import dev.justinsmith.lift.session.resources.program_days_done
import dev.justinsmith.lift.session.resources.program_days_done_label
import dev.justinsmith.lift.session.resources.program_days_left_label
import dev.justinsmith.lift.session.resources.program_finished
import dev.justinsmith.lift.session.resources.program_open_session_cd
import dev.justinsmith.lift.session.resources.program_preview_day
import dev.justinsmith.lift.session.resources.program_records_set
import dev.justinsmith.lift.session.resources.program_resume_session
import dev.justinsmith.lift.session.resources.program_sets_done
import dev.justinsmith.lift.session.resources.program_start_day
import dev.justinsmith.lift.session.resources.program_up_next
import dev.justinsmith.lift.session.resources.program_week
import dev.justinsmith.lift.session.resources.session_moved
import dev.justinsmith.lift.session.resources.summary_reps
import dev.justinsmith.lift.ui.LiftSizes
import dev.justinsmith.lift.ui.RecordRow
import dev.justinsmith.lift.ui.programName
import dev.justinsmith.lift.ui.unitLabel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * What the Program page does: start its next day (or go back to the session in progress), open a day's session, follow
 * the program again, follow the next one its recap calls for, or pick another, and go back.
 */
data class ProgramProgressActions(
    val onStart: () -> Unit = {},
    val onOpenSession: (uid: String) -> Unit = {},
    val onFollowAgain: () -> Unit = {},
    val onFollow: (Program) -> Unit = {},
    val onPickAnother: () -> Unit = {},
    val onBack: () -> Unit = {},
)

@Composable
fun ProgramProgressRoute(
    onStartSession: () -> Unit,
    onOpenSession: (uid: String) -> Unit,
    onPickAnother: () -> Unit,
    onBack: () -> Unit,
) {
    val viewModel = koinViewModel<ProgramProgressViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val notices = LocalNotices.current
    val followedText = stringResource(
        Res.string.notice_program_followed,
        state.progress?.let { programName(it.program) }.orEmpty(),
    )
    val nextName = (state.recap?.next as? NextCycle.MoveOn)?.program?.let { programName(it) }.orEmpty()
    val followedNextText = stringResource(Res.string.notice_program_followed, nextName)
    ProgramProgressScreen(
        state,
        ProgramProgressActions(
            onStart = {
                viewModel.start()
                onStartSession()
            },
            onOpenSession = onOpenSession,
            onFollowAgain = {
                notices.show(followedText)
                viewModel.followAgain()
            },
            onFollow = { program ->
                notices.show(followedNextText)
                viewModel.follow(program)
            },
            onPickAnother = onPickAnother,
            onBack = onBack,
        ),
    )
}

/**
 * The program followed: where it stands, a map of its days by week, what its next day holds and each day done (a tap
 * opens its session), with the next day's Start pinned under them; once every day is done, its recap: what it came to,
 * the next cycle as a coach would call it (with its button, and a way to another program), how each lift moved and the
 * records set, ahead of the days. On a wider window the days done sit beside the map. Once nothing is followed the
 * page goes back.
 */
@Composable
fun ProgramProgressScreen(
    state: ProgramProgressUiState,
    actions: ProgramProgressActions,
    modifier: Modifier = Modifier,
) {
    val progress = state.progress
    val back by rememberUpdatedState(actions.onBack)
    LaunchedEffect(progress == null) { if (progress == null) back() }
    if (progress == null) return
    val entrance = rememberEntrance()
    val card = Modifier.padding(horizontal = Spacing.space16, vertical = Spacing.space4)
    val next = progress.next
    TabGrid(
        programName(progress.program),
        modifier,
        navigation = { BackAction(actions.onBack) },
        bottomBar = if (next == null) null else ({ StartNext(next, state.inProgress, actions.onStart) }),
    ) {
        item(key = "standing") { Arrival(entrance, STANDING_STEP) { Standing(progress, card) } }
        state.recap?.let { recap ->
            item(key = "next", span = StaggeredGridItemSpan.FullLine) {
                Arrival(entrance, MAP_STEP) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        NextCycleCard(recap, actions, card.widthIn(max = Sizes.content))
                    }
                }
            }
            if (recap.lifts.isNotEmpty()) {
                item(key = "lifts") { Arrival(entrance, DONE_STEP) { LiftChanges(recap.lifts, card) } }
            }
        }
        item(key = "map") { Arrival(entrance, MAP_STEP) { ListCard(card) { DayMap(progress) } } }
        next?.let { day -> item(key = "nextDay") { Arrival(entrance, MAP_STEP) { NextDay(day, card) } } }
        if (progress.finished && progress.records.isNotEmpty()) {
            item(key = "records") {
                Arrival(entrance, DONE_STEP) {
                    Column(card) {
                        GroupLabel(stringResource(Res.string.program_records_set))
                        ListCard {
                            progress.records.forEachIndexed { i, record ->
                                if (i > 0) RowDivider()
                                RecordRow(record)
                            }
                        }
                    }
                }
            }
        }
        if (state.rows.isNotEmpty()) {
            item(key = "done") { Arrival(entrance, DONE_STEP) { DaysDone(state, actions.onOpenSession, card) } }
        }
    }
}

private const val STANDING_STEP = 0
private const val MAP_STEP = 1
private const val DONE_STEP = 2

/** The weight moved is the longest figure of the three, and takes the room to match. */
private const val MOVED_SHARE = 1.35f

/** The next day's Start, or the way back to a session left open, which has to end before another begins. */
@Composable
private fun StartNext(next: ProgramDay, inProgress: Boolean, onStart: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.space16, vertical = Spacing.space12),
        contentAlignment = Alignment.Center,
    ) {
        AccentButton(
            if (inProgress) {
                stringResource(Res.string.program_resume_session)
            } else {
                stringResource(Res.string.program_start_day, next.number)
            },
            onStart,
            Modifier.widthIn(max = Sizes.content).fillMaxWidth(),
        )
    }
}

/** What the next day holds: "Up next · Day 3" over its lifts and how much of each. */
@Composable
private fun NextDay(day: ProgramDay, modifier: Modifier = Modifier) {
    Column(modifier) {
        GroupLabel(
            stringResource(
                Res.string.common_joined,
                stringResource(Res.string.program_up_next),
                stringResource(Res.string.program_preview_day, day.number),
            ),
        )
        ListCard { DayBlocks(day.blocks) }
    }
}

/** The day to do next and the days done and left; once finished, the days, reps and weight the program came to. */
@Composable
private fun Standing(progress: ProgramProgress, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val next = progress.next
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        // The day to do is said by its ring on the map, over what it holds and on Start.
        if (next == null) {
            GroupLabel(stringResource(Res.string.program_finished))
            val unit = LocalWeightUnit.current
            StatTiles(
                listOf(
                    StatFigure(stringResource(Res.string.program_days_done_label), progress.lastDay.toString()),
                    StatFigure(stringResource(Res.string.summary_reps), formatGroupedNumber(progress.reps.toDouble())),
                    StatFigure(
                        stringResource(Res.string.session_moved),
                        formatGroupedNumber(progress.tonnage(unit)),
                        unit = unitLabel(unit),
                        share = MOVED_SHARE,
                    ),
                ),
            )
        } else {
            StatTiles(
                listOf(
                    StatFigure(stringResource(Res.string.program_days_done_label), progress.lastDay.toString()),
                    StatFigure(stringResource(Res.string.program_days_left_label), progress.daysLeft.toString()),
                ),
            )
        }
    }
}

/** Every day of the program, a row a week, each by its number: done days filled, the next ringed, the rest quiet. */
@Composable
private fun DayMap(progress: ProgramProgress) {
    val program = progress.program
    Column(Modifier.padding(Spacing.space16), verticalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        for (week in 1..program.weeks) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.program_week, week),
                    style = IntervalTheme.type.caption,
                    color = IntervalTheme.palette.textDim,
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.space4)) {
                    val first = (week - 1) * program.daysPerWeek + 1
                    for (day in first until first + program.daysPerWeek) DayMark(day, progress.standing(day))
                }
            }
        }
    }
}

/**
 * A day on the map, read out as "Day 3: next": its number, or a check once it is done. It fills in as the day is done,
 * rather than switching.
 */
@Composable
private fun DayMark(number: Int, standing: DayStanding) {
    val palette = IntervalTheme.palette
    val fill = when (standing) {
        DayStanding.Done, DayStanding.DoneBefore -> palette.accentFill
        DayStanding.Next -> palette.accentTint
        DayStanding.Missed, DayStanding.ToCome -> palette.surfaceVariant
    }
    val ring = when (standing) {
        DayStanding.Next -> palette.accent
        DayStanding.Missed -> palette.textDim
        DayStanding.Done, DayStanding.DoneBefore, DayStanding.ToCome -> null
    }
    val ink = when (standing) {
        DayStanding.Done, DayStanding.DoneBefore -> palette.onFill(palette.accentFill)
        DayStanding.Next -> palette.text
        DayStanding.Missed, DayStanding.ToCome -> palette.textDim
    }
    val word = stringResource(
        when (standing) {
            DayStanding.DoneBefore -> Res.string.program_day_done_before
            DayStanding.Done -> Res.string.program_day_done
            DayStanding.Missed -> Res.string.program_day_missed
            DayStanding.Next -> Res.string.program_day_next
            DayStanding.ToCome -> Res.string.program_day_to_come
        },
    )
    val description = stringResource(Res.string.program_day_cd, number, word)
    val dot by animateColorAsState(fill, tween(Motion.STATE_MILLIS, easing = StandardEasing), label = "day")
    Box(
        Modifier
            .size(LiftSizes.programDayMark)
            .clip(Corners.full)
            .drawBehind { drawRect(dot) }
            .then(if (ring != null) Modifier.border(Sizes.border, ring, Corners.full) else Modifier)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (standing == DayStanding.Done || standing == DayStanding.DoneBefore) {
            Icon(IntervalIcons.Check, null, tint = ink, modifier = Modifier.size(Sizes.chipIcon))
        } else {
            // The mark keeps its size, so its number does whatever the text's; the page says the day in words.
            TextScaleAtMost(1f) { Text(number.toString(), style = IntervalTheme.type.caption, color = ink) }
        }
    }
}

/** Each day done, oldest first, with its date and the sets done of those planned; a tap opens its session. */
@Composable
private fun DaysDone(
    state: ProgramProgressUiState,
    onOpenSession: (uid: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = IntervalTheme.palette
    val before = remember(state.rows) { state.rows.count { it.day.session == null } }
    val logged = remember(state.rows) { state.rows.filter { it.day.session != null } }
    Column(modifier) {
        GroupLabel(stringResource(Res.string.program_days_done))
        ListCard {
            if (before > 0) {
                Column(Modifier.padding(Spacing.space16)) {
                    Text(
                        if (before == 1) {
                            stringResource(Res.string.program_preview_day, 1)
                        } else {
                            stringResource(Res.string.program_days_before_copy, before)
                        },
                        style = IntervalTheme.type.label,
                        color = palette.text,
                    )
                    Text(
                        stringResource(Res.string.program_day_before_copy),
                        style = IntervalTheme.type.meta,
                        color = palette.textDim,
                    )
                }
            }
            logged.forEachIndexed { i, row ->
                if (i > 0 || before > 0) RowDivider()
                DoneRow(row, onOpenSession)
            }
        }
    }
}

/** "Day 7" over its date, "9 of 9 sets" and how hard it felt when that was said, opened by a tap. */
@Composable
private fun DoneRow(row: DoneRow, onOpenSession: (uid: String) -> Unit) {
    val palette = IntervalTheme.palette
    val uid = row.day.session?.uid ?: return
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(
                interaction,
                LocalIndication.current,
                onClickLabel = stringResource(Res.string.program_open_session_cd),
                role = Role.Button,
            ) { onOpenSession(uid) }
            .pressScale(interaction)
            .padding(start = Spacing.space16, top = Spacing.space16, bottom = Spacing.space16, end = Spacing.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.program_preview_day, row.day.number),
                style = IntervalTheme.type.label,
                color = palette.text,
            )
            val sets = stringResource(
                Res.string.common_joined,
                row.date,
                stringResource(Res.string.program_sets_done, row.day.setsDone, row.day.setsPlanned),
            )
            val effort = row.day.session?.effort?.let { effortWord(it.level) }
            Text(
                effort?.let { stringResource(Res.string.common_joined, sets, it) } ?: sets,
                style = IntervalTheme.type.meta,
                color = palette.textDim,
            )
        }
        Icon(
            IntervalIcons.Chevron,
            contentDescription = null,
            tint = palette.textDim,
            modifier = Modifier.size(Sizes.icon),
        )
    }
}

@PreviewFormFactors
@Composable
private fun ProgramProgressPreview() {
    IntervalTheme {
        ProgramProgressScreen(
            ProgramProgressUiState(programProgress(Followed(builtInPrograms.first(), 0, daysBefore = 4), emptyList())),
            ProgramProgressActions(),
        )
    }
}

@PreviewFormFactors
@Composable
private fun ProgramProgressNotBegunPreview() {
    IntervalTheme {
        ProgramProgressScreen(
            ProgramProgressUiState(programProgress(Followed(builtInPrograms.first(), 0), emptyList())),
            ProgramProgressActions(),
        )
    }
}
