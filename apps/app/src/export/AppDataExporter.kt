package dev.justinsmith.interval.export

import dev.justinsmith.interval.data.DataExporter
import dev.justinsmith.interval.data.IntervalRepository
import dev.justinsmith.interval.model.AppSettings
import dev.justinsmith.interval.model.CueSettings
import dev.justinsmith.interval.model.HistoryEntry
import dev.justinsmith.interval.model.PlanSchedule
import dev.justinsmith.interval.model.PlanWorkout
import dev.justinsmith.interval.model.PlannedWorkout
import dev.justinsmith.interval.platform.AppInfo
import dev.justinsmith.interval.platform.ShareableFile
import dev.justinsmith.interval.platform.TimestampFormatter
import dev.justinsmith.interval.platform.WallClock
import dev.justinsmith.interval.timer.Flow
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.Preset
import dev.justinsmith.lift.data.LiftRepository
import dev.justinsmith.lift.domain.Band
import dev.justinsmith.lift.domain.Block
import dev.justinsmith.lift.domain.CustomExercise
import dev.justinsmith.lift.domain.Followed
import dev.justinsmith.lift.domain.LiftSession
import dev.justinsmith.lift.domain.MIN_SUPERSET
import dev.justinsmith.lift.domain.Program
import dev.justinsmith.lift.domain.SetLog
import dev.justinsmith.lift.domain.band
import dev.justinsmith.lift.domain.weighedKg
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** The export file, from what both repositories hold right now, mapped and encoded on [computation]. */
class AppDataExporter(
    private val intervals: IntervalRepository,
    private val lift: LiftRepository,
    private val appInfo: AppInfo,
    private val clock: WallClock,
    private val formatter: TimestampFormatter,
    private val computation: CoroutineDispatcher = Dispatchers.Default,
) : DataExporter {
    // Defaults are written too: a reader must find the schema in the file, not assume it.
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    override suspend fun export(): ShareableFile {
        val now = clock.nowMillis()
        // Both the mapping and the encoding grow with the history, so neither runs on the caller's main thread.
        val content = withContext(computation) { json.encodeToString(bundle(now)) }
        return ShareableFile(ExportBundle.fileName(formatter.dayNumber(now)), ExportBundle.MIME_TYPE, content)
    }

    /** What the file will hold, as written at [now]. */
    fun bundle(now: Long): ExportBundle = ExportBundle(
        version = appInfo.version,
        exportedAtEpochMillis = now,
        settings = intervals.settings.appSettings.value.export(intervals.settings.cueSettings.value),
        timer = intervals.settings.config.value.export(),
        presets = intervals.presets.customPresets.value.map { it.export() },
        history = intervals.history.history.value.map { it.export() },
        plan = intervals.plans.planned.value.map { it.export() },
        sportDays = intervals.history.sportDays.value.map { it.export() },
        classes = intervals.history.classes.value.map { it.export() },
        flows = intervals.flows.customFlows.value.map { it.export() },
        lift = LiftExport(
            bellsKg = lift.gear.bells.value,
            pairsKg = lift.gear.pairs.value.sorted(),
            barKg = lift.gear.bar.value,
            dumbbellsKg = lift.gear.dumbbells.value,
            restSeconds = lift.sets.restSeconds.value,
            bands = lift.gear.bands.value.map { it.export() },
            exercises = lift.exercises.customExercises.value.map { it.export() },
            programs = lift.programs.customPrograms.value.map { it.export() },
            following = lift.programs.followed.value?.export(),
            sessions = lift.sessions.sessions.value.mapNotNull { it.export() },
        ),
    )
}

private fun AppSettings.export(cues: CueSettings) = SettingsExport(
    theme = theme.name,
    keepScreenOn = keepScreenOn,
    weightKg = body.weightKg,
    weightUnit = body.unit.name,
    effort = body.effort.name,
    weeklyGoal = weeklyGoal,
    reminderMinuteOfDay = reminderMinuteOfDay,
    cues = CuesExport(cues.sound, cues.voice, cues.halfway, cues.vibrate, cues.heartRateAlerts),
    sessionMinutes = sessionMinutes,
    maxHeartRate = body.maxHeartRate,
    restingHeartRate = body.restingHeartRate,
    sparring = sparring?.let { SparringExport(it.roundSeconds, it.restSeconds, it.rounds) },
)

