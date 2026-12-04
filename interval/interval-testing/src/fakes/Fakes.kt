package dev.justinsmith.interval.fakes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import dev.justinsmith.interval.data.FlowDao
import dev.justinsmith.interval.data.FlowEntity
import dev.justinsmith.interval.data.HistoryDao
import dev.justinsmith.interval.data.HistoryEntity
import dev.justinsmith.interval.data.ImportDao
import dev.justinsmith.interval.data.IntervalRepository
import dev.justinsmith.interval.data.PlannedDao
import dev.justinsmith.interval.data.PlannedEntity
import dev.justinsmith.interval.data.PresetDao
import dev.justinsmith.interval.data.PresetEntity
import dev.justinsmith.interval.data.SportClassDao
import dev.justinsmith.interval.data.SportClassEntity
import dev.justinsmith.interval.data.SportLogDao
import dev.justinsmith.interval.data.SportLogEntity
import dev.justinsmith.interval.di.StorageScope
import dev.justinsmith.interval.model.ClassRecording
import dev.justinsmith.interval.model.ClassSample
import dev.justinsmith.interval.model.SportClass
import dev.justinsmith.interval.platform.BackgroundWorkout
import dev.justinsmith.interval.platform.Beep
import dev.justinsmith.interval.platform.ClassSensor
import dev.justinsmith.interval.platform.CuePlayer
import dev.justinsmith.interval.platform.Haptic
import dev.justinsmith.interval.platform.IdGenerator
import dev.justinsmith.interval.platform.NearbySensor
import dev.justinsmith.interval.platform.PlanReminder
import dev.justinsmith.interval.platform.PlanReminders
import dev.justinsmith.interval.platform.SensorFailure
import dev.justinsmith.interval.platform.SensorStatus
import dev.justinsmith.interval.platform.Speech
import dev.justinsmith.interval.platform.WallClock
import dev.justinsmith.interval.storage.catchingFailures
import dev.justinsmith.interval.timer.Preset
import dev.justinsmith.interval.timer.builtInPresets
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.koin.core.module.Module
import org.koin.core.module.dsl.onClose
import org.koin.core.module.dsl.withOptions
import org.koin.dsl.module

/** A [DataStore] held in memory. Updates apply one at a time, as DataStore's do. */
class InMemoryDataStore(initial: Preferences = emptyPreferences()) : DataStore<Preferences> {
    private val state = MutableStateFlow(initial)
    private val mutex = Mutex()

    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        mutex.withLock { transform(state.value).also { state.value = it } }
}

/** A [HistoryDao] over a list, newest first like the real query. */
@Suppress("detekt.TooManyFunctions")
class FakeHistoryDao : HistoryDao {
    private val rows = MutableStateFlow(emptyList<HistoryEntity>())
    private val ids = AutoIds()

    /** While on, every insert fails as a full disk would. */
    var failWrites = false

    override fun observeAll(): Flow<List<HistoryEntity>> =
        rows.map { all ->
            all.filterNot { it.deleted }
                .sortedWith(compareByDescending<HistoryEntity> { it.finishedAtEpochMillis }.thenByDescending { it.id })
        }

    override suspend fun all(): List<HistoryEntity> = rows.value.sortedBy { it.id }

    // As Room's autoGenerate does: an id of 0 takes the next one, any other is kept. Like the unique
    // index, a uid already stored is refused.
    override suspend fun insert(entry: HistoryEntity) {
        check(!failWrites) { "disk full" }
        check(rows.value.none { it.uid == entry.uid }) { "UNIQUE constraint failed: history.uid" }
        val id = ids.assign(entry.id)
        rows.update { it + entry.copy(id = id) }
    }

    override suspend fun delete(id: Long, now: Long) {
        rows.update { all -> all.map { if (it.id == id) it.copy(deleted = true, updatedAtEpochMillis = now) else it } }
    }

    override suspend fun restore(id: Long, now: Long) {
        rows.update { all -> all.map { if (it.id == id) it.copy(deleted = false, updatedAtEpochMillis = now) else it } }
    }

    override suspend fun deleteByUid(uid: String, now: Long) {
        rows.update { all ->
            all.map {
                if (it.uid ==
                    uid
                ) {
                    it.copy(deleted = true, updatedAtEpochMillis = now)
                } else {
                    it
                }
            }
        }
    }

    override suspend fun reflect(uid: String, effort: Int?, note: String?, now: Long) =
        reflectWhere(effort, note, now) { it.uid == uid }

