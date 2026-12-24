# Architecture

Interval is a Compose Multiplatform application for Android and iOS, with a desktop (JVM) host kept as the
development harness, built with the
[Kotlin Toolchain](https://kotlin-toolchain.org/0.14/) (Amper-based). The architecture emphasizes strict layer
separation, compile-time modularity, unidirectional data flow, and offline-first local persistence.

---

## High-Level Overview

The system is structured around two distinct workout domains unified within a shared application container:
1. **Interval**: Conditioning, mobility, and weekly planning engine (multi-block interval sequences, sets and ladders,
   guided mobility flows, natural language parser, sound/speech cues, `Today` agenda, routine and sport-day planning,
   and foreground execution).
2. **Lift**: Kettlebell and strength training engine (exercises, sets, EMOMs, hold clocks, rest alerts, built-in
   programs, session duration estimates, progression, muscle balance, PR records, an animated figure for every
   built-in lift, and coaching worked out from the sets logged: grip load, readiness, an easier day, density,
   challenges and lifetime totals).

At the container boundary (`app`), cross-domain features coordinate both sides without coupling them: guided first-run
and weekly `Set up` (`weeksetup/`), unified JSON export/import (`export/`), and `WeekStandingSource` for the Android and
iOS home-screen widgets.

```mermaid
graph TD
    subgraph applicationTargets ["Application targets"]
        androidApp["androidApp"]
        desktopApp["desktopApp"]
        iosApp["iosApp"]
    end

    app["app"]

    subgraph intervalFeatures ["Interval features"]
        intervalHistory["interval-history"]
        intervalMobility["interval-mobility"]
        intervalPresets["interval-presets"]
        intervalSettings["interval-settings"]
        intervalTimer["interval-timer"]
        intervalToday["interval-today"]
        intervalWorkout["interval-workout"]
    end

    subgraph liftFeatures ["Lift features"]
        liftLibrary["lift-library"]
        liftNav["lift-nav"]
        liftSession["lift-session"]
        liftToday["lift-today"]
    end

    subgraph sharedUi ["Shared UI"]
        core["core"]
        intervalUi["interval-ui"]
        liftUi["lift-ui"]
    end

    subgraph platformServices ["Platform services"]
        intervalPlatform["interval-platform"]
        intervalPolarPlatform["interval-polar-platform"]
        liftPlatform["lift-platform"]
    end

    subgraph data ["Data"]
        intervalData["interval-data"]
        liftData["lift-data"]
    end

    subgraph contracts ["Contracts"]
        intervalPlatformApi["interval-platform-api"]
        liftApi["lift-api"]
        liftPlatformApi["lift-platform-api"]
    end

    subgraph pureLayers ["Pure layers"]
        corePlatform["core-platform"]
        coreTime["core-time"]
        intervalDomain["interval-domain"]
        liftDomain["lift-domain"]
    end

    androidApp --> app
    desktopApp --> app
    iosApp --> app

    app --> intervalMobility
    app --> intervalSettings
    app --> intervalTimer
    app --> intervalToday
    app --> intervalWorkout
    app --> liftNav
    app --> intervalPlatform
    app --> intervalPolarPlatform
    app --> liftPlatform

    intervalHistory --> intervalUi
    intervalHistory --> intervalData
    intervalHistory --> intervalPlatformApi
    intervalHistory --> liftApi
    intervalMobility --> intervalUi
    intervalMobility --> intervalData
    intervalPresets --> intervalUi
    intervalPresets --> intervalData
    intervalSettings --> intervalUi
    intervalSettings --> intervalData
    intervalSettings --> intervalPlatformApi
    intervalTimer --> intervalPresets
    intervalToday --> intervalHistory
    intervalWorkout --> intervalPresets
    intervalWorkout --> intervalPlatformApi
    intervalWorkout --> liftApi

    liftLibrary --> liftUi
    liftLibrary --> liftData
    liftNav --> liftSession
    liftNav --> liftToday
    liftSession --> liftLibrary
    liftSession --> liftPlatformApi
    liftToday --> liftUi
    liftToday --> liftData

    core --> corePlatform
    intervalUi --> liftUi
    intervalUi --> intervalDomain
    liftUi --> core
    liftUi --> liftDomain

    intervalPlatform --> intervalData
    intervalPlatform --> intervalPlatformApi
    intervalPolarPlatform --> intervalPlatformApi
    intervalPolarPlatform --> corePlatform
    liftPlatform --> liftData
    liftPlatform --> liftPlatformApi

    intervalData --> corePlatform
    intervalData --> intervalDomain
    liftData --> liftApi
    liftData --> corePlatform

    intervalPlatformApi --> intervalDomain
    liftApi --> liftDomain
    liftPlatformApi --> liftDomain

    corePlatform --> coreTime
    intervalDomain --> coreTime
    liftDomain --> coreTime
```

Drawn from the modules themselves: `python3 tools/check_module_rules.py --diagram` reads every `module.yaml`
(templates expanded) and draws each module's `dependencies`, the testing modules and the build plugins left out,
reduced to the edges no other already implies (`app` lists `interval-domain`, say, but reaches it through
`interval-timer`; every Compose module takes `core` through its `-ui`). CI fails when this block and the modules
disagree; `--write-diagram` puts the current one here. The module table below says what each does.

---

## Architectural Principles

1. **Strict Dependency Rule**: Dependencies flow strictly downward from Application Targets → Shared Container →
   Features → Shared UI → Data → Domain. Lower layers have no knowledge of higher layers. CI enforces it with
   `tools/check_module_rules.py`, which reads every `module.yaml` (templates expanded) against a table of what
   each kind of module may depend on.
2. **Domain Decoupling**: The kettlebell domain (`lift-*`) has zero dependencies on the interval domain (`interval-*`),
   and the two domain modules know nothing of each other: History turns a Lift session into interval's `LiftWorkout`.
   Where cross-domain interaction is needed (e.g. History counting Lift sessions or Today showing workout recaps),
   it is mediated via minimal interfaces in `lift-api`: `IntervalActivity` (what Lift reads of the interval side,
   implemented in `app`) and `LiftActivity` (what History, Plan and the workout read of Lift, implemented by
   `SessionRepository`). The interval side depends on `lift-api`, never on `lift-data`: only the tests of `interval-history`, `interval-today` and `interval-workout` reach it, through `lift-testing`, to run their ViewModels against Lift's own repositories (`LIFT_FAKES` in `check_module_rules.py` lists them). Data crosses as values, never
   as writes: 15:15's snatches, counted on the interval side's `HistoryEntry` (`SnatchCount`), reach Lift as an
   `IntervalWorkout`'s `IntervalSnatches` and are read as sets (`intervalSets`, `lift-domain`) at every read, so
   neither side writes the other's store and nothing is counted twice.
   The same goes for the platform: the interval features take `interval-platform-api` (the cue player, the
   workout off screen, the plan's reminders) and Lift's `lift-platform-api` (the timers' beeper, voice and
   keep-alive), and only `app` sees `interval-platform` and `lift-platform`, which implement them. The
   platform draws nothing of the design system: the workout's notification takes its colours as ARGB
   (`StatusColors`, bound by the workout feature from `PhaseColors`).
3. **Pure Domains**: `interval-domain` and `lift-domain` contain only pure Kotlin models and calculation engines.
   They have no dependencies on Compose, Android, or third-party persistence libraries.
4. **Offline-First & Local-Only**: All user data resides on device. There is no remote backend, telemetry, or user
   account requirement. Complete user state can be backed up natively, or exported to versioned JSON and imported
   back (`ExportBundle.SCHEMA`).
5. **Multiplatform-First**: All feature code and screens are written in Compose Multiplatform. Platform-specific code
   (`expect`/`actual` or platform-specific interfaces) is kept behind injected abstractions.

### Holding the line

The 2026-10-31 review ([archive/architecture-review.md](archive/architecture-review.md)) found four root causes, and
the [architecture sprint](archive/sprint-architecture.md), 0.3 and 0.4 resolved every finding but E5 (import across
the two stores, a trade-off kept on purpose: [backlog.md](backlog.md)). New code should not bring them back: inject
the stores it uses rather than a repository, keep long-running work out of `viewModelScope` (a Koin single owns it,
as `WorkoutSession` and `SessionTimers` do), and give a ViewModel's parts classes of their own rather than functions.

---

## Module Architecture

The project contains 35 modules in five folders (`apps/`, `core/`, `interval/`, `lift/`, `tooling/`), configured via
[project.yaml](../project.yaml) and each module's `module.yaml`; `./kotlin show modules` describes each.
Each module applies a reusable template from `templates/`:
- `lib`: Standard Kotlin Multiplatform library with warnings-as-errors, ktlint, and detekt.
- `tested-lib`: Adds test dependencies and `core-testing` (the shared fakes, no Compose).
- `compose-lib`: Adds Compose Multiplatform, lifecycle, Koin compose, and `core-ui-testing` (the Compose UI test harness).
- `room-lib`: Configures Room KSP, bundled SQLite driver, and `-Xexpect-actual-classes`.

### Module Classification

| Layer | Modules | Responsibilities |
|---|---|---|
| **App Targets** | `androidApp`, `iosApp`, `desktopApp` | Platform entry points, manifests, splash/launch assets, packaging; Android's home-screen widget (Glance, `androidApp/src/widget/`) and launcher shortcuts; iOS Home Screen quick actions and the Home and Lock Screen widget (`iosApp/widget/`). |
| **Container** | `app` | Application entry (`App.kt`), Navigation 3 routing table and `Train` pillar host, Koin graph assembly, root theme host, `Set up` (`weeksetup/`), `WeekStandingSource`, `About`, and JSON export/import (`export/`). |
| **Core** | `core`, `core-platform`, `core-time`, `core-testing`, `core-ui-testing` | Design tokens (`Spacing`, `Radius`, `Sizes`, `Motion`), `IntervalTheme`, navigation primitives; the clocks, timestamp formatter, `HealthStore`, and storage utilities in `core-platform`, which has no Compose so the data modules (and their Room KSP) don't rebuild on a UI change; calendar and clock maths in `core-time`, which has no dependencies so the domains compile without Compose; the shared fakes in `core-testing`, which has none either, so the pure layers' tests link none, and the Compose UI test harness in `core-ui-testing`. |
| **Interval Domain & Data** | `interval-domain`, `interval-data`, `interval-platform-api`, `interval-platform` | Timer calculation engine, multi-block `Course`, mobility `Flow`s, `Sport` days, Room database (`AppDatabase`), DataStore preferences, audio/speech cues, Android Foreground Service, iOS notifications. |
| **Interval Features** | `interval-timer`, `interval-workout`, `interval-presets`, `interval-mobility`, `interval-history`, `interval-today`, `interval-settings`, `interval-ui` | The Timer, active workout & flow screen, preset & block sequence editor, mobility flows, `Today` home tab, the Log (calendar & training log) & routine/sport-day planner, settings, shared workout components. |
| **Lift Domain & Data** | `lift-domain`, `lift-api`, `lift-data`, `lift-platform-api`, `lift-platform` | Kettlebell exercises, training programs, duration estimates, starter program selection, EMOM/hold/rest/density timers, each lift's `Movement` and the coaching read from it (grip, readiness, autoregulation, density, benchmarks), the ports to the interval side (`lift-api`), Room database (`LiftDatabase`); the timers' contracts (`Beeper`, `LiftVoice`, `SessionKeepAlive`) in `lift-platform-api`, which `lift-session` takes, and what implements them (`ToneBeeper`, the `TimerService` keep-alive) in `lift-platform`. |
| **Lift Features** | `lift-nav`, `lift-today`, `lift-session`, `lift-library`, `lift-ui` | Lift navigation registry, Train's Strength pillar (`TodayRoute`) & gear, active session logger & timers, exercise library & editor, shared Lift UI (its words, widgets and the exercise figures in `lift-ui`'s `demo/`). |
| **Test Fakes** | `interval-testing`, `lift-testing` | In-memory storage, recording cue players, fake DAOs, and mock platform services for tests. |
| **Toolchain Plugins** | `lint-plugin`, `detekt-plugin` | Kotlin Toolchain task plugins for ktlint formatting and Detekt static analysis. |

---

## Navigation Architecture (Navigation 3)

The application uses Jetpack Navigation 3 with a single, unified back stack hosted in `apps/app/src/App.kt`.

### Key Elements:

1. **Type-Safe Keys (`NavKey`)**:
   - Every destination is a `@Serializable` class or object implementing `NavKey` (e.g. `TodayTab`, `Timer`, `Settings`, `Workout(id)`, `WeekSetup`). `TodayTab` is the start destination and the root of the back stack: Back from any other tab returns to it. A new install's first plain open starts with `WeekSetup` (Set up) over it, once. Train is one item of the bar over three tabs, its pillars: Lift's `LiftTab` (Strength), `ConditioningTab` (the presets) and `MobilityTab` (the flows), each under the title "Train" and the picker between them (`apps/app/src/ui/Train.kt`). The Timer is a page pushed over Conditioning (`showTimer`), no longer a tab.
   - Lift keys live in `lift/lift-nav/src/nav/LiftRoutes.kt` (e.g. `LiftTab`, `Lifting`, `LiftDetail(uid)`).
   - Tabs implement the `Tab` interface (`core/core/src/nav/Tab.kt`), which provides the `push` helper.
2. **Polymorphic Serialization**:
   - Because the back stack is saved across configuration changes and process recreations, all keys must be registered in
     `navConfiguration` in `App.kt` using `subclass(X::class)` or `liftRoutes()`.
3. **Entry Provider (`entryProvider`)**:
   - Binds each `NavKey` to its composable route (`entry<X> { XRoute() }`).
   - Lift destinations are registered in modular fashion via `liftEntries` (`lift/lift-nav/src/nav/LiftEntries.kt`).
4. **Adaptive Shell, Pillar Swaps & Predictive Back**:
   - `NavigationAreaBar` (`core/core/src/ui/NavigationArea.kt`) renders a bottom navigation bar on mobile phones and shifts to a
     navigation rail on tablets and wide desktop windows; on wide windows `Settings` still opens beside the `Timer` (`settingsOverTimer`).
   - Moving between Train's three pillars cross-fades content in place (`pillarSwap` over a shared `tabGroup`) while keeping the title and `PillarPicker` steady.
   - Pushed pages render with predictive back gestures (`backPreviewTransition`, `backPreviewCorners`), sliding the
     underlying tab smoothly into view.
5. **App Shortcuts, Home-Screen Widget & Launcher Intent Routing**:
   - Android launcher shortcuts ("Start a workout" and "Start a strength session", declared in `shortcuts.xml`) and the Glance home-screen widget's action buttons (`WeekWidget`) route through
     a dedicated `ShortcutActivity` that passes a `Shortcut` enum into `AppActivity` with `SINGLE_TOP | CLEAR_TOP`.
   - iOS's Home Screen quick actions are the same two (`UIApplicationShortcutItems` in `Info.plist`, each type a
     `Shortcut.id`): `SceneDelegate` hands the type to `openShortcut` (`ViewController.kt`) from the scene's
     connection options at a cold launch and from `windowScene(_:performActionFor:)` with the app running.
   - `App(shortcut: Shortcut?, onShortcutOpen: () -> Unit)` inspects the shortcut: if a workout is already in progress,
     it preserves it; otherwise it navigates directly to the target tab and pushes the requested action.

