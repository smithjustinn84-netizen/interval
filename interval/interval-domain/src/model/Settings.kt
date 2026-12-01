package dev.justinsmith.interval.model

import dev.justinsmith.interval.timer.Activity
import dev.justinsmith.interval.timer.Course
import dev.justinsmith.interval.timer.Effort
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.MINUTES_PER_DAY
import dev.justinsmith.interval.timer.MINUTES_PER_HOUR
import dev.justinsmith.interval.timer.SparringSetup
import dev.justinsmith.interval.timer.WeightUnit
import dev.justinsmith.interval.timer.estimateCalories

/** Which feedback plays during a workout. */
data class CueSettings(
    val sound: Boolean = true,
    val voice: Boolean = true,
    val halfway: Boolean = true,
    val vibrate: Boolean = true,
    val heartRateAlerts: Boolean = true,
)

/** How the app picks light or dark. */
enum class ThemeMode { System, Light, Dark }

/**
 * What the calorie estimates are worked out from. [weightKg] starts at [WeightUnit.Kg]'s default, so the
 * estimates show from the first run; null means the user turned them off.
 */
data class BodySettings(
    val weightKg: Double? = WeightUnit.Kg.default.toDouble(),
    val unit: WeightUnit = WeightUnit.Kg,
    val effort: Effort = Effort.Hard,
    /** User's maximum heart rate for training zones (120..230); null uses the 190 bpm default. */
    val maxHeartRate: Int? = null,
    /**
     * The heart rate at rest (30..100), as taken lying still on waking; with it the zones go by the reserve
     * between it and the max rather than by a share of the max alone. Null is not set.
     */
    val restingHeartRate: Int? = null,
) {
    /**
     * The calories of [workSeconds] of [activity] at [effort] and [otherSeconds] recovering, or null
     * without a weight.
     */
    fun calories(workSeconds: Int, otherSeconds: Int, activity: Activity): Int? =
        weightKg?.let { estimateCalories(workSeconds, otherSeconds, it, effort, activity) }

    /** What [config] will burn if it runs as planned, get ready included; null without a weight. */
    fun plannedCalories(config: IntervalConfig): Int? {
        val work = Course.workSeconds(config)
        return calories(work, config.totalSeconds - work, config.activity)
    }
}

/** App-wide preferences that are not part of a workout's shape. */
data class AppSettings(
    val theme: ThemeMode = ThemeMode.Dark,
    val keepScreenOn: Boolean = true,
    val body: BodySettings = BodySettings(),
    /** Days a week the user aims to train, within [WEEKLY_GOAL_RANGE]; null until they set one. */
    val weeklyGoal: Int? = null,
    /**
     * When a reminder goes out on each day with a workout still to do, in minutes after local midnight,
     * within [REMINDER_RANGE]; null while reminders are off, as they start.
     */
    val reminderMinuteOfDay: Int? = null,
    /**
     * How long a session is, in minutes, one of [SESSION_MINUTES]: what Today picks a workout by, and the day
     * of a program Set up chooses fits. Null until Set up is answered.
     */
    val sessionMinutes: Int? = null,
    /** The sparring timer as last set on a BJJ day's sheet; null until it is, when it is [SparringSetup]'s own. */
    val sparring: SparringSetup? = null,
    /**
     * Whether Set up has had its turn: the app has opened on it, or had no need to. It opens by itself only on
     * an install with nothing in it, and only once.
     */
    val setupOffered: Boolean = false,
    /**
     * Whether Today shows its First week card: on from a new install's first open, off once it is hidden, and
     * never on for someone who had the app before it.
     */
    val firstWeek: Boolean = false,
    /**
     * The day the followed program's day, with no session on Lift planned, was put off from Today ("Not today"), as
     * an epoch day: it falls on none earlier than the day after. Null while none is. Not exported.
     */
    val programPutOffDay: Long? = null,
    /** When the whole log was last exported to keep (the file an import reads back); null for never. Not exported. */
    val lastBackupEpochMillis: Long? = null,
    /** When Today last asked to back up and was told Not now; null for never. Not exported. */
    val backupAskedEpochMillis: Long? = null,
) {
    companion object {
        val WEEKLY_GOAL_RANGE = 1..7

        /** The session lengths Set up offers, in minutes. */
        val SESSION_MINUTES = listOf(10, 15, 20, 30)
        val REMINDER_RANGE = 0 until MINUTES_PER_DAY

        /** The reminder's finest step: a quarter of an hour. */
        const val REMINDER_STEP = 15

        /** Where a reminder just turned on stands: 7:00. */
        const val DEFAULT_REMINDER = 7 * MINUTES_PER_HOUR
    }
}
