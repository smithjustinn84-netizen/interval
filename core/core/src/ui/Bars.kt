package dev.justinsmith.interval.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/**
 * One bar of [Bars]: its [value] against the chart's top. [filled] bars are in the chart's tone, the rest in the quiet
 * surface; an [outlined] bar is one still going (this week), drawn as its outline over a wash of the tone.
 */
data class Bar(val value: Float, val filled: Boolean = true, val outlined: Boolean = false)

/**
 * Bars to scale, bottoms aligned: History's workouts a week, a test's attempts, the grip's weeks. [max] is the top
 * of the chart, [height] tall; a dashed [line] marks that value across it when given (a goal, a usual week). A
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
    height: Dp = Sizes.weeksChart,
    tone: Color = IntervalTheme.palette.accent,
) {
    val palette = IntervalTheme.palette
    val top = max.coerceAtLeast(MIN_MAX)
    Row(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description }
            .drawWithCache {
                val dash = line?.let { PathEffect.dashPathEffect(floatArrayOf(DASH, DASH)) }
                val stroke = Sizes.border.toPx()
                val baseline = size.height - stroke / 2f
                onDrawBehind {
                    drawLine(palette.line, Offset(0f, baseline), Offset(size.width, baseline), strokeWidth = stroke)
                    if (line != null && dash != null) {
                        val y = size.height * (1 - line / top)
                        drawLine(
                            palette.line,
                            Offset(0f, y),
                            Offset(size.width, y),
                            strokeWidth = stroke,
                            pathEffect = dash,
                        )
                    }
                }
            },
        horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEach { bar -> BarBox(bar, top, height, tone) }
    }
}

@Composable
private fun RowScope.BarBox(bar: Bar, top: Float, chart: Dp, tone: Color) {
    val palette = IntervalTheme.palette
    val height = (chart * (bar.value / top)).coerceAtLeast(Sizes.weekBarEmpty)
    val shape = Modifier.weight(1f).height(height).clip(Corners.radius12)
    // Lit from the top, as a [ProgressBar]'s fill is; a gradient with no ends of its own spans the bar it fills.
    val litFill = remember(tone) {
        Brush.verticalGradient(
            0f to lerp(tone, Color.White, BAR_HIGHLIGHT),
            BAR_LIT_STOP to tone,
            1f to lerp(tone, Color.Black, BAR_SHADE),
        )
    }
    Box(
        when {
            bar.outlined -> shape.background(palette.tint(tone)).border(Sizes.border, tone, Corners.radius12)
            bar.filled && bar.value > 0f -> shape.background(litFill)
            else -> shape.background(palette.surfaceVariant)
        },
    )
}

private const val DASH = 12f
private const val MIN_MAX = 1f
