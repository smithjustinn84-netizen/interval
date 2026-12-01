package dev.justinsmith.interval.acceptance

import dev.justinsmith.interval.fakes.FakeStorage
import dev.justinsmith.interval.fakes.tabataPreset
import dev.justinsmith.interval.model.asPlan
import dev.justinsmith.interval.nav.Shortcut
import dev.justinsmith.interval.platform.WallClock
import dev.justinsmith.interval.timer.WeightUnit
import dev.justinsmith.interval.timer.hiitIntervals
import dev.justinsmith.interval.timer.snatchIntervals
import dev.justinsmith.lift.data.FollowingEntity
import dev.justinsmith.lift.data.LiftRepository
import dev.justinsmith.lift.domain.ProgramId
import dev.justinsmith.lift.fakes.FakeLiftStorage
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `journeys/setup.xml`: Set up asks what else you train, on which days, which bells you own and how long a
 * session is, and builds the week from the answers: the sport on its days, a program that one bell and the time
 * are enough for on the days between, the bells and a goal. A new install opens on it, once; after that it is
 * offered while Today has nothing planned, and is always in Settings, where it shows what stands and builds again
 * without starting the program over.
 */
private const val WEEK_MILLIS = 7 * 86_400_000L

class WeekSetupAcceptanceTest {
    /** A 15:15 done weeks before the clock's start: snatched before, so Set up plans the grappler's intervals. */
    private fun snatchedBefore() = FakeStorage().apply {
        repository(WallClock { -WEEK_MILLIS }).history.recordWorkout(snatchIntervals.config, elapsedSeconds = 1_195)
    }

    // The app's clock starts on Thursday 1 January 1970.
    @Test
    fun `four answers build the week and today leads with it`() = acceptanceScenario {
        seeNothingPlanned()
        openSetUpFromToday()
        answerSport("BJJ")
        trainOn("Monday", "Wednesday", "Friday")
        trainWith("Kettlebells")
        ownBells(16)
        sessionOf(15)

        seeYourWeek("BJJ", "Mon, Wed, Fri")
        seeYourWeek("Your first 100 swings", "Tue, Thu, Sat")
        seeGoalToBe(6)
        buildMyWeek()

        weekHolds(
            sportDays = 3,
            programDays = 3,
            program = ProgramId.FirstHundredSwings,
            bells = listOf(16.0),
            goal = 6,
        )
        // Thursday is one of the program's days: its first leads, and says about how long it takes.
        seeUpNext("Your first 100 swings")
        seeUpNextTakes("~15 min")
        seeMinutesPicked(15)
    }

    @Test
    fun `a grappler who has never snatched gets the program beside the mat and no intervals`() = acceptanceScenario {
        openSetUpFromToday()
        answerSport("BJJ")
        trainOn("Tuesday", "Thursday")
        trainWith("Kettlebells")
        ownBells(16)
        sessionOf(20)

        seeYourWeek("One bell beside BJJ", "Mon, Fri")
        seeNo("15:15 MVO2")
        seeGoalToBe(4)
        buildMyWeek()

        weekHolds(sportDays = 2, programDays = 2, program = ProgramId.BjjOneBell, bells = listOf(16.0), goal = 4)
    }

    @Test
    fun `a grappler with a pair gets twenty minutes beside the mat and the intervals between`() = acceptanceScenario(
        storage = snatchedBefore(),
    ) {
        openSetUpFromToday()
        answerSport("BJJ")
        trainOn("Tuesday", "Thursday")
        trainWith("Kettlebells")
        ownBells(24, twoOf = listOf(24))
        sessionOf(20)

        seeYourWeek("20 minutes beside BJJ", "Mon, Fri")
        seeYourWeek("15:15 MVO2", "Wed")
        seeGoalToBe(5)
        buildMyWeek()

        weekHolds(
            sportDays = 2,
            programDays = 2,
            program = ProgramId.BjjKettlebell,
            bells = listOf(24.0),
            goal = 5,
            pairs = setOf(24.0),
            intervalDays = 1,
        )
    }

