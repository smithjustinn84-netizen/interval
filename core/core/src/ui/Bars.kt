package dev.justinsmith.interval.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

/**
 * One bar of [Bars]: its [value] against the chart's top. [filled] bars are in the chart's tone, the rest in the quiet
 * surface; an [outlined] bar is one still going (this week), drawn as its outline over a wash of the tone. Its [label]
 * is written over it: every bar's where they are short and few, else the tallest's alone, which gives the scale.
 */
data class Bar(
    val value: Float,
    val filled: Boolean = true,
    val outlined: Boolean = false,
    val label: String? = null,
)

/**
 * Bars to scale, bottoms aligned: History's workouts a week, a test's attempts, the grip's weeks. [max] is the top
 * of the chart, [height] tall, with room over it for the bars' labels when any has one; a dashed [line] marks that
 * value across it when given (a goal, a usual week), which a [DashedKey] near it names, or its own [lineLabel] at its
 * end; the bars then say their figures within them, where they have the room. A
 * filled bar is in [tone], the accent unless what is counted has a colour of its own, lit from the top, and all of
 * them stand on a hairline. The row reads as one node, [description] its words for a screen reader, so the bars
 * themselves say nothing.
 */
@Composable
fun Bars(
    bars: List<Bar>,
    max: Float,
    description: String,
    modifier: Modifier = Modifier,
    line: Float? = null,
    lineLabel: String? = null,
    height: Dp = Sizes.weeksChart,
    tone: Color = IntervalTheme.palette.accent,
) {
    val palette = IntervalTheme.palette
    val top = max.coerceAtLeast(MIN_MAX)
    val measurer = rememberTextMeasurer()
    val style = IntervalTheme.type.caption.copy(color = palette.textDim)
    val labels = rememberBarLabels(bars, tone, style, measurer)
    val lineText = remember(lineLabel, style, measurer) { lineLabel?.let { measurer.measure(it, style, maxLines = 1) } }
    val room = with(LocalDensity.current) { labels.height.toDp() }
    Row(
        modifier
            .fillMaxWidth()
            .height(height + room)
            .semantics { contentDescription = description }
            .drawWithCache {
                val dash = line?.let { dashes() }
                val stroke = Sizes.border.toPx()
                val baseline = size.height - stroke / 2f
                val chart = height.toPx()
                val gap = Spacing.space4.toPx()
                val placed = placedLabels(bars, top, chart, labels, lined = line != null)
                onDrawWithContent {
                    drawLine(palette.line, Offset(0f, baseline), Offset(size.width, baseline), strokeWidth = stroke)
                    drawContent()
                    // Over the bars, so a bar that passes the line still shows where it lies.
                    if (line != null && dash != null) {
                        val y = size.height - chart * (line / top)
                        dashedLine(y, palette.textDim, dash, around = placed, gap = gap)
                        lineText?.let { drawText(it, topLeft = Offset(size.width - it.size.width, y - it.size.height)) }
                    }
                    placed.forEach { drawText(it.text, topLeft = it.at) }
                }
            },
        horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEach { bar -> BarBox(bar, top, height, tone) }
    }
}

/** The bars' figures, measured: each as it reads [over] its bar, and in the ink that reads [within] it. */
private class BarLabels(val over: List<TextLayoutResult?>, val within: List<TextLayoutResult?>) {
    /** The room they take over the tallest bar. */
    val height: Int = over.maxOfOrNull { it?.size?.height ?: 0 } ?: 0
}

@Composable
private fun rememberBarLabels(bars: List<Bar>, tone: Color, style: TextStyle, measurer: TextMeasurer): BarLabels {
    val palette = IntervalTheme.palette
    return remember(bars, tone, style, measurer) {
        fun measured(bar: Bar, ink: Color) =
            bar.label?.let { measurer.measure(it, style.copy(color = ink), maxLines = 1, softWrap = false) }
        BarLabels(
            over = bars.map { measured(it, style.color) },
            within = bars.map { bar ->
                measured(
                    bar,
                    when {
                        bar.outlined -> palette.text
                        bar.filled -> palette.onFill(tone)
                        else -> palette.onFill(lerp(palette.surface, tone, BAR_SHORT))
                    },
                )
            },
        )
    }
}

