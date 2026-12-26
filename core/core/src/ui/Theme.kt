package dev.justinsmith.interval.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import dev.justinsmith.core.resources.Res
import dev.justinsmith.core.resources.barlow_condensed_extrabold
import dev.justinsmith.core.resources.barlow_condensed_semibold
import dev.justinsmith.core.resources.barlow_regular
import dev.justinsmith.core.resources.barlow_semibold
import dev.justinsmith.interval.platform.HeartRateZone
import org.jetbrains.compose.resources.Font

/** Five heart-rate training zone colours, tuned for contrast on either dark or light grounds. */
@Immutable
data class HeartZoneColors(
    val zone1: Color,
    val zone2: Color,
    val zone3: Color,
    val zone4: Color,
    val zone5: Color,
) {
    fun of(zone: HeartRateZone): Color = when (zone) {
        HeartRateZone.Zone1 -> zone1
        HeartRateZone.Zone2 -> zone2
        HeartRateZone.Zone3 -> zone3
        HeartRateZone.Zone4 -> zone4
        HeartRateZone.Zone5 -> zone5
    }
}

private val darkHeartZones = HeartZoneColors(
    zone1 = Color(0xFF7FA3D1),
    zone2 = Color(0xFF2FD3A0),
    zone3 = Color(0xFFF2A81D),
    zone4 = Color(0xFFFF7A43),
    zone5 = Color(0xFFFF4365),
)

private val lightHeartZones = HeartZoneColors(
    zone1 = Color(0xFF3E6396),
    zone2 = Color(0xFF0A6E55),
    zone3 = Color(0xFF9E6304),
    zone4 = Color(0xFFC44219),
    zone5 = Color(0xFFB81D3D),
)

