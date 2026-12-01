package dev.justinsmith.lift.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.justinsmith.interval.ui.Angles
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.DemoDisplayMode
import dev.justinsmith.interval.ui.ExerciseDemoCanvas
import dev.justinsmith.interval.ui.ExerciseDemoColors
import dev.justinsmith.interval.ui.ExerciseRep
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.PhaseColors
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StudioHeroPlate
import dev.justinsmith.interval.ui.StudioPlateAnchor
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.today.resources.Res
import dev.justinsmith.lift.today.resources.lift_art_barbell
import dev.justinsmith.lift.today.resources.lift_art_bodyweight
import dev.justinsmith.lift.today.resources.lift_art_kettlebell
import dev.justinsmith.lift.ui.LiftSizes
import dev.justinsmith.lift.ui.demo.rep
import dev.justinsmith.lift.ui.iconRes
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.vectorResource

/** Which gear studio plate anchors the left side of [ProgramHeroBand] behind the lead lift's sculpted figure. */
internal enum class ProgramArt {
    Kettlebell,
    Barbell,
    Bodyweight,
}

/** Picks the studio plate matching the day's lead equipment (barbell, kettlebell, or bodyweight/rings). */
internal fun ProgramDay?.heroArt(): ProgramArt {
    val equipment = this?.blocks?.map { it.exercise.equipment }.orEmpty()
    return when {
        // Dumbbells have no plate of their own yet: the bar's iron stands in.
        Equipment.Barbell in equipment || Equipment.Dumbbell in equipment -> ProgramArt.Barbell

        Equipment.Kettlebell in equipment -> ProgramArt.Kettlebell

        equipment.isNotEmpty() -> ProgramArt.Bodyweight

        else -> ProgramArt.Kettlebell
    }
}

/**
 * Editorial Track & Chalk plate at the top of Strength's Following card: a gear-matched dark-pine studio photograph
 * anchored on the left, dissolving into a calibration dot-matrix stage, directional warm spotlight, grounded floor
 * line, and the lead lift's sculpted [ExerciseDemoCanvas] figure (or a completed gold crest when finished).
 * Collapses automatically under large text via [StudioHeroPlate].
 */
@Composable
internal fun ProgramHeroBand(day: ProgramDay?, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val dark = palette.background.luminance() < DARK_LUMINANCE
    val art = remember(day) { day.heroArt() }
    val leadRep = remember(day) { day?.blocks?.firstNotNullOfOrNull { it.exercise.rep } }
    val figureColors = remember { heroFigureColors() }
    StudioHeroPlate(
        drawable = art.drawable,
        tone = PhaseColors.done,
        height = LiftSizes.programHeroHeight,
        modifier = modifier,
        anchor = StudioPlateAnchor.Start,
    ) {
        HeroStageBackdrop(
            dark = dark,
            finished = day == null,
            hasFigure = leadRep != null,
            modifier = Modifier.fillMaxSize(),
        )
        if (leadRep != null) {
            LeadFigure(
                rep = leadRep,
                colors = figureColors,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = Spacing.space12, top = Spacing.space4, bottom = Spacing.space4),
            )
        }
    }
}

@Composable
private fun LeadFigure(rep: ExerciseRep, colors: ExerciseDemoColors, modifier: Modifier = Modifier) {
    ExerciseDemoCanvas(
        rep = rep,
        modifier = modifier.width(LiftSizes.programHeroFigureWidth).fillMaxHeight(),
        progress = rep.still,
        colors = colors,
        contentDescription = null,
        mode = DemoDisplayMode.Detail,
        tracksView = false,
    )
}

