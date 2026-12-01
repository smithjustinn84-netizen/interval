package dev.justinsmith.lift.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SupersetsTest {
    private val push = Block(BuiltInExercise.PushUp, rounds = 3, reps = 5)
    private val pullUp = Block(BuiltInExercise.PullUp, rounds = 3, reps = 5)
    private val squat = Block(BuiltInExercise.GobletSquat, rounds = 2, reps = 10)
    private val swings = Block(BuiltInExercise.TwoHandSwing, rounds = 2, reps = 10)

    private val row = Block(BuiltInExercise.Row, rounds = 3, reps = 8)

    private fun Block.paired(rest: SupersetRest = SupersetRest.Shared, of: Int = 2) =
        copy(superset = rest, supersetSize = of)

    private fun logged(exercise: Exercise, times: Int, side: Side? = null) =
        (1..times).map { SetLog.of(it.toLong(), exercise, 24.0, 5, side, it.toLong()) }

    private fun day(vararg blocks: Block, plan: SessionPlan? = null) = ProgramDay(
        Program(ProgramKey.Custom("p"), listOf(blocks.toList()), daysPerWeek = 3, weeks = 4),
        number = 1,
        week = 1,
        blocks = blocks.toList(),
        plan = plan,
    )

    private fun ProgramDay.order() = today.inOrder().map { it.set.exercise }

    @Test
    fun `two blocks marked alike side by side pair and are done in turn`() {
        val day = day(swings, push.paired(), pullUp.paired())
        assertEquals(listOf(Superset(listOf(1, 2), SupersetRest.Shared, 0, 1..2)), day.today.supersets())
        assertEquals(
            listOf(
                BuiltInExercise.TwoHandSwing,
                BuiltInExercise.TwoHandSwing,
                BuiltInExercise.PushUp,
                BuiltInExercise.PullUp,
                BuiltInExercise.PushUp,
                BuiltInExercise.PullUp,
                BuiltInExercise.PushUp,
                BuiltInExercise.PullUp,
            ),
            day.order(),
        )
    }

    @Test
    fun `a pair's places say A1 and A2 and each other's lift`() {
        val blocks = listOf(push.paired(), pullUp.paired(), squat.paired(), swings.paired())
        assertEquals("A1", blocks.supersetPlace(0)?.mark)
        assertEquals(listOf(BuiltInExercise.PullUp), blocks.supersetPlace(0)?.others)
        assertEquals("A2", blocks.supersetPlace(1)?.mark)
        assertEquals("B1", blocks.supersetPlace(2)?.mark)
        assertEquals("B2", blocks.supersetPlace(3)?.mark)
    }

    @Test
    fun `a mark alone or marked otherwise pairs nothing`() {
        assertTrue(listOf(push.paired(), pullUp).supersets().isEmpty())
        assertTrue(listOf(push.paired(), squat, pullUp.paired()).supersets().isEmpty())
        assertTrue(listOf(push.paired(), pullUp.paired(SupersetRest.Alternating)).supersets().isEmpty())
    }

    @Test
    fun `the same lift in both halves never pairs`() {
        assertTrue(listOf(push.paired(), push.paired()).supersets().isEmpty())
    }

    @Test
    fun `only sets blocks pair and a hold is one`() {
        val emom = swings.copy(kind = BlockKind.Emom).paired()
        val ladder = swings.copy(kind = BlockKind.Ladder, rungs = listOf(1, 2, 3)).paired()
        val density = swings.copy(kind = BlockKind.Density, rounds = 10).paired()
        val hold = Block(BuiltInExercise.Plank, rounds = 3, reps = 30).paired()
        assertTrue(listOf(push.paired(), emom).supersets().isEmpty())
        assertTrue(listOf(push.paired(), ladder).supersets().isEmpty())
        assertTrue(listOf(push.paired(), density).supersets().isEmpty())
        val withHold = day(push.paired(), hold)
        assertEquals(1, withHold.today.supersets().size)
        assertEquals(
            listOf(BuiltInExercise.PushUp, BuiltInExercise.Plank),
            withHold.order().take(2),
        )
        assertTrue(withHold.today.inOrder().first().toPartner)
    }

    @Test
    fun `a block changed to a hold stays in its superset`() {
        val draft = ProgramDraft("p", listOf(listOf(push, pullUp))).pairWithNext(0, 0, SupersetRest.Shared)
        val changed = draft.changeBlock(0, 1) { it.withExercise(BuiltInExercise.Plank) }
        assertEquals(1, changed.days[0].supersets().size)
    }

    @Test
    fun `a skipped half leaves the other on its own`() {
        val plan = SessionPlan.of(listOf(push.paired(), pullUp.paired())).skip(1, 0)
        assertTrue(plan.supersets().isEmpty())
    }

    @Test
    fun `the longer block's rounds are left over after the pair's`() {
        val day = day(push.copy(rounds = 2).paired(), pullUp.paired())
        assertEquals(
            listOf(
                BuiltInExercise.PushUp,
                BuiltInExercise.PullUp,
                BuiltInExercise.PushUp,
                BuiltInExercise.PullUp,
                BuiltInExercise.PullUp,
            ),
            day.order(),
        )
    }

    @Test
    fun `a one-sided lift does both sides before its partner`() {
        val row = Block(BuiltInExercise.Row, rounds = 2, reps = 8).paired()
        val sets = day(row, squat.paired()).today.inOrder().map { it.set.exercise to it.set.side }
        assertEquals(
            listOf(
                BuiltInExercise.Row to Side.Left,
                BuiltInExercise.Row to Side.Right,
                BuiltInExercise.GobletSquat to null,
                BuiltInExercise.Row to Side.Left,
                BuiltInExercise.Row to Side.Right,
                BuiltInExercise.GobletSquat to null,
            ),
            sets,
        )
    }

    @Test
    fun `sharing the rest A1 goes straight on to A2`() {
        val straight = day(push.paired(), pullUp.paired()).today.inOrder().map { it.straightOn }
        assertEquals(listOf(true, false, true, false, true, false), straight)
    }

    @Test
    fun `in a pair a one-sided lift's left side goes straight on to its right`() {
        val row = Block(BuiltInExercise.Row, rounds = 2, reps = 8)
        // A2 one-sided: push-up straight on to the row's left, its left straight on to its right, then the rest.
        val shared = day(push.paired(), row.paired()).today.inOrder().take(3)
        assertEquals(listOf(true, true, false), shared.map { it.straightOn })
        assertEquals(listOf(true, false, false), shared.map { it.toPartner })
        // Resting after each, the row's two sides still go together.
        val alternating = day(row.paired(SupersetRest.Alternating), push.paired(SupersetRest.Alternating))
            .today.inOrder().take(3)
        assertEquals(listOf(true, false, false), alternating.map { it.straightOn })
        assertTrue(alternating.none { it.toPartner })
        // On its own, a one-sided lift keeps a rest between its sides: nothing goes straight on.
        assertTrue(day(row).today.inOrder().none { it.straightOn })
    }

    @Test
    fun `a one-sided lift in a pair leaves the estimate as its own sides would`() {
        val row = Block(BuiltInExercise.Row, rounds = 2, reps = 8)
        val alone = day(push, row).estimatedSeconds(restSeconds = 60)
        val shared = day(push.paired(), row.paired()).estimatedSeconds(restSeconds = 60)
        // Only the rest after each push-up is saved: the row's sides share one either way.
        assertEquals(alone - 2 * 60, shared)
    }

    @Test
    fun `resting after each nothing goes straight on`() {
        val day = day(push.paired(SupersetRest.Alternating), pullUp.paired(SupersetRest.Alternating))
        assertTrue(day.today.inOrder().none { it.straightOn })
    }

    @Test
    fun `the next set takes the pair in turn and says where it stands`() {
        val day = day(push.paired(), pullUp.paired())
        val first = day.nextSet(emptyList())
        assertEquals(BuiltInExercise.PushUp, first?.set?.exercise)
        assertEquals("A1", first?.superset?.mark)
        assertTrue(first?.straightOn == true)

        val second = day.nextSet(logged(BuiltInExercise.PushUp, 1))
        assertEquals(BuiltInExercise.PullUp, second?.set?.exercise)
        assertEquals("A2", second?.superset?.mark)
        assertEquals(2, second?.number)
        assertEquals(3, second?.index)
        assertFalse(second?.straightOn == true)
        assertEquals(1, second?.block)

        val third = day.nextSet(logged(BuiltInExercise.PushUp, 1) + logged(BuiltInExercise.PullUp, 1))
        assertEquals(BuiltInExercise.PushUp, third?.set?.exercise)
        assertEquals(3, third?.number)
    }

    @Test
    fun `a block on its own is in no superset`() {
        assertNull(day(push, pullUp).nextSet(emptyList())?.superset)
    }

    @Test
    fun `plan rows count each half's sets as done whatever the order`() {
        val day = day(push.paired(), pullUp.paired())
        val rows = day.planRows(logged(BuiltInExercise.PushUp, 2) + logged(BuiltInExercise.PullUp, 1))
        assertEquals(listOf(2, 1), rows.map { it.done })
    }

    @Test
    fun `pairing marks both blocks and undoing it both again`() {
        val paired = listOf(push, pullUp, squat).pairedWithNext(0, SupersetRest.Alternating)
        assertEquals(listOf(SupersetRest.Alternating, SupersetRest.Alternating, null), paired.map { it.superset })
        assertEquals(listOf(null, null, null), paired.pairedWithNext(0, null).map { it.superset })
    }

    @Test
    fun `pairing a block takes the one after it from its own superset`() {
        val blocks = listOf(push, pullUp, squat)
            .pairedWithNext(1, SupersetRest.Shared)
            .pairedWithNext(0, SupersetRest.Shared)
        assertEquals(listOf(SupersetRest.Shared, SupersetRest.Shared, null), blocks.map { it.superset })
    }

    @Test
    fun `a block in a superset changes how the whole superset rests`() {
        val blocks = listOf(push, pullUp, squat).pairedWithNext(0, SupersetRest.Shared).joinedWithNext(0)
            .pairedWithNext(0, SupersetRest.Alternating)
        assertEquals(List(3) { SupersetRest.Alternating }, blocks.map { it.superset })
        assertEquals(List(3) { 3 }, blocks.map { it.supersetSize })
    }

    @Test
    fun `removing or moving a block of a pair undoes it and never pairs another`() {
        val draft = ProgramDraft("p", listOf(listOf(push, pullUp, squat, swings)))
            .pairWithNext(0, 0, SupersetRest.Shared)
            .pairWithNext(0, 2, SupersetRest.Shared)
        assertEquals(2, draft.days[0].supersets().size)
        val removed = draft.removeBlock(0, 1)
        assertEquals(listOf(null, SupersetRest.Shared, SupersetRest.Shared), removed.days[0].map { it.superset })
        val moved = draft.moveBlock(0, 1, 1)
        // The pull-up lands between B1 and B2, which splits them too.
        assertEquals(listOf(null, null, null, null), moved.days[0].map { it.superset })
    }

    @Test
    fun `a block changed to its partner's lift leaves the pair`() {
        val draft = ProgramDraft("p", listOf(listOf(push, pullUp))).pairWithNext(0, 0, SupersetRest.Shared)
        val changed = draft.changeBlock(0, 1) { it.withExercise(BuiltInExercise.PushUp) }
        assertEquals(listOf(null, null), changed.days[0].map { it.superset })
    }

    @Test
    fun `a swap keeps a block in its superset`() {
        val plan = SessionPlan.of(listOf(push.paired(), pullUp.paired())).swap(1, BuiltInExercise.Row, 0)
        assertEquals(1, plan.supersets().size)
    }

    @Test
    fun `sharing the rest the estimate leaves out the rests after A1`() {
        val alone = day(push, pullUp).estimatedSeconds(restSeconds = 60)
        val shared = day(push.paired(), pullUp.paired()).estimatedSeconds(restSeconds = 60)
        val alternating = day(push.paired(SupersetRest.Alternating), pullUp.paired(SupersetRest.Alternating))
            .estimatedSeconds(restSeconds = 60)
        assertEquals(alone - 3 * 60, shared)
        assertEquals(alone, alternating)
    }

    @Test
    fun `done as planned a superset's sets fall in turn with no rest before A2 when shared`() {
        val day = day(push.paired(), pullUp.paired())
        val done = day.doneAsPlanned(finishedAt = 100_000_000L, before = emptyList(), restSeconds = 60) {
            Load.Bell(16.0)
        }
        val sets = done!!.sets
        assertEquals(day.order(), sets.map { it.exercise })
        // A pull-up's 5 reps at its pace straight after the push: no rest between.
        val gap = sets[1].loggedAtEpochMillis - sets[0].loggedAtEpochMillis
        assertTrue(gap < 60_000L)
        val restGap = sets[2].loggedAtEpochMillis - sets[1].loggedAtEpochMillis
        assertTrue(restGap >= 60_000L)
    }

    @Test
    fun `three blocks marked as three run as a triset round by round`() {
        val day = day(push.paired(of = 3), row.paired(of = 3), squat.paired(of = 3))
        val group = day.today.supersets().single()
        assertEquals(listOf(0, 1, 2), group.blocks)
        val order = day.today.inOrder()
        // The row is one-sided: both its sides in each round, the squat's two rounds dropping out after.
        assertEquals(
            listOf(
                BuiltInExercise.PushUp, BuiltInExercise.Row, BuiltInExercise.Row, BuiltInExercise.GobletSquat,
                BuiltInExercise.PushUp, BuiltInExercise.Row, BuiltInExercise.Row, BuiltInExercise.GobletSquat,
                BuiltInExercise.PushUp, BuiltInExercise.Row, BuiltInExercise.Row,
            ),
            order.map { it.set.exercise },
        )
        assertEquals(listOf(1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3), order.map { it.round })
        assertTrue(order.all { it.rounds == 3 })
        // Each block's round goes straight on to the next block's; the round's last rests.
        assertEquals(listOf(true, false, true, false), order.take(4).map { it.toPartner })
        assertEquals(listOf(true, true, true, false), order.take(4).map { it.straightOn })
        // The last round has no squat: the row is last and rests.
        assertFalse(order.last().straightOn)
    }

    @Test
    fun `a triset's places say A1 to A3 and the others' lifts`() {
        val blocks = listOf(push.paired(of = 3), row.paired(of = 3), squat.paired(of = 3))
        val middle = blocks.supersetPlace(1)
        assertEquals("A2", middle?.mark)
        assertEquals(3, middle?.size)
        assertEquals(listOf(BuiltInExercise.PushUp, BuiltInExercise.GobletSquat), middle?.others)
        assertEquals(BuiltInExercise.GobletSquat, middle?.next)
        assertNull(blocks.supersetPlace(2)?.next)
    }

    @Test
    fun `two pairs side by side stay two pairs`() {
        val blocks = listOf(push.paired(), pullUp.paired(), squat.paired(), swings.paired())
        assertEquals(listOf(listOf(0, 1), listOf(2, 3)), blocks.supersets().map { it.blocks })
    }

    @Test
    fun `blocks marked as more than are beside them group nothing`() {
        val blocks = listOf(push.paired(of = 3), pullUp.paired(of = 3), squat)
        assertTrue(blocks.supersets().isEmpty())
        assertEquals(listOf(null, null, null), blocks.keptPaired().map { it.superset })
    }

    @Test
    fun `a skipped block of a triset leaves the others a pair`() {
        val plan = SessionPlan.of(listOf(push.paired(of = 3), row.paired(of = 3), squat.paired(of = 3))).skip(1, 0)
        assertEquals(listOf(0, 2), plan.supersets().single().blocks)
        assertEquals("A2", plan.supersetPlace(2)?.mark)
        // Brought back it is a triset again.
        assertEquals(3, plan.unskip(1).supersets().single().blocks.size)
    }

    @Test
    fun `joining grows a superset up to four`() {
        val five = listOf(push, pullUp, squat, row, swings)
        val pair = five.pairedWithNext(0, SupersetRest.Shared)
        val offer = pair.supersetOffer(1)
        assertEquals(0, offer?.first)
        assertEquals(BuiltInExercise.GobletSquat, offer?.join)
        val giant = pair.joinedWithNext(0).joinedWithNext(0)
        assertEquals(listOf(0, 1, 2, 3), giant.supersets().single().blocks)
        assertEquals(listOf(4, 4, 4, 4, 2), giant.map { it.supersetSize })
        // A fifth can't join.
        assertNull(giant.supersetOffer(0)?.join)
        assertEquals(giant, giant.joinedWithNext(0))
    }

    @Test
    fun `off on any block of a triset undoes it all`() {
        val triset = listOf(push, row, squat).pairedWithNext(0, SupersetRest.Shared).joinedWithNext(0)
        assertEquals(listOf(null, null, null), triset.pairedWithNext(2, null).map { it.superset })
    }

    @Test
    fun `moving a block of a triset undoes it`() {
        val draft = ProgramDraft("p", listOf(listOf(push, row, squat, swings)))
            .pairWithNext(0, 0, SupersetRest.Shared)
            .joinWithNext(0, 0)
        assertEquals(3, draft.days[0].supersets().single().blocks.size)
        val moved = draft.moveBlock(0, 0, 3)
        assertTrue(moved.days[0].all { it.superset == null && it.supersetSize == 2 })
    }

    @Test
    fun `the next set of a triset says its round`() {
        val day = day(push.paired(of = 3), row.paired(of = 3), squat.paired(of = 3))
        val firstRound = logged(BuiltInExercise.PushUp, 1) + logged(BuiltInExercise.Row, 1, Side.Left) +
            logged(BuiltInExercise.Row, 1, Side.Right) + logged(BuiltInExercise.GobletSquat, 1)
        val next = day.nextSet(firstRound)
        assertEquals(BuiltInExercise.PushUp, next?.set?.exercise)
        assertEquals(2, next?.round)
        assertEquals(3, next?.rounds)
    }

    @Test
    fun `done as planned a triset rests once a round`() {
        val day = day(push.paired(of = 3), pullUp.paired(of = 3), squat.paired(of = 3))
        val sets = day.doneAsPlanned(finishedAt = 100_000_000L, before = emptyList(), restSeconds = 60) {
            Load.Bell(16.0)
        }!!.sets
        val gaps = sets.zipWithNext { a, b -> b.loggedAtEpochMillis - a.loggedAtEpochMillis }
        assertEquals(listOf(false, false, true), gaps.take(3).map { it >= 60_000L })
    }

    @Test
    fun `a switch rest rests between the blocks rather than going straight on`() {
        val blocks = listOf(push, pullUp).pairedWithNext(0, SupersetRest.Shared).withSwitchRest(0, 15)
        assertEquals(listOf(15, 15), blocks.map { it.switchRest })
        val order = day(*blocks.toTypedArray()).today.inOrder()
        assertTrue(order.first().toPartner)
        assertFalse(order.first().straightOn)
        assertEquals(15, order.first().switchRest)
        assertNull(order[1].switchRest)
        assertEquals(15, blocks.supersetOffer(1)?.switchRest)
    }

    @Test
    fun `resting after each takes no switch and undoing takes it off`() {
        val switched = listOf(push, pullUp).pairedWithNext(0, SupersetRest.Shared).withSwitchRest(0, 30)
        assertEquals(listOf(null, null), switched.pairedWithNext(0, SupersetRest.Alternating).map { it.switchRest })
        assertEquals(listOf(null, null), switched.pairedWithNext(0, null).map { it.switchRest })
        // Back to resting after the round it goes straight on until a switch is picked again.
        val back = switched.pairedWithNext(0, SupersetRest.Alternating).pairedWithNext(0, SupersetRest.Shared)
        assertEquals(listOf(null, null), back.map { it.switchRest })
        // A block joining takes the superset's switch.
        assertEquals(listOf(30, 30, 30), (switched + squat).joinedWithNext(0).map { it.switchRest })
    }

    @Test
    fun `a switch rest is in the estimate in place of the rest it saves`() {
        val straight = day(push.paired(), pullUp.paired()).estimatedSeconds(restSeconds = 60)
        val switched = day(push.paired().copy(switchRest = 15), pullUp.paired().copy(switchRest = 15))
            .estimatedSeconds(restSeconds = 60)
        assertEquals(straight + 3 * 15, switched)
    }

    @Test
    fun `done as planned a switch rest falls between the blocks`() {
        val day = day(push.paired().copy(switchRest = 30), pullUp.paired().copy(switchRest = 30))
        val sets = day.doneAsPlanned(finishedAt = 100_000_000L, before = emptyList(), restSeconds = 90) {
            Load.Bell(16.0)
        }!!.sets
        val gap = sets[1].loggedAtEpochMillis - sets[0].loggedAtEpochMillis
        // A pull-up's 5 reps at its pace after the switch: more than the switch and less than the rest.
        assertTrue(gap in 30_000L until 90_000L, gap.toString())
    }

    @Test
    fun `each set done in a superset is marked with its block's place and others with none`() {
        // Push-ups on their own first, then a pair of push-ups and pull-ups: the same lift in two blocks.
        val day = day(push, push.paired(), pullUp.paired())
        val sets = logged(BuiltInExercise.PushUp, 4) + logged(BuiltInExercise.PullUp, 1).map { it.copy(id = 9) }
        val marks = day.supersetMarks(sets)
        assertEquals(listOf(null, null, null, "A1"), sets.take(4).map { marks[it.id] })
        assertEquals("A2", marks[9])
    }
}
