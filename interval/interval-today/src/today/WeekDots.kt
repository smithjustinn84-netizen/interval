package dev.justinsmith.interval.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import dev.justinsmith.interval.history.DayCell
import dev.justinsmith.interval.history.DayState
import dev.justinsmith.interval.history.StreakChip
import dev.justinsmith.interval.history.WeekGoal
import dev.justinsmith.interval.history.dayDescription
import dev.justinsmith.interval.history.doneColor
import dev.justinsmith.interval.history.doneShape
import dev.justinsmith.interval.history.missedDay
import dev.justinsmith.interval.history.plannedDay
import dev.justinsmith.interval.plan.sportShort
import dev.justinsmith.interval.platform.prefersReducedMotion
import dev.justinsmith.interval.today.resources.Res
import dev.justinsmith.interval.today.resources.history_goal_set
import dev.justinsmith.interval.today.resources.history_this_week
import dev.justinsmith.interval.today.resources.history_today
import dev.justinsmith.interval.today.resources.history_week_count
import dev.justinsmith.interval.today.resources.home_week_done
import dev.justinsmith.interval.today.resources.home_week_goal_met
import dev.justinsmith.interval.ui.Angles
import dev.justinsmith.interval.ui.BesideOrUnder
import dev.justinsmith.interval.ui.ChipButton
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.EnterEasing
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalSizes
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.LARGE_FONT_SCALE
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.Opacity
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.TextScaleAtMost
import dev.justinsmith.interval.ui.WeekdayForm
import dev.justinsmith.interval.ui.isLargeText
import dev.justinsmith.interval.ui.pressSpring
import dev.justinsmith.interval.ui.surfaceButton
import dev.justinsmith.interval.ui.weekdayText
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.hypot

/**
 * This week in a line: "This week" over how it stands against the goal ("2 of 4 done", "Goal met"), with the
 * streak beside it as a chip; with no goal yet, the count ("3 workouts") and the way to set one ([onSetGoal], null
 * where there is nothing yet to set one for). The ring and the
 * week by kind are Log's: Today says it once and gets on to what is up next.
 */
@Composable
internal fun WeekHeader(week: WeekGoal, onSetGoal: (() -> Unit)?, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val goal = week.goal
    // The chip drops under the count when beside it a word would break ("work / outs").
    BesideOrUnder(
        modifier = modifier.fillMaxWidth(),
        gap = Spacing.space12,
        // With large text the count would wrap beside the chip, and take the same two lines.
        under = isLargeText(),
        main = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
            ) {
                if (goal != null && goal > 0 && !isLargeText()) WeekMiniGoalRing(week.count, goal)
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.space4)) {
                    Text(
                        stringResource(Res.string.history_this_week),
                        style = IntervalTheme.type.caption,
                        color = palette.textDim,
                    )
                    Text(
                        when {
                            goal == null ->
                                pluralStringResource(Res.plurals.history_week_count, week.count, week.count)

                            week.count >= goal -> stringResource(Res.string.home_week_goal_met)

                            else -> stringResource(Res.string.home_week_done, week.count, goal)
                        },
                        style = IntervalTheme.type.label,
                        color = palette.text,
                    )
                }
            }
        },
        trailing = {
            if (goal == null) {
                onSetGoal?.let { ChipButton(stringResource(Res.string.history_goal_set), it) }
            } else {
                week.streak?.current?.takeIf { it > 0 }?.let { StreakChip(it) }
            }
        },
    )
}

/**
 * A compact segmented goal ring beside "This week": one lap a day of [goal] (up to seven), filled in the accent as
 * days are trained, holding a check once the goal is met. It says no number: the header right beside it does.
 */
@Composable
private fun WeekMiniGoalRing(count: Int, goal: Int, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val met = count >= goal
    val filled = count.coerceIn(0, goal)
    val track = palette.line
    val accent = palette.accent
    Box(
        modifier.size(IntervalSizes.weekMiniRing).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier.fillMaxSize().drawWithCache {
                val strokePx = IntervalSizes.weekMiniRingStroke.toPx()
                val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                val diameter = (size.minDimension - strokePx).coerceAtLeast(1f)
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)
                onDrawBehind {
                    if (goal <= 1 || goal > MAX_MINI_LAPS) {
                        drawArc(track, 0f, Angles.FULL_TURN, false, topLeft, arcSize, style = stroke)
                        val sweep = Angles.FULL_TURN * (filled.toFloat() / goal.coerceAtLeast(1))
                        if (sweep > 0f) {
                            drawArc(accent, Angles.TWELVE_O_CLOCK, sweep, false, topLeft, arcSize, style = stroke)
                        }
                    } else {
                        val step = Angles.FULL_TURN / goal
                        val lapSweep = (step - MINI_LAP_GAP_DEGREES).coerceAtLeast(1f)
                        val halfGap = MINI_LAP_GAP_DEGREES / 2f
                        repeat(goal) { lap ->
                            val start = Angles.TWELVE_O_CLOCK + lap * step + halfGap
                            drawArc(
                                color = if (lap < filled) accent else track,
                                startAngle = start,
                                sweepAngle = lapSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke,
                            )
                        }
                    }
                }
            },
        )
        if (met) Icon(IntervalIcons.Check, null, tint = accent, modifier = Modifier.size(Sizes.chipIcon))
    }
}

