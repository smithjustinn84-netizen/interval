package dev.justinsmith.lift.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import dev.justinsmith.interval.platform.prefersReducedMotion
import dev.justinsmith.interval.ui.EnterEasing
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.JoinedText
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.Motion
import dev.justinsmith.interval.ui.Opacity
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.STUDIO_LIGHT_X
import dev.justinsmith.interval.ui.STUDIO_LIGHT_Y
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.Muscle
import dev.justinsmith.lift.domain.MuscleMap
import dev.justinsmith.lift.ui.resources.Res
import dev.justinsmith.lift.ui.resources.balance_assisted
import dev.justinsmith.lift.ui.resources.balance_worked
import dev.justinsmith.lift.ui.resources.muscle_map_back
import dev.justinsmith.lift.ui.resources.muscle_map_cd
import dev.justinsmith.lift.ui.resources.muscle_map_front
import dev.justinsmith.lift.ui.resources.muscles_worked_also
import dev.justinsmith.lift.ui.resources.muscles_worked_joined
import org.jetbrains.compose.resources.stringResource

/**
 * Front and back anatomical silhouettes highlighting the muscles in [map]: primary muscles in the accent color
 * (shaded by relative volume) and assisted-only muscles in a lighter accent share, matching [BalanceBars]. The
 * body is lit from the studio's key light, as the exercise figure is, each muscle graded across it and a primary
 * one rimmed on its lit side; the front's creases (sternum, abs, knees) and the back's (spine, shoulder blades,
 * the fold under the glutes) tell the two apart.
 */
@Composable
fun MuscleBodyMap(
    map: MuscleMap,
    modifier: Modifier = Modifier,
    height: Dp = LiftSizes.bodyMap,
    describe: Boolean = true,
) {
    val description = stringResource(Res.string.muscle_map_cd)
    val reveal = rememberReveal()
    val semanticsModifier = if (describe) {
        modifier.clearAndSetSemantics { contentDescription = description }
    } else {
        modifier.clearAndSetSemantics {}
    }
    Row(
        semanticsModifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space24, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Top,
    ) {
        BodyHalf(BodySide.Front, map, stringResource(Res.string.muscle_map_front), height, reveal)
        BodyHalf(BodySide.Back, map, stringResource(Res.string.muscle_map_back), height, reveal)
    }
}

/**
 * A card showing [map]'s front and back body diagram over its primary and assisted muscle names and legend. Used on
 * Exercise Detail, Session Summary, and finished Session Detail.
 */
@Composable
fun MusclesWorkedCard(
    map: MuscleMap,
    modifier: Modifier = Modifier,
    fill: Color = IntervalTheme.palette.surface,
    note: String? = null,
) {
    val palette = IntervalTheme.palette
    ListCard(modifier, fill = fill) {
        Column(Modifier.padding(Spacing.space16), verticalArrangement = Arrangement.spacedBy(Spacing.space12)) {
            MuscleBodyMap(map, describe = false)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.space4)) {
                val primary = map.primary
                val assisted = map.assistedOnly
                if (primary.isNotEmpty()) {
                    JoinedText(joinedMuscles(primary), style = IntervalTheme.type.label, color = palette.text)
                }
                if (assisted.isNotEmpty()) {
                    val text = if (primary.isEmpty()) {
                        joinedMuscles(assisted)
                    } else {
                        stringResource(Res.string.muscles_worked_also, joinedMuscles(assisted))
                    }
                    JoinedText(text, style = IntervalTheme.type.meta, color = palette.textDim)
                }
                note?.let {
                    Text(it, style = IntervalTheme.type.caption, color = palette.textDim)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.space16)) {
                if (map.primary.isNotEmpty()) {
                    Legend(palette.accent, stringResource(Res.string.balance_worked))
                }
                if (map.assistedOnly.isNotEmpty()) {
                    Legend(
                        palette.accent.copy(alpha = Opacity.LIGHT_SHARE),
                        stringResource(Res.string.balance_assisted),
                    )
                }
            }
        }
    }
}

/**
 * How far the worked muscles have come in, 0 to 1, read as the map is drawn: they fade in once as the map
 * arrives, over the still body, and stand there at once under reduced motion.
 */
@Composable
private fun rememberReveal(): () -> Float {
    val reduced = prefersReducedMotion()
    val reveal = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reveal) { reveal.animateTo(1f, tween(Motion.ENTER_MILLIS, easing = EnterEasing)) }
    return remember(reveal) { { reveal.value } }
}

