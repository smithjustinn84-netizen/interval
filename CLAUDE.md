# interval — Claude Code Guide

Compose Multiplatform app for **Android and iOS**, with a desktop (JVM) host kept for development, built with the **Kotlin Toolchain**
(`./kotlin`, Amper-based, version pinned in the `kotlin` wrapper). Docs: https://kotlin-toolchain.org/0.14/
Full architecture guide: [docs/architecture.md](docs/architecture.md). No sprint is open
(last finished: [docs/archive/sprint-performance.md](docs/archive/sprint-performance.md));
what no sprint holds yet, and why: [docs/backlog.md](docs/backlog.md); the 2026-11-22 product review and `1.0` roadmap:
[docs/product-review.md](docs/product-review.md). Finished sprints and reviews: `docs/archive/`.

> **NO GRADLE.** There is no `gradlew`, `build.gradle.kts` or `settings.gradle.kts`. Never run or suggest
> Gradle commands. Build configuration lives in `project.yaml` and each module's `module.yaml`.

## Commands

```sh
./kotlin build                      # Everything. The only build that links iOS. Once per piece of work, before
                                    # calling it done; never per iteration
./kotlin build -p jvm               # Fast compile loop (common + JVM)
./kotlin test -m lift-session -p jvm # One module's tests (a feature's, a domain's, Lift's flows in `lift-nav`)
./kotlin test -m lift-domain -p jvm --include-classes 'dev.justinsmith.lift.domain.DensityTest'
                                    # One class (or a `*` pattern); the loop while iterating, about 12 s
./kotlin test -p jvm --exclude-classes '*AcceptanceTest'   # Every module's tests but the journey specs
./kotlin test -p jvm                # Everything on the JVM (logic, Compose UI, flows, acceptance): before a commit
./kotlin check lint                 # ktlint over every module
./kotlin do format                  # ktlint auto-format
./kotlin check detekt               # detekt + Compose rules over every module (config: detekt.yml)
./kotlin check lint detekt          # ktlint + detekt, before a commit
./kotlin test -p android -m <module>    # Only when `src@android/` or an Android dependency changed; CI runs it all
./kotlin test -p iosSimulatorArm64 -m interval-domain   # iOS tests (Debug) for the modules you touched
./kotlin check                      # All checks; avoid locally: it also links every module's iOS tests
                                    # in Release (~12 min a link, 19 at once), which CI never runs
./kotlin run -m desktopApp --compose-hot-reload   # Desktop window that reloads on every save
./kotlin test -m app -p jvm --include-classes '*PreviewRenderTest' --jvm-args='-Dpreviews=HistoryScreen'
                                    # Draws the `@Preview`s whose name has that in it (`all`: every one) to
                                    # build/previews/*.png. Also -Dpreviews.window=Tablet|all, -Dpreviews.dark=true,
                                    # -Dpreviews.fontScale=2 (the system's large text)
tools/run_android.sh [serial]       # Build the debug APK, install it (data kept) and open the app: the one phone
                                    # on USB, else the one device attached; a serial or ANDROID_SERIAL names another
tools/perf_frames.sh [-s serial] [-t seconds] [-l label]   # Frames drawn, janky share and percentiles over a
                                    # stretch of the app on a device (docs/archive/sprint-performance.md's baseline)
./kotlin package -m androidApp -f aab   # Release bundle (R8 on; rules in apps/androidApp/proguard-rules.pro).
                                        # Unsigned until a keystore is set up (`./kotlin tool generate-keystore`)
python3 tools/check_versions.py         # Verify Android and iOS version parity (run in CI)
python3 tools/check_ios_shards.py       # Every module with common tests is on one line of ios-test-shards.txt (run in CI)
python3 tools/check_module_rules.py     # Every module dependency keeps the layering below, and docs/architecture.md's
                                        # diagram draws the modules as they are (run in CI); --write-diagram redraws it
uv run --with pillow tools/generate_icons.py  # Regenerate app icons and launch screens from the vector mark
uv run --with pillow tools/render_icon_3d.py  # Render iOS's app icon and Android's foreground in Blender; --draft is quick
uv run --with pillow tools/compose_store_frames.py   # The store mockups: Blender's device renders
                                        # (tools/render_store_frames.py, to build/store_frames/) set on the studio
                                        # ground under a headline, to docs/assets/store/
uv run --with pillow tools/render_hero_loop.py       # The docs landing page's loop (docs/assets/hero.mp4) over docs/hero.png
uv run --with-requirements tools/docs-requirements.txt mkdocs serve   # The docs site (mkdocs.yml, docs/) at
                                        # localhost:8000/interval/; `mkdocs build --strict` as Pages' CI does
./kotlin show modules | settings | dependencies | tasks
```

`-m` takes the **module name**, the directory's (`core`, `interval-history`, `lift-session`, `androidApp`, …;
`./kotlin show modules` lists them).

Running on the Android emulator or iOS simulator: the `run-on-device` skill.

**UI and UX work: reach for Compose Hot Reload first.** Run the desktop app with `--compose-hot-reload` (from
your own jj workspace) and leave it up while you edit: each save recompiles and swaps the code in place, so a
layout or motion change shows in seconds without losing the screen you are on. Size the window to the form
factor you are checking (`InitialSize` in `apps/desktopApp/src/main.kt`, reverted before committing). To see the
window yourself you need either a computer-use grant for the running app (`MainKt`, `com.jetbrains.jbr.java`)
or the toolchain's `./kotlin compose-hot-reload-mcp-server` registered as an MCP server. Without either, draw
the screen's `@Preview` to a PNG and read it (`PreviewRenderTest`, in Commands above; about 15 s a pass once
compiled, every preview in one run). So every stateless screen keeps a preview at the foot of its file
(`@PreviewFormFactors`, private, no parameters, its name ending in `Preview`, which is what the test finds it by),
and a state worth looking at gets one of its own. Only what no preview can show (a sheet opened by a tap, a flow
across pages) takes a throwaway `test@jvm` test that captures as that one does, deleted after. The emulator is for
what only a device shows: insets, the keyboard, system bars.

## Layout

Amper source layout, not Gradle's:
- `<module>/src/` common code; `src@android/`, `src@ios/` (both iOS targets), `src@jvm/` platform code
- `core/core/src@skia/`: what iOS and the desktop share and Android doesn't (Skia, under Compose), an `aliases:` entry in its `module.yaml`
- `<module>/test/` common tests; `test@jvm/` etc. for platform tests
- `apps/androidApp/res/` Android resources; `<module>/composeResources/` a module's multiplatform resources (`Res.*`)

**Never create `src/commonMain/kotlin/`.** Amper ignores it silently.

### Modules

The module is the toolchain's unit of work: each has its own compile, KSP, detekt, lint and test tasks, rerun
only when something in it changes. The app is split along its layers so a screen edit recompiles that
feature and the shell, Room's KSP runs only when storage changes, and the pure domains compile and test with
nothing else on the classpath. Every library applies a template from `templates/` (`lib`: warnings as errors,
lint, detekt; `tested-lib`: + the test libraries and `core-testing`; `compose-lib`: + Compose, lifecycle,
Koin, `settings.compose` and `core-ui-testing`; `room-lib`: + Room, the bundled driver, `-Xexpect-actual-classes`, JSON).
Modules sit in a folder per side, one level deep: `core/`, `interval/`, `lift/`, `apps/` and `tooling/`. A
module's name is its own folder's, unique across the project, so `-m` takes it (`-m lift-data`). A dependency is
its path from the root (`//lift/lift-data`), and `project.yaml` lists every path. `./kotlin show modules` gives
each one's `description:`. Lift's code is in the `dev.justinsmith.lift` packages (`LiftRepository`,
`LiftDatabase`, `liftAppTest`). It was called Bells, which still shows in three places, each kept on purpose:
the database file (`bells.db`), the serial names that its route keys are saved under (`@SerialName`, in
`LiftRoutes.kt`) and the schema history in `LiftDatabase`.

