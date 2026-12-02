@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.interval

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import dev.justinsmith.interval.nav.ConditioningTab
import dev.justinsmith.interval.nav.MobilityTab
import dev.justinsmith.interval.nav.Tab
import dev.justinsmith.interval.ui.PillarPicker
import dev.justinsmith.interval.ui.TrainPillars
import dev.justinsmith.interval.ui.performClick
import dev.justinsmith.interval.ui.runUiTest
import dev.justinsmith.interval.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals

/** Train's pillars stay whole words however large the system's text. */
class PillarPickerTest {
    @Test
    fun `at large text each pillar's name is whole and picks its pillar`() = namesWholeAt(fontScale = 2f)

    @Test
    fun `at text just short of large each pillar's name is whole`() = namesWholeAt(fontScale = 1.35f)

    private fun namesWholeAt(fontScale: Float) = runUiTest {
        val picked = mutableListOf<Tab>()
        setThemedContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                PillarPicker(TrainPillars.first(), onSelect = { picked += it })
            }
        }
        listOf("Strength", "Conditioning", "Mobility").forEach { name ->
            val results = mutableListOf<TextLayoutResult>()
            onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            val layout = results.single()
            assertEquals(1, layout.lineCount, name)
            assertEquals(name.length, layout.getLineEnd(0, visibleEnd = true), "$name is cut short")
        }
        onNodeWithText("Conditioning").performClick()
        onNodeWithText("Mobility").performClick()
        assertEquals(listOf(ConditioningTab, MobilityTab), picked)
    }
}
