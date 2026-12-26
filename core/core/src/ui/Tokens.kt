package dev.justinsmith.interval.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

// Fixed design tokens: the same in light and dark. Names mirror the Interval design system
// (`space-16` → Spacing.space16, `radius-18` → Radius.radius18, `size-stepper` → Sizes.stepper).

/** Gaps and padding: the design system's `space-*` tokens, on a 4dp grid. */
object Spacing {
    val space4 = 4.dp
    val space8 = 8.dp
    val space12 = 12.dp
    val space16 = 16.dp
    val space20 = 20.dp
    val space24 = 24.dp
    val space32 = 32.dp
}

/** Corner radii: the design system's `radius-*` tokens. Small for controls, large for cards. */
object Radius {
    /** Steppers, pills, value pills, workout pills, the options inside the theme picker. */
    val radius12 = 12.dp

    /** Cards, preset cards, the theme picker, workout controls, Start workout. */
    val radius18 = 18.dp

    /** A sheet's rounded corners, and the app's corners while a back swipe previews the page under it. */
    val radius24 = 24.dp
}

/** The [Radius] tokens as shapes, plus `radius-full`. */
object Corners {
    val radius12 = RoundedCornerShape(Radius.radius12)
    val radius18 = RoundedCornerShape(Radius.radius18)

    /** Progress ring caps, timelines, dots. */
    val full = RoundedCornerShape(50)

    /** The one track under a segmented picker's several rows, whose own segments are pills. */
    val segments = RoundedCornerShape(Radius.radius24)

    /** A bottom sheet: rounded on top only. */
    val sheet = RoundedCornerShape(topStart = Radius.radius24, topEnd = Radius.radius24)

    /** A side sheet: rounded on the edge facing the app, which flips with the layout direction. */
    val sideSheet = RoundedCornerShape(topStart = Radius.radius24, bottomStart = Radius.radius24)
}

/** Fixed dimensions: the design system's `size-*` tokens, mostly touch targets. */
object Sizes {
    /** Maximum width of the setup column. */
    val content = 460.dp

    /** Maximum width of the Timer's column (its right-hand column sideways), when the window has room. */
    val contentWide = 760.dp

    /** Narrowest column of the Presets and History grids; wider windows fit more columns. */
    val listColumn = 360.dp

    /** Maximum width of the Presets and History grids: two columns at most, so rows stay readable. */
    val listMax = 960.dp

    /** Narrowest window that gets a navigation rail instead of a bottom bar, as Material's medium width. */
    val railMinWidth = 600.dp

    /** The line between the content and the bottom navigation bar. */
    val hairline = 1.dp

    /** The glow round a raised accent button ([accentGlow]): how far it spreads, and how far it falls. */
    val raisedGlow = 14.dp
    val raisedGlowFall = 4.dp

    /**
     * Width of the fixed column on a screen laid out sideways: the Timer's total and Start, a session's clock
     * and Log set, an EMOM's controls, a summary's way out.
     */
    val setupColumnLandscape = 380.dp

    /** A workout control (Pause, End, Skip), and the wider Back and +10s beside them. */
    val control = 76.dp
    val controlSide = 84.dp

    /** A − / + stepper button. */
    val stepper = 54.dp

    /** A pill-shaped button: its narrowest, and its height (a touch target's). */
    val pillWidth = 72.dp

    /** A small number set by − and + after it, held at this width so it never moves them. */
    val goalWidth = 28.dp
    val pillHeight = 48.dp

    /** The narrowest a [Choice] of one digit gets: a thumb's target that still sets seven weights a row on a phone. */
    val choiceWidth = 44.dp

    /** A progress bar's height: a program's days done, a kind's share of the week. */
    val progressBar = 6.dp

    /** A [LapBar]: its height, and the gap between two laps. */
    val lapBar = 8.dp
    val lapGap = 2.dp

    /** The timeline waveform on a preset chip or card, and the gap between its segments. */
    val timelineMini = 16.dp
    val timelineMiniGap = 1.dp

    /** A day with no workout in the week chart. */
    val weekBarEmpty = 6.dp

    /** A day in the week chart with no time to draw: planned, missed or of a sport, a block no taller than this. */
    val weekBarMark = 20.dp

    /** The widest a bar of a chart of a few grows, and the length of dashed line in its [DashedKey]. */
    val barMaxWidth = 40.dp
    val dashedKey = 20.dp

