package dev.justinsmith.lift.acceptance

import dev.justinsmith.lift.domain.ProgramId
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `journeys/lift-program-day.xml`: a free session takes a day of a program from the sheet under its Next set
 * card, and is that day from then on; a day of a program not followed counts for none, and the followed
 * program's next day moves it on. An EMOM the day opens with, run through on its clock without Set done tapped, is
 * still up next; its card logs it as done in one go. A set that came out short is logged from its card with the reps
 * done; × leaves the session with its sets kept, or drops it once asked again; and Finish with sets to go asks first.
 */
class LiftProgramDayAcceptanceTest {
    @Test
    fun `a free session takes a day of a program not followed and no program moves on`() = liftScenario {
        startSession()
        see("Next set")
        see("Pick a day of any program to do now")
        doAProgramDay()
        seeNo("Your programs")
        pickProgram("Your first 100 swings")
        seeDays("Day 1", "Day 2", "Day 3")
        see("Deadlift · Two-hand swing")
        seeNo("Next")
        pickDay("Day 2")
        seeUpNext("1 of 12 sets")
        seeNextLiftShown("Deadlift")
        seeNo("Next set")
        seeNo("Do a program day")
        logNextSet()
        finishEarly("1 of 12 sets done")
        closeSummary()
        see("Follow a program")
        val session = app.storage.sessions.sessions.value.single()
        assertEquals(ProgramId.FirstHundredSwings.name to 2, session.programId to session.programDay)
    }

    @Test
    fun `a free session takes the followed program's next day and the program moves on`() = liftScenario {
        followProgram("Your first 100 swings")
        seeProgramDay("Day 1 of 12 · week 1")
        startFreeSession()
        doAProgramDay()
        see("Following")
        pickProgram("Your first 100 swings")
        seeDayNext("Day 1")
        pickDay("Day 1")
        seeUpNext("1 of 12 sets")
        logNextSet()
        finishEarly("1 of 12 sets done")
        closeSummary()
        seeProgramDay("Day 2 of 12 · week 1")
    }

    @Test
    fun `a set that came out short is logged from the card with the reps done`() = liftScenario {
        followProgram("Goblet squat and row")
        startProgramDay(1)
        seeUpNext("1 of 9 sets")
        see("× 10")
        fewerReps(2)
        see("× 8")
        logNextSet()
        seeUpNext("2 of 9 sets")
        seeSet("16 kg × 8")
        // The set after it is back to what the plan asks for.
        see("× 10")
        logNextSet()
        seeSet("16 kg × 10")
        assertEquals(listOf(8, 10), app.storage.sessions.sets.value.map { it.reps })
    }

    @Test
    fun `the close button leaves a session with its sets kept or drops it once asked again`() = liftScenario {
        followProgram("Goblet squat and row")
        startProgramDay(1)
        logNextSet()
        seeSet("16 kg × 10")
        closeSession()
        see("Its sets are kept. Resume session, on Today or Train, picks it up.")
        tap("Leave")
        tap("Resume session")
        seeUpNext("2 of 9 sets")
        seeSet("16 kg × 10")

        closeSession()
        tap("Discard session")
        see("Discard session?")
        see("Its sets are not saved.")
        tap("Discard")
        see("Start day 1")
        assertEquals(0, app.storage.sessions.sets.value.size)
    }

    @Test
    fun `finishing with sets to go asks first and Keep going stays on the day`() = liftScenario {
        followProgram("Goblet squat and row")
        startProgramDay(1)
        logNextSet()
        seeUpNext("2 of 9 sets")
        tap("Finish")
        see("Finish early?")
        see("1 of 9 sets done. What you did is saved, and the day counts as done.")
        tap("Keep going")
        seeNo("Finish early?")
        logNextSet()
        seeUpNext("3 of 9 sets")
        finishEarly("2 of 9 sets done")
        closeSummary()
        seeProgramDay("Day 2 of 8 · week 1")
    }

    @Test
    fun `an EMOM run through without Set done is logged as done from its card`() = liftScenario {
        followProgram("20 minutes beside BJJ")
        tap("Start day 1")
        seeUpNext("1 of 15 sets")
        startPlannedEmom()
        emomRunsOut(minutes = 15)
        see("Start EMOM")
        seeUpNext("1 of 15 sets")
        logEmomAsDone(sets = 15)
        see("Today's sets are done. Finish when you are.")
        seeNo("Start EMOM")
        assertEquals(15, app.storage.sessions.sets.value.size)
    }
}
