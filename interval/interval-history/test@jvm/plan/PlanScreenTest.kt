@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.interval.plan

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import dev.justinsmith.interval.fakes.FixedTimestampFormatter
import dev.justinsmith.interval.fakes.TODAY
import dev.justinsmith.interval.fakes.hiitPreset
import dev.justinsmith.interval.fakes.tabataPreset
import dev.justinsmith.interval.history.HistoryDay
import dev.justinsmith.interval.model.PlanWorkout
import dev.justinsmith.interval.model.asPlan
import dev.justinsmith.interval.timer.Preset
import dev.justinsmith.interval.timer.builtInPresets
import dev.justinsmith.interval.timer.weekdayOf
import dev.justinsmith.interval.ui.Window
import dev.justinsmith.interval.ui.runUiTest
import dev.justinsmith.interval.ui.setThemedContent
import dev.justinsmith.lift.domain.ProgramId
import dev.justinsmith.lift.domain.ProgramKey
import dev.justinsmith.lift.domain.builtInPrograms
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val tabata = tabataPreset
private val hiit = hiitPreset

// Thursday 15 October 2026.

private val state = PlanUiState(
    goal = 4,
    streak = 5,
    routine = (1..7).map { weekday ->
        RoutineDay(weekday, if (weekday == 1) listOf(PlanEntry(1, tabata.asPlan())) else emptyList())
    },
    oneOffs = listOf(OneOff(PlanEntry(2, hiit.asPlan()), TODAY + 1, HistoryDay.Tomorrow)),
    choices = listOf(PlanChoice(Preset("40/20 ×6", tabata.config.copy(workSeconds = 40)), onTimer = true)) +
        builtInPresets.map { PlanChoice(it) },
    days = (TODAY until TODAY + 14).map { DayChoice(it, weekdayOf(it), (15 + it - TODAY).toInt()) },
    todayWeekday = 4,
    today = TODAY,
    reminder = ReminderUi(
        on = false,
        minuteOfDay = 7 * 60,
        text = "7:00",
        picks = REMINDER_PICKS.map { ReminderPick(it, FixedTimestampFormatter.timeOfDay(it)) },
    ),
)

/** The sheet's confirming button: the sheet's title says "Add to plan" too, so take the clickable one. */
private fun SemanticsNodeInteractionsProvider.clickAdd() {
    // In view under the presets, more than a phone's sheet shows at once.
    onNode(hasText("Add to plan") and hasClickAction()).assertIsDisplayed().performClick()
}

class PlanScreenTest {
    private val events = mutableListOf<String>()

    @Composable
    private fun Screen(state: PlanUiState) {
        PlanScreen(
            state = state,
            onBack = { events += "back" },
            onStepGoal = { events += "goal $it" },
            onPlanWeekly = { workout, days -> events += "weekly ${workout.text()} ${days.sorted()}" },
            onPlanOnce = { workout, day -> events += "once ${workout.text()} $day" },
            onPlanRoutine = { routine ->
                routine.plans.forEach { events += "described ${it.workout.text()} ${it.weekdays.sorted()} ${it.days}" }
                events += "goal ${routine.goal}"
            },
            onRemove = { id, _ -> events += "remove $id" },
            onSetReminder = { events += "reminder $it" },
        )
    }

    @Test
    fun `on a tablet the routine sits beside the goal and the one-offs`() = runUiTest(Window.TabletPortrait) {
        setThemedContent { Screen(state) }
        val goal = onNodeWithText(
            "Days a week you train: strength, conditioning, mobility or a sport",
        ).fetchSemanticsNode().boundsInRoot
        val routine = onNodeWithText("Routine").fetchSemanticsNode().boundsInRoot
        val oneOffs = onNodeWithText("One-offs").fetchSemanticsNode().boundsInRoot
        assertTrue(routine.left > goal.right, "Routine beside the goal: $goal, $routine")
        assertTrue(oneOffs.top > goal.bottom && oneOffs.right < routine.left, "One-offs under the goal: $oneOffs")
    }

    @Test
    fun `while loading it draws no cards`() = runUiTest {
        setThemedContent { Screen(PlanUiState.Loading) }
        onNodeWithText("Plan").assertExists()
        onNodeWithText("Weekly goal").assertDoesNotExist()
        onNodeWithText("Routine").assertDoesNotExist()
    }

    @Test
    fun `the goal steps either way and shows the streak`() = runUiTest {
        setThemedContent { Screen(state) }
        onNodeWithText("5-week streak").assertExists()
        onNodeWithContentDescription("Raise the goal").performClick()
        onNodeWithContentDescription("Lower the goal").performClick()
        assertEquals(listOf("goal 1", "goal -1"), events)
    }

    @Test
    fun `with no goal it reads off and cannot go lower`() = runUiTest {
        setThemedContent { Screen(state.copy(goal = null, streak = 0)) }
        onNodeWithText("Off").assertExists()
        onNodeWithContentDescription("Lower the goal").assertIsNotEnabled()
    }

    @Test
    fun `the reminder reads off and its sheet sets a time`() = runUiTest {
        setThemedContent { Screen(state) }
        onNodeWithText("Off. Set a time to be reminded on days with a workout planned").assertExists()
        onNodeWithText("Reminder").performClick()
        onNodeWithContentDescription("15 minutes later").performClick()
        onNodeWithText("18:00").performClick()
        onNodeWithText("Turn off reminders").assertDoesNotExist()
        onNode(hasText("Done") and hasClickAction()).performClick()
        assertEquals(listOf("reminder 435", "reminder 1080", "reminder 420"), events)
    }

