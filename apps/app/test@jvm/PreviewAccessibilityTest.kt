@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.interval

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.currentComposer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.unit.Density
import dev.justinsmith.interval.ui.Window
import dev.justinsmith.interval.ui.runUiTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Every control on every screen's `@Preview` (those [PreviewRenderTest] draws) says what it is to a screen reader
 * and is large enough to touch, at the usual text and at twice it. It reads what TalkBack is given, not what
 * TalkBack then does: moving through a page by touch and by heading is still a check on a device (docs/release.md).
 */
class PreviewAccessibilityTest {
    @Test
    fun `every control on a screen has a name and a touch target`() = audit(fontScale = 1f)

    @Test
    fun `every control on a screen has a name and a touch target at twice the text`() = audit(fontScale = 2f)

    private fun audit(fontScale: Float) {
        val screens = previewFunctions().filter { "Screen" in it.name }
        assertTrue(screens.isNotEmpty(), "No screen has a preview")
        val faults = mutableListOf<String>()
        for (screen in screens) {
            runUiTest(Window.Phone) {
                setContent {
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                        screen.invoke(null, currentComposer, 0)
                    }
                }
                waitForIdle()
                onAllNodes(isControl).fetchSemanticsNodes().forEach { node ->
                    faultsOf(node).forEach { faults += "${screen.name}: $it" }
                }
            }
        }
        assertTrue(faults.isEmpty(), faults.distinct().joinToString("\n", prefix = "${faults.size} faults\n"))
    }
}

/** Android's smallest touch target, in dp, which are the test window's pixels. */
private const val TOUCH_TARGET = 48

/** The narrowest a target taller than [TOUCH_TARGET] may be: a week's seven days share a phone's width. */
private const val NARROW_TARGET = 40

private val isControl = SemanticsMatcher("is a control") { SemanticsActions.OnClick in it.config }

private fun faultsOf(node: SemanticsNode): List<String> {
    val said = node.said()
    // As drawn: `touchBoundsInRoot` is already widened to the smallest target, so it would pass anything.
    val touch = node.size
    val drawn = node.boundsInRoot
    // One cut by the edge of what scrolls is measured by the part in view, so only a whole one is judged.
    val whole = drawn.width >= node.size.width && drawn.height >= node.size.height
    return listOfNotNull(
        "a control at $drawn says nothing".takeIf { said.isBlank() },
        "\"$said\" is ${touch.width} by ${touch.height} to touch"
            .takeIf { whole && (touch.width < NARROW_TARGET || touch.height < TOUCH_TARGET) },
    )
}

/** What a screen reader has to say of a merged node: its description, its text or what is typed in it. */
private fun SemanticsNode.said(): String = listOfNotNull(
    config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(),
    config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text },
    config.getOrNull(SemanticsProperties.EditableText)?.text,
).joinToString(" ")
