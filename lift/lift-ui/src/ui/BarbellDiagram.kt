package dev.justinsmith.lift.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.justinsmith.interval.platform.prefersReducedMotion
import dev.justinsmith.interval.timer.WeightUnit
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.LocalWeightUnit
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.pressSpring
import dev.justinsmith.interval.ui.settleSpring
import dev.justinsmith.lift.domain.DEFAULT_BAR_KG
import dev.justinsmith.lift.domain.lbToKg
import dev.justinsmith.lift.domain.platesPerSide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Symmetric barbell diagram showing the plates per side for [totalKg] on a [barKg] bar in competition colours
 * (25 red, 20 blue, 15 yellow, 10 green, 5 white, 2.5 dark, 1.25 silver), scaled by plate diameter and thickness.
 * Each part is lit as a cylinder from above, the shaft knurled either side of its middle, and as the load changes
 * the plates that go slide off the sleeve's end and those that come slide on ([PlateStack]; at once under reduced
 * motion). Decorative: paired with [platesLine] for screen readers.
 */
@Composable
fun BarbellDiagram(
    totalKg: Double,
    barKg: Double,
    modifier: Modifier = Modifier,
    unit: WeightUnit = LocalWeightUnit.current,
) {
    val plates = remember(totalKg, barKg, unit) { platesPerSide(totalKg, barKg, unit) } ?: return
    val palette = IntervalTheme.palette
    val steel = palette.textDim
    val groove = palette.background
    val stack = remember(unit) { PlateStack(plates, unit) }
    val scope = rememberCoroutineScope()
    val animate = !prefersReducedMotion()
    LaunchedEffect(plates) { stack.show(plates, scope, animate) }
    Spacer(
        modifier
            .fillMaxWidth()
            .height(LiftSizes.barbellDiagram)
            .clearAndSetSemantics {}
            .drawWithCache { barbell(stack, plates, unit, steel, groove) },
    )
}

/**
 * A plate on the sleeve: [presence] is 1 in its place, 0 off the sleeve's end, as it comes or goes; [spec] its
 * place in [plateSpecs], found once so drawing looks nothing up.
 */
private class PlateSlot(val weight: Double, val spec: Int, val presence: Animatable<Float, AnimationVector1D>) {
    var leaving = false
}

/**
 * The plates on show, inner first: those of the load, and for a moment those just taken off. A change keeps the
 * inner plates both loads share where they are, slides the rest off and the new ones on.
 */
@Stable
private class PlateStack(initial: List<Double>, private val unit: WeightUnit) {
    val slots = mutableStateListOf<PlateSlot>().apply { initial.forEach { add(slot(it, presence = 1f)) } }
    private var target = initial

    private fun slot(weight: Double, presence: Float) =
        PlateSlot(weight, plateIndex(weight, unit), Animatable(presence))

    fun show(plates: List<Double>, scope: CoroutineScope, animate: Boolean) {
        if (plates == target) return
        target = plates
        if (!animate) {
            slots.clear()
            plates.forEach { slots.add(slot(it, presence = 1f)) }
            return
        }
        val staying = slots.filter { !it.leaving }
        var kept = 0
        while (kept < staying.size && kept < plates.size && staying[kept].weight == plates[kept]) kept++
        staying.drop(kept).forEach { slot ->
            slot.leaving = true
            scope.launch {
                slot.presence.animateTo(0f, settleSpring())
                slots.remove(slot)
            }
        }
        plates.drop(kept).forEach { weight ->
            val slot = slot(weight, presence = 0f)
            slots.add(slot)
            scope.launch { slot.presence.animateTo(1f, pressSpring()) }
        }
    }
}

/** A plate size as it is drawn at this size of diagram: built once, in [barbell]. */
private class PlateStyle(val brush: Brush, val top: Float, val width: Float, val height: Float) {
    val size = Size(width, height)
    val radius = CornerRadius(width * PLATE_CORNER_RATIO)
    val glintSize = Size(width * PLATE_GLINT_WIDTH, (height * PLATE_GLINT_HEIGHT).coerceAtLeast(1f))
}

