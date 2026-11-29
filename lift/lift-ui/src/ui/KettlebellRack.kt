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
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.justinsmith.interval.platform.prefersReducedMotion
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.STUDIO_LIGHT_X
import dev.justinsmith.interval.ui.STUDIO_LIGHT_Y
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.pressSpring
import dev.justinsmith.interval.ui.settleSpring
import dev.justinsmith.lift.domain.standardBells

/**
 * Visual kettlebell rack showing the user's [owned] bells in ascending order, each scaled by its weight and resting
 * on a shared baseline: cast iron lit from the studio's key light, a rim of light along the handle and a soft
 * shadow where the bell meets the floor. A bell bought or sold springs up from the floor or sinks back into it
 * (at once under reduced motion). Decorative: the toggle grid beneath carries the interactive controls and labels.
 */
@Composable
fun KettlebellRack(owned: Set<Double>, modifier: Modifier = Modifier) {
    if (owned.isEmpty()) return
    val rack = remember {
        mutableStateMapOf<Double, MutableTransitionState<Boolean>>().apply {
            owned.forEach { put(it, MutableTransitionState(true)) }
        }
    }
    LaunchedEffect(owned) {
        owned.forEach { kg -> rack.getOrPut(kg) { MutableTransitionState(false) }.targetState = true }
        rack.forEach { (kg, shown) -> if (kg !in owned) shown.targetState = false }
    }
    val palette = IntervalTheme.palette
    val inks = BellInks(body = palette.text, band = palette.accent, ground = palette.background)
    val reduced = prefersReducedMotion()
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.Bottom,
    ) {
        rack.keys.sorted().forEach { kg ->
            key(kg) {
                rack[kg]?.let { shown ->
                    RackBell(kg, shown, inks, reduced, onLeave = { rack.remove(kg) })
                }
            }
        }
    }
}

/** One bell's place on the rack, there while [shown] is: [onLeave] once it has left, so its place is given up. */
@Composable
private fun RowScope.RackBell(
    kg: Double,
    shown: MutableTransitionState<Boolean>,
    inks: BellInks,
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
            inks = inks,
            modifier = Modifier.widthIn(max = MAX_BELL_SLOT).padding(horizontal = Spacing.space4),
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

private data class BellInks(val body: Color, val band: Color, val ground: Color)

@Composable
private fun KettlebellSlot(
    kg: Double,
    scale: Float,
    inks: BellInks,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.space4),
    ) {
        Spacer(
            Modifier.fillMaxWidth().height(LiftSizes.kettlebellRack).drawWithCache { kettlebell(scale, inks) },
        )
        Text(bellNumber(kg), style = IntervalTheme.type.caption, color = IntervalTheme.palette.textDim, maxLines = 1)
    }
}

/**
 * The bell drawn at [scale] of the slot's height: its paths and brushes built once a size and palette, then drawn
 * as they stand.
 */
