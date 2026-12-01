package dev.justinsmith.lift.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProgramsTest {
    private fun logged(exercise: Exercise, side: Side? = null) = SetLog.of(0, exercise, 24.0, 10, side, 0)

    @Test
    fun `a one-sided block is done on both sides and an EMOM alternates by minute`() {
        assertEquals(10, Block(BuiltInExercise.GetUp, rounds = 5, reps = 1).plannedSets().size)
        val emom = Block(BuiltInExercise.Clean, rounds = 4, reps = 3, kind = BlockKind.Emom).plannedSets()
        assertEquals(listOf(Side.Left, Side.Right, Side.Left, Side.Right), emom.map { it.side })
    }

    @Test
    fun `a ladder climbs its rungs on each side`() {
        val ladder = Block(BuiltInExercise.Press, rounds = 2, kind = BlockKind.Ladder, rungs = listOf(1, 2, 3))
        assertEquals(listOf(1, 1, 2, 2, 3, 3, 1, 1, 2, 2, 3, 3), ladder.plannedSets().map { it.reps })
        assertEquals(24, ladder.totalReps)
    }

    @Test
    fun `the daily program is 100 swings and 10 get-ups`() {
        val day = assertNotNullDay(program(ProgramId.DailySwingsGetUps).dayAfter(0))
        assertEquals(100, day.blocks[0].totalReps)
        assertEquals(10, day.blocks[1].totalReps)
    }

    @Test
    fun `days follow in turn and the program ends after its weeks`() {
        val ladders = program(ProgramId.PressLadders)
        assertEquals(ladders.days[1], ladders.dayAfter(1)?.blocks)
        assertEquals(2, ladders.dayAfter(3)?.week)
        assertEquals(ladders.days[0], ladders.dayAfter(3)?.blocks)
        assertNull(ladders.dayAfter(ladders.totalDays))
    }

    @Test
    fun `a day past the program's weeks still lays out`() {
        val goblets = program(ProgramId.GobletSquatRow)
        val day = goblets.day(goblets.totalDays + 1)
        assertEquals(goblets.days[0], day.blocks)
        assertEquals(goblets.weeks + 1, day.week)
        assertEquals(goblets.dayAfter(2), goblets.day(3))
    }

    @Test
    fun `the next planned set skips what has been logged by lift and side`() {
        val planned = Block(BuiltInExercise.GetUp, rounds = 2, reps = 1).plannedSets() // L R L R
        assertEquals(0, nextPlanned(planned, emptyList()))
        assertEquals(1, nextPlanned(planned, listOf(logged(BuiltInExercise.GetUp, Side.Left))))
        assertEquals(
            3,
            nextPlanned(
                planned,
                listOf(
                    logged(BuiltInExercise.GetUp, Side.Left),
                    logged(BuiltInExercise.GetUp, Side.Right),
                    logged(BuiltInExercise.GetUp, Side.Left),
                ),
            ),
        )
        assertNull(
            nextPlanned(
                planned,
                List(2) { logged(BuiltInExercise.GetUp, Side.Left) } +
                    List(2) { logged(BuiltInExercise.GetUp, Side.Right) },
            ),
        )
    }

    @Test
    fun `the suggested bell is the last used for the lift`() {
        val history =
            listOf(
                SetLog.of(0, BuiltInExercise.Press, 16.0, 5, Side.Left, 0),
                SetLog.of(0, BuiltInExercise.Press, 20.0, 3, Side.Left, 1),
            )
        assertEquals(20.0, suggestedBell(BuiltInExercise.Press, false, history, fallback = 12.0))
        assertEquals(12.0, suggestedBell(BuiltInExercise.Snatch, false, history, fallback = 12.0))
    }

    @Test
    fun `the suggested bell for two bells is the last pair used else the last single`() {
        val single = SetLog.of(0, BuiltInExercise.Press, 20.0, 3, Side.Left, 0)
        val pair = SetLog.of(0, BuiltInExercise.Press, 16.0, 5, null, 1, double = true)
        assertEquals(20.0, suggestedBell(BuiltInExercise.Press, true, listOf(single), fallback = 12.0))
        assertEquals(16.0, suggestedBell(BuiltInExercise.Press, true, listOf(pair, single), fallback = 12.0))
        assertEquals(20.0, suggestedBell(BuiltInExercise.Press, false, listOf(single, pair), fallback = 12.0))
    }

    @Test
    fun `a block with two bells plans sets with no side and its EMOM does not alternate`() {
        val sets = Block(BuiltInExercise.Clean, rounds = 3, reps = 5, double = true).plannedSets()
        assertEquals(List(3) { PlannedSet(BuiltInExercise.Clean, 5, null, double = true) }, sets)
        val emom = Block(
            BuiltInExercise.Press,
            rounds = 4,
            reps = 3,
            kind = BlockKind.Emom,
            double = true,
        ).plannedSets()
        assertEquals(List(4) { null }, emom.map { it.side })
    }

    @Test
    fun `a planned double set of a one-sided lift is not done by a single one`() {
        val planned = Block(BuiltInExercise.Clean, rounds = 1, reps = 5, double = true).plannedSets()
        assertEquals(0, nextPlanned(planned, listOf(logged(BuiltInExercise.Clean, Side.Left))))
        assertNull(nextPlanned(planned, listOf(SetLog.of(0, BuiltInExercise.Clean, 16.0, 5, null, 0, double = true))))
    }

    @Test
    fun `the Armor Building Complex is planned with two bells`() {
        assertTrue(program(ProgramId.ArmorBuildingFormula).days[0].single().double)
    }

    @Test
    fun `ten thousand swings is 500 swings a session for 20 sessions across four strength pairings`() {
        val swings = program(ProgramId.TenThousandSwings)
        assertEquals(20, swings.totalDays)
        swings.days.forEach { day -> assertEquals(500, day[0].totalReps) }
        assertEquals(
            listOf(
                BuiltInExercise.Press,
                BuiltInExercise.GobletSquat,
                BuiltInExercise.ChinUp,
                BuiltInExercise.BenchDip,
            ),
            swings.days.map { it[1].exercise },
        )
    }

    @Test
    fun `the armor building formula alternates the complex and double press ladders`() {
        val abf = program(ProgramId.ArmorBuildingFormula)
        assertEquals(BuiltInExercise.ArmorBuildingComplex, abf.dayAfter(0)?.blocks?.single()?.exercise)
        val press = abf.dayAfter(1)?.blocks?.single()
        assertEquals(BuiltInExercise.Press, press?.exercise)
        assertEquals(true, press?.double)
        assertEquals(listOf(2, 3, 5, 10), press?.rungs)
        assertEquals(BuiltInExercise.ArmorBuildingComplex, abf.dayAfter(2)?.blocks?.single()?.exercise)
        // Week two opens with the press day so both days get six sessions apiece every four weeks.
        assertEquals(BuiltInExercise.Press, abf.dayAfter(3)?.blocks?.single()?.exercise)
        assertEquals(24, abf.totalDays)
    }

    @Test
    fun `easy strength is 40 days ending in a carry and the countdown is 55 squats`() {
        val easy = program(ProgramId.EasyStrength)
        assertEquals(40, easy.totalDays)
        assertEquals(BuiltInExercise.SuitcaseCarry, easy.days.single().last().exercise)
        val countdown = assertNotNullDay(program(ProgramId.SwingSquatCountdown).dayAfter(0))
        assertEquals(55, countdown.blocks[0].totalReps)
        assertEquals(150, countdown.blocks[1].totalReps)
    }

    @Test
    fun `one stop shop pairs 125 swings with the five basic movements`() {
        val shop = program(ProgramId.OneStopShop)
        assertEquals(18, shop.totalDays)
        val blocks = shop.days.single()
        assertEquals(125, blocks.first().totalReps)
        assertEquals(
            listOf(
                BuiltInExercise.TwoHandSwing,
                BuiltInExercise.Press,
                BuiltInExercise.Row,
                BuiltInExercise.Deadlift,
                BuiltInExercise.GobletSquat,
                BuiltInExercise.SuitcaseCarry,
            ),
            blocks.map { it.exercise },
        )
    }

    @Test
    fun `a program key is stored and read back`() {
        val keys = listOf(ProgramKey.BuiltIn(ProgramId.EasyStrength), ProgramKey.Custom("0123abcd"))
        keys.forEach { assertEquals(it, ProgramKey.parse(it.stored)) }
        assertEquals("EasyStrength", keys[0].stored)
        assertNull(ProgramKey.parse("NotAProgram"))
        assertNull(ProgramKey.parse("custom:"))
    }

    @Test
    fun `a retired built-in is off the catalogue and still a program`() {
        val offered = programCatalogue().map { (it.key as ProgramKey.BuiltIn).id }
        assertEquals(ProgramId.entries - retiredPrograms, offered)
        retiredPrograms.forEach { id ->
            // Stored by its id: a session done of it, or someone following it, finds it as before.
            assertEquals(ProgramKey.BuiltIn(id), ProgramKey.parse(id.name))
            assertTrue(program(id).retired)
        }
    }

    /** The catalogue, curated: a new built-in, or one retired, changes this list on purpose. */
    @Test
    fun `the catalogue is a short list a family`() {
        val offered = programCatalogue().groupBy({ it.family }, { (it.key as ProgramKey.BuiltIn).id })
        assertEquals(
            mapOf<ProgramFamily?, List<ProgramId>>(
                ProgramFamily.Classic to listOf(
                    ProgramId.GobletSquatRow,
                    ProgramId.SimpleAndSinister,
                    ProgramId.RiteOfPassage,
                    ProgramId.IronCardio,
                ),
                ProgramFamily.DanJohn to listOf(
                    ProgramId.EasyStrength,
                    ProgramId.ArmorBuildingFormula,
                    ProgramId.TenThousandSwings,
                ),
                ProgramFamily.Grappling to listOf(
                    ProgramId.ShoulderArmor,
                    ProgramId.BjjKettlebell,
                    ProgramId.BjjOneBell,
                ),
                ProgramFamily.Beginner to listOf(
                    ProgramId.KettlebellFoundations,
                    ProgramId.FirstHundredSwings,
                    ProgramId.BeginnerFullBody,
                ),
                ProgramFamily.Mixed to listOf(
                    ProgramId.BodyweightBasics,
                    ProgramId.BodyweightFloor,
                    ProgramId.BandsAndBells,
                    ProgramId.BandBasics,
                ),
                ProgramFamily.Barbell to listOf(
                    ProgramId.OlympicFoundations,
                    ProgramId.BarbellFiveByFive,
                    ProgramId.BarbellAndDumbbells,
                ),
                ProgramFamily.Dumbbell to listOf(ProgramId.DumbbellFullBody, ProgramId.DumbbellUpperLower),
                ProgramFamily.Functional to listOf(ProgramId.FunctionalBasics, ProgramId.FunctionalAllRounder),
            ),
            offered,
        )
    }

    @Test
    fun `with no bar the barbell programs are off the catalogue unless one is followed`() {
        val withoutBar = programCatalogue(bar = false)
        assertEquals(programCatalogue().filterNot { it.barbell }, withoutBar)
        assertTrue(withoutBar.none { it.family == ProgramFamily.Barbell })
        val fiveByFive = ProgramKey.BuiltIn(ProgramId.BarbellFiveByFive)
        assertEquals(
            listOf(program(ProgramId.BarbellFiveByFive)),
            programCatalogue(fiveByFive, bar = false) - withoutBar,
        )
    }

    @Test
    fun `the catalogue keeps a retired program for whoever follows it`() {
        val followed = ProgramKey.BuiltIn(ProgramId.GripAndPull)
        val offered = programCatalogue(followed)
        assertEquals(listOf(program(ProgramId.GripAndPull)), offered - programCatalogue().toSet())
        // In its place among the others, so its family lists it where it always was.
        assertEquals(builtInPrograms.filter { it in offered }, offered)
    }

    @Test
    fun `the programs put before a grappler are grapplers' programs on offer`() {
        assertEquals(ProgramId.BjjKettlebell, besideTheMat.first())
        assertTrue(besideTheMat.all { it.family == ProgramFamily.Grappling && it !in retiredPrograms })
        assertTrue(grapplersPrograms.all { it in besideTheMat })
    }

    @Test
    fun `every built-in has days and each day a block`() {
        assertEquals(ProgramId.entries.size, builtInPrograms.size)
        assertEquals(ProgramId.entries.map { ProgramKey.BuiltIn(it) }, builtInPrograms.map { it.key })
    }

    @Test
    fun `simple and sinister is 100 one-arm swings and 10 get-ups a day`() {
        val day = assertNotNullDay(program(ProgramId.SimpleAndSinister).dayAfter(0))
        assertEquals(100, day.blocks[0].totalReps)
        assertEquals(10, day.blocks[1].totalReps)
        assertEquals(60, day.program.totalDays)
    }

    @Test
    fun `rite of passage presses most on the heavy day and least on the light`() {
        val (heavy, light, medium) = program(ProgramId.RiteOfPassage).days.map { it[0] }
        listOf(heavy, light, medium).forEach { assertEquals(5, it.rounds) }
        assertTrue(light.totalReps < medium.totalReps && medium.totalReps < heavy.totalReps)
    }

    @Test
    fun `snatch test prep has a day at the test pace of 100 in 5 minutes`() {
        val test = program(ProgramId.SnatchTestPrep).days[2].single()
        assertEquals(BlockKind.Emom, test.kind)
        assertEquals(5, test.rounds)
        assertEquals(100, test.totalReps)
    }

    @Test
    fun `the fifteen-minute kettlebell plan alternates a three-lift circuit and a fifteen-minute EMOM`() {
        val plan = program(ProgramId.FifteenMinuteKettlebell)
        assertEquals(18, plan.totalDays)
        val (strength, conditioning) = plan.days
        assertEquals(
            listOf(BuiltInExercise.FrontSquat, BuiltInExercise.CleanAndPress, BuiltInExercise.Row),
            strength.map { it.exercise },
        )
        assertTrue(strength.all { it.double && it.rounds == 3 })
        assertEquals(listOf(8 to 12, 6 to 12, 10 to 15), strength.map { it.reps to it.range?.top })
        assertEquals(listOf(BuiltInExercise.TwoHandSwing, BuiltInExercise.Thruster), conditioning.map { it.exercise })
        assertEquals(15, conditioning.sumOf { it.rounds })
        assertTrue(conditioning.all { it.kind == BlockKind.Emom })
        assertTrue(conditioning[1].double)
    }

    @Test
    fun `round conditioning is four six-minute rounds a day`() {
        program(ProgramId.RoundConditioning).days.forEach { day ->
            assertEquals(4, day.size)
            day.forEach { assertEquals(6, it.plannedSets().size) }
        }
    }

    @Test
    fun `only the mixed and bar and dumbbell and functional programs go past bells and bodyweight`() {
        // Nothing to buy beyond a bell: bodyweight is allowed, bands, the mat and a bar are not.
        builtInPrograms.filter {
            (it.key as ProgramKey.BuiltIn).id.family !in
                setOf(ProgramFamily.Mixed, ProgramFamily.Barbell, ProgramFamily.Dumbbell, ProgramFamily.Functional)
        }
            .flatMap { it.days.flatten() }
            .forEach {
                assertTrue(it.exercise.equipment in setOf(Equipment.Kettlebell, Equipment.Bodyweight), "${it.exercise}")
            }
        assertEquals(
            listOf(
                ProgramId.GrapplerStrength,
                ProgramId.RoundConditioning,
                ProgramId.GripAndPull,
                ProgramId.ShoulderArmor,
                ProgramId.BjjKettlebell,
                ProgramId.BjjOneBell,
            ),
            ProgramId.entries.filter { it.family == ProgramFamily.Grappling },
        )
    }

    @Test
    fun `the barbell family is Olympic foundations and a 5x5 of barbell lifts alone and one with dumbbells`() {
        assertEquals(
            listOf(ProgramId.OlympicFoundations, ProgramId.BarbellFiveByFive, ProgramId.BarbellAndDumbbells),
            ProgramId.entries.filter { it.family == ProgramFamily.Barbell },
        )
        listOf(ProgramId.OlympicFoundations, ProgramId.BarbellFiveByFive).forEach { id ->
            program(id).days.flatten().forEach {
                assertTrue(it.exercise in barbellLifts, it.exercise.key)
                assertNull(it.load)
            }
        }
        assertEquals(36, program(ProgramId.BarbellFiveByFive).totalDays)
        assertEquals(24, program(ProgramId.OlympicFoundations).totalDays)
    }

    @Test
    fun `the dumbbell family is two programs of dumbbell lifts alone building within a range`() {
        assertEquals(
            listOf(ProgramId.DumbbellFullBody, ProgramId.DumbbellUpperLower),
            ProgramId.entries.filter { it.family == ProgramFamily.Dumbbell },
        )
        listOf(ProgramId.DumbbellFullBody, ProgramId.DumbbellUpperLower).forEach { id ->
            program(id).days.flatten().forEach {
                assertTrue(it.exercise in dumbbellLifts, it.exercise.key)
                assertNull(it.load)
                assertEquals(it.exercise.doubled(it.double), it.double, it.exercise.key)
                // The snatch is thrown and the carry held; everything else earns its next dumbbell by reps.
                val plain = setOf<Exercise>(BuiltInExercise.DumbbellSnatch, BuiltInExercise.DumbbellFarmersCarry)
                assertEquals(it.exercise !in plain, it.ranged != null, it.exercise.key)
            }
        }
        assertEquals(24, program(ProgramId.DumbbellFullBody).totalDays)
        assertEquals(32, program(ProgramId.DumbbellUpperLower).totalDays)
        // The full body needs nothing but the dumbbells: no bench, no box.
        val bench = setOf<Exercise>(BuiltInExercise.DumbbellBenchPress, BuiltInExercise.DumbbellStepUp)
        assertTrue(program(ProgramId.DumbbellFullBody).days.flatten().none { it.exercise in bench })
    }

    @Test
    fun `the bar and dumbbells program leads each day under the bar and names no load`() {
        val both = program(ProgramId.BarbellAndDumbbells)
        both.days.forEach { day ->
            assertEquals(Equipment.Barbell, day.first().exercise.equipment)
            assertTrue(day.any { it.exercise.equipment == Equipment.Dumbbell })
            day.forEach {
                assertTrue(it.exercise in barbellLifts + dumbbellLifts, it.exercise.key)
                assertNull(it.load)
            }
        }
        assertEquals(24, both.totalDays)
    }

    @Test
    fun `a functional day is a strength lift then a couplet then a finish against the clock`() {
        val ids = listOf(ProgramId.FunctionalBasics, ProgramId.FunctionalAllRounder)
        assertEquals(ids, ProgramId.entries.filter { it.family == ProgramFamily.Functional })
        ids.map(::program).flatMap { it.days }.forEach { day ->
            assertEquals(BlockKind.Sets, day.first().kind)
            assertNull(day.first().superset)
            assertEquals(1, day.supersets().size, day.toString())
            assertTrue(day.last().kind == BlockKind.Density || day.last().kind == BlockKind.Emom, day.toString())
            day.forEach { assertNull(it.load) }
        }
        assertEquals(24, program(ProgramId.FunctionalBasics).totalDays)
        assertEquals(32, program(ProgramId.FunctionalAllRounder).totalDays)
    }

    @Test
    fun `the functional basics need one bell and the floor and the all-rounder a bar too`() {
        val basics = program(ProgramId.FunctionalBasics)
        assertTrue(basics.oneBell)
        assertFalse(basics.barbell)
        val allRounder = program(ProgramId.FunctionalAllRounder)
        assertTrue(allRounder.barbell)
        // Under its own family, yet folded away with the barbell's for someone with no bar.
        val noBar = programCatalogue(bar = false)
        assertTrue(basics in noBar)
        assertTrue(allRounder !in noBar)
        assertTrue(allRounder in programCatalogue(ProgramKey.BuiltIn(ProgramId.FunctionalAllRounder), bar = false))
    }

    @Test
    fun `with no dumbbells the programs that ask for them are off the catalogue unless one is followed`() {
        val without = programCatalogue(dumbbells = false)
        assertEquals(programCatalogue().filterNot { it.dumbbell }, without)
        assertTrue(without.none { it.family == ProgramFamily.Dumbbell })
        assertTrue(without.none { it.key == ProgramKey.BuiltIn(ProgramId.BarbellAndDumbbells) })
        val fullBody = ProgramKey.BuiltIn(ProgramId.DumbbellFullBody)
        assertEquals(
            listOf(program(ProgramId.DumbbellFullBody)),
            programCatalogue(fullBody, dumbbells = false) - without,
        )
        // The one with both wants both.
        assertTrue(programCatalogue(bar = false).none { it.key == ProgramKey.BuiltIn(ProgramId.BarbellAndDumbbells) })
    }

    @Test
    fun `getting started has four programs and the swings build to 100 a day`() {
        assertEquals(
            listOf(
                ProgramId.KettlebellFoundations,
                ProgramId.FirstHundredSwings,
                ProgramId.BeginnerFullBody,
                ProgramId.GetUpPractice,
            ),
            ProgramId.entries.filter { it.family == ProgramFamily.Beginner },
        )
        val swings = program(ProgramId.FirstHundredSwings)
        assertEquals(listOf(50, 80, 100), swings.days.map { it[1].totalReps })
        assertEquals(BuiltInExercise.Deadlift, swings.dayAfter(0)?.blocks?.first()?.exercise)
    }

    @Test
    fun `a hold is only ever planned as sets of seconds`() {
        val holds = builtInPrograms.flatMap { it.days.flatten() }.filter { it.exercise.measure == Measure.Time }
        assertTrue(holds.isNotEmpty())
        holds.forEach { assertEquals(BlockKind.Sets, it.kind) }
        val plank = program(ProgramId.BodyweightBasics).days[0].last().plannedSets().first()
        assertTrue(plank.held)
        assertEquals(30, plank.reps)
    }

    @Test
    fun `the band suggested is the last one used for the exercise`() {
        val history = listOf(
            SetLog.of(0, BuiltInExercise.BandFacePull, 0.0, 15, null, 0, band = Band.of(BandLevel.Heavy)),
            SetLog.of(0, BuiltInExercise.BandPullApart, 0.0, 15, null, 1, band = Band.of(BandLevel.Light)),
        )
        val offered = bands(emptyList())
        val medium = Band.of(BandLevel.Medium)
        assertEquals(Band.of(BandLevel.Heavy), suggestedBand(BuiltInExercise.BandFacePull, history, offered, medium))
        assertEquals(medium, suggestedBand(BuiltInExercise.BandSquat, history, offered, medium))
        // One no longer offered, archived since, is not suggested.
        val heavyGone = offered.filterNot { it.level == BandLevel.Heavy }
        assertEquals(medium, suggestedBand(BuiltInExercise.BandFacePull, history, heavyGone, medium))
    }

    private fun assertNotNullDay(day: ProgramDay?): ProgramDay = kotlin.test.assertNotNull(day)

    @Test
    fun `a day picked in a free session is numbered by where the program followed stands`() {
        // Three days in turn: with no program followed, or another, a day is its first time round.
        val swings = program(ProgramId.FirstHundredSwings)
        val ladders = program(ProgramId.PressLadders)
        assertEquals(2, swings.pickedDayNumber(1, next = null))
        assertEquals(2, swings.pickedDayNumber(1, next = ladders.day(5)))
        // Day 5 next, the second of the three: it is day 5; the first is its last time round, day 4, and the third
        // day 3, so the program's place stays.
        assertEquals(5, swings.pickedDayNumber(1, next = swings.day(5)))
        assertEquals(4, swings.pickedDayNumber(0, next = swings.day(5)))
        assertEquals(3, swings.pickedDayNumber(2, next = swings.day(5)))
        // Just followed, a later day has had no time round: it is its first.
        assertEquals(3, swings.pickedDayNumber(2, next = swings.day(1)))
    }

    @Test
    fun `a session's own day is found among the programs and a free one has none`() {
        val swings = program(ProgramId.FirstHundredSwings)
        val session = LiftSession(
            uid = "s",
            startedAtEpochMillis = 0,
            finishedAtEpochMillis = null,
            title = "",
            sets = emptyList(),
            program = swings.key,
            day = 2,
        )
        val day = builtInPrograms.dayOf(session)
        assertEquals(swings.days[1], day?.blocks)
        assertEquals(2, day?.number)
        assertNull(builtInPrograms.dayOf(session.copy(day = null)))
        assertNull(builtInPrograms.dayOf(session.copy(program = null)))
        assertNull(emptyList<Program>().dayOf(session))
    }
}
