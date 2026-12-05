# Backlog: what no sprint holds yet

Work that is out of every sprint for now, each with why and what would bring it in. A sprint that takes an item
moves it into its own tickets and deletes it here; a sprint's "Explicitly not this sprint" section links here
rather than copying the list forward. What is in a sprint is in that sprint's file (none open now; last finished:
[sprint-rounds.md](archive/sprint-rounds.md)); finished sprints
and reviews are in [archive/](archive/).

## Waiting on something

- **AppFunctions** ("start a Tabata", "log a set"). `androidx.appfunctions` was still alpha (1.0.0-alpha10) on
  Jetpack's last listing. *Brings it in:* a stable release. It would sit over the start routes the widgets and
  the launcher shortcuts already use.
- **iOS signing and an Apple team.** iOS builds and tests in CI, but nothing is signed or shipped to the App
  Store. *Brings it in:* an Apple Developer account, and a decision to ship on iOS.
- **A Live Activity that follows each phase on iOS.** With the app suspended its Live Activity can't learn of the
  next interval, so past the current one's end it shows only the whole workout's clock. *Brings it in:* the Apple
  team above, and a push service to update it at each change.
- **The Live Activity's stale view, checked on an iPhone.** Once the interval it counts ends with the app
  suspended, the activity should drop the phase and its clock for "back in the app" over the whole workout's
  (`staleDate` is the interval's end, `IntervalActivity.swift`). On the simulator (2026-11-17, the app stopped with
  SIGSTOP) it never did: the Lock Screen sat in always-on display with the backlight off, which only steps the
  timers, and kept "Work 0:00" until the app ran again and caught it up. *Brings it in:* a phone with the app on it
  (a personal team in Xcode is enough to install). Start a workout, lock, wait past the interval with the screen
  on, and look; if it still says "Work 0:00", the stale view needs another way in.
- **Screenshot tests and coverage.** The Kotlin Toolchain (0.13) supports neither ([testing.md](testing.md)).
  *Brings it in:* the toolchain supporting them.

## Planned, not yet scheduled

After the class recorded on a heart-rate sensor (2026-11-18: record, sync, rounds, on Android), what it left out:

- **The sensor on a real mat.** `PolarClassSensor` paired, recorded and synced a few minutes on a Verity Sense
  (2026-11-18, a Pixel 10 Pro: the heart rate a reading a second, the accelerometer recording, and a recording's
  start coming back in UTC, which that run found and fixed). Not yet a whole class: an hour and a half on the
  sensor's memory, the sync's length at that size, and the sensor out of reach of the phone all the while. Then
  tune `detectRounds`
  (`interval-domain`, `timer/Rounds.kt`) on what real classes look like, a recording or two kept as a fixture
  for `RoundsTest`. *Brings it in:* the sensor in hand.
- **A class on the H10.** `PolarClassSensor` takes an H10 too (2026-11-19), and on 2026-11-22 the R8 release
  build paired, streamed, reconnected, recorded and synced on a real H10 and a real Verity Sense. Not yet: the
  recording surviving the phone out of reach for a whole class, and rounds found by the heart rate alone on one.
  *Brings it in:* an H10 in hand.
- **Pairing and the pulse, on the real sensors** (2026-11-20: tried, both worked). Pairing took an H10 left at
  home in place of the Verity Sense on the arm, since Polar's search opens by naming every sensor the phone knows;
  it now takes only one heard advertising in the scan, and asks "Which sensor?" with two in reach. The paired
  sensor's heart rate beside the gear on every tab came with it. Both were run on the real sensors that day. Not
  said to be tried: the "Which sensor?" sheet with an armband and a strap both awake, the pulse's sheet, a low
  battery's dot, and "Rec" through a class.