    override suspend fun reflectOf(id: Long, effort: Int?, note: String?, now: Long) =
        reflectWhere(effort, note, now) { it.id == id }

    private fun reflectWhere(effort: Int?, note: String?, now: Long, which: (HistoryEntity) -> Boolean) {
        rows.update { all ->
            all.map { if (which(it)) it.copy(effort = effort, note = note, updatedAtEpochMillis = now) else it }
        }
    }

    override suspend fun keepHeartRate(uid: String, average: Int, peak: Int, now: Long) =
        keepHeartRateWhere(average, peak, now) { it.uid == uid }

    override suspend fun keepHeartRateOf(id: Long, average: Int, peak: Int, now: Long) =
        keepHeartRateWhere(average, peak, now) { it.id == id }

    override suspend fun countSnatches(uid: String, perSet: Int?, bellKg: Double?, now: Long) =
        countSnatchesWhere(perSet, bellKg, now) { it.uid == uid }

    override suspend fun countSnatchesOf(id: Long, perSet: Int?, bellKg: Double?, now: Long) =
        countSnatchesWhere(perSet, bellKg, now) { it.id == id }

    private fun countSnatchesWhere(perSet: Int?, bellKg: Double?, now: Long, which: (HistoryEntity) -> Boolean) {
        rows.update { all ->
            all.map {
                if (which(
                        it,
                    )
                ) {
                    it.copy(snatchesPerSet = perSet, snatchBellKg = bellKg, updatedAtEpochMillis = now)
                } else {
                    it
                }
            }
        }
    }

    private fun keepHeartRateWhere(average: Int, peak: Int, now: Long, which: (HistoryEntity) -> Boolean) {
        rows.update { all ->
            all.map {
                if (which(it) && it.averageBpm == null) {
                    it.copy(averageBpm = average, peakBpm = peak, updatedAtEpochMillis = now)
                } else {
                    it
                }
            }
        }
    }

    override suspend fun clear(now: Long) {
        rows.update { all -> all.map { if (it.deleted) it else it.copy(deleted = true, updatedAtEpochMillis = now) } }
    }
}

/** A [SportLogDao] over a list, the latest day first like the real query. */
class FakeSportLogDao : SportLogDao {
    private val rows = MutableStateFlow(emptyList<SportLogEntity>())
    private val ids = AutoIds()

    override fun observeAll(): Flow<List<SportLogEntity>> = rows.map { all ->
        all.sortedWith(compareByDescending<SportLogEntity> { it.epochDay }.thenByDescending { it.id })
    }

    // As the unique index with IGNORE does: a sport logged on its day already is left as it is.
    override suspend fun insert(rows: List<SportLogEntity>) {
        for (row in rows) {
            this.rows.update { all ->
                val there = all.any { it.epochDay == row.epochDay && it.sport == row.sport && it.name == row.name }
                if (there) all else all + row.copy(id = ids.assign(row.id))
            }
        }
    }

    override suspend fun delete(epochDay: Long, sport: String, name: String) {
        rows.update { all -> all.filterNot { it.epochDay == epochDay && it.sport == sport && it.name == name } }
    }

    override suspend fun clear() {
        rows.value = emptyList()
    }
}

/** A [PlannedDao] over a list, in the order planned like the real query. */
class FakePlannedDao : PlannedDao {
    private val rows = MutableStateFlow(emptyList<PlannedEntity>())
    private val ids = AutoIds()

    override fun observeAll(): Flow<List<PlannedEntity>> = rows

    override suspend fun all(): List<PlannedEntity> = rows.value

    override suspend fun insert(planned: List<PlannedEntity>) {
        val stored = planned.map { row ->
            row.copy(id = ids.assign(row.id))
        }
        rows.update { all -> (all + stored).sortedBy { it.id } }
    }

    override suspend fun update(planned: PlannedEntity) {
        rows.update { all -> all.map { if (it.id == planned.id) planned else it } }
    }

    override suspend fun delete(id: Long) {
        rows.update { all -> all.filterNot { it.id == id } }
    }
}

/** A [PresetDao] over a list, in save order like the real query. */
class FakePresetDao : PresetDao {
    private val rows = MutableStateFlow(emptyList<PresetEntity>())
    private val ids = AutoIds()

    override fun observeAll(): Flow<List<PresetEntity>> = rows

    override suspend fun all(): List<PresetEntity> = rows.value

    override suspend fun insert(preset: PresetEntity): Long {
        val id = ids.assign(preset.id)
        rows.update { all -> (all + preset.copy(id = id)).sortedBy { it.id } }
        return id
    }

