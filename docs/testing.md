# Testing

How interval is tested, what runs where, and what the Kotlin Toolchain (0.13) can't do yet. The
strategy follows Android's `testing-setup` skill (`android skills add testing-setup`), adapted to a
Compose Multiplatform project with no Gradle.

```mermaid
flowchart TD
    subgraph Pyramid ["Testing Pyramid & Execution Targets"]
        E2E["Journeys (journeys/*.xml)<br/>• Real Android emulator (amper-37) via android-CLI"]
        Acceptance["Acceptance specs (apps/app/ and lift/lift-nav/ test@jvm/acceptance)<br/>• A journey per spec, through the drivers, on the JVM in CI"]
        AppFlows["Integration & App Flows (apps/app/test@jvm, lift/lift-nav/test@jvm)<br/>• AppContent(testKoin), liftAppTest, full back stack"]
        ScreenUI["Compose UI Screen Tests (<feature>/test@jvm)<br/>• runUiTest(Window.Phone), setThemedContent, Skiko offscreen"]
        Storage["Real Storage & Migration Tests (*-data/test@jvm)<br/>• Temp SQLite Room DB, schema migrations (AppMigrationTest, LiftMigrationTest)"]
        UnitTests["Logic & ViewModels (<module>/test)<br/>• kotlin.test, MainDispatcherTest, fake DAOs / repositories<br/>• Runs on JVM, Android local, and iOS Simulator"]
    end
```

## What runs where

A test lives in the module of what it tests, so `./kotlin test -m <module> -p jvm` runs just that module's.

