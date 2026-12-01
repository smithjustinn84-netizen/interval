# Kettlebell coaching: what Lift does for the lifter, and what it will

How the app coaches a kettlebell lifter: it picks the day's load and volume, guides the set, watches the grip,
progresses past fixed bell sizes, and gives benchmarks to chase. The analysis follows a coach and
product-manager brief written on 2026-11-07. Each section says what is built, what is planned and where it
lives.

The principles are the brief's:
- Hinge and squat are different movements.
- The grip needs its float.
- 15:15 and the Armor Building Complex (ABC) are the conditioning protocols.
- The trunk is trained by resisting movement, not by flexing.

## 1. The day's workout, adjusted to the lifter

**The movement of a lift.** Every built-in lift has a `Movement` (`lift-domain`, `Movement.kt`), with four parts:
- **pattern**: Hinge, Squat, Lunge, Press, Pull, Carry, GetUp, Core or Other. A swing is a hinge and a goblet squat is a squat; the app never treats one as the other.
- **tempo**: Ballistic (swings, cleans, snatches, high pulls, jerks), Grind (presses, squats, rows, get-ups) or Hold.
- **grip**: 0 to 3.
- **perRep**: how many lifts one logged rep of a complex holds. The ABC is 2 cleans, a press and 3 squats, so 6.

A custom lift's movement is worked out from its equipment and how it is measured.

**Readiness** (`Readiness.kt`): Fresh, Normal or Taxed. It is worked out from what is logged:
- the last session's effort;
- any interval workout of the app's felt very hard or more within two days (`WorkoutEffort`, through
  `IntervalActivity`'s `efforts`), so a 15:15 all out counts as a hard session does and a later easy one hides none;
- BJJ logged today or yesterday on top of a grip above the weeks before; the days come through `IntervalActivity` with their sport;
- the grip load.

A class that is planned but not yet logged doesn't count.