    override suspend fun update(preset: PresetEntity) {
        rows.update { all -> all.map { if (it.id == preset.id) preset else it } }
    }

    override suspend fun delete(id: Long) {
        rows.update { all -> all.filterNot { it.id == id } }
    }
}

/** A [FlowDao] over a list, in save order like the real query. */
class FakeFlowDao : FlowDao {
    val rows = MutableStateFlow(emptyList<FlowEntity>())
    private val ids = AutoIds()

    override fun observeAll(): Flow<List<FlowEntity>> = rows

    override suspend fun all(): List<FlowEntity> = rows.value

    override suspend fun insert(flow: FlowEntity): Long {
        val id = ids.assign(flow.id)
        rows.update { all -> (all + flow.copy(id = id)).sortedBy { it.id } }
        return id
    }

    override suspend fun update(flow: FlowEntity) {
        rows.update { all -> all.map { if (it.id == flow.id) flow else it } }
    }

    override suspend fun delete(id: Long) {
        rows.update { all -> all.filterNot { it.id == id } }
    }
}

/** A [SportClassDao] over a list, the latest first like the real query. */
class FakeSportClassDao : SportClassDao {
    private val rows = MutableStateFlow(emptyList<SportClassEntity>())
    private val ids = AutoIds()

    /** While on, every insert fails as a full disk would. */
    var failWrites = false

    override fun observeAll(): Flow<List<SportClassEntity>> =
        rows.map { all -> all.sortedByDescending { it.startedAtEpochMillis } }

    // As the unique index with REPLACE does.
    override suspend fun insert(row: SportClassEntity) {
        check(!failWrites) { "disk full" }
        rows.update { all ->
            all.filterNot { it.startedAtEpochMillis == row.startedAtEpochMillis } + row.copy(id = ids.assign(row.id))
        }
    }

    override suspend fun find(startedAt: Long): SportClassEntity? =
        rows.value.firstOrNull { it.startedAtEpochMillis == startedAt }

    override suspend fun keepRounds(startedAt: Long, rounds: String) {
        check(!failWrites) { "disk full" }
        rows.update { all -> all.map { if (it.startedAtEpochMillis == startedAt) it.copy(rounds = rounds) else it } }
    }

    /** As the unique index with IGNORE does, for an import. */
    suspend fun insertNew(row: SportClassEntity) {
        if (rows.value.none { it.startedAtEpochMillis == row.startedAtEpochMillis }) insert(row)
    }

    override suspend fun delete(startedAt: Long) {
        rows.update { all -> all.filterNot { it.startedAtEpochMillis == startedAt } }
    }

    override suspend fun clear() {
        rows.value = emptyList()
    }
}

/** An [ImportDao] over the other fakes: its transaction is [ImportDao.importAll]'s own, without the rollback. */
class FakeImportDao(
    private val history: FakeHistoryDao,
    private val presets: FakePresetDao,
    private val planned: FakePlannedDao,
    private val sports: FakeSportLogDao,
    private val flows: FakeFlowDao = FakeFlowDao(),
    private val classes: FakeSportClassDao = FakeSportClassDao(),
) : ImportDao {
    override suspend fun insertHistory(rows: List<HistoryEntity>) = rows.forEach { history.insert(it) }

    override suspend fun insertPresets(rows: List<PresetEntity>): List<Long> = rows.map { presets.insert(it) }

    override suspend fun insertPlanned(rows: List<PlannedEntity>) = planned.insert(rows)

    override suspend fun insertSports(rows: List<SportLogEntity>) = sports.insert(rows)

    override suspend fun insertFlows(rows: List<FlowEntity>) = rows.forEach { flows.insert(it) }

    override suspend fun insertClasses(rows: List<SportClassEntity>) = rows.forEach { classes.insertNew(it) }
}

/**
 * Everything the repository stores, in memory. Two repositories over one [FakeStorage] are the app
 * before and after a restart.
 */
class FakeStorage {
    val settings = InMemoryDataStore()
    val history = FakeHistoryDao()
    val presets = FakePresetDao()
    val planned = FakePlannedDao()
    val sports = FakeSportLogDao()
    val flows = FakeFlowDao()
    val classes = FakeSportClassDao()
    val imports = FakeImportDao(history, presets, planned, sports, flows, classes)