/** The bar's lengths and brushes and every plate's, built once a size, unit and palette; drawn as [stack] stands. */
private fun CacheDrawScope.barbell(
    stack: PlateStack,
    plates: List<Double>,
    unit: WeightUnit,
    steel: Color,
    groove: Color,
): DrawResult {
    val centerY = size.height / 2f
    val centerX = size.width / 2f
    val maxPlateHeight = size.height * MAX_PLATE_HEIGHT_SHARE
    val shaftHalf = size.width * SHAFT_HALF_SHARE
    val sleeveLength = (centerX - shaftHalf - END_MARGIN_SHARE * size.width).coerceAtLeast(0f)
    val shaftHeight = (size.height * SHAFT_HEIGHT_SHARE).coerceAtLeast(MIN_SHAFT_PX)
    val sleeveHeight = shaftHeight * SLEEVE_HEIGHT_RATIO
    val collarWidth = (size.width * COLLAR_WIDTH_SHARE).coerceAtLeast(MIN_COLLAR_PX)
    val collarHeight = shaftHeight * COLLAR_HEIGHT_RATIO
    val leftSleeveStart = centerX - shaftHalf - collarWidth - sleeveLength
    val rightSleeveStart = centerX + shaftHalf + collarWidth

    val shaftAt = Offset(centerX - shaftHalf, centerY - shaftHeight / 2f)
    val shaftSize = Size(shaftHalf * 2f, shaftHeight)
    val sleeveSize = Size(sleeveLength, sleeveHeight)
    val collarSize = Size(collarWidth, collarHeight)
    val shaftBrush = steelBrush(steel, centerY, shaftHeight, BAR_ALPHA)
    val sleeveBrush = steelBrush(steel, centerY, sleeveHeight, BAR_ALPHA)
    val collarBrush = steelBrush(steel, centerY, collarHeight, COLLAR_ALPHA)
    val knurling = knurling(centerX, centerY, shaftHalf, shaftHeight)
    val knurlColor = groove.copy(alpha = KNURL_ALPHA)
    val knurlStroke = Stroke(width = KNURL_PX)

    val specs = plateSpecs(unit)
    val gap = (size.width * PLATE_GAP_SHARE).coerceAtLeast(MIN_GAP_PX)
    val rawWidth = plates.sumOf { specs[plateIndex(it, unit)].thickness.toDouble() }.toFloat() * size.width +
        gap * (plates.size - 1).coerceAtLeast(0)
    val maxLoadedWidth = sleeveLength * MAX_SLEEVE_FILL_SHARE
    val fit = if (rawWidth > maxLoadedWidth && rawWidth > 0f) maxLoadedWidth / rawWidth else 1f
    val fittedGap = gap * fit
    val styles = specs.map { spec ->
        val height = maxPlateHeight * spec.height
        val top = centerY - height / 2f
        PlateStyle(
            plateBrush(spec.color, top, height),
            top,
            (spec.thickness * size.width * fit).coerceAtLeast(MIN_PLATE_PX),
            height,
        )
    }
    val ink = PlateInk(
        border = groove.copy(alpha = PLATE_BORDER_ALPHA),
        stroke = Stroke(width = PLATE_BORDER_PX),
        glint = Color.White.copy(alpha = PLATE_GLINT_ALPHA),
    )
    val slide = sleeveLength * PLATE_SLIDE_SHARE

    return onDrawBehind {
        drawRoundRect(shaftBrush, shaftAt, shaftSize, CornerRadius(shaftHeight / 2f))
        drawPath(knurling, knurlColor, style = knurlStroke)
        val sleeveTop = centerY - sleeveHeight / 2f
        drawRoundRect(sleeveBrush, Offset(leftSleeveStart, sleeveTop), sleeveSize, CornerRadius(sleeveHeight / 2f))
        drawRoundRect(sleeveBrush, Offset(rightSleeveStart, sleeveTop), sleeveSize, CornerRadius(sleeveHeight / 2f))
        val collarTop = centerY - collarHeight / 2f
        drawRoundRect(
            collarBrush,
            Offset(centerX - shaftHalf - collarWidth, collarTop),
            collarSize,
            CornerRadius(collarWidth / 2f),
        )
        drawRoundRect(collarBrush, Offset(centerX + shaftHalf, collarTop), collarSize, CornerRadius(collarWidth / 2f))

        var offset = 0f
        val slots = stack.slots
        for (index in slots.indices) {
            val slot = slots[index]
            val style = styles[slot.spec]
            val presence = slot.presence.value
            val there = presence.coerceIn(0f, 1f)
            val out = offset + (1f - presence) * slide
            drawPlate(style, centerX - shaftHalf - collarWidth - out - style.width, there, ink)
            drawPlate(style, rightSleeveStart + out, there, ink)
            offset += (style.width + fittedGap) * there
        }
    }
}

/** What every plate is edged and glinted with. */
private class PlateInk(val border: Color, val stroke: Stroke, val glint: Color)

/** A plate of [style] with its left edge at [x], as much there as [alpha]: its face, the glint on its rim, its edge. */
private fun DrawScope.drawPlate(style: PlateStyle, x: Float, alpha: Float, ink: PlateInk) {
    drawRoundRect(style.brush, Offset(x, style.top), style.size, style.radius, alpha = alpha)
    drawRect(
        ink.glint,
        Offset(x + style.width * PLATE_GLINT_INSET, style.top + style.height * PLATE_GLINT_AT),
        style.glintSize,
        alpha = alpha,
    )
    drawRoundRect(ink.border, Offset(x, style.top), style.size, style.radius, ink.stroke, alpha)
}

