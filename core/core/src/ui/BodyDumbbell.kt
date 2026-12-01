package dev.justinsmith.interval.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.cos
import kotlin.math.sin

// The weight a hand holds, a kettlebell or a dumbbell, and the dumbbell drawn: beside BodyProps' bell and bar.

/**
 * Whether the weight held is drawn over the arm rather than under it: a bell lying back on the forearm (never one
 * held by the horns in [bothHands]), and a dumbbell seen end on, whose near head is this side of the fist.
 */
internal fun weightOverArm(
    implement: RepImplement,
    bothHands: Boolean,
    elbow: Offset,
    hand: Offset,
    bell: Offset,
): Boolean = when (implement) {
    RepImplement.Kettlebell -> !bothHands && bellRestsOnForearm(elbow, hand, bell)
    RepImplement.DumbbellEndOn -> true
    RepImplement.Dumbbell, RepImplement.DumbbellUpright -> false
}

/**
 * The weight a hand holds, as its [implement] is drawn: a kettlebell gripped at [hand] with its body at [body], or
 * a dumbbell in the fist at [body], turned by the forearm from [elbow].
 */
internal fun DrawScope.drawHeldWeight(
    pen: BodyPen,
    implement: RepImplement,
    elbow: Offset,
    hand: Offset,
    body: Offset,
) {
    if (implement == RepImplement.Kettlebell) {
        drawSculptedKettlebell(pen, hand, body)
    } else {
        drawDumbbell(pen, implement, elbow, body)
    }
}

/**
 * A cast dumbbell gripped at its middle, [grip]: a handle between two heads across the forearm from [elbow]
 * ([RepImplement.Dumbbell]) or stood on end ([RepImplement.DumbbellUpright]), or the one hexagonal head toward the
 * viewer ([RepImplement.DumbbellEndOn]). Shaded by the studio light as the bell is; when cutting or outlining it
 * follows the pen as the bell does.
 */
@Suppress("detekt.MagicNumber") // Dumbbell geometry and cast-iron lighting ratios.
internal fun DrawScope.drawDumbbell(pen: BodyPen, implement: RepImplement, elbow: Offset, grip: Offset) {
    val s = pen.scale
    val path = pen.path
    path.rewind()
    val endOn = implement == RepImplement.DumbbellEndOn
    val half = if (endOn) Offset.Zero else handleHalf(implement, elbow, grip) * s
    if (endOn) hexagon(path, grip, DUMBBELL_END_RADIUS * s) else heads(path, grip, half, s)
    val from = grip - half
    val to = grip + half
    val handle = DUMBBELL_HANDLE_STROKE * s
    when {
        // Whole in an outline's second pass alone, as the bell is: a gap cleared round it, then drawn in the one ink.
        pen.outlining -> if (!pen.rimming) {
            val gap = BodyBuild.GAP * s
            drawLine(Color.Black, from, to, handle + 2f * gap, blendMode = BlendMode.Clear)
            drawPath(path, Color.Black, blendMode = BlendMode.Clear)
            drawPath(path, Color.Black, style = Stroke(2f * gap, join = StrokeJoin.Round), blendMode = BlendMode.Clear)
            drawLine(pen.outlineInk, from, to, handle)
            drawPath(path, pen.outlineInk)
        }

        pen.cutting -> {
            drawLine(pen.color, from, to, handle + 2f * pen.pad, blendMode = pen.blend)
            drawPath(path, pen.color, blendMode = pen.blend)
            drawPath(path, pen.color, style = Stroke(2f * pen.pad, join = StrokeJoin.Round), blendMode = pen.blend)
        }

        else -> {
            drawLine(pen.color, from, to, handle)
            if (pen.detail) {
                val reach = if (endOn) DUMBBELL_END_RADIUS * s else half.getDistance() + DUMBBELL_HEAD_LENGTH * s
                val light = Offset(STUDIO_LIGHT_X, STUDIO_LIGHT_Y) * reach
                drawPath(
                    path,
                    Brush.linearGradient(
                        0f to lerp(pen.color, Color.White, LIT_MIX),
                        0.45f to pen.color,
                        1f to lerp(pen.color, Color.Black, SHADE_MIX),
                        start = grip + light,
                        end = grip - light,
                    ),
                )
                // The handle's end, seen in the middle of the head.
                if (endOn) drawCircle(lerp(pen.color, Color.Black, SHADE_MIX), handle * HALF, grip)
            } else {
                drawPath(path, pen.color)
            }
        }
    }
}

/** Half the handle, from the grip to a head: across the forearm from [elbow], or straight down for one stood on end. */
private fun handleHalf(implement: RepImplement, elbow: Offset, grip: Offset): Offset {
    val forearm = grip - elbow
    val length = forearm.getDistance()
    val axis = if (implement == RepImplement.DumbbellUpright || length < MIN_STEP) {
        Offset(0f, 1f)
    } else {
        Offset(-forearm.y, forearm.x) / length
    }
    return axis * DUMBBELL_HANDLE_HALF
}

/** The two heads, each a block past an end of the handle, [half] of it either side of [grip]. */
private fun heads(path: Path, grip: Offset, half: Offset, scale: Float) {
    val axis = half / half.getDistance()
    val across = Offset(-axis.y, axis.x) * (DUMBBELL_HEAD_RADIUS * scale)
    val outer = half + axis * (DUMBBELL_HEAD_LENGTH * scale)
    for (side in SIDES) {
        val near = grip + half * side
        val far = grip + outer * side
        path.moveTo(near.x + across.x, near.y + across.y)
        path.lineTo(far.x + across.x, far.y + across.y)
        path.lineTo(far.x - across.x, far.y - across.y)
        path.lineTo(near.x - across.x, near.y - across.y)
        path.close()
    }
}

/** A head seen end on: a hexagon of [radius] round [center]. */
private fun hexagon(path: Path, center: Offset, radius: Float) {
    for (corner in 0 until HEX_CORNERS) {
        val turn = Angles.radians(corner * Angles.FULL_TURN / HEX_CORNERS)
        val x = center.x + cos(turn) * radius
        val y = center.y + sin(turn) * radius
        if (corner == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
}

private const val DUMBBELL_HANDLE_HALF = 0.028f
private const val DUMBBELL_HEAD_LENGTH = 0.034f
private const val DUMBBELL_HEAD_RADIUS = 0.04f
private const val DUMBBELL_END_RADIUS = 0.046f
private const val DUMBBELL_HANDLE_STROKE = 0.018f
private const val HEX_CORNERS = 6
private const val LIT_MIX = 0.34f
private const val SHADE_MIX = 0.28f
private const val MIN_STEP = 0.001f
private const val HALF = 0.5f
private val SIDES = floatArrayOf(-1f, 1f)
