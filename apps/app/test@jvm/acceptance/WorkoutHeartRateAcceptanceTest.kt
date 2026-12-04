package dev.justinsmith.interval.acceptance

import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds

/**
 * A workout run with a heart-rate sensor paired: the readout follows the sensor and says its zone, a sensor that
 * drops out leaves the readout without a number and the workout running, and the summary and the Log's page of
 * the workout have its heart rate. The JVM's sensor is one in memory, told what it reads (ClassSteps.kt).
 */
class WorkoutHeartRateAcceptanceTest {
    @Test
    fun `a workout run with the sensor shows its heart rate live and keeps it`() = acceptanceScenario {
        haveSensorPaired()
        openTimer()
        startWorkout()
        skipPhase()
        seePhase("Work")

        heartBeatsFor(20.seconds, bpm = 142)
        seeWorkoutHeartRate(bpm = 142, zone = 3)
        heartBeatsFor(20.seconds, bpm = 160)
        seeWorkoutHeartRate(bpm = 160, zone = 4)

        sensorDropsOut()
        seeNoWorkoutHeartRate()
        letTimePass(5.seconds)
        seeRunning()

        // On to the end of the eight rounds of 30 s on and seven rests of 15 s between them.
        heartBeatsFor((8 * 30 + 7 * 15 - 45).seconds, bpm = 150)
        see("Saved to your log")
        seeHeartCard(peak = 160)
        closeSummary()
        leaveTimer()

        openTab("Log")
        openWorkoutUnderToday("30s on · 15s off · ×8")
        seeHeartCard(peak = 160)
    }

    @Test
    fun `a workout run with no sensor paired shows no heart rate`() = acceptanceScenario {
        openTimer()
        startWorkout()
        skipPhase()
        seePhase("Work")
        letTimePass(5.seconds)
        seeNoWorkoutHeartRate()
    }
}
