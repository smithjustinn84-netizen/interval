@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package dev.justinsmith.interval.platform

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.AVAudioSessionCategoryOptionDuckOthers
import platform.Foundation.NSError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IosAudioFocusTest {
    // Apple's page for the option names three other categories; the session takes it with Ambient all the same,
    // and [IosAudioFocus] passes no error to hear otherwise by.
    @Test
    fun `the session takes ducking with the Ambient category`() = memScoped {
        val error = alloc<ObjCObjectVar<NSError?>>()
        val session = AVAudioSession.sharedInstance()
        val taken = session.setCategory(
            AVAudioSessionCategoryAmbient,
            withOptions = AVAudioSessionCategoryOptionDuckOthers,
            error = error.ptr,
        )
        assertTrue(taken, error.value?.localizedDescription)
        assertEquals(AVAudioSessionCategoryAmbient, session.category)
        assertEquals(
            AVAudioSessionCategoryOptionDuckOthers,
            session.categoryOptions and AVAudioSessionCategoryOptionDuckOthers,
        )
    }
}
