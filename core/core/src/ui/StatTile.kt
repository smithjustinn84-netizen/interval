package dev.justinsmith.interval.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString

/**
 * A figure with its caption on a card: "Time 14:32". Given the number behind it as [rank], the figure rolls
 * to each new value; a figure that ticks every second (Time) passes none and simply changes. A [unit] follows the
 * figure small ("1,440 kg"), so the number is what is read.
 */
@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    rank: Int? = null,
    unit: String? = null,
) {
    val palette = IntervalTheme.palette
    Column(
        modifier
            .clip(Corners.radius18)
            .background(palette.glass)
            .border(Sizes.hairline, palette.edge, Corners.radius18)
            .padding(horizontal = Spacing.space12, vertical = Spacing.space12)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(label, style = IntervalTheme.type.caption, color = palette.textDim)
        if (rank != null) {
            RollingText(value, rising = rememberRising(rank), style = IntervalTheme.type.stat, color = palette.text)
        } else {
            Figure(value, unit)
        }
    }
}

/** One of [StatTiles]' figures; [share] is how much of the row it takes beside the others. */
@Immutable
data class StatFigure(val label: String, val value: String, val unit: String? = null, val share: Float = 1f)

/**
 * What a finished session or workout came to, a [StatTile] a figure: side by side, or with large text one under the
 * other, where a third of a phone's width would leave a clock no bigger than its caption.
 */
@Composable
fun StatTiles(figures: List<StatFigure>, modifier: Modifier = Modifier) {
    if (isLargeText()) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.space8)) {
            figures.forEach { StatTile(it.label, it.value, Modifier.fillMaxWidth(), unit = it.unit) }
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.space8)) {
            figures.forEach { StatTile(it.label, it.value, Modifier.weight(it.share), unit = it.unit) }
        }
    }
}

/** The figure, its [unit] small beside it on the same line, the two read as one: "1,440 kg". */
@Composable
private fun Figure(value: String, unit: String?) {
    val palette = IntervalTheme.palette
    if (unit == null) {
        FigureText(value, IntervalTheme.type.stat, color = palette.text)
        return
    }
    Row(
        Modifier.clearAndSetSemantics { text = AnnotatedString("$value $unit") },
        horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
    ) {
        FigureText(
            value,
            IntervalTheme.type.stat,
            Modifier.weight(1f, fill = false).alignByBaseline(),
            color = palette.text,
        )
        Text(unit, Modifier.alignByBaseline(), style = IntervalTheme.type.meta, color = palette.textDim, maxLines = 1)
    }
}
