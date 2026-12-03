@file:OptIn(ExperimentalForeignApi::class)

package dev.justinsmith.interval.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechUtterance
import platform.darwin.NSObject

/**
 * iOS's speech synthesizer, on the audio session [IosAudioFocus] sets: lines mix over the user's music, which the
 * [ducker] keeps turned down from a line's start until the synthesizer says it is over, and follow the ringer
 * switch as the tones do.
 */
class IosSpeaker(private val ducker: Ducker) : Speaker {
    private val synthesizer = AVSpeechSynthesizer()

    // The synthesizer holds its delegate weakly: kept here for as long as the speaker is.
    private val ends = LineEnds(ducker)

    init {
        synthesizer.delegate = ends
    }

    override fun speak(text: String) {
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        val utterance = AVSpeechUtterance(string = text)
        ends.started(utterance, ducker.speechStarted())
        synthesizer.speakUtterance(utterance)
    }

    override fun release() {
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        ducker.release()
    }
}

/**
 * Tells the [ducker] as the line being said ends, said through or cut short. A line cut short is heard of after
 * the one that cut it has started, so only the newest's end counts. The synthesizer calls back on the main thread.
 */
private class LineEnds(private val ducker: Ducker) : NSObject(), AVSpeechSynthesizerDelegateProtocol {
    private var utterance: AVSpeechUtterance? = null
    private var line = 0

    fun started(utterance: AVSpeechUtterance, line: Int) {
        this.utterance = utterance
        this.line = line
    }

    @ObjCSignatureOverride
    override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didFinishSpeechUtterance: AVSpeechUtterance) {
        ended(didFinishSpeechUtterance)
    }

    @ObjCSignatureOverride
    override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didCancelSpeechUtterance: AVSpeechUtterance) {
        ended(didCancelSpeechUtterance)
    }

    private fun ended(ended: AVSpeechUtterance) {
        if (ended !== utterance) return
        utterance = null
        ducker.speechEnded(line)
    }
}
