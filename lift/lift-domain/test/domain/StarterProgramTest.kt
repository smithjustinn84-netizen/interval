package dev.justinsmith.lift.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StarterProgramTest {
    private val rest = RestClock.DEFAULT_SECONDS

    private val oneBell = program(ProgramId.BjjOneBell)

    private fun pick(
        minutes: Int,
        prefer: ProgramFamily? = null,
        pair: Boolean = false,
        programs: List<Program> = programCatalogue(),
    ) = (starterProgram(minutes, rest, prefer, pair, programs)?.key as? ProgramKey.BuiltIn)?.id

    /** A new built-in lands on one side or the other here: say which before it can be picked for someone. */
    @Test
    fun `the built-ins one bell is enough for`() {
        val oneBell = builtInPrograms.filter { it.oneBell }.map { (it.key as ProgramKey.BuiltIn).id }.toSet()
        val not = setOf(
            // Two bells.
            ProgramId.ArmorBuildingFormula,
            ProgramId.FifteenMinuteKettlebell,
            ProgramId.GrapplerStrength,
            ProgramId.BjjKettlebell,
            // A bar to hang from, or a bench.
            ProgramId.TenThousandSwings,
            ProgramId.BellsAndBodyweight,
            ProgramId.BodyweightBasics,
            ProgramId.BodyweightEmom,
            // Bands, and the barbell.
            ProgramId.BandsAndBells,
            ProgramId.BandBasics,
            ProgramId.OlympicFoundations,
            ProgramId.BarbellFiveByFive,
            // Dumbbells, alone or beside the bar.
            ProgramId.DumbbellFullBody,
            ProgramId.DumbbellUpperLower,
            ProgramId.BarbellAndDumbbells,
            // The bar, a pull-up bar and a box.
            ProgramId.FunctionalAllRounder,
        )
        assertEquals(ProgramId.entries.toSet() - not, oneBell)
    }

    @Test
    fun `a lift that is only ever done with two bells rules its program out`() {
        val farmers = Program(ProgramKey.Custom("a"), listOf(listOf(Block(BuiltInExercise.FarmersWalk, 3, 30))), 2, 4)
        val swings = Program(ProgramKey.Custom("b"), listOf(listOf(Block(BuiltInExercise.TwoHandSwing, 5, 10))), 2, 4)
        assertFalse(farmers.oneBell)
        assertTrue(swings.oneBell)
    }

    @Test
    fun `the session's length picks a beginner's program that fills it`() {
        assertEquals(ProgramId.FirstHundredSwings, pick(15))
        assertEquals(ProgramId.KettlebellFoundations, pick(20))
        assertEquals(ProgramId.BeginnerFullBody, pick(30))
    }

    @Test
    fun `with no beginner's program that short any that fits is taken`() {
        assertEquals(ProgramId.GobletSquatRow, pick(10))
    }

    @Test
    fun `a grappler with one bell is started on the program built around the mat once it fits`() {
        assertEquals(20..20, oneBell.dayMinutes(RestClock.DEFAULT_SECONDS))
        assertTrue(oneBell.oneBell)
        assertEquals(ProgramId.BjjOneBell, pick(20, ProgramFamily.Grappling))
        assertEquals(ProgramId.BjjOneBell, pick(30, ProgramFamily.Grappling))
        // Not for someone who never said BJJ, and not when its days are too long.
        assertEquals(ProgramId.KettlebellFoundations, pick(20))
        assertEquals(pick(15), pick(15, ProgramFamily.Grappling))
    }

    @Test
    fun `nobody is started on a program no longer offered`() {
        val picked = (5..60 step 5).flatMap { minutes ->
            ProgramFamily.entries.flatMap { family ->
                listOf(pick(minutes, family), pick(minutes, family, pair = true))
            }
        }
        assertTrue(picked.none { it in retiredPrograms })
    }

    @Test
    fun `a grappler with a pair is started on the program built around the mat once it fits`() {
        val bjj = builtInPrograms.single { it.key == ProgramKey.BuiltIn(ProgramId.BjjKettlebell) }
        assertEquals(15..20, bjj.dayMinutes(RestClock.DEFAULT_SECONDS))
        assertEquals(ProgramId.BjjKettlebell, pick(20, ProgramFamily.Grappling, pair = true))
        assertEquals(ProgramId.BjjKettlebell, pick(30, ProgramFamily.Grappling, pair = true))
        // Too short for its longer day: the grappler's one-bell picks as before.
        assertEquals(pick(15, ProgramFamily.Grappling), pick(15, ProgramFamily.Grappling, pair = true))
    }

    @Test
    fun `a pair opens the programs done with two and the others stay`() {
        val abf = builtInPrograms.single { it.key == ProgramKey.BuiltIn(ProgramId.ArmorBuildingFormula) }
        val bars = builtInPrograms.single { it.key == ProgramKey.BuiltIn(ProgramId.BodyweightBasics) }
        assertFalse(abf.oneBell)
        assertTrue(abf.pairOfBells)
        assertFalse(bars.pairOfBells)
        assertTrue(builtInPrograms.filter { it.oneBell }.all { it.pairOfBells })
    }

    @Test
    fun `with nothing that short the shortest is taken`() {
        assertEquals(ProgramId.GobletSquatRow, pick(5))
    }

    @Test
    fun `the days are timed at the rest the user takes`() {
        val swings = Program(ProgramKey.Custom("b"), listOf(listOf(Block(BuiltInExercise.GobletSquat, 5, 10))), 2, 4)
        // Five sets of ten with four rests: under five minutes at 30 seconds, about ten at two minutes.
        assertEquals(swings, starterProgram(5, restSeconds = 30, programs = listOf(swings)))
        assertEquals(5..5, swings.dayMinutes(30))
        assertEquals(10..10, swings.dayMinutes(120))
    }

    @Test
    fun `with nothing for one bell there is no program`() {
        val doubles = builtInPrograms.filter { !it.oneBell }
        assertNull(starterProgram(20, rest, programs = doubles))
    }

    private fun pickFor(
        minutes: Int,
        gear: StarterGear,
        sport: StarterSport? = null,
    ) = (starterProgram(minutes, rest, gear, sport)?.key as? ProgramKey.BuiltIn)?.id

    @Test
    fun `each equipment tier picks a matching starter program`() {
        assertNull(pickFor(20, StarterGear()))
        assertEquals(ProgramId.BarbellFiveByFive, pickFor(20, StarterGear(barbell = true)))
        assertEquals(ProgramId.BarbellFiveByFive, pickFor(30, StarterGear(barbell = true)))
        assertEquals(ProgramId.BandBasics, pickFor(20, StarterGear(bands = true)))
        assertEquals(ProgramId.BodyweightBasics, pickFor(20, StarterGear(pullUpBar = true)))
        assertEquals(ProgramId.BodyweightFloor, pickFor(20, StarterGear(bodyweight = true)))
        assertEquals(ProgramId.BodyweightBasics, pickFor(20, StarterGear(pullUpBar = true, bodyweight = true)))
    }

    @Test
    fun `dumbbells alone pick the full body and with a bar the program that uses both`() {
        assertEquals(ProgramId.DumbbellFullBody, pickFor(45, StarterGear(dumbbells = true)))
        // Too short for any of it: still the full body, the one that needs no bench.
        assertEquals(ProgramId.DumbbellFullBody, pickFor(10, StarterGear(dumbbells = true)))
        assertEquals(ProgramId.BarbellAndDumbbells, pickFor(60, StarterGear(barbell = true, dumbbells = true)))
        assertEquals(ProgramId.BarbellFiveByFive, pickFor(10, StarterGear(barbell = true, dumbbells = true)))
        // A bell owned keeps the kettlebell programs first.
        val withBell = pickFor(30, StarterGear(oneBell = true, dumbbells = true))
        assertTrue(program(withBell!!).days.flatten().none { it.exercise.equipment == Equipment.Dumbbell })
    }

    @Test
    fun `dumbbells alone never get a program that wants a bench`() {
        val dumbbells = StarterGear(dumbbells = true)
        assertTrue(program(ProgramId.DumbbellFullBody).supportedBy(dumbbells))
        assertFalse(program(ProgramId.DumbbellUpperLower).supportedBy(dumbbells))
        assertFalse(program(ProgramId.BarbellAndDumbbells).supportedBy(dumbbells))
        assertTrue(program(ProgramId.BarbellAndDumbbells).supportedBy(StarterGear(barbell = true, dumbbells = true)))
        assertFalse(program(ProgramId.BarbellAndDumbbells).supportedBy(StarterGear(barbell = true)))
    }

    @Test
    fun `climbing prefers shoulder armor with a bell and bands and bells with bands`() {
        assertEquals(ProgramId.ShoulderArmor, pickFor(30, StarterGear(oneBell = true), StarterSport.Climbing))
        assertEquals(
            ProgramId.BandsAndBells,
            pickFor(30, StarterGear(oneBell = true, bands = true), StarterSport.Climbing),
        )
        assertEquals(ProgramId.BarbellFiveByFive, pickFor(30, StarterGear(barbell = true), StarterSport.Climbing))
        assertEquals(ProgramId.BodyweightFloor, pickFor(20, StarterGear(bodyweight = true), StarterSport.Climbing))
    }

    @Test
    fun `running prefers two-day strength programs beside run days`() {
        assertEquals(ProgramId.GobletSquatRow, pickFor(15, StarterGear(oneBell = true), StarterSport.Running))
        assertEquals(ProgramId.GobletSquatRow, pickFor(20, StarterGear(oneBell = true), StarterSport.Running))
        assertEquals(ProgramId.BeginnerFullBody, pickFor(30, StarterGear(oneBell = true), StarterSport.Running))
        assertEquals(
            ProgramId.BandsAndBells,
            pickFor(30, StarterGear(oneBell = true, bands = true), StarterSport.Running),
        )
        assertEquals(ProgramId.BodyweightFloor, pickFor(20, StarterGear(bodyweight = true), StarterSport.Running))
    }
}
