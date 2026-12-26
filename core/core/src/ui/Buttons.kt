package dev.justinsmith.interval.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * A stepper button that repeats while held: one step on tap, then a fast run after a short hold.
 * Every step ticks under the thumb, so a held run can be counted without looking.
 */
@Composable
fun RepeatButton(
    symbol: String,
    description: String,
    enabled: Boolean,
    onStep: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = IntervalTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val step by rememberUpdatedState {
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        onStep()
    }
    // Set once the hold starts repeating, so the click that ends the hold doesn't add one more step.
    // Cleared on every new press or cancelled press: a hold that ends without a click (dragged off,
    // or the field hit its limit) must not swallow the next tap.
    var repeated by remember { mutableStateOf(false) }
    LaunchedEffect(interaction) {
        interaction.interactions.collect {
            if (it is PressInteraction.Press || it is PressInteraction.Cancel) repeated = false
        }
    }
    LaunchedEffect(pressed, enabled) {
        if (pressed && enabled) {
            delay(Motion.STEPPER_HOLD_MILLIS)
            repeated = true
            while (true) {
                step()
                delay(Motion.STEPPER_REPEAT_MILLIS)
            }
        }
    }
    Box(
        modifier
            .size(Sizes.stepper)
            .surfaceButton(interaction, Corners.radius12, palette.surfaceVariant, enabled = enabled, onClick = {
                if (!repeated) step()
                repeated = false
            })
            .border(Sizes.hairline, palette.line, Corners.radius12)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            style = IntervalTheme.type.control,
            color = if (enabled) palette.text else palette.textDim.copy(alpha = Opacity.DISABLED_GLYPH),
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/** Round at its ends, but for large text, where a label two lines tall would make an oval of a pill. */
@Composable
private fun pillShape(): Shape = if (isLargeText()) Corners.radius18 else Corners.full

/** One of a dialog's equal-width actions: the confirming one in accent (or danger), the other on a quiet fill. */
@Composable
fun RowScope.DialogButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    ModalButton(
        text = text,
        onClick = onClick,
        primary = primary,
        style = IntervalTheme.type.control,
        padding = Spacing.space12,
        haptic = when {
            primary && destructive -> HapticFeedbackType.Reject
            primary -> HapticFeedbackType.Confirm
            else -> null
        },
        modifier = modifier.weight(1f),
        destructive = primary && destructive,
    )
}

/**
 * A full-width accent button for a sheet's confirming action. It confirms under the thumb. One of a [paired]
 * two, side by side with a [SecondaryButton] that is too, wears the smaller type both share and keeps less room
 * at its sides, so two words stay on a line in half a phone's width and the two stand the same height.
 */
@Composable
fun AccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    paired: Boolean = false,
) {
    ModalButton(
        text = text,
        onClick = onClick,
        primary = true,
        style = if (paired) IntervalTheme.type.control else IntervalTheme.type.value,
        padding = if (paired) Spacing.space12 else Spacing.space24,
        haptic = HapticFeedbackType.Confirm,
        modifier = modifier,
        enabled = enabled,
        shape = pillShape(),
    )
}

/**
 * A full-width button on a quiet fill for a sheet's second action, under the accent one; [paired], beside it
 * (see [AccentButton]).
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
    paired: Boolean = false,
) {
    ModalButton(
        text = text,
        onClick = onClick,
        primary = false,
        style = if (paired) IntervalTheme.type.control else IntervalTheme.type.label,
        padding = if (paired) Spacing.space12 else Spacing.space24,
        haptic = if (destructive) HapticFeedbackType.Reject else null,
        modifier = modifier,
        enabled = enabled,
        destructive = destructive,
        shape = pillShape(),
    )
}

/**
 * A borderless action in the text's ink, which tells it from the dim lines of description it often sits by, for
 * the quiet choices of a sheet: Cancel, Edit, Delete. With [expanded]
 * it opens and closes what sits under it (a library's Filters): a chevron points down while closed and flips up
 * while open, and a screen reader hears which. [inset] is the room at its sides, less for one on a line with text.
 */
