package dev.justinsmith.interval.welcome

import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale

// What the welcome's three illustrations draw (WelcomeIllustrations.kt has what moves them): each picture's
// cache, built once a size, and its measures, in a 320 by 180 viewport's own units.

// The week.

internal fun CacheDrawScope.weekRing(settled: () -> Float): DrawResult {
    val panel = parse(PANEL)
    val lanes = parse(WEEK_LANES)
    val stripRule = parse(WEEK_STRIP_RULE)
    val segments = WeekSegments.map(::parse)
    val blocks = WeekBlocks.map(::parse)
    val lead = parse(WEEK_LEAD)
    val hub = parse(WEEK_HUB).apply { fillType = PathFillType.EvenOdd }
    val hairline = Stroke(1f)
    val outline = Stroke(OUTLINE_WIDTH, join = StrokeJoin.Round)
    val leadStroke = Stroke(1f, join = StrokeJoin.Round)
    return onDrawBehind {
        val at = settled()
        inViewport {
            drawPanel(panel, hairline)
            drawPath(lanes, PineLine, style = hairline)
            drawPath(stripRule, PineLine, style = hairline)
            for (day in segments.indices) {
                // A day after the last, each over a stretch of its own: its segment out from the ring's middle,
                // its block with it.
                val from = day * DAY_STAGGER
                val there = stretch(at, from, from + DAY_STRETCH)
                if (there <= 0f) continue
                val ink = WeekInks[day]
                val style = if (ink == Chalk) outline else null
                scale(DAY_FROM_SCALE + (1f - DAY_FROM_SCALE) * there, RingCentre) {
                    drawDay(segments[day], ink, there, style)
                }
                drawDay(blocks[day], ink, there, style)
            }
            val round = stretch(at, HAND_FROM, 1f)
            drawPath(lead, Sage, alpha = round, style = leadStroke)
            // The hand, from straight up round to today.
            rotate(HAND_UP_DEGREES + (HAND_TODAY_DEGREES - HAND_UP_DEGREES) * round, RingCentre) {
                drawLine(Chalk, HandFrom, HandTo, HAND_WIDTH, StrokeCap.Round)
            }
            drawPath(hub, Chalk)
        }
    }
}

/** A day's shape, filled, or outlined when it has an [outline] (a sport's day). */
private fun DrawScope.drawDay(path: Path, ink: Color, alpha: Float, outline: Stroke?) {
    if (outline != null) drawPath(path, ink, alpha, outline) else drawPath(path, ink, alpha)
}

// The intervals.

internal fun CacheDrawScope.intervals(phase: () -> Float): DrawResult {
    val panel = parse(PANEL)
    val lane = parse(INTERVALS_LANE)
    val ticks = parse(EMOM_TICKS)
    val minutes = parse(EMOM_MINUTES)
    val capTrack = parse(CAP_TRACK)
    val arrow = parse(PLAYHEAD_ARROW)
    val hairline = Stroke(1f)
    val minuteStroke = Stroke(OUTLINE_WIDTH)
    val blockCorner = CornerRadius(BLOCK_CORNER)
    val pipCorner = CornerRadius(PIP_CORNER)
    return onDrawBehind {
        // At rest the playhead stands where the drawable had it; a turn takes it from there off the end and round.
        val x = TRACK_START + (TRACK_END - TRACK_START) * ((PLAYHEAD_REST + phase()) % 1f)
        inViewport {
            drawPanel(panel, hairline)
            drawPath(lane, PineLane)
            // Work and rest: a get-ready, five rounds, done. Each lit once the playhead has reached it.
            drawBlock(PREP_START, PREP_WIDTH, LOW_TOP, Amber, x, blockCorner)
            repeat(ROUNDS) { round ->
                val start = ROUND_START + round * ROUND_STEP
                drawBlock(start, WORK_WIDTH, WORK_TOP, Clay, x, blockCorner)
                drawBlock(start + REST_AFTER, REST_WIDTH, LOW_TOP, Green, x, blockCorner)
            }
            drawBlock(DONE_START, DONE_WIDTH, LOW_TOP, Gold, x, blockCorner)
            // The EMOM: a pip a minute, lit as its minute begins.
            drawPath(ticks, PineLine, style = hairline)
            repeat(EMOM_PIPS) { minute ->
                val start = PIP_START + minute * MINUTE_STEP
                drawRoundRect(Gold, Offset(start, PIP_TOP), PipSize, pipCorner, alpha = litAt(start, x))
            }
            drawPath(minutes, Chalk, style = minuteStroke)
            // The time cap: filled as far as the playhead, a round's dot over it as each is passed.
            drawPath(capTrack, PineFill)
            clipRect(TRACK_START, CAP_TOP, x, CAP_TOP + CAP_HEIGHT) { drawPath(capTrack, Clay) }
            CapRounds.forEach { round -> if (round <= x) drawCircle(Chalk, CAP_DOT, Offset(round, CAP_DOT_Y)) }
            drawLine(
                Chalk,
                Offset(TRACK_END, CAP_END_TOP),
                Offset(TRACK_END, CAP_END_FOOT),
                CAP_END_WIDTH,
                StrokeCap.Round,
            )
            // The playhead.
            drawLine(Sage, Offset(x, PLAYHEAD_TOP), Offset(x, PLAYHEAD_FOOT), 1f)
            drawPathAt(arrow, Sage, x)
        }
    }
}

