package dev.justinsmith.lift.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import dev.justinsmith.interval.platform.LiveHeartRateState
import dev.justinsmith.interval.ui.AccentButton
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.HeartCard
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.LocalWeightUnit
import dev.justinsmith.interval.ui.RollingText
import dev.justinsmith.interval.ui.SecondaryButton
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StatTile
import dev.justinsmith.interval.ui.fadeWhenMoreBelow
import dev.justinsmith.interval.ui.isLandscape
import dev.justinsmith.interval.ui.isLargeText
import dev.justinsmith.interval.ui.rememberRising
import dev.justinsmith.lift.domain.tonnage
import dev.justinsmith.lift.session.resources.Res
import dev.justinsmith.lift.session.resources.common_joined
import dev.justinsmith.lift.session.resources.density_start
import dev.justinsmith.lift.session.resources.next_emom
import dev.justinsmith.lift.session.resources.session_extra_set
import dev.justinsmith.lift.session.resources.session_finish
import dev.justinsmith.lift.session.resources.session_log
import dev.justinsmith.lift.session.resources.session_moved
import dev.justinsmith.lift.session.resources.session_since_last
import dev.justinsmith.lift.session.resources.session_time
import dev.justinsmith.lift.ui.demo.rep
import dev.justinsmith.lift.ui.liftName
import dev.justinsmith.lift.ui.setLine
import dev.justinsmith.lift.ui.tonnageValue
import org.jetbrains.compose.resources.stringResource

/** Maximum share of window width the primary column takes on compact landscape phones. */
internal const val LANDSCAPE_PRIMARY_SHARE = 0.45f

/**
 * Whether a session's screens (the session, its summary) are upright on a window wider than a phone, as a tablet
 * held upright is: they keep one column, the width of the Timer's choices rather than a phone's. Two columns
 * there left the fixed one mostly empty between its numbers and its buttons.
 */
internal val BoxWithConstraintsScope.isWideUpright: Boolean
    get() = !isLandscape && maxWidth >= Sizes.setupColumnLandscape + Sizes.listColumn

/** The session screen's parts, which [SessionLayout] lays out in one column or two. */
internal class SessionParts(
    val bar: @Composable () -> Unit,
    /** The session's numbers, in the form the layout has room for. */
    val tiles: @Composable (form: TilesForm) -> Unit,
    val plan: @Composable ColumnScope.() -> Unit,
    /** The rest counting down, while one does, over Finish and Log set. */
    val foot: @Composable () -> Unit,
)

/**
 * Upright, one column: the title, then the clock, what is next and what is done scrolling, then the rest and Log
 * set, the numbers one strip (with large text on a phone, under what is next and what is done, so the next set's
 * weight and reps stay over the rest); on a tablet ([isWideUpright]) the column widens and they are a row of tiles. On
 * its side, the title, the clock, the rest and Log set on the left, and what is next and what is done on the
 * right.
 */
@Composable
internal fun SessionLayout(parts: SessionParts, modifier: Modifier = Modifier) {
    val scrolling = Arrangement.spacedBy(Spacing.space8)
    BoxWithConstraints(
        modifier.fillMaxSize().background(IntervalTheme.palette.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (isLandscape) {
            val sideWidth = minOf(Sizes.setupColumnLandscape, maxWidth * LANDSCAPE_PRIMARY_SHARE)
            Row(Modifier.fillMaxSize().safeDrawingPadding(), horizontalArrangement = Arrangement.Center) {
                Column(Modifier.width(sideWidth).fillMaxHeight()) {
                    parts.bar()
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.space16),
                    ) { parts.tiles(TilesForm.Stacked) }
                    parts.foot()
                }
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = Sizes.contentWide)
                        .fillMaxHeight()
                        .padding(end = Spacing.space16),
                ) {
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = Spacing.space16),
                        verticalArrangement = scrolling,
                        content = parts.plan,
                    )
                }
            }
        } else {
            val wide = isWideUpright
            Column(
                Modifier.widthIn(
                    max = if (wide) Sizes.contentWide else Sizes.content,
                ).fillMaxSize().safeDrawingPadding(),
            ) {
                parts.bar()
                val scroll = rememberScrollState()
                Column(
                    Modifier
                        .weight(1f)
                        .fadeWhenMoreBelow(scroll)
                        .verticalScroll(scroll)
                        .padding(horizontal = Spacing.space16),
                    verticalArrangement = scrolling,
                ) {
                    val setFirst = isLargeText() && !wide
                    if (setFirst) parts.plan(this)
                    parts.tiles(if (wide) TilesForm.Row else TilesForm.Strip)
                    if (!setFirst) parts.plan(this)
                }
                parts.foot()
            }
        }
    }
}

