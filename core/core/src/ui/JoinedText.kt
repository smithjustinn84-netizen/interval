package dev.justinsmith.interval.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import kotlin.math.roundToInt

/**
 * A line of parts joined by the app's dot ("about 35 min · Day 4 · Press · Row") that may run to a second line. It
 * breaks between parts, each kept whole ("Half guard × 4" never split), and the dot at a break is left out, so no
 * line starts or ends with one; only a part wider than the line itself wraps, on lines of its own. The lines sit
 * [align]ed under each other. It is read aloud, and found by a test, as [text] itself.
 */
@Composable
fun JoinedText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    align: Alignment.Horizontal = Alignment.Start,
) {
    val parts = remember(text) { text.split(JOIN) }
    val textAlign = if (align == Alignment.CenterHorizontally) TextAlign.Center else TextAlign.Start
    Layout(
        contents = listOf(
            { parts.forEach { Text(it, style = style, color = color, textAlign = textAlign) } },
            // One at the least: how tall a single line is, is read from it.
            { repeat(maxOf(parts.size - 1, 1)) { Text(DOT, style = style, color = color) } },
        ),
        modifier = modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
        measurePolicy = remember(style.lineHeight, align) { JoinedPolicy(style.lineHeight, align) },
    )
}

/**
 * Which of the parts, as wide as [widths], share a line at most [max] wide with a [dot] between them: as many as fit,
 * in order. A part [alone] (it wraps within itself) shares its line with none.
 */
internal fun joinedLines(
    widths: List<Int>,
    dot: Int,
    max: Int,
    alone: (Int) -> Boolean = { widths[it] > max },
): List<IntRange> = buildList {
    var first = 0
    var width = 0
    widths.forEachIndexed { index, part ->
        val parts = alone(index) || (index > first && alone(index - 1))
        if (index > first && (parts || width + dot + part > max)) {
            add(first until index)
            first = index
            width = part
        } else {
            width += if (index > first) dot + part else part
        }
    }
    if (widths.isNotEmpty()) add(first..widths.lastIndex)
}

/** Lays [JoinedText]'s parts out in lines, its dots between those that share one. */
private class JoinedPolicy(private val lineHeight: TextUnit, private val align: Alignment.Horizontal) :
    MultiContentMeasurePolicy {
    override fun MeasureScope.measure(
        measurables: List<List<Measurable>>,
        constraints: Constraints,
    ): MeasureResult {
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val parts = measurables[0].map { it.measure(loose) }
        val dots = measurables[1].map { it.measure(Constraints()) }
        val line = dots.first().height
        val dot = dots.first().width
        val lines = joinedLines(parts.map { it.width }, dot, constraints.maxWidth) { parts[it].height > line }
        val widths = lines.map { range -> range.sumOf { parts[it].width } + dot * (range.last - range.first) }
        val gap = gapUnder(line)
        val width = constraints.constrainWidth(widths.maxOrNull() ?: 0)
        val height = lines.sumOf { range -> range.maxOf { parts[it].height } } + gap * (lines.size - 1)
        return layout(width, constraints.constrainHeight(height)) {
            var y = 0
            lines.forEachIndexed { index, range ->
                var x = align.align(widths[index], width, layoutDirection)
                for (part in range) {
                    parts[part].placeRelative(x, y)
                    x += parts[part].width
                    if (part < range.last) {
                        dots[part].placeRelative(x, y)
                        x += dot
                    }
                }
                y += range.maxOf { parts[it].height } + gap
            }
        }
    }

    /** What a paragraph's line height adds between two lines that a line drawn alone hasn't. */
    private fun Density.gapUnder(line: Int): Int =
        if (lineHeight.isSp) (lineHeight.toPx() - line).roundToInt().coerceAtLeast(0) else 0

    override fun IntrinsicMeasureScope.minIntrinsicWidth(
        measurables: List<List<IntrinsicMeasurable>>,
        height: Int,
    ): Int = measurables[0].maxOfOrNull { it.minIntrinsicWidth(height) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(
        measurables: List<List<IntrinsicMeasurable>>,
        height: Int,
    ): Int {
        val (parts, dots) = measurables
        return parts.sumOf { it.maxIntrinsicWidth(height) } + dots.first().maxIntrinsicWidth(height) * (parts.size - 1)
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(
        measurables: List<List<IntrinsicMeasurable>>,
        width: Int,
    ): Int {
        val (parts, dots) = measurables
        val widths = parts.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val lines = joinedLines(widths, dots.first().maxIntrinsicWidth(Constraints.Infinity), width)
        val gap = gapUnder(dots.first().minIntrinsicHeight(Constraints.Infinity))
        return lines.sumOf { range -> range.maxOf { parts[it].minIntrinsicHeight(width) } } + gap * (lines.size - 1)
    }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(
        measurables: List<List<IntrinsicMeasurable>>,
        width: Int,
    ): Int = minIntrinsicHeight(measurables, width)
}

/** How two parts are joined (`common_joined` in each module's strings). */
private const val JOIN = " · "

/** The same as it is drawn between two parts, its spaces ones that count as width. */
private const val DOT = "\u00A0·\u00A0"
