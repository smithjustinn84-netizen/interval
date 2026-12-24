@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.lift.programs

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import dev.justinsmith.interval.ui.Window
import dev.justinsmith.interval.ui.performClick
import dev.justinsmith.interval.ui.scrollToText
import dev.justinsmith.interval.ui.waitForText
import dev.justinsmith.lift.data.BarEntity
import dev.justinsmith.lift.data.DumbbellEntity
import dev.justinsmith.lift.data.FollowingEntity
import dev.justinsmith.lift.data.SessionEntity
import dev.justinsmith.lift.domain.ProgramId
import dev.justinsmith.lift.fakes.FakeLiftStorage
import dev.justinsmith.lift.ui.liftAppTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Programs, from Today: a program's sheet before following it, and the question before switching. */
class ProgramsPageTest {
    /** Following Goblet squat and row with its first day done, so day 2 is next. */
    private fun dayTwoOfGobletSquatRow() = FakeLiftStorage().apply {
        val program = ProgramId.GobletSquatRow.name
        following.row.value = FollowingEntity(programId = program, startedAtEpochMillis = 0)
        sessions.sessions.value = listOf(
            SessionEntity("d1", 0, 600_000, "Goblet squat and row", 600_000, programId = program),
        )
    }

    @Test
    fun `a program opens its days and is followed from its sheet`() = liftAppTest { app ->
        onNodeWithText("Follow a program").performClick()
        scrollToText("Goblet squat and row")
        onNodeWithText("Goblet squat and row").performClick()
        waitForText("Follow this program")
        onNodeWithText("Day 1").assertExists()
        // Nothing followed yet, so nothing is replaced and nothing asked.
        onNodeWithText("Replaces", substring = true).assertDoesNotExist()
        onNodeWithText("Follow this program").performClick()
        waitForText("Day 1 of 8 · week 1")
        assertEquals(ProgramId.GobletSquatRow.name, app.storage.following.row.value?.programId)
    }

    @Test
    fun `a program's sheet shows what a week of it works`() = liftAppTest {
        onNodeWithText("Follow a program").performClick()
        scrollToText("Goblet squat and row")
        onNodeWithText("Goblet squat and row").performClick()
        waitForText("Sets in a week")
        // Squats and rows: nothing for the chest or the shoulders.
        onNodeWithText("Nothing in a week for: Chest, Shoulders").assertExists()
        onNodeWithContentDescription("Quads and calves: 6 sets worked it most, 0 assisted").assertExists()
    }

    @Test
    fun `on a phone on its side Follow shows beside the days`() = liftAppTest(window = Window.PhoneSideways) {
        // Today's grid composes only what is in view, so it scrolls to the card first.
        waitForText("Start session")
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Follow a program"))
        onNodeWithText("Follow a program").performClick()
        scrollToText("Goblet squat and row")
        onNodeWithText("Goblet squat and row").performClick()
        waitForText("Follow this program")
        onNodeWithText("Day 1").assertIsDisplayed()
        onNodeWithText("Follow this program").assertIsDisplayed()
    }

    @Test
    fun `switching part way through a program asks first`() = liftAppTest(dayTwoOfGobletSquatRow()) { app ->
        waitForText("Day 2 of 8 · week 1")
        scrollToText("All programs")
        onNodeWithText("All programs").performClick()
        scrollToText("Easy Strength")
        onNodeWithText("Easy Strength").performClick()
        waitForText("Replaces Goblet squat and row · day 2 of 8")
        onNodeWithText("Follow this program").performClick()
        waitForText("Switch to Easy Strength?")
        onNodeWithText("Keep current").performClick()
        onNodeWithText("Switch to Easy Strength?").assertDoesNotExist()
        assertEquals(ProgramId.GobletSquatRow.name, app.storage.following.row.value?.programId)

        scrollToText("Easy Strength")
        onNodeWithText("Easy Strength").performClick()
        onNodeWithText("Follow this program").performClick()
        waitForText("Switch")
        onNodeWithText("Switch").performClick()
        waitForText("Day 1 of 40 · week 1")
        assertEquals(ProgramId.EasyStrength.name, app.storage.following.row.value?.programId)
    }