/** A steel cylinder seen from the side, lit from above: a bright line a third of the way down, dark underneath. */
private fun steelBrush(steel: Color, centerY: Float, height: Float, alpha: Float): Brush = Brush.verticalGradient(
    0f to steel.copy(alpha = alpha),
    STEEL_GLINT_STOP to
        lerp(steel, Color.White, STEEL_HIGHLIGHT).copy(alpha = (alpha + STEEL_GLINT_LIFT).coerceAtMost(1f)),
    STEEL_MID_STOP to steel.copy(alpha = alpha),
    1f to lerp(steel, Color.Black, STEEL_SHADE).copy(alpha = alpha),
    startY = centerY - height / 2f,
    endY = centerY + height / 2f,
)

/** A plate on edge: its colour lit at the top of its rim and falling to shade at the foot. */
private fun plateBrush(color: Color, top: Float, height: Float): Brush = Brush.verticalGradient(
    0f to lerp(color, Color.White, PLATE_HIGHLIGHT),
    PLATE_MID_STOP to color,
    1f to lerp(color, Color.Black, PLATE_SHADE),
    startY = top,
    endY = top + height,
)

/** The shaft's two knurled grips, either side of its smooth middle: crossed hatching, one path. */
private fun knurling(centerX: Float, centerY: Float, shaftHalf: Float, shaftHeight: Float): Path {
    val top = centerY - shaftHeight / 2f + KNURL_PX
    val bottom = centerY + shaftHeight / 2f - KNURL_PX
    val lean = bottom - top
    val step = (lean * KNURL_STEP_RATIO).coerceAtLeast(MIN_KNURL_STEP_PX)
    val path = Path()
    if (lean <= 0f) return path
    for (side in SIDES) {
        val from = centerX + side * shaftHalf * KNURL_START_SHARE
        val to = centerX + side * shaftHalf * KNURL_END_SHARE
        val start = minOf(from, to)
        val end = maxOf(from, to) - lean
        var x = start
        while (x <= end) {
            path.moveTo(x, top)
            path.lineTo(x + lean, bottom)
            path.moveTo(x + lean, top)
            path.lineTo(x, bottom)
            x += step
        }
    }
    return path
}

private val PlateRed = Color(0xFFD63638)
private val PlateBlue = Color(0xFF2B6CB0)
private val PlateYellow = Color(0xFFD69E2E)
private val PlateGreen = Color(0xFF2F855A)
private val PlateWhite = Color(0xFFE2E8F0)
private val PlateDark = Color(0xFF4A5568)
private val PlateSilver = Color(0xFFA0AEC0)

/** A plate size: its [weight] a side in the unit's own number, and how it is drawn against the largest. */
private class PlateSpec(val weight: Double, val color: Color, val height: Float, val thickness: Float)

private val kgPlates = listOf(
    PlateSpec(PLATE_25, PlateRed, height = 1.00f, thickness = 0.036f),
    PlateSpec(PLATE_20, PlateBlue, height = 1.00f, thickness = 0.032f),
    PlateSpec(PLATE_15, PlateYellow, height = 0.88f, thickness = 0.028f),
    PlateSpec(PLATE_10, PlateGreen, height = 0.78f, thickness = 0.025f),
    PlateSpec(PLATE_5, PlateWhite, height = 0.60f, thickness = 0.022f),
    PlateSpec(PLATE_2_5, PlateDark, height = 0.48f, thickness = 0.019f),
    PlateSpec(PLATE_1_25, PlateSilver, height = 0.38f, thickness = 0.016f),
)

private val lbPlates = listOf(
    PlateSpec(PLATE_LB_45, PlateBlue, height = 1.00f, thickness = 0.036f),
    PlateSpec(PLATE_LB_35, PlateYellow, height = 0.94f, thickness = 0.032f),
    PlateSpec(PLATE_LB_25, PlateGreen, height = 0.88f, thickness = 0.028f),
    PlateSpec(PLATE_LB_10, PlateWhite, height = 0.72f, thickness = 0.024f),
    PlateSpec(PLATE_LB_5, PlateDark, height = 0.54f, thickness = 0.020f),
    PlateSpec(PLATE_LB_2_5, PlateSilver, height = 0.42f, thickness = 0.016f),
)

private fun plateSpecs(unit: WeightUnit): List<PlateSpec> = when (unit) {
    WeightUnit.Kg -> kgPlates
    WeightUnit.Lb -> lbPlates
}