/** A block of the workout at [start], lit once the playhead ([x]) has reached it and dim before. */
private fun DrawScope.drawBlock(start: Float, width: Float, top: Float, color: Color, x: Float, corner: CornerRadius) {
    drawRoundRect(color, Offset(start, top), Size(width, BLOCK_FOOT - top), corner, alpha = litAt(start, x))
}

private fun litAt(start: Float, playhead: Float): Float = if (start <= playhead) 1f else UNLIT_ALPHA

/** [path], drawn about x = 0, moved along to [x]. */
private fun DrawScope.drawPathAt(path: Path, color: Color, x: Float) {
    drawContext.transform.translate(x, 0f)
    drawPath(path, color)
    drawContext.transform.translate(-x, 0f)
}

// The telemetry.

internal fun CacheDrawScope.telemetry(phase: () -> Float): DrawResult {
    val panel = parse(PANEL)
    val grid = parse(CHART_GRID)
    val heart = parse(CHART_HEART)
    val device = parse(DEVICE)
    val shield = parse(DEVICE_SHIELD)
    val check = parse(DEVICE_CHECK)
    val trace = Path()
    val hairline = Stroke(1f)
    val headRing = Stroke(HEAD_RING_WIDTH)
    val traceStroke = Stroke(TRACE_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val deviceStroke = Stroke(DEVICE_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val checkStroke = Stroke(CHECK_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val zoneCorner = CornerRadius(ZONE_CORNER)
    val chart = Rect(CHART_START, CHART_TOP, CHART_END, CHART_FOOT)
    return onDrawBehind {
        // The work intervals and the trace over them slide one whole interval to the start each turn, so the
        // turn's end is its beginning.
        val slid = phase() * INTERVAL_STEP
        inViewport {
            drawPanel(panel, hairline)
            clipRect(chart.left, chart.top, chart.right, chart.bottom) {
                var start = CHART_START - slid
                while (start < CHART_END) {
                    drawRect(PineLane, Offset(start, CHART_TOP), Size(WORK_SPAN, CHART_FOOT - CHART_TOP))
                    start += INTERVAL_STEP
                }
            }
            drawPath(grid, PineLine, style = hairline)
            ZoneInks.forEachIndexed { zone, ink ->
                drawRoundRect(ink, Offset(ZONE_X, ZONE_TOP + zone * ZONE_STEP), ZoneSize, zoneCorner)
            }
            trace.rewind()
            trace.moveTo(CHART_START, heartAt(CHART_START, slid))
            var x = CHART_START + TRACE_SAMPLE
            while (x < TRACE_END) {
                trace.lineTo(x, heartAt(x, slid))
                x += TRACE_SAMPLE
            }
            val head = Offset(TRACE_END, heartAt(TRACE_END, slid))
            trace.lineTo(head.x, head.y)
            drawPath(trace, Chalk, style = traceStroke)
            // The reading now, at the trace's head: a ring round a dot, in the zone it is in.
            drawCircle(ZoneInks[1], HEAD_RING, head, style = headRing)
            drawCircle(ZoneInks[1], HEAD_DOT, head)
            drawPath(heart, ZoneInks[0])
            drawPath(device, Sage, style = deviceStroke)
            drawPath(shield, Gold)
            drawPath(check, Pine, style = checkStroke)
        }
    }
}

/**
 * The heart rate at [x] of the chart, with the intervals slid [slid] to the start: up through each work interval
 * and part of the way back down through the rest after it, on a climb across the chart as a workout's is.
 */
private fun heartAt(x: Float, slid: Float): Float {
    val into = (x - CHART_START + slid) % INTERVAL_STEP
    val effort = if (into < WORK_SPAN) {
        ease(into / WORK_SPAN)
    } else {
        1f - ease((into - WORK_SPAN) / (INTERVAL_STEP - WORK_SPAN))
    }
    val climb = (x - CHART_START) / (TRACE_END - CHART_START)
    return TRACE_LOW - climb * TRACE_CLIMB - effort * TRACE_SWING
}

/** Smoothstep: a heart neither starts nor stops climbing at once. */
private fun ease(t: Float): Float = t * t * (SMOOTH_THREE - SMOOTH_TWO * t)

private const val SMOOTH_THREE = 3f
private const val SMOOTH_TWO = 2f

// The viewport, the art's colours (the intro's and the workout's, fixed whatever the theme) and each picture's
// measures, all in the viewport's units.

internal const val VIEW_WIDTH = 320f
internal const val VIEW_HEIGHT = 180f

internal val Pine = Color(0xFF0D1814)
private val PineLane = Color(0xFF15241E)
private val PineFill = Color(0xFF1E332B)
internal val PineLine = Color(0xFF2A453A)
private val Sage = Color(0xFF93AB9F)
private val Chalk = Color(0xFFF7F3E9)
private val Gold = Color(0xFFE5A910)
private val Clay = Color(0xFFF0583A)
private val Amber = Color(0xFFF58A3D)
private val Green = Color(0xFF34C785)

/** The heart's zones, hardest first, as the chart stacks them from its top. */
private val ZoneInks =
    listOf(Color(0xFFFF4365), Color(0xFFFF7A43), Color(0xFFF2A81D), Color(0xFF2FD3A0), Color(0xFF7FA3D1))

private const val PANEL =
    "M16.5,0.5 h287 a16,16 0 0 1 16,16 v147 a16,16 0 0 1 -16,16 h-287 a16,16 0 0 1 -16,-16 v-147 a16,16 0 0 1 16,-16 Z"

private const val OUTLINE_WIDTH = 1.5f

internal const val SETTLE_MILLIS = 1500
private const val DAY_STAGGER = 0.07f
private const val DAY_STRETCH = 0.3f
private const val DAY_FROM_SCALE = 0.9f
private const val HAND_FROM = 0.45f
private const val HAND_UP_DEGREES = -128.5f
private const val HAND_TODAY_DEGREES = 0f
private const val HAND_WIDTH = 3.5f
private val RingCentre = Offset(90f, 90f)
private val HandFrom = Offset(97f, 95.6f)
private val HandTo = Offset(113.5f, 108.7f)

private const val WEEK_LANES =
    "M24,90 a66,66 0 1 0 132,0 a66,66 0 1 0 -132,0 Z M56,90 a34,34 0 1 0 68,0 a34,34 0 1 0 -68,0 Z M90,28 V20 " +
        "M138.5,51.3 L144.7,46.4 M150.4,103.8 L158.2,105.6 M116.9,145.9 L120.4,153.1 M63.1,145.9 L59.6,153.1 " +
        "M29.6,103.8 L21.8,105.6 M41.5,51.3 L35.3,46.4"
private const val WEEK_STRIP_RULE =
    "M194,62 V68 M210,62 V68 M226,62 V68 M242,62 V68 M258,62 V68 M274,62 V68 M290,62 V68 M188,62 H296"
private const val WEEK_LEAD = "M141.6,131.2 L151,138.6 H226 V109 m-4,0 h8"
private const val WEEK_HUB =
    "M84,90 a6,6 0 1 0 12,0 a6,6 0 1 0 -12,0 Z M87.7,90 a2.3,2.3 0 1 0 4.6,0 a2.3,2.3 0 1 0 -4.6,0 Z"

/** Monday to Sunday: strength in gold, a sport's day outlined in chalk, conditioning in clay, two days to come. */
private val WeekInks = listOf(Gold, Chalk, Clay, Chalk, Gold, PineFill, PineFill)

/** The ring's seven segments, clockwise from the top, a day each. */
private val WeekSegments = listOf(
    "M92.5,34.1 A56,56 0 0 1 132.2,53.1 L123.1,61 A44,44 0 0 0 92,46 Z",
    "M135.2,58.2 A55.2,55.2 0 0 1 144.5,99.1 L134.1,97.4 A44.8,44.8 0 0 0 126.6,64.2 Z",
    "M144,104.9 A56,56 0 0 1 116.6,139.3 L110.9,128.7 A44,44 0 0 0 132.4,101.7 Z",
    "M111,141.1 A55.2,55.2 0 0 1 69,141.1 L73,131.4 A44.8,44.8 0 0 0 107,131.4 Z",
    "M63.4,139.3 A56,56 0 0 1 36,104.9 L47.6,101.7 A44,44 0 0 0 69.1,128.7 Z",
    "M34.9,100 A56,56 0 0 1 44.7,57.1 L54.4,64.2 A44,44 0 0 0 46.7,97.8 Z",
    "M47.8,53.1 A56,56 0 0 1 87.5,34.1 L88,46 A44,44 0 0 0 56.9,61 Z",
)

/** The strip's seven blocks, the same days in a row. */
private val WeekBlocks = listOf(
    "M192,78 h4 a4,4 0 0 1 4,4 v16 a4,4 0 0 1 -4,4 h-4 a4,4 0 0 1 -4,-4 v-16 a4,4 0 0 1 4,-4 Z",
    "M208.2,78.8 h3.7 a3.4,3.4 0 0 1 3.4,3.4 v15.7 a3.4,3.4 0 0 1 -3.4,3.4 h-3.7 a3.4,3.4 0 0 1 -3.4,-3.4 " +
        "v-15.7 a3.4,3.4 0 0 1 3.4,-3.4 Z",
    "M224,78 h4 a4,4 0 0 1 4,4 v16 a4,4 0 0 1 -4,4 h-4 a4,4 0 0 1 -4,-4 v-16 a4,4 0 0 1 4,-4 Z",
    "M240.2,78.8 h3.7 a3.4,3.4 0 0 1 3.4,3.4 v15.7 a3.4,3.4 0 0 1 -3.4,3.4 h-3.7 a3.4,3.4 0 0 1 -3.4,-3.4 " +
        "v-15.7 a3.4,3.4 0 0 1 3.4,-3.4 Z",
    "M256,78 h4 a4,4 0 0 1 4,4 v16 a4,4 0 0 1 -4,4 h-4 a4,4 0 0 1 -4,-4 v-16 a4,4 0 0 1 4,-4 Z",
    "M272,78 h4 a4,4 0 0 1 4,4 v16 a4,4 0 0 1 -4,4 h-4 a4,4 0 0 1 -4,-4 v-16 a4,4 0 0 1 4,-4 Z",
    "M288,78 h4 a4,4 0 0 1 4,4 v16 a4,4 0 0 1 -4,4 h-4 a4,4 0 0 1 -4,-4 v-16 a4,4 0 0 1 4,-4 Z",
)

internal const val PLAYHEAD_MILLIS = 7000
private const val PLAYHEAD_REST = 0.68f
private const val TRACK_START = 24f
private const val TRACK_END = 296f
private const val PLAYHEAD_TOP = 24f
private const val PLAYHEAD_FOOT = 154f
private const val PLAYHEAD_ARROW = "M-4,20 h8 l-4,5 Z"
private const val UNLIT_ALPHA = 0.32f

private const val INTERVALS_LANE =
    "M18,76 h284 a6,6 0 0 1 6,6 v24 a6,6 0 0 1 -6,6 h-284 a6,6 0 0 1 -6,-6 v-24 a6,6 0 0 1 6,-6 Z"
private const val BLOCK_CORNER = 2f
private const val BLOCK_FOOT = 62f
private const val WORK_TOP = 34f
private const val LOW_TOP = 50f
private const val PREP_START = 24f
private const val PREP_WIDTH = 18f
private const val ROUNDS = 5
private const val ROUND_START = 44f
private const val ROUND_STEP = 48f
private const val WORK_WIDTH = 28f
private const val REST_AFTER = 30f
private const val REST_WIDTH = 16f
private const val DONE_START = 284f
private const val DONE_WIDTH = 12f

private const val EMOM_PIPS = 8
private const val MINUTE_STEP = 34f
private const val PIP_START = 27f
private const val PIP_TOP = 90f
private const val PIP_CORNER = 1.5f
private val PipSize = Size(13f, 6f)
private const val EMOM_TICKS =
    "M24,100 H296 M32.5,96 V100 M41,94 V100 M49.5,96 V100 M66.5,96 V100 M75,94 V100 M83.5,96 V100 M100.5,96 V100 " +
        "M109,94 V100 M117.5,96 V100 M134.5,96 V100 M143,94 V100 M151.5,96 V100 M168.5,96 V100 M177,94 V100 " +
        "M185.5,96 V100 M202.5,96 V100 M211,94 V100 M219.5,96 V100 M236.5,96 V100 M245,94 V100 M253.5,96 V100 " +
        "M270.5,96 V100 M279,94 V100 M287.5,96 V100"
private const val EMOM_MINUTES =
    "M24,86 V100 M58,86 V100 M92,86 V100 M126,86 V100 M160,86 V100 M194,86 V100 M228,86 V100 M262,86 V100 " +
        "M296,86 V100"

private const val CAP_TRACK =
    "M29,132 h262 a5,5 0 0 1 5,5 v0 a5,5 0 0 1 -5,5 h-262 a5,5 0 0 1 -5,-5 v0 a5,5 0 0 1 5,-5 Z"
private const val CAP_TOP = 132f
private const val CAP_HEIGHT = 10f
private const val CAP_DOT = 2f
private const val CAP_DOT_Y = 125f
private const val CAP_END_TOP = 122f
private const val CAP_END_FOOT = 146f
private const val CAP_END_WIDTH = 2f

/** Where along the cap each round was tapped: uneven, as rounds are. */
private val CapRounds = floatArrayOf(59.4f, 97.4f, 132.8f, 173.6f, 203.5f, 247f, 281f)

internal const val TRACE_MILLIS = 2600
private const val CHART_START = 34f
private const val CHART_END = 196f
private const val CHART_TOP = 30f
private const val CHART_FOOT = 150f
private const val INTERVAL_STEP = 34f
private const val WORK_SPAN = 22f
private const val TRACE_END = 186f
private const val TRACE_SAMPLE = 2f
private const val TRACE_WIDTH = 2.5f
private const val TRACE_LOW = 136f
private const val TRACE_CLIMB = 46f
private const val TRACE_SWING = 30f
private const val HEAD_RING = 6.75f
private const val HEAD_RING_WIDTH = 1.5f
private const val HEAD_DOT = 3.5f
private const val CHART_GRID = "M34,30 H196 M34,54 H196 M34,78 H196 M34,102 H196 M34,126 H196 M34,150 H196"
private const val CHART_HEART =
    "M45,46.5 l-6.3,-6.4 a3.7,3.7 0 0 1 5.2,-5.2 l1.1,1.1 l1.1,-1.1 a3.7,3.7 0 0 1 5.2,5.2 Z"
private const val ZONE_X = 22f
private const val ZONE_TOP = 31f
private const val ZONE_STEP = 24f
private const val ZONE_CORNER = 2f
private val ZoneSize = Size(4f, 22f)

private const val DEVICE =
    "M246,32 h36 a10,10 0 0 1 10,10 v96 a10,10 0 0 1 -10,10 h-36 a10,10 0 0 1 -10,-10 v-96 a10,10 0 0 1 10,-10 Z " +
        "M257,40 H271 M198,60 H226 m-5,-4 l5,4 l-5,4"
private const val DEVICE_WIDTH = 2f
private const val DEVICE_SHIELD = "M264,68 l16,6 v13 c0,11 -6.5,19.5 -16,24 c-9.5,-4.5 -16,-13 -16,-24 v-13 Z"
private const val DEVICE_CHECK = "M256.5,89 l5.5,5.5 l9.5,-11"
private const val CHECK_WIDTH = 3f
