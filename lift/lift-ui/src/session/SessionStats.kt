package dev.justinsmith.lift.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.justinsmith.interval.platform.DEFAULT_MAX_BPM
import dev.justinsmith.interval.timer.formatElapsed
import dev.justinsmith.interval.ui.GroupLabel
import dev.justinsmith.interval.ui.HeartSummary
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.LocalWeightUnit
import dev.justinsmith.interval.ui.RowDivider
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StatFigure
import dev.justinsmith.interval.ui.StatTiles
import dev.justinsmith.interval.ui.countUp
import dev.justinsmith.lift.domain.LiftSession
import dev.justinsmith.lift.domain.PersonalRecord
import dev.justinsmith.lift.domain.formatGroupedNumber
import dev.justinsmith.lift.domain.tonnage
import dev.justinsmith.lift.ui.RecordRow
import dev.justinsmith.lift.ui.resources.Res
import dev.justinsmith.lift.ui.resources.session_heart_average_peak
import dev.justinsmith.lift.ui.resources.session_moved
import dev.justinsmith.lift.ui.resources.session_time
import dev.justinsmith.lift.ui.resources.summary_records
import dev.justinsmith.lift.ui.resources.summary_reps
import dev.justinsmith.lift.ui.unitLabel
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * A finished session's numbers: its time and reps, the weight moved, its heart rate once read from the health
 * store, then the [records] it set, if any, each tagged when [highlight]. The summary shows them as a session
 * ends, counting the three up from nothing as they arrive ([countUp]); its page in History shows them at once.
 * The heart rate's zones are worked out from [maxBpm].
 */
@Composable
fun SessionStats(
    session: LiftSession,
    records: List<PersonalRecord>,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    countUp: Boolean = false,
    maxBpm: Int = DEFAULT_MAX_BPM,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        // The weight counts up whole, and reads to the half once it has landed.
        val unit = LocalWeightUnit.current
        val tonnage = session.tonnage(unit)
        val whole = tonnage.roundToInt()
        val counted = countUp(whole, countUp)
        StatTiles(
            listOfNotNull(
                StatFigure(
                    stringResource(Res.string.session_time),
                    formatElapsed(countUp(session.elapsedSeconds(0), countUp)),
                ),
                StatFigure(
                    stringResource(Res.string.summary_reps),
                    formatGroupedNumber(countUp(session.reps, countUp).toDouble()),
                    share = REPS_SHARE,
                ),
                // Bands and bodyweight move no weight there is a figure for: "0 kg" would say the session was nothing.
                StatFigure(
                    stringResource(Res.string.session_moved),
                    formatGroupedNumber(if (counted == whole) tonnage else counted.toDouble()),
                    unit = unitLabel(unit),
                    share = MOVED_SHARE,
                ).takeIf { tonnage > 0 },
            ),
        )
        val average = session.averageBpm
        val peak = session.peakBpm
        if (average != null && peak != null) {
            ListCard {
                HeartSummary(
                    average,
                    session.heartRateSamples,
                    maxBpm,
                    caption = stringResource(Res.string.session_heart_average_peak, peak),
                    modifier = Modifier.padding(Spacing.space16),
                )
            }
        }
        if (records.isNotEmpty()) {
            GroupLabel(stringResource(Res.string.summary_records))
            ListCard {
                records.forEachIndexed { i, record ->
                    if (i > 0) RowDivider()
                    RecordRow(record, tagged = highlight)
                }
            }
        }
    }
}

/** The three tiles' parts of the row: "1,440 kg" is the longest of them, the reps the shortest. */
private const val REPS_SHARE = 0.75f
private const val MOVED_SHARE = 1.35f