/** How the session's numbers are laid out: see [SessionTiles]. */
internal enum class TilesForm { Strip, Stacked, Row }

/**
 * The session's time and weight moved, and from the first set on, once its rest is over, how long since the last.
 * On a phone upright they are one strip ([TilesForm.Strip]), so the set up next and its steppers stay over the rest
 * band; a tablet upright has a tile each in a row, and a window on its side, whose column holds nothing else, two
 * rows of tiles. Under them the live heart rate on its card ([HeartCard]) while a sensor is in use. The rest counts
 * down at the foot ([SessionFoot]); while it does, the third number's place is kept empty, so the other two stay
 * where they are as it comes and goes.
 */
@Composable
internal fun SessionTiles(state: SessionUiState, clocks: () -> SessionClocks, form: TilesForm) {
    val unit = LocalWeightUnit.current
    val moved = state.session?.tonnage(unit) ?: 0.0
    // Without the timers, which tick four times a second: the tiles change only as their seconds and the heart do.
    val now by remember(clocks) { computedStateOf(structuralEqualityPolicy()) { clocks().untimed } }
    val resting by remember(clocks) { computedStateOf { clocks().rest != null } }
    val stats = listOfNotNull(
        SessionStat(stringResource(Res.string.session_time), now.elapsed),
        SessionStat(
            stringResource(Res.string.session_moved),
            tonnageValue(moved, unit),
            rank = moved.toInt(),
        ),
        // One clock for a rest: while the band under the page counts it down, not a second one counting it up.
        now.sinceLast?.takeUnless { resting }?.let { SessionStat(stringResource(Res.string.session_since_last), it) },
    )
    val columns = if (now.sinceLast == null) 2 else 3
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        when (form) {
            TilesForm.Strip -> StatStrip(stats, columns)

            TilesForm.Row -> TileRow(stats, columns)

            TilesForm.Stacked -> {
                TileRow(stats.take(2))
                stats.getOrNull(2)?.let { StatTile(it.label, it.value, Modifier.fillMaxWidth(), it.rank) }
            }
        }
        // The heart, while a sensor is in use: the number, its zone and the session so far.
        HeartCard(now.liveHeartRate, now.liveSamples, maxBpm = now.maxHeartRate)
    }
}

/** One of the session's numbers under its caption; [rank] as [StatTile] takes it. */
private class SessionStat(val label: String, val value: String, val rank: Int? = null)

@Composable
private fun TileRow(stats: List<SessionStat>, columns: Int = stats.size) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        stats.forEach { StatTile(it.label, it.value, Modifier.weight(1f), it.rank) }
        repeat(columns - stats.size) { Spacer(Modifier.weight(1f)) }
    }
}

/**
 * The session's numbers on one card, a column each of its [columns], a third of the height of a tile apiece. With
 * large text a row each, the caption at the start and the value at the end: a third of the width breaks both
 * ("1280 / kg").
 */
@Composable
private fun StatStrip(stats: List<SessionStat>, columns: Int) {
    if (isLargeText()) {
        StatRows(stats)
        return
    }
    val palette = IntervalTheme.palette
    Row(
        Modifier
            .fillMaxWidth()
            // As tall as the tallest column, so a caption that wraps (large text) leaves the values level.
            .height(IntrinsicSize.Min)
            .clip(Corners.radius18)
            .background(palette.surface)
            .padding(horizontal = Spacing.space16, vertical = Spacing.space12),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        stats.forEach { stat ->
            Column(
                Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stat.label, style = IntervalTheme.type.caption, color = palette.textDim)
                if (stat.rank != null) {
                    val rising = rememberRising(stat.rank)
                    RollingText(stat.value, rising = rising, style = IntervalTheme.type.value, color = palette.text)
                } else {
                    Text(stat.value, style = IntervalTheme.type.value, color = palette.text)
                }
            }
        }
        repeat(columns - stats.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** [StatStrip] with large text: a row a number on one card, its caption at the start and its value at the end. */
@Composable
private fun StatRows(stats: List<SessionStat>) {
    val palette = IntervalTheme.palette
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Corners.radius18)
            .background(palette.surface)
            .padding(horizontal = Spacing.space16, vertical = Spacing.space12),
        verticalArrangement = Arrangement.spacedBy(Spacing.space4),
    ) {
        stats.forEach { stat ->
            Row(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
            ) {
                Text(stat.label, Modifier.weight(1f), style = IntervalTheme.type.caption, color = palette.textDim)
                if (stat.rank != null) {
                    RollingText(
                        stat.value,
                        rising = rememberRising(stat.rank),
                        style = IntervalTheme.type.value,
                        color = palette.text,
                    )
                } else {
                    Text(stat.value, style = IntervalTheme.type.value, color = palette.text)
                }
            }
        }
    }
}

