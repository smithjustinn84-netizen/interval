package dev.justinsmith.lift.tests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.justinsmith.interval.ui.AccentButton
import dev.justinsmith.interval.ui.BackAction
import dev.justinsmith.interval.ui.Bar
import dev.justinsmith.interval.ui.Bars
import dev.justinsmith.interval.ui.ChoiceRow
import dev.justinsmith.interval.ui.DashedKey
import dev.justinsmith.interval.ui.GroupLabel
import dev.justinsmith.interval.ui.IntervalSheet
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.LinkRow
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.RowDivider
import dev.justinsmith.interval.ui.ScrollPage
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.lift.domain.Attempt
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.Retest
import dev.justinsmith.lift.domain.TestId
import dev.justinsmith.lift.domain.strengthTests
import dev.justinsmith.lift.today.resources.Res
import dev.justinsmith.lift.today.resources.common_joined
import dev.justinsmith.lift.today.resources.tests_attempts
import dev.justinsmith.lift.today.resources.tests_attempts_at
import dev.justinsmith.lift.today.resources.tests_bars_cd
import dev.justinsmith.lift.today.resources.tests_bell
import dev.justinsmith.lift.today.resources.tests_days_ago
import dev.justinsmith.lift.today.resources.tests_due
import dev.justinsmith.lift.today.resources.tests_due_again
import dev.justinsmith.lift.today.resources.tests_in_progress
import dev.justinsmith.lift.today.resources.tests_intro
import dev.justinsmith.lift.today.resources.tests_never
import dev.justinsmith.lift.today.resources.tests_none
import dev.justinsmith.lift.today.resources.tests_none_at
import dev.justinsmith.lift.today.resources.tests_others
import dev.justinsmith.lift.today.resources.tests_pass
import dev.justinsmith.lift.today.resources.tests_resting
import dev.justinsmith.lift.today.resources.tests_start
import dev.justinsmith.lift.today.resources.tests_taxed
import dev.justinsmith.lift.today.resources.tests_title
import dev.justinsmith.lift.today.resources.tests_today
import dev.justinsmith.lift.today.resources.tests_too_soon
import dev.justinsmith.lift.today.resources.tests_warm_up
import dev.justinsmith.lift.today.resources.tests_weeks_ago
import dev.justinsmith.lift.today.resources.tests_yesterday
import dev.justinsmith.lift.ui.loadLine
import dev.justinsmith.lift.ui.pairWeightValue
import dev.justinsmith.lift.ui.testCount
import dev.justinsmith.lift.ui.testFigure
import dev.justinsmith.lift.ui.testName
import dev.justinsmith.lift.ui.testProtocol
import dev.justinsmith.lift.ui.weightValue
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private const val DAYS_PER_WEEK = 7

/** From this many days on, "2 weeks ago" says it better than "14 days ago". */
private const val WEEKS_FROM_DAYS = 14

/** The attempts a test's sheet charts: the latest, which is what a trend is read from. */
private const val CHARTED_ATTEMPTS = 8

/** The tests, with the sheet of [open] up when one is named. [onStart] opens the session a test started. */
@Composable
fun TestsRoute(open: TestId?, onStart: () -> Unit, onBack: () -> Unit) {
    val viewModel = koinViewModel<TestsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    TestsScreen(
        state,
        onStart = { id, kg ->
            viewModel.start(id, kg)
            onStart()
        },
        onBack = onBack,
        open = open,
    )
}

/**
 * Each test with its last result and when, the ones due again first, opened from Train's Strength pillar. A row opens
 * the test's sheet: how it is done, the bell, the attempts at that bell and whether today is a day for another, then
 * Start.
 */
