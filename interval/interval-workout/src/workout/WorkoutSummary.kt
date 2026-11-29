package dev.justinsmith.interval.workout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import dev.justinsmith.interval.model.PerceivedEffort
import dev.justinsmith.interval.model.SnatchCount
import dev.justinsmith.interval.platform.HeartRate
import dev.justinsmith.interval.platform.Recovery
import dev.justinsmith.interval.platform.heartRateZone
import dev.justinsmith.interval.platform.prefersReducedMotion
import dev.justinsmith.interval.presets.PresetDraft
import dev.justinsmith.interval.presets.PresetEditorHost
import dev.justinsmith.interval.presets.rememberPresetDraft
import dev.justinsmith.interval.timer.Preset
import dev.justinsmith.interval.timer.WeekStanding
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.interval.ui.Burst
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.EnterEasing
import dev.justinsmith.interval.ui.FinishHaptic
import dev.justinsmith.interval.ui.HeartRateChart
import dev.justinsmith.interval.ui.HeartReading
import dev.justinsmith.interval.ui.HowWasIt
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalSizes
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.JoinedText
import dev.justinsmith.interval.ui.LocalRestingHeartRate
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.ProgressRing
import dev.justinsmith.interval.ui.QuietTextButton
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StandardEasing
import dev.justinsmith.interval.ui.StreakBadge
import dev.justinsmith.interval.ui.TextScaleAtMost
import dev.justinsmith.interval.ui.ZoneBreakdown
import dev.justinsmith.interval.ui.countUp
import dev.justinsmith.interval.ui.effortWord
import dev.justinsmith.interval.ui.fadeWhenMoreBelow
import dev.justinsmith.interval.ui.presetNameOrCustom
import dev.justinsmith.interval.ui.rememberEntrance
import dev.justinsmith.interval.ui.risingEnter
import dev.justinsmith.interval.ui.sheenSweep
import dev.justinsmith.interval.ui.workoutDescription
import dev.justinsmith.interval.workout.resources.Res
import dev.justinsmith.interval.workout.resources.common_joined
import dev.justinsmith.interval.workout.resources.history_streak
import dev.justinsmith.interval.workout.resources.summary_goal_met
import dev.justinsmith.interval.workout.resources.summary_how_was_it
import dev.justinsmith.interval.workout.resources.summary_note_placeholder
import dev.justinsmith.interval.workout.resources.summary_week_count
import dev.justinsmith.interval.workout.resources.summary_week_of_goal
import dev.justinsmith.interval.workout.resources.workout_close
import dev.justinsmith.interval.workout.resources.workout_done
import dev.justinsmith.interval.workout.resources.workout_ended
import dev.justinsmith.interval.workout.resources.workout_heart_average_peak
import dev.justinsmith.interval.workout.resources.workout_heart_load
import dev.justinsmith.interval.workout.resources.workout_heart_recovery
import dev.justinsmith.interval.workout.resources.workout_repeat
import dev.justinsmith.interval.workout.resources.workout_save_preset
import dev.justinsmith.interval.workout.resources.workout_saved
import dev.justinsmith.interval.workout.resources.workout_share
import dev.justinsmith.interval.workout.resources.workout_stat_calories
import dev.justinsmith.interval.workout.resources.workout_stat_moves
import dev.justinsmith.interval.workout.resources.workout_stat_rounds
import dev.justinsmith.interval.workout.resources.workout_stat_rounds_value
import dev.justinsmith.interval.workout.resources.workout_stat_time
import dev.justinsmith.interval.workout.resources.workout_summary_ended
import dev.justinsmith.interval.workout.resources.workout_summary_finished
import dev.justinsmith.interval.workout.resources.workout_summary_moves
import dev.justinsmith.interval.workout.resources.workout_summary_moves_ended
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the workout came to: Done (or Ended), its shape, time and rounds, that it was saved, and what
 * next. Save as preset shows only for a shape no preset has. It arrives in order, top to bottom,
 * the ring sweeping closed as the lines rise in beneath it: a moment's ceremony for the finish.
 */
