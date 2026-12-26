package dev.justinsmith.lift.session

import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import dev.justinsmith.interval.platform.HeartRateZone
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.interval.ui.BadgeBpm
import dev.justinsmith.interval.ui.ChipButton
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.CountdownClock
import dev.justinsmith.interval.ui.ExerciseRep
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.RepeatButton
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StandardEasing
import dev.justinsmith.interval.ui.ZoneDot
import dev.justinsmith.interval.ui.enterExpanding
import dev.justinsmith.interval.ui.exitShrinking
import dev.justinsmith.interval.ui.isLargeText
import dev.justinsmith.interval.ui.sheetIsSideways
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.RestClock
import dev.justinsmith.lift.domain.RestState
import dev.justinsmith.lift.session.resources.Res
import dev.justinsmith.lift.session.resources.emom_next
import dev.justinsmith.lift.session.resources.session_rest
import dev.justinsmith.lift.session.resources.session_rest_heart_cd
import dev.justinsmith.lift.session.resources.session_rest_heart_down
import dev.justinsmith.lift.session.resources.session_rest_heart_high
import dev.justinsmith.lift.session.resources.session_rest_heart_ready
import dev.justinsmith.lift.session.resources.session_rest_less_cd
import dev.justinsmith.lift.session.resources.session_rest_more_cd
import dev.justinsmith.lift.session.resources.session_rest_next
import dev.justinsmith.lift.session.resources.session_rest_skip
import dev.justinsmith.lift.ui.demo.ExerciseGhost
import dev.justinsmith.lift.ui.demo.rep
import org.jetbrains.compose.resources.stringResource

/**
 * The rest after a set, counting down just above Log set while it runs, where the hand is: what is left, −/+
 * to make it and every rest after shorter or longer, Skip, and a bar running out along its foot. It opens as a
 * rest starts and closes as it ends, the last frame it drew shrinking away (`CapturedAnimatedVisibility`). Its
 * last seconds pop in the rest colour with a tick under the thumb, in step with the beeps, as the workout's clock
 * does. It stands on a tint of that colour, the one thing on the page that is running. While the next set's card is
 * scrolled away a row under the clock says what the rest leads to ([next]): a ghost doing the lift beside "Next" and
 * the set. No row with nothing coming, nor on a phone held sideways or with large text, where the foot has no height to
 * give.
 */
@Composable
internal fun RestBand(
    rest: RestState?,
    onStep: (Int) -> Unit,
    onSkip: () -> Unit,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    heart: RestHeart? = null,
    next: RestNext? = null,
) {
    CapturedAnimatedVisibility(rest != null, modifier, enter = enterExpanding(), exit = exitShrinking()) {
        rest?.let { RestBandContent(it, heart, next, onStep, onSkip, progress) }
    }
}

/**
 * The set a rest leads to, for the band's Next row: its lift's figure ([rep], null for a lift with none) and its
 * [words], "Goblet squat · 24 kg × 5".
 */
@Immutable
internal data class RestNext(val rep: ExerciseRep?, val words: String)

/**
 * What the rest leads to: the lift done by a ghost ([ExerciseGhost]), then "Next" over the set's words. Read as
 * one line, "Next: Goblet squat · 24 kg × 5". Nothing with no set coming, on a phone held
 * sideways, or with large text, where the next set's own card stands over the band.
 */
@Composable
private fun NextRow(next: RestNext?) {
    if (next == null || sheetIsSideways() || isLargeText()) return
    val palette = IntervalTheme.palette
    val said = stringResource(Res.string.emom_next, next.words)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = Spacing.space16, end = Spacing.space16, bottom = Spacing.space8)
            .clearAndSetSemantics { text = AnnotatedString(said) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
    ) {
        next.rep?.let { ExerciseGhost(it) }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.session_rest_next),
                style = IntervalTheme.type.caption,
                color = palette.textDim,
            )
            Text(
                next.words,
                style = IntervalTheme.type.label,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The heart rate beside the rest's name, as the heart rate reads everywhere (a dot in its zone's colour beating
 * with it, the number, a dim BPM), and what it says of the next set: on its way down, ready (in the rest's colour,
 * with a tick under the thumb as it turns), or still high. It advises; the clock is the lifter's.
 */
