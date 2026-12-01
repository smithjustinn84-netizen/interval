package dev.justinsmith.interval.platform

import dev.justinsmith.interval.fakes.RecordingCuePlayer
import dev.justinsmith.interval.model.CueSettings
import dev.justinsmith.interval.timer.Cue
import dev.justinsmith.interval.timer.Phase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CuePlaybackTest {
    private val cues = listOf(
        Cue.Countdown(2),
        Cue.Halfway,
        Cue.PhaseStarted(Phase.Prep, lastRound = false),
        Cue.PhaseStarted(Phase.Work, lastRound = true),
        Cue.PhaseStarted(Phase.Rest, lastRound = false),
        Cue.PhaseStarted(Phase.WarmUp, lastRound = false),
        Cue.PhaseStarted(Phase.CoolDown, lastRound = false),
        Cue.PhaseStarted(Phase.SetRest, lastRound = false),
        Cue.PhaseStarted(Phase.Work, lastRound = false, set = 2),
        Cue.PhaseStarted(Phase.SetRest, lastRound = false, block = 2),
        Cue.PhaseStarted(Phase.Work, lastRound = false, block = 2),
        Cue.Left(5),
        Cue.Warning,
        Cue.Finished,
    )

    /** Every combination of the four switches. */
    private val everySetting = (0 until 16).map { bits ->
        fun on(bit: Int) = (bits and bit) != 0
        CueSettings(sound = on(1), voice = on(2), halfway = on(4), vibrate = on(8))
    }

    private fun played(cue: Cue, settings: CueSettings) = RecordingCuePlayer().also { playCue(cue, settings, it) }

    @Test
    fun `a cap's end says its rounds before the next line but never before a count`() {
        val player = RecordingCuePlayer()
        playCue(Cue.Countdown(1), CueSettings(), player, capOver = 7)
        playCue(Cue.PhaseStarted(Phase.Rest, lastRound = false), CueSettings(), player, capOver = 7)
        assertEquals(listOf(Speech.Countdown(1), Speech.CapOver(7, Speech.Rest)), player.spoken)
    }

    private fun sparred(cue: Cue) = RecordingCuePlayer().also { playCue(cue, CueSettings(), it, sparring = true) }

    @Test
    fun `a round of sparring starts on the bell by its number`() {
        val third = sparred(Cue.PhaseStarted(Phase.Work, lastRound = false, round = 3))
        assertEquals(listOf(Beep.Bell), third.beeps)
        assertEquals(listOf<Speech>(Speech.Round(3)), third.spoken)
        assertEquals(listOf(Haptic.Work), third.haptics)
        val last = sparred(Cue.PhaseStarted(Phase.Work, lastRound = true, round = 5))
        assertEquals(listOf<Speech>(Speech.Round(5, last = true)), last.spoken)
    }

    @Test
    fun `a round of sparring ends on the bell into the rest and at the end`() {
        val rest = sparred(Cue.PhaseStarted(Phase.Rest, lastRound = false))
        assertEquals(listOf(Beep.Bell), rest.beeps)
        assertEquals(listOf<Speech>(Speech.Rest), rest.spoken)
        val done = sparred(Cue.Finished)
        assertEquals(listOf(Beep.Bell), done.beeps)
        assertEquals(listOf<Speech>(Speech.Finished), done.spoken)
        assertEquals(listOf(Beep.Start), sparred(Cue.PhaseStarted(Phase.Prep, lastRound = false)).beeps)
        assertEquals(listOf(Beep.Countdown), sparred(Cue.Countdown(2)).beeps)
    }

    @Test
    fun `the last ten seconds knock and buzz without a word`() {
        val player = sparred(Cue.Warning)
        assertEquals(listOf(Beep.Warning), player.beeps)
        assertEquals(listOf(Haptic.Countdown), player.haptics)
        assertTrue(player.spoken.isEmpty())
    }

    @Test
    fun `minutes left are said`() {
        assertEquals(listOf<Speech>(Speech.Left(1)), played(Cue.Left(1), CueSettings()).spoken)
    }

    @Test
    fun `no output plays while its switch is off`() {
        for (settings in everySetting) {
            for (cue in cues) {
                val player = played(cue, settings)
                if (!settings.sound) assertTrue(player.beeps.isEmpty(), "$cue beeped with sound off")
                if (!settings.voice) assertTrue(player.spoken.isEmpty(), "$cue spoke with voice off")
                if (!settings.vibrate) assertTrue(player.haptics.isEmpty(), "$cue vibrated with vibration off")
            }
        }
    }

    @Test
    fun `with everything on each cue plays its beep and line and the phases their buzz`() {
        val on = CueSettings()
        with(played(Cue.Countdown(2), on)) {
            assertEquals(listOf(Beep.Countdown), beeps)
            assertEquals(listOf<Speech>(Speech.Countdown(2)), spoken)
            assertEquals(listOf(Haptic.Countdown), haptics)
        }
        with(played(Cue.PhaseStarted(Phase.Work, lastRound = true), on)) {
            assertEquals(listOf(Beep.Work), beeps)
            assertEquals(listOf<Speech>(Speech.Work(lastRound = true)), spoken)
            assertEquals(listOf(Haptic.Work), haptics)
        }
        with(played(Cue.PhaseStarted(Phase.Prep, lastRound = false), on)) {
            assertEquals(listOf(Beep.Start), beeps)
            assertEquals(listOf<Speech>(Speech.GetReady), spoken)
            assertTrue(haptics.isEmpty())
        }
        with(played(Cue.PhaseStarted(Phase.WarmUp, lastRound = false), on)) {
            assertEquals(listOf(Beep.Start), beeps)
            assertEquals(listOf<Speech>(Speech.WarmUp), spoken)
            assertTrue(haptics.isEmpty())
        }
        with(played(Cue.PhaseStarted(Phase.CoolDown, lastRound = false), on)) {
            assertEquals(listOf(Beep.Rest), beeps)
            assertEquals(listOf<Speech>(Speech.CoolDown), spoken)
            assertEquals(listOf(Haptic.Rest), haptics)
        }
        with(played(Cue.PhaseStarted(Phase.SetRest, lastRound = false), on)) {
            assertEquals(listOf(Beep.Rest), beeps)
            assertEquals(listOf<Speech>(Speech.SetRest), spoken)
            assertEquals(listOf(Haptic.Rest), haptics)
        }
        with(played(Cue.PhaseStarted(Phase.Work, lastRound = false, set = 2), on)) {
            assertEquals(listOf(Beep.Work), beeps)
            assertEquals(listOf<Speech>(Speech.Work(lastRound = false, set = 2)), spoken)
        }
        with(played(Cue.Finished, on)) {
            assertEquals(listOf(Beep.Finished), beeps)
            assertEquals(listOf<Speech>(Speech.Finished), spoken)
            assertEquals(listOf(Haptic.Finished), haptics)
        }
    }

    @Test
    fun `halfway beeps when sound is on and is spoken only without sound`() {
        with(played(Cue.Halfway, CueSettings())) {
            assertEquals(listOf(Beep.Halfway), beeps)
            assertTrue(spoken.isEmpty())
        }
        with(played(Cue.Halfway, CueSettings(sound = false))) {
            assertTrue(beeps.isEmpty())
            assertEquals(listOf<Speech>(Speech.Halfway), spoken)
        }
    }

    @Test
    fun `halfway is silent when its own switch is off`() {
        val player = played(Cue.Halfway, CueSettings(halfway = false))
        assertTrue(player.beeps.isEmpty() && player.spoken.isEmpty() && player.haptics.isEmpty())
    }

    @Test
    fun `a block's start and the rest before it say the block`() {
        with(played(Cue.PhaseStarted(Phase.SetRest, lastRound = false, block = 2), CueSettings())) {
            assertEquals(listOf(Beep.Rest), beeps)
            assertEquals(listOf<Speech>(Speech.BlockRest(2)), spoken)
            assertEquals(listOf(Haptic.Rest), haptics)
        }
        with(played(Cue.PhaseStarted(Phase.Work, lastRound = false, set = 1, block = 2), CueSettings())) {
            assertEquals(listOf<Speech>(Speech.Work(lastRound = false, set = 1, block = 2)), spoken)
        }
    }

    @Test
    fun `a work with a change of hands says so and nothing else does`() {
        val player = RecordingCuePlayer()
        playCue(Cue.PhaseStarted(Phase.Work, lastRound = false), CueSettings(), player, switchHands = true)
        playCue(Cue.PhaseStarted(Phase.Rest, lastRound = false), CueSettings(), player, switchHands = true)
        assertEquals(listOf(Speech.Work(lastRound = false, switchHands = true), Speech.Rest), player.spoken)
    }
}