private fun IntervalConfig.export() = ConfigExport(
    prepSeconds = prepSeconds,
    workSeconds = workSeconds,
    restSeconds = restSeconds,
    rounds = rounds,
    activity = activity.name,
    warmUpSeconds = warmUpSeconds,
    coolDownSeconds = coolDownSeconds,
    sets = sets,
    setRestSeconds = setRestSeconds,
    workStepSeconds = workStepSeconds,
    then = then.map {
        IntervalBlockExport(
            it.workSeconds,
            it.restSeconds,
            it.rounds,
            it.sets,
            it.setRestSeconds,
            it.workStepSeconds,
            it.capped,
        )
    },
    blockRestSeconds = blockRestSeconds,
    capped = capped,
)

private fun Preset.export() = PresetExport(id, name, config.export(), alternateHands)

private fun Flow.export() = FlowExport(
    name,
    use.name,
    note,
    moves.map { MoveExport(it.name, it.seconds, it.cue, it.sided, it.held, it.exercise) },
)

private fun HistoryEntry.export() =
    WorkoutExport(
        id,
        finishedAtEpochMillis,
        config.export(),
        elapsedSeconds,
        endedEarly,
        workActiveSeconds,
        effort?.level,
        note,
        averageBpm,
        peakBpm,
        snatches?.perSet,
        snatches?.bellKg,
        capRounds?.map { CapRoundExport(it.block, it.atMillis) },
        heartRateSamples,
    )

private fun PlannedWorkout.export(): PlannedExport {
    val interval = workout as? PlanWorkout.Interval
    val sport = (workout as? PlanWorkout.SportDay)?.sport
    return PlannedExport(
        id = id,
        name = interval?.name ?: sport?.exportName,
        config = interval?.config?.export(),
        weekday = (schedule as? PlanSchedule.Weekly)?.weekday,
        epochDay = (schedule as? PlanSchedule.Once)?.epochDay,
        presetId = interval?.presetId,
        createdAtEpochMillis = createdAtEpochMillis,
        lift = when (workout) {
            is PlanWorkout.Interval -> null
            PlanWorkout.Lift.ProgramDay -> "ProgramDay"
            PlanWorkout.Lift.AnySession -> "AnySession"
            is PlanWorkout.SportDay -> null
        },
        sport = sport?.exportKey,
        movedFromDay = movedFromDay,
    )
}

private fun Band.export() = BandExport(id, name, colour.name, position, archived)

private fun CustomExercise.export() =
    ExerciseExport(uid, name, equipment.name, measure.name, perSide, focus.name, cues, archived, figure?.key)

private fun Program.export() =
    ProgramExport(key.stored, name, daysPerWeek, weeks, days.map { day -> day.map { it.export() } })

private fun Block.export(): BlockExport =
    BlockExport(
        exercise.key,
        rounds,
        reps,
        kind.name,
        rungs,
        double,
        load?.weighedKg,
        load?.band?.id,
        range?.bottom,
        range?.top,
        rest,
        origin?.export(),
        superset?.name,
        supersetSize.takeIf { superset != null && it != MIN_SUPERSET },
        switchRest.takeIf { superset != null },
    )

private fun Followed.export() = FollowedExport(program.key.stored, startedAtEpochMillis, daysBefore)

/** A finished session; one still in progress is not a record yet. */
private fun LiftSession.export(): SessionExport? {
    val finishedAt = finishedAtEpochMillis ?: return null
    return SessionExport(
        uid,
        startedAtEpochMillis,
        finishedAt,
        title,
        program?.stored,
        day,
        sets.map { it.export() },
        effort?.level,
        note,
        averageBpm,
        peakBpm,
        heartRateSamples,
    )
}

private fun SetLog.export() = SetExport(
    id = id,
    exercise = exercise.key,
    equipment = load.equipment.name,
    bellKg = load.kg,
    reps = reps,
    side = side?.name,
    double = double,
    seconds = seconds,
    band = load.band?.id,
    loggedAtEpochMillis = loggedAtEpochMillis,
    warmUp = warmUp,
)
