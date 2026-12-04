package dev.justinsmith.interval.history

import dev.justinsmith.interval.fakes.FakeStorage
import dev.justinsmith.interval.fakes.FixedTimestampFormatter
import dev.justinsmith.interval.fakes.MainDispatcherTest
import dev.justinsmith.interval.fakes.TODAY
import dev.justinsmith.interval.fakes.noonOf
import dev.justinsmith.interval.fakes.sparringRecording
import dev.justinsmith.interval.model.Partner
import dev.justinsmith.interval.model.RoundTags
import dev.justinsmith.interval.model.RoundWent
import dev.justinsmith.interval.model.Sport
import dev.justinsmith.lift.fakes.FakeLiftStorage
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The classes recorded on a sensor, as the Log's rows say them. */
class HistoryClassesTest : MainDispatcherTest() {
    private var clock = noonOf(TODAY)
    private val repository = FakeStorage().repository(now = { clock })
    private val bells = FakeLiftStorage().repository(now = { clock })
    private val viewModel by lazy {
        HistoryViewModel(
            repository.history,
            repository.presets,
            repository.flows,
            repository.plans,
            repository.settings,
            bells.sessions,
            bells.sessions,
            FixedTimestampFormatter,
            clock = { clock },
            computation = dispatcher,
        )
    }

    private fun at(day: Long) {
        clock = noonOf(day)
    }

    @Test
    fun `a class's row counts its rounds by how the tagged ones went`() {
        at(TODAY)
        repository.history.logSport(Sport.Bjj, TODAY)
        // Kept outside a test scope of its own: the ViewModel follows midnight for good, which it would wait on.
        runTest {
            repository.history.keepClass(Sport.Bjj, TODAY, sparringRecording(rounds = 4, startedAtEpochMillis = 5))
            repository.history.keepClass(Sport.Bjj, TODAY, sparringRecording(rounds = 2, startedAtEpochMillis = 9))
        }
        repository.history.tagRound(startedAtEpochMillis = 5, roundIndex = 0, RoundTags(went = RoundWent.Well))
        repository.history.tagRound(startedAtEpochMillis = 5, roundIndex = 2, RoundTags(went = RoundWent.Well))
        repository.history.tagRound(startedAtEpochMillis = 5, roundIndex = 3, RoundTags(went = RoundWent.Rough))
        // Tagged with its partner alone: counted as a round and nowhere else.
        repository.history.tagRound(startedAtEpochMillis = 9, roundIndex = 1, RoundTags(partner = Partner.Newer))

        val classes = viewModel.state.value.sections.single().classes.associateBy { it.startedAtEpochMillis }
        assertEquals(4, classes.getValue(5).rounds)
        assertEquals(WentCounts(well = 2, rough = 1), classes.getValue(5).went)
        assertEquals(WentCounts(), classes.getValue(9).went)
        assertFalse(classes.getValue(9).went.any)
    }
}
