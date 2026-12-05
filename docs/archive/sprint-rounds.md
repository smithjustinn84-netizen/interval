# Rounds Sprint — "What happened on the mat"

Two weeks, 2026-12-04 to 2026-12-17, one developer and Claude Code, ten working days. The goal is to make a class
recorded on a heart-rate sensor worth opening a second time: each round tagged in a tap or two with who it was
against, how it went and where it got stuck, the tags shown wherever the class is, and the rounds read over weeks
in Trends. A release tag happens only when the user asks for one, never as a ticket.

## Context

Every ticket of this sprint is built and on `main` by 2026-12-05, and the sprint was checked as a whole that day:
the whole JVM run, `./kotlin build` with iOS linked, and the device check of ticket 6 on `amper-37`. It is archived.

The app is for someone who owns a bell or two and trains BJJ or climbs most of the week
([product-review.md](../product-review.md), the product direction). A class on the sensor is synced into the Log with
its rounds found by `detectRounds` (`interval-domain`, `timer/Rounds.kt`), each with its heart rate and how far that
fell after. That is all a round is today: numbers, found afresh at every read, nothing of them stored
([conventions.md](../conventions.md), a class on a heart-rate sensor). The backlog's "Round tags and trends" is this
sprint; what it left in the backlog stays there (the detector's tuning on real classes, composure, the class in
Health Connect, a class on iOS).

No acceptance spec drives a workout or a Lift session with a sensor, though `FakeLiveHeartRate` can. Everything here
leans on the heart rate, so the sprint opens by holding what is already built in specs.

## Decided before the tickets

- **A class's rounds are kept once one is tagged, not once it is synced.** A class no one has tagged keeps being
  read afresh, so a retuned detector (its constants are still a first reading, its tuning waiting on a sensor in
  hand) reads it anew. Tagging any round of a class freezes all its rounds as they were found, then and there, so a
  tag never moves to another stretch of the class. Room can't run `detectRounds` in a migration, so nothing is
  filled in for the classes already kept: a null `rounds` column means "found afresh", as every class is today.
- **A class synced again keeps its kept rounds and their tags.** A class is known by the moment it started and a
  second sync of it replaces the row; the replacement carries the rounds and tags over.
- **Tags are typed in the domain and worded on screen.** `RoundTags` (`interval-domain`, `model/SportClass.kt`
  beside `ClassRound`): `partner: Partner?` (Newer, Even, Better), `went: RoundWent?` (Rough, Even, Well) and
  `stuck: Position?` (Standing, Closed guard, Half guard, Under side control, Under mount, Back taken, Passing),
  every one optional. Stored and exported by a stable key each, as `Sport.exportKey` is; worded by
  `interval-history`'s `strings.xml`.
- **Which classes take which tags.** Every class's rounds take a partner and how it went; the position is offered on
  a BJJ class alone, its words being BJJ's. A climbing or running class rarely has rounds found, and when it does
  they are tagged as any other's.
- **Schemas.** `AppDatabase` moves once, 20 to 21: `sport_class` gains a nullable `rounds` text column, the kept
  rounds and their tags as JSON as `samples` is (`ClassesJson.kt`), with a migration, its test and the new
  `schemas/` JSON. `ExportBundle.SCHEMA` stays 16, moved already since `v0.4.0` (which wrote 4): `ClassExport` gains
  `rounds`, defaulting to none, and a file's kept rounds are taken as they are, `detectRounds` run only on a class
  that has none.

## Explicitly not this sprint

- **A round marked "not a round"**, or one moved, split or joined by hand. A wrongly found round can be left
  untagged; the detector's tuning is the fix, and it waits on real classes ([backlog.md](../backlog.md)).
- **Tuning `detectRounds`**, the H10's rounds by heart rate alone, composure: all wait on a sensor in hand.
- **Tags typed freely**, a partner by name, a note a round. The class keeps its sport day's note.
- A release tag, the R8 smoke test, dating the changelog.

## Definition of done (every ticket)

