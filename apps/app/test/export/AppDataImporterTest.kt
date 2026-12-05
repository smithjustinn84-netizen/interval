package dev.justinsmith.interval.export

import dev.justinsmith.interval.data.IntervalRepository
import dev.justinsmith.interval.fakes.FakeAppInfo
import dev.justinsmith.interval.fakes.FakeStorage
import dev.justinsmith.interval.fakes.FixedTimestampFormatter
import dev.justinsmith.interval.fakes.TODAY
import dev.justinsmith.interval.fakes.noonOf
import dev.justinsmith.interval.fakes.sparringRecording
import dev.justinsmith.interval.fixtures.DAMAGED_EXPORT
import dev.justinsmith.interval.fixtures.FOREIGN_JSON
import dev.justinsmith.interval.fixtures.SCHEMA_17_EXPORT
import dev.justinsmith.interval.fixtures.SCHEMA_1_EXPORT
import dev.justinsmith.interval.model.CapRound
import dev.justinsmith.interval.model.ClassRound
import dev.justinsmith.interval.model.Partner
import dev.justinsmith.interval.model.PerceivedEffort
import dev.justinsmith.interval.model.PlanSchedule
import dev.justinsmith.interval.model.PlanWorkout
import dev.justinsmith.interval.model.Position
import dev.justinsmith.interval.model.RoundTags
import dev.justinsmith.interval.model.RoundWent
import dev.justinsmith.interval.model.SnatchCount
import dev.justinsmith.interval.model.Sport
import dev.justinsmith.interval.model.SportClass
import dev.justinsmith.interval.model.ThemeMode
import dev.justinsmith.interval.platform.HeartRate
import dev.justinsmith.interval.platform.ShareableFile
import dev.justinsmith.interval.settings.ImportCounts
import dev.justinsmith.interval.settings.ImportReview
import dev.justinsmith.interval.timer.Activity
import dev.justinsmith.interval.timer.Flow
import dev.justinsmith.interval.timer.FlowUse
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.Move
import dev.justinsmith.interval.timer.Preset
import dev.justinsmith.interval.timer.SparringSetup
import dev.justinsmith.lift.data.LiftRepository
import dev.justinsmith.lift.domain.BandColour
import dev.justinsmith.lift.domain.Block
import dev.justinsmith.lift.domain.BlockKind
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.ExerciseDraft
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.ProgramDraft
import dev.justinsmith.lift.domain.SupersetRest
import dev.justinsmith.lift.domain.withLoad
import dev.justinsmith.lift.fakes.FakeLiftStorage
import dev.justinsmith.lift.fakes.logSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import dev.justinsmith.interval.timer.Block as IntervalBlock

/** A phone's two repositories over fakes, and its export and import. */
private class Phone(val now: Long) {
    val intervals: IntervalRepository = FakeStorage().repository(now = { now })
    val lift: LiftRepository = FakeLiftStorage().repository(now = { now })
    val exporter = AppDataExporter(intervals, lift, FakeAppInfo, { now }, FixedTimestampFormatter)
    val importer = AppDataImporter(intervals, lift, Dispatchers.Unconfined)

    /** What a phone holds, without what only that phone gave it: ids, uids it made, when things changed. */
    fun contents() = listOf(
        intervals.history.history.value.map { it.copy(id = null) }.sortedBy { it.finishedAtEpochMillis },
        intervals.presets.customPresets.value.map { it.copy(id = null) },
        intervals.plans.planned.value.map {
            it.copy(
                id = 0,
                workout =
                (it.workout as? PlanWorkout.Interval)?.copy(presetId = null) ?: it.workout,
            )
        },
        intervals.history.sportDays.value.map { it.copy(id = 0) }.sortedBy { it.epochDay },
        intervals.flows.customFlows.value.map { it.copy(id = null, key = "") },
        lift.sessions.sessions.value.map { session -> session.copy(sets = session.sets.map { it.copy(id = 0) }) },
        lift.exercises.customExercises.value,
        lift.programs.customPrograms.value,
        lift.gear.bands.value,
        lift.gear.bells.value,
        lift.gear.pairs.value,
        lift.gear.bar.value,
        lift.gear.dumbbells.value,
    )
}