@Composable
fun QuietTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean? = null,
    destructive: Boolean = false,
    inset: Dp = Spacing.space16,
) {
    val interaction = remember { MutableInteractionSource() }
    val palette = IntervalTheme.palette
    val ink = if (destructive) palette.danger else palette.text
    val haptic = if (destructive) HapticFeedbackType.Reject else null
    Row(
        modifier
            .heightIn(min = Sizes.pillHeight)
            .surfaceButton(interaction, Corners.radius12, Color.Transparent, onClick, haptic = haptic)
            .then(
                when (expanded) {
                    null -> Modifier

                    true -> Modifier.semantics {
                        collapse {
                            onClick()
                            true
                        }
                    }

                    false -> Modifier.semantics {
                        expand {
                            onClick()
                            true
                        }
                    }
                },
            )
            .padding(start = inset, end = if (expanded == null) inset else Spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (expanded == null) {
            Arrangement.spacedBy(Spacing.space4, Alignment.CenterHorizontally)
        } else {
            Arrangement.spacedBy(Spacing.space4)
        },
    ) {
        Text(text, style = IntervalTheme.type.label, color = ink)
        if (expanded != null) {
            val turn by animateFloatAsState(
                if (expanded) CHEVRON_FLIPPED else 0f,
                tween(Motion.STATE_MILLIS, easing = StandardEasing),
                label = "chevron",
            )
            Icon(
                IntervalIcons.ChevronDown,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(Sizes.icon).graphicsLayer { rotationZ = turn },
            )
        }
    }
}

/** How far [QuietTextButton]'s downward chevron turns to point up when expanded. */
private const val CHEVRON_FLIPPED = 180f

/** The button recipe dialogs and sheets share: accent (or danger) when [primary], a quiet fill otherwise. */
@Composable
private fun ModalButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean,
    style: TextStyle,
    padding: Dp,
    haptic: HapticFeedbackType?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
    shape: Shape = Corners.radius18,
) {
    val palette = IntervalTheme.palette
    val baseFill = when {
        primary && destructive -> palette.danger
        primary -> palette.accentFill
        else -> palette.surfaceVariant
    }
    val baseInk = when {
        primary && destructive -> palette.onDanger
        primary -> palette.onFill(palette.accentFill)
        destructive -> palette.danger
        else -> palette.text
    }
    val fill = if (enabled) baseFill else baseFill.copy(alpha = Opacity.DISABLED)
    val ink = if (enabled) baseInk else baseInk.copy(alpha = Opacity.DISABLED)
    val interaction = remember { MutableInteractionSource() }
    val outline = if (primary) Modifier else Modifier.border(Sizes.hairline, palette.line, shape)
    // The accent's button is raised: lit from above, with the accent's own glow under it while it can be pressed.
    val raised = primary && !destructive
    val glow = if (raised && enabled) Modifier.accentGlow(shape, palette.accentFill) else Modifier
    Box(
        modifier
            .heightIn(min = Sizes.save)
            .then(glow)
            .surfaceButton(interaction, shape, fill, onClick, enabled = enabled, haptic = haptic, gloss = raised)
            .then(outline)
            .padding(horizontal = padding, vertical = Spacing.space8),
        contentAlignment = Alignment.Center,
    ) {
        // Centred when it wraps, as under large text: a button's words never hang to one side.
        Text(text, style = style, color = ink, textAlign = TextAlign.Center)
    }
}

/**
 * A small action within a card or beside a line, in a pill of its own so it reads as something to tap and not as one
 * more label: Change, How to, Not today, Edit plan. A sheet's quiet ways out stay words ([QuietTextButton]).
 */
@Composable
fun ChipButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .heightIn(min = Sizes.pillHeight)
            .surfaceButton(interaction, pillShape(), palette.surfaceVariant, onClick)
            .border(Sizes.hairline, palette.line, pillShape())
            .padding(horizontal = Spacing.space16),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = IntervalTheme.type.label, color = palette.text, textAlign = TextAlign.Center)
    }
}

/**
 * The light a raised action throws on the page: its own [color], blurred evenly round [shape] and falling a little
 * below it. An elevation's shadow is cast from a light far above, which under a pill this wide drew the edge of a
 * second, paler one.
 */
fun Modifier.accentGlow(shape: Shape, color: Color): Modifier = dropShadow(
    shape,
    Shadow(
        radius = Sizes.raisedGlow,
        color = color.copy(alpha = Opacity.START_SHADOW),
        offset = DpOffset(0.dp, Sizes.raisedGlowFall),
    ),
)

/**
 * What every tappable surface shares: it shrinks while pressed ([pressScale]), is clipped to [shape] on
 * [fill], and takes the tap with the app's indication, as [role]. Size, border and contents are the
 * caller's; with [gloss] the fill is lit from above, as a screen's raised action is ([glossyFill]). A control
 * that commits something passes the [haptic] it answers the tap with: Confirm for
 * a save or a start, Reject for a destructive action, a tick for a pick or a step, the toggle pair for a
 * switch; one that only navigates or cancels passes none.
 */
@Composable
fun Modifier.surfaceButton(
    interaction: MutableInteractionSource,
    shape: Shape,
    fill: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
    role: Role = Role.Button,
    onClickLabel: String? = null,
    haptic: HapticFeedbackType? = null,
    gloss: Boolean = false,
): Modifier {
    val haptics = LocalHapticFeedback.current
    return (if (enabled) pressScale(interaction) else this)
        .clip(shape)
        .then(if (gloss) Modifier.glossyFill(fill, shape) else Modifier.background(fill))
        .clickable(
            interactionSource = interaction,
            indication = LocalIndication.current,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onClick = {
                haptic?.let(haptics::performHapticFeedback)
                onClick()
            },
        )
}
