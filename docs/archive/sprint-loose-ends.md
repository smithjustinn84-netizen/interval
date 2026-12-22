# Loose Ends Sprint — "What the last sprints saw on the way"

One week, 2026-12-05 to 2026-12-11, one developer and Claude Code. Most of the backlog waits on hardware (a sensor
on the mat, a phone with music, an iPhone). This sprint takes the things it holds that need none: four small
faults or open questions the device checks of the last sprints saw and left. A release tag happens only when the
user asks for one, never as a ticket.

## Context

Every ticket of this sprint is built by 2026-12-22, and the sprint was checked as a whole that day (ticket 5). It is
archived.

Each item comes from [backlog.md](../backlog.md): the import's review and Trends' tie from "What the rounds sprint
left", the deadlift's tag from "Seen on the emulator, 2026-11-30", and the notification prompt from the same
section. Each is deleted there as its ticket lands.

## Decided before the tickets

- **The notification prompt is asked once, then never on its own again** (the user, 2026-12-05). Today a workout
  asks each time its screen opens, Lift once a session, the reminder each time it is turned on, and nothing keeps
  count: Android stops showing its sheet after two refusals, so the second no is asked for. From now on the app
  keeps that it asked, one flag shared by the workout, Lift and the reminder, and asks only while it has never
  asked. iOS asks once by itself already, so the flag matters on Android alone, and lives in its `actual`
  (`core`, `src@android/`), beside the ask. While notifications are off, Settings shows a row that says so and
  opens the system's page for them, as the battery row does (`BatteryUse`).