```
core/
  core               the theme, tokens, motion, components, lanes, `Tab` and `push` (nav/), the Composable
                     platform hooks the UI needs (`SystemServices.kt`), and each platform's `corePlatformModule`
                     (`CorePlatform*.kt`: the `WallClock`, `IdGenerator`, `TimestampFormatter`, `AppInfo`, `Sharer`
                     and `HealthStore` both sides' containers take, with each platform's `Sharer`) and
                     `rememberHealthConnector` (the store's permission sheet, for Settings) and
                     `rememberBluetoothAccess` (the leave to reach a sensor); exports `core-platform`
                     and `core-time`.
                     Packages `dev.justinsmith.interval.ui`, `.platform`, `.nav`; resources
                     `dev.justinsmith.core.resources`
  core-platform      what the platform gives that isn't drawing, with no Compose: the clocks (`WallClock`,
                     `epochMillisNow`, `realElapsedTime`, `days`), `IdGenerator` (`Ids.kt`), `TimestampFormatter`,
                     `AppInfo`, `Sharer` (a file, a picture's PNG, or text), the live heart rate (`LiveHeartRate.kt`;
                     `HeartRateService.kt`, Bluetooth's standard Heart Rate service's ids and bytes read;
                     `HeartRateStream.kt`, the stream held, given way and tried again over any `HeartRateLink`;
                     the `HeartRateRadio` a scan is heard over, `HeardSensor`; Android's `AndroidHeartRateLink`, its GATT connection and
                     scan; iOS's `IosHeartRateLink`, CoreBluetooth's), `AppIconSwitcher` (`AppIcon.kt`:
                     which icon the app wears, the kettlebell
                     or the ring, and each platform's way to change it), `LiveActivities` (`LiveActivity.kt`: what a timer off screen shows on
                     iOS's Lock Screen and Dynamic Island, worded and timed, and the `LiveActivityRelay` iosApp points
                     at Swift's), `Speaker` (the device's voice, both sides', and `SpokenLines`, which
                     words a side's lines one at a time), `ToneSynth` and `TonePlayer` (the app's tones,
                     both sides', and each platform's player of them), `Ducker` (`Ducking.kt`: other apps'
                     sound turned down under the tones and the voice, over each platform's `AudioFocus`),
                     `BatteryCheck` (`BatteryUse.kt`: Android's battery setting for the app, read for Settings), `HealthStore` (`Health.kt`: the workout both sides hand it as they finish;
                     Android's is
                     `HealthConnectStore`, in src@android, writes workouts and reads the weight and the heart rate; iOS's is
                     `HealthKitStore`, Apple Health; desktop's `NoHealthStore`),
                     Android's notification helpers, and `storage/Storage.kt` (`SerialWriter`, `storageScope`,
                     `orOnError`/`orEmptyOnError`); packages `.platform`, `.storage`; exports `core-time`. The
                     data modules depend on this, not `core`, so a theme edit neither recompiles them nor reruns
                     their Room KSP (interval-data's test KSP still does, through `interval-testing`)
  core-time          calendar/clock maths (`CalendarDays`, `formatClock`, `WeekStanding`) and `WeightUnit`
                     (`WeightUnit.kt`: `Kg`/`Lb` shared across both domains), package `.timer`. No dependencies, so
                     the domains compile without Compose
  core-testing       `MainDispatcherTest`, `FixedTimestampFormatter`, `FakeAppInfo`, `RecordingSharer`,
                     `RecordingHealthStore`, `fakeCorePlatformModule`, the tests' calendar. Over `core-platform`, no
                     Compose, so the pure layers' tests link none
  core-ui-testing    the Compose UI harness, all in src@jvm (`runUiTest`, `setThemedContent`, `StateRestoration`,
                     `waitForText`, `RecordingHaptics`, the acceptance steps); `compose-lib` adds it to a
                     module's tests

interval/            the interval timer
  interval-domain    packages `.timer` and `.model`: `IntervalConfig` (its `blocks` of rounds,
                     `Block`, a `capped` one a time cap: one work interval, its rounds tapped as done, `CapRound`
                     and `CapScore` in `model/CapRounds.kt`), `Preset`, `Course` (every interval a config runs through, by block, set and
                     round, which `WorkoutEngine` walks), calories, the
                     describe parser, `AppSettings`, `HistoryEntry` (its `SnatchCount`, 15:15's snatches as
                     counted, and `workEnds`), `PlannedWorkout`, `LiftWorkout`,
                     `WorkoutProgress`, `Sport` (a class or a day on the wall, trained away from the app: planned as
                     `PlanWorkout.SportDay`, logged as a `LoggedSport`), `Flow` (a mobility session followed along,
                     `Flow.kt`, and the nine shipped, `BuiltInFlows.kt`), the sparring timer (`SparringSetup`, `isSparring`,
                     `timer/Sparring.kt`); over `core-time` alone, neither `core` nor
                     anything of Lift's (History makes a `LiftWorkout` from a Lift session, `asLiftWorkouts` in
                     interval-history)
  interval-data      `IntervalRepository`, the root of a repository per store (`SettingsRepository`, the
                     DataStore's settings and the workout under way; `PresetRepository`, `HistoryRepository`,
                     `PlanRepository`, over one `SerialWriter`; the mappers in `IntervalMappers.kt`), `AppDatabase`
                     (Room, KSP, `schemas/`), the settings DataStore, `PlatformStorage`, `storageModule`/`dataModule`
                     (di/)
  interval-platform-api  what the features ask of the platform, over `interval-domain` and no Compose:
                     `CuePlayer` (`Beep`, `Speech`, `Haptic`), `playCue`, `ActiveWorkout`, `BackgroundWorkout`,
                     `WorkoutStatus`, `StatusColors` (the notification's ARGB), `PlanReminders`, `PlanReminderSource`,
                     `ClassSensor` (the heart-rate sensor a class is recorded on: pair, record, sync)
  interval-platform  implements it: `reminderWords`, `SpeechQueue`, `StatusBar`, and each platform's
                     `platformModule` with its storage, player, `WorkoutService` and `PlanReminderReceiver`
                     (android). Over `core-platform`, not `core`; only `app` depends on it
  interval-polar-platform  Android's heart-rate sensor, Android alone: `PolarClassSensor` (`ClassSensor` and
                     `LiveHeartRate`: any strap's heart rate live over core-platform's `AndroidHeartRateLink`, a
                     Polar sensor's class through the SDK), `PolarRecorders` and `polarSensorModule`, over Polar's SDK
                     (from JitPack, which the module names as a repository), so the SDK and what it brings (RxJava,
                     Retrofit, Protobuf) are held to one module. Only `app`'s Android side depends on it, folding
                     `polarSensorModule` into the interval platform's (`AppKoin.android.kt`); iOS binds
                     `interval-platform`'s `StreamingSensor` (common: any strap paired and streamed over a
                     `HeartRateRadio`, recording no class; over `IosHeartRateLink`, CoreBluetooth, and the user
                     defaults), the desktop `NoClassSensor`
  interval-ui        the workout's shared words and widgets (`ConfigText`, `FieldRow`, `ValueSheet`, `Timeline`,
                     `WeekdayForm`, `WeekdayPicker`, `ActivitySheet`, `StartButton`, `DescribeHint`, `SnatchQuestion`:
                     "About how many snatches a set?", the summary's and the Log page's, over `lift-domain`'s bell
                     sizes), a flow's moves shown by Lift's figure (`FlowMoves`, `MoveDetail`, `MoveFigureBand`,
                     `Move.demo`, over `lift-ui`), `PhaseColorsOf`, the intro (splash/: `WithIntro`, `IntervalMark`)
  interval-testing   `FakeStorage` and the fake DAOs, `RecordingCuePlayer`, `RecordingBackgroundWorkout`,
                     `RecordingPlanReminders`, `fakePlatformModule`/`fakeStorageModule`, the presets tests lean on
  interval-timer     the Timer, a page pushed over Train's Conditioning pillar, and its describe sheet (package
                     `dev.justinsmith.interval.home`)
  interval-workout   the running workout, its readout, controls and summary; a flow's move's figure over the ring
  interval-presets   the presets, sheet and editor (`PresetEditorHost`, `PresetDraft`): Train's Conditioning
                     pillar, a tab's page (`PresetsTab`), with the row that opens the Timer, saying what is on it,
                     the user's own, then the built-ins by what each is for (`PresetPurpose`, interval-domain:
                     anywhere, with a bell, for the mat and the wall)
  interval-mobility  the flows by when each is for, a flow's sheet (its moves, then Start), and the editor of the
                     user's own (`FlowEditorScreen`, the library's moves in `LibraryMoves.kt`, over `lift-ui`'s names
                     and cues): Train's Mobility pillar, a tab's page (`MobilityPage`)
  interval-settings  Settings (its groups in `SettingsGroups.kt`), the weight sheet, export (the file to keep, and the log as
                     a spreadsheet, `AppSheetExporter` in app's export/; both through interval-data's `Backups`, which
                     marks the last backup that Today's backup card asks after, `backupDue`), import and clearing the log
                     (`DataImporter`, the review sheet); opened by every tab's gear
  interval-history   History (titled "Log" on screen; the code keeps History) (log, calendar, summaries, a finished
                     workout), Trends (`trends/`: `trends` pure, the last 12 weeks of both logs, recovery, records by
                     `recordMoments`, which the Log's Records filter takes too, and the tests; the `Trends` key, opened
                     from All time beside the log, nothing stored) and Plan: one module, each needs
                     the other; `PlanReminderScheduler` (`historyModule`, di/) keeps the platform's reminders
                     in step with the plan
  interval-today     Today, the first tab (`today/`: `HomeRoute`, `HomeViewModel`, named Home since Lift's tab is
                     `TodayRoute`; `todayModule`, di/): the week, what is up next and the presets that fit a few
                     minutes, with the flow that does (`QuickPicks.kt`), over History's log (`history/UpNext.kt`,
                     `TodayAgenda.kt`), so the one feature over `interval-history`; the plate at the top of its
                     card (`DayHeroArt.kt`, the JPEGs in its `composeResources/drawable/`); and the card that records a
                     class on a sensor (`sensor/`: `ClassSensorCard`, `ClassSensorViewModel`)

lift/                Lift, the strength side (packages `dev.justinsmith.lift.*`)
  lift-domain        Lift's pure domain (`dev.justinsmith.lift.domain`): exercises, programs, sets and
                     sessions, a set's `Load` (sealed: bell, dumbbell, bar, bodyweight, band, mat; a bell and a
                     dumbbell are `Load.Sized`, a fixed size held one or two at a time, its `kg` one of them) and a
                     block's (null for none named; `Load.named`, `Block.withLoad`), what the lifter owns as one value
                     (`Gear`: bells, pairs, bar, bands, dumbbells by size, each a pair, which a step up and an easier
                     day go by; `Dumbbells.kt`: the sizes they come in by unit, and where a lift starts), records,
                     `EmomClock`/`HoldClock`/`RestClock`/`DensityClock` (a density block, `BlockKind.Density`:
                     as many rounds as fit a cap, planned as its first round, which takes every round logged within
                     the cap, `plannedRounds`, and steps a rep a round by `densityStep`; the ABC's two protocols, `AbcProtocol`), suggestions, the ladder past fixed bell sizes (`Progression.kt`'s `rungOf`: reps, denser, more, a harder lift
                     at the same bell from `Variations.kt`, then the next bell back at the block's `origin`, by how big
                     the jump is; a dumbbell lift climbs it too, among the sizes owned, with no harder lift), about how long a program's day takes
                     (`Estimate.kt`, from its sets, each lift's pace and the rest between sets), the program to
                     start someone on with one bell (`StarterProgram.kt`). The coaching (docs/kettlebell-coaching.md):
                     how each lift moves (`Movement.kt`: pattern, tempo ballistic/grind/hold, grip, lifts in a rep),
                     the faults it is prone to, from that (`Faults.kt`, which the rests say), the grip's load (`Grip.kt`, BJJ days in it, and the month's four weeks, `GripLoad.weeks`) and how ready the lifter is (`Readiness.kt`,
                     the interval workouts' efforts in it), a
                     taxed day's easier plan (`Autoregulate.kt`), the safety lines (`Safety.kt`: `SafetyLine`, and
                     `firstAtBell`, a thrown lift's first set at a bell new to it), supersets (`Supersets.kt`: two to
                     four sets blocks side by side marked alike, `Block.superset` and `supersetSize`, A1 to A4, a hold
                     among them, done round by round by `inOrder`, resting after the round, each block `toPartner`
                     straight on or after a short `switchRest`, or after each; each still a block of its own; made,
                     joined and undone in `SupersetEditing.kt`; `supersetMarks` the place of each set logged), density and pace (`Density.kt`, only from sets
                     logged as done), the challenges and totals (`Benchmarks.kt`) and the tests (`Tests.kt`: a
                     `StrengthTest` is a program of one day under `ProgramKey.Test`, never offered or followed, an
                     attempt a finished session of it, compared only at the same load; `shippedPrograms`, the
                     built-ins and the tests', is what a session's program is looked up among), all worked out from
                     sets logged, nothing stored. A set logged as a warm-up (`SetLog.warmUp`) is kept and shown but
                     counted toward none of that bar the grip, the muscles and a first set at a bell (`working()`,
                     `LiftSession.workingSets`). No dependencies
  lift-api           the ports between the sides, package `dev.justinsmith.lift.data`: `IntervalActivity` (what
                     Lift reads of the interval side, the days a sport was logged on among it, each a `SportDay`
                     saying whether it was grappling, whether the mat or the wall is trained on at all (`matOrWall`:
                     BJJ or climbing logged or planned, which Train's Strength offers its programs beside by), each workout's snatches as counted (`IntervalSnatches`, read as
                     sets by `snatchSets`), each workout's effort as said on its summary (read by readiness through
                     `efforts`), the body weight, and the max heart rate and whether a change of zone is
                     chimed, which the session's live heart rate goes by; `app` binds it),
                     `LiftActivity` (what the interval side reads of Lift, the bells owned among it;
                     `SessionRepository` is it), `LiftReadiness` (why today is a taxed day by Lift's reading,
                     whether the program's day ahead can be eased, and easing the session just started; Today
                     and Train's Strength read it, each saying why and starting the day eased, lift-session's
                     `EasierDay` is it), `LiftLogging` (the followed program's next day logged
                     done as planned from the Log; `SessionRepository` is it). Over
                     `lift-domain` alone
  lift-data          `LiftRepository`, the root of a repository per store (`SessionRepository`, `SetRepository`,
                     `ProgramRepository`, `ExerciseRepository`, `GearRepository`, over one `SerialWriter`; the
                     mappers in `LiftMappers.kt`), `LiftDatabase` (Room, KSP, `schemas/`), `liftModules` (di/);
                     exports `lift-api`. No Compose
  lift-platform-api  what Lift's features ask of the platform, over `lift-domain` and no Compose: `Beeper`,
                     `LiftVoice` (the timers' typed `Coaching` lines, the safety lines among them in place of a
                     set-up cue; `SpokenCoaching` in lift-session words them, from lift-ui's `cues()` and each
                     `Fault`'s `words()`), `SessionKeepAlive` and its `TimerRun`, the `ActiveTimers` port; package
                     `dev.justinsmith.lift.platform`. Lift's `interval-platform-api`
  lift-platform      implements it: `ToneBeeper`, each platform's `SessionKeepAlive` (Android's `TimerService`),
                     `liftActivity`, the timers' notification words, and each platform's `liftPlatformModule`
                     (the database builder too). Only `app` depends on it; Lift's `interval-platform`
  lift-ui            Lift's words and widgets (`exerciseName`, `setLine`, `programName`, `LoadPicker`, `Stepper`,
                     `SessionStats`, `BalanceBars`, `Sparkline`: an exercise's trend, each session's best set by its kg × reps over
                     its latest 24, `exerciseTrend` in lift-domain), the built-ins' cues (`cues.xml`, mapped in `ExerciseCues.kt`), the
                     unified exercise animation every built-in is shown by (`demo/`: built on `core`'s `BodyPose` /
                     `BodyFrame` / `ExerciseRep` kinematics and organic-silhouette `ExerciseDemoCanvas` / `ExerciseDiagram`
                     renderer — contoured torso, limbs, sculpted kettlebell/barbell shading, ground shadow, breathing,
                     drive glow, tapered trail, a soft cast shadow where a far limb passes behind, no joint dots (core's
                     `BodySilhouette`/`BodyLimbs`/`BodyFront` the anatomy, `BodyShading` the studio light, `BodyProps`
                     the gear; what is held is a kettlebell unless the rep's `RepImplement` says a dumbbell, which sits
                     in the fist seen along its length, end on or stood on end, `DumbbellDemos.kt`), and `DemoDisplayMode.Detail` plumb line &
                     dashed trajectory; `Exercise.rep` in `ExerciseReps.kt`, `CustomExercise.figure` for user exercises,
                     `RepFacing.Side` / `Front` / `Above` in `FrontDemos.kt`, `RepSetUp`, `RepProp` benches/walls/rails/bands,
                     `RepPlayer`, `PhaseTrack`, `Celebration` raised bell or bow on record sets, and `follows`/`crop` framing),
                     shared across `Demonstration` (detail card over the scrubber and live cues, with `ExerciseRep.doneWrong`
                     under Watch for, used by exercise pages and flow moves), `ExerciseBand` (`DemoDisplayMode.Compact`,
                     shared by session cards and mobility workouts), `ExerciseThumb` (`DemoDisplayMode.Thumb`, list row
                     thumbnails), and `ExerciseGhost` (`DemoDisplayMode.Ghost`: the figure running as one hairline outline
                     in the quiet `far` ink, its bell a dot, `Sizes.figureGhost` square, on no ground of its own; core's
                     `BodyPen.rim` then `hollow` draw every part fatter then clear it, so nothing that draws a body
                     branches for it; beside a running timer: an EMOM's and a density block's page, `BlockFigure`, and
                     the rest band's Next row, `RestNext`, in lift-session); most of Lift's strings
  lift-testing       `FakeLiftStorage` and the fake DAOs, `FakeIntervalActivity`, `RecordingBeeper`,
                     `RecordingKeepAlive`, `LiftTestClock` (the wall clock and the timers' time, moved together),
                     `liftTestKoin`
  lift-today         Train's Strength pillar, Lift's tab (`TodayRoute`, in groups: Following, the program's day
                     and how far through it, on a taxed day why and its Easier today switch (`LiftReadiness`, as
                     Today has it); Beside the mat and the wall, `suggestedPrograms`, only for someone on the mat or
                     the wall (`IntervalActivity.matOrWall`), else Programs with All programs alone, each opening the
                     `ProgramSheet` key; On your own, a free session and the tests; Exercises and equipment;
                     Lately, the last session and the balance, `MuscleBalance` in
                     lift-domain), the gear (bells, bar, bands, records) and the tests (`tests/`: `TestsRoute`, each
                     test's last result, and its sheet, the bell and the attempts with it, which starts one through
                     `SessionStore.startTest`)
  lift-session       the session (log sheet, EMOM, hold, density and rest timers under `SessionTimers`, plan sheets,
                     summary; a free one takes a day of any program from `ProgramDaySheet`), the programs
                     and their editor and progress (they share the block editor; a finished program's recap,
                     `programs/ProgramRecap.kt` over lift-domain's `programRecap`: the next cycle, go again, ease in
                     or move on, and how each lift moved, which the last day's summary opens through "See the recap"),
                     a finished session's page
  lift-library       the exercise library, each exercise's page and editor, the picker
  lift-nav           Lift's entry point: its navigation keys (`nav/LiftRoutes.kt`) and the entry for each
                     (`liftEntries`), which `App` registers and composes; its flow tests drive those entries

apps/
  app                the app: `App.kt` (the back stack and the shell), `AppEntries.kt` (every entry), `BackStack.kt` (what the app does to
                     it: `selectTab`, `showTimer`, a shortcut's `open`, the fix-ups for a stack an older build saved), `di/AppKoin.kt` (`appModules`,
                     `initAppKoin`, the `IntervalActivity` Lift reads, over `IntervalRepository`, and the
                     `WeekStandingSource` the widget shows, over both sides' stores; `data/`),
                     `nav/Routes.kt` (the app's own keys), `ui/AppNavigation.kt`, about/, export/, welcome/ (what a
                     new install opens on: the app in four pages, then Set up), weeksetup/
                     (Set up, the one page that writes both sides' stores, so the one feature the app holds),
                     `app_name` and `app_icon`. What `androidApp`, `iosApp` and `desktopApp` depend on
  androidApp         Android host application: `IntervalApplication` (starts the container, and keeps the widget
                     drawn), `AppActivity` (the one screen, behind the launcher's two aliases, one an app icon),
                     AndroidManifest.xml, res/, launch theme, ProGuard rules, keystore, `ShortcutActivity`,
                     and the home-screen widget (`widget/`: Glance's `WeekWidget` and its receiver, the ring drawn
                     on a bitmap in `PhaseColors`, `WidgetSizes`, `WidgetDayAlarm` for the day's turn, `WidgetPreview`
                     publishing the picker's preview once a version on Android 15+; its words in
                     `res/values/strings.xml`)
  desktopApp         the development harness, not a shipped platform (Hot Reload, QA): main.kt entry point, Swing
                     integration, window sizing. It owes the phone apps no feature parity
  iosApp             iOS host application: ViewController.kt (and `openShortcut`, the quick actions' and the widget's
                     links'), iosApp.swift, Xcode project, Info.plist (the quick actions, as `UIApplicationShortcutItems`;
                     the `interval://` scheme), Assets, and the Home Screen and Lock Screen widget:
                     `widget/WeekWidget.swift`, a Swift-only WidgetKit target beside `app` (the toolchain allows one
                     target with its Kotlin phase), fed the week by
                     `WidgetFeed.kt` as a `WeekSnapshot` (app's `data/`) JSON in the App Group's defaults; and the
                     Live Activity of the workout or a Lift run (`widget/WorkoutLiveActivity.swift`, drawn from
                     `shared/IntervalActivity.swift`, the one file both targets compile), which `src/LiveActivities.swift`
                     starts, changes and ends as `WidgetFeed.kt` hands it a `LiveActivityState` (app's `data/`) JSON

tooling/
  detekt-plugin      Toolchain task plugin: runs detekt with Compose rules across modules (`./kotlin check detekt`)
  lint-plugin        Toolchain task plugin: runs ktlint checks and auto-formatting (`./kotlin check lint`, `./kotlin do format`)
```
Dependencies point toward `core/`: a feature depends on its side's `*-ui`, `*-data` and `*-domain` (through
`exported`), `app` on every feature and `lift-nav`, the interval side on `lift-api`/`lift-domain`/`lift-ui`
where History and the workout count Lift's sessions (their ViewModels take `LiftActivity`, never Lift's
storage) and `interval-ui` on `lift-ui` for the figure (a side's shared ui may take the other side's), the
interval features on `interval-platform-api` and Lift's on `lift-platform-api` (only `app` sees
`interval-platform` and `lift-platform`), and `lift-nav`
never on anything of the interval side. `tools/check_module_rules.py`
enforces this in CI: `lift/` never sees `interval/`, the pure layers (`core-time`, `core-platform`, `core-testing`, the domains,
the `*-api` modules and the data modules) take no Compose, and their tests link none, an `*-api` module depends on a domain alone, a
feature never depends on a platform module that has an `*-api`, the data modules depend on `core-platform` rather than `core`, the
`*-testing` modules appear only under `test-dependencies`, a test dependency keeps every rule a dependency does
(the interval side's tests take `lift-testing`, and so Lift's storage, only where `LIFT_FAKES` lists the pair:
`interval-history`, `interval-today` and `interval-workout`), a feature depends on another only where its
`FEATURE_EDGES` lists the pair (`interval-timer` and `interval-workout` on `interval-presets`, `interval-today` on
`interval-history`, `lift-session` on `lift-library`), every library applies a template, and no source under `interval/` names `LiftRepository`. The
`*-testing` modules are ordinary libraries listed under `test-dependencies` (the toolchain shares no test
sources between modules); a data module's tests may depend on its side's `*-testing` even though that depends
back on it.

Versions live in `libs.versions.toml` (`$libs.a.b.c` = alias `a-b-c`). Compose's version is set once, as
`compose.version` in `templates/compose-stability.module-template.yaml` (1.13.0-rc01, ahead of the toolchain's
1.12.1), and the `$compose.*` aliases follow it, but for Material3: JetBrains versions it with Compose since 1.13,
which the toolchain can't name, so `compose-material3` and the nav suite are catalog entries, bumped with
`compose.version`. Compose 1.13's Android artifacts need compileSdk 37.1 (`apps/androidApp/module.yaml`).

## Conventions

- **Navigation 3**, one back stack in `apps/app/src/App.kt`. Adding a screen takes three edits:
  1. `@Serializable data object/class X : NavKey` in `apps/app/src/nav/Routes.kt` (a Lift page: `lift/lift-nav/src/nav/LiftRoutes.kt`)
  2. `subclass(X::class)` in `navConfiguration` (App.kt; a Lift key in `liftRoutes()`). Without it saving the
     back stack fails on iOS/desktop.
  3. `entry<X> { XRoute() }` in the `entryProvider` (`appEntries`, AppEntries.kt; a Lift page in `liftEntries`, `lift/lift-nav/src/nav/LiftEntries.kt`)
  `TodayTab` is the start destination and the back stack's root: Back from Train or History returns to it
  (`selectTab`), and a stack saved by a build that opened on the Timer gets it put underneath (`rootAtToday`).
  A new install's first open has the welcome over it, which ends on Set up (see Set up, below).
  A tab implements core's `Tab` (`core/core/src/nav/Tab.kt`, with the `push` helper every entry uses), and its
  title bar ends in core's `SettingsAction`; Lift's takes what it opens through `liftEntries`.
  Train is one destination of the bar in three tabs, its pillars (`apps/app/src/ui/Train.kt`): Strength is Lift's
  `LiftTab`, Conditioning the app's `ConditioningTab` (the presets), Mobility its `MobilityTab` (the flows). Each
  is a `TabGrid` titled "Train" whose `header` the app fills with `PillarPicker`; their entries share a
  `tabGroup`, so moving between them fades the new one in over the old with the title and picker standing still
  (`pillarSwap`, `Navigation.kt`), and the bar reopens the pillar last shown (`rememberTrainPillar`, saved as its
  place among `TrainPillars`).
  The Timer (`Timer`, saved under its old name `TimerTab`) is a page pushed over Conditioning: everything that
  shows it goes through `showTimer` (the presets' Timer row and "Put on Timer", Today, History, the
  `start-workout` shortcut), its Back and presets square through `leaveTimer`, and a stack saved while it was a
  tab is put right by `timerUnderTrain`. On a wide window Settings still opens beside it (`settingsOverTimer`),
  each pane giving up the window's inset on the edge they share. A page that isn't a tab pads `safeDrawing`
  itself, as the Timer does.
- **Screens** are split into `XRoute()` (resolves the ViewModel with `koinViewModel<XViewModel>()`, and a
  route's key with `{ parametersOf(id) }`; anything else with `koinInject()`; collects state) and a stateless
  `XScreen(state, callbacks)` that previews and tests can drive directly. Each feature declares its ViewModels in
  its own Koin module (`<feature>/src/di/`: `timerModule`, `liftSessionModule`, …): `viewModelOf(::X)` where every
  parameter is bound, else `viewModel { (id: Long) -> X(id, get(), …) }` (leave defaulted parameters out; a
  `SavedStateHandle` is `get()`, from the entry). `appModules` lists the interval side's, `lift-nav`'s
  `liftFeatureModules` Lift's (Lift's flow tests pass them to `liftTestKoin(features = …)`).
  `VerifyAppModulesTest` (`apps/app/test@jvm/di/`) checks the whole graph: a new route parameter goes in its
  `injectedParameters`.
- **Page layouts**: a pushed page that scrolls is a `ScrollPage` (Back is `BackAction`), a tab of cards a
  `TabGrid`. Any screen that saves or edits a preset opens it through `PresetEditorHost`
  (`PresetDraft.saveCurrent(config)` for the settings on the Timer; `PresetDraft.timer(config)` shapes the Timer's
  own workout, a sequence's blocks and all, and Done puts it back on the Timer without saving a preset).
  A sheet that shows nothing but a long list while it does passes `IntervalSheet` a `SheetList` (core's
  `Sheet.kt`), a lazy list in place of its content, each row its part of a card by `cardRow`; the exercise
  picker is one (`rememberPickerList`, lift-library), so a test reaches a row far down it with `scrollToText`.
  A line of parts joined by the dot that may wrap is a `JoinedText` (core: it breaks after a dot, never before, and
  is read and found by tests as its own words); a summary's scrolling column wears `fadeWhenMoreBelow` (core's
  `ScrollFade.kt`) before its `verticalScroll`, both sides'. Share on a summary or a finished
  one's page opens core's `ShareCardSheet` (`ShareCard.kt`): the side's card (`WorkoutShareCard` in interval-ui,
  `SessionShareCard` in lift-session) as it will be sent, over Share picture and Share as text. A `ShareCard` is
  laid out at `Sizes.shareCard*` in a density of its own, dark, so its PNG is 1080 by 1350 wherever it is drawn;
  its previews show it through `FittedShareCard`. A still of a figure in a list is `demo.closeUp()`
  (`MoveThumb`): its view drawn in round the figure at `still`.
  The navigation bar or rail is an overlay (`NavigationAreaBar`, `core/core/src/ui/NavigationArea.kt`) that slides
  away as a page is pushed over a tab; a tab's scene reserves its room through `NavigationArea.tabScenes()`, so a
  tab screen pads nothing itself and a pushed page pads `safeDrawing`.
- **ViewModels** expose `StateFlow<UiState>` from a private `MutableStateFlow`. They are entry-scoped by
  `rememberViewModelStoreNavEntryDecorator`.
- **DI is Koin DSL** (no annotations/KSP), **one container per process**, assembled in `apps/app/src/di/AppKoin.kt`
  (`appModules`) from each side's modules: `storageModule`/`dataModule` in `interval/interval-data/src/di/`,
  `historyModule` in `interval/interval-history/src/di/` (and each feature's own, as `todayModule`), `liftModules` in `lift/lift-data/src/di/`, and the three
  platform modules: core's `corePlatformModule` (what both sides take: the clock, ids, formatter, `AppInfo`, `Sharer`),
  `interval-platform`'s `platformModule` (on Android with `interval-polar-platform`'s `polarSensorModule` folded
  in) and `lift-platform`'s `liftPlatformModule`, plain functions (Android's of a `Context`). `initAppKoin` starts it (`startKoin`, once): Android's `IntervalApplication.onCreate`, desktop's
  `main` (which drains both repositories and stops it as the window closes), iOS's `AppDelegate` at launch
  (through `startWidgetFeed`, the widget's feed; the first `App()` otherwise, as Hot Reload's entry point has it). It is never
  closed on Android or iOS, so services and receivers can reach it. Only `apps/` may import `startKoin`,
  `stopKoin` or `GlobalContext` (detekt's `ForbiddenImport`); tests build their own with `testKoin()` and pass it to
  `AppContent`. Neither side's modules
  bind anything the other needs. Add a module per domain or feature. Constructor-inject everything; keep platform calls (the clock, cues, storage) behind
  injected interfaces (`WallClock`, `IdGenerator`, `CuePlayer`, `PlatformStorage`) so tests can fake them.
- **Storage**: `IntervalRepository` (`interval/interval-data/src/data/`) and its repositories are the only things
  that touch it. A screen takes the store it uses rather than a repository: `SettingsStore`, `PresetStore`,
  `HistoryStore`, `PlanStore`, `WorkoutProgressStore` (`Stores.kt` beside it; Lift's `SessionStore`, `SetStore`,
  `ProgramStore`, `ExerciseStore`, `GearStore` beside `LiftRepository`), each a repository of its own under its
  side's root (`repository.settings`, `repository.history`, …) and bound to it; `InMemory*Store` fakes stand in for one. What it stores
  is described by plain models in `interval/interval-domain/src/model/` (`AppSettings`, `HistoryEntry`, `PlannedWorkout`,
  `LiftWorkout`, `LoggedWorkout`, `LoggedSport`); Room entities and DataStore keys stay in `data/`, behind its mappers.
  `HistoryStore` keeps the sport days logged beside the workouts (`logSport`, one of a sport a day, on the day itself
  rather than a moment): each makes its day a day trained wherever the week is counted (`TrainingLog`, the summaries'
  `weekStanding`, the widget's `WeekStandingSource`, Lift through `IntervalActivity.sportDays`). The week, its goal
  (`AppSettings.weeklyGoal`, 1 to 7) and the streak count days trained, each day once however many workouts it held
  (a flow before a class and the class are one day); the splits by kind (lifts, mobility, sports) count workouts. A workout of
  kettlebell intervals that switches hands (`asksSnatches`: 15:15 MVO2, or one of the user's with the switch on) is
  asked on its summary, or later on its page in the Log, about how many snatches a set and the bell
  (`HistoryStore.countSnatches`, `SnatchCount`); Lift reads each counted one as a set of snatches a work interval
  done (`intervalSets`, `lift-domain`) beside its own sets wherever they are counted (the snatch test, reps in all,
  pace, grip, the day's hand care on either summary, `wantsHandCare`), never storing them, so nothing is counted
  twice. A sport day is
  planned from `AddToPlanSheet`'s Sport side (`plan/PlanChoices.kt`) and worded by `plan/SportWords.kt`; the week
  strip names it under its day (`DayCell.sport`). It is logged from Today (`HomeViewModel.logSport`) or from its
  day in History, each with Undo. A workout done away from the app, or without the Timer, is logged after the fact
  from its day's sheet in the Log, today or a day gone by ("Log a workout": a preset or the Timer's workout, a
  flow, or a sport day, `LogWorkoutSheet`; a planned interval workout's row has "Log it"): `HistoryStore.logWorkout`
  stores a plain `HistoryEntry.loggedByHand` (the whole course, work estimated, the start run back from the finish,
  which with no work time is the mark, `loggedByHand`; no column) dated `TimestampFormatter.middayOf(day)`, today's
  at the moment, and `unlogWorkout(uid)` is the notice's Undo. Nothing goes to the health store, and its page in
  the Log reads no heart rate. The followed program's next day is logged the same way, done as planned (the
  sheet's Strength side, which leads, and a planned program day's row's "Log it"), through `lift-api`'s
  `LiftLogging` (`SessionRepository` is it): `doneAsPlanned` (`lift-domain`, `AsPlanned.kt`, pure) makes every
  planned set at the load a session started then would suggest (`plannedLoad` over the sets finished before), a
  density block as many rounds as it last came to, timed as the day would run (its length is its estimate), and
  `SessionStore.logPastSession` writes it finished, with its day, beside any session in progress (none of the program
  itself: that is its next day already); Undo deletes it. It starts no earlier than the program was taken up, which
  its days count from (`SessionAsPlanned.within`: moved on, or squeezed in before now).
  Nothing marks it, steps a block or goes to the health store. It is offered on a day from the one the program was
  taken up on (`Followed.startedAtEpochMillis`, which its days count from) or the last a session of it finished,
  whichever is later, to today (`LiftLog`, History's state). A plan moves to another day, one day at a
  time (`PlanStore.movePlanned`, with `unmovePlanned` as Undo): a missed one from its row in the Log ("Move"), today's
  from Today's "Not today", to a day of the week ahead (`plan/MovePlan.kt`'s `moveSheet`, the first free day picked,
  never earlier, never back to the day it first left; `MovePlanSheet`). A weekly plan's day becomes a one-off
  remembering the day it left (`PlanSchedule.Once.movedFromDay`, the `moved_from_day` column, exported in schema 12),
  a one-off moves itself; plans are told apart by what they hold (`PlanWorkout.sameAs`), not by id, so it survives
  an import. `TrainingLog.plansOn` drops the weekly plan's day it left and keeps the move in
  `TrainingDay.movedAway`, which only the day sheet reads ("Moved to Saturday"): no week count, mark, reminder or
  Up next sees it there. A sport keeps its day. `todayAgenda` (`history/TodayAgenda.kt`) is how Today and History lead with what
  is up next: the program followed with no session on Lift planned has its day where its pace puts it
  (`programDayOn`, `UpNext.kt`: after a session the rest its days a week leave, and once a week holds them the
  Monday after; a session under way today; never on a day put off from Today's "Not today", which holds it to the
  day after: `AppSettings.programPutOffDay`, not exported, `HomeViewModel.putOffProgramDay` with Undo), which the
  week strip and the calendar mark planned (`withProgramDay`);
  on a day with a sport still to log, the program's unplanned day stands beside the lead
  rather than taking it, and with no workout the user planned themself the lead is the
  flow to do before the sport (`UpNextItem.Flow`, which `upNext` adds until mobility is done that day and History
  leaves out), then the sport. Today lays that out as a coach would (`today/TodayPlan.kt`, pure: `todayPlan` of the
  agenda and what is done today, `DoneStep`s from the log's day): over the title the day and its kind (`DayCaption`,
  `TabGrid`'s `eyebrow`), under it the one thing worth saying of it (`CoachLine`, led by an icon in a tinted disc, `CoachBadge`, from `TodayPlan.note`: a taxed day
  and why, a sport's day, done, a rest day; on a plain training day where today takes the week while the goal is
  short, else how much the day holds, so the cards under it never move up a line), the week as a block a day
  (`WeekDots`, today's ticked only once its steps are done; each state its own shape: a check, a dashed ring, a
  slash, and a rest day no block at all; the goal as a ring of a segment a day beside "This week", `WeekMiniGoalRing`),
  then the day in order on one card (`today/DayCard.kt`, a row a step with a hairline between, under a plate of the
  day's kind, `DayHeroBand` of `DayKind.art`, a `DayArt` each for strength, conditioning, mobility, BJJ, climbing,
  running, another sport, rest, done and nothing planned, which `DoneCard`, `RestCard` and the empty cards wear too:
  in dark it dissolves into the card, in light it is a framed pine plate over a hairline, and under large text it
  is left out so Start stays in view; nothing in it is read, the words carry the day: what is
  done ticked, the first step numbered "01" over the tab's one raised Start, which says how long it runs, or Log it,
  the steps after it behind quiet buttons of one width, the program's day stood back behind a class under "If there
  is time"). The day goes by a colour, its kind's tone (`DayKind.tone`, pure: the accent for strength, a sport's day
  and a day done, the work mark for conditioning, the rest mark for mobility and rest; `toneColor`), which its
  Start and the number of the step to do now are drawn in. With no step left the day says so (`DoneCard`),
  a day with none and nothing done is a rest day (`RestCard`, until when, offering `restDayFlow`; "rest day" said
  only over the title and in the coach's line), and what comes after stands
  back with "Do it today" (`NextCard`): never a raised Start for another day. Once a class is logged the program's
  unplanned day stands back still (`TodayPlan.waiting`), so the day is done. On a taxed day Today says why and
  offers the program's day eased ("Easier today", on unless switched off; "Start day 3, easier"): it reads Lift's
  own reading through `LiftReadiness` (`lift-api`; lift-session's `EasierDay` is it, bound in `liftSessionModule`),
  taken again as the day turns, and `HomeViewModel.startLift(program, easier = true)` starts the session then eases
  its plan on the same writer. The picks by time fold to a row ("Something else") on a day that has its answer
  (`TodayPlan.settled`) and stand open with no plan. Settings live
  in DataStore Preferences (`SettingsPreferences.kt`); history and custom presets in Room
  (`AppDatabase.kt`, bundled SQLite, generated by KSP for every platform). Settings are held in memory and
  written through in the background, so change them with `updateX { transform }`. A write that fails is logged and
  published on the repository's `writeErrors`, which `AppContent` shows as a "Couldn't save" notice. `AppContent` draws
  nothing until `repository.ready`. The DataStore is a `single` on a scope of its own (`PreferencesScope`): one
  per file is DataStore's rule, which a container per process keeps. A schema change bumps the `@Database` version, adds a migration, and
  commits the new `interval/interval-data/schemas/` (or `lift/lift-data/schemas/`) JSON: one bump a change, since
  Room refuses a database whose schema moved under the same version, and every install between tags is one. The
  export file is not held to that: `ExportBundle.SCHEMA` moves at most once between tags. Compare it with the last
  tag's (`git show $(git describe --tags --abbrev=0 --match 'v*'):apps/app/src/export/ExportBundle.kt`); already
  higher, a new field joins the current number's entry in its KDoc rather than taking a number of its own. Either
  way the field has a default, which is what a file without it reads as.
- **Text**: every user-facing string lives in the `composeResources/values/strings.xml` of the module whose
  screens say it, under its own `Res` (`settings.compose.resources.packageName` is
  `<the module's code package>.resources`, such as `dev.justinsmith.interval.history.resources` and, for
  `lift-session`, `dev.justinsmith.lift.session.resources`; `exposedAccessors` only where another module reads it).
  A key two modules say is in both files. ViewModels and
  domain code expose typed data (enums, sealed types like `NextUp`/`HistoryDay`, numbers, clock strings
  like `"0:30"`); screens put it into words with `stringResource`/`pluralStringResource`. Spoken cues are
  the one non-composable path: `CuePlayer.speak(Speech)`, worded by `SpeechQueue` with `getString`
  (`interval-platform`). The six `Beep`s, and Lift's timers' `EmomCue`s, are the app's own tones, not the
  platform's: `ToneSynth` (`core-platform`) renders each as a few sines with no click at either end, under 400 ms,
  which core's `TonePlayer`, one per process like the `Speaker`, keeps and plays (Android an `AudioTrack` a tone on
  the media stream, iOS an `AVAudioPlayer` from a WAV in memory, desktop a `Clip`). Each side says which tone a cue
  is (`Beep.tone` in `interval-platform`, `EmomCue.tone` in `lift-platform`); a new tone is a `Tone` of `Note`s in
  `ToneSynth`, and `ToneSynthTest` holds their shape. Music or a podcast playing under
  the app is turned down for a cue and given back after: one `Ducker` a process (`core-platform`, made in each
  platform's `corePlatformModule`) under the `TonePlayer` (`DuckingTonePlayer`) and the platform's `Speaker`, which
  tells it as a line starts and, by the engine's word, ends. It holds the platform's `AudioFocus` (Android's
  transient focus that may duck; iOS's session, Ambient with ducking, set once in `IosAudioFocus` and active only
  round a cue) until `Ducker.LINGER_MILLIS` past the last cue, so a countdown, the phase's tone and its line are
  one dip. Nothing else may make iOS's session active or set its category. A preset that `alternateHands` (15:15 MVO2, or a kettlebell preset with the editor's
  switch on) has every work after the first said as "Switch hands. Work": `WorkoutSession` reads the flag from the
  preset the workout `matching`s as each cue plays, so nothing beside the workout stores it. Preset
  names are stored data, not labels: the built-ins' names live in `builtInPresets`. Never load a resource
  from a common `test/`: common tests also run as Android local tests.