private fun CacheDrawScope.kettlebell(scale: Float, inks: BellInks): DrawResult {
    val bellHeight = size.height * scale
    val maxWidth = size.width * BELL_WIDTH_SHARE
    val bodyRadius = minOf(bellHeight * BODY_RADIUS_SHARE, maxWidth / 2f)
    val centerX = size.width / 2f
    val bottomY = size.height - BASE_PAD_PX
    val bodyCenterY = bottomY - bodyRadius * FLAT_BASE_RATIO
    val bodyCenter = Offset(centerX, bodyCenterY)
    val light = Offset(STUDIO_LIGHT_X, STUDIO_LIGHT_Y)

    // Cast iron: the body's own colour, brighter where the key light falls and sinking toward the ground behind it.
    val lightBody = inks.body.luminance() > MID_LUMINANCE
    val lit = lerp(inks.body, Color.White, IRON_HIGHLIGHT)
    val shade = if (lightBody) {
        lerp(inks.body, inks.ground, CHALK_SHADE)
    } else {
        lerp(inks.body, Color.Black, IRON_SHADE)
    }
    val ironBrush = Brush.linearGradient(
        0f to lit,
        (if (lightBody) CHALK_MID_STOP else IRON_MID_STOP) to inks.body,
        1f to shade,
        start = bodyCenter + light * (bodyRadius * IRON_REACH),
        end = bodyCenter - light * (bodyRadius * IRON_REACH),
    )

    // Arched handle rising from the shoulders of the bell
    val handleWidth = bodyRadius * HANDLE_WIDTH_RATIO
    val handleStroke = (bodyRadius * HANDLE_STROKE_RATIO).coerceAtLeast(MIN_HANDLE_PX)
    val handlePath = handleArch(
        centerX,
        handleWidth,
        topY = bodyCenterY - bodyRadius * HANDLE_HEIGHT_RATIO,
        joinY = bodyCenterY - bodyRadius * HANDLE_JOIN_RATIO,
    )
    val handleStyle = Stroke(width = handleStroke, cap = StrokeCap.Round)
    // The light caught along the handle's lit edge: the same arch, thinner, moved toward the light.
    val handleRim = Path().apply { addPath(handlePath, light * (handleStroke * HANDLE_RIM_SHIFT)) }
    val handleRimStyle = Stroke(width = handleStroke * HANDLE_RIM_WIDTH, cap = StrokeCap.Round)
    val rimColor = Color.White.copy(alpha = if (lightBody) LIGHT_RIM_ALPHA else DARK_RIM_ALPHA)

    // Spherical body with flat resting base
    val bodyPath = bellBody(centerX, bodyCenterY, bottomY, bodyRadius)
    val sheenCenter = bodyCenter + light * (bodyRadius * SHEEN_OFFSET)
    val sheenRadius = bodyRadius * SHEEN_RADIUS
    val sheen = Brush.radialGradient(
        0f to Color.White.copy(alpha = if (lightBody) LIGHT_SHEEN_ALPHA else DARK_SHEEN_ALPHA),
        1f to Color.Transparent,
        center = sheenCenter,
        radius = sheenRadius,
    )

    // Accent band across the middle of the bell, turning away into shade at either side as the body does
    val bandHeight = (bodyRadius * BAND_HEIGHT_RATIO).coerceAtLeast(MIN_BAND_PX)
    val bandHalf = bodyRadius * BAND_HALF_WIDTH_RATIO
    val bandAt = Offset(centerX - bandHalf, bodyCenterY - bandHeight / 2f)
    val bandSize = Size(bandHalf * 2f, bandHeight)
    val bandBrush = Brush.horizontalGradient(
        0f to lerp(inks.band, Color.Black, BAND_SHADE),
        BAND_LIT_STOP to lerp(inks.band, Color.White, BAND_HIGHLIGHT),
        1f to inks.band,
        startX = bandAt.x,
        endX = bandAt.x + bandSize.width,
    )

    // Where the bell meets the floor: a flat pool of shadow under its base
    val shadowRadius = bodyRadius * BASE_HALF_RATIO * SHADOW_REACH
    val shadowCenter = Offset(centerX, bottomY)
    val shadow = Brush.radialGradient(
        0f to Color.Black.copy(alpha = if (lightBody) DARK_GROUND_SHADOW_ALPHA else LIGHT_GROUND_SHADOW_ALPHA),
        1f to Color.Transparent,
        center = shadowCenter,
        radius = shadowRadius,
    )

    return onDrawBehind {
        scale(scaleX = 1f, scaleY = SHADOW_FLATNESS, pivot = shadowCenter) {
            drawCircle(shadow, shadowRadius, shadowCenter)
        }
        drawPath(handlePath, ironBrush, style = handleStyle)
        drawPath(handleRim, rimColor, style = handleRimStyle)
        drawPath(bodyPath, ironBrush)
        drawCircle(sheen, sheenRadius, sheenCenter)
        drawRect(bandBrush, bandAt, bandSize)
    }
}

