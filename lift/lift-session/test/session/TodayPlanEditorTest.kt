package dev.justinsmith.lift.session

import dev.justinsmith.lift.domain.BlockKind
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.ProgramId
import dev.justinsmith.lift.domain.ProgramKey
import dev.justinsmith.lift.domain.otherAbcProtocol
import dev.justinsmith.lift.domain.program
import dev.justinsmith.lift.fakes.FakeLiftStorage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Today's plan on a program day: each change kept with the session, built on the one before. */
class TodayPlanEditorTest {
    private val repository = FakeLiftStorage().repository()
    private val editor = TodayPlanEditor(repository.sets, repository.programs, repository.gear)
    private val goblets = ProgramKey.BuiltIn(ProgramId.GobletSquatRow)

    private val blocks get() = assertNotNull(repository.sessions.active.value?.plan).blocks

    private fun startDay() {
        repository.programs.follow(goblets)
        repository.sessions.startSession(goblets)
    }

    @Test
    fun `a block changed skipped and planned again is kept with the session`() {
        startDay()
        // Today's plan is the day's as written until something changes it.
        val rounds = assertNotNull(repository.programs.programDay.value).today.blocks.first().block.rounds

        editor.changeBlock(0) { it.copy(rounds = it.rounds + 1) }
        assertEquals(rounds + 1, blocks.first().block.rounds)

        editor.skipBlock(0)
        assertTrue(blocks.first().skipped)
        editor.unskipBlock(0)
        assertTrue(!blocks.first().skipped)
    }

    @Test
    fun `another lift swapped in takes the block's sets still to do`() {
        startDay()
        editor.swapBlock(0, BuiltInExercise.FrontSquat)
        assertEquals(BuiltInExercise.FrontSquat, blocks.first().block.exercise)
    }

    @Test
    fun `the next load stepped twice builds on the first step`() {
        startDay()
        val start = assertNotNull(editor.next(repository.sessions.active.value, emptyList(), SetDraft())).load.kg

        editor.stepNextLoad(1, emptyList(), SetDraft())
        val once = assertNotNull(editor.next(repository.sessions.active.value, emptyList(), SetDraft())).load.kg
        editor.stepNextLoad(1, emptyList(), SetDraft())
        val twice = assertNotNull(editor.next(repository.sessions.active.value, emptyList(), SetDraft())).load.kg

        assertTrue(start < once && once < twice)
        assertEquals(twice, blocks.first().block.load?.kg)
    }

    private val upNext get() = editor.next(repository.sessions.active.value, emptyList(), SetDraft())

    @Test
    fun `the next set's reps stepped are for that set alone and change nothing planned`() {
        startDay()
        editor.stepNextCount(-1, assertNotNull(upNext))
        editor.stepNextCount(-1, assertNotNull(upNext))
        assertEquals(8 to 10, assertNotNull(upNext).let { it.set.reps to it.planned })
        // Nothing of today's plan is written, so there is nothing to keep once the day is finished.
        assertNull(repository.sessions.active.value?.plan)

        repository.sets.logSet(BuiltInExercise.GobletSquat, Load.Bell(16.0), 8, null)
        assertEquals(2 to 10, assertNotNull(upNext).let { it.number to it.set.reps })
    }

    @Test
    fun `reps stepped give way to the block's reps changed in today's plan`() {
        startDay()
        editor.stepNextCount(1, assertNotNull(upNext))
        assertEquals(11, upNext?.set?.reps)
        editor.changeBlock(0) { it.copy(reps = 12) }
        assertEquals(12, upNext?.set?.reps)
    }

    @Test
    fun `reps step down to one and no further`() {
        startDay()
        repeat(20) { editor.stepNextCount(-1, assertNotNull(upNext)) }
        assertEquals(1, upNext?.set?.reps)
    }

    @Test
    fun `an EMOM's reps are every minute's and don't step`() {
        val bjj = ProgramKey.BuiltIn(ProgramId.BjjKettlebell)
        repository.programs.follow(bjj)
        repository.sessions.startSession(bjj)
        val planned = assertNotNull(upNext).set.reps
        editor.stepNextCount(1, assertNotNull(upNext))
        assertEquals(planned, upNext?.set?.reps)
    }

    @Test
    fun `a free session has nothing up next and no plan to change`() {
        repository.sessions.startSession(null)
        assertNull(editor.next(repository.sessions.active.value, emptyList(), SetDraft()))

        editor.changeBlock(0) { it.copy(rounds = it.rounds + 1) }
        assertNull(repository.sessions.active.value?.plan)
    }

    @Test
    fun `the ABC on the minute taken as many as you can changes today's plan and never the program`() {
        val bjj = ProgramKey.BuiltIn(ProgramId.BjjKettlebell)
        repository.programs.follow(bjj)
        repository.sessions.startSession(bjj)
        editor.changeBlock(0) { it.otherAbcProtocol() ?: it }

        assertEquals(BlockKind.Density to 15, blocks.single().block.let { it.kind to it.rounds })
        val day = assertNotNull(repository.programs.programDay.value)
        assertEquals(BlockKind.Emom, day.program.day(1).blocks.single().kind)
        assertEquals(15, editor.next(repository.sessions.active.value, emptyList(), SetDraft())?.densityMinutes)
        assertEquals(program(ProgramId.BjjKettlebell), day.program)
    }
}
