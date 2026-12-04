package dev.justinsmith.interval.history

import dev.justinsmith.interval.model.ClassRound
import dev.justinsmith.interval.model.PerceivedEffort
import dev.justinsmith.interval.model.PlanWorkout
import dev.justinsmith.interval.model.RoundWent
import dev.justinsmith.interval.model.Sport
import dev.justinsmith.interval.plan.MoveSheet
import dev.justinsmith.interval.plan.PlanChoice
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.interval.timer.Flow as MobilityFlow

/** A kind or milestone filter on the All-time log. */
enum class LogFilter { Strength, Conditioning, Mobility, Sport, Prs }

data class HistoryItem(
    /** The matching preset's name, or null for a workout no preset has; the row then leads with its shape. */
    val presetName: String?,
    val config: IntervalConfig,
    val endedEarly: Boolean,
    /** The time of day it finished: "7:42 PM". */
    val time: String,
    val total: String,
    /** The estimated calories burned, or null when no body weight is set. */
    val calories: Int? = null,
    /** The id it is stored under, to open or delete it; null for one not stored yet. */
    val id: Long? = null,
    /** Whether it did one of the day's plans, of either kind. */
    val planned: Boolean = false,
    /**
     * The kettlebell session it is, by uid, or null for an interval workout. A session is named by
     * [presetName], its own title, of [config] only the activity means anything, and it opens its own page.
     */
    val liftUid: String? = null,
    /** How hard it felt and a note on it, as said on its summary; null for none. */
    val effort: PerceivedEffort? = null,
    val note: String? = null,
    /** The rounds done in its time caps, as they were counted; null for a workout with none counted. */
    val capRounds: Int? = null,
    /** Whether this Lift session set at least one personal record against earlier sessions. */
    val hasPr: Boolean = false,
)

/**
 * A class recorded on a sensor, as its sport's row says it: found again by the moment it started, its rounds and
 * how the tagged ones went.
 */
data class ClassRow(
    val startedAtEpochMillis: Long,
    val sport: Sport,
    val rounds: Int,
    val length: String,
    val went: WentCounts = WentCounts(),
)

/** How many of a class's rounds went each way, of those tagged with how they went. */
data class WentCounts(val well: Int = 0, val even: Int = 0, val rough: Int = 0) {
    val any: Boolean get() = well + even + rough > 0
}

/** How these rounds went, counted. */
internal fun List<ClassRound>.wentCounts() = WentCounts(
    well = count { it.tags.went == RoundWent.Well },
    even = count { it.tags.went == RoundWent.Even },
    rough = count { it.tags.went == RoundWent.Rough },
)

/**
 * One day's workouts, the sports logged on it and the [classes] recorded on it, each shown on its sport's row.
 * [dayNumber] is its epoch day.
 */
data class HistorySection(
    val day: HistoryDay,
    val dayNumber: Long,
    val items: List<HistoryItem>,
    val sports: List<Sport> = emptyList(),
    val classes: List<ClassRow> = emptyList(),
)

/**
 * One day of the week strip or the calendar. [dayOfMonth] is its number on the calendar; of its [seconds],
 * [liftSeconds] were spent on Lift's sessions, [mobilitySeconds] on mobility and the rest on interval workouts.
 * [sport] is the day's sport: logged with [sportLogged], gone by unlogged with [sportPassed], else still planned.
 */
data class DayCell(
    val epochDay: Long,
    val weekday: Int,
    val dayOfMonth: Int,
    val state: DayState,
    val seconds: Int,
    val today: Boolean,
    /** In the month the calendar shows, rather than padding its first or last week. */
    val inMonth: Boolean = true,
    /** The day's date, for screen readers: "Wednesday, Oct 14". */
    val date: String = "",
    val liftSeconds: Int = 0,
    val mobilitySeconds: Int = 0,
    val sport: Sport? = null,
    val sportLogged: Boolean = false,
    val sportPassed: Boolean = false,
)

/** Something still to do on [day]: an interval plan, a session on Lift, or a day of a sport to log. */
sealed interface UpNextItem {
    val epochDay: Long
    val day: HistoryDay