class AppDataImporterTest {
    private val now = noonOf(TODAY)

    /**
     * A block with a rest of its own, stepped from where it started ([Block.origin]), and the first of a triset
     * with pull-ups and rows.
     */
    private val steppedPushUps = Block(
        BuiltInExercise.PushUp,
        rounds = 3,
        reps = 10,
        rest = 60,
        origin = Block(BuiltInExercise.PushUp, 3, 8),
        superset = SupersetRest.Shared,
        supersetSize = 3,
        switchRest = 15,
    )

    /** A phone with something of every kind on it. */
    @Suppress("detekt.LongMethod") // One of every kind, each a line or two.
    private suspend fun stocked(): Phone = Phone(now).apply {
        // Called a hand at a time, which comes across with it.
        intervals.presets.savePreset(
            Preset("Hills", IntervalConfig(workSeconds = 45, activity = Activity.Running), alternateHands = true),
        )
        intervals.flows.saveFlow(
            Flow(
                "new",
                "Floor core",
                FlowUse.Before,
                listOf(
                    Move("Plank", 30, "Long line.", exercise = "Plank"),
                    Move("Side plank", 20, "Hips high.", sided = true),
                ),
                note = "on the mat",
            ),
        )
        intervals.settings.updateConfig { IntervalConfig(rounds = 4) }
        val bookended =
            IntervalConfig(
                rounds = 4,
                warmUpSeconds = 60,
                coolDownSeconds = 30,
                sets = 2,
                setRestSeconds = 45,
                workStepSeconds = 10,
                then = listOf(
                    IntervalBlock(workSeconds = 60, restSeconds = 30, rounds = 3, sets = 2, setRestSeconds = 90),
                ),
                blockRestSeconds = 120,
            )
        val workout = intervals.history.recordWorkout(bookended, elapsedSeconds = 200, workSeconds = 120)
        intervals.history.reflectOnWorkout(workout, PerceivedEffort.Hard, "Felt strong")
        intervals.history.keepHeartRate(workout, HeartRate(averageBpm = 141, peakBpm = 172))
        intervals.history.countSnatches(workout, SnatchCount(perSet = 8, bellKg = 16.0))
        intervals.plans.planWeekly(
            PlanWorkout.Interval(
                "Hills",
                IntervalConfig(workSeconds = 45, warmUpSeconds = 300, activity = Activity.Running),
            ),
            setOf(2),
        )
        intervals.plans.planOnce(PlanWorkout.Lift.AnySession, TODAY + 1)
        intervals.settings.updateAppSettings {
            it.copy(theme = ThemeMode.Light, weeklyGoal = 3, sessionMinutes = 15, sparring = SparringSetup(360, 90, 8))
        }
        lift.gear.setOwned(20.0, owned = true)
        lift.gear.setPair(20.0, pair = true)
        lift.gear.setBar(15.0)
        lift.gear.setDumbbell(12.5, owned = true)
        // Shown by a built-in's figure, schema 16's.
        val press = lift.exercises.saveExercise(
            null,
            ExerciseDraft("Landmine press", Equipment.Barbell, figure = BuiltInExercise.BarbellJerk),
        )
        lift.sessions.startSession(null)
        lift.sets.logSet(BuiltInExercise.TwoHandSwing, bellKg = 16.0, reps = 10, side = null)
        lift.sets.logSet(
            lift.exercises.customExercises.value.single {
                it.uid == press
            },
            bellKg = 30.0,
            reps = 8,
            side = null,
        )
        lift.sessions.finishSession("Swings and press")
        lift.sessions.keepHeartRate(
            lift.sessions.sessions.value.single().uid,
            HeartRate(averageBpm = 118, peakBpm = 149),
        )
        // A program whose blocks name each kind of load (a pair of bells, a band of the user's own, and none), and a
        // density block and a block stepped at its bell, schema 11's.
        val loop = lift.gear.addBand("Door loop", BandColour.Purple)
        lift.programs.saveProgram(
            null,
            ProgramDraft(
                name = "Mine",
                days = listOf(
                    listOf(
                        Block(BuiltInExercise.Clean, rounds = 5, reps = 5, double = true)
                            .withLoad(Load.Bell(16.0)),
                        Block(BuiltInExercise.BandPullApart, rounds = 3, reps = 15)
                            .withLoad(Load.Banded(lift.gear.bands.value.single { it.id == loop })),
                        steppedPushUps,
                        Block(BuiltInExercise.PullUp, 3, 5, superset = SupersetRest.Shared, supersetSize = 3)
                            .copy(switchRest = 15),
                        Block(BuiltInExercise.Row, 3, 8, superset = SupersetRest.Shared, supersetSize = 3)
                            .copy(switchRest = 15),
                        Block(BuiltInExercise.ArmorBuildingComplex, 20, 1, BlockKind.Density, double = true),
                    ),
                ),
                daysPerWeek = 3,
                weeks = 4,
            ),
        )
    }

