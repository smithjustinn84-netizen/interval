package dev.justinsmith.interval.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.justinsmith.interval.history.SummaryCard
import dev.justinsmith.interval.history.WentCounts
import dev.justinsmith.interval.history.resources.Res
import dev.justinsmith.interval.history.resources.trends_bars_cd
import dev.justinsmith.interval.history.resources.trends_close_cd
import dev.justinsmith.interval.history.resources.trends_empty
import dev.justinsmith.interval.history.resources.trends_heart_hint
import dev.justinsmith.interval.history.resources.trends_heart_title
import dev.justinsmith.interval.history.resources.trends_lifted_title
import dev.justinsmith.interval.history.resources.trends_records_count
import dev.justinsmith.interval.history.resources.trends_records_title
import dev.justinsmith.interval.history.resources.trends_recovery_bpm
import dev.justinsmith.interval.history.resources.trends_recovery_cd
import dev.justinsmith.interval.history.resources.trends_recovery_faster
import dev.justinsmith.interval.history.resources.trends_recovery_hint
import dev.justinsmith.interval.history.resources.trends_recovery_range
import dev.justinsmith.interval.history.resources.trends_recovery_slower
import dev.justinsmith.interval.history.resources.trends_recovery_steady
import dev.justinsmith.interval.history.resources.trends_recovery_title
import dev.justinsmith.interval.history.resources.trends_so_far
import dev.justinsmith.interval.history.resources.trends_test_cd
import dev.justinsmith.interval.history.resources.trends_test_change
import dev.justinsmith.interval.history.resources.trends_tests_title
import dev.justinsmith.interval.history.resources.trends_this_week
import dev.justinsmith.interval.history.resources.trends_time_title
import dev.justinsmith.interval.history.resources.trends_title
import dev.justinsmith.interval.history.resources.trends_usual
import dev.justinsmith.interval.history.timeSpent
import dev.justinsmith.interval.model.Partner
import dev.justinsmith.interval.model.Position
import dev.justinsmith.interval.timer.WeightUnit
import dev.justinsmith.interval.ui.BackAction
import dev.justinsmith.interval.ui.Bar
import dev.justinsmith.interval.ui.Bars
import dev.justinsmith.interval.ui.DashedKey
import dev.justinsmith.interval.ui.GroupLabel
import dev.justinsmith.interval.ui.IconAction
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.RowDivider
import dev.justinsmith.interval.ui.ScrollPage
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.PersonalRecord
import dev.justinsmith.lift.domain.TestId
import dev.justinsmith.lift.domain.strengthTest
import dev.justinsmith.lift.ui.Sparkline
import dev.justinsmith.lift.ui.liftName
import dev.justinsmith.lift.ui.recordLine
import dev.justinsmith.lift.ui.testCount
import dev.justinsmith.lift.ui.testName
import dev.justinsmith.lift.ui.testResultLine
import dev.justinsmith.lift.ui.tonnageValue
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

/** Resolves the page's ViewModel and binds it to [TrendsScreen]. [inPane] when it sits beside the Log. */
@Composable
fun TrendsRoute(onBack: () -> Unit, modifier: Modifier = Modifier, inPane: Boolean = false) {
    val viewModel = koinViewModel<TrendsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    TrendsScreen(state, onBack, modifier, inPane)
}

/**
 * How training has gone over the last twelve weeks, from both sides' logs: the time a week, the weight lifted and
 * the heart's load, each against a usual week; how fast the heart comes down after work; the records set, newest
 * first; and each test's results at one bell. A card with nothing to draw is left out.
 */
@Composable
fun TrendsScreen(state: TrendsUiState, onBack: () -> Unit, modifier: Modifier = Modifier, inPane: Boolean = false) {
    val palette = IntervalTheme.palette
    ScrollPage(
        stringResource(Res.string.trends_title),
        modifier,
        navigation = { if (!inPane) BackAction(onBack) },
        actions = {
            if (inPane) IconAction(IntervalIcons.Close, stringResource(Res.string.trends_close_cd), onBack)
        },
    ) {
        if (state.loading) return@ScrollPage
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.space16)) {
            if (state.trends.empty) {
                Text(
                    stringResource(Res.string.trends_empty),
                    style = IntervalTheme.type.body,
                    color = palette.textDim,
                    modifier = Modifier.padding(horizontal = Spacing.space4),
                )
            } else {
                WeekTrends(state.trends, state.unit, state.since)
                if (state.trends.recovery.isNotEmpty()) RecoveryTrend(state.trends, state.recoveryDates)
                if (state.records.isNotEmpty()) Records(state.records, state.trends.recordsInWeeks)
                if (state.trends.tests.isNotEmpty()) Tests(state.trends.tests, state.testDates)
            }
        }
    }
}