@Composable
internal fun SummaryLayout(
    state: WorkoutUiState,
    landscape: Boolean,
    onRepeat: () -> Unit,
    onSavePreset: (Preset) -> Unit,
    onExit: () -> Unit,
    onShare: (String) -> Unit,
    reflection: SummaryReflection,
    onSharePicture: suspend (ByteArray) -> Unit = {},
) {
    var draft by rememberPresetDraft()
    var sharing by rememberSaveable { mutableStateOf(false) }
    val healthNotes = healthNotes(state)
    // Synchronous, and the notes change with each letter of the note typed: no coroutine to start and cancel.
    SideEffect(healthNotes) { reflection.onDescribeForHealth(healthNotes) }
    val onSave = { draft = PresetDraft.saveCurrent(state.config) }
    val shareText = workoutShareText(state)
    val share = { sharing = true }
    val entrance = rememberEntrance()
    FinishHaptic(firm = state.week?.justMet == true)
    val padding = Modifier
        .fillMaxSize()
        .safeDrawingPadding()
        .then(
            if (landscape) {
                Modifier.padding(
                    start = Sizes.phaseBand + Spacing.space20,
                    end = Spacing.space20,
                    top = Spacing.space16,
                    bottom = Spacing.space16,
                )
            } else {
                Modifier.padding(
                    top = Sizes.phaseBand + Spacing.space16,
                    bottom = Spacing.space16,
                    start = Spacing.space20,
                    end = Spacing.space20,
                )
            },
        )
    Box(Modifier.fillMaxSize()) {
        // The workout that brings the week to its goal gets the intro's ripple, as the ring closes.
        if (state.week?.justMet == true) {
            val colors = IntervalTheme.workout
            Burst(
                listOf(colors.prep, colors.work, colors.rest),
                Modifier.matchParentSize(),
                delayMillis = Motion.SUMMARY_RING_MILLIS,
            )
        }
        if (landscape) {
            Row(
                padding,
                horizontalArrangement = Arrangement.spacedBy(Spacing.space32),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SummaryReadout(state, entrance, ring = false, reflection, Modifier.weight(1f))
                SummaryActions(
                    state,
                    entrance,
                    onRepeat,
                    onSave = onSave,
                    onExit = onExit,
                    modifier = Modifier.width(Sizes.setupColumnLandscape),
                )
            }
        } else {
            Column(padding) {
                SummaryReadout(state, entrance, ring = true, reflection, Modifier.weight(1f).fillMaxWidth())
                SummaryActions(
                    state,
                    entrance,
                    onRepeat,
                    onSave = onSave,
                    onExit = onExit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        SummaryShareAction(entrance, share, Modifier.align(Alignment.TopEnd))
    }
    PresetEditorHost(
        draft = draft,
        onDraftChange = { draft = it },
        prepSeconds = state.config.prepSeconds,
        presets = state.presets,
        onSave = { _, preset -> onSavePreset(preset) },
    )
    if (sharing) SummaryShareSheet(state, shareText, onShare, onSharePicture) { sharing = false }
}

@Composable
private fun SummaryShareAction(
    entrance: MutableTransitionState<Boolean>,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        entrance,
        modifier.safeDrawingPadding().padding(top = Sizes.phaseBand + Spacing.space8, end = Spacing.space12),
        enter = risingEnter(Motion.STAGGER_MILLIS * ACTIONS_STEP),
    ) {
        QuietTextButton(stringResource(Res.string.workout_share), onShare)
    }
}

@Composable
private fun SummaryActions(
    state: WorkoutUiState,
    entrance: MutableTransitionState<Boolean>,
    onRepeat: () -> Unit,
    onSave: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(entrance, modifier, enter = risingEnter(Motion.STAGGER_MILLIS * ACTIONS_STEP)) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.space12)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.space12)) {
                BigButton(
                    stringResource(Res.string.workout_repeat),
                    onRepeat,
                    Modifier.weight(1f).heightIn(min = Sizes.save),
                )
                if (state.canSavePreset) {
                    BigButton(
                        stringResource(Res.string.workout_save_preset),
                        onSave,
                        Modifier.weight(1f).heightIn(min = Sizes.save),
                    )
                }
            }
            BigButton(
                stringResource(Res.string.workout_close),
                onExit,
                Modifier.fillMaxWidth().heightIn(min = Sizes.control),
                // The ring and its word take the done colour as marks; the button fills with the accent's fill.
                background = IntervalTheme.palette.fillOf(IntervalTheme.workout.done),
                content = IntervalTheme.palette.onFill(IntervalTheme.palette.fillOf(IntervalTheme.workout.done)),
                style = IntervalTheme.type.value,
                shape = Corners.full,
            )
        }
    }
}