    /** A plan: [name] in [config]'s shape. */
    data class Planned(
        val planId: Long,
        override val epochDay: Long,
        override val day: HistoryDay,
        val name: String,
        val config: IntervalConfig,
    ) : UpNextItem

    /**
     * A session on Lift: a day of the program followed ([programDay]), or a free one when it is null. Planned,
     * by [planId], or with no plan of a session on Lift, the program's next day: today, or tomorrow once a day
     * of it is done today. [resume] when a session is in progress already, which Lift picks up before starting
     * another. About how long the program's day takes is [minutes]: null for a free session or one to resume.
     */
    data class Lift(
        override val epochDay: Long,
        override val day: HistoryDay,
        val programDay: ProgramDay?,
        val resume: Boolean = false,
        val planId: Long? = null,
        val minutes: Int? = null,
    ) : UpNextItem

    /** A day of [sport] planned: nothing to start, and logging it on its day does it. */
    data class SportDay(
        val planId: Long,
        override val epochDay: Long,
        override val day: HistoryDay,
        val sport: Sport,
    ) : UpNextItem

    /**
     * A flow suggested for before [sport], on a day with it still to log and no mobility done: not planned, so it
     * has no plan to do, and it goes once either is. [totalSeconds] is its length after the get-ready countdown.
     */
    data class Flow(
        override val epochDay: Long,
        override val day: HistoryDay,
        val flow: MobilityFlow,
        val sport: Sport,
        val totalSeconds: Int = flow.config.totalSeconds,
    ) : UpNextItem
}

/**
 * This week against the weekly goal: the days trained on ([count], each day once however many workouts it held),
 * and of its workouts [lifts] Lift's, [sports] sport days logged, [mobility] mobility and [intervals] the interval
 * workouts that are not, each counted by itself rather than from [count], which counts days; [goal] is null until set.
 */
data class WeekGoal(
    val count: Int = 0,
    val lifts: Int = 0,
    val goal: Int? = null,
    val streak: Streak? = null,
    val sports: Int = 0,
    val mobility: Int = 0,
    val intervals: Int = 0,
)

/** The summary's figures for its range: the days trained, and [totalSeconds] of time in all, which the screen words. */
data class RangeSummary(
    val days: Int,
    val totalSeconds: Int,
    val calories: Int?,
    val plannedDone: Int,
    val plannedDue: Int,
    /** For All time, the first workout's date. */
    val since: String? = null,
)

/** The month the calendar shows: its title, "October 2026", its whole weeks, and whether it is this month. */
data class MonthView(val title: String, val cells: List<DayCell>, val current: Boolean)

/** A shape and how often it has been done, named by its preset when one matches. */
data class ShapeRow(val name: String?, val config: IntervalConfig, val count: Int, val totalSeconds: Int)

/** A plan on the open day: what it asks for, whether it repeats every week, and how it stands. */
data class SheetPlan(
    val planId: Long,
    val workout: PlanWorkout,
    val weekly: Boolean,
    val state: PlanState,
    /** The day it went to, for a [PlanState.Moved] row. */
    val movedTo: Long? = null,
    /** The day it was moved from, for a plan moved onto this day. */
    val movedFrom: Long? = null,
) {
    /** Whether it can be moved on: an interval workout or a session still to do, or missed. A sport keeps its day. */
    val movable: Boolean
        get() = workout !is PlanWorkout.SportDay && (state == PlanState.Open || state == PlanState.Missed)
}

/**
 * The followed program's next [day], which can be logged done as planned on any day from [from] to [today]: since the
 * program was taken up, its days counted from then, and not before a session of it already done, so its days stay in
 * the order they were done.
 */
data class LiftLog(val day: ProgramDay, val from: Long, val today: Long) {
    /** [day], if it can be logged on [epochDay]. */
    fun on(epochDay: Long): ProgramDay? = day.takeIf { epochDay in from..today }
}

