package dev.justinsmith.interval.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp

// The dark theme's light: glass for the cards, a warm corner for the page, a gloss for what is raised. Each is a
// gradient built once a size and drawn as a rect, so none costs a layer or a blur.

/**
 * A card's surface: clipped to [shape] on the theme's glass ([IntervalPalette.glass], or [fill]) inside its
 * hairline [IntervalPalette.edge]. A [hero] card, the one a screen leads with, has the page's warm light in its
 * top corner too and an edge that catches it. In light the glass is the plain surface and there is no glow, so
 * a card reads as it always has.
 */
@Composable
fun Modifier.glassCard(
    shape: Shape = Corners.radius18,
    hero: Boolean = false,
    fill: Color = IntervalTheme.palette.glass,
): Modifier {
    val palette = IntervalTheme.palette
    val lit = hero && palette.glow.alpha > 0f
    val edge = remember(palette, lit) {
        if (lit) {
            Brush.linearGradient(
                0f to palette.edge,
                1f to palette.glow.copy(alpha = HERO_EDGE_ALPHA),
                start = Offset(0f, Float.POSITIVE_INFINITY),
                end = Offset(Float.POSITIVE_INFINITY, 0f),
            )
        } else {
            Brush.verticalGradient(listOf(palette.edge, palette.edge))
        }
    }
    return clip(shape)
        .background(fill)
        .then(if (lit) Modifier.ambientGlow(palette.glow, HERO_GLOW_REACH) else Modifier)
        .border(Sizes.hairline, edge, shape)
}

/**
 * A soft light of [color] in the top end corner, fading out over [reach] of the width: behind a tab's cards, and
 * inside a hero card. Draws nothing for a colour with no alpha, which is the light theme's.
 */
fun Modifier.ambientGlow(color: Color, reach: Float = PAGE_GLOW_REACH): Modifier =
    if (color.alpha == 0f) {
        this
    } else {
        drawWithCache {
            val corner = Offset(size.width, 0f)
            val brush = Brush.radialGradient(
                0f to color,
                GLOW_KNEE to color.copy(alpha = color.alpha * GLOW_KNEE_SHARE),
                1f to Color.Transparent,
                center = corner,
                radius = size.width * reach,
            )
            onDrawBehind { drawRect(brush) }
        }
    }

/**
 * The fill of a raised button: [color] lit from above, paler at the top and deeper at the foot, with a thin
 * catch of light along its upper edge. Inside a clip to [shape], which is the caller's.
 */
fun Modifier.glossyFill(color: Color, shape: Shape): Modifier =
    background(
        Brush.verticalGradient(
            0f to lerp(color, Color.White, GLOSS_LIFT),
            GLOSS_MID to color,
            1f to lerp(color, GlossShade, GLOSS_DROP),
        ),
    ).border(
        Sizes.hairline,
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = color.alpha * GLOSS_HIGHLIGHT),
            GLOSS_MID to Color.Transparent,
        ),
        shape,
    )

/** What a gloss deepens towards at its foot: a burnt amber rather than black, so gold stays gold. */
private val GlossShade = Color(0xFF7A2E00)

private const val GLOSS_LIFT = 0.3f
private const val GLOSS_DROP = 0.2f
private const val GLOSS_MID = 0.5f
private const val GLOSS_HIGHLIGHT = 0.45f

/** A page's glow reaches most of the way across it. */
private const val PAGE_GLOW_REACH = 0.95f

/** A hero card's glow keeps to its corner. */
private const val HERO_GLOW_REACH = 0.7f
private const val HERO_EDGE_ALPHA = 0.25f

/** Where a glow has fallen to [GLOW_KNEE_SHARE] of itself, so it fades as light does rather than in a line. */
private const val GLOW_KNEE = 0.45f
private const val GLOW_KNEE_SHARE = 0.4f