    @Test
    fun `a grappler with one bell gets the program for one beside the mat and the intervals between`() =
        acceptanceScenario(storage = snatchedBefore()) {
            openSetUpFromToday()
            answerSport("BJJ")
            trainOn("Tuesday", "Thursday")
            trainWith("Kettlebells")
            ownBells(16)
            sessionOf(20)

            seeYourWeek("One bell beside BJJ", "Mon, Fri")
            seeYourWeek("15:15 MVO2", "Wed")
            seeGoalToBe(5)
            buildMyWeek()

            weekHolds(
                sportDays = 2,
                programDays = 2,
                program = ProgramId.BjjOneBell,
                bells = listOf(16.0),
                goal = 5,
                intervalDays = 1,
            )
        }

    @Test
    fun `just the bell asks for no days and plans strength alone`() = acceptanceScenario {
        openSetUpFromToday()
        answerSport("BJJ")
        see("On which days?")
        answerSport("Nothing else")
        seeNo("On which days?")
        trainWith("Kettlebells")
        ownBells(16)
        sessionOf(30)

        seeYourWeek("Full body for beginners", "Mon, Thu")
        seeGoalToBe(2)
        buildMyWeek()

        weekHolds(sportDays = 0, programDays = 2, program = ProgramId.BeginnerFullBody, bells = listOf(16.0), goal = 2)
    }

    @Test
    fun `with no bell the sport's days are planned alone`() = acceptanceScenario {
        openSetUpFromToday()
        answerSport("Climbing")
        trainOn("Tuesday", "Saturday")

        seeYourWeek("Climbing", "Tue, Sat")
        see("Pick your equipment for strength or conditioning")
        buildMyWeek()

        weekHolds(sportDays = 2, programDays = 0, program = null, bells = emptyList(), goal = 2)
        seeUpNext("Climbing")
    }

    @Test
    fun `skipping leaves everything as it was`() = acceptanceScenario {
        openSetUpFromToday()
        answerSport("BJJ")
        trainOn("Monday")
        tap("Skip for now")

        seeTodayTab()
        seeNothingPlanned()
        weekHolds(sportDays = 0, programDays = 0, program = null, bells = emptyList(), goal = null)
    }

    @Test
    fun `reopened from settings it shows the answers and builds again without starting the program over`() =
        acceptanceScenario {
            // Sunday is taken by a workout of the user's own, which building never touches.
            app.repository.plans.planWeekly(tabataPreset.asPlan(), setOf(7))
            openSettings()
            openSetUpFromSettings()
            answerSport("BJJ")
            trainOn("Monday", "Wednesday")
            trainWith("Kettlebells")
            ownBells(16)
            sessionOf(15)
            seeYourWeek("Your first 100 swings", "Tue, Thu, Sat")
            buildMyWeek()
            weekHolds(3 - 1, programDays = 3, program = ProgramId.FirstHundredSwings, bells = listOf(16.0), goal = 6)
            val started = app.lift.following.row.value?.startedAtEpochMillis

            app.clock.addAndGet(60_000)
            openSettings()
            openSetUpFromSettings()
            seeAnswered("BJJ", "Monday", kg = 16)
            seeYourWeek("Your first 100 swings", "You follow it already")
            trainOn("Friday")
            ownBells(24)
            seeYourWeek("Your first 100 swings", "Tue, Sat")
            buildMyWeek()

            // A class more leaves room for two of its three days; the program stands where it was.
            weekHolds(3, programDays = 2, program = ProgramId.FirstHundredSwings, bells = listOf(16.0, 24.0), goal = 6)
            assertEquals(started, app.lift.following.row.value?.startedAtEpochMillis)
            assertEquals(1, app.repository.plans.planned.value.count { it.workout == tabataPreset.asPlan() })
        }

    @Test
    fun `a new install comes to set up and skipping leaves today offering it`() {
        val storage = FakeStorage()
        acceptanceScenario(storage = storage, firstRun = true) {
            skipWelcome()
            setUpOffered(true)
            tap("Skip for now")

            seeTodayTab()
            seeNothingPlanned()
            openSetUpFromToday()
            pressSystemBack()
            seeTodayTab()
        }
        // Opened again with nothing in it still, it goes to Today: Set up has had its turn.
        acceptanceScenario(storage = storage, firstRun = true) {
            seeTodayTab()
            seeNoSetUp()
            seeNothingPlanned()
        }
    }

    @Test
    fun `a week built on the first open shows on today`() = acceptanceScenario(firstRun = true) {
        skipWelcome()
        answerSport("Climbing")
        trainOn("Thursday")
        trainWith("Kettlebells")
        ownBells(12)
        sessionOf(20)
        seeYourWeek("Kettlebell foundations", "Mon, Wed, Fri")
        buildMyWeek()

        weekHolds(1, programDays = 3, program = ProgramId.KettlebellFoundations, bells = listOf(12.0), goal = 4)
        // Thursday is the wall's day: the wrists come first, with the day to log the step after them.
        seeFlowLeads("Before climbing", "Wrists and fingers")
        seeStepAfter("Climbing")
    }