/**
 * The cards of a bar a week from [since]: the time, the weight lifted in [unit], the heart's load and a class's
 * rounds, each only with any and each in a colour of its own: time in ink, since it is every kind of training, the
 * weight in the accent Lift wears, the heart in its hardest zone's, and rounds in a sport's quiet mark.
 */
@Composable
private fun WeekTrends(trends: Trends, unit: WeightUnit, since: String) {
    val palette = IntervalTheme.palette
    if (trends.hasTime) {
        WeekTrend(
            stringResource(Res.string.trends_time_title),
            trends.weeks,
            { it.minutes.toDouble() },
            since,
            tone = palette.text,
        ) {
            timeSpent((it * SECONDS_PER_MINUTE).toInt())
        }
    }
    if (trends.hasLifted) {
        WeekTrend(
            stringResource(Res.string.trends_lifted_title),
            trends.weeks,
            TrendWeek::lifted,
            since,
            tone = palette.accent,
        ) {
            tonnageValue(it.roundToInt().toDouble(), unit)
        }
    }
    if (trends.hasHeartLoad) {
        WeekTrend(
            stringResource(Res.string.trends_heart_title),
            trends.weeks,
            { it.heartLoad.toDouble() },
            since,
            tone = palette.heartZones.zone5,
            hint = stringResource(Res.string.trends_heart_hint),
        ) { it.roundToInt().toString() }
    }
    if (trends.hasRounds) RoundsTrend(trends, since)
}

/**
 * This week's figure of [value], large, beside the usual week's, over a bar a week in [tone] from [since] to this one,
 * which is outlined, the usual week dashed across; each worded by [words]. Then the card's [footer], if it has one.
 */
@Composable
internal fun WeekTrend(
    title: String,
    weeks: List<TrendWeek>,
    value: (TrendWeek) -> Double,
    since: String,
    tone: Color,
    hint: String? = null,
    footer: @Composable () -> Unit = {},
    words: @Composable (Double) -> String,
) {
    val palette = IntervalTheme.palette
    val usual = weeks.usual(value)
    val now = weeks.lastOrNull()?.let(value) ?: 0.0
    val values = weeks.map { words(value(it)) }
    val tallest = weeks.indices.maxByOrNull { value(weeks[it]) }
    SummaryCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.space4)) {
            Text(
                title,
                style = IntervalTheme.type.label,
                color = palette.text,
                modifier = Modifier.semantics { heading() },
            )
            ThisWeek(words(now), usual?.let { words(it) })
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.space8)) {
            Bars(
                bars = weeks.mapIndexed { index, week ->
                    // The tallest says its figure, for the scale, and the last whole week its own, unless they would
                    // run into each other, as twelve would.
                    val label = values[index].takeIf {
                        val apart = abs(index - (tallest ?: index))
                        apart == 0 || (index == weeks.lastIndex - 1 && apart >= LABELS_APART)
                    }
                    Bar(value(week).toFloat(), filled = !week.current, outlined = week.current, label = label)
                },
                max = maxOf(weeks.maxOfOrNull(value) ?: 0.0, usual ?: 0.0).toFloat(),
                description = stringResource(Res.string.trends_bars_cd, title, values.joinToString()),
                line = usual?.toFloat(),
                tone = tone,
            )
            ChartEnds(since, stringResource(Res.string.trends_this_week))
        }
        hint?.let { Text(it, style = IntervalTheme.type.caption, color = palette.textDim) }
        footer()
    }
}

/** What a chart's two ends stand for, under them. Its description says it all, so a screen reader is spared these. */
@Composable
private fun ChartEnds(first: String, last: String) {
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(first, last).forEach {
            Text(it, style = IntervalTheme.type.caption, color = IntervalTheme.palette.textDim)
        }
    }
}

