package dev.justinsmith.interval.acceptance

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import dev.justinsmith.interval.model.RoundTags

// A class's rounds tagged on its page, beside ClassSteps.kt and the driver, which are at their size limit.

/** Taps round [number]'s row on the class's page: its sheet of tags, under the round's name. */
fun IntervalAcceptanceDriver.openRound(number: Int) {
    tap(hasText("Round $number", substring = true) and hasClickAction())
    see("How it went")
}

/** The sheet offers where a BJJ round got stuck. */
fun IntervalAcceptanceDriver.seeStuckOffered() = see("Stuck in")

/** In a round's sheet: taps each tag given, which sets it, or clears it where it was set. */
fun IntervalAcceptanceDriver.tagRound(partner: String? = null, went: String? = null, stuck: String? = null) {
    listOfNotNull(partner, went, stuck).forEach { tap(it) }
}

fun IntervalAcceptanceDriver.closeRoundSheet() {
    tap("Done")
    seeNo("How it went")
}

/** Round [number]'s row says [tags] after its numbers. */
fun IntervalAcceptanceDriver.seeRoundTagged(number: Int, tags: String) =
    see(hasText("Round $number", substring = true) and hasText(tags))

/** Round [number]'s row says only its numbers, and offers to be tagged. */
fun IntervalAcceptanceDriver.seeRoundUntagged(number: Int) =
    see(hasText("Round $number", substring = true) and hasText("Tag"))

/** The class's rounds are kept, round [round] tagged and the others not. */
fun IntervalAcceptanceDriver.roundTagsKept(round: Int) = waitFor("round $round's tags kept") {
    val recorded = app.repository.history.classes.value.singleOrNull()
    recorded?.roundsKept == true &&
        recorded.rounds.withIndex().all { (index, each) -> (index + 1 == round) != (each.tags == RoundTags()) }
}

/** The class page's head counts its rounds by how they went, under the heart rate. */
fun IntervalAcceptanceDriver.seeRoundsWent(line: String) = see(line)

/** The log's row of the class says [line]: its rounds, how the tagged ones went, and its length. */
fun IntervalAcceptanceDriver.seeClassLineInLog(line: String) = see(hasText("BJJ class") and hasText(line))