    @Test
    fun `a reminder that is on shows its time and can be turned off`() = runUiTest {
        val on = state.reminder.copy(on = true, minuteOfDay = 18 * 60, text = "18:00")
        setThemedContent { Screen(state.copy(reminder = on)) }
        onNodeWithText("18:00 on days with a workout planned").assertExists()
        onNodeWithText("Reminder").performClick()
        onNodeWithText("Turn off reminders").performClick()
        assertEquals(listOf("reminder null"), events)
    }

    @Test
    fun `routine and one-off workouts come off with their own buttons`() = runUiTest {
        setThemedContent { Screen(state) }
        onNodeWithContentDescription("Remove Tabata from Monday").performClick()
        onNodeWithContentDescription("Remove HIIT 30/30, Tomorrow").performClick()
        assertEquals(listOf("remove 1", "remove 2"), events)
    }

    @Test
    fun `a weekday's plus plans a preset on that weekday and any others picked`() = runUiTest {
        setThemedContent { Screen(state) }
        onNodeWithContentDescription("Add a workout every Wednesday").performClick()
        // The routine's chip says Tabata too: take the sheet's choice.
        onNode(hasText("Tabata") and isSelectable()).performClick()
        // The routine's Friday row is read "Friday" too: take the sheet's toggle.
        onNode(hasContentDescription("Friday") and isToggleable()).performScrollTo().performClick()
        clickAdd()
        assertEquals(listOf("weekly Tabata [3, 5]"), events)
    }

    @Test
    fun `the program followed shows its days and a weekday's plus plans its next day`() = runUiTest {
        val ladders = builtInPrograms.first { it.key == ProgramKey.BuiltIn(ProgramId.PressLadders) }
        val lifting = state.copy(
            routine = state.routine.map { day ->
                if (day.weekday == 1) day.copy(plans = listOf(PlanEntry(3, PlanWorkout.Lift.ProgramDay, 3))) else day
            },
            programDay = ladders.day(1),
            programWeekdays = 1,
        )
        setThemedContent { Screen(lifting) }
        onNodeWithText("Press ladders 1-2-3").assertExists()
        onNodeWithText("2 of its 3 days have no place in your week").assertExists()
        onNodeWithContentDescription("Remove Next program day from Monday").assertExists()
        onNodeWithText("day 3", useUnmergedTree = true).assertExists()

        onNodeWithContentDescription("Add a workout every Wednesday").performClick()
        onNode(hasText("Strength") and isSelectable()).performClick()
        onNodeWithText("The program asks for 3 days a week").assertExists()
        onNodeWithText("Use Wed · Fri · Sun").performClick()
        clickAdd()
        assertEquals(listOf("weekly ProgramDay [3, 5, 7]"), events)
    }

    @Test
    fun `days of the program with no place are placed from its card`() = runUiTest {
        val ladders = builtInPrograms.first { it.key == ProgramKey.BuiltIn(ProgramId.PressLadders) }
        setThemedContent { Screen(state.copy(programDay = ladders.day(1), programWeekdays = 1)) }
        // It leads the page while it is short of them.
        val top = { text: String -> onNodeWithText(text).fetchSemanticsNode().positionInRoot.y }
        assertTrue(top("Place 2 days") < top("Weekly goal"))
        onNodeWithText("Place 2 days").performClick()
        // The sheet opens on Strength, with the program's day picked.
        onNode(hasText("Strength") and isSelectable()).assertIsSelected()
        onNodeWithText("The program asks for 3 days a week").assertExists()
    }

    @Test
    fun `with no program followed Lift offers any session`() = runUiTest {
        setThemedContent { Screen(state) }
        onNodeWithText("Add on a date").performClick()
        onNode(hasText("Strength") and isSelectable()).performClick()
        onNodeWithText("No program followed").assertExists()
        onNodeWithContentDescription("Saturday · 17").performClick()
        clickAdd()
        assertEquals(listOf("once AnySession ${TODAY + 2}"), events)
    }

    @Test
    fun `adding on a date plans one day`() = runUiTest {
        setThemedContent { Screen(state) }
        onNodeWithText("Add on a date").performClick()
        onNodeWithText("On the Timer").performClick()
        onNodeWithContentDescription("Saturday · 17").performScrollTo().performClick()
        clickAdd()
        assertEquals(listOf("once 40/20 ×6 ${TODAY + 2}"), events)
    }

    @Test
    fun `a routine typed in words previews its days and goes on the plan`() = runUiTest {
        setThemedContent { Screen(state) }
        onNodeWithContentDescription("Describe a routine").performClick()
        onNode(hasSetTextAction()).performTextInput("tabata mon wed fri, hiit 30/30 next sat, 4 a week")
        onNodeWithText("Mon · Wed · Fri", substring = true).assertExists()
        onNodeWithText("Sat · 17", substring = true).assertExists()
        onNodeWithText("Goal: 4 days a week").assertExists()
        clickAdd()
        assertEquals(
            listOf("described Tabata [1, 3, 5] []", "described HIIT 30/30 [] [${TODAY + 2}]", "goal 4"),
            events,
        )
    }

    @Test
    fun `a workout with no day says so and cannot be added`() = runUiTest {
        setThemedContent { Screen(state) }
        onNodeWithContentDescription("Describe a routine").performClick()
        onNode(hasSetTextAction()).performTextInput("tabata")
        onNodeWithText("No day, so it stays off the plan", substring = true).assertExists()
        onNode(hasText("Add to plan") and hasClickAction()).assertDoesNotExist()
    }
}

/** An interval plan by name, a session on Lift by its kind. */
private fun PlanWorkout.text(): String = (this as? PlanWorkout.Interval)?.name ?: toString()
