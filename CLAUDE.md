# interval — Claude Code Guide

Compose Multiplatform app for **Android and iOS**, with a desktop (JVM) host kept for development, built with the **Kotlin Toolchain**
(`./kotlin`, Amper-based, version pinned in the `kotlin` wrapper). Docs: https://kotlin-toolchain.org/0.14/
Full architecture guide: [docs/architecture.md](docs/architecture.md). No sprint is open
(last finished: [docs/archive/sprint-loose-ends.md](docs/archive/sprint-loose-ends.md));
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
                                    # Draws the `@Preview`s whose name has that in it (several with commas; `all`) to
                                    # build/previews/*.png. Also -Dpreviews.window=Tablet|all, -Dpreviews.dark=true,
                                    # -Dpreviews.fontScale=2 (the system's large text), -Dpreviews.height=2600 (a page
                                    # below its fold), -Dpreviews.scale=2 (twice the pixels)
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
uv run --with pillow tools/render_gear_3d.py  # Render Programs' gear plates, the welcome's picture and Your equipment's bell; --draft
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

The module is the toolchain's unit of work (its own compile, KSP, detekt, lint and test tasks, rerun only when
something in it changes), so the app is split along its layers. Every library applies a template from `templates/`
(`lib`: warnings as errors, lint, detekt; `tested-lib`: + the test libraries and `core-testing`; `compose-lib`: +
Compose, lifecycle, Koin, `settings.compose` and `core-ui-testing`; `room-lib`: + Room, the bundled driver,
`-Xexpect-actual-classes`, JSON). Modules sit in a folder per side, one level deep; a module's name is its folder's,
unique across the project, so `-m` takes it, and a dependency is its path from the root (`//lift/lift-data`).
Lift's code is in the `dev.justinsmith.lift` packages. It was called Bells, which still shows in three places, each
kept on purpose: the database file (`bells.db`), the `@SerialName`s its route keys are saved under (`LiftRoutes.kt`)
and the schema history in `LiftDatabase`.

**What each module holds, file by file: [docs/modules.md](docs/modules.md).** In short:

```
core/
  core               theme, tokens, motion, components, `Tab`/`push` (nav/), Composable platform hooks
                     (`SystemServices.kt`), each platform's `corePlatformModule`; exports core-platform, core-time
  core-platform      the platform without Compose: clocks, ids, formatter, `AppInfo`, `Sharer`, live heart rate and
                     Bluetooth links, app icon, Live Activities, speaker, tones, ducking, battery check, `HealthStore`,
                     Android notifications, `storage/Storage.kt` (`SerialWriter`). The data modules depend on this
  core-time          calendar/clock maths, `WeightUnit`; no dependencies
  core-testing       fakes over core-platform, no Compose (`MainDispatcherTest`, `fakeCorePlatformModule`, …)
  core-ui-testing    the Compose UI harness, src@jvm only (`runUiTest`, `setThemedContent`, acceptance steps)
interval/
  interval-domain    `IntervalConfig`/`Block`/`Course`, presets, `AppSettings`, `HistoryEntry`, plans, `Sport`,
                     `Flow`, sparring; over core-time alone
  interval-data      `IntervalRepository` and its per-store repositories, Room `AppDatabase` (`schemas/`), the
                     settings DataStore, `storageModule`/`dataModule`
  interval-platform-api  ports: `CuePlayer`, `ActiveWorkout`, `BackgroundWorkout`, `PlanReminders`, `ClassSensor`
  interval-platform  implements them per platform (`platformModule`, `WorkoutService`, `SpeechQueue`,
                     `StreamingSensor`); only `app` depends on it
  interval-polar-platform  Android's heart-rate sensor over Polar's SDK (`PolarClassSensor`); only app's Android side
  interval-ui        shared workout words and widgets, a flow's moves by Lift's figure, `PhaseColorsOf`, the intro
  interval-testing   fake storage and DAOs, `RecordingCuePlayer`, `fakePlatformModule`
  interval-timer     the Timer page and its describe sheet
  interval-workout   the running workout (`WorkoutSession`), readout, controls, summary
  interval-presets   Train's Conditioning pillar: presets, sheet, editor (`PresetEditorHost`)
  interval-mobility  Train's Mobility pillar: flows, a flow's sheet, the flow editor
  interval-settings  Settings, the weight sheet, export, import, clearing the log
  interval-history   History ("Log" on screen), Trends, Plan, `PlanReminderScheduler`
  interval-today     Today (`HomeRoute`/`HomeViewModel`), `TodayPlan`, the day card and its art, the sensor card
lift/
  lift-domain        Lift's pure domain: exercises, programs, sets, sessions, `Load`, `Gear`, the timers' clocks,
                     progression, coaching (docs/kettlebell-coaching.md), supersets, density, tests; no dependencies
  lift-api           ports between the sides: `IntervalActivity`, `LiftActivity`, `LiftReadiness`, `LiftLogging`
  lift-data          `LiftRepository` and its per-store repositories, Room `LiftDatabase`, `liftModules`
  lift-platform-api  `Beeper`, `LiftVoice`, `SessionKeepAlive`/`TimerRun`, `ActiveTimers`
  lift-platform      implements them per platform (`TimerService`, `liftPlatformModule`); only `app` depends on it
  lift-ui            Lift's words and widgets, the exercise cues, the exercise figure and its demo modes (`demo/`)
  lift-testing       fake storage and DAOs, `FakeIntervalActivity`, `LiftTestClock`, `liftTestKoin`
  lift-today         Train's Strength pillar (`TodayRoute`), the gear, the strength tests
  lift-session       the session and its timers (`SessionTimers`), plan sheets, summary, programs, editor, recap
  lift-library       the exercise library, each exercise's page and editor, the picker
  lift-nav           Lift's nav keys (`nav/LiftRoutes.kt`) and `liftEntries`; Lift's flow tests
apps/
  app                `App.kt` (back stack, shell), `AppEntries.kt`, `BackStack.kt`, `di/AppKoin.kt`,
                     `nav/Routes.kt`, welcome/, weeksetup/ (Set up), export/; what the three hosts depend on
  androidApp         Android host: `IntervalApplication`, `AppActivity` (behind two launcher aliases), manifest,
                     res, ProGuard rules, `ShortcutActivity`, the Glance widget
  desktopApp         the development harness (Hot Reload, QA), not a shipped platform; owes no feature parity
  iosApp             iOS host: `ViewController.kt`, the Swift app, Xcode project, the WidgetKit widget, Live Activity
tooling/
  detekt-plugin      `./kotlin check detekt`
  lint-plugin        `./kotlin check lint`, `./kotlin do format`
```
Dependencies point toward `core/`: a feature depends on its side's `*-ui`, `*-data` and `*-domain` (through
`exported`), `app` on every feature and `lift-nav`, the interval side on `lift-api`/`lift-domain`/`lift-ui` where
History and the workout count Lift's sessions (their ViewModels take `LiftActivity`, never Lift's storage) and
`interval-ui` on `lift-ui` for the figure, the interval features on `interval-platform-api` and Lift's on
`lift-platform-api` (only `app` sees the platform modules), and `lift-nav` never on anything of the interval side.
`tools/check_module_rules.py` enforces this in CI: `lift/` never sees `interval/`; the pure layers (`core-time`,
`core-platform`, `core-testing`, the domains, the `*-api` and data modules) take no Compose, nor do their tests; an
`*-api` module depends on a domain alone; a feature never depends on a platform module that has an `*-api`; the
data modules depend on `core-platform`, not `core`; `*-testing` modules appear only under `test-dependencies`, and
a test dependency keeps every rule a dependency does (the interval side takes `lift-testing` only where
`LIFT_FAKES` lists the pair); a feature depends on another only where `FEATURE_EDGES` lists the pair; every library
applies a template; and no source under `interval/` names `LiftRepository`. A data module's tests may depend on its
side's `*-testing` even though that depends back on it.

Versions live in `libs.versions.toml` (`$libs.a.b.c` = alias `a-b-c`). Compose's version is set once, as
`compose.version` in `templates/compose-stability.module-template.yaml` (1.13.0-rc01, ahead of the toolchain's
1.12.1), and the `$compose.*` aliases follow it, but for Material3: JetBrains versions it with Compose since 1.13,
which the toolchain can't name, so `compose-material3` and the nav suite are catalog entries, bumped with
`compose.version`. Compose 1.13's Android artifacts need compileSdk 37.1 (`apps/androidApp/module.yaml`).

## Conventions

The short form. **Each rule's full text, and the walk-through of every feature that spans modules, is in
[docs/conventions.md](docs/conventions.md), a section each: read the section of the area you change before
changing it.**

- **Navigation 3**, one back stack in `apps/app/src/App.kt`. Adding a screen takes three edits:
  1. `@Serializable data object/class X : NavKey` in `apps/app/src/nav/Routes.kt` (a Lift page: `lift/lift-nav/src/nav/LiftRoutes.kt`)
  2. `subclass(X::class)` in `navConfiguration` (App.kt; a Lift key in `liftRoutes()`). Without it saving the
     back stack fails on iOS/desktop.
  3. `entry<X> { XRoute() }` in the entryProvider (`appEntries`, AppEntries.kt; a Lift page in `liftEntries`)
  `TodayTab` is the start destination and the root. A tab implements core's `Tab` and its title bar ends in
  `SettingsAction`. Train is one destination in three pillar tabs (Strength, Conditioning, Mobility;
  `apps/app/src/ui/Train.kt`). The Timer is a page pushed over Conditioning, always through `showTimer`.