- The ticket's spec or step failing first where it is user-facing (outer loop), then unit tests driving the logic.
- `./kotlin test -p jvm` for the modules touched and those that depend on them, and `./kotlin check lint detekt`;
  `python3 tools/check_module_rules.py` where a dependency moves. The whole JVM run and `./kotlin build` (links iOS)
  once, before the sprint is called done, with `./kotlin test -p android` where `src@android/` changed.
- Every new screen state has a `@Preview` drawn to PNG and looked at, on a phone and a tablet.
- A line under `## [0.6.0] — Unreleased` in `CHANGELOG.md` where a user could tell.
- One commit per ticket on `main` (`jj`), message in the repo's `Area: what changed` style.

Sizes: XS ≤ half a day, S ≈ 1 day, M ≈ 2 days. Tickets 1 to 5 come to eight days; ticket 6 is days 9 and 10.

## The backlog, in order

### 1. The heart rate through a workout and a session, in specs · S

- Interval side: `WorkoutHeartRateAcceptanceTest` (`apps/app/test@jvm/acceptance/`), its steps in a file of their own
  (`HeartRateSteps.kt`; `ClassSteps.kt` and the driver are at their size limit, so `heart` comes out of
  `ClassSteps.kt` to be shared). A sensor paired, a workout started: the readout's heart rate follows the sensor and
  says its zone; the summary has the workout's average, recovery and heart load; the Log's page of it has them too.
  A sensor that drops out mid-workout leaves the readout without a number and the workout running.
- Lift side: `LiftHeartRateAcceptanceTest` (`lift/lift-nav/test@jvm/acceptance/`, `liftScenario`): a session's heart
  card follows the sensor; in a rest it says "ready" once the heart rate is down in zone 2.
- Done when: both specs pass against the app as it is (this ticket finds what is built; a step that can't pass is a
  bug, fixed here or written into the backlog).

- As built (2026-12-03): both specs pass against the app as it was; nothing in the app changed. The interval side's
  `WorkoutHeartRateAcceptanceTest` and its `HeartRateSteps.kt` (`heart` is now `internal` in `ClassSteps.kt`): the
  readout's heart rate by its zone's name too ("142 beats per minute, Zone 3, Tempo"), gone while the sensor is out
  of reach and the workout still running, the summary's and the Log page's "Average · 160 peak · Heart load …". Two
  things in the harness, not the app, had to move for it. The workout places each reading by the wall clock, which
  `appTest` keeps still while `letTimePass` moves the workout's time, so every reading fell in one sample and no
  heart load showed: `heartBeatsFor` moves both, a reading a second as a sensor sends. And the readings are
  collected on the main thread behind a test's tight loop, so the clock had moved on before each was placed:
  `FakeLiveHeartRate` counts each reading once handled (`taken`, and its `collectors`), and the step waits for it.
  A workout holds the stream with no sensor paired, which `LiveHeartRate.start` makes a no-op, so the spec with none
  asserts only that nothing shows. Lift's `LiftHeartRateAcceptanceTest` (`LiftHeartRateSteps.kt`;
  `LiftAppFixture.heart`): the session's page follows the sensor, a rest says "high" at 175, "easing" at 150 and
  "ready" at 125, zone 2, and a session finished lets the stream go.

### 2. A class's rounds kept once tagged · M

- `RoundTags` and its three enums (above); `ClassRound.tags: RoundTags = RoundTags()`; `SportClass.roundsKept`.
- `AppDatabase` 21, `SportClassEntity.rounds: String?`, encoded and decoded beside the samples (a column unreadable
  reads as null, so the class is found afresh rather than lost).
- `HistoryStore.tagRound(startedAtEpochMillis, round: Int, tags: RoundTags)`: keeps the rounds as last read, with
  this one's tags, in one write. `keepClass` of a class already kept carries its kept rounds over.
