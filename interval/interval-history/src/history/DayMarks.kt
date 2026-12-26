package dev.justinsmith.interval.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.justinsmith.interval.history.resources.Res
import dev.justinsmith.interval.history.resources.history_state_missed
import dev.justinsmith.interval.history.resources.history_state_planned
import dev.justinsmith.interval.history.resources.history_today
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.IntervalPalette
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import org.jetbrains.compose.resources.stringResource

/**
 * A done day's colour, on Today's week and the month alike: the kind most of its time went on; with nothing timed, a
 * sport logged has the sport's own and anything else a Lift session that took no time, in the accent.
 */
@Composable
fun doneColor(day: DayCell): Color = kindColor(day.doneKind())

/** A done day's shape, its kind's ([kindShape]), on Today's week and the month alike. */
fun doneShape(day: DayCell): Shape = kindShape(day.doneKind())

/** The kind most of a done day's time went on, a sport's where it held nothing timed. */
internal fun DayCell.doneKind(): WorkoutKind {
    val intervalSeconds = seconds - liftSeconds - mobilitySeconds
    return when {
        seconds == 0 -> if (sportLogged) WorkoutKind.Sport else WorkoutKind.Strength
        liftSeconds >= mobilitySeconds && liftSeconds >= intervalSeconds -> WorkoutKind.Strength
        mobilitySeconds >= intervalSeconds -> WorkoutKind.Mobility
        else -> WorkoutKind.Conditioning
    }
}

/**
 * The key under the month's calendar, for sighted users, of the marks it draws: the kinds its days done were mostly
 * of ([cells]), in their colours, then today, a day planned and one missed. The calendar reads its days' states aloud
 * itself.
 */
@Composable
internal fun Legend(cells: List<DayCell>, modifier: Modifier = Modifier) {
    val done = cells.filter { it.inMonth && it.state == DayState.Done }.map { it.doneKind() }.toSet()
    val palette = IntervalTheme.palette
    // On a narrow column the keys wrap rather than run off the card.
    FlowRow(
        modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.space16),
        verticalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        WorkoutKind.entries.filter { it in done }.forEach { kind ->
            LegendItem(kindName(kind)) {
                KindSwatch(kind)
            }
        }
        if (cells.any { it.inMonth && it.today }) TodayItem()
        LegendItem(stringResource(Res.string.history_state_planned)) {
            Box(Modifier.size(Sizes.legendSwatch).plannedDay(palette))
        }
        LegendItem(stringResource(Res.string.history_state_missed)) {
            Box(Modifier.size(Sizes.legendSwatch).missedDay(palette))
        }
    }
}

/** A planned day still to come, on Today's week, the month and its key: a dashed ring in the accent. */
fun Modifier.plannedDay(palette: IntervalPalette): Modifier = drawBehind {
    val stroke = Sizes.border.toPx()
    val dash = PathEffect.dashPathEffect(floatArrayOf(Sizes.dayDash.toPx(), Sizes.dayDashGap.toPx()))
    drawCircle(
        color = palette.accent,
        radius = (size.minDimension - stroke) / 2,
        style = Stroke(width = stroke, pathEffect = dash),
    )
}

/**
 * Today, on the month, the twelve weeks and their keys: a solid ring in the text's ink, round the [shape] of what was
 * done. No kind has that colour, where the gold would read as a strength day done in dark theme.
 */
fun Modifier.todayRing(palette: IntervalPalette, shape: Shape = Corners.full): Modifier =
    border(Sizes.border, palette.text, shape)

/** A planned day gone by undone, on Today's week, the month and its key: a dim ring, struck through. */
fun Modifier.missedDay(palette: IntervalPalette): Modifier = border(Sizes.hairline, palette.textDim, Corners.full)
    .drawBehind {
        val half = size.minDimension * SLASH_SHARE
        drawLine(
            palette.textDim,
            Offset(center.x - half, center.y + half),
            Offset(center.x + half, center.y - half),
            strokeWidth = Sizes.hairline.toPx(),
        )
    }

/** A kind's colour and shape, as a key shows them beside its name. */
@Composable
private fun KindSwatch(kind: WorkoutKind) {
    Box(Modifier.size(Sizes.legendSwatch).background(kindColor(kind), kindShape(kind)))
}

/** The key of every kind there is, each in its colour and shape, and of today. */
@Composable
internal fun KindLegend(modifier: Modifier = Modifier) {
    FlowRow(
        modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.space16),
        verticalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        WorkoutKind.entries.forEach { kind -> LegendItem(kindName(kind)) { KindSwatch(kind) } }
        TodayItem()
    }
}

@Composable
private fun TodayItem() {
    LegendItem(stringResource(Res.string.history_today)) {
        Box(Modifier.size(Sizes.legendSwatch).todayRing(IntervalTheme.palette))
    }
}

@Composable
private fun LegendItem(label: String, swatch: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        swatch()
        Text(label, style = IntervalTheme.type.caption, color = IntervalTheme.palette.textDim)
    }
}

/** How far a struck-out day's line runs from its centre, each way along both axes: to its ring's edge. */
private const val SLASH_SHARE = 0.354f

/** The mark of a kind, as the log's rows stripe it: the accent for Lift, work, rest for mobility, a sport its own. */
@Composable
internal fun kindColor(kind: WorkoutKind): Color {
    val palette = IntervalTheme.palette
    return when (kind) {
        WorkoutKind.Strength -> palette.accent
        WorkoutKind.Conditioning -> palette.workMark
        WorkoutKind.Mobility -> palette.restMark
        WorkoutKind.Sport -> palette.sportMark
    }
}

/**
 * The shape a kind's done days are drawn in, so they are told apart by more than their colour: strength a circle,
 * conditioning a square with its corners eased, mobility a leaf, and a sport a shield, flat along its top.
 */
fun kindShape(kind: WorkoutKind): Shape = when (kind) {
    WorkoutKind.Strength -> CircleShape
    WorkoutKind.Conditioning -> RoundedCornerShape(SQUARE_CORNER)
    WorkoutKind.Mobility -> RoundedCornerShape(ROUND_CORNER, LEAF_TIP, ROUND_CORNER, LEAF_TIP)
    WorkoutKind.Sport -> RoundedCornerShape(LEAF_TIP, LEAF_TIP, ROUND_CORNER, ROUND_CORNER)
}

/** Corners as a share of the mark's side, so a key's swatch and a day are one shape. */
private const val ROUND_CORNER = 50
private const val SQUARE_CORNER = 24
private const val LEAF_TIP = 8