| Layer | Where | Runs on | Framework |
|---|---|---|---|
| Logic and ViewModels | `<module>/test/` (`interval-domain`, `lift-domain`, a feature's) | JVM, Android (local JVM), iOS simulator | `kotlin.test`, `kotlinx-coroutines-test` |
| Compose behavior (one screen) | `<feature>/test@jvm/<feature>/XScreenTest.kt` | Desktop JVM | `runDesktopComposeUiTest` |
| Lift's flows (its pages end to end) | `lift/lift-nav/test@jvm/` (`liftAppTest`) | Desktop JVM | Lift's real entries over fake DI |
| Navigation (whole app) | `apps/app/test@jvm/AppNavigationTest.kt`, `LiftFlowTest.kt` | Desktop JVM | `AppContent` over fake DI |
| DI graph verification | `apps/app/test@jvm/di/VerifyAppModulesTest.kt` | Desktop JVM | Koin `verify()` |
| Acceptance (a journey's spec) | `apps/app/test@jvm/acceptance/`, `lift/lift-nav/test@jvm/acceptance/` | Desktop JVM | `IntervalAcceptanceDriver`, `LiftAcceptanceDriver` |
| End to end, on a device | `journeys/*.xml` | Android emulator, run by an agent | `android` CLI journeys |

**Compose UI tests go in `test@jvm/`, never `test/`.** Common `test/` also runs as Android local
tests, which have no Robolectric here, so `runComposeUiTest` would fail there. The desktop JVM runs
the same common UI code.

## Commands

```sh
./kotlin test -m lift-domain -p jvm --include-classes 'dev.justinsmith.lift.domain.DensityTest'
                                             # One class, the loop while iterating (about 12 s, mostly startup);
                                             # `*` and `?` wildcards match across packages, `--include-test` one method
./kotlin test -m interval-history -p jvm     # One feature's logic and screen tests
./kotlin test -m lift-domain -p jvm          # A pure domain's, in seconds
./kotlin test -m lift-nav -p jvm             # Lift's flows
./kotlin test -m app -p jvm                  # The app's navigation and container
./kotlin test -m app -p jvm --include-classes '*TodayAcceptanceTest'   # One journey's spec
./kotlin test -p jvm --exclude-classes '*AcceptanceTest'   # Everything on the JVM but the specs, the slow half
./kotlin test -p jvm                         # Logic + Compose UI + navigation + acceptance: before a commit
./kotlin test -p android -m <module>         # Common tests as Android local tests; only for a change under
                                             # `src@android/`, since CI runs them all on every push
./kotlin test -p iosSimulatorArm64           # Common tests in the iOS simulator (macOS)
./kotlin check lint detekt                   # ktlint + detekt
./kotlin check                               # Every check, but slow: see below
./kotlin build                               # Full build incl. the iOS link; catches opt-in leaks
```

**Run only what the change can break, and widen as the work settles.** While iterating, the class under
work with `--include-classes` (a module's tests recompile and run in seconds; the toolchain reruns only the
modules whose inputs changed, so `-m` costs nothing it needn't). Before a commit, `-m` each module touched and
each that depends on one (`./kotlin show dependencies -m <module>` lists what it pulls in; the reverse is the
layering in CLAUDE.md: a feature's change touches `app`, a domain's its side), then `./kotlin check lint detekt`.
Once, when the piece of work is done: `./kotlin test -p jvm` whole, `./kotlin test -p iosSimulatorArm64 -m <module>`
for the modules whose common or `src@ios/` code changed, and `./kotlin build`. Not in the loop: `-p android`
(every common test again on a second JVM; CI runs it on every push, so only a change under `src@android/`
needs it locally, `-m` that module) and `./kotlin build` (links iOS for minutes). A filter that leaves a module
with no test fails the run ("no tests were discovered", exit code 2), so pair `--include-classes` with the `-m`
of the module that holds the class. A bare `./kotlin check` takes 15 minutes or more: its
`tests` check has no platform option and tests iOS in both variants, and the Release links (full
optimization, no cache) take about 12 minutes each, all at once. `./kotlin test` tests Debug only, as CI does.

CI (`.github/workflows/ci.yml`) runs the JVM and Android tests on Linux and the iOS tests on macOS, with
lint and detekt in a job of their own. It runs on pushes to `main`, `v*` tags and pull requests, skipping
changes that touch only Markdown, `docs/` or `journeys/`, and every night on `main`. Run it on any bookmark
with `gh workflow run CI --ref <bookmark>`.

Linking an iOS test binary takes minutes on a CI runner, so the iOS tests are tiered. Each line of
`tools/ios-test-shards.txt` is a shard, one job, two modules linked at a time: one `test -p iosSimulatorArm64`
links every module's test binary at once (about 16 GB), more than the runner's 7 GB.
- **Every push** runs the first line, the quick shard: `core-time`, `core-platform`, `interval-domain` and `lift-domain`,
  which link without Compose. The JVM and Android jobs run every module's common tests anyway.
- **Every shard** runs nightly, on `v*` tags, on a manual run, and on a push that changes iOS code
  (`src@ios/`), the build (`module.yaml`, `project.yaml`, `templates/`, `libs.versions.toml`, the `kotlin`
  wrapper), the shard file or the workflow. The `plan` job decides with `tools/ios_test_plan.py`
  (`--self-test` checks its rules).

A nightly that fails or is cancelled is run once more by itself (`.github/workflows/nightly-retry.yml`): GitHub
sometimes finds no macOS runner for a job and cancels it. Red after its second attempt, it is worth reading.

A new module with tests goes on one of the shard lines, grouped by the part of the tree its modules
compile, or `tools/check_ios_shards.py` fails the run. `main` requires the `CI` job (the ruleset "main: CI
must pass"), which passes only when every other job did (`tools/ci_gate.py`, which also takes the id of any
finished run): a job GitHub found no runner for counts as not passed, so rerun it. Admins bypass the ruleset, so a
direct push still lands.
A failure attaches the detekt reports, the Linux JUnit XML or the iOS shard's toolchain logs to the run.
The UI tests render offscreen with Skiko and need no display, including on the Linux runner.

## Test infrastructure

The toolchain shares no test sources between modules, so what tests share lives in ordinary library
modules that a module lists under `test-dependencies` (the `tested-lib` template adds `core-testing`,
`compose-lib` `core-ui-testing` as well; a module adds its side's). A data module's tests may depend on its side's `*-testing` module even though
that depends on the data module.

- **`core-testing`** (common, every platform; no Compose, nor has either side's testing module, so the tests of
  the domains, `core-time`, `core-platform`, the `*-api` and the data modules link none, which
  `check_module_rules.py` holds):
  - `MainDispatcherTest`: the base class for a ViewModel's test, which stands in a test dispatcher
    for `Dispatchers.Main` (unconfined unless the test passes another).
  - `FixedTimestampFormatter`: time-zone free; `date()` is `"day N"`, `monthTitle()` `"M/YYYY"`.
  - `FakeAppInfo`, `RecordingSharer`, `RecordingHealthStore`, `RecordingFileOpener`, `SequentialIds` (`IdGenerator`), and the tests' calendar: `TODAY` (Thursday 15 October 2026), `noonOf`,
    `DAY_MILLIS`.
  - `fakeCorePlatformModule(...)` stands in for core's `corePlatformModule`: a wall clock, `IdGenerator`, the fixed
    formatter, `FakeAppInfo`, a sharer and `RecordingHealthStore`, for `testKoin` and `liftTestKoin` alike.
- **`core-ui-testing`** is the Compose UI harness, a module of its own that `compose-lib` adds to a module's
  tests, all of it in `src@jvm/`. **`core/core-ui-testing/src@jvm/ui/UiTestHarness.kt`**:
  - `runUiTest(Window.Phone | PhoneSideways | Tablet | TabletPortrait | Desktop)`: sized windows that match the previews. The
    window size drives the same layout decisions as on a device (bar vs rail, Settings as a
    supporting pane).
  - `setThemedContent { }`: content inside `IntervalTheme`, light (`dark = true` for dark).
  - `waitForText`, `scrollToText`: for whole-app tests, whose ViewModels emit on Swing's thread.
- **`core/core-ui-testing/src@jvm/ui/RecordingHaptics.kt`**: `RecordingHaptics` records what a screen performs through
  `LocalHapticFeedback`, provided by `WithHaptics(haptics) { … }` round the content under test.
- **`core/core-ui-testing/src@jvm/ui/MainThreadInput.kt`**: input on the app's main thread, Swing's.
  - `performClick`: Compose's, made on the main thread. Every test over `appTest` or `liftAppTest` imports
    `dev.justinsmith.interval.ui.performClick` rather than `androidx.compose.ui.test.performClick` (the
    whole of `apps/app/test@jvm/` and `lift/lift-nav/test@jvm/` does), so a tap never runs beside the app's
    timers. Why: driver rule 5, below.
  - `onMainThread { }`: anything else a test hands the app directly, such as a back gesture driven step by
    step through `app.backInput`. The fixtures' `back()` already goes in through it. Never wait inside it.
  - `StateRestoration`: saves and restores `rememberSaveable` state. Use it instead of
    `StateRestorationTester`, which throws `NotImplementedError` on desktop.
  - It exports `$compose.uiTest` and carries Skiko's natives (`$compose.desktop.currentOs`, see KTC-5525)
    and `kotlinx-coroutines-swing` (`Dispatchers.Main` for `viewModelScope` when real routes are composed).
- **`interval-testing`** (`dev.justinsmith.interval.fakes`):
  - `FakeStorage`: an `InMemoryDataStore` plus `FakeHistoryDao`, `FakePresetDao`, `FakePlannedDao` and `FakeSportLogDao` (alongside narrow `InMemorySettingsStore` and `InMemoryPresetStore` fakes for isolated ViewModel tests). Its
    `repository()` runs writes unconfined over fakes that never suspend, so a write has landed by the
    time the call returns. Two repositories over one `FakeStorage` are the app before and after a
    restart. That hides code that reads repository state back right after writing it, which in the
    app lands later, on `Dispatchers.IO`: test such code with `repository(scope = deferredStorageScope())`,
    whose writes wait for the test's scheduler (`runCurrent()`/`advanceUntilIdle()`). Not
    `backgroundScope`: `advanceUntilIdle` leaves background work waiting.
  - `RecordingCuePlayer`: records beeps, `Speech` lines and haptics. `RecordingBackgroundWorkout`: what the
    platform was told to keep. `RecordingPlanReminders`: every set of reminders the platform was handed,
    `pending` the latest.
  - `fakePlatformModule(...)` binds the player, background workout and reminders for Koin;
    `fakeStorageModule(...)` binds a `FakeStorage` in place of the real `storageModule`.
  - `tabataPreset`, `hiitPreset`, `hangboardPreset`: the built-ins tests lean on, found by name.
- **`lift-testing`** (`dev.justinsmith.lift.fakes`): `FakeLiftStorage` over the six fake DAOs (plus `InMemoryGearStore`), with
  `repository()` and `finished(...)`; `FakeIntervalActivity`; `RecordingBeeper`, `RecordingVoice`, `RecordingKeepAlive` and `LiftTestClock` (moving the wall clock and the timers' monotonic time together); `fakeLiftPlatformModule`,
  `fakeLiftStorageModule`; `liftTestKoin(...)`, Lift's part of the container over them.
- **`testKoin(...)`** (`apps/app/test/fakes/TestKoin.kt`): the app's real container over the fakes of both
  sides, with the `WallClock` fixed at `now` (or following `clock`), and a workout counting `timeSource`
  (real time, unless a test passes a `TestTimeSource`).

  Never load the real platform or storage module in a test: on the JVM they write to the user's
  app-data directory and play sound.
- **Real storage** is tested in `interval/interval-data/test@jvm/data/StorageTest.kt`: the repository over a DataStore
  and a Room database in a temp directory, with writes on `Dispatchers.IO`, including a restart, and
  `AppMigrationTest` opens databases left at an earlier version; Lift's are in `lift/lift-data/test@jvm/data/`
  (`LiftRoomTest`, and `LiftMigrationTest` over its `schemas/`).
  `AppKoinStorageTest` (`apps/app/test@jvm/data/`) wires the real `storageModule` and rebuilds the container
  straight after closing it, as Android does when the Activity reopens in the same process. All are
  JVM-only because Room's Android in-memory builder needs a `Context`, and common tests also run as
  Android local tests without Robolectric.
- **`AppContent(koin, ..., offerSetup)`** (`apps/app/src/App.kt`) is `App()` with its container passed in (`offerSetup` defaults to `false`, while `App()` passes `true`). `App()` stays
  parameterless for the entry points.
- **`appTest(window, storage, lift, now, timeout, firstRun) { app -> }`** (`apps/app/test@jvm/AppHarness.kt`) composes
  `AppContent` over `testKoin`: real ViewModels, repository and navigation over fake platform services (`firstRun = true` opts into the first-run `Set up` check).
  It is the one whole-app host, used by `AppNavigationTest`, `LiftFlowTest` and the acceptance specs. Its
  `AppFixture` holds the container and `repository`, both sides' fake storage, the wall `clock`,
  `advance(duration)` for a running workout's time (which otherwise stands still), `files` (`RecordingFileOpener`), `shortcut`, and `back()` (or
  `backInput`, for a gesture step by step), the system back gesture. Two runs over one `storage` are the
  app before and after a restart.
- **`liftAppTest(...)`** (`lift/lift-nav/test@jvm/ui/LiftUiTestHarness.kt`) hosts Lift's pages on a back stack of
  their own through the same `liftEntries` the app composes, over `liftTestKoin`; its fixture holds the
  storage, the clock, the beeps and `back()`, the system back gesture.

## Writing UI tests

- Drive the stateless `XScreen(state, callbacks)` with a fixed state and callbacks that record
  calls, in the feature's `test@jvm/`. Use `liftAppTest` or `AppContent` only for flows and navigation.
- Match on semantics first: text, `contentDescription`, `hasClickAction()`, `isDialog()`. Add a
  `testTag` only when an element would otherwise take more than three matchers. App code needs none so
  far; a test may still tag the boxes it draws itself.
- Assert the English text literally ("Next: rest 0:15"), not through `getString`: an expectation read
  from the same key can't catch a screen showing the wrong one. This is where the words are tested;
  common ViewModel tests assert typed state and never load a resource (Android local tests can't).
- Section titles are headings for screen readers: `GroupLabel`, the title bar, a dialog's title, and the
  titles a sheet, a summary or a page draws itself (`Modifier.semantics { heading() }`). Assert one with
  `isHeading()` (`interval/interval-ui/test@jvm/ui/HeadingsTest.kt`), so a title that loses its semantics fails a test.
- Use `androidx.compose.ui.test.v2.*`, because the v1 `runComposeUiTest` is deprecated and
  `allWarningsAsErrors` rejects it. Opt in per file with `@file:OptIn(ExperimentalTestApi::class)`,
  never module-wide.

### Screen Test Pattern Example

```kotlin
@file:OptIn(ExperimentalTestApi::class)

package dev.justinsmith.interval.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.justinsmith.interval.ui.Window
import dev.justinsmith.interval.ui.runUiTest
import dev.justinsmith.interval.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsScreenTest {
    @Test
    fun togglingCueInvokesCallback() = runUiTest(Window.Phone) {
        var toggled = false
        setThemedContent {
            SettingsScreen(
                state = SettingsUiState(/* test fixtures */),
                onToggleCues = { toggled = true },
            )
        }

        onNodeWithText("Sound cues").performClick()
        assertEquals(true, toggled)
    }
}
```

### Visual Debugging (Desktop Screen Capture)

`PreviewAccessibilityTest` (`apps/app/test@jvm/`) walks every screen's `@Preview` at the usual text and at twice it,
and fails on a control that says nothing to a screen reader or is drawn under 48 dp (a week's day may be 40 wide).

Every stateless screen has a `@Preview` at the foot of its file, and `PreviewRenderTest` (`apps/app/test@jvm/`)
draws them to PNGs off-screen, so a layout can be looked at without the IDE, a window or a device:

```sh
./kotlin test -m app -p jvm --include-classes '*PreviewRenderTest' --jvm-args='-Dpreviews=HistoryScreen'
```

It does nothing unless `-Dpreviews` is set (part of a preview function's name, several with commas, or `all`), so it is no part of
the ordinary run. `-Dpreviews.window=Tablet` (any harness `Window`, or `all`), `-Dpreviews.dark=true`,
`-Dpreviews.fontScale=2`, `-Dpreviews.height=2600` (a taller window, to see below the fold),
`-Dpreviews.scale=2` (twice the pixels, to look at an edge or a hairline) and
`-Dpreviews.out=<dir>` (default `build/previews/`) choose the rest. It finds a preview by its shape, not its
annotation, which the class file doesn't keep: a top-level composable of no parameters whose name ends in
`Preview`. A new state worth looking at is a new preview, not a new test.

For what a preview can't show (a sheet a tap opens, a step in a flow), capture from inside a test, since UI
tests draw off-screen via Skiko on the JVM:

```kotlin
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import org.jetbrains.skia.Image
import java.io.File

// Inside runUiTest:
val image = onRoot().captureToImage()
val bytes = Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData()?.bytes
File("/tmp/screen-test-output.png").writeBytes(bytes!!)
```
*(Remove throwaway capture code before committing)*.

### Database & Migration Tests

When Room entities change or migrations are added:
- Run `interval-data` tests: `./kotlin test -m interval-data -p jvm`
- Run `lift-data` tests: `./kotlin test -m lift-data -p jvm`
- Room schema exports are stored in `interval/interval-data/schemas/` and `lift/lift-data/schemas/`.
- `AppMigrationTest` and `LiftMigrationTest` build databases against legacy schema versions, apply migrations, and
  verify that data rows and types are preserved without data loss.

## Acceptance tests (ATDD)

Each journey that needs no device has an executable spec that CI runs: the interval side's in
`apps/app/test@jvm/acceptance/`, Lift's in `lift/lift-nav/test@jvm/acceptance/`. A spec reads like its journey,
one operation per step, so a behavior change updates the spec and the `.xml` together.

**Work outside in.** A user-facing change starts with a failing spec, or a failing step added to one,
saying what a person does and sees. Unit tests in `<module>/test/` then drive the logic. The change is
done when both pass.

```kotlin
@Test
fun `a workout ended before its first round saves nothing`() = acceptanceScenario {
    openTimer()
    setWorkTime("1:00")
    startWorkout()
    seePhase("Get ready")
    skipPhase()
    seeRound("Round 1 of 8")
    askToEnd()
    seeEndDialogSaying("nothing is saved")
    confirmEnd()
    seeTimer()
    nothingIsSaved()
}
```

**The drivers.** `IntervalAcceptanceDriver` (over `appTest`, the whole app) and `LiftAcceptanceDriver`
(over `liftAppTest`) turn each step into Compose semantics. Both build on `AcceptanceSteps`
(`core/core-ui-testing/src@jvm/ui/`): `see`, `seeNo`, `tap`, `tapDescribed` and `scrollTo`. `acceptanceScenario` and
`liftScenario` give a journey `JOURNEY_TIMEOUT` (3 minutes) rather than the 1 minute other UI tests get
(`UI_TEST_TIMEOUT`): a long journey takes seconds locally but once ran past a minute on a busy CI runner.
The specs hold no selectors, and the drivers keep these rules:

1. **One selector per control.** Match the control that is there, never "this, else that". Where a sheet
   or dialog covers a control of the same name, `tap` takes the last one drawn, or the matcher says
   `hasAnyAncestor(isDialog())`.
2. **Every check waits.** The real ViewModels emit on Swing's thread, which the test's idling doesn't
   track. A step that times out fails with what it expected and every text on screen (`“typed”` in
   quotes, `[descriptions]` in brackets), so the failure says what the screen showed instead.
3. **Check outcomes as well as words.** "Nothing is saved" means the repository's history is empty;
   "logged" means the fake storage holds the set (`app.repository`, `app.storage`).
4. **No sleeps.** A workout's time stands still until `app.advance(duration)` moves it. Lift's
   timers follow `app.clock`.
5. **Input goes in on the main thread.** Compose's desktop harness composes on Swing's thread, the app's
   main thread, but dispatches a tap on the thread that asked for it, the test's, where what the tap calls
   runs beside the view models and the timers: a workout's tick that read the workout as a skip began
   put the old interval back, and the skip was lost. So `tap`, like every whole-app test, clicks with
   core-ui-testing's `performClick`, which goes in through `onMainThread`, and so does anything else a test
   hands the app directly (the fixtures' `back()`). Typing and scrolling are semantics actions, which the
   harness runs there itself. Waiting stays outside it.
6. **Domain words.** An operation is named for what a person does (`endWorkoutAfterFirstRound()`,
   `addARepTo(set)`). A spec may `see` or `tap` the words its journey quotes; anything that needs a
   matcher, a content description or more than one step becomes a driver operation.

The specs drive the app on a phone window (`ImportAcceptanceTest` and `SaveFailedAcceptanceTest` cover flows whose
file picker or failing disk has no `.xml` journey). A tablet layout stays in `AppNavigationTest`, and motion is
checked against `mainClock`, outside the drivers.

## Journeys (on-device end to end)

`journeys/*.xml` describe user flows in plain steps, in the format of the `android-cli` skill's
`references/journeys.md`. An agent runs them against the emulator with `android layout`,
`android screen capture` and `adb shell input`, then reports a JSON pass/fail per step. They are
not run in CI, but every journey that needs no device has a spec that is (the last column).

```sh
./kotlin build -m androidApp
android emulator start amper-37
android run --apks=build/tasks/_androidApp_buildAndroidDebug/gradle-project-debug.apk
adb shell pm clear dev.justinsmith.interval      # Most journeys expect a fresh install
```

A fresh install opens on the welcome, once, which ends on Set up: a journey that starts from one taps "Skip to Set
up" and then "Skip for now" first, unless they are what it is about (`welcome.xml`, `setup.xml`). A shortcut never
opens either; they wait for the first open from the icon.

| Journey | Covers | In CI as |
|---|---|---|
| `today.xml` | The app opens on Today: with nothing planned it leads to Set up and to the plan, a preset that fits five minutes starts from "Or pick by time" and so does the flow that fits, with the Timer left alone, a session planned for today is up next and starts from it and once done the day says "Done for today", the followed program's next day is up next with about how long it takes and the picks fold under it to "Something else", a day with nothing planned is a rest day with tomorrow's standing back, and after a very hard session Today says so and starts the program's day easier | `TodayAcceptanceTest` |
| `sport-days.xml` | A class trained away from the app goes on the plan from the add sheet's Sport side and is named under its day on the week; "Log it" on Today counts it toward the week, with Undo; on a class day a flow to do before it leads Today (the wrists before climbing), with the class the step after it and the program's day after that under "If there is time"; the flow done, it is ticked and the class leads until it is logged, when the day is done and the program's day waits for spare time, while a workout planned that day leads over both; a class is logged and removed from its day in History | `SportDaysAcceptanceTest` |
| `welcome.xml` | A fresh install opens on the welcome, once: the opening page, a page each for Today, Train and Log (Back steps a page back, Skip goes on from any), then Set up in its place; Today then carries the First week card, ticked as the week is built, a workout and a flow done and a sport day logged, leading to Set up and to the flows, until it is hidden for good; someone with the app already sees neither | `WelcomeAcceptanceTest` |
| `setup.xml` | A fresh install comes to Set up from the welcome, once (a second open, someone with a program already, and a shortcut all go past both); its answers show the week they come to and build it (the sport on its days, a single-bell program that fits the session on the days between, the bells, the goal), Today then leads with it; the bell alone asks for no days; with no bell the sport's days are planned alone; Skip changes nothing and leaves Today's card offering it; reopened from Settings it shows what stands and builds again without starting the program over | `WeekSetupAcceptanceTest` |
| `train.xml` | Train's pillars: it opens on Strength, Conditioning lists the presets and Mobility the flows under the same title and picker, the bar reopens the pillar last shown, Back returns to Today | `TrainAcceptanceTest` |
| `build-flow.xml` | A flow built on Train's Mobility pillar from the library's moves and one typed in is saved, listed by when it is for, runs on the workout screen and is named in the Log; a shipped flow made yours is refused while it has the same moves and times, and kept beside it once a time changes; a flow deleted comes back with Undo | `BuildFlowAcceptanceTest` |
| `log-past-workout.xml` | A workout done away from the app, or without the Timer, goes into the Log after the fact from its day's sheet, today or a day gone by: "Log a workout" offers a preset, a flow or a sport day, logged in full on that day with Undo, and fills the day on the week; a workout planned that day and still to do (or missed) has "Log it" on its row, which reads Done and leaves Today with nothing more due; the Log's + logs one on any of the last seven days | `LogPastWorkoutAcceptanceTest` |
| `move-plan.xml` | A plan moves to another day, one day at a time: today's from Today's "Not today", a missed one from its day in the Log's "Move", each to a day of the week ahead with the first free one picked and Undo; the day it left reads "Moved to", not missed, and the day it went to has it, its reminder included | `MovePlanAcceptanceTest` |
| `mobility.xml` | A flow opens from Train's Mobility pillar on what is in it and runs on the workout screen move by move, a side at a time, with the Timer left as it was; finished, it counts toward the week as mobility, History names it, and Repeat now runs the flow again | `MobilityAcceptanceTest` |
| `start-workout.xml` | Edit work time via the sheet, start, pause/resume, skip, end with nothing saved | `StartWorkoutAcceptanceTest` |
| `warm-up-cool-down.xml` | Set a warm-up and a cool-down on the Timer, run the workout through both, and save its shape as a preset | `WarmUpCoolDownAcceptanceTest` |
| `sets.xml` | Set two sets of three rounds with a minute between them on the Timer, run through the rest between sets, and verify the notification says the set | `SetsAcceptanceTest` |
| `ladder.xml` | Set a climbing ladder on the Timer, run into the second round, and see its longer clock | `LadderAcceptanceTest` |
| `time-cap.xml` | Make the Timer a five-minute cap, tap rounds and take one back, hear the cap's end with the screen off, and see the rounds on the summary and in the Log | `TimeCapAcceptanceTest` |
| `sequence.xml` | Add a block from the Timer's Sets sheet, shape it and the rest between blocks in the editor, run into the second block (the notification says it), save it as a preset | `SequenceAcceptanceTest` (a seeded preset of two blocks run through; a block added on the Timer and run) |
| `history.xml` | Set a weekly goal from the first run, end after a round, find it in Log and open it, see it on the month, clear the log | `HistoryAcceptanceTest` |
| `plan-lift.xml` | Plan a session on Lift for today, start it from Up next, log a set and finish, find the plan done | `PlanLiftAcceptanceTest` |
| `presets.xml` | On the presets (Train's Conditioning pillar, under the Timer): save the Timer's settings, put a built-in on the Timer and start one from its sheet, edit and delete the saved one, open New preset | `PresetsAcceptanceTest` |
| `settings.xml` | Settings opens from every tab; the plan's goal and reminder show and lead to Plan; toggle a cue, switch to Light and back, settings persist | `SettingsAcceptanceTest` (not Export's share sheet) |
| `health-connect.xml` | Connect Health Connect from Settings, take its weight, finish a workout and find it there, disconnect; the policy from the sheet and from About | `HealthConnectAcceptanceTest` (the store stands connected: the sheet is Health Connect's) |
| `shortcuts.xml` | Long-press the launcher icon for "Start a workout" and "Start a strength session", keeping a running workout and returning from the notification as a single task | `ShortcutsAcceptanceTest` (routing & active workout kept; launcher menu on a device) |
| `widget.xml` | Place the week widget, see the count and goal and the streak, start a workout and a Lift session from it, a running workout kept; resize it | `WeekStandingSourceTest` (the count); the widget itself only on a device |
| `system-back.xml` | System back from Settings or a tab returns to Today, from the Timer to the presets and then Today; during a workout it pauses and asks | `SystemBackAcceptanceTest` |
| `lift-equipment.xml` | A Lift session logging a bell, a band, a hold on one side and bodyweight with weight added, each in its own words, Moved counting only the weighed load, then the summary; a second session, and Strength's balance of the two | `LiftEquipmentAcceptanceTest` |
| `lift-barbell.xml` | A barbell lift: the bar chosen, plates a side, and the set logged with its load | `LiftBarbellAcceptanceTest` |
| `lift-programs.xml` | A program's sheet: what a week of it works and what it leaves out, about how long each day takes; a built-in followed part way made yours in the editor and followed on from its day | `LiftProgramsAcceptanceTest` |
| `lift-plan-changes.xml` | A program's day with a change to its plan: kept for the session, for the program, or in a copy | `LiftPlanChangesAcceptanceTest` |
| `lift-program-day.xml` | A free session takes a day of a program from the sheet under its Next set card and is logged as that day; a day of a program not followed moves none on, the followed program's next day moves it on; a set is logged with fewer reps from its card, the session left by its × and resumed or discarded, and a day finished early | `LiftProgramDayAcceptanceTest` |
| `lift-easier-day.xml` | After a session that felt very hard, the next on the program offers an easier day before its first set, and Today says the day is one to take easier and starts it eased | `LiftEasierDayAcceptanceTest` (Today's start: `TodayAcceptanceTest`) |
| `lift-density.xml` | A density block made in the program editor runs from the session against its cap, a tap a round, calling the clock with the screen off under a Live Update; the summary says the rounds | `LiftDensityAcceptanceTest` (the screen off on a device) |
| `lift-challenges.xml` | The benchmarks under way show under the program on Strength, a lift's page says its reps in all, the summary names a new best and a milestone; 15:15's snatches counted on its summary count toward them | `LiftChallengesAcceptanceTest`, `SnatchAcceptanceTest` |
| `lift-tests.xml` | Tests lists each with its last result; a test's sheet takes the bell and shows the attempts with it, Start opens a session planned as the test, and the summary says what it came to and how it compares | `LiftTestsAcceptanceTest` |
| `lift-voice.xml` | Lift's timers speak only while the lifter is still: a rest says a fault and the next set-up, an EMOM a cue and a fault; "Groove five light first" at a bell new to a thrown lift; the Voice switch silences Lift too | `LiftVoiceAcceptanceTest` (the voice itself on a device) |
| `lift-rest-alert.xml` | A rest between sets keeps counting on the lock screen, survives process death, and beeps as it ends with the screen off | Device only (the in-app rest: `SessionFlowTest`) |
| `lift-emom-screen-off.xml` | An EMOM started over a rest keeps counting and beeping each minute with the screen off under a Live Update and wake lock | Device only (the in-app EMOM: `SessionFlowTest`) |
| `reminders.xml` | Turn the plan's reminder on, pick a time, see it in the notification settings, advance past 14 days and turn it off | Device only (the sheet: `PlanScreenTest`) |
| `exercise-library.xml` | The library from Lift: search, equipment chips, Filters and Clear; Add from a search that finds nothing, edit, a name already taken; pick your own on the Log sheet; equipment locked once logged | `ExerciseLibraryAcceptanceTest` |

On the `amper-37` image, the first tap into a text field may open Gboard's "Try out your stylus"
tutorial. Cancel it and type again. It's the emulator's keyboard, not the app.

## Not available under the Kotlin Toolchain (0.13)

| Skill step | Status |
|---|---|
| Instrumented tests (`androidTest`) | Not supported. Journeys cover on-device behavior instead. |
| Robolectric | No support: no merged manifest or resources for local tests (KTC-4241). |
| Screenshot tests (Compose Preview Screenshot Testing, Paparazzi, Roborazzi, Dropshots) | Need AGP or Gradle plugins. Desktop options exist but were skipped for now. Goldens rendered on macOS won't match Linux CI. |
| Coverage (JaCoCo, Kover) | No support yet (KTC-416). A JVM agent through `settings@jvm: jvm: test: freeJvmArgs` would work, but was skipped. |
| Test fixtures | No sharing of `test/` between modules: shared fakes are the `*-testing` library modules. |
| Database tests | Room and DataStore over temp files in a data module's `test@jvm/data/` (JVM only: Android's Room builder needs a `Context`). |
| Hilt, Mockk | N/A: DI is Koin, and hand-written fakes cover every injected interface. |
