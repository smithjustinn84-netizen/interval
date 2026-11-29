package dev.justinsmith.lift.today

import dev.justinsmith.lift.domain.Block
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.domain.builtInPrograms
import kotlin.test.Test
import kotlin.test.assertEquals

class ProgramHeroArtTest {
    private val sampleProgram = builtInPrograms.first()

    private fun dayOf(vararg blocks: Block): ProgramDay =
        ProgramDay(program = sampleProgram, number = 1, week = 1, blocks = blocks.toList())

    @Test
    fun `program day hero art follows its dominant equipment`() {
        val kbDay = dayOf(Block(BuiltInExercise.TwoHandSwing, rounds = 5, reps = 10))
        val bbDay = dayOf(Block(BuiltInExercise.BarbellBackSquat, rounds = 5, reps = 5))
        val bwDay = dayOf(Block(BuiltInExercise.PushUp, rounds = 3, reps = 10))
        val mixedBarbell = dayOf(
            Block(BuiltInExercise.BarbellDeadlift, rounds = 3, reps = 5),
            Block(BuiltInExercise.PullUp, rounds = 3, reps = 8),
        )

        assertEquals(ProgramArt.Kettlebell, kbDay.heroArt())
        assertEquals(ProgramArt.Barbell, bbDay.heroArt())
        assertEquals(ProgramArt.Bodyweight, bwDay.heroArt())
        assertEquals(ProgramArt.Barbell, mixedBarbell.heroArt())
        assertEquals(ProgramArt.Kettlebell, (null as ProgramDay?).heroArt())
    }
}