/** Surfaces and text for the setup screen; light and dark variants. */
@Immutable
data class IntervalPalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val text: Color,
    val textDim: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    /** Irreversible actions (Delete, Discard, Clear, Stop) and validation errors, >= 4.5:1 on every ground. */
    val danger: Color,
    val onDanger: Color,
    /**
     * The phases as Setup draws them: field stripes, values on their tints, History marks. Light
     * mode deepens work and rest so they read on white; dark mode uses the workout's own
     * [PhaseColors], which are tuned for the pine ground.
     */
    val prepMark: Color,
    val workMark: Color,
    val restMark: Color,
    /** A day of a sport, wherever a kind of training is marked by its colour: a blue no phase and no accent is near. */
    val sportMark: Color,
    /**
     * The Get ready value on its tint. Amber is too light to read on a pale tint, so light mode
     * darkens it; dark mode uses [prepMark] itself.
     */
    val onPrepTint: Color,
    /** Heart-rate training zone colours on setup and detail surfaces. */
    val heartZones: HeartZoneColors = darkHeartZones,
    /**
     * The accent as a control's fill (a primary button, Start, the selected tab, a day done): brighter than
     * [accent] where [accent] is deepened to read as text and marks on a pale ground. Labelled by [onFill].
     */
    val accentFill: Color = accent,
    /**
     * A card's fill. The dark theme's is glass: [surface] let through a little, so the page's lanes and its
     * [glow] show under it. Light keeps [surface] itself. A sheet, a dialog or a menu stays on [surface], opaque.
     */
    val glass: Color = surface,
    /** A card's hairline edge: in dark a thin catch of light round the glass, in light the [line]. */
    val edge: Color = line,
    /** The fill of a choice not picked, pressed into the page: in dark a breath of white, in light [surfaceVariant]. */
    val recess: Color = surfaceVariant,
    /** The edge of a choice not picked: in dark the glass's catch of light, in light none, its fill's own colour. */
    val recessEdge: Color = recess,
    /** The warm light in a tab's top corner and behind a hero card ([ambientGlow]). Nothing in light. */
    val glow: Color = Color.Transparent,
) {
    /** [color] as a fill: the accent becomes [accentFill], any other colour (a phase's mark) stays itself. */
    fun fillOf(color: Color): Color = if (color == accent) accentFill else color

    /** The label on [fill]: ink or white, whichever reads better, as [WorkoutColors.onFill] picks on the workout. */
    fun onFill(fill: Color): Color {
        val lum = fill.luminance()
        val inkContrast = (lum + CONTRAST_OFFSET) / (PhaseColors.ink.luminance() + CONTRAST_OFFSET)
        val whiteContrast = (1f + CONTRAST_OFFSET) / (lum + CONTRAST_OFFSET)
        return if (inkContrast >= whiteContrast) PhaseColors.ink else Color.White
    }

    /**
     * The fill of anything selected (a preset card, a chip, a reminder's time): a wash of [accentFill]. Light mode
     * takes a deeper one, since a tenth of gold on white is the page's own beige and the selection would vanish.
     */
    val accentTint: Color
        get() = lerp(
            surface,
            accentFill,
            if (background.luminance() <
                DARK_LUMINANCE
            ) {
                TINT_STRENGTH
            } else {
                LIGHT_ACCENT_TINT
            },
        )

    /**
     * Rest on a timeline: a deeper wash of [accent] than [accentTint], so it still shows on a
     * selected preset card. Work is [accent] itself; the two differ in lightness, not hue.
     */
    val timelineRest: Color get() = lerp(surface, accent, TIMELINE_REST_STRENGTH)

    /**
     * A pale wash of [color] over [surface]: the fill behind a value shown in its phase colour, and
     * the selected state of anything accent-coloured. One recipe, so every tint sits the same depth.
     */
    fun tint(color: Color): Color = lerp(surface, color, TINT_STRENGTH)

    /**
     * The lanes behind a Setup tab: their lines sit between the page and a [line], quieter than
     * either border, so the artwork never competes with the text drawn over it.
     */
    val laneLine: Color get() = lerp(background, line, LANE_LINE_STRENGTH)

    /** Every other lane's fill: a whisper of [surface] over the page. */
    val laneFill: Color get() = lerp(background, surface, LANE_FILL_STRENGTH)

    /** Recessed track behind a [SegmentedPicker]: darker than the selected pill in both themes. */
    val segmentTrack: Color get() = if (background.luminance() < DARK_LUMINANCE) surface else surfaceVariant

    /** Raised pill of the selected option in a [SegmentedPicker]: lighter than [segmentTrack] in both themes. */
    val segmentSelected: Color get() = if (background.luminance() < DARK_LUMINANCE) surfaceVariant else surface

    /** The edge of that pill: the accent in the dark, where the pill is only a shade off its track. */
    val segmentEdge: Color get() = if (background.luminance() < DARK_LUMINANCE) accent else line

    private companion object {
        const val TINT_STRENGTH = 0.1f
        const val LIGHT_ACCENT_TINT = 0.22f
        const val LANE_LINE_STRENGTH = 0.45f
        const val TIMELINE_REST_STRENGTH = 0.24f
        const val DARK_LUMINANCE = 0.5f

        /** WCAG's flare term in a contrast ratio. */
        const val CONTRAST_OFFSET = 0.05f
    }
}

/**
 * The workout's colours (the timer, its summary, an EMOM), following the theme. The phase colour is
 * the ring, the edge band, the phase word and the primary control, so it still reads from across a
 * room without flooding the screen. Dark is [PhaseColors]' pine Track & Chalk; light keeps the
 * page's ground and deepens the phases, as Setup's marks do.
 */
@Immutable
data class WorkoutColors(
    val prep: Color,
    val work: Color,
    val rest: Color,
    /** The longer rest between two sets, told apart from a round's rest. */
    val setRest: Color,
    val done: Color,
    /** The ring and band while paused. A paused primary control fills with [onGround] instead. */
    val paused: Color,
    /** The workout screen's background. */
    val ground: Color,
    /** Fill of the secondary controls (End, Skip, Back, +10s, Repeat), stat tiles, and the ring's track. */
    val control: Color,
    /** Upcoming round dots. */
    val upcoming: Color,
    /** Clock, status, finished round dots, and the labels on [control]. */
    val onGround: Color,
    /** Next up, the resting tap hint, and the phase word while paused. */
    val onGroundDim: Color,
    /** The lanes round the ring: their lines, and every other lane's fill. */
    val laneLine: Color,
    val laneFill: Color,
    /** Heart-rate training zone colours on the workout ground. */
    val heartZones: HeartZoneColors = darkHeartZones,
) {
    /**
     * The label on a phase-coloured or [onGround] fill: ink or white, whichever reads better. Worked
     * out from the fill, since fills crossfade between phases and light mode's are dark.
     */
    fun onFill(fill: Color): Color {
        val lum = fill.luminance()
        val inkContrast = (lum + CONTRAST_OFFSET) / (PhaseColors.ink.luminance() + CONTRAST_OFFSET)
        val whiteContrast = (1f + CONTRAST_OFFSET) / (lum + CONTRAST_OFFSET)
        return if (inkContrast >= whiteContrast) PhaseColors.ink else Color.White
    }

    private companion object {
        /** WCAG's flare term in a contrast ratio. */
        const val CONTRAST_OFFSET = 0.05f
    }
}

