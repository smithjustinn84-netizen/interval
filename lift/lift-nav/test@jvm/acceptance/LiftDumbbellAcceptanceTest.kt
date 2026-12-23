package dev.justinsmith.lift.acceptance

import dev.justinsmith.interval.timer.WeightUnit
import dev.justinsmith.lift.fakes.FakeIntervalActivity
import kotlin.test.Test

/**
 * `journeys/lift-dumbbells.xml`: the dumbbell programs folded until a size is owned under Your equipment, the
 * full body followed, day 1's goblet squat at the dumbbell nearest ten, then a bench press off the plan with one in
 * each hand, and the summary.
 */
class LiftDumbbellAcceptanceTest {
    @Test
    fun `dumbbells owned open their programs and a day starts at the size nearest ten`() = liftScenario {
        tap("Follow a program")
        scrollTo("Show dumbbell programs")
        seeNo("Dumbbell full body")
        pressSystemBack()

        openEquipment()
        scrollTo("Your dumbbells")
        choose("5 kg")
        choose("9 kg")
        choose("12.5 kg")
        goBack()

        followProgram("Dumbbell full body")
        seeProgramDay("Day 1 of 24 · week 1", "Dumbbell goblet squat", "Dumbbell floor press", "Dumbbell row")
        startProgramDay(1)
        see("Up next · 1 of 15 sets")
        see("9 kg")
        logNextSet()
        seeSet("9 kg × 8")
        seeMoved("72 kg")

        openLogSheet()
        pickExercise("Dumbbell bench press", search = "dumbbell bench")
        seeChosen("9")
        choose("12.5")
        logFromSheet()
        // One dumbbell's weight is what the set says; both are what it moved.
        seeSet("2 × 12.5 kg × 8")
        seeMoved("272 kg")
        setsLogged(2)

        finishEarly("1 of 15 sets done")
        seeRecord("Dumbbell goblet squat", "Heaviest 9 kg × 8")
        seeRecord("Dumbbell bench press", "Heaviest 12.5 kg × 8")
        closeSummary()
        seeProgramDay("Day 2 of 24 · week 1", "Dumbbell Romanian deadlift", "Dumbbell overhead press · Two dumbbells")
    }

    @Test
    fun `dumbbells in pounds come in fives and a set says pounds`() = liftScenario(
        intervals = FakeIntervalActivity().apply { weightUnit.value = WeightUnit.Lb },
    ) {
        openEquipment()
        scrollTo("Your dumbbells")
        choose("20 lb")
        choose("30 lb")
        goBack()

        followProgram("Dumbbell full body")
        startProgramDay(1)
        see("20 lb")
        logNextSet()
        seeSet("20 lb × 8")
        seeMoved("160 lb")
    }
}
