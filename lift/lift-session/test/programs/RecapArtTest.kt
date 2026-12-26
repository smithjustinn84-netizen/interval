package dev.justinsmith.lift.programs

import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.SetLog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RecapArtTest {
    @Test
    fun `a heavier finishing set gains its weight whatever its reps did`() {
        assertEquals(LiftGain.Weight(8.0), gain(16.0, reps = 10, toKg = 24.0, toReps = 5))
    }

    @Test
    fun `a lighter finishing set is down by the weight`() {
        assertEquals(LiftGain.Weight(-8.0), gain(24.0, reps = 10, toKg = 16.0, toReps = 10))
    }

    @Test
    fun `at the same weight the reps say how far it came`() {
        assertEquals(LiftGain.Reps(5.0), gain(0.0, reps = 5, toKg = 0.0, toReps = 10))
    }

    @Test
    fun `a set that held says nothing`() {
        assertNull(gain(16.0, reps = 5, toKg = 16.0, toReps = 5))
    }

    private fun gain(kg: Double, reps: Int, toKg: Double, toReps: Int): LiftGain? = liftGain(
        SetLog.of(1, BuiltInExercise.TwoHandSwing, kg, reps, side = null, loggedAtEpochMillis = 0),
        SetLog.of(2, BuiltInExercise.TwoHandSwing, toKg, toReps, side = null, loggedAtEpochMillis = 1),
    )
}
