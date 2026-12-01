@file:OptIn(ExperimentalCoroutinesApi::class)

package dev.justinsmith.interval.workout

import dev.justinsmith.interval.fakes.FakeStorage
import dev.justinsmith.interval.fakes.FixedTimestampFormatter
import dev.justinsmith.interval.fakes.MainDispatcherTest
import dev.justinsmith.interval.fakes.RecordingBackgroundWorkout
import dev.justinsmith.interval.fakes.RecordingCuePlayer
import dev.justinsmith.interval.fakes.RecordingHealthStore
import dev.justinsmith.interval.model.Sport
import dev.justinsmith.interval.platform.Beep
import dev.justinsmith.interval.platform.HealthMove
import dev.justinsmith.interval.platform.HealthStatus
import dev.justinsmith.interval.platform.HealthWorkoutKind
import dev.justinsmith.interval.platform.Speech
import dev.justinsmith.interval.timer.Activity
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.SparringSetup
import dev.justinsmith.lift.fakes.FakeLiftStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A workout of sparring, start to summary: its cues, the class it logs and what the health store is told. */
class SparringSessionTest : MainDispatcherTest(StandardTestDispatcher()) {
    /** The wall clock, moved on with the ticker's time so the course has its lengths. */
    private var now = NOW
    private val repository = FakeStorage().repository(now = { now })
    private val lifts = FakeLiftStorage().repository()
    private val player = RecordingCuePlayer()
    private val health = RecordingHealthStore(HealthStatus.Connected)
    private val tickers = mutableListOf<WorkoutTicker>()
    private val today = FixedTimestampFormatter.dayNumber(NOW)

    @AfterTest
    fun closeTickers() = tickers.forEach(WorkoutTicker::close)

    /** A session open on [config], no get ready: two three-minute rounds with half a minute between unless said. */
    private fun TestScope.sparring(config: IntervalConfig = SparringSetup(180, 30, 2).config): WorkoutSession {
        repository.settings.updateConfig { config.copy(prepSeconds = 0) }
        val scope =
            CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext.job))
        val ticker = WorkoutTicker(testScheduler.timeSource, scope).also { tickers += it }
        return with(repository) {
            val recorder =
                WorkoutRecorder(history, presets, flows, settings, lifts.sessions, FixedTimestampFormatter, {
                    now
                }, health)
            WorkoutSession(settings, settings, player, {
                now
            }, RecordingBackgroundWorkout(), recorder, ticker, flows, presets)
        }.apply { open(1L) }
    }

    private fun TestScope.run(millis: Long) {
        now += millis
        advanceTimeBy(millis + WorkoutTicker.TICK_MILLIS)
        runCurrent()
    }

    @Test
    fun `rounds start and end on the bell by their number with a minute and ten seconds called`() = runTest(
        dispatcher,
    ) {
        val session = sparring()
        run(WHOLE_MILLIS)
        assertTrue(checkNotNull(session.state.value).engine.isDone)

        assertEquals(4, player.beeps.count { it == Beep.Bell }, "two rounds started, one rested after, one ended it")
        assertEquals(2, player.beeps.count { it == Beep.Warning })
        assertFalse(Beep.Work in player.beeps)
        assertFalse(Beep.Halfway in player.beeps)
        val said = player.spoken.filterNot { it is Speech.Countdown }
        assertEquals(
            listOf(
                Speech.Round(1),
                Speech.Left(1),
                Speech.Rest,
                Speech.Round(2, last = true),
                Speech.Left(1),
                Speech.Finished,
            ),
            said,
        )
    }

    @Test
    fun `a finished one is the day's class and martial arts to the health store`() = runTest(dispatcher) {
        val session = sparring()
        // An interval at a time, so each stretch of the course closes at its own moment.
        run(180_000)
        run(30_000)
        run(180_000)

        assertEquals(today, checkNotNull(session.state.value).classLogged)
        val logged = repository.history.sportDays.value.single()
        assertEquals(Sport.Bjj to today, logged.sport to logged.epochDay)
        val workout = health.workouts.single()
        assertEquals(HealthWorkoutKind.MartialArts, workout.kind)
        assertEquals(setOf(HealthMove.Other, HealthMove.Rest), workout.segments.map { it.move }.toSet())
    }

    @Test
    fun `the summary's undo takes the class back and keeps the workout`() = runTest(dispatcher) {
        val session = sparring()
        run(WHOLE_MILLIS)
        session.unlogClass()

        assertNull(checkNotNull(session.state.value).classLogged)
        assertTrue(repository.history.sportDays.value.isEmpty())
        assertEquals(1, repository.history.history.value.size)
    }

    @Test
    fun `a day with its class logged already is logged no second time and says nothing`() = runTest(dispatcher) {
        repository.history.logSport(Sport.Bjj, today)
        val session = sparring()
        run(WHOLE_MILLIS)

        assertNull(checkNotNull(session.state.value).classLogged)
        assertEquals(1, repository.history.sportDays.value.size)
    }

    @Test
    fun `one ended inside two minutes of work is a workout and no class`() = runTest(dispatcher) {
        // Minute rounds, of a preset of the user's own: one done, and the second left a few seconds in.
        val session =
            sparring(IntervalConfig(workSeconds = 60, restSeconds = 30, rounds = 5, activity = Activity.Grappling))
        run(95_000)
        session.end()

        assertNull(checkNotNull(session.state.value).classLogged)
        assertTrue(repository.history.sportDays.value.isEmpty())
        assertEquals(1, repository.history.history.value.size)
    }

    private companion object {
        /** A moment well into a day, so the day it falls on is one the test names. */
        const val NOW = 20_000L * 86_400_000L + 3_600_000L
        const val WHOLE_MILLIS = (180 + 30 + 180) * 1_000L
    }
}