- `ClassExport.rounds` (start, end, heart rates, drops and the three tags' keys), and `toDomain` taking them as they
  are.
- Done when: `RoundsTest`-style unit tests for the JSON (unknown keys read as no tag), the migration test (a v20 row
  reads with no kept rounds), a repository test (tag, sync again, the tag stays; a class untagged still read afresh),
  and an export-import round trip keeping every tag.

- As built (2026-12-03): `RoundTags`, `Partner`, `RoundWent` and `Position` in `SportClass.kt`, with `ClassRound.tags`
  and `SportClass.roundsKept` last and defaulted, and `List<ClassRound>.tagged(roundIndex, tags)`. The store's call is
  `tagRound(startedAtEpochMillis, roundIndex, tags)`, the index from 0 as `rounds` lists them, the tags whole (what
  they leave out is cleared); it reads the row and writes its rounds in one write (`SportClassDao.find` and
  `keepRounds`), and `keepClass` reads the kept rounds in the write that replaces the row. A tag is kept by a key, as
  a sport is: lowercase in the column (`ClassesJson.kt`, `StoredRound`), by name in the file (`SportExport.kt`,
  `RoundExport`), each read through a lookup, so a key this build doesn't know is no tag and leaves the rest. A rounds
  column unreadable, or with no round left in it, reads as found afresh; a kept round outside the recording is left
  out of the column and makes a file unreadable, as a heart rate no heart has does. `AppDatabase` 21 is an
  `AutoMigration`; `AppMigrationTest` builds version 20 from its `schemas/` JSON, every table, to open one. A class
  exports its rounds only where they are kept, so one untagged is still found afresh on the other phone. Tests:
  `ClassRoundsTest` (interval-data), `AppMigrationTest`, and `AppDataImporterTest`'s tagged class across a file.

### 3. Tagging a round on the class's page · M

- Outer loop first: `ClassRecordingAcceptanceTest` gains "a round tagged on the class's page stays tagged" (tag
  round 2, go back, open it from the Log, see its tags), with `journeys/class-recording.xml`'s step.
- A round's row on `ClassDetailScreen` opens a sheet (`IntervalSheet`) of three rows of chips, each a tap to set and
  a tap to clear, the position's row on a BJJ class alone. Each tap is kept at once (`ClassDetailViewModel.tag`),
  nothing to save.
- The row says its tags after its numbers ("Even · Went well · Half guard"), as `JoinedText`.
- Done when: the spec passes, `ClassDetailViewModelTest` covers the tag and a BJJ-only position, and the sheet's and
  the tagged page's previews are looked at.

- As built (2026-12-03): `RoundTagSheet.kt` (interval-history): a chip a choice in a `FlowRow` under each tag's
  label, read out as a radio button, a tap on the one set clearing it; Done only closes it. `ClassDetailViewModel.tag`
  takes the round's number from 1, as its row says it, and drops the position on a class not of BJJ
  (`RecordedClass.offersStuck`). A round's row is a button ("Tag round") whose third line is its tags as
  `JoinedText`, the partner and the position by their chip's word and how it went as "Went …" ("Better · Went well
  · Half guard"); an untagged one ends in "Tag" in the accent. `roundTagsText` words the tags for ticket 4's Log row
  too. The row is no longer a heading, being a button. The spec's steps are in `RoundTagSteps.kt`; the journey's
  steps tag round 2 and see it again from the Log. Previews: `ClassDetailScreenPreview` (one round tagged, one not)
  and `RoundTagSheetPreview`, looked at on a phone and a tablet.

### 4. The tags where the class is shown · S

- The Log's class row says how its rounds went where any is tagged ("3 rounds · 2 went well").
- The class page's head counts the rounds by how they went under the heart rate.
- Done when: the spec's Log step and a `HistoryViewModelTest` case pass, and the row's preview is looked at.

- As built (2026-12-04): `WentCounts` (`HistoryUiModels.kt`), counted from the rounds tagged with how they went, on
  `ClassRow` and `RecordedClass`; `roundsWent` words both ("5 rounds · 2 went well · 1 went rough", each count only
  where any round went so), the Log's row adding the length after it, now as `JoinedText` so the longer line wraps
  after a dot. A round tagged with its partner or position alone is counted as a round and nowhere else. The page's
  line sits under the heart rate's "Average · … peak". The spec's tag scenario sees both, and the journey says so.
  `HistoryScreenPreview` has a BJJ class with tagged rounds (seen on the tablet, where the day's rows show) and
  `ClassDetailScreenPreview` its line, looked at on a phone and a tablet. `HistoryClassesTest` (out of
  `HistoryViewModelTest`, at detekt's size limit) keeps its classes in a `runTest` of their own, as
  `ClassDetailViewModelTest` does: built inside one, the ViewModel's midnight ticker keeps the test waiting for good.

### 5. Rounds in Trends · M

- `trends()` takes the classes too (pure, `interval-history`'s `trends/`): rounds a week over the 12 weeks beside
  time trained; of the tagged rounds, how they went against each partner's level; the positions most often stuck
  in, over the 12 weeks, on BJJ classes.
- A card of its own on Trends, shown once any round is tagged (rounds a week shows from the first class).
- Done when: `TrendsAcceptanceTest` gains the card's step, `TrendsTest` covers the counts (an untagged round counted
  as a round and nowhere else), and the card's preview is looked at.

- As built (2026-12-05): `TrendWeek.rounds` counts every round found in the week's classes, tagged or not, by the
  moment the class started, as its heart load is; `Trends.partners` (`PartnerRounds`: the rounds tagged with a
  partner's level, newer to better, and `WentCounts` of those tagged with how they went too) and `Trends.stuck`
  (`StuckRounds`: BJJ classes alone, the `STUCK_LISTED` three most often, ties in the positions' order) count only
  the classes inside the twelve weeks. The card is `RoundsTrend` (`TrendsRounds.kt`, `TrendsScreen.kt` being near
  detekt's function limit): `WeekTrend`'s bars, now with a `footer`, then "Against better" over "3 rounds · 1 went
  well" (`roundsWent`, the Log's words) and "Stuck most in" over "Half guard × 4 · …". It shows with the first
  class that has rounds, the tags under it once any is tagged. Core's `JoinedText` gained `partsKept`, so the
  positions' line wraps only after a dot, never inside "Back taken × 1". `TrendsAcceptanceTest`'s class scenario
  (sync, tag round 2, open Trends) and `journeys/trends.xml`; `TrendsTest` (a round untagged counted in its week
  alone, a round with no partner out of the table, a position on a climbing class ignored, a class before the
  weeks left out) and `TrendsScreenTest` (the bars before any tag, the tags after); `TrendsScreenPreview` with
  rounds and tags, looked at on a phone and a tablet.

### 6. Docs, the device and the sprint's check · S

- `conventions.md`'s class section says rounds are kept once tagged; `modules.md` and `architecture.md` where they
  name what a class stores; the backlog keeps what this left.
- On `amper-37`: a class brought in by importing a backup that holds one (no sensor reaches the emulator), its
  rounds tagged, the Log and Trends looked at, at a font scale of 2 too.
- The whole JVM run, `./kotlin build`, and this file's "As built" written as each ticket lands.

- As built (2026-12-05): `conventions.md`'s class section says a class's rounds are kept once one is tagged, where
  the tags live (`sport_class.rounds`, Room 21), how a backup carries them and where they show; `architecture.md`
  and `modules.md` say what a class stores; the backlog's "What the rounds sprint left" holds a round marked not a
  round or moved by hand, tags typed freely, and tagging on real classes. The whole JVM run passed (2703 tests) and
  `./kotlin build` linked iOS. On `amper-37`, the release build of ticket 5's commit installed over the last one
  (data kept), a backup of six BJJ classes over a month, two of them tagged, imported (written by the app's own
  exporter in a throwaway test, deleted after): the Log's rows said how the tagged classes' rounds went
  ("4 rounds · 1 went well · 1 went even · 1 went rough · 44:00"), the class's page had its kept rounds and tags,
  a third round was tagged there, and Trends' card counted it all as the tags say (rounds 2, 0, 4, 8 and 7 a week,
  usual 4; against newer, even and better; half guard, closed guard, under side control). At a font scale of 2 the
  Log's rows wrap after a dot, and the card's partner line broke inside "3 went rough": every line of the card now
  keeps its parts whole (`partsKept`), as the positions' did. Seen on the way, not changed: the import's review
  counts the sport days as "6 workouts" and names no class; and the three positions listed cut a tie by the
  positions' order, so a position as often stuck in as the third can be left off.
