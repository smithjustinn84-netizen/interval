package dev.justinsmith.lift.session

/** What follows a set as it is logged: a rest, or going straight on to the next as a superset does. */
sealed interface AfterSet {
    /** A rest of [seconds], or of the rest set on Lift for null. */
    data class Rest(val seconds: Int? = null) : AfterSet

    /** No rest: the next set's set-up is said at once. */
    data object StraightOn : AfterSet
}
