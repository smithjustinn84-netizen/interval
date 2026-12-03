package dev.justinsmith.interval.platform

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import co.touchlab.kermit.Logger

/**
 * Android's text-to-speech engine, over the application's [context]. Lines play on the music stream's
 * neighbour, the engine's default, and each cuts short the one before. The [ducker] keeps other apps' sound
 * turned down from a line's start until the engine says it is over.
 */
class AndroidSpeaker(context: Context, private val ducker: Ducker) : Speaker {
    private val log = Logger.withTag("AndroidSpeaker")

    // A line asked for before the engine is ready is held and spoken once it is, so the first cue isn't
    // lost. Both fields are touched only on the main thread: lines are handed over there, and the init
    // callback, which may run on another thread, is posted there. Checking and holding a line on two
    // threads at once could drop it between the check and the hold.
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var pending: String? = null

    private val engine: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        main.post {
            ready = status == TextToSpeech.SUCCESS
            if (ready) listenForEnds()
            pending?.let { if (ready) say(it) }
            pending = null
        }
    }

    override fun speak(text: String) {
        if (ready) say(text) else pending = text
    }

    // A line is known to the engine by the number the ducker gave it, which its end hands back.
    private fun say(text: String) {
        val line = ducker.speechStarted()
        val queued = runCatching { engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, line.toString()) }
            .onFailure { log.w(it) { "Speech failed" } }
            .getOrNull()
        if (queued != TextToSpeech.SUCCESS) ducker.speechEnded(line)
    }

    // The engine calls back on a thread of its own; the ducker is the main thread's.
    private fun listenForEnds() {
        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) = ended(utteranceId)

                @Deprecated("The engine still calls it below Android 5's successor", ReplaceWith("onError(id, code)"))
                override fun onError(utteranceId: String?) = ended(utteranceId)

                override fun onError(utteranceId: String?, errorCode: Int) = ended(utteranceId)

                override fun onStop(utteranceId: String?, interrupted: Boolean) = ended(utteranceId)
            },
        )
    }

    private fun ended(utteranceId: String?) {
        val line = utteranceId?.toIntOrNull() ?: return
        main.post { ducker.speechEnded(line) }
    }

    override fun release() {
        runCatching { engine.shutdown() }
        ducker.release()
    }
}