- **Screens** are split into `XRoute()` (resolves the ViewModel with `koinViewModel<XViewModel>()`, a route's key
  with `{ parametersOf(id) }`, anything else with `koinInject()`; collects state) and a stateless
  `XScreen(state, callbacks)` that previews and tests drive directly. Each feature declares its ViewModels in its
  own Koin module (`<feature>/src/di/`): `viewModelOf(::X)` where every parameter is bound, else
  `viewModel { (id: Long) -> X(id, get(), …) }`. `VerifyAppModulesTest` checks the whole graph: a new route
  parameter goes in its `injectedParameters`.
- **Page layouts**: a pushed page that scrolls is a `ScrollPage`, a tab of cards a `TabGrid`; a pushed page pads
  `safeDrawing`, a tab pads nothing (the navigation bar is an overlay). Presets are saved or edited only through
  `PresetEditorHost`. Long list sheets pass `IntervalSheet` a `SheetList`; dot-joined wrapping text is `JoinedText`;
  Share opens core's `ShareCardSheet`.
- **ViewModels** expose `StateFlow<UiState>` from a private `MutableStateFlow`, entry-scoped by
  `rememberViewModelStoreNavEntryDecorator`.
- **DI is Koin DSL** (no annotations/KSP), **one container per process**, assembled in `apps/app/src/di/AppKoin.kt`
  (`appModules`) from each side's modules and the three platform modules. Only `apps/` may import `startKoin`,
  `stopKoin` or `GlobalContext`; tests build their own with `testKoin()`. Neither side binds anything the other
  needs. Constructor-inject everything; keep platform calls (clock, cues, storage) behind injected interfaces.
- **Storage**: `IntervalRepository` and `LiftRepository` and their repositories are the only things that touch it.
  A screen takes the store it uses (`SettingsStore`, `HistoryStore`, `SessionStore`, …; `InMemory*Store` fakes),
  never a repository. Plain models live in the domain; Room entities and DataStore keys stay in `data/` behind
  mappers. Settings change with `updateX { transform }`; failed writes surface on `writeErrors`. A schema change
  bumps the `@Database` version once per change, adds a migration and commits the new `schemas/` JSON.
  `ExportBundle.SCHEMA` moves at most once between tags: compare with the last tag's
  (`git show $(git describe --tags --abbrev=0 --match 'v*'):apps/app/src/export/ExportBundle.kt`), and give every
  new field a default.
- **Text**: every user-facing string lives in the `composeResources/values/strings.xml` of the module whose screens
  say it (a key two modules say is in both). ViewModels and domain code expose typed data; screens word it with
  `stringResource`/`pluralStringResource`. Spoken cues are worded by `SpeechQueue`; tones are `ToneSynth`'s.
  Preset names are stored data. Never load a resource from a common `test/`.
- **Theme**: `IntervalTheme` (`core/core/src/ui/Theme.kt`); fixed tokens (`Spacing`, `Radius`, `Sizes`, `Opacity`,
  `Motion`) in `Tokens.kt`, a side's own in `IntervalSizes`/`LiftSizes`/`AppSizes`. **Never write a raw dp,
  duration or scale in a screen** (the one exception: the intro's sizes in `splash/Splash.kt`).
- **Motion**: durations are `Motion.*` tokens; easings, springs and shared moves in `core/core/src/ui/Motion.kt`
  (`pressScale` on anything tappable, `rememberEntrance` + `enterRising`, `RollingText`) and the moments in
  `Moments.kt`. Looping decorative motion checks `prefersReducedMotion()`. Haptics go through
  `LocalHapticFeedback`, never a platform call; the workout's buzzes are cues through `CuePlayer`.
- **Shaders**: core's `shaderProgram(source)`, SkSL/AGSL's common subset, null where unsupported, so whatever
  draws with one keeps a plain fallback. A new shader goes in `ShaderSourcesTest`.
- **Icons and launch**: generated by `tools/generate_icons.py` (edit the script, not its outputs); iOS's icon is
  rendered by `tools/render_icon_3d.py`. The intro's `IntervalMark.kt` keeps its numbers in step with the launch
  screens.
- **Platform code**: `expect`/`actual` in `src/` + `src@<platform>/`. Prefer an interface injected via Koin over
  `expect class`. The desktop needs no actual beyond a no-op for platform features.

Feature walk-throughs in docs/conventions.md: the workout off screen (`WorkoutSession`, the services, Lift's
timers), time caps, sparring, mobility flows, Set up and the welcome, Health Connect, a class on a heart-rate
sensor, the heart rate read, reminders for the plan. Storage's section also holds the log's and the plan's rules
(sport days, logging by hand, moving a plan, `todayAgenda`, Today's layout).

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
