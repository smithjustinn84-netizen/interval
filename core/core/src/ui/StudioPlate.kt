package dev.justinsmith.interval.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** Which edge of a [StudioHeroPlate] holds the photographic subject; the opposite edge dissolves into shadow. */
enum class StudioPlateAnchor {
    /** Subject sits on the start edge; the trailing half dissolves for a figure or crest. */
    Start,

    /** Subject sits on the end edge; the leading half dissolves into the card surface. */
    End,
}

/**
 * Compact Track & Chalk studio editorial artwork band: a full-bleed dark-pine photograph with a cached horizontal
 * dissolve scrim, a dark-mode lower fade into the card surface (or framed pine plate with a hairline in light mode),
 * a tapered [tone] top accent strip, and subtle corner registration ticks. Purely decorative and hidden under
 * [isLargeText] so large typography and primary actions keep vertical room.
 */
@Composable
fun StudioHeroPlate(
    drawable: DrawableResource,
    tone: Color,
    height: Dp,
    modifier: Modifier = Modifier,
    anchor: StudioPlateAnchor = StudioPlateAnchor.End,
    dissolveBottom: Boolean = true,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    if (isLargeText()) return
    StudioPlateArt(drawable, tone, modifier.fillMaxWidth().height(height), anchor, dissolveBottom, overlay = overlay)
}

/**
 * A studio plate that says something: [title], under an [eyebrow] and over a [detail] where there are any, in chalk on
 * the photograph's dark half, its subject at the end. The words are the page's own, read aloud with [title] a
 * heading, and the plate, at least [height] tall, grows with them. With large text the photograph goes and the words
 * stay, in the card's own ink, so nothing is said by the plate alone.
 */
@Composable
fun StudioTitlePlate(
    drawable: DrawableResource,
    title: String,
    tone: Color,
    height: Dp,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    detail: String? = null,
    style: TextStyle = IntervalTheme.type.value,
    dissolveBottom: Boolean = true,
) {
    if (isLargeText()) {
        val palette = IntervalTheme.palette
        PlateWords(
            title,
            eyebrow,
            detail,
            style,
            palette.text,
            palette.textDim,
            modifier.fillMaxWidth().padding(start = Spacing.space16, end = Spacing.space16, top = Spacing.space16),
        )
        return
    }
    Box(modifier.fillMaxWidth().heightIn(min = height), contentAlignment = Alignment.CenterStart) {
        StudioPlateArt(drawable, tone, Modifier.matchParentSize(), dissolveBottom = dissolveBottom, titled = true)
        PlateWords(
            title,
            eyebrow,
            detail,
            style,
            PhaseColors.onGround,
            PhaseColors.onGroundDim,
            Modifier.fillMaxWidth(
                PLATE_WORDS_SHARE,
            ).padding(start = Spacing.space16, top = Spacing.space12, bottom = Spacing.space12),
        )
    }
}

@Composable
private fun PlateWords(
    title: String,
    eyebrow: String?,
    detail: String?,
    style: TextStyle,
    ink: Color,
    dimInk: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.space4)) {
        eyebrow?.let { Text(it, style = IntervalTheme.type.caption, color = dimInk) }
        Text(title, style = style, color = ink, modifier = Modifier.semantics { heading() })
        detail?.let { JoinedText(it, style = IntervalTheme.type.meta, color = dimInk) }
    }
}

/**
 * A studio plate's photograph and chrome, over whatever room [modifier] gives it, and [overlay] between the two. A
 * [titled] one leaves the corner its words start in unmarked.
 */
@Composable
private fun StudioPlateArt(
    drawable: DrawableResource,
    tone: Color,
    modifier: Modifier = Modifier,
    anchor: StudioPlateAnchor = StudioPlateAnchor.End,
    dissolveBottom: Boolean = true,
    titled: Boolean = false,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val palette = IntervalTheme.palette
    val dark = palette.background.luminance() < DARK_LUMINANCE
    val surface = palette.surface
    val line = palette.line
    val imageAlignment = when (anchor) {
        StudioPlateAnchor.Start -> Alignment.CenterStart
        StudioPlateAnchor.End -> Alignment.CenterEnd
    }
    Box(modifier.background(PhaseColors.ground).clearAndSetSemantics {}) {
        Image(
            painter = painterResource(drawable),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = imageAlignment,
            modifier = Modifier.fillMaxSize(),
        )
        Spacer(
            Modifier.fillMaxSize().drawWithCache {
                val sideFade = studioSideScrim(dark, surface, size.width, anchor)
                onDrawBehind { drawRect(sideFade) }
            },
        )
        overlay()
        Spacer(
            Modifier.fillMaxSize().drawWithCache {
                val stripHeight = Sizes.studioPlateAccentStrip.toPx()
                val hair = Sizes.hairline.toPx()
                val inset = Spacing.space12.toPx()
                val tick = Sizes.studioPlateCornerTick.toPx()
                val tickColor = PhaseColors.onGround.copy(alpha = CORNER_TICK_ALPHA)
                val bottomFade = if (dissolveBottom) studioBottomScrim(dark, surface, size.height) else null
                val topRibbon = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        TOP_RIBBON_FADE to tone.copy(alpha = TOP_RIBBON_ALPHA),
                        1f - TOP_RIBBON_FADE to tone.copy(alpha = TOP_RIBBON_ALPHA),
                        1f to Color.Transparent,
                    ),
                    startX = 0f,
                    endX = size.width,
                )
                onDrawBehind {
                    bottomFade?.let { drawRect(it) }
                    drawRect(topRibbon, topLeft = Offset.Zero, size = Size(size.width, stripHeight))
                    drawUpperCornerTicks(inset, tick, hair, tickColor, atStart = !titled)
                    if (!dark && dissolveBottom) {
                        val y = size.height - hair / 2f
                        drawLine(line, Offset(0f, y), Offset(size.width, y), hair)
                    }
                }
            },
        )
    }
}