/**
 * The title, then the lines, stats and "How was it?" under it, in a column that scrolls when they don't fit, its
 * foot fading while more lies below. In the [ring], the ring gives way first: it takes the height the rest leaves,
 * down to its least.
 */
@Composable
private fun SummaryReadout(
    state: WorkoutUiState,
    entrance: MutableTransitionState<Boolean>,
    ring: Boolean,
    reflection: SummaryReflection,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val viewport = constraints.maxHeight
        val scroll = rememberScrollState()
        Column(
            Modifier.fillMaxSize().fadeWhenMoreBelow(scroll).verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (ring) {
                RingOverDetails(
                    viewport,
                    ring = { Column { SummaryTitle(state, entrance, ring = true) } },
                    details = { SummaryDetails(state, entrance, reflection) },
                )
            } else {
                SummaryTitle(state, entrance, ring = false)
                SummaryDetails(state, entrance, reflection)
            }
        }
    }
}

/**
 * The [ring] over the [details], as large as the [viewport]'s height leaves it: at most its full size, at least
 * [IntervalSizes.summaryRingLeast]. It is drawn whole and scaled, so Done shrinks with it; it is measured after
 * the details and in layout alone, so it never shows at one size and then another. Short of its least, the
 * readout scrolls.
 */
@Composable
private fun RingOverDetails(viewport: Int, ring: @Composable () -> Unit, details: @Composable () -> Unit) {
    Layout(contents = listOf(ring, details)) { (ringMeasurables, detailMeasurables), constraints ->
        val below = detailMeasurables.single().measure(constraints.copy(minHeight = 0))
        val full = IntervalSizes.summaryRing.roundToPx()
        // The actions' own gap stays clear under the details, so the note field never meets Repeat.
        val room = viewport - below.height - Spacing.space12.roundToPx()
        val size = room.coerceIn(IntervalSizes.summaryRingLeast.roundToPx(), full)
        val drawn = ringMeasurables.single().measure(Constraints.fixed(full, full))
        val width = maxOf(below.width, size)
        layout(width, size + below.height) {
            drawn.placeWithLayer((width - full) / 2, 0) {
                scaleX = size.toFloat() / full
                scaleY = size.toFloat() / full
                transformOrigin = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 0f)
            }
            below.place((width - below.width) / 2, size)
        }
    }
}

/**
 * Under the title: the shape, the stats, that it was saved, the week, how many snatches a set for a workout of them,
 * and "How was it?", rising in turn.
 */
