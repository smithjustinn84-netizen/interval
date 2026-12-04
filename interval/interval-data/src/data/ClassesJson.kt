package dev.justinsmith.interval.data

import co.touchlab.kermit.Logger
import dev.justinsmith.interval.model.ClassRound
import dev.justinsmith.interval.model.ClassSample
import dev.justinsmith.interval.model.Partner
import dev.justinsmith.interval.model.Position
import dev.justinsmith.interval.model.RoundTags
import dev.justinsmith.interval.model.RoundWent
import dev.justinsmith.interval.model.Sport
import dev.justinsmith.interval.model.SportClass
import dev.justinsmith.interval.platform.HeartRate
import dev.justinsmith.interval.timer.detectRounds
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// A class's samples as the database keeps them: one JSON object in a column, the heart rates and the movement each
// a list, in step. Its rounds, once one is tagged, in a column of their own: a JSON list, a tag by its key below.

private val json = Json { ignoreUnknownKeys = true }

@Serializable
internal class StoredSamples(val bpm: List<Int> = emptyList(), val movement: List<Float> = emptyList())

/** [samples] as the text a column holds, cut to [SportClass.MAX_SAMPLES] as they are when read back. */
internal fun encodeSamples(samples: List<ClassSample>): String {
    val kept = samples.take(SportClass.MAX_SAMPLES)
    return json.encodeToString(StoredSamples(kept.map { it.bpm }, kept.map { it.movement }))
}

/** The samples [text] holds, each heart rate one a heart can have or 0 for none; none when it can't be read. */
internal fun decodeSamples(text: String): List<ClassSample> =
    runCatching { json.decodeFromString<StoredSamples>(text) }
        .onFailure { Logger.withTag("Classes").w(it) { "Couldn't read a class's samples" } }
        .getOrNull()
        ?.let { stored ->
            stored.bpm.take(SportClass.MAX_SAMPLES).mapIndexed { index, bpm ->
                val movement = stored.movement.getOrNull(index)?.takeIf { it.isFinite() && it > 0f } ?: 0f
                ClassSample(bpm.takeIf { it in HeartRate.BPM_RANGE } ?: 0, movement)
            }
        }
        .orEmpty()

/**
 * A round as the rounds column keeps it. A tag is its key, read through a lookup rather than as the enum itself, so
 * one this build doesn't know reads as no tag and leaves the round, and the class's other tags, as they are.
 */
@Serializable
internal data class StoredRound(
    val start: Int,
    val end: Int,
    val average: Int,
    val peak: Int,
    val drop30: Int? = null,
    val drop60: Int? = null,
    val partner: String? = null,
    val went: String? = null,
    val stuck: String? = null,
)

/** [rounds], tags and all, as the text the rounds column holds. */
internal fun encodeRounds(rounds: List<ClassRound>): String = json.encodeToString(
    rounds.map { round ->
        StoredRound(
            round.startSecond,
            round.endSecond,
            round.averageBpm,
            round.peakBpm,
            round.drop30,
            round.drop60,
            round.tags.partner?.key,
            round.tags.went?.key,
            round.tags.stuck?.key,
        )
    },
)

/**
 * The rounds [text] keeps, each within a class of [samples] samples; null when it can't be read, so the class's
 * rounds are found afresh rather than the class lost.
 */
internal fun decodeRounds(text: String, samples: Int): List<ClassRound>? =
    runCatching { json.decodeFromString<List<StoredRound>>(text) }
        .onFailure { Logger.withTag("Classes").w(it) { "Couldn't read a class's rounds" } }
        .getOrNull()
        ?.filter { it.start >= 0 && it.end > it.start && it.end <= samples * SportClass.SAMPLE_SECONDS }
        ?.map { stored ->
            ClassRound(
                stored.start,
                stored.end,
                stored.average,
                stored.peak,
                stored.drop30,
                stored.drop60,
                RoundTags(
                    partner = Partner.entries.firstOrNull { it.key == stored.partner },
                    went = RoundWent.entries.firstOrNull { it.key == stored.went },
                    stuck = Position.entries.firstOrNull { it.key == stored.stuck },
                ),
            )
        }

private val Partner.key: String
    get() = when (this) {
        Partner.Newer -> "newer"
        Partner.Even -> "even"
        Partner.Better -> "better"
    }

private val RoundWent.key: String
    get() = when (this) {
        RoundWent.Rough -> "rough"
        RoundWent.Even -> "even"
        RoundWent.Well -> "well"
    }

private val Position.key: String
    get() = when (this) {
        Position.Standing -> "standing"
        Position.ClosedGuard -> "closed_guard"
        Position.HalfGuard -> "half_guard"
        Position.UnderSideControl -> "under_side_control"
        Position.UnderMount -> "under_mount"
        Position.BackTaken -> "back_taken"
        Position.Passing -> "passing"
    }

/**
 * The class this row is, its rounds as kept or, where none are, found afresh; null for a sport this build doesn't
 * know or one with no sample.
 */
internal fun SportClassEntity.toDomain(): SportClass? {
    val sport = sportOf(sport, name) ?: return null
    val samples = decodeSamples(samples)
    if (samples.isEmpty()) return null
    // None left to read is found afresh too, or the class would be stuck with no round to tag.
    val kept = rounds?.let { decodeRounds(it, samples.size) }?.takeIf { it.isNotEmpty() }
    return SportClass(
        id,
        sport,
        epochDay,
        startedAtEpochMillis,
        samples,
        rounds = kept ?: detectRounds(samples),
        roundsKept = kept != null,
    )
}

/** A row of [sport] on [epochDay]; [rounds] are those kept, null for a class whose rounds are found afresh. */
internal fun classEntity(
    sport: Sport,
    epochDay: Long,
    startedAtEpochMillis: Long,
    samples: List<ClassSample>,
    rounds: List<ClassRound>? = null,
) = SportClassEntity(
    epochDay = epochDay,
    sport = sport.key,
    name = sport.storedName,
    startedAtEpochMillis = startedAtEpochMillis,
    samples = encodeSamples(samples),
    rounds = rounds?.let(::encodeRounds),
)

/** This class as a row: its rounds kept only where they are, so one untagged is still found afresh. */
internal fun SportClass.toEntity() =
    classEntity(sport, epochDay, startedAtEpochMillis, samples, rounds.takeIf { roundsKept })