- **Live heart rate over Android's own Bluetooth** (F1, 2026-11-22). Every sensor streams over GATT now
  (`AndroidHeartRateLink`), Polar's too. `journeys/live-heart-rate-strap.xml` was run by hand with real straps the
  same day, and iOS's (`live-heart-rate-strap-ios.xml`) too. Not said to be tried: Android 12's callbacks beside 13
  and up's, and a Verity paired by an older build found again by its name. *Brings it in:* an Android 12 phone.
- **The heart rate read, on a real strap** (2026-11-19). The trace under the ring, Lift's heart card and its
  rest's "ready", recovery and heart load on the summary and in the Log, the zones by heart-rate reserve, the
  sensor's battery, and heart load in readiness are all built against fakes. None has met a sensor: the battery
  (`FEATURE_BATTERY_INFO`, `batteryLevelReceived`, whether an H10 and a Verity Sense both say it on connecting),
  the trace over a real workout, and whether "ready" at zone 2 comes at a sensible moment between heavy sets.
  The constants are first readings to tune on real weeks: `heavyHeartDay`'s half again a usual day and its floor
  of 60, `Recovery`'s fading at three quarters, `USUAL_MAT_SECONDS`. *Brings it in:* a sensor in hand, then a few
  weeks of its days.
- **Live heart rate, still left.** A workout recorded before 2026-11-19 keeps samples that start at the sensor's first
  reading rather than its own start, so its recovery in the Log may be read a few seconds off. Recovery is read
  for Lift nowhere but live in the rest. Lift's zone change has no haptic, as the workout's has under Vibrate.
  A workout and a session run with a sensor have specs since 2026-12-03 (`WorkoutHeartRateAcceptanceTest`,
  `LiftHeartRateAcceptanceTest`); a zone's alert, the trace's chart and a summary's recovery line are not in them.
- **What the rounds sprint left** (2026-12, [sprint-rounds.md](archive/sprint-rounds.md)). A wrongly found round
  is left untagged: marking one "not a round", or moving, splitting or joining one by hand, waits on the detector's
  tuning on real classes (above), which may make it needless. Tags are a fixed choice each: a partner by name, or a
  note a round, would want a field the sheet doesn't have and words Trends can't count. Tagging and Trends' card
  have met the emulator and a backup, never a class on the mat. The import's review counts a backup's sport days as
  workouts and names no class in it; Trends lists three positions, a tie for third cut by the positions' order.
  *Brings it in:* a few weeks of real classes tagged.
- **Composure: heart rate against movement.** Each sample keeps how much the arm moved, so a round can be read as
  a scramble, a grind or easy work without a second sync. Wants real classes first, to see what the armband's
  accelerometer tells apart.
- **A resting heart rate taken by the strap.** Settings takes the number typed; an H10 worn for a minute on
  waking could read it, and offer it as the weight sheet offers Health Connect's weight.
- **A morning reading into readiness.** Two minutes seated against a week's baseline, as a fourth reason beside
  `ReadinessReason`'s three (`readiness(...)` takes its inputs as parameters; `CoachLine` words each reason). An
  optical armband's beat-to-beat intervals are only good at rest and still; a chest strap's are the ones to trust.
