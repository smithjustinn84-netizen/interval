package dev.justinsmith.interval.platform

import kotlinx.coroutines.flow.SharingStarted

/**
 * How a screen's state that follows a running clock is shared: worked out only while the screen collects it, and
 * for [WHILE_SHOWN_STOP_MILLIS] after, so a rotation or a sheet's window keeps it going and a locked phone stops it.
 * What must go on with the screen off (the workout, Lift's timers) runs beneath, in what the platform's service
 * reads; a state shared this way is only the screen's view of it, its value stale until it is collected again.
 */
val WhileShown: SharingStarted = SharingStarted.WhileSubscribed(stopTimeoutMillis = WHILE_SHOWN_STOP_MILLIS)

/** How long a state [WhileShown] goes on being worked out after its screen stops collecting it. */
const val WHILE_SHOWN_STOP_MILLIS = 5_000L