    @Test
    fun `the program followed shows as Following on its sheet`() = liftAppTest(dayTwoOfGobletSquatRow()) {
        waitForText("Following")
        scrollToText("All programs")
        onNodeWithText("All programs").performClick()
        scrollToText("Goblet squat and row")
        onNodeWithText("Goblet squat and row").performClick()
        waitForText("Following")
        onNodeWithText("Follow this program").assertDoesNotExist()
    }

    @Test
    fun `the program followed leads the page with its day and is named once`() = liftAppTest(dayTwoOfGobletSquatRow()) {
        scrollToText("All programs")
        onNodeWithText("All programs").performClick()
        waitForText("Getting started")
        val top = { text: String -> onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top }
        assertTrue(top("Goblet squat and row") < top("Getting started"))
        onNodeWithText("Day 2 of 8 · week 1").assertIsDisplayed()
    }

    @Test
    fun `a program on the list says who it is for and how long a day takes`() = liftAppTest {
        onNodeWithText("Follow a program").performClick()
        scrollToText("Your first 100 swings")
        onNode(
            hasText("Your first 100 swings") and hasText("For learning the swing from the start") and
                hasText("3 days a week · 4 weeks") and hasContentDescription("about 15 min"),
        ).assertExists()
    }

    @Test
    fun `a program no longer offered is off the page`() = liftAppTest {
        onNodeWithText("Follow a program").performClick()
        scrollToText("One bell beside BJJ")
        scrollToText("Easy Strength")
        listOf(
            "Grip and pull",
            "Clean and press EMOM",
            "Long cycle EMOM",
            "Bodyweight EMOM",
            "Strong for life",
            "Round conditioning",
            "15-minute kettlebell plan",
        ).forEach {
            onNodeWithText(it).assertDoesNotExist()
        }
    }

    @Test
    fun `whoever follows a program no longer offered still has it`() = liftAppTest(
        FakeLiftStorage().apply {
            following.row.value = FollowingEntity(programId = ProgramId.GripAndPull.name, startedAtEpochMillis = 0)
        },
    ) {
        waitForText("Grip and pull")
        scrollToText("All programs")
        onNodeWithText("All programs").performClick()
        scrollToText("Grip and pull")
        onNodeWithText("Long cycle EMOM").assertDoesNotExist()
    }

    @Test
    fun `a program for grapplers is followed from its own group`() = liftAppTest { app ->
        onNodeWithText("Follow a program").performClick()
        scrollToText("For grapplers")
        scrollToText("Shoulder armor")
        onNodeWithText("Shoulder armor").performClick()
        waitForText("For shoulders that take frames and locks")
        onNodeWithText("Follow this program").performClick()
        waitForText("Day 1 of 18 · week 1")
        assertEquals(ProgramId.ShoulderArmor.name, app.storage.following.row.value?.programId)
    }

    @Test
    fun `getting started comes first and its programs are followed from it`() = liftAppTest { app ->
        onNodeWithText("Follow a program").performClick()
        waitForText("Getting started")
        val top = { text: String -> onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top }
        assertTrue(top("Getting started") < top("Classics"))
        scrollToText("Kettlebell foundations")
        onNodeWithText("Kettlebell foundations").performClick()
        waitForText("Follow this program")
        onNodeWithText("Follow this program").performClick()
        waitForText("Day 1 of 12 · week 1")
        assertEquals(ProgramId.KettlebellFoundations.name, app.storage.following.row.value?.programId)
    }

    @Test
    fun `a bodyweight program shows its holds in seconds`() = liftAppTest {
        onNodeWithText("Follow a program").performClick()
        scrollToText("Bodyweight basics")
        onNodeWithText("Bodyweight basics").performClick()
        waitForText("Follow this program")
        onNodeWithText("3 × 0:30").assertExists()
        onNodeWithText("2 × 0:20 a side").assertExists()
    }