    /** A day circle on Today's week strip, its dashed planned ring, and the quiet dot for a rest day. */
    val weekDayDot = 36.dp
    val dayDash = 3.dp
    val dayDashGap = 3.dp
    val restDot = 4.dp

    /** The status dot at the start of Today's coach banner. */
    val coachDot = 8.dp

    /** A swatch in the week chart's key. */
    val legendSwatch = 10.dp

    /** The tallest bar of All time's weekly chart. */
    val weeksChart = 96.dp

    /**
     * A summary shared as a picture (`ShareCard`): laid out at this size in a density of its own, so it is
     * 1080 by 1350 pixels wherever it is drawn, with its telemetry header strip, corner registration marks,
     * standing badge ring, heart-rate chart module, movement figure, and interactive layer pills.
     */
    val shareCardWidth = 360.dp
    val shareCardHeight = 450.dp
    val shareHeaderRule = 3.dp
    val shareCornerTick = 10.dp
    val shareWeekRing = 56.dp
    val shareWeekRingStroke = 5.5.dp
    val shareWeekRingOuterGap = 3.dp
    val shareHeartChart = 68.dp
    val shareZoneStrip = 3.dp
    val shareStatDividerHeight = 36.dp
    val shareFigureWidth = 168.dp
    val shareToggleHeight = 32.dp

    /** The workout/session heart-rate line chart height and stroke, and each zone bar's height. */
    val heartChart = 112.dp
    val heartChartStroke = 2.5.dp
    val zoneBarHeight = 8.dp
    val zoneLabelWidth = 88.dp

    /** The time at the end of a heart zone's bar, wide enough for "12:34". */
    val zoneTimeWidth = 36.dp

    /**
     * The live zone scale under the workout's ring: the widest it grows, a zone's bar and the lit one's, the
     * band the bars stand in (the trace in their place takes the same, so the ring never moves), the readout's
     * row and the dot of the zone's colour at its start.
     */
    val zoneScale = 300.dp
    val zoneScaleBar = 6.dp
    val zoneScaleBarLit = 8.dp
    val zoneScaleBand = 24.dp
    val zoneScaleReadout = 40.dp
    val zoneScaleDot = 12.dp

    /** The heart rate so far drawn live on a card, shorter than a finished workout's chart. */
    val heartTrace = 56.dp

    /** The small glyph inside a chip, such as the streak's flame. */
    val chipIcon = 16.dp

    /** One choice of a segmented picker, such as the theme's. */
    val segment = 48.dp

    /** A bottom sheet's drag handle: the area that takes the drag, round the small bar drawn in it. */
    val dragHandleWidth = 48.dp
    val dragHandleHeight = 24.dp

    /** The bar drawn in a bottom sheet's drag handle. */
    val handleWidth = 36.dp
    val handleHeight = 5.dp

    /** The narrowest a text field in a dialog or sheet gets. */
    val fieldMin = 230.dp

    /** A [ToggleRow]'s switch: the track, and the thumb inset inside it. */
    val switchWidth = 46.dp
    val switchHeight = 28.dp
    val switchThumb = 22.dp

    /** A big full-width button: Save, Repeat, Done. */
    val save = 56.dp

    /** The narrowest overflow menu. */
    val menu = 200.dp

    /** A text field, such as a preset's name. */
    val field = 52.dp

    /** The workout's progress ring: its stroke, its widest on a big window, and its dashed outer track lane. */
    val ring = 22.dp
    val ringMax = 420.dp
    val ringOuterGap = 6.dp
    val ringDash = 4.dp
    val ringDashGap = 6.dp

    /** The outer lane drawn as laps, a segment a round ([RingLaps]): its stroke, and the gap between two. */
    val ringLap = 6.dp
    val ringLapGap = 6.dp

    /**
     * The figure showing how an exercise goes, which both sides draw: on its page, tall enough to read a swing's
     * arc on a phone; as a band across a card or over the workout's ring, where the arc still reads; a still
     * of it at the end of a list row; and its ghost beside a running timer, a square a standing figure fills.
     */
    val figurePage = 250.dp
    val figureBand = 140.dp
    val figureThumbWidth = 64.dp
    val figureThumbHeight = 48.dp
    val figureGhost = 64.dp