/**
 * Track & Chalk after dark: the workout's fixed colours, the phases as [darkWorkoutColors] has them. The splash and
 * the sheet scrim use them in either theme.
 */
object PhaseColors {
    /** Get ready: a warm amber, apart from the gold of [done] and the accent. */
    val prep = Color(0xFFF58A3D)

    /** Work: the clay of the track. */
    val work = Color(0xFFF0583A)

    /** Rest: the infield's green. */
    val rest = Color(0xFF34C785)
    val setRest = Color(0xFFB18CFF)

    /** Done, and the dark theme's accent: varsity gold. */
    val done = Color(0xFFE5A910)

    /** The ring and band while paused. Too dark for [ink], so a paused primary control fills with [onGround]. */
    val paused = Color(0xFF6B8278)

    /** The workout screen's background: the pine of the infield after dark. */
    val ground = Color(0xFF0D1814)

    /** Fill of the secondary controls (End, Skip, Back, +10s, Repeat), stat tiles, and the ring's track. */
    val control = Color(0xFF15241E)

    /** Upcoming round dots. */
    val upcoming = Color(0xFF1E332B)

    /** Clock, status, finished round dots, and the labels on [control]: chalk. */
    val onGround = Color(0xFFF7F3E9)

    /** Next up, the resting tap hint, and the phase word while paused. */
    val onGroundDim = Color(0xFF93AB9F)

    /** Label on a bright fill; [WorkoutColors.onFill] picks it or white. */
    val ink = Color(0xFF0D1814)

    /** The lanes round the ring: their lines, and every other lane's fill, a whisper of [control] over the ground. */
    val laneLine = lerp(control, upcoming, WORKOUT_LANE_LINE_STRENGTH)
    val laneFill = lerp(ground, control, LANE_FILL_STRENGTH)
}

/**
 * Track & Chalk by day: chalk for the page, pine ink for the words, and the gold, clay, green and amber of
 * [PhaseColors] deepened so they read on it. The deep gold is for text and marks; the bright one fills.
 */
private object Chalk {
    val ground = Color(0xFFFAF6EE)
    val raised = Color(0xFFEFE9DC)
    val line = Color(0xFFD9D0BE)
    val ink = Color(0xFF13221B)
    val inkDim = Color(0xFF5C6D64)
    val gold = Color(0xFF8A5F00)
    val clay = Color(0xFFC93B1B)
    val infield = Color(0xFF157A52)
    val amber = Color(0xFF9A5500)
}

/**
 * The dark theme's own ground: forest obsidian, a shade under [PhaseColors]' pine, which the splash, the widget
 * and the icons keep, and a brighter gold to light it.
 */
private object Obsidian {
    val ground = Color(0xFF0B110E)
    val raised = Color(0xFF141D19)
    val recess = Color(0xFF1D2823)
    val line = Color(0xFF28342E)
    val gold = Color(0xFFF5B400)
}

internal val lightPalette = IntervalPalette(
    background = Chalk.ground,
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Chalk.raised,
    text = Chalk.ink,
    textDim = Chalk.inkDim,
    line = Chalk.line,
    accent = Chalk.gold,
    accentFill = PhaseColors.done,
    onAccent = Color.White,
    danger = Color(0xFFB5301A),
    onDanger = Color.White,
    prepMark = PhaseColors.prep,
    workMark = Chalk.clay,
    restMark = Chalk.infield,
    sportMark = Color(0xFF35658C),
    onPrepTint = Chalk.amber,
    heartZones = lightHeartZones,
)

