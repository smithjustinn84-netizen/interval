package dev.justinsmith.interval.timer

/**
 * The sparring timer: [rounds] rounds of [roundSeconds] with [restSeconds] between, as a BJJ day's sheet sets it.
 * It runs on the interval engine as the plain rounds [config] is, and is known again by its activity alone
 * ([isSparring]), so nothing of a run is stored beside the workout.
 */
data class SparringSetup(
    val roundSeconds: Int = DEFAULT_ROUND_SECONDS,
    val restSeconds: Int = DEFAULT_REST_SECONDS,
    val rounds: Int = DEFAULT_ROUNDS,
) {
    val config: IntervalConfig
        get() = IntervalConfig(
            prepSeconds = PREP_SECONDS,
            workSeconds = roundSeconds,
            restSeconds = restSeconds,
            rounds = rounds,
            activity = Activity.Grappling,
        )

    /** The rounds and the rests between them, without the get ready. */
    val totalSeconds: Int get() = rounds * roundSeconds + (rounds - 1) * restSeconds

    /** [this] with each part held to what the sheet offers. */
    fun valid(): SparringSetup = SparringSetup(
        roundSeconds.coerceIn(ROUND_SECONDS.first, ROUND_SECONDS.last) / ROUND_STEP_SECONDS * ROUND_STEP_SECONDS,
        restSeconds.coerceIn(REST_SECONDS.first, REST_SECONDS.last) / REST_STEP_SECONDS * REST_STEP_SECONDS,
        rounds.coerceIn(ROUNDS),
    )

    companion object {
        const val ROUND_STEP_SECONDS = 60
        const val REST_STEP_SECONDS = 30

        /** A round's length: two minutes to ten, by the minute. */
        val ROUND_SECONDS = 120..600

        /** The rest between rounds: half a minute to two, by the half minute. */
        val REST_SECONDS = 30..120
        val ROUNDS = 1..12

        private const val DEFAULT_ROUND_SECONDS = 300
        private const val DEFAULT_REST_SECONDS = 60
        private const val DEFAULT_ROUNDS = 5
        private const val PREP_SECONDS = 10
    }
}

/** Whether [this] runs as sparring: the bell, the rounds numbered, and a finished one the day's class. */
val IntervalConfig.isSparring: Boolean get() = activity == Activity.Grappling
