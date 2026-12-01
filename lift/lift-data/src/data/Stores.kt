package dev.justinsmith.lift.data

import dev.justinsmith.interval.platform.HeartRate
import dev.justinsmith.lift.domain.Band
import dev.justinsmith.lift.domain.BandColour
import dev.justinsmith.lift.domain.CustomExercise
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.ExerciseDraft
import dev.justinsmith.lift.domain.Followed
import dev.justinsmith.lift.domain.LiftSession
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.PerceivedEffort
import dev.justinsmith.lift.domain.PlanChanges
import dev.justinsmith.lift.domain.Program
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.domain.ProgramDraft
import dev.justinsmith.lift.domain.ProgramKey
import dev.justinsmith.lift.domain.SaveScope
import dev.justinsmith.lift.domain.SavedTimer
import dev.justinsmith.lift.domain.SessionAsPlanned
import dev.justinsmith.lift.domain.SessionPlan
import dev.justinsmith.lift.domain.SetLog
import dev.justinsmith.lift.domain.Side
import dev.justinsmith.lift.domain.StrengthTest
import kotlinx.coroutines.flow.StateFlow

// The roles Lift's storage plays, one per kind of thing it keeps, so a screen takes only what it reads and
// writes: the gear can't discard a session, and a test can hand a ViewModel a store of its own. Each is one of
// LiftRepository's repositories (SessionRepository is SessionStore, SetRepository SetStore, …), whose docs say how
// each behaves. What only the app does (ready, import, close) stays on LiftRepository alone, and what the interval
// side reads is LiftActivity.

/** The sessions: those finished, the one in progress, and starting, finishing or dropping one. */
interface SessionStore {
    /** Finished sessions, newest first. */
    val sessions: StateFlow<List<LiftSession>>

    /** The session in progress, if one is. */
    val active: StateFlow<LiftSession?>

    fun startSession(program: ProgramKey? = null)

    /**
     * Starts a session of [test] at [load] (null for what its lift was done with last), unless one is in
     * progress already: a day of the test's own program, planned as [StrengthTest.blockAt] has it.
     */
    fun startTest(test: StrengthTest, load: Load?)

    fun finishSession(title: String)

    /**
     * Logs [session], done away from the app, as a finished session of day [day] of [program] under [title], beside
     * any session in progress; returns its uid. Undone with [deleteSession].
     */
    fun logPastSession(program: ProgramKey, day: Int, title: String, session: SessionAsPlanned): String

    fun reflectOnSession(uid: String, effort: PerceivedEffort?, note: String)

    /** Keeps the [heartRate] (and optional 5s [samples]) of the finished session [uid] unless it has one. */
    fun keepHeartRate(uid: String, heartRate: HeartRate, samples: List<Int>? = null)

    fun discardSession()

    fun deleteSession(uid: String)

    fun restoreSession(uid: String)
}

/** What goes on in the session in progress: its sets, its plan, the timer running, and how long a rest lasts. */
interface SetStore {
    val restSeconds: StateFlow<Int>

    /** Logs a set in the session in progress: a [warmUp] counts toward nothing a working set does. */
    fun logSet(exercise: Exercise, load: Load, reps: Int, side: Side?, seconds: Int? = null, warmUp: Boolean = false)

    fun updateSet(set: SetLog)

    fun removeSet(id: Long)

    fun restoreSet(set: SetLog)

    /** Puts back [set], just removed, into the session stored under [sessionUid], in its place among the others. */
    fun restoreSetTo(sessionUid: String, set: SetLog)

    fun changeSessionPlan(change: (LiftSession) -> SessionPlan?)

    /** Makes the session in progress day [day] of [program], its plan as programmed: a free session taking a day. */
    fun setProgramDay(program: ProgramKey, day: Int)

    fun saveTimer(timer: SavedTimer?)

    /** Keeps the heart rate a sensor has read so far on the session in progress, as five-second [samples]. */
    fun saveLiveSamples(samples: List<Int>)

    fun setRestSeconds(seconds: Int)
}

/** The programs the user made, the one followed, and its day to do next. */
interface ProgramStore {
    val customPrograms: StateFlow<List<Program>>
    val following: StateFlow<Program?>
    val followed: StateFlow<Followed?>
    val programDay: StateFlow<ProgramDay?>

    fun follow(program: ProgramKey, daysDone: Int = 0)

    /** Returns the program's uid. */
    fun saveProgram(uid: String?, draft: ProgramDraft): String

    /** Returns the program the changes were kept in. */
    fun saveChanges(changes: PlanChanges, scope: SaveScope, copyName: String): ProgramKey

    /** Returns the copy's uid. */
    fun saveCopy(of: ProgramKey.BuiltIn, draft: ProgramDraft): String

    fun deleteProgram(uid: String)

    fun stopFollowing()
}

/** The exercises the user added, archived ones too. */
interface ExerciseStore {
    val customExercises: StateFlow<List<CustomExercise>>

    /** Returns the exercise's uid. */
    fun saveExercise(uid: String?, draft: ExerciseDraft): String

    fun setArchived(uid: String, archived: Boolean)
}

/** The bells the user owns, their bar, their dumbbells and their bands. */
interface GearStore {
    val bells: StateFlow<List<Double>>

    /** The dumbbell sizes the user owns, by one dumbbell's weight, lightest first: each a pair. */
    val dumbbells: StateFlow<List<Double>>

    /** The bells, of [bells], the user owns two of. */
    val pairs: StateFlow<Set<Double>>
    val bar: StateFlow<Double?>
    val bands: StateFlow<List<Band>>

    fun setOwned(kg: Double, owned: Boolean)

    /** Whether the user owns two of the bell of [kg]; nothing for one they don't own. */
    fun setPair(kg: Double, pair: Boolean)

    fun setBar(kg: Double?)

    /** Whether the user owns the dumbbells of [kg] each. */
    fun setDumbbell(kg: Double, owned: Boolean)

    fun saveBand(band: Band)

    fun saveBands(bands: List<Band>)

    /** Returns the new band's id. */
    fun addBand(name: String, colour: BandColour): String

    fun removeBand(band: Band)
}