**On a Taxed day** the app offers an easier day (`Autoregulate.kt`). It is offered, never imposed:
- grinds go a bell down, or a pair down when two bells are used;
- an EMOM of ballistics loses about a quarter of its minutes (20 becomes 15, Dan John's "leave something in the tank");
- sets of ballistics lose a round;
- rest follows the tempo: grinds rest longer, ballistics and holds shorter;
- where a program has a day much lighter on the grip, it offers that day instead.

**Equipment.**
- A lift done with two bells steps up only to a weight the lifter owns a pair of (`GearStore.pairs`).
- Bells come in fixed sizes. Before the next one, progression goes through density, more work and a harder lift at the same bell, as the jump calls for (section 4).

## 2. Guidance and safety during the set

Lift's timers speak, never mid-rep:
- **Speech for Lift.** The speech engine is `Speaker` in `core-platform` (Android's text-to-speech, iOS's synthesizer, none on desktop), one per process. The timers hand typed lines (`Coaching`, through `LiftVoice`) to `SpokenCoaching`, which words them. Settings' Voice switch governs Lift as it does the interval side (`IntervalActivity.voice`).
- **Set-up cues.** At an EMOM minute's count-in, nine seconds before it (`EmomClock.countInsBetween`), Lift says one of the lift's three cues (`cues.xml`), the minute's own so they rotate. From the second minute on, it speaks only once the minute before has its set done, since until then the lifter may still be lifting. In the last ten seconds of rest (`RestClock.setUpBetween`) it says the next lift's set-up cue: the plan's next, or the Next set card's.
- **Fault cues.** A loaded kettlebell hinge has faults (`Fault` and `Exercise.faults`, from its `Movement`); a thrown one has more, and the snatch has one of its own. One is said as the rest after a set starts, or as an EMOM minute's set is done: at most once a set, a different one each set. The worst is shown under the set's figure ("Watch for · …"):
  - **Squatting the swing**: "Hips back, shins stay vertical."
  - **Death grip in the float**: "Loosen at the top, grip on the way down." Squeezing through the float wears the forearm flexors and tears calluses.
  - **Wrist flexion in the hinge**: "Knuckles to the floor, wrist straight." A straight line from elbow to handle spares the wrist extensors.
  - **Late hand insertion on the snatch**: "Punch through before it lands."

  An exercise's page lists them under Watch for, under its cues. Squatting the hinge is the one a drawing can
  show, so tapping it has the lift done squatted, marked "Done wrong": by the figure (`ExerciseDemo.doneWrong`,
  lift-ui), or on a flagship lift's page, which draws it from the side with its bell's path instead, by that
  diagram (`ExerciseRep.doneWrong`). The others are words alone, since a grip, a wrist round a handle or a hand a
  moment late don't show on either.
- **Safety lines.** Each is said in place of a set-up cue (a rest's last ten seconds, an EMOM's or a density block's count-in), since the speaker cuts a line short when the next starts; a session opening before its first set says the one due at once.
  - **"Groove five light first."** Before a ballistic lift's first set at a bell, or a pair, heavier than any it has been done at, 15:15's snatches counted (`firstAtBell`, `Safety.kt`), with a lighter bell owned to groove with. Once for each lift and bell a session; a free session's opening leaves it out, as its card's lift may not be the one done.
  - **"Stop a rep early."** Once a session on a Taxed day (`Readiness`, the same reading as the easier day's offer, `EasierDay.taxed`), after a groove line due.

## 3. Grip and fatigue

**Grip load** (`Grip.kt`): reps × the lifts in a rep × the lift's grip.
- A ballistic set weighs half again, for the catch and the float.
- A set with two bells weighs double.
- A hold counts its seconds.
- A BJJ day adds a fixed amount, about a hundred two-hand swings, for the gripping in the gi.

**Fatigue** compares this week's load against the four weeks' weekly average. Above 1.3 the grip is overreached. A first week never counts, since it has no average to compare against yet.

**Where it shows:**
- **Lift's Lately group**: the week's grip load, how much of it was ballistic, and the overreached warning.
- **The session summary**:
  - "Heavy grip day" when the session tops the month's daily average by half;
  - after a hundred snatches or three hundred one-hand swings, a line on hand care: file the calluses, chalk, relax at the float.

**When the grip is taxed**, the easier day above swaps grip-heavy ballistics for leg-dominant and low-grip work: goblet squats, get-ups, carries done short.

## 4. Progression by density, not only by weight

**Density** (`Density.kt`) is reps per minute across a lift's sets in a session. Each set's start is inferred from its time logged and the lift's pace.
- Sets logged in a batch afterwards give no density, since their inferred times overlap. So a pace record or a benchmark is always one the lifter actually did.

**The ladder past fixed bell sizes** (`rungOf`, `Progression.kt`). A block steps only once every planned set,
each ladder rung too, was done at its reps and bell. How it climbs depends on how big the jump to the next owned
bell is (a two-bell block counts only pairs owned):

| Jump | Ratio | For example | What comes before the bell |
|---|---|---|---|
| Small | up to 10% | 24→26 | the reps up the range |
| Medium | over 10% and up to 20% | 16→18, 20→24, 24→28 | the reps, denser, then more |
| Big | over 20% | 16→20, a gap like 16→24 | the reps, denser, more, then a harder lift |
| None | no heavier bell owned | — | as Big, then Topped out |

The rungs, tried in order. The first with room left is the step:
1. **Reps** up the range.
2. **Denser.**
   - Sets: rest shortens 15 s at a time, down to 30 s for ballistics and 60 s for grinds.
   - An EMOM with no range: a rep more a minute, up to 10 for ballistics and 5 for grinds, and only while the
     minute's work by the lift's pace (`secondsPerRep`) fits 45 s of it (`EMOM_WORK_SECONDS`). A complex of three
     lifts or more to a rep (Iron Cardio, the ABC) keeps its reps a minute.
3. **More.**
   - Sets: a set more, up to 10 for ballistics and 5 for grinds.
   - An EMOM with no range: a minute more, up to half as many again as it started at (`EMOM_MINUTES_GROWTH`), never
     past 30. A ranged EMOM keeps its minutes: the range, then a harder lift or the bell. So a program's
     six-minute round stays a round, and 20 snatches a minute never grows into half an hour of them.
   - A ladder: another ladder, up to 5. If its rungs climb from 1, a rung more after that, up to 5. That is the
     Rite of Passage's 3 ladders of 1-2-3, then 5, then 5 of 1-2-3-4-5.
4. **A harder lift at the same bell**, once (`Variations.kt`):

   | From | To |
   |---|---|
   | Two-hand swing | One-hand swing |
   | High pull, half snatch | Snatch |
   | Push press | Strict press |
   | Goblet squat | Front squat |
   | A lift that can take two bells | The same lift with two, once a pair of that bell is owned; never the snatch |

   It starts where the block started and climbs rungs 2 and 3 itself. A lift the user made has none, nor does a
   ladder of set counts that doesn't climb from 1 (10,000 Swings' 10-15-25-50), which is volume, not strength.
5. **The next bell**, back where the block started: its own lift again, the reps at the bottom of the range, and
   Lift's rest.

With nothing left and no heavier bell, the summary says Top of the range. Sets with no range then take a rep more,
up to 20 for ballistics and 12 for grinds (30 for bodyweight, the mat or a band), except the get-up: it is done a
rep at a time, so at the heaviest bell it is topped out. A carry or hold of a bell goes five seconds more up to a
minute (`CARRY_MAX_SECONDS`), then the next bell back at its seconds, so the grip is loaded more rather than hung on
for longer; a hold with no bell stops at two minutes. `ProgramSafetyTest` walks every built-in block sixty steps
under three sets of gear and holds all of this.

`Block.origin` keeps the block as it stood before its first step at the bell that wasn't a rep. That is what the
bell step goes back to. A block keeps its own rest (`Block.rest`) once it has stepped.

The summary's Next time says why each step is the one it is:
- "Denser first: the same work in less rest";
- "More work at 16 kg";
- "Same bell, harder lift";
- "Back to where it started, at 20 kg".

Holds, bars, bands and bodyweight keep their own steps. A density block steps by its rounds (below).

**Pace records** sit beside the heaviest, most reps and longest hold: "New best pace: 9.4 swings a minute at 24 kg."

**A time-capped block** (`BlockKind.Density`, `DensityClock`): as many good rounds as you can in a cap of 5 to 30
minutes, the ABC's second option. The program editor offers it as "Time cap". The session runs it on its
own page: a tap a round, the rounds rolling up beside the best to beat, and the voice calling only the clock (five
minutes, one minute, then time and the rounds), never a word mid-round. The rounds are the sets of its lift logged in
the cap; a round's reps go up by one once the last two sessions each beat the best before them, and the bell waits.
The summary says the rounds, and "New best: 15 rounds in 20 min" when it beat the block's best.

**15:15's snatches** (`SnatchCount` on the interval side's `HistoryEntry`, `IntervalSnatches` across
`IntervalActivity`, `intervalSets` in `IntervalSnatches.kt`): at the end of 15:15 MVO2, or any kettlebell preset of
the user's that switches hands, the summary asks "About how many snatches a set?" (7–9 is the target), with the bell,
picked from those owned. A finished workout's page in the Log can set it later. Nothing is counted until the lifter
says. Lift reads each counted workout as a set of that many snatches at that bell per work interval done, a hand at a
time, logged as the interval ended, at every read and never stored, so a second import or an edit can't double them.
They count toward the lifetime total and its milestones, the snatch test (ten sets of eight in five minutes is 80,
named "from 15:15 MVO2"), the pace, and the grip's load, and through it readiness and the easier day.

## What ships, and why

The built-ins are curated for someone who trains a sport as well, BJJ first, and expects to be lifting at sixty.

- **Every new program covers the basic moves across its week**: push, pull, hinge, squat, a loaded carry and
  getting up off the floor. A carry ends each day (`StrongForLife`, `BjjOneBell`).
- **Beside a sport, two strength days of about twenty minutes**, nothing to failure. `BjjKettlebell` is the one for
  a pair, `BjjOneBell` for a single bell (`grapplersPrograms`); Set up starts a grappler on whichever the bells suit
  and plans 15:15 on a third day while the mat takes two days or fewer, once a snatch is in the log (a set in Lift or
  a 15:15 done): forty rounds of snatches are no first meeting with the lift.
- **A program is retired, never deleted or edited.** A built-in is stored by its id and a past session is planned
  again from its blocks, so a shipped day never changes: a better version is a new id, and the old one joins
  `retiredPrograms`, which `programCatalogue` leaves out for everyone but whoever follows it. Retired so far: the
  daily swings and get-ups (Simple & Sinister says it), the clean and press EMOM and the long cycle (presses and
  jerks on the minute under fatigue), Grip and pull (the mat loads the grip already) and the bodyweight EMOM
  (burpees on the minute); then, to keep the catalogue to a handful a family each with a line saying who it is
  for, press ladders and Program Minimum (Rite of Passage and Simple & Sinister say them), the swing and squat
  countdown, One-stop shop and Strong for life (Easy Strength), snatch test prep, get-up practice, the 15-minute
  plan, Strength for the mat and Round conditioning (the BJJ programs, Shoulder armor and the Timer), Bells and
  bodyweight and Core on the mat. The barbell's two are shown only with a bar owned (`programCatalogue`'s `bar`), or
  on asking.
