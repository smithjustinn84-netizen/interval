package dev.justinsmith.interval.workout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import dev.justinsmith.interval.platform.prefersReducedMotion
import dev.justinsmith.interval.presets.PresetDraft
import dev.justinsmith.interval.presets.PresetEditorHost
import dev.justinsmith.interval.presets.rememberPresetDraft
import dev.justinsmith.interval.timer.Preset
import dev.justinsmith.interval.timer.WeekStanding
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.interval.ui.AccentButton
import dev.justinsmith.interval.ui.Burst
import dev.justinsmith.interval.ui.EnterEasing
import dev.justinsmith.interval.ui.FinishHaptic
import dev.justinsmith.interval.ui.HeartSummary
import dev.justinsmith.interval.ui.HowWasIt
import dev.justinsmith.interval.ui.IntervalSizes
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.ProgressRing
import dev.justinsmith.interval.ui.SecondaryButton
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StandardEasing
import dev.justinsmith.interval.ui.StatFigure
import dev.justinsmith.interval.ui.StatTiles
import dev.justinsmith.interval.ui.StreakBadge
import dev.justinsmith.interval.ui.TextScaleAtMost
import dev.justinsmith.interval.ui.countUp
import dev.justinsmith.interval.ui.effortWord
import dev.justinsmith.interval.ui.fadeWhenMoreBelow
import dev.justinsmith.interval.ui.presetNameOrCustom
import dev.justinsmith.interval.ui.rememberEntrance
import dev.justinsmith.interval.ui.risingEnter
import dev.justinsmith.interval.ui.sheenSweep
import dev.justinsmith.interval.ui.weekLaps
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
import dev.justinsmith.interval.workout.resources.workout_share
import dev.justinsmith.interval.workout.resources.workout_stat_calories
import dev.justinsmith.interval.workout.resources.workout_stat_moves
import dev.justinsmith.interval.workout.resources.workout_stat_rounds
import dev.justinsmith.interval.workout.resources.workout_stat_rounds_value
import dev.justinsmith.interval.workout.resources.workout_stat_time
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
    val entrance = rememberEntrance()
    val again = @Composable { AgainActions(entrance, onRepeat, onSave.takeIf { state.canSavePreset }) }
    val foot = @Composable { SummaryFoot(entrance, onShare = { sharing = true }, onExit = onExit) }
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
                Column(
                    Modifier.width(Sizes.setupColumnLandscape),
                    verticalArrangement = Arrangement.spacedBy(Spacing.space12),
                ) {
                    again()
                    foot()
                }
            }
        } else {
            Column(padding) {
                SummaryReadout(state, entrance, ring = true, reflection, Modifier.weight(1f).fillMaxWidth(), again)
                foot()
            }
        }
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

/** What to do with the workout itself: Repeat it, and Save as preset ([onSave]) for a shape no preset has. */
@Composable
private fun AgainActions(entrance: MutableTransitionState<Boolean>, onRepeat: () -> Unit, onSave: (() -> Unit)?) {
    AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * AGAIN_STEP)) {
        Row(
            Modifier.widthIn(max = Sizes.content).padding(top = Spacing.space8),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
        ) {
            SecondaryButton(stringResource(Res.string.workout_repeat), onRepeat, Modifier.weight(1f))
            onSave?.let { SecondaryButton(stringResource(Res.string.workout_save_preset), it, Modifier.weight(1f)) }
        }
    }
}

/** The way out under the summary, as a strength session's has it: Share beside Close. */
@Composable
private fun SummaryFoot(entrance: MutableTransitionState<Boolean>, onShare: () -> Unit, onExit: () -> Unit) {
    AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * FOOT_STEP)) {
        Row(
            Modifier.fillMaxWidth().padding(top = Spacing.space8),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
        ) {
            SecondaryButton(stringResource(Res.string.workout_share), onShare)
            AccentButton(stringResource(Res.string.workout_close), onExit, Modifier.weight(1f))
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
    again: @Composable () -> Unit = {},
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
                    details = { SummaryDetails(state, entrance, reflection, again) },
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
        // The foot's own gap stays clear under the details, so they never meet Close.
        val room = viewport - below.height - Spacing.space12.roundToPx()
        // Its halo reaches past it, so it stands that far from the top, which would cut the glow off in a line.
        val size = (room / (1f + HALO_OVER)).toInt().coerceIn(IntervalSizes.summaryRingLeast.roundToPx(), full)
        val drawn = ringMeasurables.single().measure(Constraints.fixed(full, full))
        val width = maxOf(below.width, size)
        val over = (size * HALO_OVER).toInt()
        layout(width, over + size + below.height) {
            drawn.placeWithLayer((width - full) / 2, over) {
                scaleX = size.toFloat() / full
                scaleY = size.toFloat() / full
                transformOrigin = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 0f)
            }
            below.place((width - below.width) / 2, over + size)
        }
    }
}

/**
 * Under the title: the shape, the stats, how many snatches a set for a workout of them and "How was it?", then its
 * heart rate, that it was saved and the week, rising in turn, then what to do with the workout again ([again]).
 */