    /**
     * A repository over this storage. By default its writes run unconfined and the fakes never suspend, so
     * every write and read has landed by the time a call returns. Pass [deferredStorageScope] instead to have
     * writes and reads wait for the test's scheduler, as they wait for `Dispatchers.IO` in the app: that is
     * how a test catches code that reads a value back before its write has landed. What it makes is stored
     * under [ids].
     */
    fun repository(
        now: WallClock = WallClock { 0L },
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        ids: IdGenerator = IdGenerator.Random,
    ): IntervalRepository =
        IntervalRepository(settings, history, presets, planned, sports, flows, classes, imports, scope, now, ids)
}

/**
 * A storage scope on the test's scheduler, so writes and reads land only when the test advances it. Not
 * `backgroundScope`: `advanceUntilIdle` leaves background work waiting.
 */
fun TestScope.deferredStorageScope(): CoroutineScope =
    CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))

/** Saves the Timer's current settings under [name], as the save buttons do. */
fun IntervalRepository.saveCurrentAsPreset(name: String) {
    presets.savePreset(Preset(name, settings.config.value))
}

/** Stands in for the real `storageModule`, which opens files on disk. */
fun fakeStorageModule(storage: FakeStorage = FakeStorage()): Module = module {
    single<CoroutineScope>(StorageScope) { CoroutineScope(SupervisorJob() + Dispatchers.Unconfined) }.withOptions {
        onClose { it?.cancel() }
    }
    single<DataStore<Preferences>> { storage.settings }
    single<HistoryDao> { storage.history }
    single<PresetDao> { storage.presets }
    single<PlannedDao> { storage.planned }
    single<SportLogDao> { storage.sports }
    single<FlowDao> { storage.flows }
    single<SportClassDao> { storage.classes }
    single<ImportDao> { storage.imports }
}

/** A [CuePlayer] that plays nothing and remembers every cue it was asked for. */
class RecordingCuePlayer : CuePlayer {
    val beeps = mutableListOf<Beep>()
    val spoken = mutableListOf<Speech>()
    val haptics = mutableListOf<Haptic>()

    override fun beep(beep: Beep) {
        beeps += beep
    }

    override fun speak(speech: Speech) {
        spoken += speech
    }

    override fun vibrate(haptic: Haptic) {
        haptics += haptic
    }

    override fun release() = Unit
}

/**
 * A [BackgroundWorkout] that keeps nothing and counts what it was told. What it would show, and the notification's
 * buttons, are the session's own (`ActiveWorkout`), which tests read and press there.
 */
class RecordingBackgroundWorkout : BackgroundWorkout {
    var starts = 0
    var stops = 0

    /** Between a [start] and its [stop]: a workout is being kept. */
    val kept: Boolean get() = starts > stops

    override fun start() {
        starts++
    }

    override fun stop() {
        stops++
    }
}

/**
 * A [ClassSensor] in memory, whose [status] a test sets as it likes: [nearby] is the sensor a pairing finds (null:
 * none in reach), [recorded] what a sync brings over (null: nothing on it), there still after a sync whose class
 * couldn't be kept, [failing] what every call answers while set, [holding] what every call waits on first, for a
 * test to catch it at work. [now] dates a recording's start. It starts as a platform with no sensor has it, so
 * nothing of one shows until a test offers one ([SensorStatus.Unpaired]).
 */
class RecordingClassSensor(
    initial: SensorStatus = SensorStatus.Unavailable,
    var nearby: String? = SENSOR_NAME,
    /** Another sensor in reach beside [nearby], which makes pairing ask which is meant. */
    var alsoNearby: String? = null,
    var recorded: ClassRecording? = null,
    var failing: SensorFailure? = null,
    private val now: () -> Long = { 0L },
    /** Whether what a pairing finds only streams the heart rate, as any strap but Polar's does: it records no class. */
    var streamsOnly: Boolean = false,
) : ClassSensor {
    private val _status = MutableStateFlow(initial)
    override val status: MutableStateFlow<SensorStatus> get() = _status
    override val battery = MutableStateFlow<Int?>(null)
    var holding: CompletableDeferred<Unit>? = null
    var pairings = 0
    var starts = 0

    private val name: String? get() = when (val status = _status.value) {
        is SensorStatus.Paired -> status.name
        is SensorStatus.Recording -> status.name
        else -> null
    }

    override suspend fun pair(choose: suspend (List<NearbySensor>) -> NearbySensor?): SensorFailure? {
        pairings++
        holding?.await()
        val found = listOfNotNull(nearby, alsoNearby).map { NearbySensor(id = it, name = it) }
        return when {
            failing != null -> failing

            found.isEmpty() -> SensorFailure.NotFound

            else -> null.also {
                val picked = if (found.size == 1) found.single() else choose(found)
                if (picked != null) _status.value = SensorStatus.Paired(picked.name, recordsClasses = !streamsOnly)
            }
        }
    }

    override suspend fun forget() {
        _status.value = SensorStatus.Unpaired
    }

    override suspend fun startRecording(): SensorFailure? {
        holding?.await()
        val paired = name
        return when {
            failing != null -> failing

            paired == null -> SensorFailure.NotFound

            streamsOnly -> SensorFailure.Failed

            else -> null.also {
                starts++
                _status.value = SensorStatus.Recording(paired, now())
            }
        }
    }

    override suspend fun sync(keep: suspend (ClassRecording) -> Unit): SensorFailure? {
        holding?.await()
        val paired = name
        val recording = recorded
        return when {
            failing != null -> failing

            paired == null -> SensorFailure.NotFound

            // With nothing on it, a sensor reached stands ready again.
            recording == null -> SensorFailure.NothingRecorded.also { _status.value = SensorStatus.Paired(paired) }

            // As a real sensor has it: cleared only once the class is kept.
            catchingFailures(onFailure = { true }) { keep(recording).let { false } } -> SensorFailure.Failed

            else -> null.also {
                recorded = null
                _status.value = SensorStatus.Paired(paired)
            }
        }
    }
}

