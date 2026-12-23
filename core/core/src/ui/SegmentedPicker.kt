package dev.justinsmith.interval.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp

/**
 * One of a few [options] as a segmented control: the chosen option is an elevated pill
 * ([IntervalPalette.segmentSelected]) on the recessed track ([IntervalPalette.segmentTrack]), with unselected labels
 * dimmed so the active choice reads at a glance in both light and dark themes. The pill slides to a newly chosen
 * option, its check growing in once it has settled under it. With [selected] null, or not among them, none is chosen
 * and no pill shows. Many options on a narrow row ([check] off, two [maxLines]) leave the check out and tighten
 * spacing rather than losing words; a label on one line beside another on two sits in the middle of its pill.
 *
 * Every label is said whole, whatever the text size: where one wouldn't fit beside the check there is no check, and
 * where one wouldn't fit its segment the options take more rows, down to one a row, still one choice across them.
 */
@Composable
fun <T> SegmentedPicker(
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    check: Boolean = true,
    maxLines: Int = 1,
) {
    val labels = options.map { label(it) }
    // The group on the caller's modifier, so what it calls the choice names the group.
    BoxWithConstraints(modifier.fillMaxWidth().selectableGroup()) {
        val checked = check && segmentsFit(labels, options.size, maxWidth, maxLines, check = true)
        val perRow = if (checked) {
            options.size
        } else {
            rowSizes(options.size).firstOrNull { segmentsFit(labels, it, maxWidth, maxLines) } ?: 1
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.space4)) {
            options.zip(labels).chunked(perRow).forEach { row ->
                // A row without the one picked shows none picked. One to a row, a label too long still wraps.
                SegmentRow(row, selected, onSelect, checked, if (perRow == 1) Int.MAX_VALUE else maxLines)
            }
        }
    }
}

/** How many of [count] segments go to a row, the most first: all, then even halves (never two over one), then one. */
private fun rowSizes(count: Int): List<Int> =
    if (count <= SINGLE_STACK) listOf(count, 1) else listOf(count, (count + 1) / 2, 2, 1)

/** A row of the picker: [options] with their labels, [selected] its pill when it is among them. */
@Composable
private fun <T> SegmentRow(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    check: Boolean,
    maxLines: Int,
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
            .clip(Corners.full)
            .background(palette.segmentTrack)
            .border(Sizes.hairline, palette.line, Corners.full)
            .padding(Spacing.space4)
            .drawBehind {
                if (index < 0) return@drawBehind
                val gap = Spacing.space4.toPx()
                val width = (size.width - gap * (options.size - 1)) / options.size
                val visualSlide = if (layoutDirection == LayoutDirection.Rtl) options.lastIndex - slide else slide
                drawPill(Offset((width + gap) * visualSlide, 0f), Size(width, size.height), palette)
            },
        horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (option, text) ->
            val isSelected = option == selected
            val textColor = animateColorAsState(
                if (isSelected) palette.text else palette.textDim,
                tween(Motion.STATE_MILLIS),
                label = "segmentText",
            )
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = Sizes.segment)
                    .clip(Corners.full)
                    .selectable(selected = isSelected, role = Role.RadioButton) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(option)
                    }
                    .padding(horizontal = horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(Spacing.space8, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(
                    check && isSelected,
                    enter = fadeIn(tween(Motion.STATE_MILLIS, Motion.STATE_MILLIS)) +
                        expandHorizontally(tween(Motion.STATE_MILLIS, Motion.STATE_MILLIS)),
                    exit = fadeOut(tween(Motion.STATE_MILLIS)) + shrinkHorizontally(tween(Motion.STATE_MILLIS)),
                ) {
                    Icon(
                        IntervalIcons.Check,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(Sizes.icon),
                    )
                }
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
 * with no word broken; with [check], beside the chosen one's check.
 */
@Composable
private fun segmentsFit(
    labels: List<String>,
    perRow: Int,
    width: Dp,
    maxLines: Int,
    check: Boolean = false,
): Boolean {
    val style = LocalTextStyle.current.merge(segmentStyle(perRow, maxLines))
    val measurer = rememberTextMeasurer()
    val taken = Spacing.space4 * (perRow + 1) + segmentPadding(perRow) * 2 * perRow
    val room = (width - taken) / perRow - if (check) Sizes.icon + Spacing.space8 else 0.dp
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

/** The side padding of a segment, tighter with many to a row. */
private fun segmentPadding(perRow: Int): Dp = if (perRow >= COMPACT_SEGMENTS) Spacing.space4 else Spacing.space8

@Composable
private fun segmentStyle(perRow: Int, maxLines: Int): TextStyle =
    if (perRow >= COMPACT_SEGMENTS && maxLines > 1) IntervalTheme.type.caption else IntervalTheme.type.label

/** The chosen option's pill at [topLeft], filled and edged. */
private fun DrawScope.drawPill(topLeft: Offset, pillSize: Size, palette: IntervalPalette) {
    val radius = CornerRadius(pillSize.height / 2f)
    drawRoundRect(palette.segmentSelected, topLeft = topLeft, size = pillSize, cornerRadius = radius)
    drawRoundRect(
        palette.line,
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
