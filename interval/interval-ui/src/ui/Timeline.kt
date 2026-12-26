package dev.justinsmith.interval.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import dev.justinsmith.interval.timer.Block
import dev.justinsmith.interval.timer.Course
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.Phase

/**
 * Round-by-round marks (the workout's dots) stop being readable past a dozen rounds; beyond that the text carries
 * the count.
 */
const val MAX_ROUND_MARKS = 12

/** Individual round peaks drawn on a waveform before falling back to block-level summary bars. */
private const val MAX_WAVEFORM_ROUNDS = 40

/**
 * The workout's intensity profile as a stepped waveform: work intervals rise to full height in conditioning's red
 * ([work]), warm-up and cool-down sit at mid-height in a medium wash, rests sit low in
 * [IntervalPalette.timelineRest], and get-ready leads in subtly in [IntervalPalette.surfaceVariant]. Each bar's width
 * is proportional to its duration, each is lit from the top, and all stand on a hairline. Decorative: the text beside
 * it says the same thing.
 */
@Composable
fun Timeline(
    config: IntervalConfig,
    modifier: Modifier = Modifier,
    height: Dp = IntervalSizes.timeline,
    gap: Dp = IntervalSizes.timelineGap,
    showPrep: Boolean = true,
    work: Color = IntervalTheme.palette.workMark,
) {
    val palette = IntervalTheme.palette
    val segments = remember(config, showPrep) { timelineSegments(config, showPrep) }
    val inks = WaveInks(
        work = work,
        bookend = work.copy(alpha = BOOKEND_ALPHA),
        rest = palette.timelineRest,
        prep = palette.surfaceVariant,
        baseline = palette.line,
    )
    Spacer(
        modifier
            .fillMaxWidth()
            .height(height)
            .clearAndSetSemantics {}
            .drawWithCache { waveform(segments, gap.toPx(), inks) },
    )
}

private data class WaveInks(val work: Color, val bookend: Color, val rest: Color, val prep: Color, val baseline: Color)

/** A bar of the waveform, placed: built once a size in [waveform]. */
private class WaveBar(val at: Offset, val size: Size, val radius: CornerRadius, val brush: Brush)

/**
 * The bars placed and their brushes built, once a size, set of segments and palette: each phase's bar lit from
 * the top, a brighter lip falling to its own colour, and all of them standing on a hairline.
 */
private fun CacheDrawScope.waveform(segments: List<Pair<Phase, Int>>, gapPx: Float, inks: WaveInks): DrawResult {
    val totalSeconds = segments.sumOf { it.second }
    if (segments.isEmpty() || totalSeconds <= 0) return onDrawBehind {}
    val count = segments.size
    // Shrink gap smoothly when many rounds are packed into a narrow card so bars never vanish.
    val maxGap = if (count > 1) (size.width * MAX_GAP_SHARE / (count - 1)).coerceAtMost(gapPx) else 0f
    val availableWidth = (size.width - maxGap * (count - 1)).coerceAtLeast(1f)
    val brushes = mapOf(
        Phase.Prep to bevel(inks.prep, PREP_HEIGHT),
        Phase.Work to bevel(inks.work, WORK_HEIGHT),
        Phase.WarmUp to bevel(inks.bookend, BOOKEND_HEIGHT),
        Phase.Rest to bevel(inks.rest, REST_HEIGHT),
    )
    var x = 0f
    val bars = segments.map { (phase, seconds) ->
        val w = (availableWidth * (seconds.toFloat() / totalSeconds)).coerceAtLeast(MIN_BAR_PX)
        val h = size.height * phaseHeight(phase)
        val brush = when (phase) {
            Phase.Prep -> brushes.getValue(Phase.Prep)
            Phase.Work -> brushes.getValue(Phase.Work)
            Phase.WarmUp, Phase.CoolDown -> brushes.getValue(Phase.WarmUp)
            Phase.Rest, Phase.SetRest, Phase.Done -> brushes.getValue(Phase.Rest)
        }
        val bar = WaveBar(
            Offset(x, size.height - h),
            Size(w, h),
            CornerRadius(minOf(w / 2f, h / 2f, MAX_CORNER_PX)),
            brush,
        )
        x += w + maxGap
        bar
    }
    val hairline = Sizes.hairline.toPx()
    val baseAt = size.height - hairline / 2f
    return onDrawBehind {
        bars.forEach { drawRoundRect(it.brush, it.at, it.size, it.radius) }
        drawLine(inks.baseline, Offset(0f, baseAt), Offset(size.width, baseAt), hairline)
    }
}

/** [color] lit from the top over a bar [share] of the waveform's height: a brighter lip, its own colour, a shade. */
private fun CacheDrawScope.bevel(color: Color, share: Float): Brush = Brush.verticalGradient(
    0f to lerp(color, Color.White.copy(alpha = color.alpha), BEVEL_HIGHLIGHT),
    BEVEL_STOP to color,
    1f to lerp(color, Color.Black.copy(alpha = color.alpha), BEVEL_SHADE),
    startY = size.height * (1f - share),
    endY = size.height,
)