- **A bell overhead starts light** (`startingBellKg`): presses, the get-up, the windmill, the halo and the
  bottoms-up carry open at the lightest bell owned, or 8 kg with none said.
- **Recovery is given two days**: a very hard session, or a very hard interval workout, taxes the next 48 hours
  (`Readiness.kt`).
- **Presets and flows are added, never retimed**: a finished workout is named by its shape. Mat rounds (5 × 5:00)
  and Swings on the minute (10 × 0:20) sit beside the five; Daily five is the flow for every day.
- **Rounds on the mat are the class** (`Sparring.kt`): a workout whose activity is sparring logs the day's BJJ as
  it finishes, and its round time weighs on the grip as a recorded class's rounds do (`grapplingGripLoad`), the
  larger of the two on a day with both.

## 5. Benchmarks and engagement

All of these are worked out from the logged sets, with nothing new stored (`Benchmarks.kt`).

**Challenges:**
- **10,000 Swings**: one- and two-hand swings counted over 28 days, or over the run while the program is followed.
- **Snatch test**: the most snatches in any five minutes of a session, or of 15:15's snatches as counted, against
  100; a best from 15:15 names the preset ("Best: 80 in 5 minutes, from 15:15 MVO2").
- **Armor Building Complex**: the most complexes in any twenty minutes, a personal best, and which protocol it came
  from: on the minute, or as many as you can (`AbcProtocol`, from the session's plan or its program's day). A
  program's ABC on the minute can be taken the other way for a day from today's plan ("As many as you can", the
  same minutes as a density block); the program keeps its own.

