@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package dev.justinsmith.interval.platform

import androidx.room.Room
import androidx.room.RoomDatabase
import co.touchlab.kermit.Logger
import dev.justinsmith.interval.data.AppDatabase
import dev.justinsmith.interval.platform.resources.Res
import dev.justinsmith.interval.platform.resources.activity_run
import dev.justinsmith.interval.platform.resources.activity_stale
import dev.justinsmith.interval.platform.resources.notification_block_round
import dev.justinsmith.interval.platform.resources.notification_round
import dev.justinsmith.interval.platform.resources.notification_set_round
import dev.justinsmith.interval.platform.resources.phase_block_rest
import dev.justinsmith.interval.platform.resources.phase_cool_down
import dev.justinsmith.interval.platform.resources.phase_done
import dev.justinsmith.interval.platform.resources.phase_get_ready
import dev.justinsmith.interval.platform.resources.phase_rest
import dev.justinsmith.interval.platform.resources.phase_roll
import dev.justinsmith.interval.platform.resources.phase_set_rest
import dev.justinsmith.interval.platform.resources.phase_warm_up
import dev.justinsmith.interval.platform.resources.phase_work
import dev.justinsmith.interval.platform.resources.workout_end
import dev.justinsmith.interval.platform.resources.workout_pause
import dev.justinsmith.interval.platform.resources.workout_resume
import dev.justinsmith.interval.timer.MILLIS_PER_SECOND
import dev.justinsmith.interval.timer.Phase
import dev.justinsmith.interval.timer.UpcomingChange
import dev.justinsmith.interval.timer.stepFor
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.koin.core.module.Module
import org.koin.core.module.dsl.onClose
import org.koin.core.module.dsl.withOptions
import org.koin.dsl.module
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationState
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

/** The interval side's services on iOS. */
fun platformModule(): Module = module {
    single<PlatformStorage> { IosStorage() }
    single<CuePlayer> { IosCuePlayer(get(), get()) }.withOptions {
        onClose { it?.release() }
    }
    // Lazily: the workout it reads is the workout feature's session, which takes this keeper in turn.
    single<BackgroundWorkout> {
        IosBackgroundWorkout(lazy { get<ActiveWorkout>() }, get(), get(), lazy { get<StatusColors>() })
    }.withOptions {
        onClose { (it as? IosBackgroundWorkout)?.release() }
    }
    single<PlanReminders> { IosPlanReminders(get()) }
    // Any strap or armband, live over CoreBluetooth: the Bluetooth prompt waits for the first pairing.
    single { iosStreamingSensor() }.withOptions {
        onClose { it?.close() }
    }
    single<ClassSensor> { get<StreamingSensor>() }
    single<LiveHeartRate> { get<StreamingSensor>() }
}

/**
 * iOS suspends the app soon after it leaves the screen, so nothing of the workout runs there: its ticker
 * stops, and on return it counts the time away in one step ([realElapsedTime], [WorkoutEngine.tick]) and is
 * where it should be, with the one cue for where it landed. What the user hears in between is the system's
 * doing: as the app goes to the background with a workout running, this schedules one local notification
 * for each change of phase ahead ([ActiveWorkout.upcomingChanges]), the phase as its title ("Work", "Rest",
 * "Done"), the round under it, with the default sound, which follows the ringer switch as the Ambient cues do.
 * iOS keeps 64 pending requests per app, [PLAN_REMINDER_DAYS] of them the plan's reminders', so the furthest
 * changes of a long workout go unscheduled; the user is back long before. Every request of the workout's is
 * dropped (by its own identifiers, leaving the reminders) when the app comes back to the screen, which will
 * cue the change itself, and when the workout pauses, ends or leaves. Notifications already shown are cleared
 * then too: back in the app, they are history.
 *
 * Not background audio: the Ambient session the cues use stops with the app, and the one way to stay alive is
 * the `audio` background mode with a Playback session that is always playing, which here would mean silence
 * between cues. Apple's review guideline 2.5.4 rejects that use of the mode, and the Playback category would
 * end the mixing with the user's music and the ringer switch's say over the cues that Ambient gives.
 *
 * The workout is a Live Activity too, from [start] to [stop] ([LiveActivities.WORKOUT]): the Lock Screen and the
 * Dynamic Island show the phase with its interval counting down, and the whole workout's time left over its bar,
 * which the system counts by itself ([workoutActivity]). It is started from here because iOS starts one only while
 * the app is on screen, and changed at each change of phase, round, pause or length the app sees, and again as
 * it leaves the screen. Suspended, the app can't change it: past the interval's end it is stale and says to open the
 * app, while the workout's clock and bar stay right.
 *
 * Observes `UIApplication`'s own notifications rather than a scene's: the app has one scene, and these say
 * when the whole app is away.
 */