@Composable
private fun SummaryDetails(
    state: WorkoutUiState,
    entrance: MutableTransitionState<Boolean>,
    reflection: SummaryReflection,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * LINES_STEP)) {
            SummaryLines(state)
        }
        AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * STATS_STEP)) {
            Row(
                Modifier.padding(top = Spacing.space32).widthIn(max = Sizes.content),
                horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
            ) {
                Stat(
                    formatClock(countUp(state.elapsedSeconds)),
                    stringResource(Res.string.workout_stat_time),
                    Modifier.weight(1f),
                )
                val counted = if (state.flow != null) Res.string.workout_stat_moves else Res.string.workout_stat_rounds
                Stat(
                    if (state.caps.isNotEmpty()) {
                        countUp(state.capRounds).toString()
                    } else {
                        stringResource(Res.string.workout_stat_rounds_value, countUp(state.countDone), state.countOf)
                    },
                    stringResource(counted),
                    Modifier.weight(1f),
                )
                state.calories?.let { calories ->
                    Stat(
                        countUp(calories).toString(),
                        stringResource(Res.string.workout_stat_calories),
                        Modifier.weight(1f),
                    )
                }
            }
        }
        HeartRateLine(state.heartRate, state.heartRateSamples, state.maxHeartRate, state.recovery, state.heartLoad)
        AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * SAVED_STEP)) {
            Row(
                Modifier.padding(top = Spacing.space20),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
            ) {
                Icon(
                    IntervalIcons.Check,
                    contentDescription = null,
                    tint = IntervalTheme.workout.onGroundDim,
                    modifier = Modifier.size(Sizes.icon),
                )
                Text(
                    stringResource(Res.string.workout_saved),
                    style = IntervalTheme.type.meta,
                    color = IntervalTheme.workout.onGroundDim,
                )
            }
        }
        state.week?.let { week ->
            AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * WEEK_STEP)) {
                WeekLine(week, Modifier.padding(top = Spacing.space8))
            }
        }
        state.snatches?.let { ask ->
            AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * SNATCH_STEP)) {
                SummarySnatches(ask, state.handCare, reflection.onCountSnatches)
            }
        }
        AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * HOW_STEP)) {
            HowWasIt(
                title = stringResource(Res.string.summary_how_was_it),
                efforts = PerceivedEffort.entries,
                effort = state.effort,
                effortLabel = { effortWord(it.level) },
                onEffortChange = reflection.onEffortChange,
                note = state.note,
                onNoteChange = reflection.onNoteChange,
                notePlaceholder = stringResource(Res.string.summary_note_placeholder),
                noteMaxLength = PerceivedEffort.NOTE_MAX_LENGTH,
                modifier = Modifier.padding(top = Spacing.space24).widthIn(max = Sizes.content),
            )
        }
    }
}

/**
 * The workout's heart rate once read from the health store, if a watch recorded it (it arrives after the rest),
 * on the card the live heart rate takes: the average read out as the workout's card reads it, held still, with
 * its zone, then the heart rate over the workout and its time in each zone, and under the card the peak, how far
 * it fell after work and the load.
 */
@Composable
private fun ColumnScope.HeartRateLine(
    heartRate: HeartRate?,
    samples: List<Int>?,
    maxBpm: Int,
    recovery: Recovery?,
    load: Int?,
) {
    AnimatedVisibility(heartRate != null, enter = risingEnter()) {
        val shown = heartRate ?: return@AnimatedVisibility
        val workout = IntervalTheme.workout
        Column(
            Modifier.padding(top = Spacing.space12).widthIn(max = Sizes.content),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.space8),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(Corners.radius18)
                    .background(workout.control)
                    .border(Sizes.hairline, workout.upcoming, Corners.radius18)
                    // Tighter than the live card's: How was it? still fits above the actions on a phone.
                    .padding(horizontal = Spacing.space16, vertical = Spacing.space8),
                verticalArrangement = Arrangement.spacedBy(Spacing.space12),
            ) {
                HeartReading(
                    shown.averageBpm,
                    heartRateZone(shown.averageBpm, maxBpm, LocalRestingHeartRate.current),
                    onWorkoutGround = true,
                    beating = false,
                    keepsHeight = false,
                )
                if (!samples.isNullOrEmpty()) {
                    HeartRateChart(samples, maxBpm = maxBpm, onWorkoutGround = true)
                    ZoneBreakdown(samples, maxBpm = maxBpm, onWorkoutGround = true)
                }
            }
            val read = listOfNotNull(
                stringResource(Res.string.workout_heart_average_peak, shown.peakBpm),
                recovery?.let { stringResource(Res.string.workout_heart_recovery, it.average, it.seconds) },
                load?.let { stringResource(Res.string.workout_heart_load, it) },
            )
            JoinedText(
                read.joinToString(JOINED),
                style = IntervalTheme.type.meta,
                color = workout.onGroundDim,
            )
        }
    }
}

