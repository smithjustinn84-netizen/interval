@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.lift.gear

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import dev.justinsmith.interval.ui.performClick
import dev.justinsmith.interval.ui.waitForText
import dev.justinsmith.lift.ui.liftAppTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Your equipment: the bells and dumbbells owned, the bar, and the bands, renamed, moved, archived and added. */
class GearScreenTest {
    private fun DesktopComposeUiTest.openEquipment() {
        // Its row under On your own, which the grid composes only once it is scrolled to.
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Your equipment"))
        onNodeWithText("Your equipment").performClick()
        waitForText("Your bar")
        // Under the dumbbells, which the grid composes only once it is scrolled to.
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Your bands"))
    }

    @Test
    fun `a dumbbell size ticked is owned and ticked again let go`() = liftAppTest { app ->
        openEquipment()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Your dumbbells"))
        onNodeWithText("12.5 kg").performScrollTo().performClick()
        waitUntil { app.storage.bells.dumbbells.value.map { it.kg } == listOf(12.5) }
        onNodeWithText("12.5 kg").performScrollTo().performClick()
        waitUntil { app.storage.bells.dumbbells.value.isEmpty() }
    }

    @Test
    fun `the bar chosen is stored and none clears it`() = liftAppTest { app ->
        openEquipment()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Your bar"))
        // The bar's chip: a dumbbell weighs 15 kg too.
        onAllNodesWithText("15 kg").onFirst().performScrollTo().performClick()
        waitUntil { app.storage.bells.bar.value?.kg == 15.0 }
        onNodeWithText("None").performScrollTo().performClick()
        waitUntil { app.storage.bells.bar.value == null }
    }

    @Test
    fun `a band renamed keeps its place and is stored by its starting id`() = liftAppTest { app ->
        openEquipment()
        onNodeWithText("Heavy").performScrollTo().performClick()
        waitForText("Colour")
        onNode(hasSetTextAction()).performTextInput("Blue loop")
        onNodeWithText("Save band").performScrollTo().performClick()
        waitForText("Blue loop")
        val row = app.storage.bands.rows.value.single()
        assertEquals(listOf("Heavy", "Blue loop", "3"), listOf(row.id, row.name, row.position.toString()))
    }

    @Test
    fun `a band moved heavier swaps with the next and one started with is archived not deleted`() =
        liftAppTest { app ->
            openEquipment()
            onNodeWithText("Medium").performScrollTo().performClick()
            waitForText("Heavier")
            onNodeWithText("Heavier").performClick()
            onNodeWithText("Save band").performScrollTo().performClick()
            waitForText("Your bands")
            val order = app.storage.bands.rows.value.sortedBy { it.position }.map { it.id }
            assertEquals(listOf("ExtraLight", "Light", "Heavy", "Medium", "ExtraHeavy"), order)
            onNodeWithText("Extra light").performScrollTo().performClick()
            waitForText("Archive band")
            onNodeWithText("Archive band").performScrollTo().performClick()
            waitForText("Archived bands")
            assertEquals(true, app.storage.bands.rows.value.single { it.id == "ExtraLight" }.archived)
        }

    @Test
    fun `a band added needs a name and is heaviest`() = liftAppTest { app ->
        openEquipment()
        onNodeWithText("Add band").performScrollTo().performClick()
        waitForText("Colour")
        onNodeWithText("Save band").performScrollTo().assertIsNotEnabled()
        onNodeWithText("Enter a band name to save.").assertExists()
        onNode(hasSetTextAction()).performTextInput("Travel band")
        onNodeWithText("Orange").performClick()
        onNodeWithText("Save band").performScrollTo().performClick()
        waitForText("Travel band")
        val row = app.storage.bands.rows.value.single()
        assertEquals(listOf("Travel band", "Orange", "5"), listOf(row.name, row.colour, row.position.toString()))
    }
}