@Composable
private fun HeroStageBackdrop(
    dark: Boolean,
    finished: Boolean,
    hasFigure: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = PhaseColors.done
    val dotColor = PhaseColors.onGround.copy(alpha = GRID_DOT_ALPHA)
    val floorColor = PhaseColors.onGround.copy(alpha = FLOOR_LINE_ALPHA)
    val ringTrack = PhaseColors.upcoming
    Spacer(
        modifier.drawWithCache {
            val step = GRID_STEP_DP.dp.toPx()
            val dotRadius = GRID_DOT_RADIUS_DP.dp.toPx()
            val hair = Sizes.hairline.toPx()
            val glowCenter = Offset(size.width * GLOW_X_RATIO, size.height * GLOW_Y_RATIO)
            val glow = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = if (dark) DARK_GLOW_ALPHA else LIGHT_GLOW_ALPHA),
                    Color.Transparent,
                ),
                center = glowCenter,
                radius = size.width * GLOW_RADIUS_RATIO,
            )
            val floorY = size.height * FLOOR_Y_RATIO
            val floorStart = size.width * FLOOR_START_RATIO
            val floorEnd = size.width - Spacing.space16.toPx()
            val floorBrush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0f to Color.Transparent,
                    FLOOR_FADE to floorColor,
                    1f - FLOOR_FADE to floorColor,
                    1f to Color.Transparent,
                ),
                startX = floorStart,
                endX = floorEnd,
            )
            val crestStroke = Stroke(width = CREST_STROKE_DP.dp.toPx(), cap = StrokeCap.Round)
            val crestDiameter = size.height * CREST_DIAMETER_RATIO
            val crestTopLeft = Offset(
                size.width - Spacing.space32.toPx() - crestDiameter,
                (size.height - crestDiameter) / 2f,
            )
            onDrawBehind {
                drawRect(glow)
                drawRightDotMatrix(step, dotRadius, dotColor)
                if (hasFigure) {
                    drawLine(floorBrush, Offset(floorStart, floorY), Offset(floorEnd, floorY), hair)
                }
                if (finished) {
                    drawFinishedCrest(crestTopLeft, crestDiameter, crestStroke, accent, ringTrack)
                }
            }
        },
    )
}

/** Calibration dots concentrated softly on the trailing figure stage so the left gear plate stays crisp. */
private fun DrawScope.drawRightDotMatrix(step: Float, radius: Float, color: Color) {
    val startX = size.width * DOT_STAGE_START_RATIO
    var y = step
    while (y < size.height) {
        var x = startX
        while (x < size.width) {
            drawCircle(color, radius = radius, center = Offset(x, y))
            x += step
        }
        y += step
    }
}

private fun DrawScope.drawFinishedCrest(
    topLeft: Offset,
    diameter: Float,
    stroke: Stroke,
    accent: Color,
    track: Color,
) {
    val arcSize = Size(diameter, diameter)
    drawArc(track, 0f, Angles.FULL_TURN, false, topLeft, arcSize, style = stroke)
    drawArc(accent, Angles.TWELVE_O_CLOCK, Angles.FULL_TURN, false, topLeft, arcSize, style = stroke)
}

/** Compact rounded tile carrying an [exercise]'s movement or equipment glyph. */
@Composable
internal fun LiftIconTile(exercise: Exercise, doubleBell: Boolean, modifier: Modifier = Modifier) {
    val icon = exercise.iconRes(doubleBell)
    val palette = IntervalTheme.palette
    Box(
        modifier
            .size(LiftSizes.liftTile)
            .clip(Corners.radius12)
            .background(palette.surfaceVariant)
            .border(Sizes.hairline, palette.line, Corners.radius12)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            vectorResource(icon),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(Sizes.iconInline),
        )
    }
}

private val ProgramArt.drawable: DrawableResource
    get() = when (this) {
        ProgramArt.Kettlebell -> Res.drawable.lift_art_kettlebell
        ProgramArt.Barbell -> Res.drawable.lift_art_barbell
        ProgramArt.Bodyweight -> Res.drawable.lift_art_bodyweight
    }

private fun heroFigureColors(): ExerciseDemoColors = ExerciseDemoColors(
    body = PhaseColors.onGround,
    far = PhaseColors.onGroundDim,
    joint = PhaseColors.ground,
    reference = PhaseColors.onGroundDim.copy(alpha = REFERENCE_ALPHA),
    bell = PhaseColors.done,
    shadow = PhaseColors.ink.copy(alpha = SHADOW_ALPHA),
    set = PhaseColors.done,
    drive = PhaseColors.done,
    ease = PhaseColors.rest,
)

private const val DARK_LUMINANCE = 0.5f
private const val GRID_STEP_DP = 16f
private const val GRID_DOT_RADIUS_DP = 0.7f
private const val GRID_DOT_ALPHA = 0.14f
private const val DOT_STAGE_START_RATIO = 0.44f
private const val GLOW_X_RATIO = 0.76f
private const val GLOW_Y_RATIO = 0.46f
private const val GLOW_RADIUS_RATIO = 0.48f
private const val DARK_GLOW_ALPHA = 0.22f
private const val LIGHT_GLOW_ALPHA = 0.26f
private const val FLOOR_Y_RATIO = 0.87f
private const val FLOOR_START_RATIO = 0.50f
private const val FLOOR_FADE = 0.18f
private const val FLOOR_LINE_ALPHA = 0.18f
private const val CREST_STROKE_DP = 5f
private const val CREST_DIAMETER_RATIO = 0.54f
private const val REFERENCE_ALPHA = 0.35f
private const val SHADOW_ALPHA = 0.45f