    /** The phone's export, as Settings' Export writes it. */
    private suspend fun Phone.file(): ShareableFile = exporter.export()

    @Test
    fun `an export imported on an empty phone gives the same data`() = runTest {
        val source = stocked()
        val target = Phone(now + 1)

        val review = assertIs<ImportReview.Ready>(target.importer.review(source.file()))
        assertEquals(
            ImportCounts(workouts = 1, presets = 1, plans = 2, sessions = 1, exercises = 1, programs = 1, flows = 1),
            review.new,
        )
        assertEquals(0, review.alreadyHere)
        assertEquals(review.new, target.importer.import(source.file(), withSettings = false))

        assertEquals(source.contents(), target.contents())
        // Settings only when asked for.
        assertEquals(ThemeMode.Dark, target.intervals.settings.appSettings.value.theme)
    }

    @Test
    fun `a phone's own export adds nothing`() = runTest {
        val phone = stocked()
        val before = phone.contents()

        val review = assertIs<ImportReview.Ready>(phone.importer.review(phone.file()))
        assertEquals(ImportCounts(), review.new)
        assertEquals(8, review.alreadyHere)
        phone.importer.import(phone.file(), withSettings = false)
        assertEquals(before, phone.contents())
    }

    @Test
    fun `importing twice adds once`() = runTest {
        val source = stocked()
        val target = Phone(now)
        target.importer.import(source.file(), withSettings = false)
        assertEquals(ImportCounts(), target.importer.import(source.file(), withSettings = false))
        assertEquals(source.contents(), target.contents())
    }

    @Test
    fun `a class recorded on a sensor comes across with its rounds and is not added twice`() = runTest {
        val source = Phone(now).apply {
            intervals.history.logSport(Sport.Bjj, TODAY)
            intervals.history.keepClass(Sport.Bjj, TODAY, sparringRecording(rounds = 3, startedAtEpochMillis = now))
            intervals.history.keepClass(Sport.Bjj, TODAY - 2, sparringRecording(rounds = 2, startedAtEpochMillis = 5))
        }
        val target = Phone(now + 1)
        target.intervals.history.keepClass(
            Sport.Bjj,
            TODAY - 2,
            sparringRecording(rounds = 2, startedAtEpochMillis = 5),
        )

        // The day logged and the recording counted as themselves, not as workouts; the class here already is not.
        val review = assertIs<ImportReview.Ready>(target.importer.review(source.file()))
        assertEquals(ImportCounts(sportDays = 1, classes = 1), review.new)
        target.importer.import(source.file(), withSettings = false)
        target.importer.import(source.file(), withSettings = false)

        val classes = target.intervals.history.classes.value
        assertEquals(listOf(now to 3, 5L to 2), classes.map { it.startedAtEpochMillis to it.rounds.size })
        assertEquals(source.intervals.history.classes.value.map { it.samples }, classes.map { it.samples })
    }