- **Theme**: `IntervalTheme` in `core/core/src/ui/Theme.kt` (`PhaseColors.of(phase)` in `interval/interval-ui/src/ui/PhaseColorsOf.kt`). Fixed tokens (`Spacing`, `Radius`, `Sizes`, `Opacity`,
  `Motion`) in `Tokens.kt`, where `Sizes` holds what both sides draw; a size only one side uses is in its
  `IntervalSizes` (interval-ui) or `LiftSizes` (lift-ui), the app shell's in `AppSizes`. Never write a raw dp,
  duration or scale in a screen. The one exception is the
  intro's sizes in `splash/Splash.kt`, which follow the platform launch screens.
- **Motion**: durations are `Motion.*` tokens, easings and springs live in `core/core/src/ui/Motion.kt` with the
  shared moves: `pressScale` on anything tappable (`surfaceButton` adds the clip, fill and tap),
  `rememberEntrance` + `enterRising` for content that arrives, `RollingText` for a value that changes
  in place, `animateColorAsState` for a control following its state. The moments get their own (`Moments.kt`): `stampIn`
  for a tag landing (Record, with the next lift's figure raising its bell or bowing on the session card:
  `ExerciseFigure`'s `celebrating`, keyed by `AnnounceRecord` for the gesture's length), `popOnce` for a snap and
  spring back on a change (the goal ring closing, the
  streak's flame); then `countUp` (Entrance.kt) for a summary's numbers, `rememberCountdownPulse`
  (`CountdownClock.kt`) for an interval's last seconds, which the clock pops to and `ProgressRing`'s
  `pulse` swells and flashes to, `Burst` for rings out from a moment (a phase change from the clock, a record's
  row, the week's goal met; Start's launch, one ring of the accent out from the button over `Motion.LAUNCH_MILLIS`,
  the workout's rise, in `StartButton`), `Shockwave` (`Shockwave.kt`) for a moment struck: one hard front out from a
  point and spent in `Motion.SHOCKWAVE_MILLIS`, shorter than a `Burst`, which it leads when the burst is given
  `shock` (a record's row); alone on the row of a set that tops a ladder (`ladderTops`, lift-domain) and out from the
  clock to the ring as an EMOM's last set is done (`TimedBlock.landed`), and from the bell a record's figure raises
  (`Celebration.shockAt`), `StreakBadge` for the streak (rolling up with `grew`), `FinishHaptic` for a
  summary's landing under the thumb. Page transitions are `pageTransition`/`pagePopTransition` (`Navigation.kt`);
  iOS keeps its native slide (`platformPageTransitions`). Looping, decorative motion (lanes, comets,
  the paused hint's breathing) checks `prefersReducedMotion()`; one-shot animations need not, Android
  scales them with the system setting. Haptics go through `LocalHapticFeedback` (steppers tick,
  picks and toggles confirm, a record lands with two beats, a rest's last seconds tick, a drag along a rep's
  `PhaseTrack` ticks, `TextHandleMove`, as it clicks onto each of `ExerciseRep.checkpoints`, where two stretches
  meet), never a platform call;
  the interval workout's buzzes are cues (`Haptic.Countdown/Work/Rest/Finished` through `CuePlayer`), under
  the Vibrate switch, so they play with the screen off and never double a UI haptic. Tests record either:
  `RecordingHaptics` + `WithHaptics` (core-ui-testing) and `RecordingCuePlayer`.
- **Shaders**: Compose has no runtime shader in common code, so core's `shaderProgram(source)` (`ShaderProgram.kt`)
  compiles one from what each platform draws with (Skia's `RuntimeEffect` in `src@skia/`, Android's `RuntimeShader`
  from 13) and gives null where there is none: whatever draws with one keeps a plain way to draw. A source is SkSL
  and AGSL's common subset (no derivatives, colours as plain `float4` uniforms with their alpha apart), its uniforms
  set in the draw phase. `ShaderSourcesTest` (core's `test@jvm`) holds that each compiles: a new shader goes in it,
  since one that doesn't falls back without a word. The ring's band is one (`RingShader.kt`: the arc graded to a
  needle at its head, the dial's ticks, the heat and beat of an interval's last seconds), and the clock's ink
  (`CLOCK_SKSL`, painted into the digits as a mask), and a `Shockwave`'s front and wake (`SHOCKWAVE_SKSL`, a ring and
  its echo where there are no shaders). A ring is a dial when handed a `RingDial` (`RingDial.kt`: the
  interval's seconds and whether the ring drains or fills), which gives its ticks (`dialTicks`), the heat of its
  last seconds (`Motion.URGENT_SECONDS`) and their beat, all pure functions of the ring's own progress. Handed a
  `RingZone` (`RingZone.kt`, `rememberRingZone` of the live heart rate) the ring has a bezel too: the ticks on the
  track etched in the zone's colour and each carried on outside the band from a hairline round it, bolder and longer
  the higher the zone, the arc left the time's alone; the workout's ring takes it (`WorkoutReadout.kt`), and Lift's
  EMOM and density pages' (`TimedBlockScaffold`'s `zone`, from `SessionRoute`'s `rememberTimerZone`). A card's sheen is one more (`SHEEN_SKSL`, `Tilt.kt`: `Modifier.tilting` leans a card under the
  finger and `sheen` slides a band of light over it, flat under reduced motion), Settings' icon cards'.
- **Icons and launch**: every app icon and the iOS launch image are generated by
  `uv run --with pillow tools/generate_icons.py`; edit the script, not its outputs. iOS's app icon alone is
  rendered: `tools/render_icon_3d.py` models a kettlebell with the mark's ring on its face in Blender (the mark's
  arcs, hand and hub, `PhaseColors`' colours) and composes the light, dark and tinted icons, and the foreground of
  Android's adaptive icon (`mipmap-*/ic_launcher_foreground_3d.png`, inside the safe circle; its 1024 px master in
  `tools/icon3d/`). Android's background, monochrome layer and splash mark stay the flat mark's.
  The flat mark is the app's other icon, picked in Settings' Appearance group ("App icon": Kettlebell or Ring,
  each a card as the Home Screen shows it, `AppIconPicker.kt`: a `Squircle` that tilts with a sheen, the bell from
  `generate_icons.py`'s copy of the render's foreground, `app_icon_kettlebell.png`, the mark drawn in code, and
  where picking closes the app a pill under them saying so)
  through `AppIconSwitcher` (`core-platform`, bound in `corePlatformModule`; its `icon` null, as on the desktop,
  shows no row; nothing of the choice is stored, the platform keeps it). iOS's is an alternate icon set,
  `AppIconRing.appiconset` (`generate_icons.py`'s, listed in the Xcode project's
  `ASSETCATALOG_COMPILER_ALTERNATE_APPICON_NAMES`), set with `setAlternateIconName`, which iOS says in an alert of its
  own. Android's is which launcher `<activity-alias>` is enabled: `.MainActivity` (the kettlebell, enabled as
  installed, the name the activity had so a pinned icon survives the update) and `.MainActivityRing`
  (`ic_launcher_ring`), both over `AppActivity`, which only the app starts by name. Disabling the alias the task was
  opened through ends the task, so the app closes a moment after a pick (`closesApp`, which Settings asks about
  first); the process lives on. So nothing may hold a launcher entry's name: `openAppIntent` names the activity
  behind it, as `ShortcutActivity` does. A third icon is an `AppIcon`, an alias, an icon set and a label. Settings' "Battery use" row, under Keep
  screen on, is Android's alone the same way: `BatteryCheck` (`core-platform`, bound in `corePlatformModule`; its
  `read()` null, as on iOS and the desktop, shows no row) says whether the system holds the app unrestricted,
  optimized or restricted, read again each time Settings comes back on show, and the row opens the app's page in
  the system's settings. The app never asks for the exemption itself (no `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`). The animated intro
  (`interval/interval-ui/src/splash/`) draws the same mark in code (`IntervalMark.kt`, keep its numbers in step) and
  opens on exactly Android's splash and iOS's launch screen, so the hand-off is seamless.
- **Platform code**: `expect`/`actual` in `src/` + `src@<platform>/`. Prefer an interface injected via Koin
  over `expect class`. The desktop is the development harness, not a platform users get: a platform feature (health, sensors,
  notifications, widgets, the app icon) needs no desktop actual beyond a no-op (`NoHealthStore`, `NoClassSensor`).
- **The workout off screen**: the running workout is `WorkoutSession` (`interval-workout`, a Koin single), not
  its ViewModel, which only maps `WorkoutSession.state` (a `WorkoutRun`, pure, its changes worked out there) to
  `WorkoutUiState`. Its `WorkoutTicker` ticks from `realElapsedTime` (counts through sleep) and
  `WorkoutEngine.tick` takes a step of any length, so time away is caught up, never capped; `WorkoutRecorder`
  keeps a finished one in History and the health store. Its course is saved as `WorkoutProgress` in the repository
  at each change and restored by the `Workout` route's id (`WorkoutSession.open`). It ends when the `Workout` key
  leaves the back stack (`App.kt` calls `leave()`), or the task is swiped away, not when the screen is destroyed. On
  Android `BackgroundWorkout` starts `WorkoutService` (`interval/interval-platform/src@android/platform/`, declared in
  `androidApp`'s manifest as `specialUse`), which reaches the session as the `ActiveWorkout` port (`KoinComponent`):
  it shows its `status` and its Pause and End act on it. iOS schedules a local notification per phase change ahead
  (`WorkoutEngine.upcomingChanges`, pure, through `ActiveWorkout.upcomingChanges`) as the app leaves the screen,
  and drops them on return; its actual says why not background audio. It is a Live Activity too, from `start()`
  (iOS starts one only with the app on screen) to `stop()`: `workoutActivity` (pure, `interval-platform`) times the
  interval and the whole workout from the changes ahead, which the system counts down alone; suspended, the app
  can't change it, so past the interval's end it is stale and says to open the app, the workout's clock and bar
  still right. The notifications stay: an activity makes no sound. Its Pause (or Resume) and End are App Intents
  (`apps/iosApp/shared/WorkoutIntents.swift`, `LiveActivityIntent`s, which run in the app's process) calling
  `WidgetFeed.kt`'s `toggleWorkoutPause`/`endWorkout` on the `ActiveWorkout`; both, like the notification's, catch
  the ticker up first (`WorkoutTicker.catchUp`), since a woken app's ticker hasn't ticked since it left the screen,
  and a resume with the app away schedules its notifications again. Desktop keeps nothing.
  Lift's timers go the same way. A session is started by whatever pushes `Lifting` (`SessionStore.startSession`:
  Train's Strength pillar, History, the shortcut in `App.kt`), never by `SessionViewModel`, which only reads; its page
  restored with no session behind it closes (`sessionGone`). A session carries its program and day
  (`LiftSession.program`, `day`), and the day it is comes from them among every program (`List<Program>.dayOf`,
  `programDay` in `TodayPlanEditor.kt`), not from the one followed: so a free session may take a day of any program
  from "Do a program day" under its Next set card (`ProgramDaySheet`, `SetStore.setProgramDay`), numbered by
  `Program.pickedDayNumber` (the followed program's next day when it is that one, else the last time the day came
  round, so the program's place stays). The rest, an EMOM, a hold and a density block
  (`DensityRunner`, its page `DensityScreen`, rounds logged as they are tapped and the clock called aloud) are `SessionTimers`
  (`lift-session`, a Koin single), not `SessionViewModel`, which starts them and shows their `state`. They time by `realElapsedTime` (core's
  `corePlatformModule` binds it for both sides), tick only while one runs, beep and log as they go, and end with
  the session (finish, discard, Leave), when the `Lifting` key leaves the back stack (`App.kt`, through the
  `ActiveTimers` port) or when the task is swiped away. Whichever runs is kept off screen through `SessionKeepAlive`
  (`lift/lift-platform-api/src/platform/`, a `TimerRun` with its end): Android's `TimerService` holds the CPU awake and
  counts the run down in a notification while the timers beep; iOS schedules one notification for the run's end and
  shows the run as a Live Activity (`liftActivity`, counting down to its end); desktop nothing. The run going is saved on the session in progress (`SavedTimer`, its `timer` column) at each
  change of course, and `SessionViewModel` restores it once as the session opens, by the wall clock (one over meanwhile is
  dropped, never played out); it does so from the screen because only an app on show may start the service. The
  Log sheet's draft is in the entry's `SavedStateHandle`. The notification helpers both services share are
  `core/core-platform/src@android/platform/Notifications.kt`.
- **Time caps**: a `Block` that is `capped` (the first block's flag is `IntervalConfig.capped`) is as many rounds as
  you can in its `workSeconds`, whole minutes: it runs on the engine as one work interval, so `Course` and the engine
  need nothing of their own, but for `Cue.Left` at five minutes and one left. Its rounds are taps, held on the run
  (`WorkoutRun.capRounds`, a `CapRound` each: the block and the millis into it, pauses out, never a moment, so an
  export keeps them), taken only in a running cap's work (`WorkoutSession.roundDone`, `undoRound`), saved at each
  tap, since a tap is no change of course, and spoken as the cap ends (`Speech.CapOver`, "Time. 14 rounds. Rest").
  A cap takes no Back nor added time. History keeps them (`HistoryEntry.capRounds`, the `cap_rounds` JSON column, Room
  18; null is none counted, a hand-logged one, so it is never a best of none); the best is `bestRounds` among the
  same shape. A cap is never asked about snatches (`asksSnatches`), nor shaped like a flow. The screen's part is
  `WorkoutCap.kt` (`CapNow`, `CapResult` in `WorkoutUiState`); the Timer switches to one on Work's sheet, the editor
  per block.
- **Sparring**: a workout is sparring by its activity alone, `Activity.Grappling` (`IntervalConfig.isSparring`,
  `timer/Sparring.kt`), so nothing of it is stored beside the config and `sameShape` still names it. Mat rounds is
  one, and a BJJ day's card on Today offers the timer (`TodayPlan.sparring`: BJJ still to log, or logged):
  `SparringRow` opens `SparringSheet` (interval-today), which sets a `SparringSetup` (a round 2 to 10 minutes, the
  rest 30 s to 2 min, 1 to 12 rounds), kept as `AppSettings.sparring` (DataStore, exported in schema 16's entry)
  and put on the Timer by `HomeViewModel.startSparring`, started as any preset from Today is. On the engine a round
  of it (`WorkoutState.inSparring`) starts by its number (`Cue.PhaseStarted.round`), has no halfway, calls its last
  minute when longer than two (`Cue.Left(1)`) and warns of its last ten seconds (`Cue.Warning`); `playCue`, told
  `sparring`, plays `Beep.Bell` where a round starts ("Round 3", "Last round": `Speech.Round`) and where it ends,
  and `Beep.Warning` for the ten seconds. The phase reads "Roll" on screen and in the notifications
  (`WorkoutStatus.sparring`). A finished one with two minutes of work in it is the day's class:
  `WorkoutRecorder.finished` logs `Sport.Bjj` on the day it started unless that day has it (`WorkoutRun.classLogged`,
  which the summary says with Undo, `WorkoutSession.unlogClass`), and the health store gets it as
  `HealthWorkoutKind.MartialArts`, its rounds `HealthMove.Other` (a martial arts session takes no interval
  segment). In the week's split it is the sport's day, not conditioning (`TrainingDay.sparring`, `conditioning`,
  `IntervalConfig.kind`), and a BJJ day's `matSeconds`, which Lift's grip load goes by, is the larger of a recorded
  class's rounds and the day's sparring work (`IntervalActivityAdapter`). `withPreset` never carries the activity
  over to a preset that names none, and Set up plans no Mat rounds as a conditioning day.
- **Mobility flows**: a `Flow` (`interval-domain`, `timer/Flow.kt`) is a list of `Move`s, each named, timed, with
  a one-line cue, done on each side in turn when `sided`. It runs on the interval engine as the sequence
  `Flow.config` is (a move a block, a side a round, `Flow.SIDE_CHANGE_SECONDS` between sides and
  `MOVE_CHANGE_SECONDS` between moves), so nothing about a run is stored: the `Workout` key carries the flow's key
  for a new one (`WorkoutSession.open(id, flow)`, which leaves the Timer's settings alone), and everything after
  knows it again by its shape and its `Activity.Mobility` among the flows `FlowStore.flows` holds, the shipped ones
  (`BuiltInFlows.kt`) then the user's own (`flows.matching(config)`: the screen's `WorkoutUiState.flow`, the cues,
  the notification's `WorkoutStatus.flow`, a finished one's name through `nameOf(config, flows)` and History's
  `WorkoutNames`, the starts that run one as itself through `flowKeyOf`). `configDescription`'s "6 moves" goes by
  the shape alone (`isFlowShaped`), so a deleted flow's workouts still read as mobility. So no two flows may share
  a shape: `FlowTest` holds it of the shipped ones, and the editor refuses to save a draft that clashes with any
  flow or preset (`FlowDraft.clash`). A flow the user builds (`FlowRepository`, the `flow` table, its moves one JSON
  column) carries the `id` it is stored under and a key made of it (`ownFlowKey`); it is built in `FlowEditor` (an
  app key: new, `copyOf` a shipped one's key, or `id`) from the library's mat moves and floor holds, their name and
  first cue copied in as text, or moves typed in, and is exported (schema 8) and matched by name on import. A move
  that is one of Lift's exercises carries its key (`Move.exercise`, a plain string, no part of the shape; the Pilates
  flow's moves, and one picked from the library; stored in the moves' JSON and exported since schema 12): the
  interval side resolves it through `interval-ui`'s `Move.builtIn`/`Move.demo` (over `lift-ui`, which a ui module may
  take of the other side) and shows it by Lift's figure, a still at the end of its row (`FlowMoves`, `MoveThumb`), its
  page in place of the flow's on the sheet and Today's look before Start (`MoveDetail`: the words, then lift-ui's
  `Demonstration`, the card the exercise page shows), and the figure running in a band between the move's name
  and the ring (`MoveFigureBand`, `FlowFigure` in `WorkoutFlow.kt`; its room kept for the whole run when any move
  has one, `FlowNow.figures`; held while paused; a tap opens the page as a sheet). A stretch, which no built-in is
  yet, shows its words alone. A flow's words are
  data, like a built-in preset's name, so they can be spoken: `playCue` takes the `FlowStep` and says "Next:
  Cat-cow", "Left side", "Switch sides" (`Speech.NextMove` and the rest), with no halfway. The screen's part is
  `WorkoutFlow.kt`; the notifications' is `FlowStatusText.kt` (`interval-platform`). It is written to the health
  store as stretching (`HealthWorkoutKind.Mobility`). Train's Mobility pillar (`interval-mobility`) lists them and
  starts one from its sheet (`startWorkout(clock, flow)`, `BackStack.kt`). A finished flow is an ordinary
  `HistoryEntry`, so every week count has it already; the week's split says how many were mobility
  (`WeekGoal.mobility`, by the activity), and one repeated or planned starts as the flow again (`flowKeyOf`, which
  the Today and History routes ask before they put anything on the Timer). Today offers the longest flow that fits
  the minutes picked after the presets (`fitting`), and on a day with a sport still to log leads with the one for
  before it (`flowBefore`: the wrists before climbing, "Before rolling" before BJJ, the hips and shoulders before
  the rest).
- **Set up**: one page (`apps/app/src/weeksetup/`, the `WeekSetup` key) that asks what else you train, on which
  days, which bells you own and how long a session is, shows the week those come to and builds it. It lives in
  `app` because building writes four stores across both sides (`PlanStore`, `SettingsStore`, Lift's `GearStore`
  and `ProgramStore`), which no feature may reach together. Its two decisions are pure: `starterProgram`
  (`lift-domain`, `StarterProgram.kt`) picks among the built-ins one bell is enough for (`Program.oneBell`: no
  lift with two bells, none under a bar, with a dumbbell or against a band, none that needs a bar to hang from or a bench;
  `StarterProgramTest` pins the set, so a new built-in says which side it is on; never one of `retiredPrograms`,
  the built-ins `programCatalogue` no longer offers but whoever follows one keeps, since a program is stored by its id;
  `ProgramsTest` pins what it offers, a short list a family, each with its line of who it is for, `programFor` in
  lift-ui, and those with a lift under the bar (`Program.barbell`: the Barbell family's, and the Functional family's
  all-rounder, `FunctionalPrograms.kt`, CrossFit's way: a lift, a superset, a finish against the clock) shown on
  the Programs page only with a bar owned, `programCatalogue(bar =)`, or on a tap,
  as those that ask for dumbbells are only with a size owned, `dumbbells =`: the Dumbbell family's two, and
  `BarbellAndDumbbells`, the Barbell family's one that wants both), or with a pair of bells owned
  (`GearStore.pairs`, asked under the bells) those two are enough for (`Program.pairOfBells`), those whose longest
  day fits the session, a grappler's first for BJJ (`BjjKettlebell` with a pair, else `BjjOneBell`, once it fits), then a beginner's,
  then any; with no bell, a bar picks `BarbellFiveByFive`, dumbbells `DumbbellFullBody` (the one that needs no
  bench: `needsBench`, which a bar owned waives) and both `BarbellAndDumbbells` once it fits; `buildWeek` (`BuiltWeek.kt`) puts the sport on its days and the program's on the free ones, spread
  evenly with a rest day left (`spreadWeekdays`, interval-domain, the Plan sheet's too), beside either of those two (`grapplersPrograms`)
  with the sport on two days or fewer the 15:15 preset (`snatchIntervals`) on a third (`conditioningDay`), only
  for someone who has snatched (a snatch set in Lift, a 15:15 in History, or one planned every week already:
  `buildWeek`'s `snatched`, which `WeekSetupViewModel` reads from both sides; a conditioning-only climber gets an
  ordinary preset, never the hangboard), and
  says which plans a rebuild takes off first (the weekly days of the sport it opened with and of the program, and
  beside that program the weekly 15:15; everything else planned stays and its weekdays are taken). `WeekSetupViewModel` keeps the answers in its entry's
  `SavedStateHandle`, opens on what stands, and builds once: it never calls `ProgramStore.follow` while a program
  is followed, since following restarts it. The session's length is `AppSettings.sessionMinutes`, which Today's
  pick by time opens on (`HomeViewModel`, until a length is picked by hand). Today's empty card, the empty Log's and Settings'
  Plan group open it, and a new install comes to it through the welcome, once: `AppContent` starts the back stack
  at `TodayTab, Welcome` when it is Set up's turn (`isSetupTurn`, `FirstRun.kt`: the app offers it, the open is a plain one
  rather than a shortcut's, and `AppSettings.setupOffered` is unset) and there is nothing in the app
  (`nothingYet`: no workout, sport day, plan, preset, goal, session, program or bell), and marks the turn taken
  either way, so someone who had the app before never meets it unasked. The welcome (`apps/app/src/welcome/`, the
  `Welcome` key) is one entry of four pages, the one shown kept by `rememberSaveable`: the opening page, then a
  page each for Today, Train and Log, each an example drawn from the tab's own parts that takes no tap
  (`WelcomePages.kt`). The system's Back steps a page back; its last page and Skip put Set up in its place
  (`replaceTop`), so Back and Skip there land on Today. The same open turns on Today's First week card
  (`AppSettings.firstWeek`, not in the export; `today/FirstWeek.kt`, `FirstWeekCard.kt` in `interval-today`): its
  steps are worked out from the plan, the log and Lift (`firstWeek`: the week built, a workout or session done, a
  flow followed and, with a sport planned or logged, a day of it logged), nothing of them stored, and Hide
  (`HomeViewModel.hideFirstWeek`) turns it off for good. `App()` passes `offerSetup = true`;
  `AppContent`'s default is off, so every whole-app test opens on Today unless it asks (`appTest(firstRun =
  true)`, `acceptanceScenario(firstRun = true)`). An import of settings sets `setupOffered`, which is not in the
  export.
- **Health Connect**: `HealthStore.record` takes a `HealthWorkout` (core-platform's `Health.kt`): `WorkoutViewModel`
  builds one from the course it keeps (`CourseSpan`s in `WorkoutProgress`, so a restart loses none) as the workout
  ends, `FinishSession` (`lift-session`) from the session's sets (`HealthWorkouts.kt` in each); each is written
  again with its summary's words, the workout's as the summary goes, the session's once they settle (`SessionHealth`). Android's `HealthConnectStore`
  writes an exercise session with segments and a total-calories record, keyed by the workout's id, and checks its
  permissions before every write. It reads two things: `latestWeightKg` (the last 30 days), which Settings' weight
  sheet offers as a button and never takes on its own, and `heartRate(start, end)` (a watch's, average and peak),
  which a summary and a finished workout's or session's page ask for each time they come into view until one is
  found, then keep on the entry (only an app on show may read, and a watch syncs late). Connected means the two
  write permissions; each read is asked on the same sheet but is a leave of its own, so refusing it (or having
  connected before it was asked) keeps the writes and shows nothing read. Settings' row connects through `rememberHealthConnector` (the
  sheet is Health Connect's) and disconnects by revoking. The manifest declares the four permissions and
  `PrivacyActivity` (the policy, `about/PrivacyScreen.kt`, also under About), which Health Connect opens for its
  rationale. Play's Health apps declaration must list the same four data types. iOS's `HealthKitStore` does the same
  through a back-dated `HKWorkoutBuilder` (sync identifier and version, so a rewrite replaces); the app carries the
  HealthKit entitlement (`apps/iosApp/src/iosApp.entitlements`) and both `NSHealth…UsageDescription`s. iOS can't
  revoke, so its switch off is the app's own (user defaults), and one refused on HealthKit's sheet is sent to the
  Health app. Screens name the store by core's `healthStoreName`, never a literal.
- **A class on a heart-rate sensor**: `ClassSensor` (`interval-platform-api`) is the port: `status` (Unavailable,
  Unpaired, Paired, Recording), `pair`, `forget`, `startRecording`, `sync(keep)`, each reaching the sensor for as
  long as it takes and letting it go. A sync hands the recording to `keep` and clears the sensor only once that
  returns, so `HistoryStore.keepClass` suspends until the row is written and throws if it wasn't. Android's is `PolarClassSensor` (`interval-polar-platform`: any strap or armband that
  speaks the standard Heart Rate service, one paired at a time, found by Android's own scan (`AndroidHeartRateLink.scan`)
  and kept by its Bluetooth address, with two in reach the one picked on Settings' "Which sensor?" sheet (`pair(choose)`, the scan going on a few seconds past the first heard);
  its heart rate live over GATT (`HeartRateStream` over `AndroidHeartRateLink`); a Polar Verity Sense or H10, told apart
  by its name, records a class through Polar's coroutine SDK, each model's way a `PolarRecorder` in `PolarRecorders.kt`,
  the SDK's work keyed by Polar's own id for it, which `deviceConnected` maps the address to; any other is
  `SensorStatus.Paired(recordsClasses = false)`, which Settings words and Today offers no class for; the live stream giving
  way to a recording's start or its sync: the Verity's offline
  recording of the heart rate and the accelerometer on the sensor's own memory, the H10's one exercise of the heart
  rate a second alone, so its rounds go by the heart rate, started when Record is tapped; which sensor is the app's, and since when it records, in preferences of its own; unavailable below
  Android 12, so the manifest asks `BLUETOOTH_SCAN` flagged `neverForLocation` and `BLUETOOTH_CONNECT` and no
  location, and takes out the companion-device permissions the SDK declares). iOS binds `StreamingSensor`
  (`interval-platform`, common, its tests over a fake radio): any strap paired by CoreBluetooth's scan and streamed
  over `IosHeartRateLink` (`core-platform/src@ios`), known by its peripheral's identifier, `Paired(recordsClasses =
  false)` whatever it is, foreground only (no Bluetooth background mode, so locked it drops and connects again on
  return), its prompt raised by the first pairing (`NSBluetoothAlwaysUsageDescription`); desktop binds
  `NoClassSensor`, and tests `RecordingClassSensor` (`interval-testing`, Unavailable until a test offers one, with
  `sparringRecording` a class to hand it). The R8 release build has paired, streamed live, reconnected, recorded and synced on a real Verity Sense
  and H10, though not yet a whole class, and both strap journeys (Android's GATT and scan, iOS's CoreBluetooth) were
  run on real phones (2026-11-22; what is left, docs/backlog.md). A sync hands its `keep`
  a `ClassRecording` (`interval-domain`, `model/SportClass.kt`: a `ClassSample` every five seconds, the heart rate
  and how much the arm moved, reduced from the raw readings by `classSamples`), which `HistoryStore.keepClass`
  stores (`sport_class`, Room 19, the samples one JSON column, `ClassesJson.kt`; known by the moment it started,
  so one synced again replaces itself; exported in schema 14) and `HistoryStore.classes` reads back as
  `SportClass`es with their rounds, found afresh at each read by `detectRounds` (`timer/Rounds.kt`, pure: the
  stretches of two minutes or more with the heart rate in the upper half of the class's own range, split where
  the arm goes still for thirty seconds, each with its drop 30 and 60 seconds after; its constants are a first
  reading), so nothing of a round is stored and a retuned detector reads old classes anew. Settings pairs and
  forgets (`SensorSettingsViewModel`, its row in the "Body and heart rate" group, shown unless Unavailable); Today's `ClassSensorCard`
  (`interval-today/sensor/`, `ClassSensorViewModel`, its events said as notices) offers Record class on a day
  with a sport still to log and Sync class while one is on the sensor (`TodayPlan.sensorCard`), asking Bluetooth's
  leave first; a sync keeps the class, logs its sport's day (the day it started) and opens `ClassDetail` (an app
  key, by the moment it started) in the Log: `ClassDetailScreen`, the heart rate drawn with a band a round
  (`HeartChart`) and a row a round. In the Log a sport's row with a class says its rounds and opens the page
  (`sportLines`, `ClassRow`); deleting the recording leaves the day logged.
- **The heart rate, read**: what a sensor's samples say is worked out, never stored. A workout's and a session's
  are five-second averages from the moment it began (`HeartRateSampler.restore(origin, kept)`: a sample's place
  says when it was, 0 until the sensor first read) of every reading the sensor sends (`LiveHeartRate.readings`,
  a number the same as the last too, which `reading`, a `StateFlow` for showing, passes over), kept on the run as they come (`WorkoutRun.liveSamples`, saved
  in `WorkoutProgress.heartRateSamples` at each change of course, so a restored workout goes on from them;
  `SessionClocks.liveSamples` for Lift, kept on the session in progress every half minute, `SetStore.saveLiveSamples`
  into its `heart_rate_samples`, and gone on from as its page opens again). The zones are a share of the max heart
  rate, or once `BodySettings.restingHeartRate` is set of the reserve between it and the max (`heartRateZone(bpm,
  maxBpm, restingBpm)`, `zoneCutoff`, core-platform's `LiveHeartRate.kt`): the maths takes the resting rate as a
  parameter, and everything drawn reads it from `LocalRestingHeartRate` (core, provided once in `AppContent`),
  beside the `maxBpm` it is handed. `HeartInsights.kt` (core-platform, pure) holds the rest: `recovery(samples,
  rests)`, the drop over the minute (or half minute) after each work, with `Recovery.trend` (holding, or fading
  when the last rest brought it down markedly less than the first); `heartLoad`, minutes in each zone times the
  zone's number; `peakAbove`, a peak over the set max, which the Log page offers as the new max
  (`WorkoutDetailViewModel.useMaxHeartRate`). The rests come from the run's own course on the summary
  (`WorkoutRun.rests`, a pause between two works part of the rest) and from `HistoryEntry.rests()` in the Log, which
  answers only for a workout run straight through (no pause, skip, added time or early end), since nothing else
  says where a stored one's rests fell. Mid-workout the zone scale under the ring turns to the trace so far at a
  tap (`WorkoutHeart`, `LiveHeartTrace`, work intervals shaded by `WorkoutRun.liveMarks`); Lift shows the heart on
  a card under its tiles (`HeartCard`), a badge on the EMOM and density pages, and the rest band says how it
  stands (`RestHeart`: high, easing, ready at zone 2 or under, which advises and never moves the clock). A class's
  page draws the same `HeartRateChart` (its `marks` the rounds) and `ZoneBreakdown`. Lift's readiness takes what
  each day cost the heart (`HeartLoad`, `heavyHeartDay`: today or yesterday half again a usual training day's of
  the four weeks before, `ReadinessReason.HeartLoad`, after what was said of a day): the interval side's through
  `IntervalWorkout.heartLoad` and `SportDay.heartLoad` (`heartLoads`, lift-api; the app's adapter works them
  out), Lift's own by `List<LiftSession>.heartLoads` (lift-data, which has core-platform; lift-domain has
  nothing). A recorded class weighs on the grip by the time its rounds came to (`SportDay.matSeconds`,
  `grapplingGripLoad`: half to twice the flat 300). The sensor's battery is `ClassSensor.battery`, heard as the
  sensor connects and kept between (`FEATURE_BATTERY_INFO`), on Settings' row and, under
  `LOW_SENSOR_BATTERY`, on Today's card. The paired sensor is on every tab too, beside the gear: the app's
  `WithSensorPulse` (`apps/app/src/ui/SensorSheet.kt`, round `AppShell`) holds the stream while the app is on show
  with one paired (a workout or session keeps its own hold) and provides `LocalSensorPulse` (core), which
  `SettingsAction` draws before the gear as `SensorPulseBadge`: the heart beating in its zone's colour and the
  number, a dim still heart while it isn't read, "Rec" while it records a class, a dot for a low battery, nothing
  with none paired. So no tab knows of a sensor. A tap opens `SensorSheet`: the name, the rate and its zone or why
  there is none, the battery, and the way to Settings.
- **Reminders for the plan**: `AppSettings.reminderMinuteOfDay` (set on Plan, null is off). `PlanReminderScheduler`
  (`interval/interval-history/src/plan/`, an eager single) recomputes `plannedReminders` (the next 14 days with a plan
  still open, from `TrainingLog.upNext`) on every change and at midnight, and hands the whole set to
  `PlanReminders.schedule`, which replaces what is pending: Android arms one inexact alarm per day
  (`PlanAlarms`, a single in the container, recording the days so it can cancel them), iOS one calendar-triggered
  local notification per day (the workout's notifications remove only their own identifiers, and leave
  `PLAN_REMINDER_DAYS` of the 64 pending slots free). Words come from `reminderWords`, the same on both. Android's
  alarm carries only its day: `PlanReminderReceiver` (a `KoinComponent`) asks the scheduler, as
  `PlanReminderSource`, for the day's reminder as the plan now stands, words and posts it, then has it
  `reschedule()`, which moves the 14 days on with the app never opened; a reboot or clock change reschedules too.
  iOS words its notifications as they are scheduled, and its window moves only while the app runs. `AskToShowNotifications()` (core's `SystemServices.kt`) asks for the
  permission on Plan while it is on, as a workout starts and at a Lift session's first rest. iOS shows a reminder
  due with the app open (`willPresent` in `iosApp.swift`, by its `plan-reminder-` prefix) and nothing else then.

## Testing

Strategy, commands and limits: [docs/testing.md](docs/testing.md).
- **Run only what the change can break.** While iterating, one class: `./kotlin test -m <module> -p jvm
  --include-classes '<fqn or pattern>'` (or `--include-test` for one method). Before a commit, the modules you
  touched and those that depend on them (`./kotlin show dependencies`), `-m` each, then
  `./kotlin check lint detekt`. The whole JVM run (`./kotlin test -p jvm`) and `./kotlin build` come once, when
  the piece of work is done, not after every edit. `-p android` repeats every common test on a second JVM and
  `./kotlin build` links iOS for minutes, so neither is a loop: CI runs both on every push. The acceptance
  specs are the slow half of the JVM run (`--exclude-classes '*AcceptanceTest'` leaves them out, or run only
  the journey's own spec with `--include-classes`).
- A test lives in the module of what it tests: logic and ViewModel tests in its `test/`, which runs on JVM,
  Android and iOS. Kotlin/Native rejects
  a backticked test name with a comma in it ("name contains illegal characters"), and only the full
  `./kotlin build` compiles the iOS tests, so keep commas out of common test names.
- **Compose UI tests go in `test@jvm/` only.** Common tests also run as Android local tests,
  where `runComposeUiTest` fails (no Robolectric). A screen test drives its stateless `XScreen` in the
  feature's module; Lift's flows (`liftAppTest`) live in `lift/lift-nav/test@jvm/`, the app's (`appTest`, over
  `AppContent(testKoin())`) in `apps/app/test@jvm/`.
- **Acceptance tests (ATDD)**: every journey that needs no device has a spec, the interval side's in
  `apps/app/test@jvm/acceptance/` (`acceptanceScenario`, `IntervalAcceptanceDriver`), Lift's in
  `lift/lift-nav/test@jvm/acceptance/` (`liftScenario`, `LiftAcceptanceDriver`). A user-facing change starts with
  a failing spec or step (outer loop), then unit tests drive the logic (inner loop); a change to a
  journey's behavior updates its spec and its `.xml` together. Driver rules: docs/testing.md.
- Use `androidx.compose.ui.test.v2.*` and the harness in `core/core-ui-testing/src@jvm/ui/UiTestHarness.kt`:
  `runUiTest(Window.X)`, `setThemedContent`, `waitForText`, and `StateRestoration`. Desktop's
  `StateRestorationTester` is not implemented.
- Fakes live in the `*-testing` modules (`core-testing`, `interval-testing`, `lift-testing`; the UI harness
  in `core-ui-testing`), ordinary
  libraries a module lists under `test-dependencies`; `testKoin()` in `apps/app/test/fakes/`. Never load
  the real platform module in tests.
- On-device end-to-end flows are android-CLI journeys in `journeys/*.xml`, run by an agent on
  `amper-37`, not in CI.
- **CI's iOS tests are tiered**: a push links only the quick shard (line 1 of `tools/ios-test-shards.txt`,
  the pure domains); every shard runs nightly, on tags, on `gh workflow run CI --ref <bookmark>`, and on a
  push touching `src@ios/` or the build (`tools/ios_test_plan.py`). So a native-only failure in a feature
  module's common tests can surface a night late: run `./kotlin build` once before calling work done.

## Gotchas

- **`allWarningsAsErrors` is on everywhere.** Opt in per file (`@file:OptIn(...)`), **never** with module-wide
  `optIns`. Since toolchain 0.13 a module's flags reach the Kotlin/Native cache build of every dependency, and
  an unresolved marker there fails the iOS link. Only a full `./kotlin build` catches it; `-p jvm` passes.
- **`compose-stability.conf`** (the root) tells the Compose compiler that the pure domains' types
  (`dev.justinsmith.interval.timer`/`.model`, `dev.justinsmith.lift.domain`), read-only collections and a few named
  classes are stable, so a composable handed one compares it by equals and skips. A class in those packages that
  gains a public `var`, a mutable collection or an array, or an open class or interface, must come out of the
  file. `templates/compose-stability.module-template.yaml` passes it, on the JVM and Android only: Kotlin/Native's
  compiler runs from its distribution in the user's cache, where the relative path finds nothing, and the
  warning fails the build. So iOS still compares those by instance, and a ViewModel that rebuilds a state hands
  on the lists that came out equal (`keptFrom`, interval-history). A new module that enables Compose applies
  the template (`compose-lib` does).
- **Moving files between modules can leave the Kotlin/Native incremental cache stale** ("File … is not found
  in cache … per-file-cache" on an iOS compile). Delete `build/tasks/*/kotlin-native-ic-cache` and build again;
  not `./kotlin clean`.
- **A sealed type can't be extended from another module**: `Tab` is a plain interface for that reason. An
  `internal` declaration another module needs becomes public.
- **`-Xexpect-actual-classes` is on in the data modules** (through `room-lib`) for Room's KSP-generated
  `actual object XDatabaseConstructor`; without it the Beta warning fails the build.
- **Room's `sqlite-bundled` is pinned separately**: keep it at the version `room-runtime` resolves
  (`./kotlin show dependencies -m interval-data`) when bumping Room.
- **`kotlin.test.BeforeTest` in a library's main sources** (core-testing's `MainDispatcherTest`) needs
  `$kotlin.test.junit5` on the JVM and Android, not just `$kotlin.test`.
- **Desktop needs `kotlinx-coroutines-swing`** (already in `desktopApp`). Without it `Dispatchers.Main` is
  missing and `viewModelScope` crashes at runtime.
- **detekt is 2.0 alpha** (`dev.detekt`), and `compose-rules` is built against one exact detekt version: bump
  the two together. `detekt.yml` holds only overrides of detekt's defaults and is validated, so an unknown
  key fails the check. Rules run without type resolution (`--analysis-mode light`). Suppress with
  `@Suppress("detekt.RuleName")`. HTML/SARIF reports land in `build/tasks/_<module>_detekt@detekt-plugin/`.
  Its package rule takes `dev.justinsmith.interval` as the root and excludes `lift-*` (Lift's root is `dev.justinsmith.lift`).
- **The lint plugin needs `slf4j-nop`**: ktlint's rules bind kotlin-logging to slf4j at class-init time.
- **An edit to `apps/androidApp/proguard-rules.pro` doesn't rerun R8**: the release task doesn't take the file as an
  input. Delete `build/tasks/_androidApp_buildAndroidRelease` and build again (docs/release.md, the R8 smoke test).
- `./kotlin clean` deletes the tracked `apps/iosApp/module.xcodeproj/xcshareddata/xcschemes/app.xcscheme`; the next
  iOS build fails once, regenerates it unchanged, then passes.
- iOS `ViewController()` is PascalCase on purpose (Swift calls it by that name) and is suppressed for ktlint.

## Version control: jj, colocated with git

`.jj/` sits beside `.git/`. Use `jj` (`jj st`, `jj describe`, `jj new`, `jj git push`). A detached git HEAD
is normal; don't "fix" it or create git branches.
