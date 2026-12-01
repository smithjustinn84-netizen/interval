package dev.justinsmith.interval.acceptance

import dev.justinsmith.interval.platform.Speech
import dev.justinsmith.interval.timer.SparringSetup
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds

/**
 * `journeys/sparring.xml`: on a BJJ day Today's card offers the sparring timer, whose sheet sets the rounds and
 * starts them. They run as sparring, each round called by its number, and a finished one is the day's class: it is
 * logged with the workout, the day reads done, and the summary's Undo takes the class back.
 */
class SparringAcceptanceTest {
    // The app's clock starts on Thursday 1 January 1970.
    @Test
    fun `a BJJ day offers the sparring timer and its sheet starts the rounds as set`() = acceptanceScenario {
        seeNoSparringOffered()
        openPlanFromToday()
        planSportEvery("BJJ", weekday = "Thursday")
        goBack()

        seeSparringOffered("×5")
        openSparringSheet()
        addSparringRound()
        startSparring()
        sparringKeptAs(SparringSetup(roundSeconds = 300, restSeconds = 60, rounds = 6))

        seePhase("Get ready")
        letTimePass(11.seconds)
        seePhase("Roll")
        seeRound("Round 1 of 6")
        heard(Speech.Round(1))
        letTimePass(241.seconds)
        heard(Speech.Left(1))
    }

    @Test
    fun `finished rounds are the day's class and its undo takes the class back`() = acceptanceScenario {
        openPlanFromToday()
        planSportEvery("BJJ", weekday = "Thursday")
        goBack()
        openSparringSheet()
        startSparring()
        seePhase("Get ready")

        // Five fives and the four minutes between, after the get ready.
        letTimePass((10 + 5 * 300 + 4 * 60 + 1).seconds)
        seeClassLoggedOnSummary()
        sportDaysLogged(1)
        undoNotice()
        sportDaysLogged(0)
    }

    @Test
    fun `once the rounds are done the day is and the timer stays for the open mat`() = acceptanceScenario {
        openPlanFromToday()
        planSportEvery("BJJ", weekday = "Thursday")
        goBack()
        openSparringSheet()
        startSparring()
        seePhase("Get ready")
        letTimePass((10 + 5 * 300 + 4 * 60 + 1).seconds)
        seeClassLoggedOnSummary()
        closeSummary()

        seeTodayTab()
        seeSportOnTheWeek("Today, done, BJJ logged")
        seeDoneForToday()
        seeSparringOffered("×5")
    }
}
