package dev.justinsmith.lift.session

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.justinsmith.interval.platform.prefersReducedMotion
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StandardEasing
import dev.justinsmith.lift.ui.LiftSizes

/**
 * An EMOM's minutes as a track of pips, [TimedBlockScaffold]'s track: the [done] ones in the workout's done gold,
 * the one under way ([done] + 1, unless all are done) in [color], the phase's, breathing, and those to come dim.
 * Past [MAX_MINUTE_PIPS] a pip is too thin to count, so it is one bar instead, filled as far as the minutes done
 * with the minute under way in [color] at its head. Decorative: the heading over it says "Minute 3 of 10". The
 * breathing stands still under reduced motion.
 */
@Composable
internal fun MinutePips(done: Int, of: Int, color: Color, modifier: Modifier = Modifier) {
    if (of <= 0) return
    val colors = IntervalTheme.workout
    val gold = colors.done
    val dim = colors.control
    val breath = rememberBreath()
    Spacer(
        modifier
            .fillMaxWidth()
            .height(LiftSizes.minutePip)
            .clearAndSetSemantics {}
            .drawWithCache {
                val radius = CornerRadius(size.height / 2f)
                val summary = of > MAX_MINUTE_PIPS
                val gap = if (summary) 0f else LiftSizes.minutePipGap.toPx()
                val each = (size.width - gap * (of - 1)) / of
                val pip = Size(each, size.height)
                onDrawBehind {
                    if (summary) {
                        drawRoundRect(dim, size = size, cornerRadius = radius)
                        val head = minOf(done + 1, of)
                        if (done < of) {
                            drawRoundRect(
                                color,
                                size = Size(each * head, size.height),
                                cornerRadius = radius,
                                alpha = breath.value,
                            )
                        }
                        if (done > 0) drawRoundRect(gold, size = Size(each * done, size.height), cornerRadius = radius)
                    } else {
                        repeat(of) { index ->
                            val at = Offset(index * (each + gap), 0f)
                            when {
                                index < done -> drawRoundRect(gold, at, pip, radius)
                                index == done -> drawRoundRect(color, at, pip, radius, alpha = breath.value)
                                else -> drawRoundRect(dim, at, pip, radius)
                            }
                        }
                    }
                }
            },
    )
}

/** The pip under way's breath, [Motion.BREATH_MIN_ALPHA] to 1 and back, read as it is drawn; 1 under reduced motion. */
@Composable
private fun rememberBreath(): State<Float> {
    if (prefersReducedMotion()) return remember { mutableFloatStateOf(1f) }
    return rememberInfiniteTransition().animateFloat(
        1f,
        Motion.BREATH_MIN_ALPHA,
        infiniteRepeatable(tween(Motion.BREATH_MILLIS, easing = StandardEasing), RepeatMode.Reverse),
    )
}

/** The most minutes drawn a pip each: past it they are one bar. */
internal const val MAX_MINUTE_PIPS = 20

private const val PREVIEW_LONG = 30
private const val PREVIEW_LONG_DONE = 11

@PreviewFormFactors
@Composable
private fun MinutePipsPreview() {
    IntervalTheme(darkTheme = true) {
        val colors = IntervalTheme.workout
        Column(Modifier.padding(Spacing.space16), verticalArrangement = Arrangement.spacedBy(Spacing.space16)) {
            MinutePips(done = 2, of = 10, color = colors.work)
            MinutePips(done = 10, of = 10, color = colors.done)
            MinutePips(done = PREVIEW_LONG_DONE, of = PREVIEW_LONG, color = colors.rest)
        }
    }
}