- **The class in Health Connect.** A class recorded on a sensor written as a martial-arts session with its heart
  rate (`HealthWorkoutKind.MartialArts` is there, the sparring timer's); the write would add a heart-rate
  permission to Play's declaration.
- **A class recorded on iOS.** Polar's iOS SDK is Swift alone: a `swiftPackage` dependency of `iosApp` and a bridge
  handed into Kotlin as `startWidgetFeed`'s closure is, recording and syncing beside `StreamingSensor`'s live
  stream. Until then iOS streams any sensor and records no class on it.

### From the 2026-11-22 product review ([product-review.md](product-review.md))

Full findings, cleanup items, and the 3-phase `0.6.0 → 1.0.0` roadmap live in [product-review.md](product-review.md). Unscheduled items awaiting a sprint:

- **Clean up & dead weight (C1–C6).** Batch `ExportBundle.SCHEMA` bumps once per release (the rule is in CLAUDE.md's Storage and release.md's pre-flight from 2026-11-22; Room stays one bump a change); prune the `Presets` route (and its `subclass` in `navConfiguration`, its line in `NavKeyRoundTripTest`) and `timerUnderTrain`/`rootAtToday` only after a release past `v0.4.0`, the last build with the Timer as a tab, is tagged and installed (no tag holds them yet; `Timer`'s `@SerialName` stays, it is the name every build saves under); curate the built-in program catalogue.
- **Ducking and the battery row, on phones (F7, built 2026-12-02; F1 to F6 were done before).** Other apps' sound
  is turned down under the tones and the voice (`Ducker`, core-platform: Android's transient audio focus, iOS's
  Ambient session with ducking, active only round a cue), and Settings reads Android's battery setting for the app
  and opens its page. Tested against fakes, and the iOS simulator takes the session's category. On `amper-37`
  (2026-12-02, the debug build) the row followed the setting through all three, changed from the shell, and
  opened App info; `dumpsys audio` showed the focus asked as a tone and a line played from Settings' switches and
  given back 1.5 s and 1.9 s later. Nothing was heard: no other app was playing.
  `journeys/settings.xml`'s second battery step, the setting picked on the system's own page, passed on 2026-12-03.
  Not tried: music and a podcast under a workout's cues on an Android phone and an iPhone (that the music comes
  back after the last cue, that a podcast app that pauses resumes, that a countdown is one dip and not three, and
  on iOS that the ringer switch still silences the cues and a tone still sounds with the session made active as it
  plays), and the row on a Samsung, a Xiaomi or a OnePlus, whose own
  killers it can't read. Whether ducking wants a switch in Settings is undecided: there is none.
  *Brings it in:* a phone with music on it.

### Seen on the emulator, 2026-11-30

From the graphics sprint's device check ([archive/sprint-graphics.md](archive/sprint-graphics.md)). The five things
it saw on screen are ticket 9 of [sprint-performance.md](archive/sprint-performance.md); the 2026-11-22 performance audit's
findings are that sprint's tickets 1 to 8. What neither holds:

- **Journeys run on `amper-37` on 2026-12-03** (the debug build, an install that was not fresh: the data could
  not be cleared). Passing: `lift-emom-screen-off.xml` (with the screen off the app took audio focus and gave it
  back at each minute's countdown, 23:51:19, 23:52:19 and 23:53:19, though nothing was listened to and no
  `AudioTrack` line read; the wake lock held, the notification said each minute, and both were gone once it ended);
  `settings.xml` (the goal and reminder were off already), both battery steps included, all but its widget step;
  `exercise-library.xml` from its second step; `backup.xml`, the clock jumped 35 days with a backup on Dec 2 and
  sessions since, the file not saved to Drive and the CSV read from the app's cache rather than opened in a
  spreadsheet (a header, then 10 workouts, 5 sessions, 21 sets and a sport day). Where `exercise-library.xml` no
  longer said what the app does (a Recent card, Filters' "Only what I own" and "Show archived", the Works card,
  and the deadlift drawn from the side like the goblet squat rather than as a figure with a set-up stretch and
  Slow and Pause) it was rewritten the same day. `widget.xml` passed after the data was cleared: the
  picker's preview drawn ("3/5", "2 to go", "2-week streak", Workout and Lift), the widget's 1/3 and "2 to go",
  Workout opening "Get ready", Lift keeping that workout with one activity of the app, Lift's "Log set", Workout
  from a process killed with `kill -9`, and the 2×1 and 4×2 layouts. Where it no longer said what the app does
  (the goal set from Today, an empty Log having no "Set a weekly goal" row; the summary's "Close", not "Done"; a
  widget placed before the clear left on the home screen) it was rewritten the same day. Both rewritten journeys
  were run again that afternoon on a cleared install and passed whole, `exercise-library.xml` from its first step,
  the fixes of the day seen on the way (the deadlift's own tags, the sheet's figure whole on a phone on its side).
  On the way the deadlift's steps found the tag and the lit cue stuck on the part a paused rep was held in, once a
  fault had been shown and hidden there and the rep played on (core's `ExerciseDemoCanvas` reported the part from
  the point it was held at when the fault swapped the rep); fixed, `ExerciseDemoCanvasPhaseTest`, and seen right
  on the device. `widget.xml`'s count after a second workout wanted "2/3" for a finished round, where the week
  counts days trained, each day once: it reads "1/3" either way now. Not run: anything under reduced motion, the
  share card's exported PNG.
- **The deadlift's set-up at the floor is tagged "Hike pass"**, a swing's word, though its cue ("Hinge back, shins
  vertical") fits. Its descent and rise have words of their own since 2026-12-03 (`HingeDown`, `PushAway`), and
  the push press's, the jerk's and the long cycle's dips theirs (`Dip`, `LegDrive`), where all four were worded as
  the goblet squat; `BellDemosTest` holds it. A phase of its own for a lift's set-up would move which written cue
  is lit there, so it was left.
- **The performance sprint not verified as a whole** ([archive/sprint-performance.md](archive/sprint-performance.md)).
  The stretches were measured again side by side on 2026-12-03 (the table under its verification), and ticket 9's
  fixes were seen on `amper-37`: the pillars stacked at a font scale of 2, Resume session over Start day 1 each the
  card's width, Today's "Lift session" for a free session open, and a session two hours old as h:mm:ss (its share card too, since 2026-12-03, by the value shrinking to fit). `backup.xml` and
  `widget.xml` passed (above). Not yet: ticket 6's two lock-screen steps (System UI
  hides a silent notification there), ticket 9's plate on a day done, and tickets 3's and 5's times on a phone on
  the release build.
- **The notification prompt comes back** at the next workout's start after it is declined. Android shows its
  sheet twice before it stops; whether the app should stop asking after one no is undecided.

## Left out on purpose

- **The figure's gradients, a brush a limb a frame.** `BodyShading` makes 14 gradient brushes a frame of a detail
  figure. Measured in the performance sprint (2026-11-30, the debug build on `amper-37`): the figure's whole draw
  is about 0.7 ms a frame, and about 0.1 ms of it is all of those gradients together. Each turns with its limb
  and takes its colours from the limb's angle to the light, so keeping them means drawing each limb in the
  brush's space ([sprint-performance.md](archive/sprint-performance.md), ticket 3). *Brings it in:* a figure's frames
  running long on a real phone, with a trace that puts the time in its shaders.

- **One compiled shader a source on Android.** `shaderProgram` makes a `RuntimeShader` at each call where Skia
  keeps one effect a source. Measured in the performance sprint (2026-11-30, the debug build on `amper-37`): 0.2
  to 0.6 ms for the ring's source and under 0.2 ms for the clock's, once as a composable appears. A pool to save
  that would need a release at every call site and every uniform set at every draw
  ([sprint-performance.md](archive/sprint-performance.md), ticket 2). *Brings it in:* a hitch seen as a rest, a record or
  a workout arrives on a slow phone, with a trace that puts it in the shader's making.

- **Import atomicity across both databases (E5** in the [2026-10-31 review](archive/architecture-review.md)).
  The interval side's and Lift's Room databases each import in one transaction, but two databases can't share
  one; importing the same file again completes an interrupted second half without duplicating the first.
  *Brings it in:* a report of an import left half done that a second import didn't put right.
- **Localisation.** The built-in presets' and the shipped flows' names are stored and spoken data by design,
  and both text parsers work on English keywords. A second locale is a sprint,
  not a ticket. *Brings it in:* a locale worth the sprint.
- **Wear OS.** A platform project of its own. `HealthStore` (`core-platform`) already writes workouts and reads
  body weight and a connected watch's heart rate through Health Connect and Apple Health.