/**
 * The live heart rate and the max its zone is from, as the [clocks] give them: computed, so of their ticks only a
 * change in what the sensor reads reaches whoever shows it.
 */
@Composable
internal fun rememberLiveHeart(clocks: () -> SessionClocks): Pair<LiveHeartRateState, Int> {
    val heart by remember(clocks) { computedStateOf(structuralEqualityPolicy()) { clocks().heart } }
    return heart
}

/**
 * The session's foot: the rest counting down while one does ([RestBand]), read from [clocks] here so each tick
 * redraws only the band's bar, over the buttons ([SessionButtons]). The band says the set the rest leads to only
 * while its card is scrolled away (not [nextInView]).
 */
@Composable
internal fun SessionFoot(
    state: SessionUiState,
    clocks: () -> SessionClocks,
    actions: SessionActions,
    onFinish: () -> Unit,
    onOpenSheet: () -> Unit,
    nextInView: Boolean,
) {
    // What the band says changes once a second, and only while a rest runs; its bar moves every tick, read where
    // it is drawn.
    val rest by remember(clocks) { computedStateOf(structuralEqualityPolicy()) { clocks().rest?.copy(progress = 0f) } }
    val restHeart by remember(clocks) { computedStateOf(structuralEqualityPolicy()) { clocks().restHeart } }
    Column {
        RestBand(
            rest,
            actions.onStepRest,
            actions.onSkipRest,
            progress = remember(clocks) { heldShare { clocks().rest?.progress } },
            modifier = Modifier.padding(start = Spacing.space16, end = Spacing.space16, top = Spacing.space8),
            heart = restHeart,
            next = if (nextInView) null else restNext(state),
        )
        state.partRoundOf?.let { round ->
            PartRound(
                round,
                actions.onLogPartRound,
                Modifier.padding(start = Spacing.space16, end = Spacing.space16, top = Spacing.space8),
            )
        }
        SessionButtons(state, actions, onFinish, onOpenSheet)
    }
}

/**
 * The set a rest leads to, as the band's Next row has it ([RestNext]): the plan's next set as its card words it,
 * in a free session the draft, a hold by its length; none once the day's sets are done.
 */
@Composable
private fun restNext(state: SessionUiState): RestNext? {
    if (state.free) {
        val draft = state.draft
        val side = draft.side.takeIf { draft.exercise.sided(draft.doubled) }
        val line = setLine(draft.load, draft.reps, side, draft.seconds.takeIf { draft.held })
        return RestNext(draft.exercise.rep, joined(liftName(draft.exercise, draft.doubled), line))
    }
    val next = state.upNext ?: return null
    val set = next.set
    val line = setLine(next.load, set.reps, set.side, set.reps.takeIf { set.held })
    val lift = joined(liftName(set.exercise, set.double), line)
    // In a superset, its place first: "A2 · Row · 24 kg × 8".
    return RestNext(set.exercise.rep, next.superset?.let { joined(it.mark, lift) } ?: lift)
}

@Composable
private fun joined(first: String, second: String): String = stringResource(Res.string.common_joined, first, second)

/**
 * Finish beside Log set (or Start EMOM when an EMOM block is up next, Start the clock when a density block is); once a
 * program day's sets are done, Extra set beside Finish in the accent.
 */
@Composable
private fun SessionButtons(
    state: SessionUiState,
    actions: SessionActions,
    onFinish: () -> Unit,
    onOpenSheet: () -> Unit,
) {
    val next = state.upNext
    BoxWithConstraints(Modifier.padding(Spacing.space16)) {
        // The quiet button takes a third, or its word's width if that is more (large text), so it never breaks
        // inside its word ("Finis / h"); the accent one the rest.
        val quiet = Modifier.widthIn(min = (maxWidth - Spacing.space8) / QUIET_SHARE).fillMaxHeight()
        // As tall as the taller of the two, which with large text the accent one is.
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.space8)) {
            if (state.dayDone) {
                SecondaryButton(stringResource(Res.string.session_extra_set), onOpenSheet, quiet)
                AccentButton(stringResource(Res.string.session_finish), onFinish, Modifier.weight(1f))
            } else {
                SecondaryButton(stringResource(Res.string.session_finish), onFinish, quiet)
                val emom = next?.emomMinutes != null
                val density = next?.densityMinutes != null
                AccentButton(
                    stringResource(
                        when {
                            emom -> Res.string.next_emom
                            density -> Res.string.density_start
                            else -> Res.string.session_log
                        },
                    ),
                    onClick = when {
                        emom || density -> actions.onStartPlannedClock
                        next != null -> actions.onLogNext
                        else -> actions.onLog
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** The quiet button's share of the foot's row at an ordinary size: a third. */
private const val QUIET_SHARE = 3
