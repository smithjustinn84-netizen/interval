package dev.justinsmith.interval.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.justinsmith.interval.history.StartPill
import dev.justinsmith.interval.timer.SparringSetup
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.interval.today.resources.Res
import dev.justinsmith.interval.today.resources.home_sparring
import dev.justinsmith.interval.today.resources.home_sparring_caption
import dev.justinsmith.interval.today.resources.home_sparring_set
import dev.justinsmith.interval.today.resources.sparring_fewer
import dev.justinsmith.interval.today.resources.sparring_more
import dev.justinsmith.interval.today.resources.sparring_note
import dev.justinsmith.interval.today.resources.sparring_rest
import dev.justinsmith.interval.today.resources.sparring_round
import dev.justinsmith.interval.today.resources.sparring_rounds
import dev.justinsmith.interval.today.resources.sparring_start
import dev.justinsmith.interval.today.resources.sparring_title
import dev.justinsmith.interval.ui.IntervalSheet
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.RowDivider
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StartButton
import dev.justinsmith.interval.ui.configDescription
import dev.justinsmith.interval.ui.joined
import dev.justinsmith.lift.ui.Stepper
import org.jetbrains.compose.resources.stringResource

/**
 * The sparring timer on a BJJ day's card, under a hairline: the rounds as they were last set, behind a quiet button
 * that opens its sheet, as the row itself does.
 */
@Composable
internal fun SparringRow(setup: SparringSetup, onOpen: () -> Unit) {
    Column {
        HorizontalDivider(color = IntervalTheme.palette.line)
        QuietRow(
            caption = stringResource(Res.string.home_sparring_caption),
            name = stringResource(Res.string.home_sparring),
            detail = joined(listOf(configDescription(setup.config), formatClock(setup.totalSeconds))),
            modifier = Modifier.padding(vertical = Spacing.space12),
            onClick = onOpen,
            onClickLabel = stringResource(Res.string.home_sparring_set),
        ) { StartPill(primary = false, onClick = onOpen, label = stringResource(Res.string.home_sparring_set)) }
    }
}

/**
 * The sparring timer's sheet, from a BJJ day's card: how long a round is, the rest between and how many, opening on
 * [setup], the last one started. Start hands back what it stands at, which runs as sparring and is kept for next
 * time; the draft is the sheet's own until then, kept through a rotation.
 */
@Composable
internal fun SparringSheet(setup: SparringSetup, onStart: (SparringSetup) -> Unit, onDismiss: () -> Unit) {
    var round by rememberSaveable { mutableIntStateOf(setup.roundSeconds) }
    var rest by rememberSaveable { mutableIntStateOf(setup.restSeconds) }
    var rounds by rememberSaveable { mutableIntStateOf(setup.rounds) }
    IntervalSheet(title = stringResource(Res.string.sparring_title), onDismiss = onDismiss) { hide ->
        SparringFields(
            SparringSetup(round, rest, rounds),
            onChange = {
                round = it.roundSeconds
                rest = it.restSeconds
                rounds = it.rounds
            },
            onStart = {
                hide()
                onStart(SparringSetup(round, rest, rounds))
            },
        )
    }
}

/** The sheet's content: a stepper a part of [setup], what a run of it does, and Start with how long it runs. */
@Composable
internal fun SparringFields(
    setup: SparringSetup,
    onChange: (SparringSetup) -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = IntervalTheme.palette
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.space16)) {
        Text(
            stringResource(Res.string.sparring_title),
            style = IntervalTheme.type.title,
            color = palette.text,
            modifier = Modifier.semantics { heading() },
        )
        ListCard {
            SparringField(
                stringResource(Res.string.sparring_round),
                formatClock(setup.roundSeconds),
                setup.roundSeconds,
                SparringSetup.ROUND_SECONDS,
                SparringSetup.ROUND_STEP_SECONDS,
            ) { onChange(setup.copy(roundSeconds = it)) }
            RowDivider()
            SparringField(
                stringResource(Res.string.sparring_rest),
                formatClock(setup.restSeconds),
                setup.restSeconds,
                SparringSetup.REST_SECONDS,
                SparringSetup.REST_STEP_SECONDS,
            ) { onChange(setup.copy(restSeconds = it)) }
            RowDivider()
            SparringField(
                stringResource(Res.string.sparring_rounds),
                setup.rounds.toString(),
                setup.rounds,
                SparringSetup.ROUNDS,
                step = 1,
            ) { onChange(setup.copy(rounds = it)) }
        }
        Text(stringResource(Res.string.sparring_note), style = IntervalTheme.type.meta, color = palette.textDim)
        StartButton(
            onStart,
            Modifier.fillMaxWidth(),
            label = stringResource(Res.string.sparring_start),
            trailing = formatClock(setup.totalSeconds),
        )
    }
}

/** One part of the setup: its [label], and its [shown] value between − and +, a [step] at a time within [range]. */
@Composable
private fun SparringField(
    label: String,
    shown: String,
    value: Int,
    range: IntRange,
    step: Int,
    onValue: (Int) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.space16, vertical = Spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
    ) {
        Text(
            label,
            style = IntervalTheme.type.label,
            color = IntervalTheme.palette.text,
            modifier = Modifier.weight(1f),
        )
        Stepper(
            value = shown,
            fewer = stringResource(Res.string.sparring_fewer, label),
            more = stringResource(Res.string.sparring_more, label),
            canLower = value - step >= range.first,
            canRaise = value + step <= range.last,
            onStep = { onValue((value + it * step).coerceIn(range)) },
            modifier = Modifier.weight(1f),
            compact = true,
        )
    }
}

@PreviewFormFactors
@Composable
private fun SparringFieldsPreview() {
    IntervalTheme { SparringFields(SparringSetup(), onChange = {}, onStart = {}, Modifier.padding(Spacing.space16)) }
}
