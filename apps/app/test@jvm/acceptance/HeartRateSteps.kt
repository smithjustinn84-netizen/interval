package dev.justinsmith.interval.acceptance

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

// The heart rate through a workout, beside the class's steps (ClassSteps.kt, which pair the sensor and make it
// beat): what the readout, the summary and the Log's page say of it.

/**
 * Time passes with the sensor reading the heart at [bpm], once a second as a real one does. The wall clock moves
 * with the workout's here, as on a phone: the workout places each reading by it, where [letTimePass] moves the
 * workout's time alone.
 */
fun IntervalAcceptanceDriver.heartBeatsFor(duration: Duration, bpm: Int) {
    heartRateIsStreamed()
    repeat(duration.inWholeSeconds.toInt()) {
        val taken = heart.taken
        heart.emitBpm(bpm)
        waitFor("the reading of $bpm taken") { heart.taken > taken || heart.collectors == 0 }
        app.clock.addAndGet(1.seconds.inWholeMilliseconds)
        letTimePass(1.seconds)
    }
}

/** The running workout's readout shows the heart rate at [bpm], in [zone], which it names. */
fun IntervalAcceptanceDriver.seeWorkoutHeartRate(bpm: Int, zone: Int) =
    see(hasContentDescription("$bpm beats per minute, Zone $zone, ", substring = true))

/** The readout shows no heart rate: the sensor reads nothing. */
fun IntervalAcceptanceDriver.seeNoWorkoutHeartRate() =
    seeNo(hasContentDescription("beats per minute, Zone", substring = true))

/** The heart card of a summary or a workout's page: its average over the workout, its peak and its heart load. */
fun IntervalAcceptanceDriver.seeHeartCard(peak: Int) {
    see(hasText("Average · $peak peak", substring = true))
    see(hasText("Heart load", substring = true))
}