@Composable
private fun BodyHalf(
    side: BodySide,
    map: MuscleMap,
    label: String,
    height: Dp,
    reveal: () -> Float,
) {
    val palette = IntervalTheme.palette
    val inks = BodyMapInks(accent = palette.accent, neutral = palette.textDim, groove = palette.background)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.space4),
    ) {
        Spacer(
            Modifier
                .height(height)
                .aspectRatio(MuscleBodyPaths.VIEW_WIDTH / MuscleBodyPaths.VIEW_HEIGHT)
                .drawWithCache { bodyHalf(side, map, inks, reveal) },
        )
        Text(label, style = IntervalTheme.type.caption, color = palette.textDim)
    }
}

/** A side of the body: its outline, its muscles, and the creases that tell the front from the back. */
private enum class BodySide { Front, Back }

private data class BodyMapInks(val accent: Color, val neutral: Color, val groove: Color)

/** One muscle's region as it is drawn: at rest, then worked ([worked] and its [rim], null when it isn't). */
private class MuscleFill(val path: Path, val rest: Brush, val worked: Brush?, val rim: Brush?)

/**
 * The body lit as the exercise figure is, from [STUDIO_LIGHT_X] and [STUDIO_LIGHT_Y]: every brush is built here,
 * once a size, palette and map, in the paths' own units, and the worked muscles come in by [reveal].
 */
