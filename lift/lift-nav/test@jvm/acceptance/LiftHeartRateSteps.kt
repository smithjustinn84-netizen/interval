package dev.justinsmith.lift.acceptance

import androidx.compose.ui.test.hasContentDescription
import dev.justinsmith.interval.platform.LiveHeartRateState

// The heart rate through a session, beside the driver: a sensor paired, what it reads, and what the session's
// page and its rest say of it.

/** A sensor is paired, within reach and not yet read. */
fun LiftAcceptanceDriver.haveSensorPaired() = app.heart.emit(LiveHeartRateState.Idle)

/** The session holds the sensor's stream for as long as it runs: [held], or let go. */
fun LiftAcceptanceDriver.heartRateIsStreamed(held: Boolean = true) =
    waitFor("the heart rate streamed: $held") { app.heart.started == held }

/** The sensor reads the heart at [bpm], once the session has reached for it. */
fun LiftAcceptanceDriver.heartBeatsAt(bpm: Int) {
    heartRateIsStreamed()
    app.heart.emitBpm(bpm)
}

/** The session's page shows the heart rate at [bpm], in [zone]. */
fun LiftAcceptanceDriver.seeSessionHeartRate(bpm: Int, zone: Int) =
    see(hasContentDescription("$bpm beats per minute, Zone $zone", substring = true))

/** The rest says the heart at [bpm] and how it stands for the next set: "high", "easing" or "ready". */
fun LiftAcceptanceDriver.seeRestHeart(bpm: Int, standing: String) =
    see(hasContentDescription("$bpm beats per minute, $standing"))