    /**
     * An [ExerciseDemoCanvas]'s telemetry: the dashes of its plumb line and of the bell's path, that path's stroke,
     * and the stroke of the stretch the bell has just come along. The figure itself is sized by its canvas.
     */
    val demoDash = 3.dp
    val demoDashGap = 5.dp
    val demoPath = 1.5.dp
    val demoTrail = 3.dp

    /** The marker on a timeline of a rep ([PhaseTrack], Lift's figure's), and the gap between its stretches. */
    val demoMarkerWidth = 4.dp
    val demoMarkerHeight = 16.dp
    val demoStretchGap = 2.dp

    /**
     * A checkpoint on a [PhaseTrack]: the bead where two stretches meet, and how near a drag must come for the
     * marker to click onto it.
     */
    val demoNode = 6.dp
    val demoDetent = 6.dp

    /** How tall the fade at the foot of a summary's scrolling column is while more of it lies below. */
    val summaryFade = 48.dp

    /**
     * The sweeping track bend behind the Setup tabs: its apex height below the top edge, its minimum inner radius,
     * the spacing between lanes, the crisp chalk line stroke, dashed cadence segments, and staggered-start ticks.
     */
    val laneApex = 44.dp
    val laneFirst = 540.dp
    val laneStep = 34.dp
    val laneStroke = 1.dp
    val laneDash = 4.dp
    val laneDashGap = 6.dp
    val laneTick = 6.dp

    /** The quiet corner track echo balancing the foot of Setup tabs on taller viewports. */
    val laneEchoOut = 176.dp
    val laneEchoBelow = 156.dp
    val laneEchoFirst = 260.dp

    /** The workout's lanes circle the ring: the gap from the ring's edge to the first, and the step between. */
    val workoutLaneGap = 24.dp
    val workoutLaneStep = 36.dp

    /** A comet: its stroke, how long its tail trails, and how far past the column's edge it starts and ends. */
    val cometStroke = 2.5.dp
    val cometTail = 130.dp
    val cometMargin = 80.dp

    /** The quiet Setup pace glint and the dim second comet on the workout's outer lane. */
    val setupCometStroke = 2.dp
    val chaseStroke = 1.5.dp
    val chaseTail = 100.dp

    /** The band of phase colour along the workout screen's top edge (its start edge in landscape). */
    val phaseBand = 10.dp

    /** An outline: a calendar day, a selected choice, a text field. */
    val border = 1.5.dp

    /** Line icons: tabs and top-bar actions. */
    val icon = 24.dp

    /** Compact inline glyphs paired with a label inside a chip, group heading, or row. */
    val iconInline = 18.dp

    /** The heart of the sensor's pulse in a title bar, its live emitter slot, and the dot while the battery is low. */
    val sensorPulseHeart = 20.dp
    val sensorPulseEmitter = 16.dp
    val sensorPulseDot = 8.dp

    /** The dot of a heart rate's zone, beating with it, in a badge: the title bar's and a session's top bar's. */
    val heartBadgeDot = 8.dp

    /** The round hit area of an icon-only top-bar action. */
    val iconButton = 48.dp

    /** The circle drawn inside that hit area: its fill and its ripple. */
    val iconButtonVisual = 40.dp

    /** A [Burst]'s rings: the gap between them, and their stroke as they set out. */
    val burstGap = 18.dp
    val burstStroke = 14.dp

    /** A [Burst] inside a list row, such as a record's, starts from a thinner stroke. */
    val rowBurstStroke = 6.dp

    /** A [Shockwave]'s front as it sets out: a screen's or a ring's, and a row's or a figure's. */
    val shockwaveStroke = 3.dp
    val rowShockwaveStroke = 2.dp

    /** The tinted ring round an [EmptyState]'s icon. */
    val emptyIconRing = 56.dp

    /** The empty-state icon drawn inside it, a size up from [icon]. */
    val emptyIcon = 28.dp

    /** Minimum height of a list row (presets, history, settings). */
    val listRow = 64.dp

    /**
     * The widest the bottom sheet grows. Only short windows (a phone on its side) are wider and
     * centre it: tablets and desktops get the side sheet instead.
     */
    val sheet = 640.dp

    /** A side sheet's width: about a phone's, the width the sheets' content is laid out for. */
    val sideSheet = 420.dp