private class IosBackgroundWorkout(
    private val active: Lazy<ActiveWorkout>,
    private val live: LiveActivities,
    private val clock: WallClock,
    private val colors: Lazy<StatusColors>,
) : BackgroundWorkout {
    private val log = Logger.withTag("IosBackgroundWorkout")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val center: UNUserNotificationCenter get() = UNUserNotificationCenter.currentNotificationCenter()

    /** Follows the kept workout's status from [start] to [stop]. */
    private var following: Job? = null

    /** What it last showed, for the round count and whether it is paused; null while no workout is kept. */
    private var status: WorkoutStatus? = null

    /** Bumped by each scheduling and each clear, so a scheduling overtaken by a clear adds nothing after it. */
    private var generation = 0

    /** What of the status the Live Activity was last shown for; null while it shows nothing. */
    private var shownShape: List<Any?>? = null

    /** The Live Activity's words being read: overtaken by the next change, or by [stop]. */
    private var showing: Job? = null

    private val observers = listOf(
        observe(UIApplicationDidEnterBackgroundNotification) { leftScreen() },
        observe(UIApplicationWillEnterForegroundNotification) { clear() },
    )

    /** Runs [action] on the main queue each time the app posts [name], until [release]. */
    private fun observe(name: String?, action: () -> Unit) = NSNotificationCenter.defaultCenter.addObserverForName(
        name = name,
        `object` = null,
        queue = NSOperationQueue.mainQueue,
        usingBlock = { action() },
    )

    /** The container is closing: stop listening, and drop any scheduling still under way. */
    fun release() {
        observers.forEach { NSNotificationCenter.defaultCenter.removeObserver(it) }
        scope.cancel()
    }

    override fun start() {
        following?.cancel()
        status = null
        following = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            active.value.status.filterNotNull().collect { now ->
                if (now.paused && status?.paused == false) clear()
                val resumedAway = !now.paused && status?.paused == true && away()
                status = now
                // Resumed from the Live Activity with the app off screen: its notifications are scheduled again.
                if (resumedAway) leftScreen()
                val shape = now.shape()
                if (shape != shownShape) {
                    shownShape = shape
                    showActivity(now)
                }
            }
        }
    }

    override fun stop() {
        following?.cancel()
        following = null
        status = null
        showing?.cancel()
        showing = null
        shownShape = null
        live.end(LiveActivities.WORKOUT)
        clear()
    }

    /**
     * What the Live Activity changes with: not the clock, which the system counts, but where in the workout it is
     * and how long it runs (time added).
     */
    private fun WorkoutStatus.shape(): List<Any?> =
        listOf(phase, paused, round, set, block, blockRest, step, outline.totalSeconds)

    /** Shows [shown] as the Live Activity, timed from the changes ahead as they stand once its words are read. */
    private fun showActivity(shown: WorkoutStatus) {
        showing?.cancel()
        showing = scope.launch {
            val flow = shown.flow
            val step = shown.step
            val words = WorkoutActivityWords(
                title = if (flow != null && step != null) {
                    flowTitle(shown.phase, step)
                } else {
                    getString(if (shown.blockRest) Res.string.phase_block_rest else shown.phase.title(shown.sparring))
                },
                detail = if (flow != null) {
                    step?.let { flowCount(it) }
                } else if (shown.phase != Phase.Done) {
                    roundText(shown.phase, shown.block, shown.set, shown.round, shown, shown.capRounds)
                } else {
                    null
                },
                staleTitle = getString(Res.string.activity_stale),
                runLabel = getString(Res.string.activity_run),
                toggleLabel = getString(if (shown.paused) Res.string.workout_resume else Res.string.workout_pause),
                endLabel = getString(Res.string.workout_end),
            )
            val latest = status ?: return@launch
            live.show(
                LiveActivities.WORKOUT,
                workoutActivity(latest, active.value.upcomingChanges(), clock.nowMillis(), colors.value, words),
            )
        }
    }

    private fun away(): Boolean =
        UIApplication.sharedApplication.applicationState == UIApplicationState.UIApplicationStateBackground

    /** The app is going to the background: the changes ahead, read now, become the system's to announce. */
    private fun leftScreen() {
        val shown = status ?: return
        // Timed afresh: the clock it was shown with has run on since.
        showActivity(shown)
        // Empty while paused or over: nothing to announce.
        val changes = active.value.upcomingChanges().takeIf { it.isNotEmpty() } ?: return
        center.removePendingNotificationRequestsWithIdentifiers(identifiers)
        val mine = ++generation
        scope.launch { schedule(changes.take(WORKOUT_REQUESTS), shown, mine) }
    }

    /**
     * Reading each string suspends, so the app may have come back midway: then the rest are not added. Each change
     * counts the rounds and sets of its own block, from [shown]'s blocks in a workout of blocks.
     */
    private suspend fun schedule(changes: List<UpcomingChange>, shown: WorkoutStatus, mine: Int) {
        for ((index, change) in changes.withIndex()) {
            if (mine != generation) return
            // A flow's change is its move, and where it is among them; its end has no more to say.
            val flow = shown.flow
            val step = flow?.stepFor(change.phase, change.block, change.round)
            val title = step?.let { flowTitle(change.phase, it) } ?: getString(title(change, shown))
            val body = if (flow == null) body(change, shown) else step?.let { flowCount(it) }
            val content = UNMutableNotificationContent().apply {
                setTitle(title)
                body?.let(::setBody)
                setSound(UNNotificationSound.defaultSound)
            }
            // A trigger wants a positive interval; a change due this instant is announced at once.
            val seconds = (change.offsetMillis.toDouble() / MILLIS_PER_SECOND).coerceAtLeast(MIN_TRIGGER_SECONDS)
            val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(seconds, repeats = false)
            val request = UNNotificationRequest.requestWithIdentifier("$REQUEST_PREFIX$index", content, trigger)
            center.addNotificationRequest(request) { error ->
                if (error != null) log.w { "Couldn't schedule ${change.phase} at ${change.offsetMillis} ms: $error" }
            }
        }
    }

    /** The phase [change] starts: a set rest after a block's last set, a block after it, is the rest between blocks. */
    private fun title(change: UpcomingChange, shown: WorkoutStatus): StringResource {
        val block = shown.blocks.getOrNull(change.block)
        val blockRest = block != null && change.phase == Phase.SetRest && change.set >= block.sets &&
            change.block < shown.blocks.lastIndex
        return if (blockRest) Res.string.phase_block_rest else change.phase.title(shown.sparring)
    }

    /**
     * Its round, of the rounds and sets of its own block ([shown]'s blocks in a workout of blocks, with the block
     * first); none in the warm-up and cool-down, outside the rounds.
     */
    private suspend fun body(change: UpcomingChange, shown: WorkoutStatus): String? =
        roundText(change.phase, change.block, change.set, change.round, shown, capRounds = null)

    /**
     * The round of [set] of [block] in [phase], as [body] words it; the Live Activity's line under the phase too. A
     * cap's work has no round of so many: the [capRounds] done in it, or, ahead with none known, the cap itself.
     */
    private suspend fun roundText(
        phase: Phase,
        blockIndex: Int,
        set: Int,
        round: Int,
        shown: WorkoutStatus,
        capRounds: Int?,
    ): String? {
        if (phase == Phase.WarmUp || phase == Phase.CoolDown) return null
        val block = shown.blocks.getOrNull(blockIndex)
        if (blockIndex in shown.caps && phase == Phase.Work) {
            val cap = capRounds?.let { capRoundsText(it) } ?: capAheadText()
            return if (block == null) {
                cap
            } else {
                getString(Res.string.notification_block_round, blockIndex + 1, shown.blocks.size, cap)
            }
        }
        val rounds = block?.rounds ?: shown.rounds
        val sets = block?.sets ?: shown.sets
        val text = if (sets > 1) {
            getString(Res.string.notification_set_round, set, sets, round, rounds)
        } else {
            getString(Res.string.notification_round, round, rounds)
        }
        if (block == null) return text
        return getString(Res.string.notification_block_round, blockIndex + 1, shown.blocks.size, text)
    }

    private fun clear() {
        generation++
        center.removePendingNotificationRequestsWithIdentifiers(identifiers)
        center.removeDeliveredNotificationsWithIdentifiers(identifiers)
    }

    private fun Phase.title(sparring: Boolean) = when (this) {
        Phase.Prep -> Res.string.phase_get_ready
        Phase.WarmUp -> Res.string.phase_warm_up
        Phase.Work -> if (sparring) Res.string.phase_roll else Res.string.phase_work
        Phase.Rest -> Res.string.phase_rest
        Phase.SetRest -> Res.string.phase_set_rest
        Phase.CoolDown -> Res.string.phase_cool_down
        Phase.Done -> Res.string.phase_done
    }

    private companion object {
        /** iOS keeps this many pending requests per app and drops the rest. */
        const val MAX_PENDING_REQUESTS = 64

        /** The workout's share of them, the plan's reminders keeping the rest. */
        const val WORKOUT_REQUESTS = MAX_PENDING_REQUESTS - PLAN_REMINDER_DAYS
        const val MIN_TRIGGER_SECONDS = 0.1
        const val REQUEST_PREFIX = "workout-change-"

        /** Every identifier the workout may have scheduled; removing one that was never added does nothing. */
        val identifiers: List<String> = (0 until WORKOUT_REQUESTS).map { "$REQUEST_PREFIX$it" }
    }
}

