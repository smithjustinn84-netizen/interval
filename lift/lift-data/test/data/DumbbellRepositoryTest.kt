package dev.justinsmith.lift.data

import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.Side
import dev.justinsmith.lift.fakes.FakeBandDao
import dev.justinsmith.lift.fakes.FakeBellDao
import dev.justinsmith.lift.fakes.FakeCustomExerciseDao
import dev.justinsmith.lift.fakes.FakeCustomProgramDao
import dev.justinsmith.lift.fakes.FakeFollowingDao
import dev.justinsmith.lift.fakes.FakeLiftImportDao
import dev.justinsmith.lift.fakes.FakeSessionDao
import dev.justinsmith.lift.fakes.logSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Dumbbells through Lift's storage: a set done with them, the sizes owned, and an import's. */
class DumbbellRepositoryTest {
    private var now = 1_000L
    private val sessionDao = FakeSessionDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val followingDao = FakeFollowingDao()
    private val programDao = FakeCustomProgramDao(followingDao)
    private val exerciseDao = FakeCustomExerciseDao()
    private val bandDao = FakeBandDao(sessionDao)
    private val bellDao = FakeBellDao()
    private val repository = LiftRepository(
        sessionDao,
        bellDao,
        followingDao,
        programDao,
        exerciseDao,
        bandDao,
        FakeLiftImportDao(sessionDao, bellDao, followingDao, programDao, exerciseDao, bandDao),
        scope,
        clock = { now },
    )

    @Test
    fun `a dumbbell set keeps one dumbbell's weight and how many were held`() = runTest {
        repository.sessions.startSession()
        repository.sets.logSet(BuiltInExercise.DumbbellBenchPress, Load.Dumbbell(20.0), 10, null)
        repository.sets.logSet(BuiltInExercise.DumbbellSplitSquat, Load.Dumbbell(12.5, double = true), 8, Side.Left)
        repository.sets.logSet(BuiltInExercise.DumbbellRow, Load.Dumbbell(22.5, double = true), 8, Side.Right)
        val (bench, split, row) = assertNotNull(repository.sessions.active.value).sets
        // The bench press is only ever done with two; a split squat keeps its side with both held; a row takes one.
        assertEquals(Load.Dumbbell(20.0, double = true), bench.load)
        assertEquals(400.0, bench.tonnageKg)
        assertEquals(Load.Dumbbell(12.5, double = true), split.load)
        assertEquals(Side.Left, split.side)
        assertEquals(Load.Dumbbell(22.5), row.load)
        assertEquals(Side.Right, row.side)
    }

    @Test
    fun `the dumbbells owned are kept by size lightest first`() = runTest {
        assertTrue(repository.gear.dumbbells.value.isEmpty())
        repository.gear.setDumbbell(12.5, owned = true)
        repository.gear.setDumbbell(5.0, owned = true)
        repository.gear.setDumbbell(12.5, owned = true)
        assertEquals(listOf(5.0, 12.5), repository.gear.dumbbells.value)
        repository.gear.setDumbbell(5.0, owned = false)
        assertEquals(listOf(12.5), repository.gear.dumbbells.value)
        // The bells are their own list.
        assertTrue(repository.gear.bells.value.isEmpty())
    }

    @Test
    fun `an import adds the dumbbells it names to those owned`() = runTest {
        repository.gear.setDumbbell(10.0, owned = true)
        repository.importAll(LiftImport(dumbbellsKg = listOf(10.0, 15.0)))
        assertEquals(listOf(10.0, 15.0), repository.gear.dumbbells.value)
    }
}
