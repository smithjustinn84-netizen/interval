package dev.justinsmith.interval.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.vectorResource

/**
 * One of a set of choices laid out in a wrapping row: selected, it takes the accent's border and tint,
 * both following the state rather than snapping. A pick ticks; a [Role.Checkbox] answers as a switch.
 */
@Composable
fun Choice(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.RadioButton,
    icon: DrawableResource? = null,
) {
    val palette = IntervalTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val spec = tween<Color>(Motion.STATE_MILLIS, easing = StandardEasing)
    val fill by animateColorAsState(if (selected) palette.accentTint else palette.recess, spec, label = "fill")
    val edge by animateColorAsState(if (selected) palette.accent else palette.recessEdge, spec, label = "edge")
    val haptic = when {
        role != Role.Checkbox -> HapticFeedbackType.SegmentTick
        selected -> HapticFeedbackType.ToggleOff
        else -> HapticFeedbackType.ToggleOn
    }
    Box(
        modifier
            .sizeIn(minWidth = Sizes.choiceWidth, minHeight = Sizes.pillHeight)
            .surfaceButton(interaction, Corners.radius12, fill, onClick = onClick, role = role, haptic = haptic)
            .border(Sizes.border, edge, Corners.radius12)
            .semantics {
                if (role == Role.Checkbox) {
                    toggleableState = ToggleableState(selected)
                } else {
                    this.selected = selected
                }
            }
            .padding(horizontal = Spacing.space12, vertical = Spacing.space4),
        contentAlignment = Alignment.Center,
    ) {
        if (icon == null) {
            Text(text, style = IntervalTheme.type.label, color = palette.text)
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
            ) {
                Icon(
                    vectorResource(icon),
                    contentDescription = null,
                    tint = if (selected) palette.accent else palette.textDim,
                    modifier = Modifier.size(Sizes.iconInline),
                )
                Text(text, style = IntervalTheme.type.label, color = palette.text)
            }
        }
    }
}

/**
 * [Choice]s for each of [options], wrapping onto as many lines as they need. [more], at their end, is what brings the
 * rest of them, where not all are shown.
 */
@Composable
fun <T> ChoiceRow(
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: (T) -> DrawableResource? = { null },
    more: (@Composable () -> Unit)? = null,
) {
    FlowRow(
        modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
        verticalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        options.forEach { option ->
            Choice(label(option), option == selected, onClick = { onSelect(option) }, icon = icon(option))
        }
        more?.invoke()
    }
}