---

## Presentation & State Architecture

Interval strictly follows unidirectional data flow (UDF) with a clean separation between stateful routing and
stateless presentation:

```
[ Domain Flow / Repository ]
           │
           ▼
     [ ViewModel ]  (emits StateFlow<UiState>)
           │
           ▼
      [ XRoute ]    (resolves its ViewModel with koinViewModel(), collects state, handles nav events)
           │
           ▼
     [ XScreen ]    (pure, stateless Composable taking state + callbacks)
```

### The Route / Screen Pattern:
- **`XRoute`**:
  - Entry-scoped via `rememberViewModelStoreNavEntryDecorator`.
  - Resolves its ViewModel with `koinViewModel<XViewModel>()` (`{ parametersOf(id) }` for a route's key), declared
    in the feature's own Koin module (`<feature>/src/di/`); anything else it needs with `koinInject()`.
  - Collects `StateFlow<UiState>` using `collectAsStateWithLifecycle()`.
  - Passes state down to `XScreen` and wires UI callbacks to ViewModel events or navigation `push`/`pop`.
- **`XScreen`**:
  - Stateless `@Composable` taking immutable state data and callback lambdas (`onClick`, `onUpdate`).
  - Contains no direct references to ViewModels, Koin, or navigation controllers.
  - Can be rendered in `@Preview`, Compose Hot Reload, or offscreen desktop tests (`test@jvm`) with zero mocks.

---

## Persistence & Storage Architecture

Data persistence is split between Room (structured relational records) and DataStore Preferences (app settings).
All disk I/O is encapsulated behind repositories.

### 1. Relational Storage (Room Multiplatform)
- **`AppDatabase`** (`interval-data`, version 15):
  - Stores workout history (`HistoryEntity`, including multi-block `thenBlocks` JSON), custom presets (`PresetEntity`, with `alternateHands` since version 15), planned routines and sport days (`PlannedEntity`), logged sport days (`SportLogEntity`), and the user's own mobility flows (`FlowEntity`, the `flow` table since version 14, its moves one JSON column).
  - Uses bundled SQLite (`sqlite-bundled`) and Room KSP generation for common code.
- **`LiftDatabase`** (`lift-data`, version 17):
  - Stores logged lifting sessions (including `SavedTimer` checkpoints), set details (`lift_set` with `ON DELETE CASCADE` to `session`), personal records, custom exercises, followed programs, and gear inventory (the bells owned, each marked when owned as a pair since version 17).
- **Migration & Schemas**:
  - Every schema version bumps `@Database(version = N)` and adds a strictly validated migration.
  - Exported schema JSON files reside in `interval/interval-data/schemas/` and `lift/lift-data/schemas/`.
  - Migration tests (`AppMigrationTest`, `LiftMigrationTest`, `StorageTest`) verify that earlier database versions migrate losslessly.

### 2. Preferences Storage (DataStore)
- App configuration (theme mode, cue sounds, speech options, countdown times, body weight, preferred `sessionMinutes`, `setupOffered`, and `WorkoutProgress` checkpoints) is stored in DataStore Preferences.
- Held in memory for instant read access and serialized in the background via `SerialWriter` (`core/core-platform/src/storage/Storage.kt`),
  preventing UI stalls and race conditions.

### 3. Backup & JSON Data Portability
- **Android System Backup**: Full cloud backup and device-to-device migration configured via Android Backup rules, which leave out two records that are the old device's alone: the alarms armed and that the notification prompt was shown.
- **JSON Export & Import (`ExportBundle.SCHEMA = 16`)**:
  - **Export**: Settings > Your data > Export bundles the entire database (workouts, multi-block presets, planned routines and sport days, logged sport days, settings including `sessionMinutes`, the user's own flows (schema 8),
    presets that switch hands and the bells owned in pairs (schema 9), a program block's own rest (schema 10), what later schemas added (listed at `ExportBundle`),
    Lift sessions, programs, exercises, and gear) into a single validated JSON document sharable via system share.
  - **Import**: Settings > Your data > Import parses exported files across schema versions 1 to 16 via `AppDataImporter`
    and `ImportPlanner`. It inspects the file, checks schema compatibility, rejects corrupted or newer versions,
    strictly validates all domain ranges, prevents duplicates, assigns clean local IDs, and says in a review what is new, each kind counted as itself (workouts, sport days, recorded classes, …), and what is here already, and commits changes in atomic
    Room transactions (`ImportDao`, `SerialWriter.await`). Settings are imported optionally on user confirmation (marking `setupOffered` so an imported backup isn't prompted for first-run setup).

---

## Platform Integration & Background Execution

Interval keeps timing accurate even when the app is placed in the background, suspended, or the device is locked.

```mermaid
flowchart TD
    VM["WorkoutSession / RestClock"]
    Clock["WallClock (monotonic elapsed time)"]
    Clock -->|Catches up elapsed time on resume| VM

    subgraph AndroidExecution ["Android"]
        Service["Foreground Service (WorkoutService / TimerService)"]
        Notif["Notification with Live Updates & Controls"]
        Service --> Notif
    end

    subgraph IOSExecution ["iOS"]
        LocalNotifs["UNUserNotificationCenter"]
        Scheduled["Scheduled notifications for phase changes / rest ends"]
        LocalNotifs --> Scheduled
    end

    subgraph DesktopExecution ["Desktop"]
        Noop["In-app execution only (no background service)"]
    end

    VM --> AndroidExecution
    VM --> IOSExecution
    VM --> DesktopExecution
```

- **Monotonic Time Accounting**: `WorkoutSession` (through `WorkoutTicker`) and Lift's `SessionTimers` (through a `RunClock`) calculate time against real elapsed time
  (`realElapsedTime`). Even if the process sleeps or is delayed, resuming ticks forward precisely without lost seconds.
- **Android**:
  - `WorkoutService` runs as a foreground service with a persistent notification (`specialUse` type) allowing the user
    to view current intervals and tap Pause or End directly from the lock screen. It injects the process's
    `ActiveWorkout` (the `WorkoutSession`), shows its `status` and acts on it; nothing is shared through statics.
  - **Live Updates (Android 16+)**: Built with `NotificationCompat.ProgressStyle` and `setRequestPromotedOngoing(true)`.
    Promotes an active workout to a compact chip with clock countdown in the status bar, and displays a phase-colored
    progress bar (per interval, per set, or per block within the system's 10-segment cap) on the lock screen and notification shade.
  - `TimerService` keeps Lift's rest, EMOM, hold or density block counting with the screen off: a Live Update
    naming the run ("Resting", "EMOM · minute 2 of 10", "Holding", "Rounds in a time cap"), a wake lock to each
    run's end, while `SessionTimers` beeps and speaks.
  - **Home-Screen Widget (`WeekWidget`)**: Glance widget in `apps/androidApp/src/widget/` backed by `WeekStandingSource`
    (combining interval workouts, mobility flows, sport days, and Lift sessions), drawing the progress ring in `PhaseColors`,
    turning the day at local midnight via `WidgetDayAlarm`, and publishing a rendered sample preview to Android 15+ widget pickers (`WidgetPreview`).
- **iOS**:
  - Rather than maintaining power-draining background audio sessions, iOS schedules local notifications (`UNUserNotificationCenter`)
    in advance for each upcoming interval or rest expiration. Returning to the app cancels remaining scheduled alerts.
  - Plan reminders display in-app banner alerts if due while the app is foregrounded (`UNUserNotificationCenterDelegate` in `iosApp.swift`).
  - **Live Activities**: the running workout and Lift's rest, EMOM, hold or density block on the Lock Screen and in
    the Dynamic Island. Kotlin works out what each shows, worded and timed (`LiveActivityContent`, core-platform;
    `workoutActivity` in interval-platform, `liftActivity` in lift-platform), and hands it to Swift as JSON
    (`LiveActivityState`, `apps/app/src/data/`) through `startWidgetFeed`'s closures, since ActivityKit is Swift
    alone; `LiveActivities.swift` starts, changes and ends it, and the widget extension draws it
    (`WorkoutLiveActivity.swift`, over `shared/IntervalActivity.swift`, compiled by both targets). iOS starts one only
    with the app on screen, and a suspended app can't change one, so everything that moves is the system's own
    timer text and progress: the interval counting down, the whole workout's time left over its phase-coloured bar.
    Past the interval's end the activity is stale (its `staleDate`) and asks for the app, the workout's clock still
    right. Without push (no Apple team) nothing better is possible; the per-phase notifications stay, since an
    activity is silent. Leftovers from a run before are ended at launch. The workout's activity has Pause (or
    Resume) and End, `LiveActivityIntent`s (`shared/WorkoutIntents.swift`) that run in the app's process, woken if
    need be, and act on the `ActiveWorkout` through `WidgetFeed.kt`, the ticker caught up first
    (`WorkoutTicker.catchUp`).
  - **Home Screen widget (`WeekWidget.swift`)**: a Swift-only WidgetKit extension, the Xcode project's second target
    (`apps/iosApp/widget/`; the toolchain allows one target with its Kotlin build phase, so the extension links no
    Kotlin). The app writes each `WeekStandingSource` standing as a `WeekSnapshot` JSON (`apps/app/src/data/`) to the
    App Group `group.dev.justinsmith.interval` (`WidgetFeed.kt`, iosApp) and has `WidgetCenter` redraw; the widget's
    timeline turns the week at Monday's midnight itself. Its Workout and Lift links (`interval://shortcut/<id>`) go
    through `SceneDelegate` to `openShortcut`, as the quick actions do. On the Lock Screen it comes in the three
    accessory sizes (the ring as a gauge, the ring beside its words, one line), drawn in the system's tint, with no
    links: a tap opens the app as it was. Both targets carry the same version (`tools/check_versions.py`).
- **Plan Reminders (`PlanReminderScheduler`)**:
  - Recomputes the next 14 days with open plans (`plannedReminders` from `TrainingLog.upNext`) on plan/history changes and at midnight.
  - Android arms one inexact alarm per day (`PlanAlarms`), and `PlanReminderReceiver` words the notification at delivery (`PlanReminderSource`) and extends the 14-day window even when the app hasn't been opened (as well as across reboots and clock changes); iOS schedules calendar-triggered local notifications while reserving slots for active workout alerts.
- **Courses, Sets, Ladders & Warm-Up/Cool-Down Phases**:
  - `IntervalConfig` supports optional `warmUpSeconds` and `coolDownSeconds`. The workout engine runs them in sequence
    (`GetReady` → `WarmUp` → blocks/sets/rounds → `CoolDown`).
  - `Course.of(config)` (`interval-domain`, `timer/Course.kt`) lays out every `Interval` (phase, block, set, round,
    seconds) once from the config: the bookends around `IntervalConfig.blocks` (a `Block` is work, rest, rounds, sets,
    set rest and ladder: the config's own fields are the first, `IntervalConfig.then` those after it, and between
    two blocks comes a `Phase.SetRest` of `blockRestSeconds`, or the block's ordinary rest when that is 0;
    `IntervalConfig.isBlockRest` tells it from a set's, for the words, the cue and the notification). Each of a
    block's sets is its rounds with their rests, and a `Phase.SetRest` of `setRestSeconds` follows every set but the
    last (a set rest of 0 is the ordinary rest); on a ladder each round works its own `Block.workOf(round)`,
    `workStepSeconds` more than the one before, starting over with each set. The engine walks it by (block, set, round, phase), the place
    `WorkoutState` holds: `advance`, Back, `sessionRemainingMillis` and `upcomingChanges` read it, as do
    `WorkoutOutline`, the `Timeline`, `totalSeconds`, the calorie fallback and the readout's counts
    (`Course.workBehind`, the block's own rounds and sets). Nothing else works out a workout's length from its fields.
    Every store keeps the blocks after the first as one JSON list (`BlocksJson.kt` in interval-data: Room's
    `then_blocks` column since version 12, the settings' `then_blocks` key, the saved workout) and the export as
    `ConfigExport.then` (schema 5); a sequence is described block by block ("…, then …", `ConfigText`).
  - Bookends and set/block rests are visually distinguished in the timeline, announced by spoken/audio cues, tracked in Live Updates,
    and written as distinct exercise activity spans to Health Connect and Apple Health.
- **Guided Mobility Flows (`Flow`)**:
  - A `Flow` (`interval-domain`, `timer/Flow.kt`) is an ordered list of timed `Move`s (optional left/right `sided` execution and one-line form cues) that compiles into a multi-block `IntervalConfig` (`Flow.config`, with `Activity.Mobility`, 10s between moves, and 5s between sides).
  - `FlowStore.flows` holds the shipped flows (`builtInFlows`) then the user's own (`FlowRepository`, built in `FlowEditor` from the library's mat moves and floor holds or moves typed in, or copied from a shipped one with "Make it yours"). Because no two flows share a shape (`FlowTest` for the shipped ones, `FlowDraft.clash` refusing a draft that matches any flow or preset), `WorkoutSession`, `SpeechQueue` (`Speech.NextMove`, `LeftSide`, `SwitchSides` with halfway warnings suppressed), `FlowStatusText` notifications, and the Log identify a run from its `IntervalConfig` (`flows.matching(config)`), so nothing about a run is stored, and sync them to Health Connect and Apple Health as stretching (`HealthWorkoutKind.Mobility`).
  - A `Move` that is one of Lift's exercises carries its key (`Move.exercise`, a plain string, no part of the shape; stored in the moves' JSON, exported since schema 12). `interval-ui` resolves it over `lift-ui` (`Move.builtIn`, `Move.demo`) and shows it by Lift's figure: a still at the end of its row (`FlowMoves`), its page in place on the flow's sheet and Today's look before Start (`MoveDetail`, with lift-ui's `Demonstration`, the card the exercise page shows), and the figure running in a band between the move's name and the ring (`MoveFigureBand`, `FlowNow.figures` keeping its room for the whole run). A move with no figure shows its words alone.
- **Sport Days, `Today` Agenda & Guided `Set up`**:
  - Off-app training (`Sport`: BJJ, Climbing, Running, or custom) is planned via `PlanWorkout.SportDay` and logged per calendar day via `HistoryStore.logSport`, counting toward `TrainingLog`, `WeekStandingSource`, and `IntervalActivity.sportDays` without counting unlogged days as missed workouts.
  - A workout done away from the app, or without the Timer, is logged after the fact from its day's sheet in the Log, or from the Log's + on one of the last seven days (`LogWorkoutSheet`, `interval-history`: a preset or the Timer's workout, a flow, or a sport day; a planned interval workout's row has "Log it"), today or a day gone by. `HistoryStore.logWorkout` stores a plain `HistoryEntry` built by `HistoryEntry.loggedByHand` (the whole course, work estimated, the start run back from the finish; a start kept with no work time is the mark, no column added), dated midday of its day by `TimestampFormatter.middayOf` (today's at the moment), so `TrainingLog`, `WorkoutNames` and every week count treat it as any finished workout; `unlogWorkout(uid)` is the notice's Undo. Nothing goes to the health store, and its page reads no heart rate.
  - The followed program's next day is logged from the same sheet, done as planned (its Strength side, which leads, or a planned program day's row's "Log it"), through `LiftLogging` (`lift-api`, implemented by `SessionRepository`). `doneAsPlanned` (`lift-domain`, pure) makes every planned set at the load a session started then would suggest, a density block as many rounds as it last came to, timed as the day would run, and `SessionStore.logPastSession` writes it as a finished session of that day beside any session in progress, so the program's place, the week and the streak move on (starting no earlier than the program was taken up, `SessionAsPlanned.within`, and never while a session of the program is under way); Undo deletes it. No block steps and nothing goes to the health store. It is offered from the day the program was taken up, or the last day a session of it finished, to today (`LiftLog`), so its days stay in order.
  - A kettlebell preset that switches hands (`asksSnatches`) asks on its summary, or its page in the Log, about how many snatches a set and the bell (`SnatchQuestion`, `interval-ui`; the bells from `LiftActivity.bells`). Lift counts them toward the snatch test (named by the preset), reps in all, pace and grip through `IntervalActivity.workouts`.
  - A plan moves to another day, one day at a time (`PlanStore.movePlanned`, `unmovePlanned` its Undo): a missed one from its row in the Log ("Move"), today's from Today's "Not today", to a day of the week ahead (`moveSheet`, `plan/MovePlan.kt`: the first free day picked, never earlier and never back to the day it first left). A weekly plan's day becomes a one-off that remembers the day it left (`PlanSchedule.Once.movedFromDay`, `PlannedEntity.movedFromDay` since version 17, exported in schema 12), matched back by what it holds (`PlanWorkout.sameAs`) rather than by id, so an import keeps it. `TrainingLog.plansOn` leaves the day it left out, and `TrainingDay.movedAway` holds the move for the day sheet alone, so no count, mark, reminder or Up next sees it there.
  - `todayAgenda` (`interval-history`) orders what `Today` (`interval-today`) leads with: on an unlogged sport day with no user-planned workout, it leads with a pre-class mobility flow (`flowBefore`) until mobility is completed that day, then the sport day itself, with an unplanned followed-program day stood back beside it. `todayPlan` (`today/TodayPlan.kt`) lays the agenda out as the day's steps with what is done today ticked: one card in order (`DayCard`), the coach's line (`coachText`) on its plate, "Done for today" once no step is left, a rest day when none was asked, and what comes after behind a quiet button. On a taxed day it reads `LiftReadiness` (`lift-api`, implemented by lift-session's `EasierDay`) to say why and to start the program's day eased.
  - `WeekSetup` (`apps/app/src/weeksetup/`) combines pure `starterProgram` (`lift-domain`, choosing a fitting `Program.oneBell`, or with a pair of bells owned `Program.pairOfBells`, within `sessionMinutes`; a grappler's first for BJJ, with a pair `BjjKettlebell`) and `buildWeek` (`BuiltWeek.kt`) to populate `PlanStore`, `SettingsStore`, `GearStore`, and `ProgramStore` in one step, offered once on a clean install (`FirstRun.kt`).
- **Finish Reflection ("How was it?")**:
  - Finished interval workouts and Lift sessions prompt a lightweight reflection row (`HowWasIt` in `core`): a 5-level
    perceived effort scale (`PerceivedEffort`: Easy, Steady, Hard, Very hard, All out) and an optional note.
  - Saved immediately to database records, preserved in JSON exports, and updated in Health Connect and Apple Health session notes
    using versioned updates (`clientRecordVersion` / `HKMetadataKeySyncVersion`).
- **Muscle Balance & Duration Estimates (Lift)**:
  - `MuscleBalance` (`lift-domain`) analyzes logged lifting sessions across a rolling 28-day window, aggregating sets
    into seven major muscle groups (chest, shoulders, back, arms, core, glutes & hamstrings, quads & calves).
  - Differentiates primary working sets from assisting sets (`Opacity.LIGHT_SHARE`) and identifies unworked muscle groups
    in `BalanceBars` (`lift-ui`), which Strength's `BalanceCard` (`lift-today`) and a program's sheet draw.
  - `MuscleBalance.ofSets` folds any sets, so `Program.weekBalance()` counts what a week of a program plans the same
    way; `ProgramCoverageTest` holds what each built-in leaves untrained.
  - `Estimate.kt` (`lift-domain`) estimates each program day's duration from set/rep counts, movement pace, EMOM minutes, a density block's cap, and configured set rest.
- **Coaching (Lift)**, all in `lift-domain`, all worked out from the sets logged with nothing new stored
  (the reasoning: [kettlebell-coaching.md](kettlebell-coaching.md)):
  - `Movement.kt` gives every built-in lift its pattern (hinge, squat, press, …), tempo (ballistic, grind, hold), grip
    and lifts in a rep; a custom lift's is worked out from its equipment.
  - `Grip.kt` weighs each set on the hands (ballistic and two-bell sets heavier, a logged BJJ day a fixed load) and
    compares the week against the four before; `Readiness.kt` reads the last session's effort, BJJ and the grip
    into Fresh, Normal or Taxed, and `Autoregulate.kt` offers a taxed day an easier plan (`SessionPlan.easier`)
    or the program's day lighter on the grip (`Program.lighterDayThan`), never imposed.
  - `Density.kt` reads reps a minute from sets logged as they were done; where the next bell is a big jump, a
    block's own rest (`Block.rest`) shortens before the bell goes up, and a best pace is a record.
  - `Benchmarks.kt` works out the challenges (10,000 swings, the snatch test, and the ABC's best twenty
    minutes) shown in `lift-today`'s `ChallengesCard`, and each lift's lifetime reps and milestones.
- **Exercise figures (Lift)**: `lift-ui`'s `demo/` draws every built-in lift as a figure seen from the side
  (`ExerciseFigure`, joint angles per `ExerciseDemo` pose, the bell turning with the hand), keyed by `Exercise.demo`.
  `rememberDemoPlayer` sets up once then loops the reps, standing still under `prefersReducedMotion()`;
  `DemoTimeline` scrubs a rep's parts beside its cues on an exercise's page (`lift-library`), and the session's
  set card shows the next lift's (`lift-session`). The body is drawn from `Build`'s sizes (`FigureSilhouette.kt`:
  hips, waist, chest, a calf, a shoe on its sole), the far limbs dimmer, and each near part has a gap cut round it
  (`gapped`, `BlendMode.Clear` in a layer the body has to itself) so a limb over the trunk reads apart on any
  ground. `Rig`'s `LEG`, `TRUNK`, `ARM`, `HEAD` and `HAND` are how far a part's middle rests from the floor, which
  the poses that kneel, sit and lie are made to: change `Build` and they need solving again. What moves beside the
  pose is in `FigureMotion.kt`, a function of the place in the rep like the pose itself: the chest's breath
  (`breathAt`), the weight's flare as a drive starts (`pulseAt`), and the short way a picked cue takes the figure
  (`DemoPlayer.show`, `placeBetween`). A figure with nothing in its hands stands on a mat in the beat's colour
  (`ExerciseDemo.mat`), and one shown alone (`Demonstration`, a flow's band) lowers its view's ceiling to its own
  rep (`framed()`), where a list's still draws right in (`closeUp()`).
- **A session's program day (Lift)**: a session is stored with its program and day (`SessionEntity.programId`,
  `programDay`), and `lift-session` reads the day it is from them among every program (`List<Program>.dayOf`,
  `lift-domain`), falling back to the followed program's next day only for a session logged before days were kept.
  A free session takes a day of any program from `ProgramDaySheet` (`SetStore.setProgramDay`, which also drops the
  plan); `Program.pickedDayNumber` numbers it so that only the followed program's next day moves the program on.
- **Audio & Cues**:
  - Audio cues are managed by `CuePlayer` (interval) and `Beeper` (Lift).
  - Other apps' sound is turned down under a cue and given back after: one `Ducker` per process (`core-platform`,
    `Ducking.kt`) under the `TonePlayer` and each platform's `Speaker`, over the platform's `AudioFocus` (Android's
    transient focus that may duck, iOS's Ambient session with ducking, active only round a cue).
  - Voice is one `Speaker` per process (`core-platform`: Android's text-to-speech, iOS's speech synthesizer, none on
    desktop), bound in `corePlatformModule`. Each side puts its own lines into words through `SpokenLines`: the
    interval side's `Speech` in `SpeechQueue`, Lift's `Coaching` (a lift's cue at an EMOM's or a density block's
    count-in and a rest's end, a fault after a set, a density block's clock: five minutes, one minute, then time
    and the rounds, and the two safety lines, `Coaching.Safety`, which take a set-up cue's place: "Groove five light
    first" before a thrown lift's first set at a new bell, `firstAtBell`, and "Stop a rep early" once a session on a
    taxed day, `EasierDay.taxed`) in `SpokenCoaching`. Settings' Voice switch governs both (Lift reads it as
    `IntervalActivity.voice`).
- **The heart rate, read** (core-platform's `LiveHeartRate.kt` and `HeartInsights.kt`, pure): zones by the max
  heart rate or, with a resting rate set, by the reserve between the two; `recovery`, `heartLoad` and `peakAbove`
  worked out from the stored five-second samples at each read, nothing of them stored. The UI reads the resting
  rate from `LocalRestingHeartRate`, provided once in `AppContent`. Lift's readiness takes each day's heart load
  as a number (`HeartLoad`, `heavyHeartDay`), since `lift-domain` depends on nothing: the app's
  `IntervalActivity` works out the interval side's, `lift-data`'s `heartLoads` Lift's own. [Conventions](conventions.md#the-heart-rate-read) has the detail.
- **Heart-rate sensor** (`ClassSensor`, `interval-platform-api`): the strap or armband paired, whose heart rate
  shows live, and the armband a class is recorded on. Android's `PolarClassSensor` (`interval-polar-platform`) pairs
  any sensor of Bluetooth's standard Heart Rate service and streams it over GATT (core-platform's
  `HeartRateStream` over `AndroidHeartRateLink`, the bytes read by `HeartRateService`), and drives a Polar Verity
  Sense's offline recording, or an H10's exercise recording (the heart rate alone), through Polar's SDK; any other
  strap records no class;
  iOS binds `StreamingSensor` (interval-platform: any strap live over core-platform's `IosHeartRateLink`, CoreBluetooth, recording no class) and desktop `NoClassSensor`. A sync hands a `ClassRecording` of five-second `ClassSample`s to its
  `keep`, which stores it with `HistoryStore.keepClass` (`sport_class`, the one write that is waited on) before the
  sensor is cleared, so a class that couldn't be stored is on the sensor still; it is read back as a `SportClass` whose rounds `detectRounds`
  (`interval-domain`) finds afresh each time, until one is tagged: then `HistoryStore.tagRound` keeps them all,
  with their tags, in the row (`sport_class.rounds`). Today records and syncs (`ClassSensorCard`), Settings pairs, and
  `ClassDetail` shows the class in the Log, its rounds tagged there and read over weeks in Trends. [Conventions](conventions.md#a-class-on-a-heart-rate-sensor) has the detail.
- **Health store** (`HealthStore`, `core-platform`):
  - As a workout or a Lift session finishes, its ViewModel hands the store a `HealthWorkout`: when it ran, a segment
    per interval, rest, pause or set (the workout's course is kept as `CourseSpan`s in `WorkoutProgress`, so a
    process killed mid-workout loses none of it), and the calorie estimate.
  - Android's `HealthConnectStore` writes it to Health Connect as an exercise session and a total-calories record,
    keyed by the workout's id so a repeated write replaces rather than doubles, and only while the user has
    connected it in Settings (the permission sheet is Health Connect's, opened through `rememberHealthConnector`).
    iOS's `HealthKitStore` writes it to Apple Health through a `HKWorkoutBuilder` dated to when it ran: a stretch
    (an activity of the workout's own kind, its move and reps in its metadata) per interval, rest or set, a pause
    and a resume per pause, and an active-energy sample, the workout and the sample each under a sync identifier
    and version, so a later write replaces. iOS has no revoke: Settings' switch off is the app's own, kept in the
    user defaults; connecting asks HealthKit's sheet only what it hasn't asked, and a user who refused the
    writes is sent to the Health app. Desktop has `NoHealthStore`, and Settings shows no row. Every screen names
    the store by core's `healthStoreName` ("Health Connect", "Apple Health"), as resources have no platform
    qualifier.
  - It reads two things back. `latestWeightKg`, the last weight weighed in the past 30 days by any app: Settings'
    weight sheet offers it as a button ("Use Health Connect's: 82 kg", "Use Apple Health's" on iOS) and never takes it on its own. And
    `heartRate(start, end)`, a watch's average and peak over a finished workout or session: the summary and the
    finished one's page read it each time they come into view (`LifecycleStartEffect`) until one is found, since
    Health Connect answers only an app on show and a watch syncs late, and keep it on the History entry or the
    session (`average_bpm`, `peak_bpm`, the first found stays). Being connected means the write permissions; each
    read is asked on the same sheet but checked on its own, so a user who refuses one, or connected before the app
    asked, still has their workouts written.

---

## Design System & Theming

The visual identity is defined in `core/core/src/ui/`:
- **Fixed Tokens** (`Tokens.kt`):
  - `Spacing`: 4dp grid (`space4`, `space8`, `space12`, `space16`, `space20`, `space24`, `space32`).
  - `Radius` & `Corners`: `radius12` (controls), `radius18` (cards), `radius24` (sheets), `full` (progress caps).
  - `Sizes`: Consistent dimensions for steppers, chips, timelines, and touch targets.
- **Dynamic Theming** (`Theme.kt`, `PhaseColorsOf.kt`):
  - `IntervalTheme`: Supports Light, Dark, and System default modes.
  - `PhaseColors`: Semantic colors representing workout states (Get Ready = Amber, Work = Coral/Red, Rest = Mint/Green).
- **Motion System** (`Motion.kt`, `Entrance.kt`, `Burst.kt`, `CountdownClock.kt`, `StreakBadge.kt`, `FinishHaptic.kt`):
  - Micro-interactions: `pressScale` for button presses, `enterRising` for list item entry, `RollingText` for animated number transitions.
  - Moments: `stampIn` (a Record tag landing on its set, with a `Burst` of the accent behind the row, two
    beats under the thumb, and the next lift's figure on the session card raising what it holds or taking a bow,
    a one-rep `ExerciseDemo` built from where it stood by lift-ui's `Celebration`), `rememberCountdownPulse` (an interval's last seconds: the clock pops and the ring's
    stroke swells with each beep, a `Haptic.Countdown` tick with them; Lift's rest band the same; before them the
    ring's dial heats over the interval's last ten seconds, `RingDial`, its band drawn by a shader, `RingShader.kt`;
    with a strap streaming its ticks and a bezel outside it take the zone's colour, `RingZone`, on the workout's
    ring and Lift's EMOM and density rings), a `Shockwave` (one hard front out from a record's row, a set that tops
    a ladder or an EMOM's last set, `SHOCKWAVE_SKSL`, ahead of the record's `Burst`), a `Burst`
    of the new phase's colour from the clock on each change of interval, `countUp` for both summaries' numbers,
    `FinishHaptic` as a summary lands (firmer for a record or the week's goal), `StreakBadge` rolling up a week
    as the streak grows, Today's week dots drawing a day on as it turns done, and the Log's goal ring igniting
    in the three phase colours with a `popOnce` as it closes on the goal.
  - Touch: a card that leans under the finger with a sheen sliding over it (`Tilt.kt`'s `tilting` and `sheen`,
    `SHEEN_SKSL`; Settings' app icon cards), and a rep's `PhaseTrack` that clicks at each checkpoint as it is dragged.
  - Accessibility: `prefersReducedMotion()` is respected for all looping animations and particle effects; the
    one-shot moments snap or fade under it, and haptics are untouched by it.
- **Assets & Icons**:
  - Adaptive app icons and launch marks are generated via `tools/generate_icons.py`, matching the vector geometry of
    `IntervalMark.kt` in the launch splash screen.