    /** Track & Chalk editorial plate chrome: top tapered accent ribbon and upper corner registration ticks. */
    val studioPlateAccentStrip = 2.dp
    val studioPlateCornerTick = 8.dp
}

/** The design system's `opacity-*` tokens. */
object Opacity {
    /** A disabled control: an icon action's glyph, a toggle row. */
    const val DISABLED = 0.45f

    /** A zone's bar on the live scale while the heart is in another: its own colour, faint. */
    const val ZONE_UNLIT = 0.35f

    /** A sheet's drag handle, present but quiet. */
    const val HANDLE = 0.45f

    /** A − or + glyph at the end of its range. */
    const val DISABLED_GLYPH = 0.5f

    /** The accent-coloured shadow under Start workout. */
    const val START_SHADOW = 0.35f

    /** The `ink` dim behind a dialog or sheet. */
    const val SCRIM = 0.55f

    /** A calendar day outside the month on show. */
    const val OUTSIDE_MONTH = 0.4f

    /** The lighter share of a bar: on the Lift tab's balance, the sets that only assisted a muscle. */
    const val LIGHT_SHARE = 0.4f

    /** Fine printed registration marks and grid lines on a `ShareCard`. */
    const val SHARE_GRID = 0.22f

    /** A [sheen]'s band of light at its brightest: seen, and never a glare over what it lies on. */
    const val SHEEN = 0.34f

    /** Translucent dark pine telemetry module surface on a `ShareCard`, letting its backdrop show beneath. */
    const val SHARE_TELEMETRY_PANEL = 0.78f
}

/**
 * Timings from the design system's Motion section. Three durations cover nearly everything: a
 * control answering its state ([STATE_MILLIS]), content changing in place ([CONTENT_MILLIS]) and
 * something arriving ([ENTER_MILLIS]); leaving is quicker than arriving. The easings and springs
 * live in `Motion.kt` beside the helpers that use them.
 */
object Motion {
    /** A control's colour following its state: selected, checked, enabled, the active round mark. */
    const val STATE_MILLIS = 180

    /** Content replaced in place: a value, the phase word. */
    const val CONTENT_MILLIS = 240

    /** Something arriving: a card, a dialog, a summary. */
    const val ENTER_MILLIS = 360

    /** Something leaving, which needs less ceremony. */
    const val EXIT_MILLIS = 200

    /** Pushing or popping a page. */
    const val PAGE_MILLIS = 320

    /** A pushed page slides in from this share of the width, and the page beneath drifts out by half of it. */
    const val PAGE_SLIDE_SHARE = 0.12f

    /** Settings opening beside the Timer slides in from about its own share of the window's width. */
    const val PANE_SLIDE_SHARE = 0.4f

    /** The workout rises into place from this share of the window's height below it, and drops back as far. */
    const val WORKOUT_RISE_SHARE = 0.24f

    /** A new phase word rises from this share of its height below its place. */
    const val PHASE_WORD_RISE_SHARE = 0.5f

    /** Switching tabs: the old tab fades out quickly, then the new one fades in, grown from [FADE_THROUGH_SCALE]. */
    const val FADE_THROUGH_SCALE = 0.96f

    /**
     * How long the old page or tab fades before the new one starts to come in. The two never show at
     * once, half-seen, as a plain crossfade would.
     */
    const val FADE_THROUGH_GAP_MILLIS = 90

    /** A dialog grows in from this scale. */
    const val DIALOG_SCALE = 0.96f

    /** A pressed control shrinks to this, springing back on release. */
    const val PRESS_SCALE = 0.96f

    /** How long Undo stays offered after something is removed. */
    const val UNDO_MILLIS = 5_000L

    /** A notice with nothing to act on (Saved as Tabata) stays this long. */
    const val NOTICE_MILLIS = 2_500L

    /** The gap between items in a staggered entrance, such as the summary's lines or the week chart's bars. */
    const val STAGGER_MILLIS = 50

    /** Background crossfade between phases, and into and out of pause. */
    const val PHASE_CROSSFADE_MILLIS = 350

    /** The clock's pop when a new interval starts, from [CLOCK_POP_SCALE] back to 1. */
    const val CLOCK_POP_MILLIS = 300
    const val CLOCK_POP_SCALE = 1.06f