@Composable
private fun SummaryDetails(
    state: WorkoutUiState,
    entrance: MutableTransitionState<Boolean>,
    reflection: SummaryReflection,
    again: @Composable () -> Unit = {},
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * LINES_STEP)) {
            SummaryLines(state)
        }
        AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * STATS_STEP)) {
            val counted = if (state.flow != null) Res.string.workout_stat_moves else Res.string.workout_stat_rounds
            StatTiles(
                listOfNotNull(
                    StatFigure(
                        stringResource(Res.string.workout_stat_time),
                        formatClock(countUp(state.elapsedSeconds)),
                    ),
                    StatFigure(
                        stringResource(counted),
                        if (state.caps.isNotEmpty()) {
                            countUp(state.capRounds).toString()
                        } else {
                            stringResource(
                                Res.string.workout_stat_rounds_value,
                                countUp(state.countDone),
                                state.countOf,
                            )
                        },
                    ),
                    state.calories?.let { calories ->
                        StatFigure(stringResource(Res.string.workout_stat_calories), countUp(calories).toString())
                    },
                ),
                Modifier.padding(top = Spacing.space24).widthIn(max = Sizes.content),
            )
        }
        // What it asks comes before what there is to read: under the heart rate it lay below the fold, behind Close.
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
                modifier = Modifier.padding(
                    top = Spacing.space24,
                    bottom = Spacing.space12,
                ).widthIn(max = Sizes.content),
            )
        }
        HeartRateLine(state.heartRate, state.heartRateSamples, state.maxHeartRate, state.recovery, state.heartLoad)
        AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * SAVED_STEP)) {
            SavedLine()
        }
        state.week?.let { week ->
            AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * WEEK_STEP)) {
                WeekLine(week, Modifier.padding(top = Spacing.space8))
            }
        }
        if (state.classLogged) {
            AnimatedVisibility(entrance, enter = risingEnter(Motion.STAGGER_MILLIS * WEEK_STEP)) {
                ClassLoggedLine(reflection.onUnlogClass)
            }
        }
        again()
    }
}

/**
 * The workout's heart rate once read from the health store, if a watch recorded it (it arrives after the rest),
 * read out as a session's page in the Log reads it ([HeartSummary]), with the peak, the load and how far it fell after
 * work under the average.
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
        val caption = listOfNotNull(
            stringResource(Res.string.workout_heart_average_peak, shown.peakBpm),
            load?.let { stringResource(Res.string.workout_heart_load, it) },
            recovery?.let { stringResource(Res.string.workout_heart_recovery, it.average, it.seconds) },
        )
        ListCard(Modifier.padding(top = Spacing.space8).widthIn(max = Sizes.content)) {
            HeartSummary(
                shown.averageBpm,
                samples,
                maxBpm,
                caption.joinToString(JOINED),
                // Tighter than the live card's: How was it? still fits above the actions on a phone.
                Modifier.padding(horizontal = Spacing.space16, vertical = Spacing.space12),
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
    /** Takes back the BJJ class a workout of sparring logged as it finished. */
    val onUnlogClass: () -> Unit = {},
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
        val laps = remember(state.week) { weekLaps(state.week) }
        val glow = if (state.ended) Modifier else Modifier.ringHalo(done) { sweep.value }
        Box(Modifier.size(IntervalSizes.summaryRing).then(glow), contentAlignment = Alignment.Center) {
            val sheen = if (state.ended || reduced) Modifier else Modifier.sheenSweep({ shine.value })
            // The sheen draws on a layer of its own, which crops: as wide as the halo, it leaves the band's glow whole.
            val ring = Modifier
                .requiredSize(IntervalSizes.summaryRing * HALO_REACH)
                .then(sheen)
                .padding(IntervalSizes.summaryRing * HALO_OVER)
            ProgressRing({ sweep.value }, { done }, ring, glide = false, laps = { laps })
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

/** How far the halo passes the ring's edge, as a share of the ring's size. */
private const val HALO_OVER = (HALO_REACH - 1f) / 2f
private const val HALO_ALPHA = 0.20f
private const val HALO_MID_STOP = 0.7f
private const val HALO_MID_SHARE = 0.55f

/** The workout's name and shape; its time and rounds are the tiles' to say. One done to a time cap says its rounds. */
@Composable
private fun SummaryLines(state: WorkoutUiState, modifier: Modifier = Modifier) {
    if (state.caps.isNotEmpty()) {
        CapSummaryLines(state, modifier)
        return
    }
    Text(
        shapeText(state),
        style = IntervalTheme.type.label,
        color = IntervalTheme.workout.onGround,
        textAlign = TextAlign.Center,
        modifier = modifier.padding(top = Spacing.space8),
    )
}

/** The summary's lines arrive in this order, each [Motion.STAGGER_MILLIS] steps after the title. */
private const val LINES_STEP = 2
private const val STATS_STEP = 4
private const val SNATCH_STEP = 5
private const val HOW_STEP = 6
private const val SAVED_STEP = 8
private const val WEEK_STEP = 9
private const val AGAIN_STEP = 10
private const val FOOT_STEP = 11

/** The workout's name and shape: "Tabata · 20s on · 10s off · ×8", or "Custom · …" for one no preset has. */
@Composable
internal fun shapeText(state: WorkoutUiState): String = stringResource(
    Res.string.common_joined,
    presetNameOrCustom(state.presetName),
    workoutDescription(state.config),
)

/** How the heart rate's two readings are joined on one line, as `common_joined` joins. */
private const val JOINED = " · "