There is no get-up goal. A get-up is done light to moderate for the shoulder and the trunk: one chased toward the
body weight has no way to bail out, with the load over the face on one arm, so Lift sets no target for its weight.

**Lifetime totals** for each lift appear on the lift's page, with milestones at 1,000, 5,000, 10,000 and 25,000 named on the summary.

**Where it shows:**
- A Challenges card under the program on Train's Strength pillar (`ChallengesCard`, `lift-today`), a bar for each challenge under way. The snatch test's row and the ABC's open their test.
- The summary names a new snatch test or ABC best, and a test's attempt.
- Tests, from On your own on the Strength pillar: each test with its last result and when.

**Tests** (`Tests.kt`, the Tests page in `lift-today`): a challenge is a best found in whatever was logged; a test
is the same benchmark done on purpose, so two attempts can be set side by side. Each is done fresh, the same way
each time and at a known load:
- **Snatch test**: five minutes on the density clock, a tap for each ten, against 100. The reps of the round the cap
  cut short are added after it, since 97 and 100 are different results.
- **Armor Building Complex**: twenty minutes, as many as you can, with two bells.
- **Press, push-ups, pull-ups**: the most reps in one set. The next attempt at a bell opens on the number to beat.
- **Plank**: the longest hold, on a clock that runs to five minutes.

A test is a program of one day (`ProgramKey.Test`, `StrengthTest.program`), never in the catalogue and never
followed, so its session carries a plan and runs on the timers a program's day does; an attempt is a finished
session of it (`attempts`), and nothing more is stored. A result compares only with those at the same load
(`List<Attempt>.at`). A test never steps up (`progressions` and `toppedOut` leave it), is never made easier, and
its summary says the attempt against the last at its load in place of a density block's line or a passive best.
The sheet says what a coach would before one: within a week of the last (`Retest.TooSoon`) another measures
fatigue, from four weeks it is due, a Taxed day will not show your best, and warm up first. It advises and never
refuses, as an easier day is offered and never imposed. A test attempt is also a session, so the challenges count
it as they count any other.

**The weekly streak** stays by the week, so a rest day never breaks it.