- **The import's review counts a sport day as a sport day.** Its "workouts" are the workouts alone; a sport day
  is "sport days" (the Log's word), and a class recorded on a sensor is said too, as "recorded classes", since a
  backup of them is what brings one to a phone that never paired the sensor.
- **Trends lists every position tied with the third.** Three most often stays the rule; a position stuck in as
  often as the third is listed with it rather than cut by the positions' order. Seven positions bound the line.
- **The deadlift's set-up at the floor is a phase of its own**, `RepPhase.SetUp`, worded "Set up" with the cue it
  has now ("Hinge back, shins vertical"). Its lit written cue stays the first, as the hike pass's is in
  `namedPhaseCues`, so nothing the deadlift shows moves but the tag's word. The swing's hike pass keeps its word.
- **Schemas.** Nothing stored moves: no Room version, `ExportBundle.SCHEMA` stays 16.

## Explicitly not this sprint

- Everything waiting on a device or a sensor ([backlog.md](../backlog.md)), the program catalogue (C3), and a release
  tag, the R8 smoke test or dating the changelog.

## Definition of done (every ticket)

- The ticket's spec or step failing first where it is user-facing (outer loop), then unit tests driving the logic.
- `./kotlin test -p jvm` for the modules touched and those that depend on them, and `./kotlin check lint detekt`.
  The whole JVM run and `./kotlin build` (links iOS) once, before the sprint is called done, with
  `./kotlin test -p android` where `src@android/` changed.
- Every new screen state has a `@Preview` drawn to PNG and looked at, on a phone and a tablet.
- A line under `## [0.6.0] — Unreleased` in `CHANGELOG.md` where a user could tell.
- One commit per ticket on `main` (`jj`), message in the repo's `Area: what changed` style.

Sizes: XS ≤ half a day, S ≈ 1 day. Tickets 1 to 4 come to three days; ticket 5 is a fourth.

## The backlog, in order

### 1. The import's review counts sport days and classes as themselves · S

- `ImportCounts` (`interval-settings`, `DataImporter.kt`) gains `sportDays` and `classes`; `readImport`
  (`apps/app/src/export/ImportPlanner.kt`) counts new sport days there rather than in `workouts`, the new recorded
  classes in `classes`, and both in what the file holds, so "already here" counts a class already here too.
- `ImportSheet`'s `countsText` says them ("2 workouts, 6 sport days, 2 recorded classes"), new plurals in
  `interval-settings`' `strings.xml`; the import's "Imported …" message too.
- Done when: `ImportAcceptanceTest` imports a backup with sport days and a class and reads them in the review,
  `AppDataImporterTest`'s class and sport-day cases count them as themselves, and the sheet's preview with them is
  looked at.

- As built (2026-12-05): `ImportCounts` gained `sportDays` and `classes`, counted by `readImport` apart from the
  workouts, and a file's classes join what it holds, so one already here is counted among "already here".
  `countsText` says them after the workouts ("12 workouts, 6 sport days, 2 recorded classes, 5 Lift sessions"),
  in the review and in "Imported …" (`import_sport_days`, `import_classes`). `ImportAcceptanceTest`'s new scenario
  imports `SPORT_DAYS_EXPORT` (0.2's file with two BJJ days and a class added) and imports it again;
  `AppDataImporterTest`'s class and sport-day cases count them as themselves. `SettingsImportPreview` draws the
  sheet, looked at on a phone and a tablet.

### 2. Trends keeps a tie for third · XS

- `Trends.stuck` (`interval-history`, `trends/Trends.kt`) takes the three most often and every position as often as
  the third, in the positions' order within a count.
- Done when: `TrendsTest`'s positions case lists the tied position it now drops, and a case of four tied lists all
  four.

- As built (2026-12-05): `stuckRounds` ranks as before, then keeps every position as often as the third
  (`STUCK_LISTED`), so the card can name more than three, still wrapping only after a dot. `TrendsTest`'s positions
  case lists back taken beside closed guard and under mount; two new cases list four tied for first, and leave off
  a position less often than the third. No changelog line: the card is new in 0.6.0, unreleased.

### 3. The deadlift's set-up worded as itself · XS

- `RepPhase.SetUp` (`core`, `ui/ExerciseRep.kt`), its label and cue (`RepPhaseWords.kt`, core's `strings.xml`);
  `DeadliftRep` (`lift-ui`, `demo/SwingDemos.kt`) tags its floor frame with it and `namedPhaseCues` maps it to the
  first cue.
- Done when: `BellDemosTest` holds that the deadlift has no hike pass, and `ExerciseLibraryAcceptanceTest` and
  `journeys/exercise-library.xml` read "Set up" where they read "Hike pass".

- As built (2026-12-05): `RepPhase.SetUp` (`core`, last in the enum), "Set up" with the hike pass's cue, worded in
  `RepPhaseWords.kt` (`rep_phase_set_up`, `rep_cue_set_up`); `DeadliftRep`'s floor frame takes it and
  `namedPhaseCues` maps it to the first cue, as the hike pass was, so the lit cue doesn't move. `BellDemosTest`
  holds the set-up there and no hike pass; `ExerciseLibraryAcceptanceTest`'s deadlift scenario and
  `journeys/exercise-library.xml` read "Set up". The changelog's deadlift line says so. No preview changed: none
  draws the deadlift, and the spec reads the tag on its page.

### 4. The notification prompt asked once · S

- Android's `AskToShowNotifications` keeps that it asked (the app's own `SharedPreferences`) and asks only while it
  never has; Lift's per-session flag and the workout's ask go through it unchanged. The KDocs say so.
- A platform read of whether notifications are allowed and a way to open the system's page for them
  (`core-platform`, as `BatteryUse` is; desktop says allowed), and a Settings row, shown only while they are off.
- Done when: `SettingsScreenTest` shows the row while they are off and not while on, its preview is looked at, and
  on `amper-37` a fresh install declined once is not asked again at the next workout, and Settings' row opens the
  system's page.

- As built (2026-12-22): Android's `AskToShowNotifications` keeps that it asked in a preferences file of its own
  (`notification_prompt`), written as the prompt goes up, and asks only while it hasn't; both backup rules leave the
  file out, so a phone restored from a backup is asked. `NotificationCheck` (`core-platform`) says whether
  notifications may show (Android `areNotificationsEnabled`, iOS anything but a refusal, the desktop always) and
  opens the system's page for them. Settings' "Notifications" row sits under "Battery use" while they are off, on a
  new Android install too until they are allowed. `SettingsScreenTest` and a `SettingsAcceptanceTest` scenario hold
  the row; `SettingsScreenNotificationsOffPreview` was looked at on a phone and a tablet. On `amper-37` (the release
  build over the one there, its data kept, the permission reset rather than a fresh install) one "Don't allow" was
  not followed by a prompt at the next workout, with Android itself still free to ask, and the row opened the
  system's page and went once they were on. A true fresh install, checked with ticket 5, did the same at its second
  workout. iOS compiles; its row has not been seen on a simulator.

### 5. Docs, the device and the sprint's check · S

- `conventions.md` where it names the prompt or the import's review; the backlog's items deleted as they land.
- On `amper-37`: a backup with sport days and a class imported and its review read, the deadlift's tag in the
  library, ticket 4's step.
- The whole JVM run, `./kotlin build`, and this file's "As built" written as each ticket lands.

- As built (2026-12-22): the whole JVM run passes (2721 tests), `./kotlin build` with iOS linked, `core`'s and
  `core-platform`'s Android tests, and `check lint detekt`. A first JVM run beside the iOS build and an emulator had
  two timeouts (`WorkoutScreenTest`'s shared picture, `WorkoutHeartRateAcceptanceTest`'s live heart rate); both
  passed again by themselves and in the whole run on a quieter machine. The device check ran on a phone-sized
  API 37 emulator made for it, `amper-37` being in use, with ticket 4's release build installed fresh: a backup
  with sport days and a class was reviewed as "2 workouts, 2 sport days, 1 recorded class" and its class was in the
  Log after; the deadlift's tag read "Set up", "Push the floor", "Stand tall" and "Hinge down" in step with its
  cues; and one "Don't allow" was not followed by a second prompt. `architecture.md` said the export's schema was
  10; it is 16. The README's list of sprints gained this one and the rounds sprint.
