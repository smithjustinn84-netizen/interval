package dev.justinsmith.interval.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp

/**
 * One of a few [options] as a segmented control: the chosen option is an elevated pill
 * ([IntervalPalette.segmentSelected]) on the recessed track ([IntervalPalette.segmentTrack]), with unselected labels
 * dimmed so the active choice reads at a glance in both light and dark themes. The pill slides to a newly chosen
 * option. With [selected] null, or not among them, none is chosen and no pill shows. Many options on a narrow row
 * (two [maxLines]) tighten their spacing rather than lose words: where equal segments would break a label in two but
 * the row has the room, each takes the width of its words instead, and only then does one wrap.
 *
 * Every label is said whole, whatever the text size: where one wouldn't fit its segment the options take more rows,
 * down to one a row, on one track, so they still read as one choice.
 */
@Composable
fun <T> SegmentedPicker(
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
) {
    val labels = options.map { label(it) }
    // The group on the caller's modifier, so what it calls the choice names the group.
    BoxWithConstraints(modifier.fillMaxWidth().selectableGroup()) {
        val perRow = rowSizes(options.size).firstOrNull { segmentsFit(labels, it, maxWidth, maxLines) } ?: 1
        val shares = if (perRow == options.size && maxLines > 1) segmentShares(labels, maxWidth, maxLines) else null
        // One track under every row: a pill for one of them, squarer at its corners round more.
        val track = if (perRow == options.size) Corners.full else Corners.segments
        Column(
            Modifier
                .clip(track)
                .background(IntervalTheme.palette.segmentTrack)
                .border(Sizes.hairline, IntervalTheme.palette.line, track)
                .padding(Spacing.space4),
            verticalArrangement = Arrangement.spacedBy(Spacing.space4),
        ) {
            options.zip(labels).chunked(perRow).forEach { row ->
                // A row without the one picked shows none picked. One to a row, a label too long still wraps.
                SegmentRow(row, selected, onSelect, if (perRow == 1) Int.MAX_VALUE else maxLines, shares)
            }
        }
    }
}

/** How many of [count] segments go to a row, the most first: all, then even halves (never two over one), then one. */
private fun rowSizes(count: Int): List<Int> =
    if (count <= SINGLE_STACK) listOf(count, 1) else listOf(count, (count + 1) / 2, 2, 1)

/**
 * How a row's width is shared so that each of [labels] keeps to one line, a segment as wide as its words and the same
 * room beside them; null where equal segments do that already, or where the row hasn't the room.
 */
@Composable
private fun segmentShares(labels: List<String>, width: Dp, maxLines: Int): List<Float>? {
    if (segmentsFit(labels, labels.size, width, maxLines = 1, styleLines = maxLines)) return null
    val style = LocalTextStyle.current.merge(segmentStyle(labels.size, maxLines))
    val measurer = rememberTextMeasurer()
    val taken = Spacing.space4 * (labels.size + 1) + segmentPadding(labels.size) * 2 * labels.size
    val room = with(LocalDensity.current) { (width - taken).toPx() }
    return remember(labels, style, measurer, room) {
        val words = labels.map { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width + 1f }
        val spare = (room - words.sum()) / labels.size
        if (spare < 0f) null else words.map { it + spare }
    }
}

/**
 * A row of the picker: [options] with their labels, [selected] its pill when it is among them; each as wide as its of
 * [shares], or all alike.
 */
