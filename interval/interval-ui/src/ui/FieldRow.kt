package dev.justinsmith.interval.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import dev.justinsmith.interval.timer.ConfigField
import dev.justinsmith.interval.timer.format
import dev.justinsmith.interval.ui.isLargeText
import org.jetbrains.compose.resources.stringResource

/**
 * One value of the workout, as the Timer's cards show it: its phase stripe, its name in the phase's colour over a
 * hint, and the value, large, with a chevron; tapping opens its edit sheet. [compact] is the shorter row of a settings
 * list, its value in a pill as the rows beside it have theirs. With [onStep] the value has − and + after it in the
 * chevron's place, and gives up its hint for the room.
 */
@Composable
fun FieldRow(
    field: ConfigField,
    value: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onStep: ((Int) -> Unit)? = null,
) {
    val palette = IntervalTheme.palette
    // With large text the value and its two buttons leave the name no room for a word: its sheet steps it there.
    val steps = onStep.takeUnless { isLargeText() }
    val editLabel = stringResource(field.editRes)
    val stripe = field.stripe()
    val gap = if (compact) Spacing.space12 else Spacing.space16
    // Off is no value of its phase: quiet, so the rows that say something lead.
    val off = field.isOff(value)
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) Sizes.listRow else IntervalSizes.intervalRow)
            .phaseStripe(stripe)
            .clickable(
                interaction,
                LocalIndication.current,
                role = Role.Button,
                onClickLabel = editLabel,
                onClick = onClick,
            )
            // After the ripple, so the content shrinks while the ripple keeps the card's full width.
            .pressScale(interaction)
            .padding(start = IntervalSizes.stripe + gap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        FieldWords(
            field,
            color = if (compact || off) palette.text else field.valueColor(),
            hint = steps == null,
            Modifier.weight(1f).padding(vertical = if (compact) Spacing.space8 else Spacing.space12),
        )
        FieldValue(field, value, off, compact)
        if (steps != null) {
            Row(
                Modifier.padding(end = Spacing.space12),
                horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
            ) {
                FieldStepButton(field, value, more = false, onStep = steps)
                FieldStepButton(field, value, more = true, onStep = steps)
            }
            return@Row
        }
        Icon(
            IntervalIcons.Chevron,
            contentDescription = null,
            tint = palette.textDim,
            modifier = Modifier.padding(end = Spacing.space12).size(Sizes.icon),
        )
    }
}

/** A field's [value], large, or in a pill of its phase's colour in a [compact] row; quiet while [off]. */
@Composable
private fun FieldValue(field: ConfigField, value: Int, off: Boolean, compact: Boolean) {
    val palette = IntervalTheme.palette
    if (compact) {
        ValuePill(
            field.format(value),
            color = if (off) palette.textDim else field.valueColor(),
            tint = if (off) palette.surfaceVariant else field.tint(),
            height = IntervalSizes.valuePillSmall,
            style = IntervalTheme.type.value,
        )
    } else {
        Text(
            field.displayText(value),
            style = IntervalTheme.type.stat,
            color = if (off) palette.textDim else palette.text,
        )
    }
}

/** A field's name in [color], over its [hint] where there is room for one. */
@Composable
private fun FieldWords(field: ConfigField, color: Color, hint: Boolean, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(stringResource(field.labelRes), style = IntervalTheme.type.label, color = color)
        if (hint) {
            Text(stringResource(field.hintRes), style = IntervalTheme.type.meta, color = IntervalTheme.palette.textDim)
        }
    }
}

/**
 * A setting that isn't one of the workout's values, shown as the compact [FieldRow] shows one: its [title] and
 * [hint], the [value] in a pill and a chevron. Tapping opens what changes it, which [onClickLabel] names. [dim]
 * for a value that says the setting is off.
 */
@Composable
fun ValueRow(
    title: String,
    hint: String?,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    dim: Boolean = false,
) {
    val palette = IntervalTheme.palette
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.listRow)
            .clickable(
                interaction,
                LocalIndication.current,
                role = Role.Button,
                onClickLabel = onClickLabel,
                onClick = onClick,
            )
            // After the ripple, so the content shrinks while the ripple keeps the card's full width.
            .pressScale(interaction)
            .padding(start = Spacing.space16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
    ) {
        // With large text the value goes under the words rather than leave them a word a line.
        BesideOrUnder(
            main = {
                Column {
                    Text(title, style = IntervalTheme.type.label, color = palette.text)
                    if (hint != null) Text(hint, style = IntervalTheme.type.meta, color = palette.textDim)
                }
            },
            trailing = {
                ValuePill(
                    value,
                    color = if (dim) palette.textDim else palette.text,
                    tint = palette.surfaceVariant,
                    height = IntervalSizes.valuePillSmall,
                    style = IntervalTheme.type.value,
                )
            },
            gap = Spacing.space12,
            modifier = Modifier.weight(1f).padding(vertical = Spacing.space8),
            under = isLargeText(),
        )
        Icon(
            IntervalIcons.Chevron,
            contentDescription = null,
            tint = palette.textDim,
            modifier = Modifier.padding(end = Spacing.space12).size(Sizes.icon),
        )
    }
}

/**
 * A field card's phase colour down its start edge. Drawn rather than laid out, so it stays on the card's
 * edge while the content shrinks under a press; the content is padded clear of it by [IntervalSizes.stripe].
 */
fun Modifier.phaseStripe(color: Color): Modifier = drawBehind {
    val stripeWidth = IntervalSizes.stripe.toPx()
    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - stripeWidth else 0f
    drawRect(color, topLeft = Offset(x, 0f), size = Size(stripeWidth, size.height))
}

/**
 * A curved accent border hugging a rounded card's start edge and tapering cleanly into its top and bottom
 * corners. Built once per layout size via [drawWithCache] so redraws allocate nothing.
 */
fun Modifier.curvedAccentEdge(
    color: Color,
    radius: Dp = Radius.radius18,
    width: Dp = IntervalSizes.accentEdge,
): Modifier = drawWithCache {
    val r = radius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
    val t = width.toPx().coerceAtMost(size.width)
    val corner = CornerRadius(r, r)
    val outer = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner)) }
    val inner = Path().apply {
        val left = if (layoutDirection == LayoutDirection.Rtl) 0f else t
        val right = if (layoutDirection == LayoutDirection.Rtl) size.width - t else size.width
        addRoundRect(RoundRect(left, 0f, right, size.height, corner))
    }
    val edge = Path().apply { op(outer, inner, PathOperation.Difference) }
    onDrawWithContent {
        drawContent()
        drawPath(edge, color)
    }
}

/** A phase's mark beside a heading or a row: a rounded stripe of [color], [height] tall. */
@Composable
fun StripeMark(color: Color, height: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(IntervalSizes.stripe, height).clip(Corners.full).background(color))
}
