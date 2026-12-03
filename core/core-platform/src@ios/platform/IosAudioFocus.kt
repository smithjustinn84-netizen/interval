@file:OptIn(ExperimentalForeignApi::class)

package dev.justinsmith.interval.platform

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.AVAudioSessionCategoryOptionDuckOthers
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.setActive

/**
 * iOS's audio session as the app's cues want it: Ambient, so tones and lines mix over the user's music rather
 * than stopping it and follow the ringer switch as the system's own sounds do, and ducking, so the music is turned
 * down while the session is active. Active only while a cue plays, then let go with word to the others, which is
 * what brings their volume back. Set once here for the tones and the voice alike.
 */
class IosAudioFocus : AudioFocus {
    private val session = AVAudioSession.sharedInstance()

    init {
        session.setCategory(
            AVAudioSessionCategoryAmbient,
            withOptions = AVAudioSessionCategoryOptionDuckOthers,
            error = null,
        )
    }

    override fun request() {
        session.setActive(true, error = null)
    }

    override fun abandon() {
        session.setActive(
            false,
            withOptions = AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation,
            error = null,
        )
    }
}