@Composable
private fun <T> SegmentRow(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    maxLines: Int,
    shares: List<Float>?,
) {
    val palette = IntervalTheme.palette
    val haptics = LocalHapticFeedback.current
    val horizontalPadding = segmentPadding(options.size)
    val textStyle = segmentStyle(options.size, maxLines)
    // The pill is drawn, not laid out, at the option's index along the row: it needs no size of its own.
    val index = options.indexOfFirst { it.first == selected }
    val slide by animateFloatAsState(index.coerceAtLeast(0).toFloat(), settleSpring(), label = "indicator")
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                if (index < 0) return@drawBehind
                val gap = Spacing.space4.toPx()
                val pill = pillSpan(slide, options.size, shares, size.width, gap)
                val left = if (layoutDirection == LayoutDirection.Rtl) size.width - pill.endInclusive else pill.start
                drawPill(Offset(left, 0f), Size(pill.endInclusive - pill.start, size.height), palette)
            },
        horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { at, (option, text) ->
            val isSelected = option == selected
            val textColor = animateColorAsState(
                if (isSelected) palette.text else palette.textDim,
                tween(Motion.STATE_MILLIS),
                label = "segmentText",
            )
            Row(
                Modifier
                    .weight(shares?.get(at) ?: 1f)
                    .heightIn(min = Sizes.segment)
                    .clip(Corners.full)
                    .selectable(selected = isSelected, role = Role.RadioButton) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(option)
                    }
                    .padding(horizontal = horizontalPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The colour as a producer, read as the text is drawn: a change of pick fades it without
                // composing the segment at every frame. Material's Text would read it in composition.
                BasicText(
                    text,
                    style = LocalTextStyle.current.merge(textStyle).merge(TextStyle(textAlign = TextAlign.Center)),
                    color = { textColor.value },
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Whether every one of [labels] is said whole in rows of [perRow] segments across [width], in at most [maxLines] and
 * with no word broken, in the type [styleLines] gives it.
 */
@Composable
private fun segmentsFit(
    labels: List<String>,
    perRow: Int,
    width: Dp,
    maxLines: Int,
    styleLines: Int = maxLines,
): Boolean {
    val style = LocalTextStyle.current.merge(segmentStyle(perRow, styleLines))
    val measurer = rememberTextMeasurer()
    val taken = Spacing.space4 * (perRow + 1) + segmentPadding(perRow) * 2 * perRow
    val room = (width - taken) / perRow
    val pixels = with(LocalDensity.current) { room.roundToPx() }
    val longestWord = labels.maxOf { longestWordWidth(it, style) }
    return remember(labels, style, measurer, pixels, maxLines, longestWord) {
        longestWord <= pixels && labels.none { label ->
            measurer.measure(
                label,
                style,
                maxLines = maxLines,
                constraints = Constraints(maxWidth = pixels),
            ).hasVisualOverflow
        }
    }
}

/**
 * Where the pill is along a row [width] wide of [count] segments with a [gap] between them, [slide] of the way along
 * their indices: from one segment's edges to the next's as it moves, past the last by as much as a spring overshoots.
 */
private fun pillSpan(
    slide: Float,
    count: Int,
    shares: List<Float>?,
    width: Float,
    gap: Float,
): ClosedFloatingPointRange<Float> {
    val room = width - gap * (count - 1)
    val whole = shares?.sum() ?: count.toFloat()
    fun widthOf(index: Int) = room * (shares?.get(index) ?: 1f) / whole
    fun startOf(index: Int) = (0 until index).fold(0f) { at, before -> at + widthOf(before) + gap }
    val from = slide.toInt().coerceIn(0, (count - 2).coerceAtLeast(0))
    val to = (from + 1).coerceAtMost(count - 1)
    val start = lerp(startOf(from), startOf(to), slide - from)
    return start..start + lerp(widthOf(from), widthOf(to), slide - from)
}

/** The side padding of a segment, tighter with many to a row. */
private fun segmentPadding(perRow: Int): Dp = if (perRow >= COMPACT_SEGMENTS) Spacing.space4 else Spacing.space8

@Composable
private fun segmentStyle(perRow: Int, maxLines: Int): TextStyle =
    if (perRow >= COMPACT_SEGMENTS && maxLines > 1) IntervalTheme.type.caption else IntervalTheme.type.label

/** The chosen option's pill at [topLeft], filled and edged. */
private fun DrawScope.drawPill(topLeft: Offset, pillSize: Size, palette: IntervalPalette) {
    val radius = CornerRadius(pillSize.height / 2f)
    drawRoundRect(palette.segmentSelected, topLeft = topLeft, size = pillSize, cornerRadius = radius)
    // In the dark the pill is a shade off its track, so its edge says which is picked, as a chosen chip's does.
    drawRoundRect(
        palette.segmentEdge,
        topLeft = topLeft,
        size = pillSize,
        cornerRadius = radius,
        style = Stroke(width = Sizes.hairline.toPx()),
    )
}

/** At five or more segments across a phone, tighten padding and use caption text so labels stay balanced. */
private const val COMPACT_SEGMENTS = 5

/** Up to this many options go from one row straight to one a row: two over one would read as a pair and a spare. */
private const val SINGLE_STACK = 3