private fun CacheDrawScope.bodyHalf(
    side: BodySide,
    map: MuscleMap,
    inks: BodyMapInks,
    reveal: () -> Float,
): DrawResult {
    val scale = minOf(size.width / MuscleBodyPaths.VIEW_WIDTH, size.height / MuscleBodyPaths.VIEW_HEIGHT)
    val left = (size.width - MuscleBodyPaths.VIEW_WIDTH * scale) / 2f
    val top = (size.height - MuscleBodyPaths.VIEW_HEIGHT * scale) / 2f
    val silhouette = if (side == BodySide.Front) MuscleBodyPaths.frontSilhouette else MuscleBodyPaths.backSilhouette
    val regions = if (side == BodySide.Front) MuscleBodyPaths.frontMuscles else MuscleBodyPaths.backMuscles
    val creases = if (side == BodySide.Front) MuscleBodyPaths.frontCreases else MuscleBodyPaths.backCreases

    val bodyCenter = Offset(MuscleBodyPaths.VIEW_WIDTH / 2f, MuscleBodyPaths.VIEW_HEIGHT / 2f)
    val bodyBrush = litAcross(
        bodyCenter,
        MuscleBodyPaths.VIEW_HEIGHT / 2f,
        inks.neutral.copy(alpha = SILHOUETTE_LIT_ALPHA),
        inks.neutral.copy(alpha = SILHOUETTE_FILL_ALPHA),
        inks.neutral.copy(alpha = SILHOUETTE_SHADE_ALPHA),
    )
    val fills = regions.flatMap { (muscle, paths) -> paths.map { muscleFill(it, muscle, map, inks) } }
    val outlineColor = inks.neutral.copy(alpha = SILHOUETTE_STROKE_ALPHA)
    val creaseColor = inks.groove.copy(alpha = CREASE_ALPHA)
    val outline = Stroke(width = OUTLINE_STROKE_UNITS, join = StrokeJoin.Round)
    val crease = Stroke(width = CREASE_STROKE_UNITS, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val rim = Stroke(width = RIM_STROKE_UNITS, join = StrokeJoin.Round)

    return onDrawBehind {
        val shown = reveal()
        withTransform({
            translate(left, top)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            silhouette.forEach { drawPath(it, bodyBrush) }
            fills.forEach { fill ->
                drawPath(fill.path, fill.rest)
                fill.worked?.let { drawPath(fill.path, it, alpha = shown) }
            }
            creases.forEach { drawPath(it, creaseColor, style = crease) }
            fills.forEach { fill ->
                // Stroked on the path and clipped to it, so only the inner half shows: a rim inside the muscle.
                fill.rim?.let { clipPath(fill.path) { drawPath(fill.path, it, alpha = shown, style = rim) } }
            }
            silhouette.forEach { drawPath(it, outlineColor, style = outline) }
        }
    }
}

private fun muscleFill(path: Path, muscle: Muscle, map: MuscleMap, inks: BodyMapInks): MuscleFill {
    val bounds = path.getBounds()
    val reach = maxOf(bounds.width, bounds.height) / 2f
    val rest = litAcross(
        bounds.center,
        reach,
        inks.neutral.copy(alpha = INACTIVE_LIT_ALPHA),
        inks.neutral.copy(alpha = INACTIVE_MUSCLE_ALPHA),
        inks.neutral.copy(alpha = INACTIVE_SHADE_ALPHA),
    )
    val primary = map.primaryIntensity(muscle)
    val assisted = map.assistedIntensity(muscle)
    val alpha = when {
        primary > 0f -> PRIMARY_MIN_ALPHA + (1f - PRIMARY_MIN_ALPHA) * primary
        assisted > 0f -> ASSISTED_MIN_ALPHA + (Opacity.LIGHT_SHARE - ASSISTED_MIN_ALPHA) * assisted
        else -> return MuscleFill(path, rest, worked = null, rim = null)
    }
    val worked = litAcross(
        bounds.center,
        reach,
        lerp(inks.accent, Color.White, WORKED_HIGHLIGHT).copy(alpha = alpha),
        inks.accent.copy(alpha = alpha),
        lerp(inks.accent, Color.Black, WORKED_SHADE).copy(alpha = alpha),
    )
    val rim = if (primary > 0f) {
        litAcross(bounds.center, reach, Color.White.copy(alpha = RIM_ALPHA), Color.Transparent, Color.Transparent)
    } else {
        null
    }
    return MuscleFill(path, rest, worked, rim)
}

/** A gradient through [center] along the studio's key light: [lit] where it falls, [shade] on the far side. */
private fun litAcross(center: Offset, reach: Float, lit: Color, mid: Color, shade: Color): Brush {
    val span = reach * LIGHT_REACH
    return Brush.linearGradient(
        0f to lit,
        LIGHT_MID_STOP to mid,
        1f to shade,
        start = Offset(center.x + STUDIO_LIGHT_X * span, center.y + STUDIO_LIGHT_Y * span),
        end = Offset(center.x - STUDIO_LIGHT_X * span, center.y - STUDIO_LIGHT_Y * span),
    )
}

@Composable
private fun joinedMuscles(muscles: List<Muscle>): String =
    muscles.map { muscleName(it) }.reduce { line, name -> stringResource(Res.string.muscles_worked_joined, line, name) }

private const val SILHOUETTE_LIT_ALPHA = 0.20f
private const val SILHOUETTE_FILL_ALPHA = 0.10f
private const val SILHOUETTE_SHADE_ALPHA = 0.05f
private const val SILHOUETTE_STROKE_ALPHA = 0.28f
private const val INACTIVE_LIT_ALPHA = 0.16f
private const val INACTIVE_MUSCLE_ALPHA = 0.08f
private const val INACTIVE_SHADE_ALPHA = 0.03f
private const val PRIMARY_MIN_ALPHA = 0.52f
private const val ASSISTED_MIN_ALPHA = 0.22f
private const val WORKED_HIGHLIGHT = 0.30f
private const val WORKED_SHADE = 0.32f
private const val RIM_ALPHA = 0.55f
private const val CREASE_ALPHA = 0.55f
private const val OUTLINE_STROKE_UNITS = 1.1f
private const val CREASE_STROKE_UNITS = 0.7f
private const val RIM_STROKE_UNITS = 1.8f
private const val LIGHT_REACH = 1.15f
private const val LIGHT_MID_STOP = 0.52f

@PreviewFormFactors
@Composable
private fun MuscleBodyMapSwingPreview() {
    IntervalTheme {
        MusclesWorkedCard(
            MuscleMap.of(BuiltInExercise.TwoHandSwing),
            modifier = Modifier.padding(Spacing.space16),
        )
    }
}

@PreviewFormFactors
@Composable
private fun MuscleBodyMapSessionPreview() {
    val map = MuscleMap.ofSets(
        listOf(
            BuiltInExercise.GobletSquat to null,
            BuiltInExercise.GobletSquat to null,
            BuiltInExercise.GobletSquat to null,
            BuiltInExercise.Press to null,
            BuiltInExercise.Press to null,
            BuiltInExercise.Row to null,
        ),
    )
    IntervalTheme {
        MusclesWorkedCard(map, modifier = Modifier.padding(Spacing.space16))
    }
}
