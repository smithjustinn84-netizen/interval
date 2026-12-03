# Performance Sprint — "Nothing works while nothing moves"

Two weeks, 2026-12-01 to 2026-12-12, one developer and Claude Code, ten working days. The goal is to take the
2026-11-22 performance audit's nine findings from "read in the code" to "measured, fixed and measured again",
with no change to what the app does, no Room or export schema change, and nothing new on screen. A release tag
happens only when the user asks for one, never as a ticket.

## Context

Every ticket of this sprint is built and on `main`, by 2026-12-02; each ticket's own note says what was run on it
and what was not. The sprint was not verified as a whole by then (the last section). On 2026-12-03 the stretches were
measured again side by side on `amper-37` (under the verification) and `widget.xml` and `backup.xml` passed there;
what is still not done (ticket 6's lock-screen steps, ticket 9's plate on a day done, tickets 3's and 5's times
on a phone) is in [backlog.md](../backlog.md). The plan
below is kept as it was written. No sprint is open after it.

`0.6.0` is feature-complete on `main` and untagged; the graphics sprint before this one is done
([sprint-graphics.md](sprint-graphics.md), verified on 2026-11-30). That sprint added to what is
drawn each frame (lit diagrams, a larger ghost on an EMOM's stage, minute pips that breathe, the summary's
sheen, three moving drawings on the welcome), so the audit's findings about per-frame work weigh a little more
than when they were written.

