package dev.justinsmith.lift.domain

import dev.justinsmith.interval.timer.WeightUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DumbbellsTest {
    private val press = BuiltInExercise.DumbbellFloorPress
    private val owned = listOf(5.0, 7.5, 10.0, 12.5, 15.0)

    private fun set(exercise: Exercise, kg: Double, reps: Int, double: Boolean = true, id: Long = 1) =
        SetLog.of(id, exercise, kg, reps, null, id, double = double)

    @Test
    fun `the sizes run a kilo at a time to ten then by two and a half`() {
        assertEquals(listOf(1.0, 2.0, 3.0), standardDumbbells.take(3))
        assertEquals(listOf(10.0, 12.5, 15.0), standardDumbbells.drop(9).take(3))
        assertEquals(50.0, standardDumbbells.last())
        assertEquals(standardDumbbells, dumbbellSizes(WeightUnit.Kg))
    }

    @Test
    fun `every pound size reads as itself once kept in kilograms`() {
        assertEquals(standardDumbbellsLb, dumbbellSizes(WeightUnit.Lb).map { dumbbellWeight(it, WeightUnit.Lb) })
        assertEquals(22.0, dumbbellWeight(10.0, WeightUnit.Lb))
        assertEquals(12.5, displayWeight(12.5, Equipment.Dumbbell, WeightUnit.Kg))
        assertEquals(50.0, Load.Dumbbell(lbToKg(25.0), double = true).movedWeight(WeightUnit.Lb))
    }

    @Test
    fun `equipment and its parts make a dumbbell load and a plan names it`() {
        assertEquals(Load.Dumbbell(12.5, double = true), Load.of(Equipment.Dumbbell, 12.5, double = true))
        assertEquals(Load.Dumbbell(12.5), Load.named(Equipment.Dumbbell, 12.5))
        assertNull(Load.named(Equipment.Dumbbell, null))
        assertEquals(12.5, Load.Dumbbell(12.5).weighedKg)
        assertTrue(Load.Dumbbell(12.5, double = true).double)
        // A lift only ever done with two takes two whatever was asked; one never done so takes one.
        assertEquals(Load.Dumbbell(10.0, double = true), press.taking(Load.Bell(10.0)))
        assertEquals(Load.Dumbbell(10.0), BuiltInExercise.DumbbellRow.taking(Load.Dumbbell(10.0, double = true)))
    }

    @Test
    fun `a dumbbell steps among those owned and among the rack with none said`() {
        val at = Load.Dumbbell(10.0, double = true)
        fun step(by: Int, sizes: List<Double>, unit: WeightUnit = WeightUnit.Kg) =
            at.stepped(by, bells = emptyList(), bar = null, offered = emptyList(), unit = unit, dumbbells = sizes)
        assertEquals(Load.Dumbbell(15.0, double = true), step(1, listOf(5.0, 10.0, 15.0)))
        assertEquals(Load.Dumbbell(5.0, double = true), step(-1, listOf(5.0, 10.0, 15.0)))
        assertNull(step(1, listOf(5.0, 10.0)))
        assertEquals(Load.Dumbbell(12.5, double = true), step(1, emptyList()))
        assertEquals(Load.Dumbbell(9.0, double = true), step(-1, emptyList()))
        assertEquals(Load.Dumbbell(lbToKg(25.0), double = true), step(1, emptyList(), WeightUnit.Lb))
    }

    @Test
    fun `a lift starts at the size nearest ten and a curl or a raise nearest five`() {
        assertEquals(10.0, startingDumbbellKg(press))
        assertEquals(5.0, startingDumbbellKg(BuiltInExercise.DumbbellCurl))
        assertEquals(5.0, startingDumbbellKg(BuiltInExercise.DumbbellLateralRaise))
        assertEquals(12.5, startingDumbbellKg(press, listOf(12.5, 20.0)))
        assertEquals(8.0, startingDumbbellKg(press, listOf(8.0, 12.0)))
        assertEquals(10.0, startingLoadKg(press))
    }

    @Test
    fun `a planned set with no load named starts at its dumbbell then goes by the last used`() {
        val planned = PlannedSet(press, reps = 8, side = null, double = true)
        fun load(history: List<SetLog>) = plannedLoad(
            planned,
            history,
            bar = null,
            offered = emptyList(),
            bellKg = 16.0,
            band = Band.Default,
            owned = listOf(16.0),
            dumbbells = listOf(7.5, 12.5),
        )
        assertEquals(Load.Dumbbell(7.5, double = true), load(emptyList()))
        assertEquals(Load.Dumbbell(12.5, double = true), load(listOf(set(press, 12.5, 8))))
    }

    @Test
    fun `a block builds its reps to the top of its range before the next dumbbell`() {
        val block = Block(press, rounds = 3, reps = 11, double = true).withRange(RepRange(8, 12))
        val gear = Gear(dumbbells = owned)
        val done = List(3) { set(press, 10.0, 11, id = it + 1L) }
        assertEquals(12, nextStep(block, done, gear)?.reps)
    }

    @Test
    fun `at the top of its range before a big jump it goes denser then more then the next size at the bottom`() {
        val top = Block(press, rounds = 3, reps = 12, double = true).withRange(RepRange(8, 12))
        val gear = Gear(dumbbells = owned)
        fun done(block: Block) = block.plannedSets().mapIndexed { i, _ -> set(press, 10.0, 12, id = i + 1L) }
        var block = top
        val kinds = mutableListOf<StepKind>()
        while (true) {
            val next = assertIs<Rung.Step>(rungOf(block, done(block), gear)).to
            kinds += stepKind(block, next)
            block = next
            if (kinds.last() == StepKind.Bell) break
        }
        // 10 to 12.5 is a quarter more: a big jump, so the rest comes down and the sets go up first.
        assertEquals(setOf(StepKind.Denser, StepKind.Volume, StepKind.Bell), kinds.toSet())
        assertEquals(Load.Dumbbell(12.5, double = true), block.load)
        assertEquals(8, block.reps)
        assertEquals(3, block.rounds)
        assertNull(block.origin)
        assertEquals(press, block.exercise)
    }

    @Test
    fun `a small jump is taken as soon as the range is topped`() {
        val block = Block(press, rounds = 3, reps = 12, double = true).withRange(RepRange(8, 12))
        val done = List(3) { set(press, 25.0, 12, id = it + 1L) }
        val next = nextStep(block, done, Gear(dumbbells = listOf(25.0, 27.5)))
        assertEquals(Load.Dumbbell(27.5, double = true), next?.load)
        assertEquals(8, next?.reps)
    }

    @Test
    fun `the heaviest dumbbell owned tops out with nothing harder to turn to`() {
        val block = Block(press, rounds = 5, reps = 12, double = true, rest = 60).withRange(RepRange(8, 12))
        val done = List(5) { set(press, 15.0, 12, id = it + 1L) }
        assertEquals(Rung.ToppedOut, rungOf(block, done, Gear(dumbbells = owned)))
    }

    @Test
    fun `a carry holds longer to a minute then takes the next dumbbell back at its seconds`() {
        val carry = BuiltInExercise.DumbbellFarmersCarry
        val block = Block(carry, rounds = 1, reps = 40, double = true)
        fun held(kg: Double, seconds: Int) =
            SetLog.of(1, carry, kg, 0, null, 1, double = true, seconds = seconds)
        val gear = Gear(dumbbells = listOf(20.0, 22.5))
        assertEquals(45, nextStep(block, listOf(held(20.0, 40)), gear)?.reps)
        val minute = block.copy(reps = 60, origin = block)
        val next = nextStep(minute, listOf(held(20.0, 60)), gear)
        assertEquals(Load.Dumbbell(22.5, double = true), next?.load)
        assertEquals(40, next?.reps)
    }

    @Test
    fun `an easier day takes the next dumbbell lighter`() {
        val block = Block(press, rounds = 3, reps = 8, double = true)
        val easier = block.easier(Load.Dumbbell(10.0, double = true), Gear(dumbbells = owned), baseRest = 90)
        assertEquals(Load.Dumbbell(7.5, double = true), easier.load)
        val lightest = block.easier(Load.Dumbbell(5.0, double = true), Gear(dumbbells = owned), baseRest = 90)
        assertNull(lightest.load)
    }

    @Test
    fun `a snatch at a dumbbell new to it is grooved light first`() {
        val snatch = BuiltInExercise.DumbbellSnatch
        val done = listOf(set(snatch, 10.0, 5, double = false))
        assertTrue(snatch.firstAtBell(Load.Dumbbell(12.5), owned, done))
        assertFalse(snatch.firstAtBell(Load.Dumbbell(10.0), owned, done))
        assertFalse(snatch.firstAtBell(Load.Dumbbell(5.0), owned, emptyList()))
        assertFalse(press.firstAtBell(Load.Dumbbell(12.5, double = true), owned, emptyList()))
    }

    @Test
    fun `dumbbells are owned once a size is and two of them load the grip twice`() {
        assertFalse(Equipment.Dumbbell in ownedEquipment(listOf(16.0), emptyList()))
        assertTrue(Equipment.Dumbbell in ownedEquipment(emptyList(), emptyList(), dumbbells = listOf(10.0)))
        val rdl = BuiltInExercise.DumbbellRomanianDeadlift
        val one = SetLog(1, rdl, Load.Dumbbell(10.0), 10, null, 0)
        assertEquals(one.gripLoad * 2, set(rdl, 10.0, 10).gripLoad)
        assertTrue(BuiltInExercise.DumbbellSnatch.faults.isEmpty())
    }

    @Test
    fun `an exercise of the users own done with dumbbells can take one or two`() {
        val own = CustomExercise("a", "Hammer curl", Equipment.Dumbbell, Measure.Reps, perSide = false, Focus.UpperBody)
        assertEquals(Doubles.Optional, own.doubles)
        assertEquals(1, own.movement.grip)
        assertEquals(dumbbellLifts, ExerciseDraft(equipment = Equipment.Dumbbell).figures)
    }
}