/** [now], this week's figure so far, and [usual], a usual week's, beside it; read out as one. */
@Composable
private fun ThisWeek(now: String, usual: String?) {
    val palette = IntervalTheme.palette
    FlowRow(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(now, style = IntervalTheme.type.stat, color = palette.text)
        Column {
            Text(stringResource(Res.string.trends_so_far), style = IntervalTheme.type.caption, color = palette.textDim)
            usual?.let { DashedKey(stringResource(Res.string.trends_usual, it)) }
        }
    }
}

/** The heart's drop a minute into its rests, a workout a point, the first and latest, and which way it is going. */
@Composable
private fun RecoveryTrend(trends: Trends, dates: LineDates?) {
    val palette = IntervalTheme.palette
    val drops = trends.recovery.map { it.drop }
    SummaryCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.space4)) {
            Text(
                stringResource(Res.string.trends_recovery_title),
                style = IntervalTheme.type.label,
                color = palette.text,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(Res.string.trends_recovery_hint),
                style = IntervalTheme.type.caption,
                color = palette.textDim,
            )
        }
        Text(
            if (drops.size == 1) {
                stringResource(Res.string.trends_recovery_bpm, drops.single())
            } else {
                stringResource(Res.string.trends_recovery_range, drops.first(), drops.last())
            },
            style = IntervalTheme.type.title,
            color = palette.text,
        )
        if (drops.size > 1) {
            Sparkline(
                heights = drops.heights(),
                description = stringResource(
                    Res.string.trends_recovery_cd,
                    drops.size,
                    drops.joinToString(),
                ),
            )
            dates?.let { ChartEnds(it.first, it.latest) }
        }
        trends.recoveryDirection?.let { direction ->
            Text(
                stringResource(
                    when (direction) {
                        RecoveryDirection.Faster -> Res.string.trends_recovery_faster
                        RecoveryDirection.Steady -> Res.string.trends_recovery_steady
                        RecoveryDirection.Slower -> Res.string.trends_recovery_slower
                    },
                ),
                style = IntervalTheme.type.meta,
                color = if (direction == RecoveryDirection.Slower) palette.textDim else palette.accent,
            )
        }
    }
}

/** The records set, newest first, a row each: the lift, the record as it stood after, and the day. */
@Composable
private fun Records(records: List<RecordLine>, inWeeks: Int) {
    val palette = IntervalTheme.palette
    Column {
        GroupLabel(stringResource(Res.string.trends_records_title))
        ListCard {
            if (inWeeks > 0) {
                Text(
                    pluralStringResource(Res.plurals.trends_records_count, inWeeks, inWeeks),
                    style = IntervalTheme.type.meta,
                    color = palette.textDim,
                    modifier = Modifier.padding(horizontal = Spacing.space16, vertical = Spacing.space12),
                )
                RowDivider()
            }
            records.forEachIndexed { index, line ->
                if (index > 0) RowDivider()
                RecordRow(line)
            }
        }
    }
}

@Composable
private fun RecordRow(line: RecordLine) {
    val palette = IntervalTheme.palette
    val record = line.moment.record
    Column(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = Spacing.space16, vertical = Spacing.space12),
    ) {
        Text(liftName(record.exercise, record.double), style = IntervalTheme.type.label, color = palette.text)
        Text(recordLine(record), style = IntervalTheme.type.meta, color = palette.textDim)
        Text(line.date, style = IntervalTheme.type.caption, color = palette.textDim)
    }
}

/** Each test attempted: its latest result at its bell, the first there beside it, and the line of them. */
@Composable
private fun Tests(tests: List<TestTrend>, dates: Map<TestId, LineDates>) {
    val palette = IntervalTheme.palette
    Column {
        GroupLabel(stringResource(Res.string.trends_tests_title))
        ListCard {
            tests.forEachIndexed { index, trend ->
                if (index > 0) RowDivider()
                val test = strengthTest(trend.test)
                val name = testName(trend.test)
                val latest = testResultLine(test, trend.latest, trend.load)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .padding(horizontal = Spacing.space16, vertical = Spacing.space12),
                    verticalArrangement = Arrangement.spacedBy(Spacing.space8),
                ) {
                    Column {
                        Text(name, style = IntervalTheme.type.label, color = palette.text)
                        Text(latest, style = IntervalTheme.type.meta, color = palette.textDim)
                        if (trend.results.size > 1) {
                            Text(
                                stringResource(
                                    Res.string.trends_test_change,
                                    testCount(test, trend.first),
                                    testCount(test, trend.latest),
                                ),
                                style = IntervalTheme.type.meta,
                                color = palette.accent,
                            )
                        }
                    }
                    if (trend.results.size > 1) {
                        Sparkline(
                            heights = trend.results.heights(),
                            description = stringResource(
                                Res.string.trends_test_cd,
                                name,
                                latest,
                                trend.results.joinToString(),
                            ),
                        )
                        dates[trend.test]?.let { ChartEnds(it.first, it.latest) }
                    }
                }
            }
        }
    }
}

