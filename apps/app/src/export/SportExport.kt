package dev.justinsmith.interval.export

import dev.justinsmith.interval.model.ClassRound
import dev.justinsmith.interval.model.ClassSample
import dev.justinsmith.interval.model.LoggedSport
import dev.justinsmith.interval.model.Partner
import dev.justinsmith.interval.model.Position
import dev.justinsmith.interval.model.RoundTags
import dev.justinsmith.interval.model.RoundWent
import dev.justinsmith.interval.model.Sport
import dev.justinsmith.interval.model.SportClass
import dev.justinsmith.interval.platform.HeartRate
import dev.justinsmith.interval.timer.detectRounds

// A sport in the file: by name rather than by what the database calls it, as the kinds of Lift session are.

private const val BJJ = "Bjj"
private const val CLIMBING = "Climbing"
private const val RUNNING = "Running"
private const val CUSTOM = "Custom"

internal val Sport.exportKey: String
    get() = when (this) {
        Sport.Bjj -> BJJ
        Sport.Climbing -> CLIMBING
        Sport.Running -> RUNNING
        is Sport.Custom -> CUSTOM
    }

/** The user's own name for a sport they named; null for the rest. */
internal val Sport.exportName: String? get() = (this as? Sport.Custom)?.name

/** The sport a file's [key] and [name] hold; one this build doesn't know makes the file unreadable. */
internal fun sportNamed(key: String, name: String?): Sport = when (key) {
    BJJ -> Sport.Bjj
    CLIMBING -> Sport.Climbing
    RUNNING -> Sport.Running
    CUSTOM -> requireNotNull(Sport.custom(name.orEmpty())) { "sport name" }
    else -> throw IllegalArgumentException("sport")
}

internal fun LoggedSport.export() = SportDayExport(epochDay, sport.exportKey, sport.exportName, loggedAtEpochMillis)

internal fun SportDayExport.toDomain() = LoggedSport(0, sportNamed(sport, name), epochDay, loggedAtEpochMillis)

/** What makes two logged sport days the same one: the day and the sport. */
internal val LoggedSport.key get() = epochDay to sport

/** This class as a file holds it: its rounds only where they are kept, so one untagged is found afresh. */
internal fun SportClass.export() = ClassExport(
    epochDay,
    sport.exportKey,
    sport.exportName,
    startedAtEpochMillis,
    bpm = samples.map { it.bpm },
    movement = samples.map { it.movement },
    rounds = if (roundsKept) rounds.map { it.export() } else emptyList(),
)

/**
 * The class a file holds, its rounds as kept or, where it keeps none, found afresh; a heart rate no heart has, or a
 * round outside the recording, makes the file unreadable. A tag this build doesn't know is left off.
 */
internal fun ClassExport.toDomain(): SportClass {
    require(bpm.isNotEmpty() && bpm.size <= SportClass.MAX_SAMPLES) { "class length" }
    val samples = bpm.mapIndexed { index, rate ->
        require(rate == 0 || rate in HeartRate.BPM_RANGE) { "class heart rate" }
        val moved = movement.getOrNull(index) ?: 0f
        require(moved.isFinite() && moved >= 0f) { "class movement" }
        ClassSample(rate, moved)
    }
    val kept = rounds.map { it.toDomain(samples.size * SportClass.SAMPLE_SECONDS) }
    return SportClass(
        0,
        sportNamed(sport, name),
        epochDay,
        startedAtEpochMillis,
        samples,
        rounds = kept.ifEmpty { detectRounds(samples) },
        roundsKept = kept.isNotEmpty(),
    )
}

private fun ClassRound.export() = RoundExport(
    startSecond,
    endSecond,
    averageBpm,
    peakBpm,
    drop30,
    drop60,
    partner = tags.partner?.exportKey,
    went = tags.went?.exportKey,
    stuck = tags.stuck?.exportKey,
)

private fun RoundExport.toDomain(classSeconds: Int): ClassRound {
    require(startSecond >= 0 && endSecond > startSecond && endSecond <= classSeconds) { "round" }
    require(averageBpm in HeartRate.BPM_RANGE && peakBpm in HeartRate.BPM_RANGE) { "round heart rate" }
    val tags = RoundTags(
        partner = Partner.entries.firstOrNull { it.exportKey == partner },
        went = RoundWent.entries.firstOrNull { it.exportKey == went },
        stuck = Position.entries.firstOrNull { it.exportKey == stuck },
    )
    return ClassRound(startSecond, endSecond, averageBpm, peakBpm, drop30, drop60, tags)
}

// A tag by name, as a sport is, so the domain's names can change while a file still reads.

private val Partner.exportKey: String
    get() = when (this) {
        Partner.Newer -> "Newer"
        Partner.Even -> "Even"
        Partner.Better -> "Better"
    }

private val RoundWent.exportKey: String
    get() = when (this) {
        RoundWent.Rough -> "Rough"
        RoundWent.Even -> "Even"
        RoundWent.Well -> "Well"
    }

private val Position.exportKey: String
    get() = when (this) {
        Position.Standing -> "Standing"
        Position.ClosedGuard -> "ClosedGuard"
        Position.HalfGuard -> "HalfGuard"
        Position.UnderSideControl -> "UnderSideControl"
        Position.UnderMount -> "UnderMount"
        Position.BackTaken -> "BackTaken"
        Position.Passing -> "Passing"
    }
