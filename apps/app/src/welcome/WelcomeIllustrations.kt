package dev.justinsmith.interval.welcome

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.justinsmith.interval.platform.prefersReducedMotion
import dev.justinsmith.interval.ui.EnterEasing
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.Spacing

// The welcome's three illustrations, a tab's page each, drawn and moved in code: a week as a ring and a strip,
// the hand coming round to today; work and rest, an EMOM and a time cap under a playhead; the heart rate drawn
// live beside the phone it stays on. Each is a picture of what its page's words say, so unspoken. All three are
// drawn in a 320 by 180 viewport on a panel of the workout's pine in either theme, as the intro is; on the dark
// page only the panel's line shows. Each moves only while its page is the one shown ([active]) and stands at its
// keyframe, the picture it was as a drawable, under reduced motion. Paths, strokes and sizes are built once a
// size; a frame builds nothing but the heart's trace, into a path it keeps.

/**
 * The week as a ring and as a strip, a day a segment: they settle in one after another, then the hand comes round
 * to today.
 */
@Composable
internal fun WeekRingIllustration(active: Boolean, modifier: Modifier = Modifier) {
    val settled = rememberSettled(active)
    Spacer(modifier.illustration { weekRing(settled) })
}

/**
 * Work and rest, an EMOM's minutes and a time cap, crossed over and over by a playhead that lights what it
 * passes.
 */
@Composable
internal fun IntervalsIllustration(active: Boolean, modifier: Modifier = Modifier) {
    val phase = rememberLoop(active, PLAYHEAD_MILLIS)
    Spacer(modifier.illustration { intervals(phase) })
}

/**
 * The heart rate running across its chart, over the work intervals and beside its zones, and the phone it stays
 * on.
 */
@Composable
internal fun TelemetryIllustration(active: Boolean, modifier: Modifier = Modifier) {
    val phase = rememberLoop(active, TRACE_MILLIS)
    Spacer(modifier.illustration { telemetry(phase) })
}

/** An illustration's box across the page, unspoken, drawn by [draw] from a cache. */
private fun Modifier.illustration(draw: CacheDrawScope.() -> DrawResult): Modifier =
    fillMaxWidth().aspectRatio(VIEW_WIDTH / VIEW_HEIGHT).clearAndSetSemantics {}.drawWithCache(draw)

/**
 * 0 to 1 once, as the page arrives, read as it is drawn: at 1 from the start under reduced motion, and held at 0
 * while the page isn't the one shown.
 */
@Composable
private fun rememberSettled(active: Boolean): () -> Float {
    val reduced = prefersReducedMotion()
    val settled = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(active, reduced) {
        when {
            reduced -> settled.snapTo(1f)
            active -> settled.animateTo(1f, tween(SETTLE_MILLIS, easing = LinearEasing))
        }
    }
    return remember(settled) { { settled.value } }
}

/**
 * A phase going 0 to 1 over and over, [millis] a turn, read as it is drawn; 0, the keyframe, while the page isn't
 * the one shown and under reduced motion, where no clock runs at all.
 */
@Composable
private fun rememberLoop(active: Boolean, millis: Int): () -> Float {
    if (!active || prefersReducedMotion()) return AtRest
    val phase by rememberInfiniteTransition()
        .animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing)))
    return { phase }
}

private val AtRest: () -> Float = { 0f }

/** Draws in the viewport's own units, whatever the box's size. */
internal inline fun DrawScope.inViewport(block: DrawScope.() -> Unit) {
    val by = size.width / VIEW_WIDTH
    scale(by, by, pivot = Offset.Zero, block = block)
}

internal fun DrawScope.drawPanel(panel: Path, line: Stroke) {
    drawPath(panel, Pine)
    drawPath(panel, PineLine, style = line)
}

internal fun parse(data: String): Path = PathParser().parsePathString(data).toPath()

/** How far through its own stretch, [from] to [to], a 0 to 1 [progress] is, eased as an arrival is. */
internal fun stretch(progress: Float, from: Float, to: Float): Float =
    EnterEasing.transform(((progress - from) / (to - from)).coerceIn(0f, 1f))

@PreviewFormFactors
@Composable
private fun WelcomeIllustrationsPreview() {
    IntervalTheme {
        Column(Modifier.padding(Spacing.space16), verticalArrangement = Arrangement.spacedBy(Spacing.space12)) {
            WeekRingIllustration(active = true)
            IntervalsIllustration(active = false)
            TelemetryIllustration(active = false)
        }
    }
}
