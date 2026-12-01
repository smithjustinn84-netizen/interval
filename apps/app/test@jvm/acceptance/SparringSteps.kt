package dev.justinsmith.interval.acceptance

import dev.justinsmith.interval.timer.SparringSetup
import dev.justinsmith.interval.timer.isSparring

// The sparring timer on a BJJ day, beside the driver, which is at its size limit.

/** Today's card offers the sparring timer, reading its rounds as they stand. */
fun IntervalAcceptanceDriver.seeSparringOffered(rounds: String) {
    see("Sparring timer")
    seeRound(rounds)
}

fun IntervalAcceptanceDriver.seeNoSparringOffered() = seeNo("Sparring timer")

/** Opens the sparring timer's sheet from the day's card. */
fun IntervalAcceptanceDriver.openSparringSheet() {
    tap("Set rounds")
    see("Start sparring")
}

/** On the sheet: one round more. */
fun IntervalAcceptanceDriver.addSparringRound() = tapDescribed("More: Rounds")

/** On the sheet: Start, which runs the rounds as it stands. */
fun IntervalAcceptanceDriver.startSparring() = tap("Start sparring")

/** The summary says the workout was the day's class. */
fun IntervalAcceptanceDriver.seeClassLoggedOnSummary() = see("BJJ class logged for today")

/** The sparring timer is kept as [setup], and what is on the Timer runs as sparring. */
fun IntervalAcceptanceDriver.sparringKeptAs(setup: SparringSetup) = waitFor("the sparring timer kept as $setup") {
    app.repository.settings.appSettings.value.sparring == setup && app.repository.settings.config.value.isSparring
}
