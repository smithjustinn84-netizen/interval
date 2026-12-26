package dev.justinsmith.interval.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.justinsmith.interval.platform.heartRateZone

/**
 * The heart rate of something finished, for the card it is given: the average read out as the live card reads a beat,
 * held still, with its zone; the [caption] under it (the peak, how far it fell, what it cost); then, with [samples],
 * the heart rate drawn over the session, a band a round ([marks]), and its time in each zone. A strength session, a
 * workout and a class, on their summaries and their pages in the Log, all show it so.
 */
@Composable
fun HeartSummary(
    average: Int?,
    samples: List<Int>?,
    maxBpm: Int,
    caption: String?,
    modifier: Modifier = Modifier,
    marks: List<ClosedFloatingPointRange<Float>> = emptyList(),
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.space12)) {
        Column {
            if (average != null) {
                HeartReading(
                    average,
                    heartRateZone(average, maxBpm, LocalRestingHeartRate.current),
                    onWorkoutGround = false,
                    beating = false,
                )
            }
            caption?.let {
                JoinedText(
                    it,
                    style = IntervalTheme.type.meta,
                    color = IntervalTheme.palette.textDim,
                    modifier = Modifier.padding(top = Spacing.space4),
                )
            }
        }
        if (!samples.isNullOrEmpty()) {
            ScaledHeartRateChart(samples, maxBpm = maxBpm, marks = marks)
            ZoneBreakdown(samples, maxBpm = maxBpm)
        }
    }
}