/** The workout's pine ground carried onto Setup, with its bright phase colours and the gold for the accent. */
internal val darkPalette = IntervalPalette(
    background = Obsidian.ground,
    surface = Obsidian.raised,
    surfaceVariant = Obsidian.recess,
    text = PhaseColors.onGround,
    textDim = PhaseColors.onGroundDim,
    line = Obsidian.line,
    accent = Obsidian.gold,
    onAccent = PhaseColors.ink,
    // Brighter than the work mark, so a Delete reads on every pine ground.
    danger = Color(0xFFFF6A4A),
    onDanger = PhaseColors.ink,
    prepMark = PhaseColors.prep,
    workMark = PhaseColors.work,
    restMark = PhaseColors.rest,
    sportMark = Color(0xFF7DB4E0),
    onPrepTint = PhaseColors.prep,
    glass = Obsidian.raised.copy(alpha = GLASS_ALPHA),
    edge = Color.White.copy(alpha = GLASS_EDGE_ALPHA),
    recess = Color.White.copy(alpha = RECESS_ALPHA),
    recessEdge = Color.White.copy(alpha = GLASS_EDGE_ALPHA),
    glow = Obsidian.gold.copy(alpha = GLOW_ALPHA),
)

internal val darkWorkoutColors = WorkoutColors(
    prep = PhaseColors.prep,
    work = PhaseColors.work,
    rest = PhaseColors.rest,
    setRest = PhaseColors.setRest,
    done = Obsidian.gold,
    paused = PhaseColors.paused,
    ground = Obsidian.ground,
    control = Obsidian.raised,
    upcoming = Obsidian.recess,
    onGround = PhaseColors.onGround,
    onGroundDim = PhaseColors.onGroundDim,
    laneLine = lerp(Obsidian.raised, Obsidian.recess, WORKOUT_LANE_LINE_STRENGTH),
    laneFill = lerp(Obsidian.ground, Obsidian.raised, LANE_FILL_STRENGTH),
)

/**
 * The light page under the workout, with the phases deepened past Setup's marks: the phase word is
 * text on the ground, and white labels the primary control filled with each.
 */
internal val lightWorkoutColors = WorkoutColors(
    prep = Color(0xFF8F5200),
    work = Color(0xFFC0361A),
    rest = lightPalette.restMark,
    setRest = Color(0xFF6A3FC8),
    done = lightPalette.accent,
    paused = lightPalette.textDim,
    ground = lightPalette.background,
    control = lightPalette.surfaceVariant,
    upcoming = lightPalette.line,
    onGround = lightPalette.text,
    onGroundDim = lightPalette.textDim,
    laneLine = lightPalette.laneLine,
    laneFill = lightPalette.laneFill,
    heartZones = lightHeartZones,
)

/**
 * The app's text styles, named after the design system's type tokens. Barlow Condensed for numbers
 * and headings, Barlow for sentences. Eleven roles; every style is built from the theme's `bodyLarge`,
 * so it keeps the line height and tracking unstyled text gets.
 */
@Immutable
data class IntervalType(
    /** The workout countdown; callers size it to the window with `copy(fontSize, lineHeight)`. */
    val clock: TextStyle,
    /** The biggest value on a screen: the Timer's total, the edit sheet's value, Done. */
    val display: TextStyle,
    /** Screen titles: "Timer", "Presets". */
    val title: TextStyle,
    /** A big number with a label: the phase word, summary and week stats, value pills, preset totals. */
    val stat: TextStyle,
    /** A value in a row or on a big button: stepper values, History totals, Start workout, Pause. */
    val value: TextStyle,
    /** Workout control labels and small values: Skip, Back, +10s, a chip's total, the − + × glyphs. */
    val control: TextStyle,
    /** Section titles and lines under a big value: "Presets", "workouts", next up, the Done summary. */
    val section: TextStyle,
    /** Names, list-row titles, button labels and group labels: Barlow SemiBold at body size. */
    val label: TextStyle,
    val body: TextStyle,
    /** Hints, dates and descriptions. */
    val meta: TextStyle,
    /** A small label over a value: "Total", "This week", tab labels. */
    val caption: TextStyle,
)