/** The day sheet: the day a tap opened, with its plans, its workouts and the [sports] logged on it. */
data class DaySheet(
    val epochDay: Long,
    val day: HistoryDay,
    val weekday: Int,
    val plans: List<SheetPlan>,
    val workouts: List<HistoryItem>,
    val past: Boolean,
    val sports: List<Sport> = emptyList(),
    /** The classes recorded on the day. */
    val classes: List<ClassRow> = emptyList(),
    /**
     * The followed program's next day, while it can be logged on this day done as planned: today or a day gone by,
     * since the program was taken up, and none of its sessions finished on a later day.
     */
    val liftDay: ProgramDay? = null,
)

data class HistoryUiState(
    val sections: List<HistorySection>,
    val range: TrainingRange = TrainingRange.Week,
    val summary: RangeSummary = RangeSummary(0, 0, null, 0, 0),
    /**
     * This week's days trained against the weekly goal, and of its workouts [weekLifts] Lift's, [weekSports] sport
     * days logged, [weekMobility] mobility and [weekIntervals] the other interval workouts; [goal] is null until set.
     */
    val weekCount: Int = 0,
    val weekLifts: Int = 0,
    val weekSports: Int = 0,
    val weekMobility: Int = 0,
    val weekIntervals: Int = 0,
    val goal: Int? = null,
    val streak: Streak? = null,
    /** This week by kind, done against planned, for its bars. */
    val byKind: List<KindTally> = emptyList(),
    /** Monday's epoch day this week: the log's days from it on are this week's. */
    val weekStart: Long = 0,
    /** Today's epoch day, which the title bar's + plans from. */
    val today: Long = 0,
    /** Monday to Sunday of this week. */
    val week: List<DayCell> = emptyList(),
    val month: MonthView = MonthView("", emptyList(), current = true),
    /** Workouts a week over the last twelve, for All time. */
    val weeks: List<WeekCount> = emptyList(),
    /** Day-by-day pillar breakdown over the last twelve weeks, for All time. */
    val heatmap: List<HeatmapDay> = emptyList(),
    val mostDone: List<ShapeRow> = emptyList(),
    val upNext: List<UpNextItem> = emptyList(),
    val hasPlans: Boolean = false,
    val daySheet: DaySheet? = null,
    /** The sheet moving a plan to another day, while it is open. */
    val moveSheet: MoveSheet? = null,
    /** What the day sheet's Add workout can plan: the Timer's workout, then every preset, or a session on Lift. */
    val choices: List<PlanChoice> = emptyList(),
    /** The flows the day sheet's Log a workout offers under Mobility, beside [choices] and the sports. */
    val flows: List<MobilityFlow> = emptyList(),
    /** The day of the program followed to do next, which a plan of the program's next day starts. */
    val programDay: ProgramDay? = null,
    /** The days [programDay] can be logged on done as planned; null with none followed. */
    val liftLog: LiftLog? = null,
    /** Not built yet: the screen waits rather than taking it for the first run. */
    val loading: Boolean = false,
    /** Active kind/milestone filter on All time; null shows everything. */
    val filter: LogFilter? = null,
    /** Active text search query on All time; blank shows everything. */
    val query: String = "",
    /** True when the unfiltered log has at least one entry, even if the active filter hides them all. */
    val hasHistory: Boolean = sections.isNotEmpty(),
) {
    /** Nothing done and nothing planned: the first run. */
    val isEmpty: Boolean get() = !loading && !hasHistory && !hasPlans

    /** Whether All time's log is currently narrowed by a filter chip or search query. */
    val isFiltered: Boolean get() = range == TrainingRange.AllTime && (filter != null || query.isNotBlank())

    /** True when the user has logged history, but the active All-time filter/query matched nothing. */
    val filteredEmpty: Boolean get() = !loading && hasHistory && sections.isEmpty() && isFiltered

    /** This week's count, goal and streak together, as the goal row takes them. */
    val weekGoal: WeekGoal get() = WeekGoal(weekCount, weekLifts, goal, streak, weekSports, weekMobility, weekIntervals)

    companion object {
        /** What the screen shows until the first state is built. */
        val Loading = HistoryUiState(sections = emptyList(), loading = true, hasHistory = false)
    }
}
