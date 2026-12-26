@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.interval.presets

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import dev.justinsmith.interval.timer.Activity
import dev.justinsmith.interval.timer.Preset
import dev.justinsmith.interval.timer.builtInPresets
import dev.justinsmith.interval.ui.StateRestoration
import dev.justinsmith.interval.ui.Window
import dev.justinsmith.interval.ui.runUiTest
import dev.justinsmith.interval.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals

/** The editor over [PresetsScreen], opened from a row's sheet, the + or the Timer card's "Save as preset". */
class PresetEditorTest {
    private val saved = mutableListOf<Preset>()
    private val savedCurrent = mutableListOf<Preset>()

    @Composable
    private fun Screen(state: PresetsUiState = state(), tab: PresetsTab? = null) {
        PresetsScreen(
            state = state,
            onStart = {},
            onPutOnTimer = {},
            onSave = { saved += it },
            onSaveCurrent = { savedCurrent += it },
            onDelete = {},
            tab = tab,
        )
    }

    @Test
    fun `editing a preset saves its new name and shape under its id`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Morning").performClick()
        onNodeWithText("Edit").performClick()
        onNodeWithText("Edit preset").assertExists()
        onNode(hasSetTextAction()).assertTextContains("Morning")
        onNodeWithText("7 / 24").assertExists()
        onNode(hasSetTextAction()).performTextClearance()
        onNode(hasSetTextAction()).performTextInput("Dawn")
        // Rounds opens the edit sheet; a quick pick sets it.
        onNodeWithText("×8").performClick()
        onNodeWithText("12").performClick()
        onNodeWithText("Done").performClick()
        onNodeWithText("×12").assertExists()
        saveInEditor()
        assertEquals(listOf(Preset("Dawn", morning.config.copy(rounds = 12), id = 7)), saved)
        onNodeWithText("Edit preset").assertDoesNotExist()
    }

    @Test
    fun `the editor's total counts the get-ready countdown and says where it comes from`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Morning").performClick()
        onNodeWithText("Edit").performClick()
        onNodeWithText("×8").performClick()
        onNodeWithText("12").performClick()
        // 12 × 25s and 11 × 10s, plus the 10s countdown: in the edit sheet and the editor under it,
        // then the editor alone.
        onAllNodesWithText("7:00").assertCountEquals(2)
        onNodeWithText("Done").performClick()
        onNodeWithText("7:00").assertExists()
        onNodeWithText("Get ready time comes from Settings.").assertExists()
        onNodeWithContentDescription("Edit get ready").assertDoesNotExist()
    }

    @Test
    fun `a new preset starts from the Timer's shape and takes its name from it`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithContentDescription("New preset").performClick()
        onNodeWithText("New preset").assertExists()
        onNodeWithText("0 / 24").assertExists()
        onNodeWithText("0:40").assertExists()
        onNodeWithText("0:20").assertExists()
        onNodeWithText("×6").assertExists()
        saveInEditor()
        assertEquals(listOf(Preset("40/20 ×6", current)), saved)
    }

    @Test
    fun `work rest and rounds step in place with no sheet between`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithContentDescription("New preset").performClick()
        onNodeWithContentDescription("More work time").performClick()
        onNodeWithContentDescription("Less rest time").performClick()
        onNodeWithContentDescription("More rounds").performClick()
        onNodeWithText("0:45").assertExists()
        onNodeWithText("0:15").assertExists()
        onNodeWithText("×7").assertExists()
        saveInEditor()
        assertEquals(listOf(current.copy(workSeconds = 45, restSeconds = 15, rounds = 7)), saved.map { it.config })
    }

    @Test
    fun `the Timer card's Save as preset opens the editor on the Timer's settings`() = runUiTest {
        setThemedContent { Screen(tab = PresetsTab("Train", onOpenSettings = {}, onOpenTimer = {}) {}) }
        onNodeWithText("40s on · 20s off · ×6").assertExists()
        onNodeWithText("Save as preset").performClick()
        inSheet("Save as preset").assertExists()
        onNode(hasSetTextAction()).performTextInput("Evening")
        saveInEditor()
        // Saved as the Timer's own settings, so it stays on the Timer; + leaves the Timer alone.
        assertEquals(listOf(Preset("Evening", current)), savedCurrent)
        assertEquals(emptyList(), saved)
    }

    @Test
    fun `a copy of a built-in is named after it`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Tabata").performClick()
        onNodeWithText("Save a copy").performClick()
        onNode(hasSetTextAction()).assertTextContains("Tabata copy")
        saveInEditor()
        assertEquals(listOf(Preset("Tabata copy", builtInPresets.first().config)), saved)
    }

    @Test
    fun `a name another preset has says what it will be saved as`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithContentDescription("New preset").performClick()
        onNodeWithText("Saves as Tabata 2").assertDoesNotExist()
        onNode(hasSetTextAction()).performTextInput("Tabata")
        onNodeWithText("Saves as Tabata 2").assertExists()
    }

    @Test
    fun `a shape another preset has is pointed out but not its own`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Tabata").performClick()
        onNodeWithText("Save a copy").performClick()
        onNodeWithText("Same shape as Tabata").assertExists()
        onNodeWithText("Cancel").performClick()
        onNodeWithText("Morning").performClick()
        onNodeWithText("Edit").performClick()
        onNodeWithText("Same shape as Morning").assertDoesNotExist()
    }

    @Test
    fun `cancelling the editor saves nothing`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithContentDescription("New preset").performClick()
        onNodeWithText("Cancel").performClick()
        onNodeWithText("New preset").assertDoesNotExist()
        assertEquals(emptyList(), saved)
    }

    @Test
    fun `sideways, Save stays in view under the editor`() = runUiTest(Window.PhoneSideways) {
        setThemedContent { Screen() }
        onNodeWithContentDescription("New preset").performClick()
        onAllNodesWithText("Save").onLast().performClick()
        assertEquals(listOf(Preset("40/20 ×6", current)), saved)
        onNodeWithText("New preset").assertDoesNotExist()
    }

    @Test
    fun `on a tablet the editor and its edit sheet open beside the presets and save`() = runUiTest(Window.Tablet) {
        setThemedContent { Screen() }
        onNodeWithContentDescription("New preset").performClick()
        onNodeWithText("×6").performClick()
        // The sheet's own, over the row's.
        onAllNodesWithContentDescription("More rounds").onLast().performClick()
        onNodeWithText("Done").performClick()
        onNodeWithText("×7").assertExists()
        onAllNodesWithText("Save").onLast().performClick()
        assertEquals(listOf(Preset("40/20 ×7", current.copy(rounds = 7))), saved)
        onNodeWithText("New preset").assertDoesNotExist()
    }

    @Test
    fun `the editor keeps its name and shape across a restore`() = runUiTest {
        val restoration = StateRestoration(this)
        restoration.setContent { Screen() }
        onNodeWithContentDescription("New preset").performClick()
        onNode(hasSetTextAction()).performTextInput("Sprints")
        onNodeWithText("×6").performClick()
        // The sheet's own, over the row's.
        onAllNodesWithContentDescription("More rounds").onLast().performClick()
        onNodeWithText("Done").performClick()
        onNodeWithText("Warm-up").performScrollTo().performClick()
        onNodeWithText("5:00").performClick()
        onNodeWithText("Done").performClick()
        restoration.emulateSaveAndRestore()
        onNodeWithText("New preset").assertExists()
        onNode(hasSetTextAction()).assertTextContains("Sprints")
        onNodeWithText("×7").assertExists()
        onNodeWithText("5:00").assertExists()
    }

    @Test
    fun `the editor sets a preset's activity`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Morning").performClick()
        onNodeWithText("Edit").performClick()
        onNodeWithText("Activity").performScrollTo().performClick()
        onNodeWithText("Kettlebell").performScrollTo().performClick()
        onNodeWithText("Kettlebell").assertExists()
        saveInEditor()
        assertEquals(Activity.Kettlebell, saved.single().config.activity)
    }

    @Test
    fun `a block added moved and removed in the editor keeps the total and the saved shape in step`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Morning").performClick()
        onNodeWithText("Edit").performClick()
        // 8 × 25s with 10s between, and the 10s countdown.
        inSheet("4:40").assertExists()
        onNodeWithText("Add a block").performScrollTo().performClick()
        onNodeWithText("Block 1").assertExists()
        onNodeWithText("Block 2").assertExists()
        // Twice the block, with the first's 10s rest between them.
        onNodeWithText("9:20").assertExists()
        // The second block's rounds, then that block first.
        onAllNodesWithText("×8").onLast().performScrollTo().performClick()
        onNodeWithText("4").performClick()
        onNodeWithText("Done").performClick()
        onNodeWithText("7:00").assertExists()
        onNodeWithContentDescription("Drag to reorder block 2").performScrollTo()
            .performCustomAccessibilityActionWithLabel("Move up")
        onNodeWithText("7:00").assertExists()
        onNodeWithContentDescription("Remove block 2").performScrollTo().performClick()
        onNodeWithText("Block 1").assertDoesNotExist()
        onNodeWithText("2:20").assertExists()
        saveInEditor()
        assertEquals(listOf(Preset("Morning", morning.config.copy(rounds = 4), id = 7)), saved)
    }

    @Test
    fun `a block dragged by its handle above the one before takes its place in the sheet`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Morning").performClick()
        onNodeWithText("Edit").performClick()
        onNodeWithText("Add a block").performScrollTo().performClick()
        onAllNodesWithText("×8").onLast().performScrollTo().performClick()
        onNodeWithText("4").performClick()
        onNodeWithText("Done").performClick()
        onNodeWithContentDescription("Drag to reorder block 2").performScrollTo()
        // From one block's heading to the next: a card and the gap after it.
        val step = onNodeWithText("Block 2").getBoundsInRoot().top - onNodeWithText("Block 1").getBoundsInRoot().top
        onNodeWithContentDescription("Drag to reorder block 2").performTouchInput {
            down(center)
            repeat(STEPS) { moveBy(Offset(0f, -step.toPx() / STEPS)) }
            up()
        }
        waitForIdle()
        onNodeWithContentDescription("Remove block 2").performScrollTo().performClick()
        saveInEditor()
        assertEquals(listOf(Preset("Morning", morning.config.copy(rounds = 4), id = 7)), saved)
    }

    @Test
    fun `a kettlebell preset can switch hands each work and no other is asked`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Morning").performClick()
        onNodeWithText("Edit").performClick()
        onNodeWithText("Switch hands").assertDoesNotExist()
        onNodeWithText("Activity").performScrollTo().performClick()
        onNodeWithText("Kettlebell").performScrollTo().performClick()
        onNodeWithText("Switch hands").performScrollTo().performClick()
        saveInEditor()
        assertEquals(true, saved.single().alternateHands)
    }

    @Test
    fun `a block made a time cap saves as twenty minutes and asks nothing of hands`() = runUiTest {
        setThemedContent { Screen() }
        onNodeWithText("Morning").performClick()
        onNodeWithText("Edit").performClick()
        onNodeWithText("Activity").performScrollTo().performClick()
        onNodeWithText("Kettlebell").performScrollTo().performClick()
        onNodeWithText("Switch hands").performScrollTo().assertExists()
        onNodeWithText("As many rounds as you can, tapped as each is done").performScrollTo().performClick()
        onNodeWithText("20:00").assertExists()
        onNodeWithText("Rounds").assertDoesNotExist()
        onNodeWithText("Switch hands").assertDoesNotExist()
        saveInEditor()
        val config = saved.single().config
        assertEquals(true, config.capped)
        assertEquals(1200, config.workSeconds)
        assertEquals(false, saved.single().alternateHands)
    }

    private companion object {
        const val STEPS = 10
    }
}