/**
 * Horizontal matte vignette dissolving the negative-space half of a studio plate smoothly into the card surface
 * (dark mode) or pine frame (light mode), leaving the [anchor]-aligned subject untouched.
 */
private fun studioSideScrim(dark: Boolean, surface: Color, width: Float, anchor: StudioPlateAnchor): Brush {
    val edge = if (dark) surface else PhaseColors.ground
    val startAlpha = if (dark) DARK_SIDE_START_ALPHA else LIGHT_SIDE_START_ALPHA
    val midAlpha = if (dark) DARK_SIDE_MID_ALPHA else LIGHT_SIDE_MID_ALPHA
    val stops = when (anchor) {
        StudioPlateAnchor.End -> arrayOf(
            0f to edge.copy(alpha = startAlpha),
            SIDE_FADE_MID to edge.copy(alpha = midAlpha),
            SIDE_FADE_END to Color.Transparent,
            1f to Color.Transparent,
        )

        StudioPlateAnchor.Start -> arrayOf(
            0f to Color.Transparent,
            1f - SIDE_FADE_END to Color.Transparent,
            1f - SIDE_FADE_MID to edge.copy(alpha = midAlpha),
            1f to edge.copy(alpha = startAlpha),
        )
    }
    return Brush.horizontalGradient(colorStops = stops, startX = 0f, endX = width)
}

private fun studioBottomScrim(dark: Boolean, surface: Color, height: Float): Brush = if (dark) {
    Brush.verticalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            DARK_FADE_START to Color.Transparent,
            DARK_FADE_MID to surface.copy(alpha = DARK_FADE_MID_ALPHA),
            1f to surface,
        ),
        startY = 0f,
        endY = height,
    )
} else {
    Brush.verticalGradient(
        colorStops = arrayOf(
            0f to PhaseColors.ground.copy(alpha = LIGHT_EDGE_ALPHA),
            LIGHT_VIGNETTE_END to Color.Transparent,
            LIGHT_FOOT_START to Color.Transparent,
            1f to PhaseColors.ground.copy(alpha = LIGHT_FOOT_ALPHA),
        ),
        startY = 0f,
        endY = height,
    )
}

/** Quiet printed corner registration ticks along the upper frame of [StudioHeroPlate]. */
private fun DrawScope.drawUpperCornerTicks(inset: Float, tick: Float, stroke: Float, color: Color, atStart: Boolean) {
    val rightX = size.width - inset
    if (atStart) {
        drawLine(color, Offset(inset, inset), Offset(inset + tick, inset), stroke)
        drawLine(color, Offset(inset, inset), Offset(inset, inset + tick), stroke)
    }
    drawLine(color, Offset(rightX - tick, inset), Offset(rightX, inset), stroke)
    drawLine(color, Offset(rightX, inset), Offset(rightX, inset + tick), stroke)
}

/** How far across a [StudioTitlePlate] its words run, short of the photograph's subject. */
private const val PLATE_WORDS_SHARE = 0.62f
private const val DARK_LUMINANCE = 0.5f
private const val CORNER_TICK_ALPHA = 0.24f
private const val TOP_RIBBON_FADE = 0.12f
private const val TOP_RIBBON_ALPHA = 0.85f
private const val DARK_FADE_START = 0.52f
private const val DARK_FADE_MID = 0.84f
private const val DARK_FADE_MID_ALPHA = 0.65f
private const val DARK_SIDE_START_ALPHA = 0.62f
private const val DARK_SIDE_MID_ALPHA = 0.24f
private const val LIGHT_SIDE_START_ALPHA = 0.72f
private const val LIGHT_SIDE_MID_ALPHA = 0.28f
private const val SIDE_FADE_MID = 0.28f
private const val SIDE_FADE_END = 0.56f
private const val LIGHT_EDGE_ALPHA = 0.18f
private const val LIGHT_VIGNETTE_END = 0.28f
private const val LIGHT_FOOT_START = 0.76f
private const val LIGHT_FOOT_ALPHA = 0.28f