    @Test
    fun `someone following a program opens on today`() = acceptanceScenario(
        lift = FakeLiftStorage().apply {
            following.row.value = FollowingEntity(programId = ProgramId.ProgramMinimum.name, startedAtEpochMillis = 0)
        },
        firstRun = true,
    ) {
        seeTodayTab()
        seeNoSetUp()
        setUpOffered(true)
    }

    @Test
    fun `a shortcut taken while the welcome shows goes where it asks`() = acceptanceScenario(firstRun = true) {
        seeWelcome()
        launchFrom(Shortcut.StartWorkout)
        seePhase("Get ready")
        // Set up has had its turn: it is on Today's card and in Settings from here on.
        setUpOffered(true)
    }

    @Test
    fun `setting up in pounds stores canonical bells and shows lb across lift`() = acceptanceScenario {
        openSetUpFromToday()
        answerSport("BJJ")
        trainOn("Tuesday", "Thursday")
        trainWith("Kettlebells")
        pickWeightUnit("lb")
        see("Which bells do you own, in lb?")
        ownBellsLb(35, 53, twoOf = listOf(53))
        sessionOf(20)
        buildMyWeek()

        weekHolds(
            sportDays = 2,
            programDays = 2,
            program = ProgramId.BjjKettlebell,
            bells = listOf(16.0, 24.0),
            // Nothing snatched yet, so no 15:15 beside it.
            goal = 4,
            pairs = setOf(24.0),
        )
        assertEquals(WeightUnit.Lb, app.repository.settings.appSettings.value.body.unit)
        openTab("Train")
        see("2 × 35 lb")
        scrollTo("Your equipment")
        see("35 lb · 53 lb · records")
    }

    @Test
    fun `barbell setup builds five by five and saves the bar`() = acceptanceScenario {
        openSetUpFromToday()
        answerSport("Nothing else")
        trainWith("Barbell")
        sessionOf(30)

        seeYourWeek("Barbell 5×5", "Mon, Wed, Fri")
        seeGoalToBe(3)
        buildMyWeek()

        weekHolds(sportDays = 0, programDays = 3, program = ProgramId.BarbellFiveByFive, bells = emptyList(), goal = 3)
        assertEquals(20.0, app.koin.koin.get<LiftRepository>().gear.bar.value)
    }

    @Test
    fun `dumbbell setup builds the full body and keeps the sizes ticked`() = acceptanceScenario {
        openSetUpFromToday()
        answerSport("Nothing else")
        trainWith("Dumbbells")
        ownDumbbells("10 kg", "15 kg")
        sessionOf(30)

        seeYourWeek("Dumbbell full body", "Mon, Wed, Fri")
        seeGoalToBe(3)
        buildMyWeek()

        weekHolds(sportDays = 0, programDays = 3, program = ProgramId.DumbbellFullBody, bells = emptyList(), goal = 3)
        assertEquals(listOf(10.0, 15.0), app.koin.koin.get<LiftRepository>().gear.dumbbells.value)
    }

    @Test
    fun `bodyweight and conditioning only setups build without bells`() = acceptanceScenario {
        openSetUpFromToday()
        answerSport("Nothing else")
        trainWith("Bodyweight")
        sessionOf(20)

        seeYourWeek("Bodyweight on the floor", "Mon, Wed, Fri")
        buildMyWeek()

        weekHolds(sportDays = 0, programDays = 3, program = ProgramId.BodyweightFloor, bells = emptyList(), goal = 3)
    }

    @Test
    fun `conditioning only schedules weekly intervals with no lift program`() = acceptanceScenario {
        openSetUpFromToday()
        answerSport("Nothing else")
        trainWith("Conditioning only")
        sessionOf(15)

        seeYourWeek("HIIT 30/30", "Mon, Wed, Fri")
        seeGoalToBe(3)
        buildMyWeek()

        weekHolds(
            sportDays = 0,
            programDays = 0,
            program = null,
            bells = emptyList(),
            goal = 3,
            intervalDays = 3,
            intervalWorkout = hiitIntervals.asPlan(),
        )
    }
}
