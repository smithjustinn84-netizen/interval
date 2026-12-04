package dev.justinsmith.lift.acceptance

import kotlin.test.Test

/**
 * A session with a heart-rate sensor paired: its page follows the sensor, and a rest says how the heart stands for
 * the next set, ready once it is down in an easy zone. The JVM's sensor is one in memory, told what it reads.
 */
class LiftHeartRateAcceptanceTest {
    @Test
    fun `a session follows the sensor and its rest says when the heart is ready`() = liftScenario {
        haveSensorPaired()
        startSession()
        heartBeatsAt(120)
        seeSessionHeartRate(bpm = 120, zone = 2)

        logNextSet()
        heartBeatsAt(175)
        seeRestHeart(bpm = 175, standing = "high")
        heartBeatsAt(150)
        seeRestHeart(bpm = 150, standing = "easing")
        heartBeatsAt(125)
        seeRestHeart(bpm = 125, standing = "ready")
    }

    @Test
    fun `a session finished lets the sensor go`() = liftScenario {
        haveSensorPaired()
        startSession()
        heartRateIsStreamed()
        logNextSet()
        finish()
        heartRateIsStreamed(false)
    }
}
