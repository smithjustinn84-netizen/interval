package dev.justinsmith.interval.model

import kotlin.math.roundToInt

/**
 * A stretch of a class as a sensor on the arm read it: the heart rate, and how much the arm moved (the spread of
 * the accelerometer's magnitude over the stretch, in g). A [bpm] of 0 is a stretch the sensor read nothing in.
 */
data class ClassSample(val bpm: Int, val movement: Float) {
    val read: Boolean get() = bpm > 0
}

/** Who a round was against, by how they roll next to the user. */
enum class Partner { Newer, Even, Better }

/** How a round went, by the user's own reckoning. */
enum class RoundWent { Rough, Even, Well }

/** Where a round of BJJ got stuck, the user underneath in all but [Standing] and [Passing]. */
enum class Position { Standing, ClosedGuard, HalfGuard, UnderSideControl, UnderMount, BackTaken, Passing }

/** What the user said of a round, each part left out until they say it. */
data class RoundTags(val partner: Partner? = null, val went: RoundWent? = null, val stuck: Position? = null) {
    val isEmpty: Boolean get() = partner == null && went == null && stuck == null
}

/**
 * A round of sparring found in a class ([dev.justinsmith.interval.timer.detectRounds]): where it sits in the
 * recording, its heart rate, how far that fell in the 30 and 60 seconds after it, null where the next round
 * or the recording's end came first, and what the user tagged it with.
 */
data class ClassRound(
    val startSecond: Int,
    val endSecond: Int,
    val averageBpm: Int,
    val peakBpm: Int,
    val drop30: Int? = null,
    val drop60: Int? = null,
    val tags: RoundTags = RoundTags(),
) {
    val seconds: Int get() = endSecond - startSecond
}

/**
 * What a sensor hands over as a class is synced: when it started, and a [ClassSample] every
 * [SportClass.SAMPLE_SECONDS].
 */
data class ClassRecording(val startedAtEpochMillis: Long, val samples: List<ClassSample>)

/**
 * A class of [sport] recorded on a sensor and kept beside the day it was logged on ([epochDay], as a
 * [LoggedSport]'s): its samples, and the [rounds] in them. Until one is tagged they are found afresh each time the
 * class is read, so a retuned detector reads it anew; tagging one keeps them all as they were found then
 * ([roundsKept]), so a tag never moves to another stretch of the class.
 */
data class SportClass(
    val id: Long,
    val sport: Sport,
    val epochDay: Long,
    val startedAtEpochMillis: Long,
    val samples: List<ClassSample>,
    val rounds: List<ClassRound>,
    val roundsKept: Boolean = false,
) {
    val seconds: Int get() = samples.size * SAMPLE_SECONDS

    /** The whole class's heart rate, null when the sensor read none. */
    val averageBpm: Int? get() = samples.filter { it.read }.map { it.bpm }.meanBpm()

    val peakBpm: Int? get() = samples.filter { it.read }.maxOfOrNull { it.bpm }

    companion object {
        /** How long a [ClassSample] covers. */
        const val SAMPLE_SECONDS = 5

        /** The most samples a class is kept or read with: a day of them, far past any class. */
        const val MAX_SAMPLES = 24 * 60 * 60 / SAMPLE_SECONDS
    }
}

/** These rounds with the one at [roundIndex] tagged [tags] instead; as they are for an index none has. */
fun List<ClassRound>.tagged(roundIndex: Int, tags: RoundTags): List<ClassRound> =
    mapIndexed { index, round -> if (index == roundIndex) round.copy(tags = tags) else round }

/** The mean of these heart rates to the nearest beat, null of none. */
fun List<Int>.meanBpm(): Int? = if (isEmpty()) null else (sum().toDouble() / size).roundToInt()