/** The handle's arch, from one shoulder of the bell over [topY] to the other. */
private fun handleArch(centerX: Float, halfWidth: Float, topY: Float, joinY: Float): Path = Path().apply {
    moveTo(centerX - halfWidth, joinY)
    cubicTo(
        centerX - halfWidth * HANDLE_CURVE_X,
        topY,
        centerX + halfWidth * HANDLE_CURVE_X,
        topY,
        centerX + halfWidth,
        joinY,
    )
}

/** The bell's body: a sphere of [radius] about [centerY], cut flat where it rests at [bottomY]. */
private fun bellBody(centerX: Float, centerY: Float, bottomY: Float, radius: Float): Path = Path().apply {
    val baseHalfWidth = radius * BASE_HALF_RATIO
    moveTo(centerX - baseHalfWidth, bottomY)
    cubicTo(
        centerX - radius * BODY_BULGE_RATIO,
        centerY + radius * BODY_LOWER_CURVE,
        centerX - radius * BODY_BULGE_RATIO,
        centerY - radius * BODY_UPPER_CURVE,
        centerX,
        centerY - radius,
    )
    cubicTo(
        centerX + radius * BODY_BULGE_RATIO,
        centerY - radius * BODY_UPPER_CURVE,
        centerX + radius * BODY_BULGE_RATIO,
        centerY + radius * BODY_LOWER_CURVE,
        centerX + baseHalfWidth,
        bottomY,
    )
    close()
}

private const val MIN_BELL_SCALE = 0.56f
private val MAX_BELL_SLOT = 60.dp
private const val BELL_WIDTH_SHARE = 0.90f
private const val BODY_RADIUS_SHARE = 0.34f
private const val BASE_PAD_PX = 2f
private const val FLAT_BASE_RATIO = 0.88f
private const val HANDLE_WIDTH_RATIO = 0.68f
private const val HANDLE_HEIGHT_RATIO = 1.85f
private const val HANDLE_STROKE_RATIO = 0.28f
private const val MIN_HANDLE_PX = 3f
private const val HANDLE_JOIN_RATIO = 0.62f
private const val HANDLE_CURVE_X = 0.92f
private const val BASE_HALF_RATIO = 0.68f
private const val BODY_BULGE_RATIO = 1.22f
private const val BODY_LOWER_CURVE = 0.42f
private const val BODY_UPPER_CURVE = 0.96f
private const val BAND_HEIGHT_RATIO = 0.22f
private const val MIN_BAND_PX = 2.5f
private const val BAND_HALF_WIDTH_RATIO = 0.84f
private const val BELL_ENTER_SCALE = 0.6f
private const val MID_LUMINANCE = 0.5f
private const val IRON_HIGHLIGHT = 0.26f
private const val IRON_SHADE = 0.42f
private const val CHALK_SHADE = 0.62f
private const val CHALK_MID_STOP = 0.38f
private const val IRON_MID_STOP = 0.5f
private const val IRON_REACH = 1.2f
private const val HANDLE_RIM_SHIFT = 0.26f
private const val HANDLE_RIM_WIDTH = 0.24f
private const val LIGHT_RIM_ALPHA = 0.70f
private const val DARK_RIM_ALPHA = 0.30f
private const val SHEEN_OFFSET = 0.42f
private const val SHEEN_RADIUS = 0.55f
private const val LIGHT_SHEEN_ALPHA = 0.55f
private const val DARK_SHEEN_ALPHA = 0.22f
private const val BAND_SHADE = 0.30f
private const val BAND_HIGHLIGHT = 0.22f
private const val BAND_LIT_STOP = 0.66f
private const val SHADOW_REACH = 1.7f
private const val SHADOW_FLATNESS = 0.16f
private const val DARK_GROUND_SHADOW_ALPHA = 0.60f
private const val LIGHT_GROUND_SHADOW_ALPHA = 0.22f

private val previewBells = setOf(12.0, 16.0, 20.0, 24.0, 32.0)

@PreviewFormFactors
@Composable
private fun KettlebellRackPreview() {
    IntervalTheme {
        ListCard(Modifier.padding(Spacing.space16)) {
            KettlebellRack(previewBells, Modifier.padding(Spacing.space16))
        }
    }
}