/** These values as a line's heights, the lowest at the foot and the highest at the top; level ones run mid-height. */
private fun List<Int>.heights(): List<Float> {
    val low = min()
    val span = max() - low
    return map { if (span == 0) LEVEL_HEIGHT else (it - low).toFloat() / span }
}

private const val LEVEL_HEIGHT = 0.5f

/** How many bars apart two figures over them have to be. */
private const val LABELS_APART = 3
private const val SECONDS_PER_MINUTE = 60

@PreviewFormFactors
@Composable
private fun TrendsScreenPreview() {
    val weeks = PREVIEW_MINUTES.mapIndexed { i, minutes ->
        TrendWeek(
            weekStart = i * PREVIEW_DAYS_PER_WEEK.toLong(),
            minutes = minutes,
            lifted = minutes * PREVIEW_KG_A_MINUTE,
            heartLoad = minutes * PREVIEW_LOAD_A_MINUTE / PREVIEW_LOAD_SCALE,
            current = i == PREVIEW_MINUTES.lastIndex,
            rounds = PREVIEW_ROUNDS[i],
        )
    }
    val record = PersonalRecord.Weighted(
        BuiltInExercise.Snatch,
        heaviestKg = PREVIEW_BELL,
        repsAtHeaviest = PREVIEW_RECORD_REPS,
        mostReps = PREVIEW_RECORD_REPS,
        mostRepsKg = PREVIEW_BELL,
    )
    val trends = Trends(
        weeks = weeks,
        recovery = PREVIEW_DROPS.mapIndexed { i, drop -> RecoveryPoint(i.toLong(), drop) },
        records = listOf(RecordMoment(0, "s", record)),
        recordsInWeeks = 1,
        tests = listOf(TestTrend(TestId.SnatchTest, Load.Bell(PREVIEW_BELL), PREVIEW_TESTS)),
        partners = listOf(
            PartnerRounds(Partner.Newer, rounds = 4, WentCounts(well = 3)),
            PartnerRounds(Partner.Better, rounds = 7, WentCounts(well = 1, even = 2, rough = 3)),
        ),
        stuck = listOf(
            StuckRounds(Position.HalfGuard, rounds = 4),
            StuckRounds(Position.UnderSideControl, rounds = 2),
            StuckRounds(Position.BackTaken, rounds = 1),
        ),
    )
    IntervalTheme {
        TrendsScreen(
            TrendsUiState(
                trends = trends,
                unit = WeightUnit.Kg,
                since = "Aug 31",
                records = listOf(RecordLine("Nov 19", trends.records.single())),
                recoveryDates = LineDates("Sep 14", "Nov 20"),
                testDates = mapOf(TestId.SnatchTest to LineDates("Jun 2", "Nov 9")),
                loading = false,
            ),
            onBack = {},
        )
    }
}

private val PREVIEW_MINUTES = listOf(95, 120, 80, 140, 0, 110, 150, 135, 160, 90, 170, 60)
private val PREVIEW_ROUNDS = listOf(5, 6, 0, 5, 0, 4, 6, 5, 7, 3, 6, 5)
private val PREVIEW_DROPS = listOf(22, 24, 23, 26, 25, 28, 29, 31)
private val PREVIEW_TESTS = listOf(78, 86, 94, 100)
private const val PREVIEW_DAYS_PER_WEEK = 7
private const val PREVIEW_KG_A_MINUTE = 24.0
private const val PREVIEW_LOAD_A_MINUTE = 3
private const val PREVIEW_LOAD_SCALE = 2
private const val PREVIEW_BELL = 24.0
private const val PREVIEW_RECORD_REPS = 12
