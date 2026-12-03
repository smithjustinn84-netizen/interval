package dev.justinsmith.interval.platform

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Counts what a [Ducker] asks of the platform, and says whether the others are quiet now. */
private class RecordingFocus : AudioFocus {
    var requests = 0
    var held = false

    override fun request() {
        requests++
        held = true
    }

    override fun abandon() {
        held = false
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DuckerTest {
    private val focus = RecordingFocus()

    private fun TestScope.ducker() = Ducker(focus, backgroundScope)

    private fun TestScope.after(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    @Test
    fun `a tone quietens the others until a moment after it ends`() = runTest {
        val ducker = ducker()
        ducker.tone(200)
        assertEquals(true, focus.held)
        after(200 + Ducker.LINGER_MILLIS - 1)
        assertEquals(true, focus.held)
        after(1)
        assertEquals(false, focus.held)
    }

    @Test
    fun `a countdown's beeps a second apart are one stretch of quiet`() = runTest {
        val ducker = ducker()
        repeat(3) {
            ducker.tone(60)
            after(1_000)
            assertEquals(true, focus.held)
        }
        assertEquals(1, focus.requests)
        after(Ducker.LINGER_MILLIS)
        assertEquals(false, focus.held)
    }

    @Test
    fun `a line keeps the others quiet until it is said`() = runTest {
        val ducker = ducker()
        val line = ducker.speechStarted()
        after(5_000)
        assertEquals(true, focus.held)
        ducker.speechEnded(line)
        after(Ducker.LINGER_MILLIS - 1)
        assertEquals(true, focus.held)
        after(1)
        assertEquals(false, focus.held)
    }

    @Test
    fun `a tone during a line leaves the quiet to the line`() = runTest {
        val ducker = ducker()
        val line = ducker.speechStarted()
        ducker.tone(60)
        after(60 + Ducker.LINGER_MILLIS)
        assertEquals(true, focus.held)
        ducker.speechEnded(line)
        after(Ducker.LINGER_MILLIS)
        assertEquals(false, focus.held)
    }

    @Test
    fun `a line cut short ending late does not end the quiet of the one that cut it`() = runTest {
        val ducker = ducker()
        val first = ducker.speechStarted()
        val second = ducker.speechStarted()
        ducker.speechEnded(first)
        after(Ducker.LINGER_MILLIS)
        assertEquals(true, focus.held)
        ducker.speechEnded(second)
        after(Ducker.LINGER_MILLIS)
        assertEquals(false, focus.held)
    }

    @Test
    fun `a line never heard to end gives the others back in the end`() = runTest {
        val ducker = ducker()
        ducker.speechStarted()
        after(Ducker.SPEECH_CEILING_MILLIS - 1)
        assertEquals(true, focus.held)
        after(1)
        assertEquals(false, focus.held)
    }

    @Test
    fun `released while quiet it gives the others back at once`() = runTest {
        val ducker = ducker()
        ducker.tone(200)
        ducker.release()
        assertEquals(false, focus.held)
    }

    @Test
    fun `a tone through the ducking player is played and quietens the others`() = runTest {
        val played = mutableListOf<Tone>()
        val inner = object : TonePlayer {
            override fun play(tone: Tone) {
                // Quiet before the tone sounds, not after.
                assertEquals(true, focus.held)
                played += tone
            }
        }
        DuckingTonePlayer(inner, ducker()).play(ToneSynth.work)
        assertEquals(listOf(ToneSynth.work), played)
        after(ToneSynth.work.millis + Ducker.LINGER_MILLIS)
        assertEquals(false, focus.held)
    }
}
