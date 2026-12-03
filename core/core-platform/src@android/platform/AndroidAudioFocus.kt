package dev.justinsmith.interval.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import co.touchlab.kermit.Logger

/**
 * Android's audio focus, asked for as transient and one others may duck under: the system turns a music or podcast
 * app down itself while it is held (from Android 8, the app's floor) and back up once it is given back, and an app
 * that would rather pause, as some podcast players do, pauses and resumes. Asked for as media sonification, what
 * the tones play as.
 */
class AndroidAudioFocus(context: Context) : AudioFocus {
    private val log = Logger.withTag("AndroidAudioFocus")
    private val manager = context.applicationContext.getSystemService(AudioManager::class.java)

    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    override fun request() {
        runCatching { manager.requestAudioFocus(request) }.onFailure { log.w(it) { "No audio focus" } }
    }

    override fun abandon() {
        runCatching { manager.abandonAudioFocusRequest(request) }.onFailure { log.w(it) { "Focus not given back" } }
    }
}
