package dev.justinsmith.interval.acceptance

import kotlin.test.Test

/** `journeys/plan-lift.xml`: plan a session on Lift, start it from Coming up, and find the plan done. */
class PlanLiftAcceptanceTest {
    // The app's clock starts on Thursday 1 January 1970.
    @Test
    fun `a session on Lift planned for today is done by a session logged on Lift`() = acceptanceScenario {
        openTab("Log")
        openPlanFromEmptyHistory()
        planAnyLiftSessionEvery("Thursday")
        seeLiftSessionPlannedOn("Thursday")
        goBack()

        seeComingUp("Strength session")
        startUpNext()
        logASetAndFinish()

        openTab("Log")
        openToday()
        seeTodaysPlanDone("Every Thursday")
    }
}