    /** The smaller pop on each of an interval's last seconds, in step with the countdown beeps. */
    const val COUNTDOWN_POP_SCALE = 1.03f

    /**
     * The ring glides to each tick over this long, so it turns rather than steps; the ViewModel ticks
     * every 100ms. A change past [RING_SNAP_SHARE] of the ring is a new interval, which snaps.
     */
    const val RING_GLIDE_MILLIS = 160
    const val RING_SNAP_SHARE = 0.3f

    /** An EMOM's ring glides tick to tick too; its ViewModel ticks every 250ms. */
    const val EMOM_RING_GLIDE_MILLIS = 250

    /** The summary's ring draws itself closed over this long. */
    const val SUMMARY_RING_MILLIS = 900

    /** A sheen crossing a ring that has just closed ([sheenSweep]): one unhurried pass of light. */
    const val SHEEN_SWEEP_MILLIS = 800

    /** A [Burst] of rings opens from the centre to past the corners in this long, as the intro's does. */
    const val BURST_MILLIS = 540

    /** A [Shockwave] is out and spent in this long: shorter than a [Burst], which it leads. */
    const val SHOCKWAVE_MILLIS = 420

    /** A checkpoint on a rep's track lights as the marker clicks onto it, and is back to rest in this long. */
    const val DETENT_MILLIS = 320

    /** The checkpoint's bead swells to this as it lights, and the ring it sends out goes to this. */
    const val DETENT_POP_SCALE = 1.9f
    const val DETENT_RING_SCALE = 4.5f

    /**
     * Start's launch: one ring of the accent sets out from the button as the workout rises, and is spent in the
     * time the rise takes ([PAGE_MILLIS]), so the workout's ring reads as what the button sent up.
     */
    const val LAUNCH_MILLIS = PAGE_MILLIS

    /** The resume hint breathes while paused: a cycle this long, down to this alpha. */
    const val BREATH_MILLIS = 1600
    const val BREATH_MIN_ALPHA = 0.5f

    /** A tag stamping in (Record): it lands from this scale, on a spring with this much give. */
    const val STAMP_SCALE = 1.4f
    const val STAMP_DAMPING = 0.5f

    /** The ring thickens to this on each of an interval's last seconds, with the clock's pop. */
    const val COUNTDOWN_RING_SCALE = 1.35f

    /**
     * An interval's last seconds heat its dial: from this many left, or of a shorter interval this share, the
     * arc brightens and beats, softly every [URGENT_BEAT_SECONDS] and then on each of the countdown's
     * [COUNTDOWN_SECONDS], the beeps' and the clock's pops'.
     */
    const val URGENT_SECONDS = 10
    const val URGENT_SHARE = 1f / 3f
    const val URGENT_BEAT_SECONDS = 2f
    const val COUNTDOWN_SECONDS = 3

    /** A record's two beats under the thumb are this far apart. */
    const val RECORD_BEAT_GAP_MILLIS = 140L

    /** The streak's flame flares to this as the streak grows. */
    const val FLAME_POP_SCALE = 1.25f

    /** The live heart icon swells to this on each beat. */
    const val HEART_PULSE_SCALE = 1.22f

    /** The goal ring pops to this as it closes on the week's goal. */
    const val RING_CLOSE_POP_SCALE = 1.06f

    /** A Setup comet covers this much lane a second. */
    const val COMET_SPEED_DP_PER_SECOND = 150

    /** The workout's comets lap the ring in this long: the phase-coloured one, and the dim one further out. */
    const val LEAD_COMET_TURN_MILLIS = 12_000f
    const val CHASE_COMET_TURN_MILLIS = 22_000f

    /** The Setup comets stop where they are after this long without a touch or key, and run on at the next. */
    const val IDLE_MILLIS = 20_000L

    /** A held stepper starts repeating after this long… */
    const val STEPPER_HOLD_MILLIS = 420L

    /** …then steps this often. */
    const val STEPPER_REPEAT_MILLIS = 90L

    /** A page being swiped back shrinks to this, as in Android's own back preview. */
    const val BACK_PREVIEW_SCALE = 0.9f

    /** …and drifts toward the far edge by this share of its width. */
    const val BACK_PREVIEW_SHIFT = 0.05f

    /** The page beneath slides in from this share of its width, on the side being swiped from. */
    const val BACK_PREVIEW_REVEAL_SHIFT = 0.1f
}