private const val MAX_MINI_LAPS = 7
private const val MINI_LAP_GAP_DEGREES = 14f

/**
 * Monday to Sunday as a block a day, as the Log's month draws them: filled and checked in its kind's colour and shape
 * once done ([doneColor], [doneShape]), a dashed ring in the accent while planned, a dim ring struck through once
 * missed, and no block at all for a rest day, so each tells itself by its shape, not its colour alone; today's is
 * filled in the gold. Each day still ahead (today and after, planned or rest) carries its date; a rest day gone by
 * keeps its dot.
 * Under each is its short name ("Mon"), and its sport's short name ("BJJ", "Climb") where the week has any, kept
 * level across the days. Each day is a button that opens it, read as the strip on Log is:
 * "Today, done, BJJ logged". A day done since Today last drew the week (a workout finished and come back
 * from, a class logged) draws its mark on, the fill sweeping round and the check landing; the days done as
 * Today opens are simply done. What was drawn is kept with the entry, so coming back from the workout counts.
 */
@Composable
internal fun WeekDots(week: List<DayCell>, onDay: (Long) -> Unit, modifier: Modifier = Modifier) {
    val sports = week.any { it.sport != null }
    val doneNow = week.filter { it.state == DayState.Done }.map { it.epochDay }
    var doneDrawn by rememberSaveable(stateSaver = doneDaysSaver) { mutableStateOf(doneNow.toSet()) }
    LaunchedEffect(doneNow) { doneDrawn = doneNow.toSet() }
    val todayEpochDay = week.firstOrNull { it.today }?.epochDay
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        week.forEachIndexed { index, day ->
            key(day.epochDay) {
                val interaction = remember { MutableInteractionSource() }
                val name = if (day.today) stringResource(Res.string.history_today) else weekdayText(day.weekday)
                val description = dayDescription(name, day)
                // Where today's block sits in its column, so the column can light it from outside its own clip.
                val dotY = remember { mutableFloatStateOf(Float.NaN) }
                Column(
                    Modifier
                        .weight(1f)
                        .todayGlow(day, IntervalTheme.palette.accentFill, dotY)
                        .surfaceButton(interaction, Corners.radius12, Color.Transparent, { onDay(day.epochDay) })
                        .clearAndSetSemantics { contentDescription = description },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.space8),
                ) {
                    DayWeekdayLabel(day)
                    DayDot(
                        day,
                        drawOn = day.state == DayState.Done && day.epochDay !in doneDrawn,
                        modifier = Modifier.onPlaced {
                            dotY.floatValue = it.positionInParent().y + it.size.height / 2f
                        },
                        delayMillis = Motion.STAGGER_MILLIS * index,
                        ahead = todayEpochDay != null && day.epochDay >= todayEpochDay,
                    )
                    if (sports && !isLargeText()) DaySportLabel(day)
                }
            }
        }
    }
}

/** A day's short name over its circle; with large text ([isLargeText]) its initial alone. */
@Composable
private fun DayWeekdayLabel(day: DayCell, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val large = isLargeText()
    Text(
        weekdayText(day.weekday, if (large) WeekdayForm.Initial else WeekdayForm.Short),
        style = IntervalTheme.type.caption,
        color = if (day.today) palette.accent else palette.textDim,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Visible,
        modifier = modifier,
    )
}

/** A day's sport short name under its circle, kept level across the week when any day carries one. */
@Composable
private fun DaySportLabel(day: DayCell, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    Text(
        day.sport?.let { sportShort(it) }.orEmpty(),
        style = IntervalTheme.type.caption,
        color = if (day.sportLogged) palette.text else palette.textDim,
        maxLines = 1,
        softWrap = false,
        // A name wider than its day's column runs into the gap beside it, not off its end.
        overflow = TextOverflow.Visible,
        modifier = modifier,
    )
}

/** The days drawn done, kept across the entry's recreation: a `Set<Long>` saved as a list. */
private val doneDaysSaver = listSaver<Set<Long>, Long>(save = { it.toList() }, restore = { it.toSet() })

/**
 * One day's circle, by its state: today is filled in the gold, past done days in their kind's colour with a check,
 * planned days wear a dashed ring, missed days a dim one struck through, and rest days no circle, a quiet date or dot
 * alone. A done day told to [drawOn]
 * sweeps its fill round from twelve over [Motion.ENTER_MILLIS], after [delayMillis], and lands its check on a
 * spring; at once under reduced motion.
 */
