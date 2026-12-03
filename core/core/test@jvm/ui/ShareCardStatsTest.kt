@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.interval.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import kotlin.test.Test
import kotlin.test.assertFalse

/** A stat on the card is shown whole however long it runs, shrunk to fit its cell rather than cut. */
class ShareCardStatsTest {
    @Test
    fun `a session past an hour reads whole beside three other stats`() = runComposeUiTest {
        val values = listOf("4,320", "182", "12:30", "2:06:48")
        setContent {
            ShareCard(
                eyebrow = "Lift",
                title = "Day 3",
                stats = listOf(
                    ShareStat(values[0], "Volume", unit = "kg"),
                    ShareStat(values[1], "Peak", unit = "bpm", accent = true),
                    ShareStat(values[2], "Under tension"),
                    ShareStat(values[3], "Time"),
                ),
            )
        }
        values.forEach { value ->
            val results = mutableListOf<TextLayoutResult>()
            onNodeWithText(value).fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            assertFalse(results.single().isLineEllipsized(0), "\"$value\" is cut short")
        }
    }

    @Test
    fun `a session past an hour reads whole as the third of three stats`() = runComposeUiTest {
        setContent {
            ShareCard(
                eyebrow = "Lift",
                title = "Day 3",
                stats = listOf(
                    ShareStat("14,320", "Volume", unit = "kg"),
                    ShareStat("182", "Peak", unit = "bpm", accent = true),
                    ShareStat("12:06:48", "Time"),
                ),
            )
        }
        val results = mutableListOf<TextLayoutResult>()
        onNodeWithText("12:06:48").fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        assertFalse(results.single().isLineEllipsized(0), "The time is cut short")
    }
}
