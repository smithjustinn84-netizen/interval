package dev.justinsmith.interval.data

import dev.justinsmith.interval.fakes.FakeStorage
import dev.justinsmith.interval.fakes.sparringRecording
import dev.justinsmith.interval.model.ClassRound
import dev.justinsmith.interval.model.Partner
import dev.justinsmith.interval.model.Position
import dev.justinsmith.interval.model.RoundTags
import dev.justinsmith.interval.model.RoundWent
import dev.justinsmith.interval.model.Sport
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A class's rounds, found afresh until one is tagged and kept as they were from then on. */
class ClassRoundsTest {
    private val storage = FakeStorage()
    private fun repository() = storage.repository(now = { 1_000L })

    private suspend fun IntervalRepository.keep(rounds: Int, startedAtEpochMillis: Long, epochDay: Long = 20_744) =
        history.keepClass(Sport.Bjj, epochDay, sparringRecording(rounds, startedAtEpochMillis))

    private val wellAgainstBetter = RoundTags(Partner.Better, RoundWent.Well, Position.HalfGuard)

    @Test
    fun `rounds read back as they were written with every tag`() {
        val rounds = listOf(
            ClassRound(60, 360, 160, 181, drop30 = 18, drop60 = 31, tags = wellAgainstBetter),
            ClassRound(420, 720, 165, 184, drop30 = null, drop60 = null),
            ClassRound(780, 1080, 158, 176, tags = RoundTags(went = RoundWent.Rough)),
        )

        assertEquals(rounds, decodeRounds(encodeRounds(rounds), samples = 240))
    }

    @Test
    fun `every tag is kept as itself`() {
        val tags = Partner.entries.map { RoundTags(partner = it) } +
            RoundWent.entries.map { RoundTags(went = it) } +
            Position.entries.map { RoundTags(stuck = it) }
        val rounds = tags.mapIndexed { index, tag -> ClassRound(index * 10, index * 10 + 5, 150, 170, tags = tag) }

        assertEquals(rounds, decodeRounds(encodeRounds(rounds), samples = 100))
    }

    @Test
    fun `a tag this build does not know reads as none and leaves the rest`() {
        val text = """[{"start":0,"end":300,"average":150,"peak":170,"partner":"black belt",""" +
            """"went":"well","stuck":"half_guard","note":"from a later build"}]"""

        val round = decodeRounds(text, samples = 60)?.single()

        assertEquals(RoundTags(partner = null, went = RoundWent.Well, stuck = Position.HalfGuard), round?.tags)
    }

    @Test
    fun `rounds that cannot be read are none and a round outside the class is left out`() {
        assertNull(decodeRounds("[{", samples = 60))
        val text = """[{"start":0,"end":300,"average":150,"peak":170},""" +
            """{"start":200,"end":900,"average":150,"peak":170},{"start":90,"end":90,"average":150,"peak":170}]"""

        assertEquals(listOf(0 to 300), decodeRounds(text, samples = 60)?.map { it.startSecond to it.endSecond })
    }

    @Test
    fun `a round tagged keeps the class's rounds with the tag on that one alone`() = runTest {
        val repository = repository()
        repository.keep(rounds = 3, startedAtEpochMillis = 5, epochDay = 20_744)
        val found = repository.history.classes.value.single().rounds
        assertFalse(repository.history.classes.value.single().roundsKept)

        repository.history.tagRound(startedAtEpochMillis = 5, roundIndex = 1, wellAgainstBetter)

        val kept = repository().history.classes.value.single()
        assertTrue(kept.roundsKept)
        assertEquals(found.map { it.startSecond }, kept.rounds.map { it.startSecond })
        assertEquals(listOf(RoundTags(), wellAgainstBetter, RoundTags()), kept.rounds.map { it.tags })
    }

    @Test
    fun `a second tag replaces the first and one for a round the class has not changes nothing`() = runTest {
        val repository = repository()
        repository.keep(rounds = 2, startedAtEpochMillis = 5, epochDay = 20_744)
        repository.history.tagRound(startedAtEpochMillis = 5, roundIndex = 0, wellAgainstBetter)
        repository.history.tagRound(startedAtEpochMillis = 5, roundIndex = 0, RoundTags(partner = Partner.Newer))
        repository.history.tagRound(startedAtEpochMillis = 5, roundIndex = 7, wellAgainstBetter)
        repository.history.tagRound(startedAtEpochMillis = 9, roundIndex = 0, wellAgainstBetter)

        val kept = repository().history.classes.value.single()
        assertEquals(listOf(RoundTags(partner = Partner.Newer), RoundTags()), kept.rounds.map { it.tags })
    }

    @Test
    fun `a class synced again keeps its tags and one untagged is still found afresh`() = runTest {
        val repository = repository()
        repository.keep(rounds = 3, startedAtEpochMillis = 5, epochDay = 20_744)
        repository.keep(rounds = 2, startedAtEpochMillis = 9, epochDay = 20_745)
        repository.history.tagRound(startedAtEpochMillis = 5, roundIndex = 2, wellAgainstBetter)

        repository.keep(rounds = 3, startedAtEpochMillis = 5, epochDay = 20_744)
        repository.keep(rounds = 4, startedAtEpochMillis = 9, epochDay = 20_745)

        val (untagged, tagged) = repository().history.classes.value
        assertEquals(wellAgainstBetter, tagged.rounds[2].tags)
        assertTrue(tagged.roundsKept)
        assertEquals(4, untagged.rounds.size)
        assertFalse(untagged.roundsKept)
    }

    @Test
    fun `rounds kept are read as kept and none readable are found again`() = runTest {
        val samples = sparringRecording(rounds = 3).samples
        val kept = listOf(ClassRound(0, 300, 150, 170, tags = RoundTags(went = RoundWent.Even)))
        storage.classes.insert(classEntity(Sport.Bjj, epochDay = 1, startedAtEpochMillis = 1, samples, kept))
        storage.classes.insert(
            classEntity(Sport.Bjj, epochDay = 1, startedAtEpochMillis = 2, samples).copy(rounds = "not rounds"),
        )
        storage.classes.insert(
            classEntity(Sport.Bjj, epochDay = 1, startedAtEpochMillis = 3, samples).copy(rounds = "[]"),
        )

        val (empty, unreadable, read) = repository().history.classes.value
        assertEquals(kept, read.rounds)
        for (afresh in listOf(unreadable, empty)) {
            assertEquals(3, afresh.rounds.size)
            assertFalse(afresh.roundsKept)
        }
    }
}