/** Application Support rather than Documents, which the user can see when file sharing is on. */
private class IosStorage : PlatformStorage {
    private val directory: String = run {
        val url: NSURL? = NSFileManager.defaultManager.URLForDirectory(
            directory = NSApplicationSupportDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null,
        )
        requireNotNull(url?.path) { "No Application Support directory" }
    }

    override fun databaseBuilder(): RoomDatabase.Builder<AppDatabase> =
        Room.databaseBuilder<AppDatabase>(name = "$directory/$DATABASE_NAME")

    override val preferencesPath: String = "$directory/$PREFERENCES_NAME"
}

/**
 * Core's [TonePlayer] for the beeps (AVAudio on the Ambient session, mixed over the user's music), core's [Speaker]
 * (the speech synthesizer) for voice, and the feedback generators for haptics.
 */
private class IosCuePlayer(speaker: Speaker, private val tones: TonePlayer) : CuePlayer {
    override fun beep(beep: Beep) {
        tones.play(beep.tone)
    }

    private val speech = SpeechQueue(say = speaker::speak)

    override fun speak(speech: Speech) {
        this.speech.speak(speech)
    }

    // As on Android, each can be told apart without looking: a sharp tick on each last second, one firm tap
    // to work, a light one to rest, and the success pattern at the end.
    override fun vibrate(haptic: Haptic) {
        when (haptic) {
            Haptic.Countdown -> UIImpactFeedbackGenerator(
                UIImpactFeedbackStyle.UIImpactFeedbackStyleRigid,
            ).impactOccurred()

            Haptic.Work -> UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleHeavy).impactOccurred()

            Haptic.Rest -> UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight).impactOccurred()

            Haptic.Finished -> UINotificationFeedbackGenerator()
                .notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeSuccess)

            Haptic.Heartbeat -> UIImpactFeedbackGenerator(
                UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium,
            ).impactOccurred()
        }
    }

    // The tones are the process's, core's, and outlive this player as the voice does.
    override fun release() {
        speech.close()
    }
}