@Composable
private fun DayDot(
    day: DayCell,
    drawOn: Boolean,
    delayMillis: Int,
    modifier: Modifier = Modifier,
    ahead: Boolean = day.today,
) {
    val palette = IntervalTheme.palette
    val reducedMotion = prefersReducedMotion()
    // Latched as the day turns done: the strip marks it drawn right after, which must not cut the sweep short.
    val play = remember(day.state == DayState.Done) { drawOn && !reducedMotion }
    val sweep = remember { Animatable(1f) }
    val check = remember { Animatable(1f) }
    LaunchedEffect(play) {
        if (play) {
            sweep.snapTo(0f)
            check.snapTo(0f)
            delay(delayMillis.toLong())
            sweep.animateTo(1f, tween(Motion.ENTER_MILLIS, easing = EnterEasing))
            check.animateTo(1f, pressSpring())
        } else {
            sweep.snapTo(1f)
            check.snapTo(1f)
        }
    }
    // Filled in its kind's colour, as the Log's days are: a check on a wash of clay read as a day gone wrong.
    val fill = doneColor(day)
    val checkInk = palette.onFill(fill)
    val surface = when {
        day.state == DayState.Done ->
            Modifier
                .drawBehind {
                    val radius = hypot(size.width, size.height) / 2
                    drawArc(
                        fill,
                        Angles.TWELVE_O_CLOCK,
                        Angles.FULL_TURN * sweep.value,
                        useCenter = true,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2, radius * 2),
                    )
                }

        day.today -> Modifier.background(palette.accentFill)

        day.state == DayState.Planned -> Modifier.plannedDay(palette)

        day.state == DayState.Missed -> Modifier.missedDay(palette)

        // A rest day has no block at all, its date or dot alone: each state has a shape of its own, not a colour.
        else -> Modifier
    }
    val shape = if (day.state == DayState.Done) doneShape(day) else CircleShape
    Box(
        modifier.size(Sizes.weekDayDot).clip(shape).then(surface),
        contentAlignment = Alignment.Center,
    ) {
        // Each day still ahead says its date: today's on the gold, a planned or rest day's dim. A missed day has its
        // slash, a done one its check. The block is a seventh of the page, so the date grows only as far as it holds.
        if (day.dated(ahead)) {
            TextScaleAtMost(LARGE_FONT_SCALE) {
                Text(
                    day.dayOfMonth.toString(),
                    style = IntervalTheme.type.label,
                    color = if (day.today) palette.onFill(palette.accentFill) else palette.textDim,
                    maxLines = 1,
                )
            }
        }
        if (day.state == DayState.Done) {
            Icon(
                IntervalIcons.Check,
                null,
                tint = checkInk,
                modifier = Modifier.size(Sizes.chipIcon).graphicsLayer {
                    scaleX = check.value
                    scaleY = check.value
                },
            )
        }
        if (day.restDot && !ahead) {
            Box(
                Modifier
                    .size(Sizes.restDot)
                    .clip(CircleShape)
                    .background(palette.textDim.copy(alpha = Opacity.DISABLED)),
            )
        }
    }
}

/**
 * Today's block lit: [gold] round it, fading out past its edge, as the day's Start glows. No other day's is. Drawn
 * by the day's column, before it clips to its own corners, round the block's centre at [dotY] down it: the glow
 * reaches past the column's sides, so drawn by the block itself it was cut off square.
 */
private fun Modifier.todayGlow(day: DayCell, gold: Color, dotY: FloatState): Modifier = if (!day.today) {
    this
} else {
    drawWithCache {
        val y = dotY.floatValue
        val reach = Sizes.weekDayDot.toPx() * TODAY_GLOW_REACH
        val brush = Brush.radialGradient(
            TODAY_GLOW_FROM to gold.copy(alpha = Opacity.START_SHADOW),
            1f to Color.Transparent,
            center = Offset(size.width / 2, if (y.isNaN()) 0f else y),
            radius = reach,
        )
        onDrawBehind { if (!y.isNaN()) drawCircle(brush, reach, Offset(size.width / 2, y)) }
    }
}

/** How far today's glow reaches from the block's centre, in block widths, and where inside it starts to fade. */
private const val TODAY_GLOW_REACH = 0.85f
private const val TODAY_GLOW_FROM = 0.5f

/**
 * Whether a day's block says its date: a day still [ahead] (today or after it), planned or rest, until it is done.
 * A day gone by has its mark instead: its check, its slash, or a rest day's dot.
 */
internal fun DayCell.dated(ahead: Boolean): Boolean =
    ahead && state != DayState.Done && (today || state == DayState.Planned || state == DayState.Rest)

/** Whether a day's block can wear the rest dot: a rest day not today, gone by or where its date would not fit. */
private val DayCell.restDot: Boolean
    get() = !today && state == DayState.Rest
