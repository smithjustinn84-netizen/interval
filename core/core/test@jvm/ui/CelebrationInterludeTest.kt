@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.interval.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The figure's draw cache is built round its interlude, so the cache lasts only as long as the interlude is the
 * same object: a new one at each composition has the stage sample the whole rep again at every step of a scrub.
 */
class CelebrationInterludeTest {
    @Test
    fun `a figure keeps one interlude however often it is recomposed`() = runComposeUiTest {
        val rep = KettlebellReps.Swing
        var held by mutableFloatStateOf(0f)
        val seen = mutableListOf<CelebrationInterlude>()
        setContent {
            seen += rememberCelebrationInterlude(rep, rememberRepPosition(rep), held, DemoDisplayMode.Detail, null)
        }
        repeat(SCRUB_STEPS) {
            held += 1f / SCRUB_STEPS
            waitForIdle()
        }
        assertTrue(seen.size > SCRUB_STEPS / 2, "The scrub recomposed the figure ${seen.size} times")
        seen.forEach { assertSame(seen.first(), it) }
    }

    @Test
    fun `a thumb and a ghost share the interlude that never plays`() = runComposeUiTest {
        val rep = KettlebellReps.Swing
        val seen = mutableListOf<CelebrationInterlude>()
        setContent {
            seen += rememberCelebrationInterlude(rep, rememberRepPosition(rep), null, DemoDisplayMode.Thumb, "record")
            seen += rememberCelebrationInterlude(rep, rememberRepPosition(rep), null, DemoDisplayMode.Ghost, "record")
        }
        waitForIdle()
        assertEquals(2, seen.size)
        assertSame(seen[0], seen[1])
        assertEquals(null, seen[0].rep)
    }

    private companion object {
        const val SCRUB_STEPS = 8
    }
}
