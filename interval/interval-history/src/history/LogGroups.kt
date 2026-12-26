package dev.justinsmith.interval.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.justinsmith.interval.history.resources.Res
import dev.justinsmith.interval.history.resources.history_done_week
import dev.justinsmith.interval.history.resources.history_earlier
import dev.justinsmith.interval.ui.GroupLabel
import org.jetbrains.compose.resources.stringResource

/**
 * The log's days in their groups: on the week, this week's under "Done this week" and the rest under "Earlier";
 * on the month and all time, every day under no heading, as the summary above already says which.
 */
internal fun HistoryUiState.logGroups(): List<Pair<LogGroup?, List<HistorySection>>> {
    if (range != TrainingRange.Week) return listOf(null to sections)
    val (week, earlier) = sections.partition { it.dayNumber >= weekStart }
    return listOfNotNull(
        week.takeIf { it.isNotEmpty() }?.let { LogGroup.ThisWeek to it },
        earlier.takeIf { it.isNotEmpty() }?.let { LogGroup.Earlier to it },
    )
}

/** A group of the log's days on the week. */
internal enum class LogGroup { ThisWeek, Earlier }

/** A heading over a group of the log's days. */
@Composable
internal fun LogHeading(group: LogGroup, modifier: Modifier = Modifier) {
    GroupLabel(
        stringResource(
            when (group) {
                LogGroup.ThisWeek -> Res.string.history_done_week
                LogGroup.Earlier -> Res.string.history_earlier
            },
        ),
        modifier = modifier,
    )
}
