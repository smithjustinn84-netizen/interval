package dev.justinsmith.lift.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import dev.justinsmith.interval.platform.prefersReducedMotion
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.PhaseColors
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.pressSpring
import dev.justinsmith.interval.ui.settleSpring
import dev.justinsmith.lift.domain.standardBells
import dev.justinsmith.lift.ui.resources.Res
import dev.justinsmith.lift.ui.resources.kettlebell_iron
import org.jetbrains.compose.resources.painterResource

/**
 * The user's [owned] bells in ascending order, each scaled by its weight and standing on one floor: the cast iron
 * bell of the studio plates (`tools/render_gear_3d.py`), lit from behind so it reads in either theme, with a soft
 * shadow where it meets the floor. A bell bought or sold springs up from the floor or sinks back into it
 * (at once under reduced motion). While none stands there the floor says [empty] and keeps its height, so the first
 * bell moves nothing beneath it. The bells are decorative: the toggle grid beneath carries the controls and labels.
 */
@Composable
fun KettlebellRack(owned: Set<Double>, empty: String, modifier: Modifier = Modifier) {
    val rack = remember {
        mutableStateMapOf<Double, MutableTransitionState<Boolean>>().apply {
            owned.forEach { put(it, MutableTransitionState(true)) }
        }
    }
    LaunchedEffect(owned) {
        owned.forEach { kg -> rack.getOrPut(kg) { MutableTransitionState(false) }.targetState = true }
        rack.forEach { (kg, shown) -> if (kg !in owned) shown.targetState = false }
    }
    val bell = painterResource(Res.drawable.kettlebell_iron)
    val reduced = prefersReducedMotion()
    Box(modifier.fillMaxWidth().studioFloor().padding(Spacing.space12), contentAlignment = Alignment.BottomCenter) {
        RackRoom()
        if (rack.isEmpty()) {
            Text(
                empty,
                style = IntervalTheme.type.label,
                color = PhaseColors.onGround,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = Spacing.space16),
            )
        }
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics {},
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Bottom,
        ) {
            rack.keys.sorted().forEach { kg ->
                key(kg) {
                    rack[kg]?.let { shown ->
                        RackBell(kg, shown, bell, reduced, onLeave = { rack.remove(kg) })
                    }
                }
            }
        }
    }
}

/** The height of the tallest bell over its weight, held whether or not one stands there. */
@Composable
private fun RackRoom() {
    Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        Spacer(Modifier.height(LiftSizes.kettlebellRack))
        Text("", style = IntervalTheme.type.label)
    }
}

/** One bell's place on the rack, there while [shown] is: [onLeave] once it has left, so its place is given up. */
@Composable
private fun RowScope.RackBell(
    kg: Double,
    shown: MutableTransitionState<Boolean>,
    bell: Painter,
    reduced: Boolean,
    onLeave: () -> Unit,
) {
    val gone = shown.isIdle && !shown.currentState
    val leave by rememberUpdatedState(onLeave)
    LaunchedEffect(gone) { if (gone) leave() }
    val minKg = standardBells.first()
    val maxKg = standardBells.last()
    val ratio = ((kg - minKg) / (maxKg - minKg)).toFloat().coerceIn(0f, 1f)
    AnimatedVisibility(
        shown,
        Modifier.weight(1f, fill = false),
        enter = if (reduced) EnterTransition.None else bellEnter,
        exit = if (reduced) ExitTransition.None else bellExit,
    ) {
        KettlebellSlot(
            kg = kg,
            scale = MIN_BELL_SCALE + (1f - MIN_BELL_SCALE) * ratio,
            bell = bell,
            modifier = Modifier.widthIn(max = LiftSizes.kettlebellSlot).padding(horizontal = Spacing.space4),
        )
    }
}

/** A bell set down: up from the floor it stands on, its room in the row opening for it. */
private val FloorOrigin = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)
private val bellEnter: EnterTransition =
    scaleIn(pressSpring(), initialScale = BELL_ENTER_SCALE, transformOrigin = FloorOrigin) +
        expandHorizontally(settleSpring()) +
        fadeIn(tween(Motion.STATE_MILLIS))
private val bellExit: ExitTransition =
    scaleOut(settleSpring(), targetScale = BELL_ENTER_SCALE, transformOrigin = FloorOrigin) +
        shrinkHorizontally(settleSpring()) +
        fadeOut(tween(Motion.STATE_MILLIS))

/** One bell at [scale] of the rack's height over its weight; in a narrow place it keeps its share of the width. */
@Composable
private fun KettlebellSlot(kg: Double, scale: Float, bell: Painter, modifier: Modifier = Modifier) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        Box(Modifier.fillMaxWidth().height(LiftSizes.kettlebellRack), contentAlignment = Alignment.BottomCenter) {
            Image(
                bell,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth(scale)
                    .height(LiftSizes.kettlebellRack * scale)
                    .floorShadow(),
                alignment = Alignment.BottomCenter,
                contentScale = ContentScale.Fit,
            )
        }
        Text(bellNumber(kg), style = IntervalTheme.type.label, color = PhaseColors.onGround, maxLines = 1)
    }
}

/** The studio the bells stand in, dark in either theme as the plates are: a warm light behind them, off to one side. */
@Composable
private fun Modifier.studioFloor(): Modifier {
    val glow = PhaseColors.done
    return background(PhaseColors.ground).drawWithCache {
        val light = Brush.radialGradient(
            0f to glow.copy(alpha = FLOOR_GLOW_ALPHA),
            1f to Color.Transparent,
            center = Offset(size.width * FLOOR_GLOW_X, size.height * FLOOR_GLOW_Y),
            radius = size.width * FLOOR_GLOW_REACH,
        )
        onDrawBehind { drawRect(light) }
    }
}

/** Where the bell meets the floor: a flat pool of shadow under its base. */
private fun Modifier.floorShadow(): Modifier = drawWithCache {
    val center = Offset(size.width / 2f, size.height)
    val radius = minOf(size.width, size.height) * SHADOW_REACH
    val shadow = Brush.radialGradient(
        0f to Color.Black.copy(alpha = SHADOW_ALPHA),
        1f to Color.Transparent,
        center = center,
        radius = radius,
    )
    onDrawBehind {
        scale(scaleX = 1f, scaleY = SHADOW_FLATNESS, pivot = center) { drawCircle(shadow, radius, center) }
    }
}

private const val MIN_BELL_SCALE = 0.56f
private const val BELL_ENTER_SCALE = 0.6f
private const val FLOOR_GLOW_ALPHA = 0.34f
private const val FLOOR_GLOW_X = 0.68f
private const val FLOOR_GLOW_Y = 0.42f
private const val FLOOR_GLOW_REACH = 0.5f
private const val SHADOW_REACH = 0.6f
private const val SHADOW_FLATNESS = 0.16f
private const val SHADOW_ALPHA = 0.7f

private val previewBells = setOf(12.0, 16.0, 20.0, 24.0, 32.0)

@PreviewFormFactors
@Composable
private fun KettlebellRackPreview() {
    IntervalTheme {
        ListCard(Modifier.padding(Spacing.space16)) {
            KettlebellRack(previewBells, empty = "")
        }
    }
}