/** [PlanReminders] that keep nothing and remember every set they were handed; [pending] is the latest. */
class RecordingPlanReminders : PlanReminders {
    val schedules = mutableListOf<List<PlanReminder>>()

    val pending: List<PlanReminder> get() = schedules.lastOrNull().orEmpty()

    override suspend fun schedule(reminders: List<PlanReminder>) {
        schedules += reminders
    }
}

/** Room's autoGenerate for a fake DAO: an id of 0 takes the next one, and a given id moves the next past it. */
private class AutoIds {
    private var next = 1L

    fun assign(id: Long): Long = if (id == 0L) next++ else id.also { next = maxOf(next, it + 1) }
}

/** The built-ins tests lean on, found by name so that reordering [builtInPresets] can't change what they test. */
val tabataPreset: Preset = builtInPresets.single { it.name == "Tabata" }
val hiitPreset: Preset = builtInPresets.single { it.name == "HIIT 30/30" }
val hangboardPreset: Preset = builtInPresets.single { it.name == "Hangboard" }

/**
 * Stands in for `platformModule`. Tests must never load the real one: on the JVM it writes
 * to the user's app-data directory and plays sound. What both sides take is core-testing's
 * [fakeCorePlatformModule].
 */
fun fakePlatformModule(
    player: CuePlayer = RecordingCuePlayer(),
    background: BackgroundWorkout = RecordingBackgroundWorkout(),
    reminders: PlanReminders = RecordingPlanReminders(),
    sensor: ClassSensor = RecordingClassSensor(),
): Module = module {
    single { player }
    single { background }
    single { reminders }
    single { sensor }
}

/** The name the fake sensor goes by. */
const val SENSOR_NAME = "Polar Sense 1A2B3C4D"

private const val WARM_UP_SECONDS = 600
private const val ROUND_SECONDS = 300
private const val REST_SECONDS = 60
private const val EASY_BPM = 110
private const val HARD_BPM = 170
private const val REST_DROP_BPM = 20
private const val EASY_MOVEMENT = 0.3f
private const val STILL_MOVEMENT = 0.05f

/**
 * A class as a sensor would hand it over, started at [startedAtEpochMillis]: ten minutes of warm-up at 110, then
 * [rounds] five-minute rounds at 170 with a minute's rest after each, the arm still and the heart rate falling 20,
 * and ten easy minutes to end on. The detector finds exactly [rounds] in it.
 */
fun sparringRecording(rounds: Int, startedAtEpochMillis: Long = 0L): ClassRecording {
    fun steady(seconds: Int, bpm: Int, movement: Float) =
        List(seconds / SportClass.SAMPLE_SECONDS) { ClassSample(bpm, movement) }
    val rest = List(REST_SECONDS / SportClass.SAMPLE_SECONDS) { index ->
        val count = REST_SECONDS / SportClass.SAMPLE_SECONDS
        ClassSample(HARD_BPM - REST_DROP_BPM * (index + 1) / count, STILL_MOVEMENT)
    }
    val easy = steady(WARM_UP_SECONDS, EASY_BPM, EASY_MOVEMENT)
    return ClassRecording(
        startedAtEpochMillis,
        easy + List(rounds) { steady(ROUND_SECONDS, HARD_BPM, movement = 1f) + rest }.flatten() + easy,
    )
}
