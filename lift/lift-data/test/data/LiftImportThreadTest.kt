@file:OptIn(ExperimentalCoroutinesApi::class)

package dev.justinsmith.lift.data

import dev.justinsmith.interval.fakes.CountingList
import dev.justinsmith.lift.domain.LiftSession
import dev.justinsmith.lift.fakes.FakeLiftStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Where an import's rows are made: a large one must not hold up the thread that asked for it. */
class LiftImportThreadTest {
    @Test
    fun `an import is mapped on the storage scope and not the caller's thread`() = runTest {
        val storageScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val repository = FakeLiftStorage().repository(scope = storageScope)
        val sessions = CountingList(listOf(LiftSession("s1", 0, 1_000, "Swings", emptyList())))
        advanceUntilIdle()

        launch(UnconfinedTestDispatcher(testScheduler)) { repository.importAll(LiftImport(sessions)) }
        assertEquals(0, sessions.reads)

        advanceUntilIdle()
        assertTrue(sessions.reads > 0)
    }
}
