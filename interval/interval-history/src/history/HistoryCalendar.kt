package dev.justinsmith.interval.history

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import dev.justinsmith.interval.history.resources.Res
import dev.justinsmith.interval.history.resources.history_bar_minutes
import dev.justinsmith.interval.history.resources.history_day_cd
import dev.justinsmith.interval.history.resources.history_sport_logged_cd
import dev.justinsmith.interval.history.resources.history_sport_passed_cd
import dev.justinsmith.interval.history.resources.history_sport_planned_cd
import dev.justinsmith.interval.history.resources.history_state_done_cd
import dev.justinsmith.interval.history.resources.history_state_missed_cd
import dev.justinsmith.interval.history.resources.history_state_planned_cd
import dev.justinsmith.interval.history.resources.history_state_rest_cd
import dev.justinsmith.interval.history.resources.history_today
import dev.justinsmith.interval.plan.sportName
import dev.justinsmith.interval.plan.sportShort
import dev.justinsmith.interval.platform.prefersReducedMotion
import dev.justinsmith.interval.timer.DAYS_PER_WEEK
import dev.justinsmith.interval.timer.SECONDS_PER_MINUTE
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.IntervalSizes
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.LARGE_FONT_SCALE
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.Opacity
import dev.justinsmith.interval.ui.Radius
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.TextScaleAtMost
import dev.justinsmith.interval.ui.WeekdayForm
import dev.justinsmith.interval.ui.isLargeText
import dev.justinsmith.interval.ui.surfaceButton
import dev.justinsmith.interval.ui.weekdayText
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * Monday to Sunday: a bar for each day worked, its minutes over it, as tall as its time against the longest and
 * split by kind, each in its colour on the log's rows: Lift's sessions in the accent under the interval workouts in
 * the work mark, under mobility in the rest mark; a low outlined block for a day still planned, a filled one for a
 * missed day, and nothing for a rest day. The bars grow up from the baseline as the tab opens, one after another. A
 * day of a sport has it named under its initial ("BJJ", "Climb"), brighter once logged, and a day that holds nothing
 * else is a block in the sport's colour when it is; a week with any sport keeps that line under every day, so the
 * bars stay level. Each day is a button that opens it.
 */
@Composable
internal fun WeekStrip(week: List<DayCell>, onDay: (Long) -> Unit, modifier: Modifier = Modifier) {
    val max = week.maxOfOrNull { it.seconds } ?: 0
    val sports = week.any { it.sport != null }
    // The tallest bar's minutes stand over it, so the strip keeps a line of them above the bars.
    val minutesRoom = with(LocalDensity.current) { IntervalTheme.type.caption.lineHeight.toDp() }
    Row(
        modifier.fillMaxWidth().weekBaseline(IntervalTheme.palette.line, minutesRoom),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
        verticalAlignment = Alignment.Bottom,
    ) {
        week.forEachIndexed { index, day ->
            key(day.epochDay) {
                val interaction = remember { MutableInteractionSource() }
                // Each day is its own button, read by name and state: "Monday, done", "Today, planned".
                val name = if (day.today) stringResource(Res.string.history_today) else weekdayText(day.weekday)
                val description = dayDescription(name, day)
                Column(
                    Modifier
                        .weight(1f)
                        .surfaceButton(interaction, Corners.radius12, Color.Transparent, { onDay(day.epochDay) })
                        .clearAndSetSemantics { contentDescription = description },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.space8),
                ) {
                    Column(
                        Modifier.fillMaxWidth().height(IntervalSizes.weekBar + minutesRoom),
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (day.seconds > 0) {
                            // Over a bar a seventh of the card wide: larger than this it would run into the next.
                            TextScaleAtMost(LARGE_FONT_SCALE) {
                                Text(
                                    stringResource(
                                        Res.string.history_bar_minutes,
                                        (day.seconds / SECONDS_PER_MINUTE).coerceAtLeast(1),
                                    ),
                                    style = IntervalTheme.type.caption,
                                    color = IntervalTheme.palette.textDim,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Visible,
                                )
                            }
                        }
                        DayBar(day, if (max > 0) day.seconds.toFloat() / max else 0f, index)
                    }
                    StripLabels(day, sports)
                }
            }
        }
    }
}

/** A day's initial under its bar, and its sport's short name under that when the week has any ([sports]). */
@Composable
private fun StripLabels(day: DayCell, sports: Boolean, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            weekdayText(day.weekday, WeekdayForm.Initial),
            style = IntervalTheme.type.caption,
            color = if (day.today) palette.accent else palette.textDim,
        )
        // Not with large text, which a column has no room for: the day's description still says the sport.
        if (sports && !isLargeText()) {
            // Empty on a day with no sport: the line keeps its height, and the bars their level.
            Text(
                day.sport?.let { sportShort(it) }.orEmpty(),
                style = IntervalTheme.type.caption,
                color = if (day.sportLogged) palette.text else palette.textDim,
                maxLines = 1,
                softWrap = false,
                // A name wider than its day's column runs into the gap beside it, not off its end.
                overflow = TextOverflow.Visible,
            )
        }
    }
}