    @Test
    fun `a class's tagged rounds come across as kept and one untagged is found afresh`() = runTest {
        val tags = RoundTags(Partner.Even, RoundWent.Rough, Position.UnderMount)
        val source = Phone(now).apply {
            intervals.history.keepClass(Sport.Bjj, TODAY, sparringRecording(rounds = 3, startedAtEpochMillis = now))
            intervals.history.keepClass(Sport.Bjj, TODAY - 2, sparringRecording(rounds = 2, startedAtEpochMillis = 5))
            intervals.history.tagRound(startedAtEpochMillis = now, roundIndex = 1, tags)
        }
        val file = source.file()
        // Only the tagged class's rounds are in the file: the other's are found again as it is read.
        assertEquals(1, Regex("\"rounds\"\\s*:\\s*\\[\\s*\\{").findAll(file.content).count())

        val target = Phone(now + 1)
        target.importer.import(file, withSettings = false)

        val (tagged, untagged) = target.intervals.history.classes.value
        assertEquals(source.intervals.history.classes.value.first().rounds, tagged.rounds)
        assertEquals(listOf(RoundTags(), tags, RoundTags()), tagged.rounds.map { it.tags })
        assertTrue(tagged.roundsKept)
        assertFalse(untagged.roundsKept)
        assertEquals(2, untagged.rounds.size)
    }

    @Test
    fun `every tag a class's rounds can have comes back from the file as itself`() {
        val tags = Partner.entries.map { RoundTags(partner = it) } +
            RoundWent.entries.map { RoundTags(went = it) } +
            Position.entries.map { RoundTags(stuck = it) }
        val recorded = sparringRecording(rounds = 1, startedAtEpochMillis = now)
        val rounds = tags.mapIndexed { index, tag -> ClassRound(index * 10, index * 10 + 5, 150, 170, tags = tag) }
        val kept = SportClass(0, Sport.Bjj, TODAY, now, recorded.samples, rounds, roundsKept = true)

        assertEquals(kept, kept.export().toDomain())
    }

    @Test
    fun `a class with a heart rate no heart has makes the file unreadable`() = runTest {
        val source = Phone(now).apply {
            intervals.history.keepClass(Sport.Bjj, TODAY, sparringRecording(rounds = 1, startedAtEpochMillis = now))
        }
        val file = source.file()
        // The class's first reading, 110, put past any heart.
        val at = file.content.indexOf("110", file.content.indexOf("\"bpm\""))
        val damaged = ShareableFile(file.name, file.mimeType, file.content.replaceRange(at, at + 3, "999"))

        assertIs<ImportReview.Unreadable>(Phone(now + 1).importer.review(damaged))
    }

    @Test
    fun `sport days planned and logged come across and none is added twice`() = runTest {
        val source = Phone(now).apply {
            intervals.plans.planWeekly(PlanWorkout.SportDay(Sport.Bjj), setOf(2, 4))
            intervals.plans.planOnce(PlanWorkout.SportDay(Sport.Custom("Judo")), TODAY + 1)
            intervals.history.logSport(Sport.Bjj, TODAY - 2)
            intervals.history.logSport(Sport.Custom("Judo"), TODAY)
        }
        val target = Phone(now + 1)
        // One of the two days logged is here already.
        target.intervals.history.logSport(Sport.Bjj, TODAY - 2)

        val review = assertIs<ImportReview.Ready>(target.importer.review(source.file()))
        assertEquals(ImportCounts(sportDays = 1, plans = 3), review.new)
        assertEquals(1, review.alreadyHere)
        target.importer.import(source.file(), withSettings = false)

        assertEquals(
            source.intervals.plans.planned.value.map { it.workout to it.schedule },
            target.intervals.plans.planned.value.map { it.workout to it.schedule },
        )
        assertEquals(
            setOf(TODAY - 2 to Sport.Bjj, TODAY to Sport.Custom("Judo")),
            target.intervals.history.sportDays.value.map { it.epochDay to it.sport }.toSet(),
        )
        assertEquals(ImportCounts(), target.importer.import(source.file(), withSettings = false))
    }

