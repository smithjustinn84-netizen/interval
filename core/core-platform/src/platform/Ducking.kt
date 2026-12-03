package dev.justinsmith.interval.platform

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The platform's way to have other apps' sound (music, a podcast) turned down under the app's own, and given back:
 * Android's transient audio focus that may duck, iOS's audio session made active with ducking. The desktop has
 * none. Implementations swallow platform failures: a cue over music at full volume is still a cue.
 */
interface AudioFocus {
    /** Turns the others down. Asked only while they aren't already. */
    fun request()

    /** Gives the others their volume back. */
    fun abandon()
}

/**
 * Keeps other apps' sound turned down while the app's cues play, and for [LINGER_MILLIS] after the last, so a
 * countdown's beeps, the phase's tone and the line that names it are one stretch of quiet rather than the music
 * pumping at each. One per process, under the [TonePlayer] ([DuckingTonePlayer]) and the platform's [Speaker],
 * which tells it as a line starts and, by the engine's word, ends. Every call is on the main thread.
 */
class Ducker(
    private val focus: AudioFocus,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    private var held = false

    // The line being said, by the number speechStarted gave it; null between lines.
    private var speaking: Int? = null
    private var lines = 0
    private var letGo: Job? = null

    /** A tone of [millis] is about to play. */
    fun tone(millis: Int) {
        hold()
        // A line being said ends the quiet itself, later than this tone would.
        if (speaking == null) letGoAfter(millis + LINGER_MILLIS)
    }

    /**
     * A line is about to be said, over any still being said. Gives the number to hand [speechEnded] once the
     * engine says it is over; should it never say, the quiet ends after [SPEECH_CEILING_MILLIS].
     */
    fun speechStarted(): Int {
        val line = ++lines
        speaking = line
        hold()
        letGoAfter(SPEECH_CEILING_MILLIS)
        return line
    }

    /** The [line] is over: said, cut short or failed. One that another has cut short already changes nothing. */
    fun speechEnded(line: Int) {
        if (speaking != line) return
        speaking = null
        letGoAfter(LINGER_MILLIS)
    }

    /** Gives the others back now and stops. The container calls it on close. */
    fun release() {
        scope.cancel()
        abandon()
    }

    private fun hold() {
        if (held) return
        held = true
        focus.request()
    }

    private fun abandon() {
        if (!held) return
        held = false
        focus.abandon()
    }

    private fun letGoAfter(millis: Long) {
        letGo?.cancel()
        letGo = scope.launch {
            delay(millis)
            speaking = null
            abandon()
        }
    }

    companion object {
        /** How long the others stay down after a cue: past the second between a countdown's beeps. */
        const val LINGER_MILLIS = 1_200L

        /** The longest a line is waited on: longer than any the app says. */
        const val SPEECH_CEILING_MILLIS = 15_000L
    }
}

/** [tones] with the others turned down under each, through the process's [ducker]. */
class DuckingTonePlayer(private val tones: TonePlayer, private val ducker: Ducker) : TonePlayer {
    override fun play(tone: Tone) {
        ducker.tone(tone.millis)
        tones.play(tone)
    }

    override fun release() {
        tones.release()
        ducker.release()
    }
}
