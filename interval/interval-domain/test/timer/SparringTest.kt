package dev.justinsmith.interval.timer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The sparring timer: its setup, and what the engine says in a round of it. */
class SparringTest {
    private val sparring = SparringSetup(roundSeconds = 180, restSeconds = 30, rounds = 2).config.copy(prepSeconds = 0)

    /** Every cue of [config] run to its end in whole seconds, the start's first. */
    private fun cuesOf(config: IntervalConfig): List<Cue> {
        val start = WorkoutEngine.start(config)
        var state = start.state
        val cues = start.cues.toMutableList()
        while (!state.isDone) {
            val step = WorkoutEngine.tick(state, 1_000L)
            state = step.state
            cues += step.cues
        }
        return cues
    }

    @Test
    fun `the setup starts at five rounds of five minutes with a minute between`() {
        val config = SparringSetup().config
        assertEquals(listOf(300, 60, 5), listOf(config.workSeconds, config.restSeconds, config.rounds))
        assertTrue(config.isSparring)
        assertEquals(5 * 300 + 4 * 60, SparringSetup().totalSeconds)
        assertTrue(matRoundsIntervals.config.sameShape(config))
        assertTrue(matRoundsIntervals.config.isSparring)
    }

    @Test
    fun `a setup is held to what the sheet offers`() {
        assertEquals(SparringSetup(600, 120, 12), SparringSetup(900, 300, 40).valid())
        assertEquals(SparringSetup(120, 30, 1), SparringSetup(10, 0, 0).valid())
        assertEquals(SparringSetup(240, 60, 3), SparringSetup(290, 80, 3).valid())
    }

    @Test
    fun `each round starts with its number and the last says so`() {
        val starts = cuesOf(sparring).filterIsInstance<Cue.PhaseStarted>().filter { it.phase == Phase.Work }
        assertEquals(listOf(1, 2), starts.map { it.round })
        assertEquals(listOf(false, true), starts.map { it.lastRound })
    }

    @Test
    fun `a round calls its last minute and warns of its last ten seconds in place of halfway`() {
        val cues = cuesOf(sparring.copy(rounds = 1))
        assertEquals(listOf<Cue>(Cue.Left(1)), cues.filterIsInstance<Cue.Left>())
        assertEquals(1, cues.count { it == Cue.Warning })
        assertFalse(Cue.Halfway in cues)
        assertTrue(cues.indexOf(Cue.Left(1)) < cues.indexOf(Cue.Warning))
        assertTrue(cues.indexOf(Cue.Warning) < cues.indexOf(Cue.Countdown(3)))
    }

    @Test
    fun `a two minute round has no minute called`() {
        val cues = cuesOf(sparring.copy(workSeconds = 120, rounds = 1))
        assertTrue(cues.none { it is Cue.Left })
        assertEquals(1, cues.count { it == Cue.Warning })
    }

    @Test
    fun `the rest between rounds keeps its halfway and has no warning`() {
        val start = WorkoutEngine.start(sparring.copy(restSeconds = 60))
        val rest = WorkoutEngine.advance(start.state).state
        assertEquals(Phase.Rest, rest.phase)
        var state = rest
        val cues = mutableListOf<Cue>()
        while (state.phase == Phase.Rest) {
            val step = WorkoutEngine.tick(state, 1_000L)
            state = step.state
            cues += step.cues
        }
        assertTrue(Cue.Halfway in cues)
        assertFalse(Cue.Warning in cues)
    }

    @Test
    fun `no other activity is numbered or warned`() {
        val cues = cuesOf(sparring.copy(activity = Activity.General))
        assertTrue(cues.filterIsInstance<Cue.PhaseStarted>().all { it.round == null })
        assertFalse(Cue.Warning in cues)
        assertTrue(cues.none { it is Cue.Left })
        assertTrue(Cue.Halfway in cues)
    }

    @Test
    fun `sparring never rides along to a preset that names no activity`() {
        val onTimer = SparringSetup().config
        assertEquals(Activity.General, onTimer.withPreset(tabataIntervals).activity)
        assertEquals(Activity.Kettlebell, onTimer.withPreset(snatchIntervals).activity)
        assertEquals(Activity.Grappling, IntervalConfig().withPreset(matRoundsIntervals).activity)
        assertEquals(Activity.Rower, IntervalConfig(activity = Activity.Rower).withPreset(tabataIntervals).activity)
    }
}