The audit (2026-11-22) found no ANR and no crash on either phone, and frames were smooth on the Pixel (0.44%
janky on a debug build). None of its findings has been felt. They are what reading the code found: work done
every frame or every tick that the screen doesn't need, work done with the screen off, and work on the main
thread that a large backup or a long class would make long. Each was checked against the code again on
2026-11-30 where a grep could (the widget's `finish()` outside a `finally`, Android's `RuntimeShader` made at
every `shaderProgram` call, `clocks()` read in composition on Lift's session page); ticket 1 checks the rest
before anything is changed.

## How this sprint measures

Nothing in the toolchain benchmarks (no Macrobenchmark, no screenshot tests: [testing.md](../testing.md)), so the
sprint keeps to what a phone and a JVM test can say:

- **Frames**: `adb shell dumpsys gfxinfo dev.justinsmith.interval framestats` (reset, drive a fixed stretch,
  read the janky share and the 90th and 99th percentile frame times), on the R8 release build on a real phone
  where one is on USB, else the debug build on `amper-37`, saying which. An emulator's absolute numbers mean
  little; before and after on the same device do.
- **Work that should not happen**: counted in a JVM test. A composable that should skip is held by a
  recomposition counter (`SideEffect` in a test wrapper), a draw cache by how often its builder runs, a clock by
  whether one is composed (as the welcome's `rememberLoop` is tested), a thread by a dispatcher the test owns.
- **The screen off**: `adb shell dumpsys batterystats` over a ten-minute workout with the screen off, and
  whether the mapping's collectors are subscribed, by test.

A ticket that can't show its number moving says so in its "As built", with what it checked instead.

## Definition of done (every ticket)

- `./kotlin build` (full, links iOS), `./kotlin check lint detekt`, `./kotlin test -p jvm -p android`,
  `python3 tools/check_module_rules.py` and `python3 tools/check_ios_shards.py` pass.
- A before and an after for the thing the ticket is about, by one of the three ways above, written under the
  ticket's "As built".
- A test that holds the fix where one can (a counter, a dispatcher, a cache's size), in the owning module.
- No behaviour changes: the journey specs and their `.xml` are untouched unless a ticket says why.
- A line under `## [0.6.0] — Unreleased` in `CHANGELOG.md` only where a user could tell (battery through a
  workout, an import that no longer hitches). Most tickets have none.
- One commit per ticket on `main` (`jj`), message in the repo's
  `Area: what changed` style.

Sizes: XS ≤ half a day, S ≈ 1 day, M ≈ 2 days. Tickets 1 to 8 come to eight days. The cut line is after
ticket 8; ticket 9 (what the graphics sprint's device check saw in passing) sits below it for days 9 and 10.

## The backlog, in order

### Week 1 — Measure, then the frame

**1. A baseline, and the findings checked** (done) · S
- `tools/perf_frames.sh [serial]`: resets `gfxinfo`, waits while a stretch is driven by hand or by an agent,
  and prints the frame count, janky share, 90th and 99th percentiles. The stretches, each a minute: a Tabata
  running; the same paused; its summary; a Lift session's page with a rest running; an EMOM; an exercise's page
  with the figure playing; Today scrolled top to bottom.
- Read each of the audit's findings against the code as it now is (the graphics sprint moved `Timeline`,
  `ProgressBar`, the ring's halo and `TimedBlockScaffold`), and strike or reword any that no longer holds.
- Done when: a table of the seven stretches' numbers is in this file under "Baseline", with the device and the
  build, and every later ticket names the stretch it expects to move.

- As built: `tools/perf_frames.sh` (`-s` serial, `-t` seconds, `-l` label, and after `--` a command run over and
  over for the stretch) clears `gfxinfo`, waits, and prints one tab-separated row: frames, janky share, the 50th,
  90th and 99th percentile. The table is under "Baseline" below, from the debug build on `amper-37`: no phone was
  on USB, so the R8 build on a real one is still to take. The findings were read against the code again and all
  hold as worded but one: the summary draws nothing once it has settled (0 frames in a minute), so the lanes
  finding is the paused workout's alone, and ticket 4 says so now. Read, not measured: `status()` made at every
  change of the run, `RingColors` and `WorkoutActions` new at each composition, `CelebrationInterlude` new at
  each (compact and detail), `SessionViewModel`'s three flows `Eagerly`, both `importAll`s mapping on the
  caller's thread, and no change of thread on a sync's path. Seen besides: nine other ViewModels share
  `Eagerly` (Today, Plan, Trends, Presets, Settings, the Log's pages); none is driven by a tick, so ticket 6
  leaves them.

**2. One compiled shader a source on Android** (done: measured, and left as it is) · S
- `shaderProgram` (`core/core/src@android/ui/`) makes a `RuntimeShader` at every call, where Skia keeps one
  `RuntimeEffect` a source: the rest's clock compiles at each rest, a record's burst and figure at each record.
- A `RuntimeShader` holds its uniforms, so one can't simply be shared between two composables drawing at once.
  Find what Android lets be kept (the compiled program behind equal sources, or a small pool a source that hands
  an instance out and takes it back), and keep `ShaderSourcesTest` holding every source.
- Done when: a second ring, clock or shockwave of the same source costs no compile (timed in a test on Android,
  or by trace on the phone), and two rings on screen at once still draw their own uniforms.

- As built: nothing was changed, by the risk this ticket named. A timing log put round `RuntimeShader(source)`
  for the run (and taken out again) on the debug build on `amper-37`, a workout opened four times: the ring's
  source (4,039 characters) took 0.61, 0.38, 0.21 and 0.25 ms, the clock's (720) 0.19, 0.06, 0.05 and 0.05 ms. So
  a screen arriving with a ring and a clock spends under a millisecond making both, once, not a frame: a
  twentieth of one frame's 16.7 ms. Keeping one a source would mean a pool (a `RuntimeShader` carries its
  uniforms, so two rings can't share one), a release when a composable leaves, which `remember { shaderProgram(…) }`
  has no hook for at its ten call sites, and every draw trusted to set every uniform it reads. That is more
  to get wrong than the fraction of a millisecond is worth. Not measured: a real phone (a slow one may take
  several times as long, still well inside a frame), and whether the GPU's own compile of the program is kept
  between instances of one source, which the log's falling times suggest but don't show. It is in
  [backlog.md](../backlog.md)'s "Left out on purpose" with what would bring it back.

**3. The figure without a brush a limb a frame** (done: the cache key fixed, the brushes measured and left) · M
- `BodyShading` and `BodyProps` make a gradient brush a limb, form and prop each frame of the compact and
  detail figures (a session card's band, a flow's move, an exercise's page), a native shader each on Android.
  Build them once a size and palette in the draw cache and move them with the limb (a brush in the limb's own
  space under a transform, or a small set keyed by what changes).
- `ExerciseDemoCanvas`'s cache takes a new `CelebrationInterlude` at each composition, so each recomposition
  samples the rep's 121 poses again: make its key stable.
- Done when: a test counts the brushes made over 60 frames of one figure (a handful, not thousands) and the
  pose sampling over ten recompositions (once); the figure's previews are pixel-for-pixel what they were
  (`PreviewRenderTest`, before and after compared); the exercise page's stretch is no worse.

- As built, the cache key: `CelebrationInterlude` was made anew at each composition and the draw cache is built
  round it, so every recomposition of a figure built its `DemoStage` again, the whole rep sampled. A throwaway
  test scrubbing a figure through eight steps counted 17 stage builds before and 1 after. It is now one `@Stable`
  holder a figure, remembered, its gesture a state inside it (`rememberCelebrationInterlude`, internal so
  `CelebrationInterludeTest` can hold that a scrub's recompositions all get the same one). core's tests had no
  Compose UI test library, since `core-ui-testing` depends on core: `test-dependencies@jvm` takes `$compose.uiTest`
  and the desktop renderer directly.
- As built, the brushes: measured and left. A probe for the run (taken out again) timed the figure's whole draw
  on the exercise page, the debug build on `amper-37`, 240 frames a turn, with its gradients and then with flat
  fills in their place: 14 gradients a frame, and five turns each way averaged 0.68 ms a frame with them and
  0.56 ms without. So every gradient the figure makes costs about 0.1 ms of a 16.7 ms frame between them, and a
  cache could save only part of that: a limb's gradient turns with the limb and its colours follow its angle to
  the light, so one brush can't serve two frames unless each limb's path is carried into the brush's own space
  and back, twice a limb a frame, with the shading no longer the same to the pixel. The props' radial gradients
  (`BodyProps`) were not timed apart; they are fewer. Not measured on a real phone. In
  [backlog.md](../backlog.md)'s "Left out on purpose".

**4. The workout at rest** (done: the lanes still, the status a second, the ring's cache kept) · S
- `WorkoutLanes` keeps its clock running paused, a frame every vsync for as long as the pause lasts (the
  baseline: 3,603 frames in a minute paused, as many as running); `SetupLanes` stops. Pass it `paused`. The
  summary was in the audit's finding too, and draws nothing once settled.
- `WorkoutSession` makes the notification's `status()` (a walk of the course and an outline) at every 100 ms
  tick while the workout is kept: make it once a shown second, as the screen's state is (`shownKey`).
- `WorkoutActions` is new at each composition, so nothing handed it skips; `ProgressRing` makes a new
  `RingColors` at each, so its draw cache (strokes, dash effect, shader paint) is rebuilt with every
  recomposition. Remember both.
- Done when: paused no frame is drawn once the pause has settled ("Tabata paused" near nothing, "Summary"
  still at nothing), a test counts `status()` once a second and the ring's cache built once across a
  run of ticks.

- As built, the lanes: `WorkoutLanes` takes `paused` and holds its clock as `SetupLanes` does, passed
  `!state.running`, so the summary takes no frame callback either. On `amper-37`'s debug build, "Tabata paused"
  went from 3,603 frames a minute to 3,527: the breathing "Tap anywhere to resume" (`TapHint`'s infinite
  transition) asks for every frame too. A throwaway build with the breath off drew 0 frames in the paused minute,
  so the lanes are still and what is left is the breath alone, a layer's alpha a frame, kept by the user's
  decision (2026-12-01): it is how a pause is noticed. No JVM test holds the lanes: one that
  handed the UI test an `InfiniteAnimationPolicy` to count by saw no frame even while running. Why was not found
  out (the harness's own policy taking its place is the guess), so another way to count may yet work.
- As built, the status: `WorkoutSession` works out the notification's `status()` only when the run's `shownKey`
  turns, as the screen's state does. `WorkoutSessionTest` counts it by the flows it reads over 3.1 s of a
  minute's work with no cue: 31 at 31 ticks before, 6 after (the clock's seconds and the half-seconds the time run
  and worked round at).
- As built, the ring: its cache was built anew each second, not by `RingColors` alone. A probe (taken out again)
  over ten shown seconds of the workout screen counted 10 compositions of `ProgressRing` and 10 cache builds;
  `RingColors` remembered alone still 10 and 10, since `RingReadout` handed it a new `{ laps }` lambda each state.
  The readout now hands one provider for its life (`rememberRingLaps`, read where the ring draws), and the
  colours are remembered by the workout's palette: 0 and 0. `RingLapsTest` holds the one provider and that it
  reads the latest laps. `WorkoutActions` is one value for the screen's life (`rememberWorkoutActions`, in a file
  of its own), calling the latest composition's, so End still reads whether the workout runs as it is pressed.
  Lift's EMOM and density ring (`TimedBlockScaffold`) were not looked at: ticket 5's page.

### Week 2 — The ticks, the screen off, the main thread

**5. Lift's session page follows the second, not the tick** (done) · S
- `SessionFoot` (`heart = clocks().restHeart`), `SessionTiles` and the title bar's actions read `clocks()` in
  composition, and the hold's state keeps a `progress` its countdown never reads (rest, EMOM and density strip
  theirs), so the page and the Log sheet follow the timers' 250 ms ticks for text that changes once a second.
- Read what moves in the draw phase or behind `derivedStateOf`, as `SessionLayout`'s rest already does, and
  strip the hold's `progress`.
- Done when: a test with a rest running counts the page's and the Log sheet's recompositions at one a second,
  not four.

- As built: the tiles read the clocks without their timers (`SessionClocks.untimed`), and the foot's rest heart,
  the title bar's badge and the timer pages' (`rememberLiveHeart`) what they show, each through a computed state
  under structural equality, as the rest's band already did; the Log sheet's hold too. `HoldState` has no
  `progress` now, which nothing read, so a hold is the same from one tick of its second to the next. A probe (taken
  out again) counted how often each part ran over 40 ticks, ten seconds of a rest, with the Log sheet up: the tiles,
  the foot and the title bar's actions 40 times each before, 10, 10 and 0 after; the sheet's body 0 both ways with
  no hold running (with one, it followed every tick by the hold's `progress`, read, not counted). Not a frame
  count: the page draws every frame while a rest's bar moves, before and after, so the gain is the composition
  skipped, which an emulator's frame times blur. `SessionTicksTest` holds it with Compose's `CompositionObserver`
  over the screen's composition and the sheet's under it: over ticks within a second the ticking clocks
  invalidate no scope; it fails on the code before, at the page. Not shown: that the observer reaches the sheet's
  own window, so its half with the sheet up may hold nothing, and a hold running in it was not tested. A count
  of scopes recomposed couldn't be the test: the observer enters a scope whose computed state turned out the same,
  reads it again and leaves without running its body, which it reports like a run.

**6. The screen's state rests with the screen off** (done, but for two lock-screen steps the emulator hides) · XS
- `WorkoutViewModel.state` and `progress` and `SessionViewModel.clocks` are `SharingStarted.Eagerly`, so the
  screen's mapping runs with the phone locked. The session and the timers must keep ticking (the service reads
  `WorkoutSession` and `SessionTimers`, not the ViewModels); the mapping need not.
- Done when: with no collector the mapping doesn't run (a test), the workout and Lift's timers off screen
  behave as before (`journeys/start-workout.xml`'s screen-off steps and `lift-emom-screen-off.xml` on a
  device), and the ten-minute screen-off workout's CPU time is written down before and after.

- As built: the three flows are shared `WhileShown` (`core-platform`'s
  `Sharing.kt`: while collected and 5 s after), so `clocks` unwatched lets the session's `ticks` stop too. A test in
  each ViewModel's holds that with no collector the state stays as it was and catches up once collected; both fail
  with `WhileShown` made `Eagerly`. The process's CPU over ten minutes of Long efforts with the screen off (`/proc`,
  the debug build on `amper-37`, one run each): 7.0 s before (6.1 user, 0.9 system), 6.5 s after (5.9, 0.6). Small,
  and its two-minute samples overlap (1.2 to 1.6 s before, 1.2 to 1.5 s after), so it is no more than a hint.
  `lift-emom-screen-off.xml` passes there (the beeps by the audio's logcat lines, not heard; its unlock not run, the
  emulator having no keyguard). `start-workout.xml` passes but for two steps, after a cold restart of the emulator and
  with a swipe lock: unlocked, the clock is current; swiped away in Recents, no notification is left and the app
  opens on Today; its fresh install was not run. The two are the lock screen's showing the notification, which it
  doesn't, and so Pause there: System UI reads `hideSilentNotificationsOnLockscreen=true` and the workout's channel
  is low importance. The build before ticket 6 shows none there either.

**7. Import and a sensor's sync off the main thread** (done; a sync's reduction untested) · S
- `SettingsViewModel.confirmImport` reaches both repositories' `importAll`, which build and JSON-encode every
  entry, class (up to 17,280 samples each), session and set on the caller's thread before the writer takes
  them; only the file's read is off it.
- From `ClassSensorViewModel` nothing on a Verity Sense sync's path moves thread, so the accelerometer's
  magnitudes, `classSamples` and `encodeSamples` run on Main: roughly 50 to 300 ms for a class of an hour or
  two.
- Move the mapping and the encoding to a background dispatcher that is injected, so tests own it.
- Done when: a test that fails any work on its main dispatcher beyond the launch passes for both, and an
  import of a large made-up backup (a year of days, fifty classes) is timed before and after on the phone.

- As built: both `importAll`s and `keepClass` make and encode their rows inside the writer's block, so on the storage
  scope, in the order of the writes; the recorders reduce a class (`classSamples`, the magnitudes) on a dispatcher
  `PolarClassSensor` takes (`Dispatchers.Default`). Tests hand each a list that counts its reads (`CountingList`,
  core-testing) from an unconfined caller, with the writer on the test's scheduler: nothing is read until that runs.
  Each fails on the code before. Not tested: the recorders' reduction (the SDK's `PolarBleApi` is not an interface to
  stand in for), nor run on a sensor; and nothing holds the few reads left on the caller, a sync's look for one heart
  rate read. Timed on `amper-37`, not the phone, debug build: a probe in a copy of the app under its own id (taken out
  again) imported a 7.2 MB file by `DataImporter` from the main thread (365 workouts, 365 sessions of 20 sets, 50
  classes, one of 17,280 samples) on a fresh install. The main thread's longest stall, three runs each: 107, 109 and
  109 ms before; 20, 19 and 20 ms after. The import itself took 846 to 857 ms before and 832 to 855 ms after.

**8. The widget's receiver always finishes** (done) · XS
- `WeekWidgetReceiver` calls `result.finish()` after `WidgetDayAlarm.arm`, not in a `finally`, so a throw
  before it holds the broadcast to its deadline.
- Done when: `finish()` is in a `finally` (the alarm still armed when the draw fails), with a test if the
  receiver can be driven from one, else read and run on the emulator through the day's turn
  (`journeys/widget.xml`).

- As built: `finish()` is in a `finally` round the draw and the alarm's `arm`; the draw's failure was already caught
  and logged before the alarm is set, so the alarm is armed either way. Read rather than tested (`goAsync` has no
  host in `androidApp`, which has no tests). Run on `amper-37` through the day's turn, the clock jumped past midnight
  with the app's process up and its widget placed: the alarm fired, its broadcast finished 29 ms after its dispatch
  and the next was armed for the midnight after, nothing logged. Not run: the draw failing, the `finally` by a throw,
  a cold process, nor `journeys/widget.xml`, which has no day's turn and begins with a fresh install. No before was
  taken: nothing differs where nothing throws.

--- *Cut line* ---

### Below the cut line (days 9 and 10)

**9. What the graphics sprint's device check saw in passing** (done, not run on a device) · S
- At a font scale of 2 Train's pillar picker cuts its names short ("Stren…", "Condi…"): let it wrap, shrink or
  stack under large text.
- Strength's card wraps "Resume session" onto two lines beside "Start day 1".
- A free session left open for days reads its time as minutes ("12085:14"): hours past an hour, and decide
  whether a session that old should still be offered.
- Today offers "Resume session" under the program's day while the session open is a free one: say what is
  open, or resume the program's day only when that is the session.
- On a day done with nothing more due, "Done for today" and "Nothing more due" wear the same plate one over the
  other: the second goes without.
- Done when: each is fixed with its screen test or acceptance step, in light, dark and large text.

- As built: the pillars stack one under another where a name wouldn't fit across (`segmentsFit`, by the words measured
  rather than by the font scale: "Conditioning" was cut at 1.35 too). Strength's pair is Resume session over Start
  day N, each the card's width. A session's time (the session's tiles, its summary and share, Lately, the Log's and
  Today's rows) reads in hours past one (`formatElapsed`). Today and the Log resume an open session that is none of
  the program's as itself, "Lift session", with no day of the program on it, and planned program days keep their
  numbers. "Nothing more due" wears a plate only where no done card stands over it. Decided: a session days old is
  still offered, since its sets are reached no other way; nothing ends it or hides it. Each fix has a test that fails
  without it; of a session's time only Today's row and `formatElapsed` itself do, not the tiles, the summary, the
  share, Lately or the Log. Looked at as previews in light, dark and at a font scale of 2, not on the emulator or a phone.

## Baseline

2026-11-30, the debug build on `amper-37` (API 37, the phone size, 60 Hz), a minute a stretch, by
`tools/perf_frames.sh`. An emulator draws through the host's GPU, so the times say little and nothing here is
janky; what the table shows is how many frames each stretch asks for. A minute at 60 Hz is 3,600.

| Stretch | Frames | Janky | p50 | p90 | p99 | Ticket it should move |
|---|---|---|---|---|---|---|
| Tabata running | 3,594 | 0.17% | 19 ms | 21 ms | 25 ms | 4 (the ring's cache, the status a second): times, not frames |
| Tabata paused | 3,603 | 0% | 19 ms | 21 ms | 23 ms | 4: frames to near nothing |
| Summary, settled | 0 | – | – | – | – | none: holds at nothing |
| Lift session, a rest running | 3,604 | 0% | 21 ms | 22 ms | 24 ms | 5 (recompositions, by test); 3 (the card's figure): times |
| EMOM | 3,602 | 0% | 20 ms | 22 ms | 26 ms | 3: times |
| Exercise page, the figure playing | 4,433 | 0% | 17 ms | 18 ms | 19 ms | 3: times |
| Today, scrolled up and down | 3,607 | 0% | 17 ms | 18 ms | 19 ms | none expected |
| Today, left alone (30 s) | 515 | 0% | 17 ms | 18 ms | 20 ms | none: the lanes stop once idle |

The exercise page is a sheet, a window of its own over the page behind, and both windows' frames are counted,
which is how a minute holds more than 3,600. Every running stretch draws every frame, as a clock and a moving
figure must; so on this device tickets 3 and 5 can show only in frame times, which an emulator blurs, and in
their tests' counts. A phone on the release build is where their numbers are worth taking.

## Explicitly not this sprint

- **Features.** Nothing new on screen but ticket 9's fixes.
- **Room or export schema changes.**
- **A benchmark harness in CI.** The toolchain has none; the numbers here are taken by hand and written down.
- **The heart rate on real sensors, round tags, and the rest of the unscheduled work**: [backlog.md](../backlog.md).
- **Tagging a release.** Only on the user's request ([release.md](../release.md)).

## Suggested order and calendar

| Day | Tickets |
|---|---|
| 1 | 1 the baseline and the findings checked |
| 2 | 2 one shader a source on Android |
| 3–4 | 3 the figure's brushes and its cache key |
| 5 | 4 the workout at rest |
| 6 | 5 Lift's session page |
| 7 | 6 the mapping with the screen off; 8 the widget's receiver |
| 8 | 7 import and the sync off the main thread |
| 9–10 | 9 the five things seen in passing; the stretches measured again, whole |

Ticket 1 is first because every later one is judged by it. 2 to 4 are the frame, taken while the draw phase is
fresh; 5 and 6 are the ticks; 7 and 8 stand alone and can move anywhere after 1.

## Risks

- **A fix that changes how something looks.** The figure's brushes built once must shade as they did.
  - Mitigation: `PreviewRenderTest`'s PNGs compared before and after for tickets 3 and 4, in light and dark.
- **A shared shader drawing another's uniforms** (ticket 2).
  - Mitigation: the test with two rings at once; if Android offers nothing safe to keep, the ticket ends as a
    written finding and the backlog's line says why.
- **The mapping stopped, and something off screen was leaning on it** (ticket 6).
  - Mitigation: grep every reader of the three flows first; the screen-off journeys on a device before the
    ticket is called done.
- **Numbers from an emulator read as truth.**
  - Mitigation: every table says its device and build; a real phone on the release build wherever one is on
    USB, and the claim made is only the difference.
- **Nothing measurable moves.** The audit said none of this is felt.
  - Mitigation: that is a result. The ticket still lands if the work it removes is counted by a test; it is
    dropped if it buys nothing and costs clarity.

## Verification of the sprint as a whole

1. `./kotlin check lint detekt`, `./kotlin test -p jvm -p android`, `./kotlin build`,
   `python3 tools/check_module_rules.py` and `python3 tools/check_ios_shards.py` are green on `main`.
2. The seven stretches measured again on the baseline's device and build, the two tables side by side here.
3. `journeys/start-workout.xml`, `lift-emom-screen-off.xml`, `widget.xml` and `backup.xml` pass on a device.
4. Every finding is either fixed here or written back into [backlog.md](../backlog.md) with what was learned
   (the audit's section moved from there into these tickets when the sprint was planned).

### Measured again, 2026-12-03

The baseline's stretches on the same device and build type (`amper-37`, the debug build, the phone size), the
sprint's tickets all in, by `tools/perf_frames.sh`, a minute each but Today left alone.

| Stretch | Frames before → after | Janky | p50 | p90 | p99 |
|---|---|---|---|---|---|
| Tabata running | 3,594 → 3,604 | 0.03% | 21 ms | 23 ms | 27 ms |
| Tabata paused | 3,603 → 3,531 | 1.05% | 17 ms | 18 ms | 19 ms |
| Summary, settled | 0 → 0 | – | – | – | – |
| Lift session, a rest running | 3,604 → 3,604 | 0% | 17 ms | 18 ms | 19 ms |
| EMOM | 3,602 → 3,545 | 0.06% | 22 ms | 24 ms | 28 ms |
| Exercise page, the figure playing (from the library) | 4,433 → 4,205 | 0.05% | 22 ms | 25 ms | 28 ms |
| Today, scrolled up and down | 3,607 → 3,563 | 0.06% | 23 ms | 28 ms | 32 ms |
| Today, left alone (30 s) | 515 → 590, and 0 once settled | 0% | 17 ms | 19 ms | 19 ms |

The frame counts hold where the tickets said they would: paused is still a frame a vsync, the pause hint's breath
kept by decision (ticket 4), and the summary settles at nothing. Elsewhere times moved a few milliseconds either
way, which on an emulator drawing through the host's GPU says little. Neither Today row compares like with like:
the page held other cards than on the baseline's day (the goal met, a session to resume, the First week card),
and scrolling's p99 went from 19 to 32 ms, which wants measuring again on a page like the baseline's. "Left
alone" was first taken 5 seconds after the tab was opened, the lanes still running down; taken again after 30
seconds' settling it drew no frame at all in the 30. The exercise page opened over a session in
progress drew 7,090 frames, the session's own figure moving behind the sheet, so the row above is the page opened
from the library (where the baseline's was opened from is not written down). Still for a phone on the
release build: tickets 3's and 5's times.
