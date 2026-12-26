package dev.justinsmith.interval.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.composeunstyled.Thumb
import com.composeunstyled.Track
import com.composeunstyled.UnstyledSwitch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.vectorResource

/** The last row of a card that can take one more: a plus where its rows have their handle or mark, and [text]. */
@Composable
fun AddRow(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.listRow)
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick)
            .pressScale(interaction)
            .padding(horizontal = Spacing.space16, vertical = Spacing.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
    ) {
        Icon(IntervalIcons.Add, contentDescription = null, tint = palette.accent, modifier = Modifier.size(Sizes.icon))
        Text(text, style = IntervalTheme.type.label, color = palette.text)
    }
}

/** The label over a group of list rows: "Built-in", "Today", "Cues", with an optional leading [icon]. */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier, icon: DrawableResource? = null) {
    val labelModifier = modifier.padding(start = Spacing.space4, top = Spacing.space12, bottom = Spacing.space8)
    if (icon == null) {
        Text(
            text,
            style = IntervalTheme.type.label,
            color = IntervalTheme.palette.textDim,
            modifier = labelModifier.semantics { heading() },
        )
    } else {
        Row(
            labelModifier.semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
        ) {
            Icon(
                vectorResource(icon),
                contentDescription = null,
                tint = IntervalTheme.palette.textDim,
                modifier = Modifier.size(Sizes.iconInline),
            )
            Text(
                text,
                style = IntervalTheme.type.label,
                color = IntervalTheme.palette.textDim,
            )
        }
    }
}

/**
 * A card holding a group of rows, separated by [RowDivider]s. On a sheet, which is the card's own surface,
 * it takes the [fill] of the sheet's fields instead, so it still stands out.
 */
@Composable
fun ListCard(
    modifier: Modifier = Modifier,
    fill: Color = IntervalTheme.palette.glass,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().glassCard(fill = fill),
        content = content,
    )
}

/**
 * One row of a [ListCard] that a lazy list lays out a row at a time: the card's fill, and its corners on the
 * [first] row's top and the [last] row's bottom, so the rows together look as one card does.
 */
fun Modifier.cardRow(first: Boolean, last: Boolean, fill: Color): Modifier {
    val top = if (first) Radius.radius18 else 0.dp
    val bottom = if (last) Radius.radius18 else 0.dp
    return fillMaxWidth().clip(RoundedCornerShape(top, top, bottom, bottom)).background(fill)
}

/** The hairline between rows in a [ListCard], inset from the leading edge. */
@Composable
fun RowDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier.padding(start = Spacing.space16), color = IntervalTheme.palette.line)
}

/**
 * A row that leads on, to another screen, a sheet or the system's own (its share sheet, a file picker): a
 * [title] with an optional [subtitle], and a chevron saying so. The row itself is the button, which
 * [onClickLabel] names where the title alone doesn't say what a tap does; the chevron is drawn, not read. A [figure]
 * the row is read for (a test's score) stands large at its end, or under its words with large text.
 */
@Composable
fun LinkRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    figure: String? = null,
) {
    val palette = IntervalTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val under = isLargeText()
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
            .padding(start = Spacing.space16, end = Spacing.space12, top = Spacing.space8, bottom = Spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = IntervalTheme.type.label, color = palette.text)
            if (subtitle != null) Text(subtitle, style = IntervalTheme.type.meta, color = palette.textDim)
            if (figure != null && under) Text(figure, style = IntervalTheme.type.value, color = palette.text)
        }
        if (figure != null && !under) Text(figure, style = IntervalTheme.type.value, color = palette.text)
        Icon(
            IntervalIcons.Chevron,
            contentDescription = null,
            tint = palette.textDim,
            modifier = Modifier.size(Sizes.icon),
        )
    }
}

/**
 * A row that switches a setting: a [title], an optional [subtitle], an optional [note] under it in the accent (why
 * it is offered), and a switch drawing [checked]. When not [enabled] (a setting that cannot apply right now) the
 * whole row dims and takes no touch.
 */
@Composable
fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    note: String? = null,
) {
    val palette = IntervalTheme.palette
    val haptics = LocalHapticFeedback.current
    // The track's colour follows the thumb across, rather than jumping ahead of it.
    val track by animateColorAsState(
        if (checked) palette.accent else palette.surfaceVariant,
        tween(Motion.STATE_MILLIS, easing = StandardEasing),
        label = "track",
    )
    val thumb by animateColorAsState(
        if (checked) palette.onAccent else palette.textDim,
        tween(Motion.STATE_MILLIS, easing = StandardEasing),
        label = "thumb",
    )
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.listRow)
            .toggleable(
                value = checked,
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Switch,
            ) { on ->
                haptics.performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onToggle()
            }
            // After the ripple, so the content shrinks while the ripple keeps the card's full width.
            .pressScale(interaction)
            .alpha(if (enabled) 1f else Opacity.DISABLED)
            .padding(horizontal = Spacing.space16, vertical = Spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = IntervalTheme.type.label, color = palette.text)
            if (subtitle != null) Text(subtitle, style = IntervalTheme.type.meta, color = palette.textDim)
            if (note != null) Text(note, style = IntervalTheme.type.meta, color = palette.accent)
        }
        // The row owns the toggle and its semantics; the switch only draws the state. On, the track is the accent's,
        // solid; off, a pale one with an edge and a dim thumb, so the two differ by weight as well as by side.
        UnstyledSwitch(checked = checked, onCheckedChange = null) {
            Track(
                Modifier
                    .size(Sizes.switchWidth, Sizes.switchHeight)
                    .clip(Corners.full)
                    .drawBehind { drawRect(track) }
                    .border(Sizes.border, if (checked) Color.Transparent else palette.textDim, Corners.full)
                    .padding((Sizes.switchHeight - Sizes.switchThumb) / 2),
            ) {
                Thumb(
                    Modifier
                        .size(Sizes.switchThumb)
                        .clip(Corners.full)
                        .drawBehind { drawRect(thumb) },
                )
            }
        }
    }
}

/**
 * What a list shows before it has anything: an [icon] in a ring of the accent's tint, a [title] and
 * a line of [text] saying what will appear, centred in whatever card holds it. It rises in as the
 * list would have.
 */
@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    AnimatedVisibility(rememberEntrance(), modifier, enter = risingEnter()) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.space24, vertical = Spacing.space32),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.space4),
        ) {
            Box(
                Modifier
                    .padding(bottom = Spacing.space12)
                    .size(Sizes.emptyIconRing)
                    .clip(CircleShape)
                    .background(palette.accentTint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(Sizes.emptyIcon))
            }
            Text(title, style = IntervalTheme.type.section, color = palette.text, textAlign = TextAlign.Center)
            Text(text, style = IntervalTheme.type.body, color = palette.textDim, textAlign = TextAlign.Center)
        }
    }
}
