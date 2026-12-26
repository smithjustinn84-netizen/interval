# Modules

Every module of the build, one level deep under a folder per side, with what each holds. `./kotlin show modules`
lists them with their `description:`; the layering they keep is in [Architecture](architecture.md) and enforced by
`tools/check_module_rules.py`. CLAUDE.md keeps a one-line summary of each; this is the full map.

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
                     `BatteryCheck` (`BatteryUse.kt`: Android's battery setting for the app, read for Settings),
                     `NotificationCheck` (whether the system shows the app's notifications, for Settings too), `HealthStore` (`Health.kt`: the workout both sides hand it as they finish;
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
                     `timer/Sparring.kt`), a class on a sensor (`SportClass`, its `ClassRound`s and their
                     `RoundTags`, `model/SportClass.kt`; `detectRounds`, `timer/Rounds.kt`); over `core-time` alone, neither `core` nor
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
                     workout; how a day done, planned or missed is marked, here and on Today, `DayMarks.kt`), Trends (`trends/`: `trends` pure, the last 12 weeks of both logs, recovery, records by
                     `recordMoments`, which the Log's Records filter takes too, the tests, and a class's rounds a
                     week and their tags, `TrendsRounds.kt`; the `Trends` key, opened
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
                     and how far through it, on its plate (`ProgramPlate.kt`), on a taxed day why and its Easier today switch (`LiftReadiness`, as
                     Today has it); Beside the mat and the wall, `suggestedPrograms`, only for someone on the mat or
                     the wall (`IntervalActivity.matOrWall`), else Programs with All programs alone, each opening the
                     `ProgramSheet` key; On your own, a free session and the tests; Exercises and equipment;
                     Lately, the last session and the balance, `MuscleBalance` in
                     lift-domain), the gear (bells, bar, bands, records) and the tests (`tests/`: `TestsRoute`, each
                     test's last result, and its sheet, the bell and the attempts with it, which starts one through
                     `SessionStore.startTest`)
  lift-session       the session (log sheet, EMOM, hold, density and rest timers under `SessionTimers`, plan sheets,
                     summary, its week's ring in `SummaryHeading.kt`; a free one takes a day of any program from
                     `ProgramDaySheet`), the programs (`programs/ProgramCards.kt`: the one followed and a card a family,
                     each under its gear's plate) and their editor and progress (they share the block editor; a finished program's recap,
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
