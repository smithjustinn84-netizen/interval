package dev.justinsmith.interval.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.justinsmith.interval.history.resources.Res
import dev.justinsmith.interval.history.resources.common_joined
import dev.justinsmith.interval.history.resources.trends_against_better
import dev.justinsmith.interval.history.resources.trends_against_even
import dev.justinsmith.interval.history.resources.trends_against_newer
import dev.justinsmith.interval.history.resources.trends_rounds_title
import dev.justinsmith.interval.history.resources.trends_stuck
import dev.justinsmith.interval.history.resources.trends_stuck_title
import dev.justinsmith.interval.history.roundsWent
import dev.justinsmith.interval.history.stuckWord
import dev.justinsmith.interval.model.Partner
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.JoinedText
import dev.justinsmith.interval.ui.Spacing
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * The rounds found in the classes, a bar a week, from the first class; under them, once a round is tagged, how the
 * rounds against each partner's level went and where the BJJ rounds got stuck most.
 */
@Composable
internal fun RoundsTrend(trends: Trends, since: String) {
    WeekTrend(
        stringResource(Res.string.trends_rounds_title),
        trends.weeks,
        { it.rounds.toDouble() },
        since,
        tone = IntervalTheme.palette.textDim,
        footer = {
            if (trends.partners.isNotEmpty()) Partners(trends.partners)
            if (trends.stuck.isNotEmpty()) Stuck(trends.stuck)
        },
    ) { it.roundToInt().toString() }
}

/** A line a partner's level: the rounds against it and how those tagged so went ("3 rounds · 1 went well"). */
@Composable
private fun Partners(partners: List<PartnerRounds>) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        partners.forEach { against ->
            TagLine(stringResource(againstWord(against.partner)), roundsWent(against.rounds, against.went))
        }
    }
}

/** The positions most often stuck in, the most first: "Half guard × 3 · Closed guard × 2". */
@Composable
private fun Stuck(stuck: List<StuckRounds>) {
    val words = stuck.map { stringResource(Res.string.trends_stuck, stringResource(stuckWord(it.position)), it.rounds) }
    TagLine(
        stringResource(Res.string.trends_stuck_title),
        words.reduce { joined, word -> stringResource(Res.string.common_joined, joined, word) },
    )
}

/**
 * A [label] over its [line], read out as one, the line wrapping only after a dot: neither "3 went rough" nor
 * "Back taken × 1" is split, which large text otherwise does.
 */
@Composable
private fun TagLine(label: String, line: String) {
    val palette = IntervalTheme.palette
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(label, style = IntervalTheme.type.label, color = palette.text, modifier = Modifier.semantics { heading() })
        JoinedText(line, style = IntervalTheme.type.meta, color = palette.textDim, partsKept = true)
    }
}

private fun againstWord(partner: Partner) = when (partner) {
    Partner.Newer -> Res.string.trends_against_newer
    Partner.Even -> Res.string.trends_against_even
    Partner.Better -> Res.string.trends_against_better
}