    @Test
    fun `a plan moved off its day comes across still moved and is not added twice`() = runTest {
        val source = Phone(now).apply {
            intervals.plans.planWeekly(PlanWorkout.Lift.ProgramDay, setOf(2))
            intervals.plans.movePlanned(intervals.plans.planned.value.single(), fromDay = TODAY - 1, toDay = TODAY + 1)
        }
        val target = Phone(now + 1)
        target.importer.import(source.file(), withSettings = false)

        assertEquals(
            listOf(PlanSchedule.Weekly(2), PlanSchedule.Once(TODAY + 1, movedFromDay = TODAY - 1)),
            target.intervals.plans.planned.value.map { it.schedule },
        )
        assertEquals(ImportCounts(), target.importer.import(source.file(), withSettings = false))
    }

    @Test
    fun `a sport this build does not know makes the file unreadable`() = runTest {
        val source = Phone(now).apply { intervals.history.logSport(Sport.Climbing, TODAY) }
        val file = source.file().content
        val content = file.replace("\"sport\": \"Climbing\"", "\"sport\": \"Fencing\"")
        assertTrue(content != file)
        assertEquals(
            ImportReview.Unreadable,
            Phone(now).importer.review(ShareableFile("x.json", "application/json", content)),
        )
    }

    @Test
    fun `also settings brings the file's settings with it`() = runTest {
        val target = Phone(now)
        target.importer.import(stocked().file(), withSettings = true)
        assertEquals(ThemeMode.Light, target.intervals.settings.appSettings.value.theme)
        assertEquals(3, target.intervals.settings.appSettings.value.weeklyGoal)
        assertEquals(15, target.intervals.settings.appSettings.value.sessionMinutes)
        assertEquals(SparringSetup(360, 90, 8), target.intervals.settings.appSettings.value.sparring)
        assertEquals(4, target.intervals.settings.config.value.rounds)
    }

    @Test
    fun `a goal of workouts past a week's days comes in as every day`() = runTest {
        val target = Phone(now)
        val file = stocked().file()
        val content = file.content.replace("\"weeklyGoal\": 3", "\"weeklyGoal\": 10")
        assertTrue(content != file.content)
        target.importer.import(ShareableFile("x.json", "application/json", content), withSettings = true)
        assertEquals(7, target.intervals.settings.appSettings.value.weeklyGoal)
    }

    @Test
    fun `settings brought in never bring set up back`() = runTest {
        val target = Phone(now)
        target.intervals.settings.updateAppSettings { it.copy(setupOffered = true) }
        target.importer.import(stocked().file(), withSettings = true)
        assertTrue(target.intervals.settings.appSettings.value.setupOffered)
    }

    @Test
    fun `a schema 1 file from 0 point 2 reads`() = runTest {
        val target = Phone(now)
        val file = ShareableFile("old.json", ExportBundle.MIME_TYPE, SCHEMA_1_EXPORT)

        val review = assertIs<ImportReview.Ready>(target.importer.review(file))
        assertEquals("0.2.0", review.version)
        assertEquals(ImportCounts(workouts = 2, presets = 1, plans = 1, sessions = 1), review.new)
        target.importer.import(file, withSettings = true)

        val history = target.intervals.history.history.value
        assertEquals(listOf(490, 130), history.map { it.elapsedSeconds })
        assertNull(history.first().effort)
        assertEquals(Activity.Running, history.first().config.activity)
        // From before sets and sequences: every shape is one block of one set.
        assertTrue(
            history.all {
                it.config.sets == 1 && it.config.setRestSeconds == 0 && it.config.workStepSeconds == 0 &&
                    it.config.blocks.size == 1 && it.config.blockRestSeconds == 0
            },
        )
        val plan = target.intervals.plans.planned.value.single().workout as PlanWorkout.Interval
        assertEquals("Hills", plan.name)
        // Linked to the preset as it landed here, not to the other phone's id.
        assertEquals(target.intervals.presets.customPresets.value.single().id, plan.presetId)
        assertEquals(listOf(16.0, 24.0), target.lift.gear.bells.value)
        // A file from before dumbbells were kept owns none.
        assertTrue(target.lift.gear.dumbbells.value.isEmpty())
        assertEquals(120, target.lift.sets.restSeconds.value)
        assertEquals(10, target.lift.sessions.sessions.value.single().sets.single().reps)
        assertEquals(82.0, target.intervals.settings.appSettings.value.body.weightKg)
    }

