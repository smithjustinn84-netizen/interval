@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.interval.ui

import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue

class PagesTest {
    @Test
    fun `a tab's eyebrow that comes once the page has loaded shows over the title and not above the page`() =
        runComposeUiTest {
            var loaded by mutableStateOf(false)
            setContent {
                IntervalTheme {
                    TabGrid("Today", eyebrow = if (loaded) ({ Text("Wednesday") }) else null) {
                        items(ROWS) { Text("Row $it", Modifier.height(Sizes.iconButton)) }
                    }
                }
            }
            onNodeWithText("Today").assertIsDisplayed()

            loaded = true
            waitForIdle()

            val eyebrow = onNodeWithText("Wednesday").assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue(eyebrow.top >= 0.dp, "the eyebrow starts ${eyebrow.top} down the page")
            assertTrue(eyebrow.bottom <= onNodeWithText("Today").getUnclippedBoundsInRoot().bottom)
        }

    private companion object {
        const val ROWS = 40
    }
}