private fun phaseHeight(phase: Phase): Float = when (phase) {
    Phase.Work -> WORK_HEIGHT
    Phase.WarmUp, Phase.CoolDown -> BOOKEND_HEIGHT
    Phase.Rest, Phase.SetRest, Phase.Done -> REST_HEIGHT
    Phase.Prep -> PREP_HEIGHT
}

internal fun timelineSegments(config: IntervalConfig, showPrep: Boolean): List<Pair<Phase, Int>> {
    val course = Course.of(config).filter { showPrep || it.phase != Phase.Prep }
    if (config.blocks.sumOf { it.rounds } <= MAX_WAVEFORM_ROUNDS) {
        return course.map { it.phase to it.seconds }
    }
    // Past MAX_WAVEFORM_ROUNDS, fold each block into its work and rest shares so the silhouette stays legible.
    fun total(phase: Phase, block: Int) = course.filter { it.phase == phase && it.block == block }.sumOf { it.seconds }
    return buildList {
        course.takeWhile { it.phase != Phase.Work }.forEach { add(it.phase to it.seconds) }
        config.blocks.indices.forEach { block ->
            add(Phase.Work to total(Phase.Work, block))
            if (total(Phase.Rest, block) > 0) add(Phase.Rest to total(Phase.Rest, block))
            course.filter { it.block == block && config.isBlockRest(it) }.forEach { add(Phase.Rest to it.seconds) }
        }
        val coolDown = course.filter { it.phase == Phase.CoolDown }.sumOf { it.seconds }
        if (coolDown > 0) add(Phase.CoolDown to coolDown)
    }
}

/**
 * The ground of a card that can be the current choice, such as a preset: the surface with a line
 * border, or the accent's tint and the accent itself once [selected], crossfading between the two.
 * Also tells screen readers.
 */
@Composable
fun Modifier.selectableCard(
    selected: Boolean,
    shape: Shape = Corners.radius18,
    announceSelection: Boolean = true,
): Modifier {
    val palette = IntervalTheme.palette
    val spec = tween<Color>(Motion.STATE_MILLIS, easing = StandardEasing)
    val fill by animateColorAsState(if (selected) palette.accentTint else palette.surface, spec, label = "fill")
    val line by animateColorAsState(if (selected) palette.accent else palette.line, spec, label = "line")
    return clip(shape)
        .drawBehind { drawRect(fill) }
        .border(Sizes.border, line, shape)
        .then(if (announceSelection) Modifier.semantics { this.selected = selected } else Modifier)
}

/** A value in a pill of its own colour, on a pale wash of it: "0:20" in work red, "×8" in accent. */
@Composable
fun ValuePill(
    text: String,
    color: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    height: Dp = IntervalSizes.valuePill,
    style: TextStyle = IntervalTheme.type.stat,
) {
    Box(
        modifier
            .heightIn(min = height)
            .clip(Corners.radius12)
            .background(tint)
            .padding(horizontal = Spacing.space16, vertical = Spacing.space4),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = style, color = color)
    }
}

/**
 * A [Timeline] at a list card's size: compact, and without the get-ready segment, which is the user's own. A row
 * marked by its kind passes that mark as [work], so the shape and the stripe beside it are one colour.
 */
@Composable
fun MiniTimeline(config: IntervalConfig, modifier: Modifier = Modifier, work: Color = IntervalTheme.palette.workMark) {
    Timeline(
        config,
        modifier = modifier,
        height = Sizes.timelineMini,
        gap = Sizes.timelineMiniGap,
        showPrep = false,
        work = work,
    )
}

private const val WORK_HEIGHT = 1.0f
private const val BOOKEND_HEIGHT = 0.56f
private const val REST_HEIGHT = 0.28f
private const val PREP_HEIGHT = 0.18f
private const val BOOKEND_ALPHA = 0.45f
private const val MAX_GAP_SHARE = 0.30f
private const val MIN_BAR_PX = 1.5f
private const val MAX_CORNER_PX = 4f
private const val BEVEL_HIGHLIGHT = 0.26f
private const val BEVEL_STOP = 0.45f
private const val BEVEL_SHADE = 0.14f

@PreviewFormFactors
@Composable
private fun TimelineWaveformPreview() {
    val tabata = IntervalConfig(workSeconds = 20, restSeconds = 10, rounds = 8)
    val mvo2 = IntervalConfig(workSeconds = 15, restSeconds = 15, rounds = 20)
    val sequence = IntervalConfig(
        workSeconds = 30,
        restSeconds = 15,
        rounds = 4,
        then = listOf(Block(workSeconds = 45, restSeconds = 15, rounds = 3)),
        blockRestSeconds = 60,
        warmUpSeconds = 120,
        coolDownSeconds = 120,
    )
    IntervalTheme {
        Column(Modifier.padding(Spacing.space16), verticalArrangement = Arrangement.spacedBy(Spacing.space16)) {
            Timeline(tabata)
            MiniTimeline(tabata)
            Timeline(mvo2, showPrep = false)
            Timeline(sequence)
        }
    }
}