private fun intervalType(body: TextStyle, condensed: FontFamily): IntervalType {
    fun numerals(size: TextUnit) = body.copy(fontFamily = condensed, fontWeight = FontWeight.ExtraBold, fontSize = size)
    fun heading(size: TextUnit) = body.copy(fontFamily = condensed, fontWeight = FontWeight.SemiBold, fontSize = size)
    return IntervalType(
        clock = numerals(240.sp).copy(lineHeight = 240.sp),
        display = numerals(96.sp).copy(lineHeight = 96.sp, letterSpacing = (-1).sp),
        title = numerals(36.sp).copy(lineHeight = 40.sp),
        stat = numerals(40.sp).copy(lineHeight = 40.sp),
        value = numerals(26.sp).copy(lineHeight = 28.sp),
        control = numerals(22.sp),
        section = heading(20.sp),
        label = body.copy(fontWeight = FontWeight.SemiBold),
        body = body,
        meta = body.copy(fontSize = 14.sp),
        caption = body.copy(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
    )
}

private val LocalIntervalPalette = staticCompositionLocalOf { lightPalette }
private val LocalWorkoutColors = staticCompositionLocalOf { lightWorkoutColors }
private val LocalIntervalType = staticCompositionLocalOf<IntervalType> {
    error("IntervalType is provided by IntervalTheme")
}

/** The app's single theme entry point: Barlow for text, Barlow Condensed for numbers and headings. */
@Composable
fun IntervalTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) darkPalette else lightPalette
    val workout = if (darkTheme) darkWorkoutColors else lightWorkoutColors
    val barlow = FontFamily(
        Font(Res.font.barlow_regular, FontWeight.Normal),
        Font(Res.font.barlow_semibold, FontWeight.SemiBold),
    )
    val condensed = FontFamily(
        Font(Res.font.barlow_condensed_semibold, FontWeight.SemiBold),
        Font(Res.font.barlow_condensed_extrabold, FontWeight.ExtraBold),
    )
    // Built once per theme and font set, not on every recomposition. The families compare equal from
    // one composition to the next (Font is cached), so they can key what is built from them.
    val colors = remember(darkTheme) {
        val base = if (darkTheme) {
            darkColorScheme(primary = palette.accent, onPrimary = palette.onAccent)
        } else {
            lightColorScheme(primary = palette.accent, onPrimary = palette.onAccent)
        }
        base.copy(
            background = palette.background,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.textDim,
            outline = palette.line,
            error = palette.danger,
            onError = palette.onDanger,
        )
    }
    val typography = remember(barlow) {
        Typography().let { t ->
            t.copy(
                bodyLarge = t.bodyLarge.copy(fontFamily = barlow),
                bodyMedium = t.bodyMedium.copy(fontFamily = barlow),
                bodySmall = t.bodySmall.copy(fontFamily = barlow),
                labelLarge = t.labelLarge.copy(fontFamily = barlow),
                labelMedium = t.labelMedium.copy(fontFamily = barlow),
                labelSmall = t.labelSmall.copy(fontFamily = barlow),
                titleMedium = t.titleMedium.copy(fontFamily = barlow),
            )
        }
    }
    val type = remember(typography, condensed) { intervalType(typography.bodyLarge, condensed) }
    CompositionLocalProvider(
        LocalIntervalPalette provides palette,
        LocalWorkoutColors provides workout,
        LocalIntervalType provides type,
    ) {
        // MaterialTheme provides bodyLarge as the default text style, so unstyled Text is Barlow too.
        MaterialTheme(colorScheme = colors, typography = typography, content = content)
    }
}

/** Theme accessors, mirroring `MaterialTheme.colorScheme`. */
object IntervalTheme {
    val palette: IntervalPalette
        @Composable @ReadOnlyComposable
        get() = LocalIntervalPalette.current

    /** The workout's colours: the timer, its summary, an EMOM. */
    val workout: WorkoutColors
        @Composable @ReadOnlyComposable
        get() = LocalWorkoutColors.current

    val type: IntervalType
        @Composable @ReadOnlyComposable
        get() = LocalIntervalType.current
}

/** How much of a dark card's fill is its own: the rest is the page under it. */
private const val GLASS_ALPHA = 0.72f

/** The catch of light along a dark card's edge. */
private const val GLASS_EDGE_ALPHA = 0.08f

/** A dark choice not picked: white, barely. */
private const val RECESS_ALPHA = 0.05f

/** The gold in a dark tab's top corner at its warmest. */
private const val GLOW_ALPHA = 0.14f

/** How far the lanes' fill leans from the page towards a card, in every palette. */
private const val LANE_FILL_STRENGTH = 0.30f

/** How far the dark workout's inner track ring steps above [PhaseColors.control] before fading outward. */
private const val WORKOUT_LANE_LINE_STRENGTH = 0.35f