@Composable
private fun RestHeartLine(heart: RestHeart) {
    val palette = IntervalTheme.palette
    val ready = heart.standing == RestHeart.Standing.Ready
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(ready) { if (ready) haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
    val ink by animateColorAsState(
        if (ready) palette.restMark else palette.textDim,
        tween(Motion.STATE_MILLIS, easing = StandardEasing),
        label = "restHeart",
    )
    val zone by animateColorAsState(
        palette.heartZones.of(heart.zone),
        tween(Motion.STATE_MILLIS, easing = StandardEasing),
        label = "restHeartZone",
    )
    val standing = stringResource(
        when (heart.standing) {
            RestHeart.Standing.ComingDown -> Res.string.session_rest_heart_down
            RestHeart.Standing.Ready -> Res.string.session_rest_heart_ready
            RestHeart.Standing.StillHigh -> Res.string.session_rest_heart_high
        },
    )
    val description = stringResource(Res.string.session_rest_heart_cd, heart.bpm, standing)
    Row(
        Modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        ZoneDot(zone, heart.bpm)
        BadgeBpm(heart.bpm, palette.text, palette.textDim)
        Text(
            standing,
            style = IntervalTheme.type.caption,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** How much of the rest is left, running out from the end edge: drawn rather than laid out, as it moves every tick. */
@Composable
private fun RestBar(progress: () -> Float) {
    val palette = IntervalTheme.palette
    val mark = palette.restMark
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(Sizes.timelineMini)
            .background(palette.surfaceVariant)
            .drawBehind {
                val left = size.width * (1f - progress())
                val start = if (layoutDirection == LayoutDirection.Rtl) size.width - left else 0f
                drawRect(mark, topLeft = Offset(start, 0f), size = Size(left, size.height))
            },
    )
}

@Composable
private fun RestBandContent(
    rest: RestState,
    heart: RestHeart?,
    next: RestNext?,
    onStep: (Int) -> Unit,
    onSkip: () -> Unit,
    progress: () -> Float,
) {
    val palette = IntervalTheme.palette
    val large = isLargeText()
    val countingDown = rest.secondsLeft in 1..RestClock.COUNTDOWN
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(rest.secondsLeft) {
        if (countingDown) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Corners.radius18)
            .background(palette.tint(palette.restMark)),
    ) {
        val padding = Modifier.padding(
            start = Spacing.space16,
            end = if (large) Spacing.space16 else Spacing.space12,
            top = Spacing.space8,
            bottom = Spacing.space8,
        )
        val clock = @Composable {
            CountdownClock(
                formatClock(rest.secondsLeft),
                intervalKey = Unit,
                countingDown = countingDown,
                accent = palette.restMark,
                style = IntervalTheme.type.stat,
                ink = palette.text,
            )
        }
        if (large) {
            // Skip stands over − and +, at the same edge, so the clock beside them keeps its last digit ("0:4"); the
            // heart has a line of its own, which the number and BPM would break in beside the rest's name.
            Column(padding) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RestLabel(Modifier.weight(1f))
                    ChipButton(stringResource(Res.string.session_rest_skip), onSkip)
                }
                heart?.let { RestHeartLine(it) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
                ) {
                    Box(Modifier.weight(1f)) { clock() }
                    RestSteps(rest, onStep)
                }
            }
        } else {
            Row(
                padding,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
            ) {
                Column(Modifier.weight(1f)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
                    ) {
                        RestLabel()
                        // The heart's line takes what is left, cut short before it pushes anything out.
                        Box(Modifier.weight(1f)) { heart?.let { RestHeartLine(it) } }
                    }
                    clock()
                }
                RestSteps(rest, onStep)
                ChipButton(stringResource(Res.string.session_rest_skip), onSkip)
            }
        }
        CapturedAnimatedVisibility(next != null, enter = enterExpanding(), exit = exitShrinking()) { NextRow(next) }
        RestBar(progress)
    }
}

@Composable
private fun RestLabel(modifier: Modifier = Modifier) {
    Text(
        stringResource(Res.string.session_rest),
        style = IntervalTheme.type.caption,
        color = IntervalTheme.palette.textDim,
        modifier = modifier,
    )
}

/** − and + on the rest's length, this one's and every one's after. */
@Composable
private fun RestSteps(rest: RestState, onStep: (Int) -> Unit) {
    RepeatButton(
        "−",
        stringResource(Res.string.session_rest_less_cd),
        enabled = rest.seconds > RestClock.MIN_SECONDS,
        onStep = { onStep(-1) },
    )
    RepeatButton(
        "+",
        stringResource(Res.string.session_rest_more_cd),
        enabled = rest.seconds < RestClock.MAX_SECONDS,
        onStep = { onStep(1) },
    )
}

@PreviewFormFactors
@Composable
private fun RestBandHeartPreview() {
    val rests = listOf(
        RestState(90, 71, 0.2f) to RestHeart(156, RestHeart.Standing.StillHigh, HeartRateZone.Zone4),
        RestState(90, 44, 0.5f) to RestHeart(138, RestHeart.Standing.ComingDown, HeartRateZone.Zone3),
        RestState(90, 12, 0.85f) to RestHeart(112, RestHeart.Standing.Ready, HeartRateZone.Zone2),
    )
    IntervalTheme {
        Column(
            Modifier.background(IntervalTheme.palette.background).padding(Spacing.space16),
            verticalArrangement = Arrangement.spacedBy(Spacing.space12),
        ) {
            val next = RestNext(BuiltInExercise.GobletSquat.rep, "Goblet squat · 24 kg × 5")
            rests.forEachIndexed { index, (rest, heart) ->
                // The first has nothing coming: the day's last set is done.
                RestBandContent(
                    rest,
                    heart,
                    next.takeIf { index > 0 },
                    onStep = {},
                    onSkip = {},
                    progress = { rest.progress },
                )
            }
        }
    }
}