/** Top-rounded bar shape for completed days on the week bar chart. */
private val WeekBarShape = RoundedCornerShape(
    topStart = Radius.radius12,
    topEnd = Radius.radius12,
    bottomStart = Spacing.space4,
    bottomEnd = Spacing.space4,
)

/** A dashed rounded outline for a planned day still to come on the week chart. */
private fun Modifier.dashedBox(color: Color): Modifier = drawBehind {
    val stroke = Sizes.border.toPx()
    val dash = PathEffect.dashPathEffect(floatArrayOf(Sizes.dayDash.toPx(), Sizes.dayDashGap.toPx()))
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(Radius.radius12.toPx()),
        style = Stroke(width = stroke, pathEffect = dash),
    )
}

/** A kind's share of a day's bar: its [seconds] and the colour it is marked in. */
private data class DayPart(val seconds: Int, val color: Color)

/** A day's time by kind, as its bar stacks it from the top: mobility, the interval workouts, Lift's sessions. */
@Composable
private fun dayParts(day: DayCell): List<DayPart> {
    val palette = IntervalTheme.palette
    val intervalSeconds = day.seconds - day.liftSeconds - day.mobilitySeconds
    return listOf(
        DayPart(day.mobilitySeconds, palette.restMark),
        DayPart(intervalSeconds, palette.workMark),
        DayPart(day.liftSeconds, palette.accent),
    ).filter { it.seconds > 0 }
}

/**
 * The line the week's bars stand on: a hairline across the strip at the foot of its bars, which every day keeps
 * at the same height over its labels.
 */
private fun Modifier.weekBaseline(color: Color, over: Dp): Modifier = drawBehind {
    val stroke = Sizes.hairline.toPx()
    val y = (IntervalSizes.weekBar + over).toPx() - stroke / 2f
    drawLine(color, Offset(0f, y), Offset(size.width, y), stroke)
}

/**
 * Light from above on a bar, over whatever colours it is stacked of: a brighter lip at its top and nothing under
 * it, so each kind's share below the lip is its own colour exactly, which is what the bar is read by. The brush
 * is built once a size.
 */
private fun Modifier.topLit(): Modifier = drawWithCache {
    val light = Brush.verticalGradient(
        0f to Color.White.copy(alpha = BAR_LIP_ALPHA),
        1f to Color.Transparent,
    )
    onDrawWithContent {
        drawContent()
        // The brush runs the height of what it fills: the lip alone.
        drawRect(light, size = size.copy(height = size.height * BAR_LIP_STOP))
    }
}

private const val GROW_DAMPING = 0.8f

private const val BAR_LIP_ALPHA = 0.26f
private const val BAR_LIP_STOP = 0.22f