/**
 * Where each figure goes in a chart [chart] tall: over its bar; or within it where a line crosses the chart ([lined])
 * and it fits, as over a bar just short of the line it would stand on the line as if it were the line's.
 */
private fun CacheDrawScope.placedLabels(
    bars: List<Bar>,
    top: Float,
    chart: Float,
    labels: BarLabels,
    lined: Boolean,
): List<PlacedLabel> {
    val gap = Spacing.space4.toPx()
    val slot = (size.width - gap * (bars.size - 1)) / bars.size.coerceAtLeast(1)
    return bars.mapIndexedNotNull { index, bar ->
        val over = labels.over[index] ?: return@mapIndexedNotNull null
        val within = labels.within[index] ?: over
        val centre = index * (slot + gap) + slot / 2f
        val left = (centre - over.size.width / 2f).coerceIn(0f, maxOf(size.width - over.size.width, 0f))
        val tall = maxOf(chart * (bar.value / top), Sizes.weekBarEmpty.toPx())
        val fits = tall >= over.size.height + gap * 2 && slot >= over.size.width + gap
        if (lined && fits) {
            PlacedLabel(within, Offset(left, size.height - tall + gap))
        } else {
            PlacedLabel(over, Offset(left, size.height - tall - over.size.height))
        }
    }
}

/** A bar's figure and where it is written. */
private class PlacedLabel(val text: TextLayoutResult, val at: Offset) {
    fun crossedAt(y: Float): Boolean = y >= at.y && y <= at.y + text.size.height
}

/** A dashed line the chart's width at [y], stopping [gap] either side of a label it would strike through. */
private fun DrawScope.dashedLine(y: Float, color: Color, dash: PathEffect, around: List<PlacedLabel>, gap: Float) {
    val breaks = around.filter { it.crossedAt(y) }
    val starts = listOf(0f) + breaks.map { it.at.x + it.text.size.width + gap }
    val ends = breaks.map { it.at.x - gap } + size.width
    starts.zip(ends).filter { (from, to) -> to > from }.forEach { (from, to) ->
        drawLine(color, Offset(from, y), Offset(to, y), strokeWidth = Sizes.border.toPx(), pathEffect = dash)
    }
}

/** What the dashed line across a chart stands for, as its [text] after a length of the line itself. */
@Composable
fun DashedKey(text: String, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        Spacer(
            Modifier.width(Sizes.dashedKey).height(Sizes.border).drawWithCache {
                val dash = dashes()
                onDrawBehind {
                    drawLine(
                        palette.textDim,
                        Offset(0f, center.y),
                        Offset(size.width, center.y),
                        strokeWidth = size.height,
                        pathEffect = dash,
                    )
                }
            },
        )
        Text(text, style = IntervalTheme.type.caption, color = palette.textDim)
    }
}

private fun Density.dashes(): PathEffect =
    PathEffect.dashPathEffect(floatArrayOf(Sizes.dayDash.toPx(), Sizes.dayDashGap.toPx()))

@Composable
private fun RowScope.BarBox(bar: Bar, top: Float, chart: Dp, tone: Color) {
    val palette = IntervalTheme.palette
    val height = (chart * (bar.value / top)).coerceAtLeast(Sizes.weekBarEmpty)
    // As wide as its share of the chart, but for a few bars, which would be blocks.
    val shape = Modifier.widthIn(max = Sizes.barMaxWidth).fillMaxWidth().height(height).clip(Corners.radius12)
    // Lit from the top, as a [ProgressBar]'s fill is; a gradient with no ends of its own spans the bar it fills.
    val litFill = remember(tone) {
        Brush.verticalGradient(
            0f to lerp(tone, Color.White, BAR_HIGHLIGHT),
            BAR_LIT_STOP to tone,
            1f to lerp(tone, Color.Black, BAR_SHADE),
        )
    }
    Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
        Box(
            when {
                bar.outlined -> shape.background(palette.tint(tone)).border(Sizes.border, tone, Corners.radius12)

                bar.filled && bar.value > 0f -> shape.background(litFill)

                // Short of its line: its tone still, but flat and paler, so it is a bar and not the card.
                bar.value > 0f -> shape.background(lerp(palette.surface, tone, BAR_SHORT))

                else -> shape.background(palette.surfaceVariant)
            },
        )
    }
}

private const val MIN_MAX = 1f

/** How much of the tone a bar short of its line keeps. */
private const val BAR_SHORT = 0.45f