/** Where a plate of [weight] is in [plateSpecs]: heaviest first, anything not named there as the smallest. */
private fun plateIndex(weight: Double, unit: WeightUnit): Int {
    val specs = plateSpecs(unit)
    val index = specs.indexOfFirst { it.weight == weight }
    return if (index >= 0) index else specs.lastIndex
}

private const val PLATE_25 = 25.0
private const val PLATE_20 = 20.0
private const val PLATE_15 = 15.0
private const val PLATE_10 = 10.0
private const val PLATE_5 = 5.0
private const val PLATE_2_5 = 2.5
private const val PLATE_1_25 = 1.25
private const val PLATE_LB_45 = 45.0
private const val PLATE_LB_35 = 35.0
private const val PLATE_LB_25 = 25.0
private const val PLATE_LB_10 = 10.0
private const val PLATE_LB_5 = 5.0
private const val PLATE_LB_2_5 = 2.5

private val SIDES = floatArrayOf(-1f, 1f)
private const val STEEL_GLINT_STOP = 0.30f
private const val STEEL_MID_STOP = 0.62f
private const val STEEL_HIGHLIGHT = 0.55f
private const val STEEL_GLINT_LIFT = 0.35f
private const val STEEL_SHADE = 0.55f
private const val KNURL_ALPHA = 0.30f
private const val KNURL_PX = 1f
private const val KNURL_STEP_RATIO = 1.0f
private const val MIN_KNURL_STEP_PX = 3f
private const val KNURL_START_SHARE = 0.16f
private const val KNURL_END_SHARE = 0.90f
private const val PLATE_HIGHLIGHT = 0.34f
private const val PLATE_MID_STOP = 0.42f
private const val PLATE_SHADE = 0.42f
private const val PLATE_GLINT_ALPHA = 0.28f
private const val PLATE_GLINT_AT = 0.10f
private const val PLATE_GLINT_INSET = 0.25f
private const val PLATE_GLINT_WIDTH = 0.5f
private const val PLATE_GLINT_HEIGHT = 0.03f
private const val PLATE_SLIDE_SHARE = 0.45f
private const val BAR_ALPHA = 0.45f
private const val COLLAR_ALPHA = 0.65f
private const val PLATE_BORDER_ALPHA = 0.55f
private const val MAX_PLATE_HEIGHT_SHARE = 0.90f
private const val SHAFT_HALF_SHARE = 0.21f
private const val END_MARGIN_SHARE = 0.03f
private const val SHAFT_HEIGHT_SHARE = 0.11f
private const val MIN_SHAFT_PX = 4f
private const val SLEEVE_HEIGHT_RATIO = 1.45f
private const val COLLAR_WIDTH_SHARE = 0.022f
private const val MIN_COLLAR_PX = 5f
private const val COLLAR_HEIGHT_RATIO = 2.5f
private const val PLATE_GAP_SHARE = 0.008f
private const val MIN_GAP_PX = 1.5f
private const val MAX_SLEEVE_FILL_SHARE = 0.90f
private const val MIN_PLATE_PX = 4f
private const val PLATE_CORNER_RATIO = 0.32f
private const val PLATE_BORDER_PX = 1f

@PreviewFormFactors
@Composable
private fun BarbellDiagramPreview() {
    IntervalTheme {
        ListCard(Modifier.padding(Spacing.space16)) {
            Column(Modifier.padding(Spacing.space16), verticalArrangement = Arrangement.spacedBy(Spacing.space16)) {
                BarbellDiagram(totalKg = 102.5, barKg = DEFAULT_BAR_KG)
                BarbellDiagram(totalKg = 140.0, barKg = DEFAULT_BAR_KG)
                BarbellDiagram(totalKg = DEFAULT_BAR_KG, barKg = DEFAULT_BAR_KG)
            }
        }
    }
}

private const val PREVIEW_LB_140 = 140.0
private const val PREVIEW_LB_225 = 225.0

@PreviewFormFactors
@Composable
private fun BarbellDiagramLbPreview() {
    IntervalTheme {
        ListCard(Modifier.padding(Spacing.space16)) {
            Column(Modifier.padding(Spacing.space16), verticalArrangement = Arrangement.spacedBy(Spacing.space16)) {
                BarbellDiagram(totalKg = lbToKg(PREVIEW_LB_140), barKg = DEFAULT_BAR_KG, unit = WeightUnit.Lb)
                BarbellDiagram(totalKg = lbToKg(PREVIEW_LB_225), barKg = DEFAULT_BAR_KG, unit = WeightUnit.Lb)
                BarbellDiagram(totalKg = DEFAULT_BAR_KG, barKg = DEFAULT_BAR_KG, unit = WeightUnit.Lb)
            }
        }
    }
}