/** What the summary's "How was it?" does: keeps the effort and the note, and hands on their words. */
class SummaryReflection(
    val onEffortChange: (PerceivedEffort) -> Unit = {},
    val onNoteChange: (String) -> Unit = {},
    /** The effort and note in words for the health store's note, null with neither said. */
    val onDescribeForHealth: (String?) -> Unit = {},
    /** About how many snatches a set, from "About how many snatches a set?"; null takes the count away. */
    val onCountSnatches: (SnatchCount?) -> Unit = {},
)

/** The effort and the note as one line, "Hard · Felt strong", either alone, or null with neither. */
@Composable
internal fun healthNotes(state: WorkoutUiState): String? {
    val word = state.effort?.let { effortWord(it.level) }
    val note = state.note.trim().ifEmpty { null }
    return when {
        word != null && note != null -> stringResource(Res.string.common_joined, word, note)
        else -> word ?: note
    }
}

/**
 * Where the week stands with the workout in it, "Goal met this week", and beside it the streak as a badge
 * once it is two weeks or more, rolling up a week when this workout is the one that grew it.
 */
@Composable
private fun WeekLine(week: WeekStanding, modifier: Modifier = Modifier) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        Text(
            weekText(week),
            style = IntervalTheme.type.meta,
            color = IntervalTheme.workout.onGround,
            textAlign = TextAlign.Center,
        )
        if (week.streak > 1) {
            StreakBadge(
                week.streak,
                label = { pluralStringResource(Res.plurals.history_streak, it, it) },
                grew = week.justMet,
                fill = IntervalTheme.workout.control,
                ink = IntervalTheme.workout.onGround,
            )
        }
    }
}

/** "3 of 4 days this week", "Goal met this week", or with no goal set, the count. */
@Composable
private fun weekText(week: WeekStanding): String {
    val goal = week.goal
    return when {
        goal == null -> pluralStringResource(Res.plurals.summary_week_count, week.count, week.count)
        week.goalMet -> stringResource(Res.string.summary_goal_met)
        else -> stringResource(Res.string.summary_week_of_goal, week.count, goal)
    }
}

/**
 * Done or Ended, in a [ring] that sweeps closed on a finished workout and stops at the rounds an
 * ended one got through; sideways, over the round marks instead.
 */
@Composable
private fun ColumnScope.SummaryTitle(state: WorkoutUiState, entrance: MutableTransitionState<Boolean>, ring: Boolean) {
    val title = @Composable {
        Text(
            stringResource(if (state.ended) Res.string.workout_ended else Res.string.workout_done),
            style = IntervalTheme.type.display,
            color = IntervalTheme.workout.done,
            modifier = Modifier.semantics { heading() },
        )
    }
    val done = IntervalTheme.workout.done
    if (ring) {
        val reduced = prefersReducedMotion()
        val target = state.completedRounds.toFloat() / state.rounds
        val sweep = remember { Animatable(if (reduced) target else 0f) }
        // A finished workout's ring, once closed, is crossed by one pass of light; an ended one's is left as it is.
        val shine = remember { Animatable(0f) }
        LaunchedEffect(target, reduced) {
            if (reduced) {
                sweep.snapTo(target)
            } else {
                sweep.animateTo(target, tween(Motion.SUMMARY_RING_MILLIS, easing = EnterEasing))
                if (!state.ended) shine.animateTo(1f, tween(Motion.SHEEN_SWEEP_MILLIS, easing = StandardEasing))
            }
        }
        val glow = if (state.ended) Modifier else Modifier.ringHalo(done) { sweep.value }
        Box(Modifier.size(IntervalSizes.summaryRing).then(glow), contentAlignment = Alignment.Center) {
            val ring = if (state.ended || reduced) Modifier else Modifier.sheenSweep({ shine.value })
            ProgressRing({ sweep.value }, { done }, Modifier.fillMaxSize().then(ring), glide = false)
            // The word is the ring's to frame, at the size it is drawn for: larger it runs over the ring ("Do"),
            // and it is read aloud whole all the same.
            Column { AnimatedVisibility(entrance, enter = risingEnter()) { TextScaleAtMost(1f) { title() } } }
        }
    } else {
        AnimatedVisibility(entrance, enter = risingEnter()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RoundDots(state, { done }, Modifier.padding(bottom = Spacing.space12))
                title()
            }
        }
    }
}