@Composable
fun TestsScreen(
    state: TestsUiState,
    onStart: (TestId, kg: Double?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    open: TestId? = null,
) {
    val palette = IntervalTheme.palette
    // The test whose sheet is up, by its id's name.
    var opened by rememberSaveable { mutableStateOf(open?.name) }
    ScrollPage(stringResource(Res.string.tests_title), modifier, navigation = { BackAction(onBack) }) {
        Text(
            stringResource(Res.string.tests_intro),
            style = IntervalTheme.type.meta,
            color = palette.textDim,
            modifier = Modifier.padding(bottom = Spacing.space12),
        )
        // What there is to do leads, under words of its own; the rest are to look back at.
        val (due, rest) = state.tests.partition { it.retest == Retest.Due }
        if (due.isNotEmpty()) {
            GroupLabel(stringResource(Res.string.tests_due_again))
            TestRows(due, onOpen = { opened = it.name })
            if (rest.isNotEmpty()) GroupLabel(stringResource(Res.string.tests_others))
        }
        if (rest.isNotEmpty()) TestRows(rest, onOpen = { opened = it.name })
    }
    state.tests.firstOrNull { it.test.id.name == opened }?.let { row ->
        TestSheet(
            row,
            state.taxed,
            state.inProgress,
            onStart = { onStart(row.test.id, it) },
            onDismiss = { opened = null },
        )
    }
}

/** A card of [rows], each opening its test's sheet. */
@Composable
private fun TestRows(rows: List<TestRow>, onOpen: (TestId) -> Unit) {
    ListCard {
        rows.forEachIndexed { index, row ->
            if (index > 0) RowDivider()
            LinkRow(
                testName(row.test.id),
                lastLine(row),
                { onOpen(row.test.id) },
                figure = row.last?.let { testCount(row.test, it.result) },
            )
        }
    }
}

/** What the row's figure was done with, and when: "24 kg · 3 weeks ago". */
@Composable
private fun lastLine(row: TestRow): String {
    val last = row.last ?: return stringResource(Res.string.tests_never)
    return listOfNotNull(
        loadLine(last.load).takeIf { last.load.kg > 0 || last.load is Load.Banded },
        daysAgo(row.daysSince ?: 0),
    ).reduce { line, part -> stringResource(Res.string.common_joined, line, part) }
}

/** "today", "yesterday", "5 days ago", "3 weeks ago". */
@Composable
private fun daysAgo(days: Int): String = when {
    days <= 0 -> stringResource(Res.string.tests_today)
    days == 1 -> stringResource(Res.string.tests_yesterday)
    days < WEEKS_FROM_DAYS -> pluralStringResource(Res.plurals.tests_days_ago, days, days)
    else -> (days / DAYS_PER_WEEK).let { pluralStringResource(Res.plurals.tests_weeks_ago, it, it) }
}

/**
 * A test before it is started: how it is done, the bell (opened on the last attempt's), the attempts at that
 * bell, and what a coach would say of today: too soon after the last, a hard day carried, warm up. None of it
 * stops the test; a session in progress does.
 */
@Composable
private fun TestSheet(
    row: TestRow,
    taxed: Boolean,
    inProgress: Boolean,
    onStart: (kg: Double?) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = IntervalTheme.palette
    val test = row.test
    IntervalSheet(testName(test.id), onDismiss = onDismiss) {
        var kg by rememberSaveable(test.id) { mutableStateOf(row.bellKg) }
        Column(
            Modifier.fillMaxWidth().padding(vertical = Spacing.space8),
            verticalArrangement = Arrangement.spacedBy(Spacing.space8),
        ) {
            // The sheet's own title is only read aloud on a phone: the test is named over how it is done.
            Text(testName(test.id), style = IntervalTheme.type.section, color = palette.text)
            Text(testProtocol(test.id), style = IntervalTheme.type.body, color = palette.text)
            if (row.bells.isNotEmpty()) {
                GroupLabel(stringResource(Res.string.tests_bell))
                ChoiceRow(row.bells, kg, { bellLabel(it, test.block.double) }, { kg = it })
            }
            Attempts(row, kg)
            Advice(row, taxed)
            if (inProgress) {
                Text(
                    stringResource(Res.string.tests_in_progress),
                    style = IntervalTheme.type.meta,
                    color = palette.textDim,
                )
            }
            AccentButton(
                stringResource(Res.string.tests_start),
                { onStart(kg) },
                Modifier.fillMaxWidth(),
                enabled = !inProgress,
            )
        }
    }
}

/** "24 kg" / "53 lb", or for a test done with two "2 × 24 kg" / "2 × 53 lb". */
@Composable
private fun bellLabel(kg: Double, double: Boolean): String =
    if (double) pairWeightValue(kg) else weightValue(kg, Equipment.Kettlebell)

/** The attempts at the bell picked: bars of the latest against the target, then the best and the last in words. */
@Composable
private fun ColumnScope.Attempts(row: TestRow, kg: Double?) {
    val palette = IntervalTheme.palette
    val test = row.test
    val at: List<Attempt> = row.attemptsAt(kg).takeLast(CHARTED_ATTEMPTS)
    GroupLabel(
        if (kg == null) {
            stringResource(Res.string.tests_attempts)
        } else {
            stringResource(Res.string.tests_attempts_at, bellLabel(kg, test.block.double))
        },
    )
    if (at.isEmpty()) {
        Text(
            stringResource(if (kg == null) Res.string.tests_none else Res.string.tests_none_at),
            style = IntervalTheme.type.meta,
            color = palette.textDim,
        )
    } else {
        val best = at.maxOf { it.result }
        val bestWords = testCount(test, best)
        Bars(
            at.map { Bar(it.result.toFloat(), label = testFigure(test, it.result)) },
            max = maxOf(best, test.target ?: 0).toFloat(),
            description = pluralStringResource(Res.plurals.tests_bars_cd, at.size, at.size, bestWords),
            line = test.target?.toFloat(),
            lineLabel = test.target?.let { testFigure(test, it) },
        )
        AttemptDates(at.map(row::dateOf))
    }
    test.target?.let { DashedKey(stringResource(Res.string.tests_pass, testCount(test, it))) }
}

/**
 * The days of the first and the latest attempt charted, under the ends of their bars, each in its half; one alone has
 * its own.
 */
@Composable
private fun AttemptDates(dates: List<String>) {
    val ends = listOf(dates.first(), dates.last()).distinct()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.space16)) {
        ends.forEachIndexed { index, day ->
            Text(
                day,
                style = IntervalTheme.type.caption,
                color = IntervalTheme.palette.textDim,
                textAlign = if (index == 0) TextAlign.Start else TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** What to weigh before starting: how long since the last attempt, a hard day carried, and the warm-up. */
@Composable
private fun ColumnScope.Advice(row: TestRow, taxed: Boolean) {
    val palette = IntervalTheme.palette
    val since = row.daysSince?.let { daysAgo(it) }
    val retest = when (row.retest) {
        Retest.Never -> null
        Retest.TooSoon -> Res.string.tests_too_soon
        Retest.Resting -> Res.string.tests_resting
        Retest.Due -> Res.string.tests_due
    }
    if (retest != null && since != null) {
        Text(stringResource(retest, since), style = IntervalTheme.type.meta, color = palette.textDim)
    }
    if (taxed) Text(stringResource(Res.string.tests_taxed), style = IntervalTheme.type.meta, color = palette.text)
    Text(stringResource(Res.string.tests_warm_up), style = IntervalTheme.type.meta, color = palette.textDim)
}

/** Results for the previews: the snatch test three times at 24 kg, the push-ups once, the rest never. */
private val previewTests = TestsUiState(
    strengthTests.map { test ->
        val bells = listOf(16.0, 20.0, 24.0).takeIf { test.exercise.equipment == Equipment.Kettlebell }.orEmpty()
        when (test.id) {
            TestId.SnatchTest -> TestRow(
                test,
                listOf(82, 91, 97).mapIndexed { i, reps -> Attempt("$i", i.toLong(), Load.Bell(24.0), reps) },
                Retest.Due,
                daysSince = 23,
                dates = mapOf("0" to "Monday, Sep 14", "1" to "Monday, Oct 19", "2" to "Monday, Nov 30"),
                bells = bells,
                bellKg = 24.0,
            )

            TestId.PushUpReps -> TestRow(
                test,
                listOf(Attempt("p", 0, Load.Bodyweight(), 31)),
                Retest.TooSoon,
                daysSince = 5,
            )

            else -> TestRow(test, bells = bells, bellKg = bells.firstOrNull())
        }
    },
)

@PreviewFormFactors
@Composable
private fun TestsScreenPreview() {
    IntervalTheme { TestsScreen(previewTests, onStart = { _, _ -> }, onBack = {}) }
}

@PreviewFormFactors
@Composable
private fun TestsScreenNonePreview() {
    IntervalTheme { TestsScreen(TestsUiState(), onStart = { _, _ -> }, onBack = {}) }
}

@PreviewFormFactors
@Composable
private fun TestSheetPreview() {
    IntervalTheme { TestsScreen(previewTests, onStart = { _, _ -> }, onBack = {}, open = TestId.SnatchTest) }
}