    @Test
    fun `a newer file says so and changes nothing`() = runTest {
        val target = Phone(now)
        val file = ShareableFile("new.json", ExportBundle.MIME_TYPE, SCHEMA_17_EXPORT)
        assertEquals(ImportReview.TooNew("0.9.0"), target.importer.review(file))
        assertFailsWith<IllegalArgumentException> { target.importer.import(file, withSettings = true) }
        assertTrue(target.intervals.history.history.value.isEmpty())
    }

    @Test
    fun `a damaged or foreign file is refused`() = runTest {
        val target = Phone(now)
        for (content in listOf(DAMAGED_EXPORT, FOREIGN_JSON, "", "[]")) {
            assertEquals(
                ImportReview.Unreadable,
                target.importer.review(ShareableFile("x.json", "application/json", content)),
            )
        }
    }

    @Test
    fun `a value out of the app's ranges makes the file unreadable`() = runTest {
        val target = Phone(now)
        val content = SCHEMA_1_EXPORT.replace("\"rounds\": 6", "\"rounds\": 600")
        assertEquals(
            ImportReview.Unreadable,
            target.importer.review(ShareableFile("x.json", "application/json", content)),
        )
    }

    @Test
    fun `a heart rate no heart beats at makes the file unreadable`() = runTest {
        val source = stocked()
        val file = source.file().content
        val content = file.replace("\"peakBpm\": 172", "\"peakBpm\": 900")
        assertTrue(content != file)
        assertEquals(
            ImportReview.Unreadable,
            Phone(now).importer.review(ShareableFile("x.json", "application/json", content)),
        )
    }

    /** A phone with a preset of two time caps and a workout of it, with its rounds. */
    private suspend fun capped(): Phone = Phone(now).apply {
        val caps = IntervalConfig(workSeconds = 600, restSeconds = 0, rounds = 1, capped = true)
            .withBlocks(listOf(IntervalBlock.capOf(600, 120), IntervalBlock.capOf(300)))
        intervals.presets.savePreset(Preset("Two caps", caps))
        intervals.history.recordWorkout(
            caps,
            elapsedSeconds = 1030,
            workSeconds = 900,
            capRounds = listOf(CapRound(0, 80_000), CapRound(0, 170_000), CapRound(1, 60_000)),
        )
    }

    @Test
    fun `a time cap and its rounds come across`() = runTest {
        val source = capped()
        val target = Phone(now + 1)
        target.importer.import(source.file(), withSettings = false)
        assertEquals(source.contents(), target.contents())
        assertEquals(3, target.intervals.history.history.value.single().capRounds?.size)
    }

    @Test
    fun `a cap's rounds out of order make the file unreadable`() = runTest {
        val file = capped().file().content
        val content = file.replace("\"atMillis\": 80000", "\"atMillis\": 990000")
        assertTrue(content != file)
        assertEquals(
            ImportReview.Unreadable,
            Phone(now).importer.review(ShareableFile("x.json", "application/json", content)),
        )
    }

    @Test
    fun `a snatch count without its bell makes the file unreadable`() = runTest {
        val source = stocked()
        val file = source.file().content
        val content = file.replace(Regex(",\\s*\"snatchBellKg\": 16.0"), "")
        assertTrue(content != file)
        assertEquals(
            ImportReview.Unreadable,
            Phone(now).importer.review(ShareableFile("x.json", "application/json", content)),
        )
    }
}