/**
 * A warm halo behind a finished workout's ring: [color] at the ring's middle, gone a little past its band, coming
 * up as the ring closes ([closed], 0 to 1). The brush is built once a size.
 */
private fun Modifier.ringHalo(color: Color, closed: () -> Float): Modifier = drawWithCache {
    val radius = size.minDimension / 2f * HALO_REACH
    val halo = Brush.radialGradient(
        0f to color.copy(alpha = HALO_ALPHA),
        HALO_MID_STOP to color.copy(alpha = HALO_ALPHA * HALO_MID_SHARE),
        1f to Color.Transparent,
        center = size.center,
        radius = radius,
    )
    onDrawBehind { drawCircle(halo, radius, alpha = closed().coerceIn(0f, 1f)) }
}

private const val HALO_REACH = 1.25f
private const val HALO_ALPHA = 0.20f
private const val HALO_MID_STOP = 0.7f
private const val HALO_MID_SHARE = 0.55f

/**
 * "8 rounds · 5:55 total" (or how far an ended workout got) over the workout's name and shape; a flow counts its
 * moves.
 */
@Composable
private fun SummaryLines(state: WorkoutUiState, modifier: Modifier = Modifier) {
    if (state.caps.isNotEmpty()) {
        CapSummaryLines(state, modifier)
        return
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val flow = state.flow
        Text(
            when {
                flow != null && state.ended -> pluralStringResource(
                    Res.plurals.workout_summary_moves_ended,
                    flow.of,
                    flow.done,
                    flow.of,
                    state.elapsed,
                )

                flow != null -> pluralStringResource(Res.plurals.workout_summary_moves, flow.of, flow.of, state.total)

                state.ended -> pluralStringResource(
                    Res.plurals.workout_summary_ended,
                    state.rounds,
                    state.completedRounds,
                    state.rounds,
                    state.elapsed,
                )

                else ->
                    pluralStringResource(Res.plurals.workout_summary_finished, state.rounds, state.rounds, state.total)
            },
            style = IntervalTheme.type.section,
            color = IntervalTheme.workout.onGround,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.space8),
        )
        Text(
            shapeText(state),
            style = IntervalTheme.type.meta,
            color = IntervalTheme.workout.onGroundDim,
            textAlign = TextAlign.Center,
        )
    }
}

/** The summary's lines arrive in this order, each [Motion.STAGGER_MILLIS] steps after the title. */
private const val LINES_STEP = 2
private const val STATS_STEP = 4
private const val SAVED_STEP = 6
private const val WEEK_STEP = 7
private const val SNATCH_STEP = 8
private const val HOW_STEP = 9
private const val ACTIONS_STEP = 10

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .semantics(mergeDescendants = true) {}
            .clip(Corners.radius18)
            .background(IntervalTheme.workout.control)
            .border(Sizes.hairline, IntervalTheme.workout.upcoming, Corners.radius18)
            .padding(start = Spacing.space8, end = Spacing.space8, top = Spacing.space16, bottom = Spacing.space12),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = IntervalTheme.type.stat, color = IntervalTheme.workout.onGround)
        Text(
            label,
            style = IntervalTheme.type.caption,
            color = IntervalTheme.workout.onGroundDim,
            modifier = Modifier.padding(top = Spacing.space4),
        )
    }
}

/** The workout's name and shape: "Tabata · 20s on · 10s off · ×8", or "Custom · …" for one no preset has. */
@Composable
internal fun shapeText(state: WorkoutUiState): String = stringResource(
    Res.string.common_joined,
    presetNameOrCustom(state.presetName),
    workoutDescription(state.config),
)

/** How the heart rate's two readings are joined on one line, as `common_joined` joins. */
private const val JOINED = " · "