@Composable
private fun DayBar(day: DayCell, share: Float, index: Int) {
    val palette = IntervalTheme.palette
    when (day.state) {
        // A sport logged and nothing timed: it has no length to draw, so a block, in the colour a sport is marked in.
        DayState.Done if day.seconds == 0 && day.sportLogged -> Box(
            Modifier
                .fillMaxWidth()
                .height(Sizes.weekBarMark)
                .clip(Corners.radius12)
                .background(palette.sportMark),
        )

        DayState.Done -> {
            val reducedMotion = prefersReducedMotion()
            val grown = remember { Animatable(if (reducedMotion) share else 0f) }
            LaunchedEffect(share, reducedMotion) {
                if (reducedMotion) {
                    grown.snapTo(share)
                } else {
                    // One after another along the week, each springing up to its height with the slightest give.
                    delay(index * Motion.STAGGER_MILLIS.toLong())
                    grown.animateTo(share, spring(dampingRatio = GROW_DAMPING, stiffness = Spring.StiffnessLow))
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    // Grown in the layout, not the composition: the bar is laid out again each frame it grows,
                    // and nothing in it composed again.
                    .layout { measurable, constraints ->
                        val grownTo = (IntervalSizes.weekBar * grown.value).coerceAtLeast(Sizes.weekBarEmpty)
                        val height = constraints.constrainHeight(grownTo.roundToPx())
                        val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }
                    .clip(WeekBarShape)
                    .topLit(),
            ) {
                // Top to bottom: mobility over the interval workouts over Lift's sessions, each its share of the
                // day in its kind's colour. A day with no time to share out (a session that took none) is Lift's.
                val parts = dayParts(day).ifEmpty { listOf(DayPart(1, palette.accent)) }
                parts.forEach { part ->
                    Box(Modifier.fillMaxWidth().weight(part.seconds.toFloat()).background(part.color))
                }
            }
        }

        DayState.Planned -> Box(Modifier.fillMaxWidth().height(Sizes.weekBarMark).dashedBox(palette.accent))

        DayState.Missed -> Box(
            Modifier
                .fillMaxWidth()
                .height(Sizes.weekBarMark)
                .border(Sizes.hairline, palette.textDim, Corners.radius12)
                .drawBehind {
                    // An outline and a short slash across it, as the month's ring for a missed day has.
                    val half = size.minDimension / 4
                    drawLine(
                        palette.textDim,
                        Offset(center.x - half, center.y + half),
                        Offset(center.x + half, center.y - half),
                        strokeWidth = Sizes.border.toPx(),
                        cap = StrokeCap.Round,
                    )
                },
        )

        // Nothing drawn, as Today's week has it: a grey bar read as a short workout. Its room is kept, so the
        // strip's days line up.
        DayState.Rest -> Spacer(Modifier.fillMaxWidth().height(Sizes.weekBarEmpty))
    }
}

/**
 * Whole weeks, Monday first, in the marks Today's week has: a day done filled in its kind's colour and shape
 * ([kindShape]), a dashed ring for one planned, a dim ring struck through for one missed, and today a solid
 * ring in the text's ink ([todayRing]).
 */
@Composable
internal fun MonthCalendar(cells: List<DayCell>, onDay: (Long) -> Unit, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.space4)) {
        Row(Modifier.clearAndSetSemantics {}) {
            for (weekday in 1..DAYS_PER_WEEK) {
                Text(
                    weekdayText(weekday, WeekdayForm.Initial),
                    style = IntervalTheme.type.caption,
                    color = palette.textDim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        cells.chunked(DAYS_PER_WEEK).forEach { week ->
            Row {
                week.forEach { cell -> CalendarDay(cell, { onDay(cell.epochDay) }, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CalendarDay(cell: DayCell, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val description = dayDescription(cell.date, cell)
    Column(
        modifier
            .defaultMinSize(minWidth = IntervalSizes.calendarCell, minHeight = IntervalSizes.calendarCell)
            .surfaceButton(interaction, Corners.radius12, Color.Transparent, onClick)
            .clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.space4, Alignment.CenterVertically),
    ) {
        val mark = Modifier.size(IntervalSizes.calendarDay)
        val (shape, ink) = when {
            !cell.inMonth -> mark to palette.textDim.copy(alpha = Opacity.OUTSIDE_MONTH)

            cell.state == DayState.Done -> doneColor(cell).let {
                val filled = mark.background(it, doneShape(cell))
                (if (cell.today) filled.todayRing(palette, doneShape(cell)) else filled) to palette.onFill(it)
            }

            // Today stands out whether planned or not; what it holds is the card's under the month.
            cell.today -> mark.todayRing(palette) to palette.text

            cell.state == DayState.Planned -> mark.plannedDay(palette) to palette.text

            cell.state == DayState.Missed -> mark.missedDay(palette) to palette.textDim

            else -> mark to palette.text
        }
        Box(shape, contentAlignment = Alignment.Center) {
            // Its circle is the calendar's, a seventh of the card, so the date grows only as far as it holds.
            TextScaleAtMost(LARGE_FONT_SCALE) {
                Text(cell.dayOfMonth.toString(), style = IntervalTheme.type.label, color = ink)
            }
        }
    }
}

/**
 * A day and its state for screen readers: "Monday, done". A day of a sport says which and how it stands after it,
 * "Today, done, BJJ logged", and in place of "no workout" when the sport is all the day holds, "Today, BJJ planned".
 */
@Composable
fun dayDescription(name: String, cell: DayCell): String {
    val state = stringResource(
        when (cell.state) {
            DayState.Done -> Res.string.history_state_done_cd
            DayState.Planned -> Res.string.history_state_planned_cd
            DayState.Missed -> Res.string.history_state_missed_cd
            DayState.Rest -> Res.string.history_state_rest_cd
        },
    )
    val sport = cell.sport?.let {
        val standing = when {
            cell.sportLogged -> Res.string.history_sport_logged_cd
            cell.sportPassed -> Res.string.history_sport_passed_cd
            else -> Res.string.history_sport_planned_cd
        }
        stringResource(standing, sportName(it))
    }
    return when {
        sport == null -> stringResource(Res.string.history_day_cd, name, state)
        cell.state == DayState.Rest -> stringResource(Res.string.history_day_cd, name, sport)
        else -> stringResource(Res.string.history_day_cd, stringResource(Res.string.history_day_cd, name, state), sport)
    }
}