    @Test
    fun `a program's sheet marks the blocks done back to back`() = liftAppTest {
        onNodeWithText("Follow a program").performClick()
        scrollToText("Functional fitness basics")
        onNodeWithText("Functional fitness basics").performClick()
        waitForText("Follow this program")
        // Day 1's push-ups and rows are a pair, resting after both.
        onNodeWithText("A1 · with Row · rest after the pair").assertExists()
        onNodeWithText("A2 · with Push-up · rest after the pair").assertExists()
    }

    @Test
    fun `with no bar the functional all-rounder folds away with the barbell programs`() = liftAppTest {
        onNodeWithText("Follow a program").performClick()
        scrollToText("Functional fitness basics")
        onNodeWithText("Functional fitness all-rounder").assertDoesNotExist()
        scrollToText("Show barbell programs")
        onNodeWithText("Show barbell programs").performClick()
        scrollToText("Functional fitness all-rounder")
        onNodeWithText("For CrossFit-style strength, gymnastics and conditioning").assertExists()
    }

    @Test
    fun `the program followed opens its days done from its sheet`() = liftAppTest(dayTwoOfGobletSquatRow()) {
        waitForText("Following")
        scrollToText("All programs")
        onNodeWithText("All programs").performClick()
        scrollToText("Goblet squat and row")
        onNodeWithText("Goblet squat and row").performClick()
        waitForText("Days done and left")
        onNodeWithText("Days done and left").performClick()
        waitForText("Days left")
        onNodeWithText("Day 2 of 8 · week 1").assertExists()
        onNodeWithText("Day 1").assertExists()
    }

    @Test
    fun `with no bar the barbell programs are folded until asked for`() = liftAppTest {
        onNodeWithText("Follow a program").performClick()
        scrollToText("Show barbell programs")
        onNodeWithText("Barbell 5×5").assertDoesNotExist()
        onNodeWithText("Show barbell programs").performClick()
        scrollToText("Barbell 5×5")
        onNodeWithText("For plain strength under a bar").assertExists()
        onNodeWithText("Show barbell programs").assertDoesNotExist()
    }

    @Test
    fun `with no dumbbells their programs are folded until asked for`() = liftAppTest {
        onNodeWithText("Follow a program").performClick()
        scrollToText("Show dumbbell programs")
        onNodeWithText("Dumbbell full body").assertDoesNotExist()
        onNodeWithText("Show dumbbell programs").performClick()
        scrollToText("Dumbbell full body")
        onNodeWithText("For training everything with dumbbells and nothing else").assertExists()
        onNodeWithText("Show dumbbell programs").assertDoesNotExist()
    }

    @Test
    fun `with a bar and dumbbells owned the program that uses both is among the barbell's`() = liftAppTest(
        FakeLiftStorage().apply {
            bells.bar.value = BarEntity(kg = 20.0)
            bells.dumbbells.value = listOf(DumbbellEntity(10.0))
        },
    ) {
        onNodeWithText("Follow a program").performClick()
        scrollToText("Barbell and dumbbells")
        scrollToText("Dumbbell upper and lower")
        onNodeWithText("Show dumbbell programs").assertDoesNotExist()
    }

    @Test
    fun `with a bar owned the barbell programs are shown`() = liftAppTest(
        FakeLiftStorage().apply { bells.bar.value = BarEntity(kg = 20.0) },
    ) {
        onNodeWithText("Follow a program").performClick()
        scrollToText("Olympic foundations")
        onNodeWithText("Show barbell programs").assertDoesNotExist()
    }

    @Test
    fun `following a barbell program with no bar keeps the other a tap away`() = liftAppTest(
        FakeLiftStorage().apply {
            following.row.value =
                FollowingEntity(programId = ProgramId.BarbellFiveByFive.name, startedAtEpochMillis = 0)
        },
    ) {
        scrollToText("All programs")
        onNodeWithText("All programs").performClick()
        scrollToText("Barbell 5×5")
        onNodeWithText("Olympic foundations").assertDoesNotExist()
        scrollToText("Show barbell programs")
        onNodeWithText("Show barbell programs").performClick()
        scrollToText("Olympic foundations")
    }
}
