# Changelog

Notable changes to Interval, newest first. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).
The version is `versionName` in `androidApp/module.yaml`; the iOS marketing version must match, and
`tools/check_versions.py` fails CI when the two drift apart.

## [0.6.0] — Unreleased

### Added
- Tag a class's rounds. On a class recorded on the sensor, tap a round to say who it was against (newer, even or
  better), how it went (rough, even or well) and, on a BJJ class, the position it got stuck in. Each tap is kept at
  once and the round's row says its tags after its heart rate; the Log's row of the class and the class's page
  count its rounds by how they went ("5 rounds · 2 went well · 1:02:10"). A tagged class keeps its rounds as they were found,
  so a tag never moves, and they go with it in a backup. Trends draws the rounds a week from the first class, and
  once a round is tagged, how the rounds against each partner's level went and the positions you got stuck in most
  over the twelve weeks.
- A sparring timer on BJJ days. Today's card has a Sparring timer row on a day with BJJ planned or logged: a sheet
  sets how long a round is, the rest between and how many (it opens on what you last ran), and Start runs them.
  Each round starts and ends on a bell and is called by its number ("Round 3", then "Last round"), a voice says
  "One minute left" in place of halfway, and two knocks mark the last ten seconds. Finishing one logs the day's
  BJJ class, with Undo on the summary, counts toward the week as the sport's day rather than as conditioning, goes
  to Apple Health or Health Connect as martial arts, and its round time is what Lift weighs the day's grip by.
  *Mat rounds* on Conditioning runs the same way now, and Sparring is an activity a preset of your own can take;
  Set up no longer plans Mat rounds as a conditioning day.
- Live heart rate on iPhone too. Any Bluetooth heart-rate strap or armband pairs in Settings and shows your heart
  rate in workouts and Lift sessions as it does on Android, while the app is on screen; locked, it lets go and
  connects again when you come back. It records no class.
- Your heart on the ring. With a heart-rate strap streaming, the workout's ring and the rings of Lift's EMOM and
  density pages take your zone's colour in their ticks, and a bezel of marks grows outside the band, bolder and
  longer the higher the zone. The time left stays on the arc and the clock, so one look says both. It fades in when
  the strap first reads a heart and out when it stops; the number stays under the ring, or on the badge in Lift.
- The log as a spreadsheet, and a nudge to back it up. Settings' Export a spreadsheet writes a CSV with a row for
  each workout, sport day, Lift session and set (date and time, name, lift, side, weight in your unit, reps,
  minutes, effort, note, heart rate), to open in a spreadsheet or send to a coach; it isn't for importing. Export
  now says when you last backed up, and a month after that (or after the first thing trained, never backed up)
  with something new in the log, Today asks to back up: Export, or Not now for another month.
- The lift in view while a timer runs in Lift. An EMOM's and a time cap's page show a small figure doing the lift,
  drawn as a quiet outline under the ring (beside the rounds on a time cap), through the count-in, the work and the
  rest. The rest after a set says what it leads to under its clock: the same figure doing the next lift, beside
  "Next" and the set ("Goblet squat · 24 kg × 5"), once its card is scrolled away. No
  row on a phone held sideways, and no figure for an exercise of your own that names none.
- Supersets in Lift: two to four sets blocks side by side, A1 to A4, done in turn, a set of each round by round.
  Pair them from a block's sheet in the program editor or in today's plan ("Superset with Row"), and add the next
  block to make a triset or a giant set ("Add Press to it"). Rest after the round, where each block goes straight
  on to the next and its set-up is said at once, or take a short rest between lifts to change bells (0:15, 0:30 or
  0:45); or rest after each. A plank, a carry or any hold can be one of them. Up next says the round ("A1 · round
  2 of 3 · straight on to Row"); today's plan, the editor, the rest's Next row and the sets logged, in the session
  and in the Log, mark each block's place; and a day's estimate counts only the rests it takes. Kept in the export
  file.
- Trends, from the foot of the Log's All time card: the last 12 weeks of time trained and weight lifted, and the
  heart load a sensor read, each week against a usual one; how far the heart falls a minute into the rests of
  workouts run straight through, a point a workout, and whether that is getting faster; the records set, newest
  first; and each test's results with the same bell, first to latest. Nothing new is stored: it is all worked out
  from the log. Beside the log on a wide window.
- A finished workout or Lift session shared as a picture. Share, on a summary or from a page in the Log, opens a
  sheet with the card that will be sent: what it was and when, its name, then the workout's timeline and the heart
  rate a sensor read, or the session's records (or its lifts and their sets), and the time, rounds or weight moved
  and calories or reps, always dark and always 1080 by 1350 pixels. Share picture hands it to the system's share
  sheet as a PNG (on iOS as an image, which Save Image puts in Photos); Share as text sends the words as before.
- Equipment-aware `Set up` and sport-tailored starter tracks. `Set up` now asks what you train with (Kettlebells,
  Barbell, Bands, Pull-up bar, Bodyweight, or Conditioning only), revealing bell or bar pickers only when relevant,
  and persists your bar weight to Lift's gear. Two lean starter programs join Lift's Mixed family — **Bodyweight on
  the floor** (no bar or bench needed) and **Band basics** (resistance bands alone) — while Conditioning only plans
  weekly interval sessions matched to your sport and session length. Climbing and Running now get tailored starter
  tracks (shoulder/band work for climbers, 2-day strength for runners, and Hangboard for conditioning-only climbers).
- Pounds (`lb`) across Lift, 15:15's snatch count, `Set up` and Settings. Weights stay stored in kilograms; switching
  to pounds shows canonical US kettlebell sizes (18, 26, 35, 44, 53, 70 lb and the full bell table), standard US
  bars (25, 35, 45 lb) with 5 lb steps and US plate breakdowns/diagrams (45, 35, 25, 10, 5, 2.5 lb), and totals
  tonnage, records, pace and challenges in pounds. `Set up` offers a `kg`/`lb` picker over its bells, and Settings
  gains a top-level **Weight unit** row alongside the body-weight sheet.
- A class recorded on a heart-rate sensor (Android 12 and up, a Polar Verity Sense). Pair the armband in Settings
  ("Heart-rate sensor"); on a class's day Today offers "Record class", which sets the sensor recording on its own
  memory, so the phone can stay in the bag. After, "Sync class" brings it over, logs the day and opens the class:
  its length, its heart rate drawn over it with each round shaded, the average and peak, and a row a round with
  its heart rate and how far that fell in the minute after ("Round 3 · 5:02 · 162 avg · 178 peak · down 24 in
  60 s"). The rounds are found from the heart rate and how much the arm moved, by a first reading of the numbers
  that classes on the mat will tune. The class's row in the Log says its rounds and opens it again; its page
  deletes the recording and leaves the day logged. Classes go in the export (schema 14) and stay on the device.
  Run against a Verity Sense on a Pixel for a few minutes (pairing, recording, sync), not yet through a class.
  iOS records no class.
- A time cap on the Timer: as many rounds as you can in so many minutes. Work's sheet makes the workout one, and
  the editor makes any block of a sequence one ("10 min cap, 2 min rest, 10 min cap"). It runs as one countdown
  with a big Round done under the ring, which counts the rounds as you tap it, with the best of the same workout
  and the pace of the round under way beside the average; Undo takes a tap back. Five minutes and one minute left
  are called, and the end says "Time. 14 rounds." The summary says "14 rounds in 20 min", or a new best, with the
  average, fastest and slowest round, and the Log keeps every round's time, on the workout's row and its page.
  A "20-minute cap" preset ships with it. The rounds survive the app being killed mid-cap, go in the export (schema
  13), and the notification says the rounds done. A cap is never asked about snatches.
- Progress over months at a glance. An exercise's page draws its best each session as a line over its latest 24
  sessions, not bars over 10. A lift with a bell is measured by its best set's weight times reps, so more reps at
  the same bell climb ("Latest 16 kg × 12", "From 16 kg × 5"), and a dashed rule marks each move to another
  bell, where the line starts again from the bottom: each bell's stretch is scaled on its own, so its reps climb
  rather than one bell's work showing against another's, and is named over its start with the latest at that bell
  ("16 kg × 12", "20 kg × 8"; the bell alone where that won't fit), and its best where that was higher
  ("16 kg × 10, best 12"), ringed on the line. Lift's
  Grip card charts the last four weeks, this one against a dashed usual week, and fills this week in when it is
  too much, too soon.
- Live Activities (iOS): a running workout shows on the Lock Screen and in the Dynamic Island, the interval counting
  down in its phase's colour, with the round under it and the whole workout's time left over a bar of its
  intervals. Lift's rest, EMOM, hold or density block counts down to its end the same way. With the app away the
  phone can't be told of the next interval, so once one ends the activity says to open the app, while the
  workout's own clock and bar carry on; the sound at each change is still the notification's. Pause (or Resume)
  and End work from it, as from Android's notification: a pause lands where the workout really is, and a resume
  with the app away has its notifications scheduled again.
- A plan moves to another day when its own won't do. A missed one has "Move" on its row in the Log, and today's
  workout has "Not today" under its Start. Either opens the week ahead, each day saying what it holds, with the
  first free day picked, and moves it there with Undo. The day it left reads "Moved to Saturday" instead of
  Missed, so the week isn't marked against you. The day it went to has it like any plan: Today leads with it, its
  reminder fires and doing it counts. A weekly plan moves for that one day only. A sport day keeps its day.
- A welcome for a new install, once, on the way to Set up: what the app is, then a page each for Today, Train and
  Log, each showing what is on its tab. Skip goes on to Set up from any page, and Back steps a page back. Today
  then carries a First week card: build the week, do the first workout, follow a flow and, with a sport planned,
  log a day of it, each ticked as it is done, with the way to Set up and to the flows from it. Hide puts it away
  for good. Someone who had the app before sees neither.
- Tests, on Train's Strength pillar under On your own: a benchmark done on purpose, to compare. The snatch test (five
  minutes against 100) and the Armor Building Complex (twenty minutes) run on the clock, with the reps of a round
  the cap cut short added after it; the press, push-ups and pull-ups are the most reps in a set, the plank the
  longest hold. A test's sheet says how it is done, takes the bell, charts the attempts with that bell against the
  pass mark, and says when another is too soon, when one is due and when today is a day to leave it. The summary
  says what the attempt came to against the last at its bell. The snatch test's and the complex's challenge rows
  open their test.
- Two programs. "One bell beside BJJ" (2 days a week, about 20 minutes) is for a grappler with a single bell: goblet
  squats, presses and rows, few and slow, with a suitcase carry one day; eight minutes of swings on the minute,
  get-ups and a rack carry the next. Set up starts a grappler with one bell on it and plans 15:15 on a third day,
  as it does beside the program for a pair. "Strong for life" (3 days a week, about 20 minutes, with the Dan
  John–inspired programs) covers every basic move across two days with a carry to end each and no set near its
  limit.
- Two presets: "Mat rounds", five five-minute rounds with a minute between, and "Swings on the minute", twenty
  seconds on and forty off for ten minutes. Half an hour picked on Today now offers the rounds, ten minutes the
  swings.
- A flow for every day, "Daily five": cat-cow, the hip flexor lunge, the deep squat, thread the needle and the
  downward dog in five minutes. Five minutes picked on Today offers it.
- Three more shipped flows, two for BJJ. "Core for falls" (6 min, before training) is Mark Wildman's four foundations
  of the core: the spinal rock and the same-side shoulder roll it builds to, the sit-up, the cross touch and the
  V-up across, none for more than 50 seconds, with a cobra after the sit-ups to let the front of the trunk out. "Before rolling" (9 min) drills the hip escape, the bridge and roll, the technical stand-up, the
  90/90 switch, the sit-out and the world's greatest stretch, and is now the flow Today leads with before a BJJ
  class. "After rolling" (12 min) opens the hips and back with the butterfly, the frog, the pigeon, the lying
  twist, thread the needle and child's pose. The ten new moves are Lift exercises on the mat, each with a figure,
  three cues and what it works.
- A mobility flow's move that is one of Lift's exercises is shown by Lift's figure: a still at the end of its row on
  the flow's sheet and Today's look before Start, its page from a tap on the row (its time and words, then the
  figure doing it over its timeline with its cues lit in turn, as on the exercise's page), and the figure moving in
  a band between the move's name and the ring as the flow runs, held while paused, its page a tap away. Core on
  the mat has them all; a move picked from the library in a flow of your own keeps its figure. The nineteen
  stretches of the other four flows are Lift exercises now too, each with a figure (the hip switch swinging the
  knees over, the lunge stretch dropping the elbow and reaching up, the dog walking its heels, the cat and the cow,
  the rest holding and breathing), its three cues and what it works, so every shipped move is shown by one; they
  are in Lift's library under the mat, where a flow of your own can take them.
- A free Lift session can do a day of any program. "Do a program day" under its Next set card opens the programs,
  the one followed first with its next day marked, then yours, then the built-ins; a program opens on its days,
  each with its lifts and about how long it takes. The day picked is up next from there, with Today's plan, and
  the session is logged as that day: a day of a program not followed counts for none, and the followed program's
  next day moves it on as Start day N does, while another of its days is logged as the last time it came round, so
  the program's place stays.
- A density block in a Lift program: as many rounds of one lift as fit a time cap of 5 to 30 minutes, offered by the
  block editor as "Time cap" and read "As many rounds as you can in 20 min · 1 a round". Start the clock
  at the session's foot and it counts in, then takes a tap of Round done a round, the rounds rolling up beside the
  block's best ("Best: 14"); a one-sided lift turns sides each round. The voice says one of the lift's cues as it
  counts in, then only the clock: "Five minutes", "One minute" and "Time. 14 rounds", never a word mid-round. It
  keeps counting with the screen off (Android's notification, iOS's alert at the cap) and goes on after the app is
  killed. The summary says the rounds, and "New best: 15 rounds in 20 min" when it beat the block's best; Today's
  plan says a block's rounds rather than "1 of 1". Its rounds are the sets of that lift logged within the cap from
  the first, either side; the day's estimate takes its cap, an easier day cuts it by a quarter (never under 5
  minutes), the grip and the week's balance count it a round a minute, and a round's reps go up by one once the last
  two sessions each beat the best before them. Exports are schema 11.
- The bell waits. Bells come in fixed sizes, so a Lift block done in full climbs at the bell it has before the next,
  as far as the jump calls for. First the reps up its range. Then, before a jump of more than a tenth, it goes denser
  (rest 15 s shorter, down to 30 s for a thrown lift and 60 s for any other; an EMOM a rep more a minute) and does
  more (a set more, up to 10 or 5; an EMOM a minute more, up to 30; a ladder another, then a rung, up to 5 of
  1-2-3-4-5). Before a jump of more than a fifth, or with no heavier bell owned, it then moves once to a harder lift
  at the same bell: one-hand swings from two-hand, snatches from high pulls or half snatches, the strict press from
  the push press, front squats from goblets, or two bells once a pair is owned. Only then the next bell, back to the
  lift and the shape it started at. Ladders step now too. The summary's Next time says why each step is the one it
  is ("Denser first: the same work in less rest", "Same bell, harder lift", "Back to where it started, at 20 kg"),
  and Top of the range shows only once every step at the bell is done.
- 15:15's snatches count in Lift. At the end of 15:15 MVO2, or any kettlebell preset of yours that switches hands,
  the summary asks "About how many snatches a set?", opening on the last count said, with the bell picked from those
  you own (or the usual sizes). A step or a bell counts the workout, "Not counted" takes it back, and leaving it
  alone counts nothing; a finished workout's page in the Log can count it later. Lift then reads it as a set of that
  many snatches at that bell for every work interval done, a hand at a time, toward the snatch's reps in all and
  their milestones, the snatch test (ten sets of eight in five minutes is 80, "Best: 80 in 5 minutes, from 15:15
  MVO2"), its best pace, and the grip's load, and through it how ready you are. Nothing is copied into Lift's log, so
  an edit or a second import never counts them twice. A lift's page shows its reps in all and pace with only 15:15's
  snatches behind them. Exports carry the count (schema 11). Once the count, with the day's other snatches (a Lift
  session's, another 15:15's), comes to a hundred, the summary says how to look after the hands, as a Lift session
  of that many does; and a session of snatches or one-hand swings counts 15:15's from the same day toward its own.
- Start launches: pressed, it sends one ring of the accent out from its centre across the page as the workout
  rises, so the workout's ring reads as what the button sent up.
- Describe reads "then": a workout typed as "8 × 20/10 then 5 × 1:00/0:30" (or "followed by") goes onto the Timer
  as a sequence of those blocks, "1:00 between blocks" is the rest from one to the next, and the sheet shows a row
  a block. A warm-up or cool-down is the whole workout's wherever it is said, a later block keeps the work, rest and
  rounds of the one before where its words leave them out ("40/20 x8 then x4"), and a preset's name starts its
  block. "Then" inside one interval stays one ("40 on then 20 off x8"), and the field takes 160 characters.
- Plan's routines in words read "then" the same way: "8 × 20/10 then 5 × 1:00/0:30 mon" plans one sequence of those
  blocks every Monday, named by its blocks, with its rest between blocks and bookends if said. "Then" still starts
  another workout when each side names its own days ("tabata mon then 40/20 x8 wed").
- Three more bell lifts in Lift's library, each with its muscles, cues and figure: the walking lunge (a bell at the
  side, or one in each hand with a pair), the renegade row (a plank on two bells, so it needs a pair and is in no
  one-bell program) and the kettlebell dead bug (one bell held over the chest; the bodyweight dead bug stays). The
  library has 105 exercises, 30 of them for the kettlebell.
- The figure on a Lift session's Up next or Next set card marks a record with you: as the two beats land it stands
  tall and raises what it holds overhead (a bell, a pair, a bar) or, with nothing in hand, takes a short bow, then
  goes on with its lift where it was. A figure lying down, hanging or on its hands (presses on the bench, push-ups,
  pull-ups, planks, the mat work) leaves it to the row's tag. Nothing under reduced motion.
- Log a workout after the fact. A day in the Log, today or gone by, takes a workout done away from the app or without
  the Timer: "Log a workout" on its sheet offers a preset or the Timer's workout, a mobility flow, or a sport day,
  logged in full on that day and counted toward the week, the streak and the widget, with Undo on the notice. A
  workout planned that day and still to do, or missed, has "Log it" on its row, which reads Done and leaves Today
  with nothing more due. Nothing goes to Health Connect or Apple Health for one, and its page reads no heart rate.
  A day of the program you follow goes in the same way, done as planned: the sheet's Strength side, or "Log it" on
  a planned program day, logs every set at the load the program asks for, so its next day, the week and the streak
  move on as if you had run the session. It is offered from the day you took the program up, and not on a day
  before one of its sessions.
- The week on iOS's Lock Screen: the widget comes in the Lock Screen's three sizes, the ring with "3/5" in it, the
  ring beside how far to go and the streak, and one line over the clock ("3/5 this week · 2-week streak"), in the
  wallpaper's tint. A tap opens the app.
- Lift's two safety lines. Before a swing, clean, snatch or other thrown lift's first set at a bell heavier than any
  it has been done at (15:15's snatches counted), with a lighter one owned, the voice says "Groove five light
  first", once for each lift and bell; on a day Lift reads as taxed it says "Stop a rep early", once a session.
  Each takes the place of the set-up cue the moment would say (a rest's last ten seconds, an EMOM's or a density
  block's count-in), and a session opening before its first set says the one due at once.
- The moments that matter, marked: a set that beats a record has its Record tag stamp in over a ring of the
  accent, with two beats under the thumb, and a session's lifetime bests (a snatch test or Armor Building
  Complex best, a milestone of reps crossed) stand on a Bests card of their own on the summary rather than in
  its small print. An interval's last three seconds thicken the ring with each beep and tick on the wrist
  (under the Vibrate switch, with the screen off too), a change of phase sends a ring of the new colour out
  from the clock, and Lift's rest counts its last seconds down the same way. A finished workout lands under the
  thumb as its ring closes, firmer when it brings the week to its goal; Lift's summary counts its time, reps
  and kilograms up as the interval summary does; a streak that grew rolls up a week on both, its flame flaring;
  on Today a day turning done draws its fill round and lands its check; and the Log's goal ring, closing on the
  goal, pops and wears the three phase colours.
- Today, a new first tab and where the app opens: this week against the goal, what is up next (today's plan, or
  the next day of the program followed) under one Start, and "Or pick by time", which offers the presets that fit
  5, 10, 15, 20 or 30 minutes, each with a Start of its own. With nothing planned it leads to the plan and to Lift's
  programs. Train and Log are the tabs beside it, and Back from either returns to Today.
- About how long a program's day takes: "about 20 min" on Lift's program card, on each day of a program's sheet,
  on every program in the list ("about 12–15 min" where its days differ) and on Today's Up next. It is
  estimated from the day's sets and reps, each lift's pace, the minutes of anything on the minute and the rest
  between sets set on Lift, so a longer rest makes a longer day; a day that is all on the minute says its
  minutes exactly, any other is rounded to five.
- Train, in place of the Lift tab: one tab for what there is to train, in three pillars picked under its title.
  Strength is what the Lift tab was (the program's day, the last session, the balance, the exercises and the
  equipment, with Start session pinned under them); Conditioning lists the presets as rows of one card a group
  (the user's own, only once there is one, then the built-ins), each shortest first with its shape and its
  length, started from its sheet (Start the one filled button, with Put on Timer, Edit and Delete or Save a
  copy quiet under it, and the calorie estimate under the shape), under the Timer row, which says what is on
  the Timer (the preset's name, or the shape with "Save as preset" under it while no preset has that shape);
  Mobility lists the flows. The tab reopens on the pillar last shown.
- Sequences: a workout of blocks run one after another, each block a shape of its own (work, rest, rounds, sets
  and ladder) with a rest between blocks. The workout says "Block 2 of 3 · Round 1 of 8", "Rest between blocks"
  and "Next: block 2 of 3 · 0:40", the voice "Rest before block 2" and "Block 2. Work", and the notification the
  block too; a preset of blocks reads "20s on · 10s off · ×8, then 1m on · 30s off · ×5 · 2m between blocks".
  Exports are schema 5, which a 0.4 build refuses with "update the app"; older files read as one block.
- Building a sequence: "Add a block" on the Timer's Sets sheet, or in the preset editor, adds a block like the last;
  each block is a card of its own rows that moves up or down or goes, and "Between blocks" sets the rest between
  them. A sequence on the Timer shows its blocks on one card, which opens the editor ("Edit blocks"); Done puts it
  back on the Timer without saving a preset, and "Save as preset" names it. The Timeline draws every block.

- Sport days: a class or a day on the wall, trained away from the app, goes on the plan. "Add to plan" has a
  Sport side beside Interval and Lift, with BJJ, Climbing, Running or a sport you name, every week on the days
  picked or once on a date. The week names it under its day ("BJJ", "Climb") on Today and History, the plan shows
  it as a chip with a pennant, and it is never counted as a workout missed.
- Log it: one tap on a class's day logs it, from Today's Up next or from its day in History (a day gone by too,
  logged late). A class logged counts as a workout toward the weekly goal, the streak and the widget, fills its
  day on the week and is listed in History's log; the notice's Undo, or the × on its row, takes it off again.
- On a class day the class leads Today, and the followed program's next day stands back under "Also today" with
  "Do it now" in place of the big Start, until the class is logged. A workout or a lift you planned for that day
  still leads, with the class beside it to log.
- Exports are schema 6, with the sport days planned and logged; a build from before them refuses the file with
  "update the app", and older files read as before.
- Mobility, Train's third pillar: five flows to follow along, two for before training (Hips and shoulders, 8
  minutes; Wrists and fingers, 5) and three for after or a day off (Spine and hamstrings, 10; Core on the mat,
  18; Full reset, 25). A flow's sheet lists its moves with how long each is ("0:30 a side") and a line on how it
  is done, and Start runs it on the workout screen: the move, its side and its line over the clock, "Hold" or
  "Move" in the ring with what comes next, "Move 3 of 6" in the status, ten seconds to get into each move and
  five to change sides. The voice names the move coming, the side and "Switch sides", and the notification the
  move. Starting a flow leaves the Timer's settings as they are.
- A finished flow counts as a workout toward the weekly goal, the streak and the widget, and the week says how
  many were mobility ("1 lift · 1 mobility · 1 sport day"). History names it ("Wrists and fingers", "Mobility ·
  5 moves"), "Repeat now" runs the flow again, and Health Connect and Apple Health get it as stretching.
  Mobility is also an activity the Timer can be set to, with its own calorie estimate.
- Before class: on a day with a sport planned and not yet logged, Today leads with a flow to do before it
  ("Before class · Hips and shoulders", the wrists before climbing) under one Start, with the class and its Log
  it under "Also today" beside the program's day. Once the flow is done, or the class logged, Today is as it
  was; a workout planned that day still leads. "Or pick by time" offers the longest flow that fits the minutes
  picked, after the presets.
- Set up: one page that asks what else you train (BJJ, climbing, running, a sport you name, or just the bell), on
  which days, which bells you own and how long a session is, shows the week those come to, and builds it. The
  sport goes on its days; a program that one bell and the session's length are enough for is followed (a
  grappler's for BJJ where one fits, else a beginner's, named with about how long a day takes before anything is
  built) and its days planned on days without the sport, spread evenly with a rest day left; the bells are kept
  as your equipment; and the weekly goal is set to the total. Today's "Nothing planned" card leads with it, and
  Settings has it under Plan, where it opens on what stands and builds again: a program already followed is
  kept where it is, and workouts you planned yourself stay.
- A new install opens on Set up, once, with "Skip for now" under it. Anyone who has the app already (a workout,
  a plan, a program, a bell, a goal or a preset of their own) opens on Today as before, and so does a launch
  from a shortcut or the widget.
- The session's length from Set up is the length Today's "Or pick by time" opens on.
- Exports are schema 7, with the session's length in the settings; a build from before it refuses the file with
  "update the app", and older files read as before.
- Build a flow: your own mobility flows, from "On your own" on Train's Mobility pillar. A flow is named, said to be
  for before training or after, and made of moves picked from the library (the mat's Pilates moves, and the plank,
  side plank, hollow hold and wall sit, each with its name and first line of how it is done) or typed in, each
  with its time in steps of five seconds, done a side at a time or not, held still or moved through. A shipped
  flow's sheet has "Make it yours", a copy to change. Your flows are listed with the shipped ones by when each is
  for, run on the workout screen as they do (the voice and the notification name your moves), count toward the
  week, are named in History and offered by time on Today, and can be edited or deleted, with Undo. A flow with
  the same moves and times as another, or as a preset, is refused until a time is changed, since a finished
  workout is known by its shape.
- Exports are schema 8, with the mobility flows you build; a build from before it refuses the file with "update
  the app", and older files read as before.
- 20 minutes beside BJJ, a Grappling program: the Armor Building Complex with a pair of bells on the minute for 15
  minutes one day; get-ups, a bottoms-up carry, windmills and dead bugs, slow, the next.
- Switch hands: a kettlebell preset can call every work after the first "Switch hands. Work" (a switch in the
  preset's editor). 15:15 MVO2 does, wherever it is started from.
- Set up asks which of your bells you have two of. With a pair and BJJ it starts 20 minutes beside BJJ, and with
  BJJ on two days or fewer also plans 15:15 MVO2 weekly on the free day furthest from the program's two; on three
  or more days of the mat the program's two are enough.
- Exports are schema 9, with the presets that switch hands and the bells you have two of; a build from before it
  refuses the file with "update the app", and older files read as before.
- Lift weighs your grip: each set by its reps, how hard the lift is on the hands and whether it was thrown, and a
  logged BJJ day too. Lately shows the week's load and how much of it was swings, cleans and snatches, and warns
  when it is well past the weeks before. The summary says when it was a heavy grip day, and after a hundred
  snatches or three hundred one-hand swings, how to look after your hands.
- Easier today: after a session that felt very hard, BJJ on top of a heavy grip week, or a grip overreached, a
  program day offers before its first set to go easier: presses and squats a bell lighter (a pair for two bells),
  swings and snatches shorter, rests by the lift, and it names the program's day lighter on the grip.
- Density before a bigger bell: where the next bell is more than a fifth heavier, a lift done in full rests 15 s less
  next time, down to 30 s for swings and snatches or 60 s otherwise, before the bell goes up. A block's line says its
  own rest. Your best pace (reps a minute at a weight) is on a lift's page, and a new one on the summary; only sets
  logged as they were done count.
- Challenges under the program on Lift's Today: 10,000 swings, the snatch test (100 in 5 minutes), the Armor
  Building Complex's best twenty minutes, and a get-up at your body weight. A lift's page says its reps in all, and
  the summary names a new best and a milestone crossed.
- Lift speaks, never mid-rep: an EMOM minute's count-in says one of the lift's cues, the next minute the next;
  the last ten seconds of a rest say how to set up the lift coming; and the rest after a set of a swing, a clean,
  a snatch or a deadlift says one fault it is prone to ("Hips back, shins stay vertical", "Loosen at the top, grip
  on the way down", "Knuckles to the floor, wrist straight", "Punch through before it lands"), once a set, a
  different one each set. The set's card shows the worst under its figure ("Watch for · …"). Settings' Voice
  switch silences Lift as it does the Timer.
- Exports are schema 10, with a block's own rest.

- Music and podcasts duck under the cues. A tone or a spoken line turns other apps' sound down and gives it back
  a moment after the last cue, so a countdown, the phase's tone and its line are one dip rather than three.
- Battery use in Settings, on Android: says whether the system lets the app run unrestricted, optimized or
  restricted, what that means for a timer with the screen off, and opens the app's page in the system's settings
  to change it.
- The week on iOS's Home Screen, as Android's widget shows it: small and medium widgets with the week's ring
  ("3/5", or the count alone with no goal), "2 to go" or "Goal met this week", the streak, and Workout and Lift,
  which open the app as its quick actions do, a workout already running kept. It follows a workout or session as it
  is finished and empties at Monday's midnight without the app.

### Changed
- Every screen looked at again, for what could go and what was hard to read. What repeated itself is gone (a caption
  under its own title, a second clock counting the same rest, a total said twice), figures lead their rows, and the
  quiet actions (Edit plan, Not today, Change, How to, Tag) look like buttons you can press.
- One set of marks for your days, told apart by shape as well as colour. Today's week, the Log's month and its twelve
  weeks draw strength as a circle, conditioning as a square, mobility as a leaf and a sport as a shield; a day planned
  is a dashed ring, one missed a ring struck through, and in the Log today is a solid ring that its keys name. The
  month's key names only the kinds it shows, and the twelve weeks name every weekday and date where they start.
- Strength opens on the program you follow, on a plate as Programs has it, with the day's lifts and their loads as
  rows. An EMOM is said in words ("10 every minute for 10 minutes").
- Mobility opens on the flow for any day, with its Start, a tap from Train.
- Plan says when a program asks for more days than your week holds ("3 of its 5 days have no place in your week") and
  offers to place them, ahead of everything else on the page.
- A finished program's recap says how far each lift came ("+12 kg", "+5 reps") in place of a line with no scale.
- Tests puts the ones due again first.
- In the preset editor, work, rest and rounds step in place with − and +, without opening a sheet for each. On the set
  sheet each number is one row. The editor's rows look as the Timer's do.
- In a block's bells, More sizes stands among the sizes, and Last time explains itself only while it is picked.
- In a session, How to and Change stand clear of the steppers under them, and an EMOM's "Done it? Log all 10 sets" is
  a line of its own at the foot of its card. A program's sheet leads with its days and how long each takes.
- A program's Balance says its sets a week in figures beside the bars, and the charts in the Log, Trends and a test's
  attempts carry their figures and dates.
- A finished workout asks how it was, and about its snatches, before it shows the heart rate.
- A class's round says its tags in full ("Better partner · Went well · Stuck in half guard").
- The welcome opens on a picture of two bells.
- Large text again: "Interval" on the welcome, the month's dates, the clock on a preset's and a flow's sheet, and
  Work, Rest and Rounds in the preset editor no longer break or run off, and Today's week keeps its dates.
- Programs leads with the one you follow, on a plate of its own with its next day, and gives each family a picture of
  its gear. A program's row shows its first lift, who it is for and its days and weeks, with its minutes a day large
  at the end, and a program's sheet keeps Follow in view under its days.
- The pictures at the top of a page's first card now say something. Today's carries the line for the day ("Today makes
  3 of 4 this week"), which had a banner of its own, and "Done for today", "Nothing due until tomorrow" and "Nothing
  planned"; Conditioning's the Timer, with the length on it large; Mobility's the flow for any day.
- Trends reads at a glance: each card leads with this week's figure beside a usual week's, over bars in a colour of
  its own (time, weight, heart load, rounds) from a dated start to this week.
- A strength session ends as a workout does: Done stands in a ring of the week's days, closing as you reach your goal,
  with the streak under it, and only Share and Close stay at the foot.
- Your equipment shows the bells you own as cast iron, to scale, on a floor that is there from the start, so the sizes
  stay put as you tick the first; "12.5 kg" keeps to one line. The exercise library leads each row with the lift rather
  than showing a glyph and a figure of the same thing.
- Log a set as it went, from its card. The next set's card in a session steps its reps (or a hold's time) as it does
  its load, for that set alone; before, a set short of its reps meant opening Add set, or changing the plan.
- Leaving a session no longer throws it away. The × asks to leave, keeping the sets for Resume session on Today or
  Train, and offers Discard session apart, asked again. Finish with planned sets left says how many are done and
  that the day counts as done, before it does. Skip on a program day's card reads Skip lift, told from the rest's.
- The Log's + logs as well as plans. Log a workout opens with the last seven days to pick from, so one done
  yesterday no longer has to be found on its day; Plan a workout is under it. On both sheets the day comes before
  the list of workouts, and Log it and Add to plan stay in view under it, where a long list used to hide them.
- One name for each kind of training. Planning and logging say Conditioning and Strength, as Train does, where they
  said Interval and Lift: on Plan, Today, the Log's week, the reminder, Settings, the launcher's shortcut and the
  widget. The hints that sent you to "Your gear" or to Lift name Your equipment and Train.
- A note on a workout or session wraps, and shows whole, where it ran off the end of one line.
- Large text reads whole. With the system's largest text, words no longer break in the middle and clocks no longer
  stack a digit to a line: choices stack into rows, a row's value or button goes under its words, and the sizes you
  own take two columns. On Today, Plan, the Log and its pages, Train, the Timer, a session and its timers, Your
  equipment, Settings and the sheets.
- Interval asks to show notifications once. After a no it doesn't ask again at the next workout; while they are off,
  Settings has a Notifications row that says so and opens the system's page to turn them on.
- A program day of more than four lifts names the first three and how many more ("Press · Row · Goblet squat · 3
  more") on Today and in the Log's Coming up. The day's own page and sheets still list them all.
- Importing a backup says its sport days and recorded classes as themselves ("New: 12 workouts, 6 sport days, 2
  recorded classes"), where it counted a sport day as a workout and named no class.
- A studio backdrop for the picture you share, and a cast-iron app icon. Share's sheet has a Backdrop switch
  beside its other layers: on, the card is printed on chalked slate under a warm light, a poster of the workout
  or session; off, as before, it is the plain readout. Either way the picture is 1080 by 1350. The kettlebell
  icon has a cast-iron grain under its coat, a warm light down its side and crisper highlights on the edges of
  its three arcs, on the Home Screen, in Settings' App icon and on Android's launcher.
- The welcome's pictures move. Today's page settles its week in a day at a time, then the hand comes round to
  today; Train's is crossed by a playhead that lights each interval, minute and round as it passes; Log's heart
  rate runs across its chart. Each moves only on the page you are looking at, and under reduced motion all three
  are the still pictures they were.
- A clearer stage for Lift's timers, and light on what is done. An EMOM's page shows its minutes as a row of pips
  under the heading, those done in gold and the one under way breathing (one bar past 20 minutes), and on a phone
  held upright the figure doing the lift, on an EMOM and a time cap alike, is larger and stands on a line of
  floor between the ring and the button. A finished workout's ring glows warm behind it and is crossed once by a
  pass of light as it closes. The workout's shape (the bars on the Timer, a preset and a share card), the week's
  bars in the Log and the app's progress bars are lit from the top, the first two standing on a hairline; the
  week's bars spring up one after another. Under reduced motion nothing breathes, sweeps or springs.
- Lift's diagrams are lit like its figure. The muscle map under Works (and on a session's summary and the
  balance card) is shaded from the same studio light, each worked muscle graded across with a rim of light on the
  ones worked most, fading in as the card arrives; the front now shows its sternum, abs and kneecaps and the back
  its spine and shoulder blades, so the two read apart at a glance. The barbell under a bar's load has a lit steel
  shaft with knurled grips, and its plates slide on and off the sleeve as you step the weight. The bells on your
  rack are shaded cast iron with a lit handle and a shadow on the floor, and one you add or take away springs up
  or sinks back. Under reduced motion all three stand still.
- Train's three pillars now share Today's dark-pine editorial plate rhythm: Strength's Following card pairs a
  gear-matched studio plate (kettlebell, barbell, or bodyweight ring and chalk) with a larger grounded lead
  figure; Conditioning's Timer card carries a track-and-stopwatch plate; and Mobility opens with a rolled-mat
  studio plate. All collapse under large text.
- The exercise library and picker now show an icon for every kind of equipment (barbell, bodyweight and mat beside
  kettlebell and band) and every movement pattern (lunge, pull and core beside hinge, squat, press, carry and
  get-up), plus a static pose thumbnail on each row with a figure (hidden under large text).
- Safer progressions and no body-weight get-up. Strength no longer sets a goal of a get-up at your body weight:
  a get-up loaded that heavy has no safe way out, so it stays a lift done light to moderate. A program's step up
  now stays within sense. An EMOM keeps its minutes, or adds a few at most, and takes another rep a minute only
  while the minute can hold it (never another Armor Building Complex). Get-ups never go to two a set. Carries go
  to a heavier bell after a minute rather than getting longer. Planks stop stepping at two minutes, and the snatch
  never moves to two bells on its own.
- Set up plans 15:15 MVO2 beside a grappler's program only once you have snatched (a snatch set in Lift, or a 15:15
  done), since forty rounds of snatches are no first meeting with the lift; run Set up again after your first. A
  climber training conditioning alone is planned an ordinary preset rather than the hangboard, which fingers new
  to the wall can tear a pulley on; it is still on Conditioning to pick. The downward dog in Spine and hamstrings
  is said as a move, not a hold, as its cue has it.
- Safer cues. The band good morning's loop goes across the upper back, never the neck. The barbell bench press
  says to set the safety arms or bench with a spotter, the back and front squats to squat in a rack with the
  safeties set, and the snatch, overhead squat, snatch balance and jerk how to let a missed lift go. The
  kettlebell snatch loosens the grip near the top rather than opening the hand, and the row braces on a bench or
  your knee, since the one-bell programs ask for no bench.
- A flow you build says "Move" over the moves done moving that the library offers (the 90/90 hip switch, the
  world's greatest stretch, the circles, finger pulls, cat-cow, downward dog and swimming), not "Hold". Core for
  falls' shoulder roll goes from the shoulder to the opposite hip, never over the head, and the seal rolls back to
  the shoulder blades, never the neck.
- Today has a picture at the top of its card for the kind of day it is: a strength day, conditioning, mobility,
  BJJ, climbing, running, another sport, a rest day, a day done, or nothing planned. Each plate fades cleanly
  across the card with no vertical edge seam (in dark mode into the card surface; in light as a framed pine plate).
  It's left out with large text, so Start stays in view. The week has a small ring beside "This week", a segment a
  day toward your goal, and the coach's line starts with an icon.
- The exercise figure is redrawn: a sculpted, shaded athlete in place of the rounded outline, lit from above and in
  front, with a cast-iron bell, a shadow on the floor, and a soft shadow where a far arm or leg passes behind. It is
  the same figure everywhere, from an exercise's page to a list's thumbnail and a share card.
- A record, a set that tops a ladder and an EMOM's last set land with a shockwave: one sharp ring out from the
  moment, ahead of the record's burst. Dragging along a rep's track under an exercise's figure clicks under your
  thumb at each point where one part of the rep turns into the next.
- Settings' App icon shows the two icons as cards, as your Home Screen would, the one you wear ringed and ticked.
  Each leans under your finger with light sliding over it. On Android, where changing the icon closes the app, a
  note under them says so before you pick.
- The desktop is no longer offered as a platform. Its window stays as the developer harness for Compose
  Hot Reload and UI checks; Android and iOS are the apps.
- A new look: Track & Chalk. Dark mode is the pine of a track's infield after dark, light mode chalk, with a
  varsity gold for the accent (Start, the selected tab, a strength day, a day done), clay red for work, the
  infield's green for rest and a warm amber for get-ready. In light the gold that fills a button is bright with dark
  words on it, and a deeper gold carries words and marks so they read on chalk; a selected chip or card is washed in
  gold, where the old tint was hard to tell from the page. The app icon, the splash and launch screens, the
  shortcuts and both platforms' widgets take the same colours. Every pairing of words and ground is held to 4.5:1.
- A preset's work and rest drawn small under its name on Train's Conditioning, Today's picks and a planned
  workout's step, so Tabata and 15:15 differ at a glance. Log's time for a week or month says "16 min" or "2h 48m"
  rather than a clock.
- Compose Multiplatform 1.13 (rc01, from 1.12.1), compiled against Android 37.1. Lift's rest band closes on its
  last frame (`CapturedAnimatedVisibility`) rather than holding a copy of the rest, the states read from a running
  clock are `computedStateOf`, which is cheaper to invalidate than `derivedStateOf`, and Today keeps its day's plan
  while what it is made of is, so its card isn't composed again for every change of the tab's state. A summary's
  fade at its foot is one gradient made once, and the summary is drawn apart for it only while there is more below;
  a time cap's best of the same workout is worked out once per change of the log, not ten times a second.
- An interval workout said to have felt very hard or all out now makes the next two days ones to take easier, as a
  Lift session does. Today says "A workout in the last two days felt very hard" and offers the program's day eased,
  Lift's session offers its easier day, and the voice says "Stop a rep early". Before, a hard 15:15 counted for
  nothing the next morning.
- "Core on the mat" is 11 minutes, not 18, and far easier on the trunk. Each move runs about its classical count, 40 to 50
  seconds curled up in place of two minutes (the hundred 0:50 from 1:40, the roll-up 0:50 from 2:00), the hundred is
  cued with the knees bent over the hips and the roll-up with the knees soft, and a spine stretch forward sits
  between the leg stretches and the criss-cross, so no more than two curled moves run on end. One finished before
  this keeps its place in the Log as mobility, without the flow's name.
- Today, tidied. The day and its kind ("Thursday · class day") sit over the title. The week is a block a day
  under its short name, as Log draws it. The day's card is a row a step with a hairline between, each step
  numbered "01", "02"; the quiet buttons down it are one width, and what comes after today stands under a last
  hairline. Start says how long the workout runs ("Start 9:00"), which the line over it no longer does, and takes
  the day's colour with the number of the step to do now: the accent on a strength or a sport's day, the work
  colour on a conditioning day, the rest colour on a mobility day.
- Today lays the day out in order, as a coach would. A line under the title says what kind of day it is and the one
  thing worth saying of it. The day is one card: what is done is ticked, the step to do now is under the one Start,
  and the steps after it have quiet buttons, the program's day on a class day under "If there is time". Once nothing
  is left it says "Done for today", and a class logged ends the day: the lifting waits rather than leading again. A
  day with nothing planned is a "Rest day" with Daily five to do if moving feels good, and what comes tomorrow
  stands back behind "Do it today" rather than under Start. After a very hard session, or the mat on a grip that has
  done more than usual, Today says so and starts the program's day easier unless "Easier today" is switched off.
  "Or pick by time" is behind "Something else" on a day that has its plan.
- Five programs are no longer offered: Daily 100 swings + 10 get-ups, Clean and press EMOM, Long cycle EMOM, Grip
  and pull and Bodyweight EMOM. Each is said better by another or is hard on a shoulder, a grip or the knees for
  what it gives. If you follow one you keep it, and the sessions you did of it read as they did.
- Train's "Beside the mat and the wall" offers the programs made to sit beside BJJ first, the one your bells suit:
  with a pair "20 minutes beside BJJ", otherwise "One bell beside BJJ" and "Shoulder armor".
- A lift held overhead or upside down (presses, the get-up, the windmill, the halo, the bottoms-up carry) with no
  history starts at your lightest bell, or 8 kg with no bells said, rather than the bell you swing.
- A session felt very hard or more counts against the next two days, up from a day and a half, before Lift offers
  the easier day.
- The six sounds are the app's own, the same on Android, iOS and desktop, in place of each platform's stock
  tones: a short high tick for each of the last seconds, one mid note at halfway, one low note for get ready and
  the warm-up, two notes rising into work, two falling into rest, and three rising to the octave at the finish,
  all under 400 ms, drawn as plain sines in the app and played on the media stream over the user's music. Lift's
  timers sound the same: an EMOM's or a rest's last three seconds tick, its minute or the next set starts on the
  rising "go", and an EMOM ends on the three-note resolve.
- The Armor Building Complex either way: the ABC on the minute in Armor Building Formula and 20 minutes beside BJJ
  can be taken as many as you can for the same minutes, from today's plan ("As many as you can", and back with
  "On the minute"), before its first round; the program keeps its own. The ABC challenge says which way its best
  was done ("Best: 14 complexes in 20 minutes, as many as you can"), and the session's Up next card says a density
  block's cap ("Up next · 15 min cap") rather than "1 of 1 sets".
- The Log's week card colours a day's bar by kind, as its rows and Today's dots are: Lift's sessions in the accent
  under the interval workouts in the work colour, under mobility in green, each its share of the day, so a day of
  only a flow, or a flow and a climb, is green rather than the work colour. Today's dot for a Lift session that took
  no time is the accent, as its bar is, not a sport day's dim.
- The running screens do less work for the same picture. A workout's screen is recomposed once a second, not ten
  times: the ring's share, which moves every tick, is drawn apart from the rest, as are the countdown's pop and the
  phase colour's crossfade. An EMOM's, a density block's and a rest's rings and bar likewise, and a session's page
  hears its clocks only when what it says changes. Lift's figure draws every frame on one path and the same strokes
  rather than new ones, and stops taking frames while it is scrolled out of sight.
- The other screens do less work too. On Android and desktop a list or a workout handed to a screen is compared by
  what it holds, so a part of a page whose data didn't change no longer redraws. On iOS as well, opening a day in
  the Log leaves its rows alone and its summary card as it was, and picking a length on Today leaves the week and
  what is up next. A search in the exercise library or a picker redraws only the rows that come and go. A back swipe
  and a step between pages no longer redraw every page on show, and the Log's week bars grow without redrawing
  their contents. The sheet that picks an exercise opens in about a third of the time: it lays out only the rows in
  view rather than the whole library.
- The get-up is named the Turkish get-up, and the band's overhead press "Band overhead press". Program summaries
  say what their days do: Armor Building Formula no longer promises 30 complexes, Rite of Passage's ladders are
  presses starting at five, and Your first 100 swings rotates 5, 8 and 10 a minute within each week.
- Two bells step up only to a weight you own two of, once you have said which.
- The Plan sheet's "spread over the week" for a program's days picks as evenly as Set up does, from the day picked.
- The Timer is no longer a tab: it is a page over Train's Conditioning pillar, opened by the "Timer" row at the
  top of the presets, with a Back to them. The bar is Today · Train · Log. "Put on Timer", the "Start a
  workout" shortcut and the widget open it as before, and Back from it returns to the presets, then Today. On a
  wide window Settings still opens beside it.
- The weekly goal counts sport days logged too, and says so: "Workouts a week: lifts, intervals, mobility and sport days".
- The week's marks and the weekly goal no longer show on Lift's side: Today shows the week, for both sides.
- History is called Log: the tab, its title, "Clear the log" and "Saved to your log". The bar is Today · Train · Log.
- Today's week is one glance: "This week" over "2 of 4 done" (or "Goal met", the streak beside it; with no goal,
  the count and "Set a weekly goal"), then a dot a day, filled and checked in its kind's colour once done,
  outlined while planned, slashed when missed, today's ringed. The ring and the time bars by day stay on Log.
- Today's Up next says "Start" over a planned workout or a flow, as the card names what it starts ("Start day 3",
  "Start session" and "Resume session" as before), and "Then tomorrow · Tabata" names the next plan alone, in
  lower case mid-sentence on Log too; Log's Coming up has the rest.
- Today's picks say their kind before their shape ("Conditioning · 20s on · 10s off · ×8", "Mobility · 6 moves",
  "Strength · Day 3 of 16"), not only by their stripe's colour, and at a large font a minute label breaks over
  two lines rather than losing "min".
- Log's Coming up reads as a schedule: each plan one row keyed by its day in a column ("Today", "Sat"), its
  kind leading one line of what it is ("Strength · Day 1 of 12 · week 1 · Deadlift · Goblet squat"), and its
  length as a figure ("9:40", "15 min"). Today's rows keep Start, Resume or Log it; a later row opens the look at
  it, where Start is. "Edit plan" beside the heading is plain words, with no fill of its own.
- "Done this week" is one card read the same way, each workout a row with its day in the column ("Today", "Wed"),
  and every row of the log leads with its kind ("Strength · 7:42 AM", "Conditioning · 20s on · 10s off · ×8 ·
  ended early · 7:42 PM", "Mobility · 6 moves") in place of "Planned" and "Kettlebell". "Earlier" keeps a card a
  day under its date.
- Log's week card says things once: beside the ring, "2 to go" or "Goal met" rather than "2 more to hit 4", and
  Time and Calories show once any time is logged this week, not as 0:00 and 0 on a week not begun or of a class
  alone. The month's key
  reads Done, Planned and Missed, the three marks its calendar draws, in place of the week strip's Interval and
  Lift; All time's best streak shows once there is one.
- Log's title bar holds two actions, + to plan a workout and the gear, as the board draws it. "Clear the log" is
  in Settings under Your data, beside export and import, behind the same confirmation; the Plan page opens from
  "Edit plan" beside Coming up and Up next, "Set a weekly goal", the day sheet's "Open plan" and Settings' Plan.
- Log's week shows a bar a kind (Strength, Conditioning, Mobility, Sport days), each what was done of it against
  what was planned, in place of the line that split the week. Under it, "Coming up" lists every plan of the next
  seven days, a row each with its day and its Start, then the log's days under "Done this week" and "Earlier". The
  title bar's + plans a workout; the month keeps Up next under its calendar and gains the calendar's key.
- A look before Start: a pick by time, Up next on Today, and a row of Log's Coming up open a sheet of what it is
  ("Strength · about 20 min", "Mobility · 5 moves · 5:00"), what is in it (a session's lifts with their sets, a
  flow's moves, a workout's timeline), Start, and Plan for later, which opens the add sheet on it alone. Up next's
  own Start still starts at once.
- Strength by time: the program's next day is the first pick by time when about as long as it takes fits the
  minutes picked ("Strength for the mat", "Day 3 of 16 · week 2", "20 min"), with a preset fewer beside it.
- Train's Strength pillar in groups: Following (the program, about how long its day takes, a bar of how far
  through it is, and the day's lifts with their bells), Beside the mat and the wall (two programs for grapplers,
  each opening Programs with its sheet up, and All programs), On your own (Free session, Exercises, Your
  equipment with the bells owned) and Lately (the last session and the balance). The title bar's + starts a new
  program; the equipment is a row rather than a button, and Change program is All programs.

### Fixed
- The glow round Done at a workout's end is whole; it was cut to a square, plainest in dark theme.
- Today opens at its top. The day over the title ("Wednesday · strength day") came in once the page had loaded and
  landed under the status bar, faded beside the Dynamic Island.
- With large text, a Lift session keeps the next set's weight and reps, and their − and +, in view over a running rest.
  The figure gives up its room (How to still opens it) and the session's numbers move under the sets.
- A program day's EMOM run through on its clock without Set done tapped can be logged after all. When its
  minutes ran out with nothing logged, the EMOM stayed up next and the session's button only started it again; the card now
  offers "Done it? Log all 15 sets", which logs every minute's set as planned, sides in turn, with no rest after.
- Train's pillars keep their whole names at larger text, one under another where they don't fit across; Resume
  session and Start day on Strength no longer wrap.
- A Lift session past an hour reads in hours, and Today resumes a free session as itself rather than under the
  program's day. A day done with nothing more due shows one picture, not the same one twice.
- Today's coach line reads "the week's goal", without a stray backslash.
- The deadlift's drawing tags its set-up at the floor "Set up", its descent and rise "Hinge down" and "Push the
  floor", where it borrowed a swing's "Hike pass" and the goblet squat's words, and the push press's, the jerk's
  and the long cycle's dip and drive have words of their own, where all three borrowed the goblet squat's.
- A paused rep's tag and lit cue follow the rep again once it plays on after a fault was shown and hidden.
- A share card's numbers shrink to fit rather than cut off, so a session past an hour reads "2:06:48" whole.
- On a phone held sideways, an exercise's sheet shows the whole figure and its scrubber, not the figure cut at
  the knees.
- Export marks the log backed up only once the file is handed on: a share sheet closed with nothing picked leaves
  the last backup, and Today's ask, as they were.
- Importing a large backup no longer holds the screen still for a moment.
- The weight a Lift session moved, in pounds, no longer counts its warm-ups, as it never did in kilograms.
- A workout skipped through or ended after a few seconds with a body weight set now reaches Health Connect and
  Apple Health: a calorie estimate that rounds to zero no longer drops the session with it.
- A workout summary taller than a phone, such as 15:15's with "About how many snatches a set?", fades at the foot of
  what it says while more lies below, so the bell row under the stepper no longer looks like the end of it.
- A Lift session's summary fades at its foot the same way, so "Bests" cut off above Done no longer looks like a
  heading with nothing under it.
- A line of details that runs to a second line on Today ("about 35 min · Day 4 of 40 · Press · Row …") breaks after
  a dot, never before one, so no line starts with the separator.
- A move's small figure in a flow's list and in the flow editor is drawn in round the figure, so a deep squat or a
  seated move is as plain as a lunge, not a speck in the room a whole rep takes.
- The flow editor's name and note each sit under a label, so a filled-in note still says what it is.

## [0.4.0] — 2026-11-05

### Added
- Settings from every tab: History and Lift have the gear the Timer has. Opened from them it is a page of its own;
  on a wide window it still sits beside the Timer when opened from there.
- Settings shows the plan's weekly goal and reminder as they stand, under "Plan"; either row opens Plan, where they
  are changed.
- Loaded carries and kettlebell sport lifts in Lift: Farmer's walk (always two bells), Suitcase carry, Rack carry and
  Bottoms-up carry, timed as holds with their bell ("24 kg · 0:30 · Left", "2 × 24 kg · 0:45") and setting heaviest
  and longest records ("Heaviest 24 kg · 0:30 · longest 1:00 at 16 kg"); Half snatch and kettlebell Push press (with
  the barbell's now named "Barbell push press"); and the 18, 22, 26 and 30 kg competition bells in the bell rack.
- Lift: "One-stop shop" under Dan John, pairing 125 two-hand swings with press, row, deadlift, goblet squat and
  suitcase carry three days a week for six weeks.
- "15:15 MVO2" among the Timer's presets: 15s on and 15s off for 40 rounds as a Kettlebell workout, after Kenneth Jay's
  snatch protocol, and read by Describe ("15:15 mvo2").
- Sets of rounds, with a longer rest between them: a "Sets" chip under the Timer's rows, whose sheet takes the rest
  between them once there is more than one (the chip then reads "4 · 1m"), and rows for both in the editor
  ("20s on · 10s off · ×8 · 4 sets · 1m between"). The workout says
  "Set 2 of 4 · Round 3 of 8" on screen and in the notification, shows the rest between sets in a colour of its own
  and says "Rest between sets" and "Set 2. Work"; Health Connect counts it as rest. Describe reads
  "4 x (8 x 20/10), 1:00 between" and "4 sets of 8 rounds 20/10" (one count alone, "8 sets of 20/10", is still
  rounds). Exports are schema 4, which a 0.3 build refuses with "update the app"; older files read as one set.
- Ladders, whose work climbs or falls a step each round, starting over with each set: set on the Timer in Work's
  sheet, under its quick picks, where a bar and "Rounds work 0:20 · 0:30 · … · 1:00" show what it makes of the
  rounds, and said on the Work row ("Work · +10s a round"); a "Ladder" row in the editor
  ("20s on, +10s a round · 10s off · ×5", named "20→60/10 ×5"). The workout's clock is
  each round's own length, and "Next: round 2 of 5 · 0:30" says how long the coming one is. A ladder that would fall
  below five seconds falls less steeply instead. Describe reads "ladder 20 to 60 by 10", "20/10 climbing 10 a round"
  and "60 down to 20 by 10, 10 off".
- The Home Screen's quick actions on iOS, as Android's launcher shortcuts: a long-press on the icon offers "Start a
  workout" and "Start a Lift session", from a cold start or with the app running, and a workout already running is
  kept.
- The home-screen widget's preview in Android's widget picker, drawn over a sample week (Android 15 and up).

### Changed
- Settings is regrouped: the health store has a "Health" group of its own, after the calories its weight feeds,
  instead of a row under "Your data"; Effort and Theme sit in cards under their names, which also name their
  options for a screen reader; the body weight shows in a pill as Get ready does; and About is a row at the foot.
- Lift's Dan John programs and kettlebell cues: Armor Building Formula alternates the 20-minute ABC EMOM and five
  double-bell press ladders of 2-3-5-10 across eight weeks; Easy Strength finishes with a suitcase carry; 10,000 Swings
  rotates press, goblet squat, chin-up and bench dip across four days; and the swing, clean, press, snatch, get-up and
  windmill cues tighten the hinge, J-hook, crush grip and vertical forearm.
- The Timer's chips are one quiet row under Work, Rest and Rounds: the sets, the warm-up and the cool-down, each a
  small name over its value, with no wash, border or stripe, so the three rows keep the colour and the height.

### Fixed
- The home-screen widget in the Play build stayed on its loading spinner and never drew the week: the release's minifier stripped a part WorkManager makes for it by name. A rule keeps it.
- A Lift session that Android brings back after the app was closed on its summary returns to the Lift tab,
  rather than opening a new, empty session.
- A program's block planned with a band you added shows that band's name on the Programs list and the Lift tab,
  not "Band".
- The Timer's Work, Rest and Rounds values were cut off on a phone once the chips under them took three rows. The
  rows now share the height only where each has room for its value, and scroll where they don't.

## [0.3.0] — 2026-11-04

### Added
- A home-screen widget on Android: this week's workouts, lifts and intervals alike, as the ring against the
  weekly goal set on Plan (or the count alone with no goal), the streak under it, and Workout and Lift buttons
  that start one as the launcher's shortcuts do, keeping a workout already running. It follows History as a
  workout or session is finished or the goal moves, and turns with the week on its own.

### Changed
- Lift's house programs build reps before weight: their bell and band lifts (Press ladders, Clean and press EMOM,
  Strength for the mat, Round conditioning, Grip and pull, Shoulder armor, Kettlebell foundations, Full body for
  beginners, Bells and bodyweight, Bands and bells) each climb a few reps from where they start, then take the
  next bell or band back at the bottom, rather than a bell a size up after one day done in full. An EMOM among
  them keeps its minutes. Their days ask for what they always did; the programs after a book are as written.
- Four house programs gain the work a week of them left out: push-ups in Full body for beginners and Kettlebell
  foundations, band chest presses in Bands and bells, and ten minutes of inverted rows on the minute in Bodyweight
  EMOM's second day. Following one, its days done count against the program as it now is.
- A save that fails (a full disk, say) now says so, "Couldn't save. Try again.", rather than passing unnoticed.
- History and Plan open at once and fill in as they are worked out, rather than holding the tap until then, and
  a change on the Timer no longer works either out again.
- Opening the app again after backing out of it (Android) no longer reopens its databases and settings, and a
  change made just before leaving is no longer at risk: what the app keeps now lives as long as its process.

### Added
- Lift: "15-minute kettlebell plan" under Classics, alternating a three-set strength day of double front squats,
  clean and presses and rows with a 15-minute EMOM day of two-hand swings and double thrusters, three days a week
  for six weeks, along with Clean and press and Thruster in the exercise library.
- Apple Health (iOS): Settings connects it as Health Connect is on Android. Each workout and Lift session you
  finish is saved there as a workout, with its intervals or sets, pauses, calorie estimate and how hard it was;
  the weight sheet offers your latest weight from it, and a summary shows a watch's heart rate. Turned off in
  Settings, nothing more is written or read.
- How hard a program day felt reaches the program: said to be Very hard or All out on its summary, the day's
  steps up for next time wait, switched off, until you turn one on; the program's page shows each day done with
  how it felt; and Health Connect names a program's session by the program and day ("Simple & Sinister · day
  12"), the session keeping its own title here.
- Make it yours: a built-in program's sheet opens a copy of it in the program editor, "(yours)", to change any of
  it (ranges, holds, bands, two bells, its days and weeks). Saved while you follow the built-in, your copy carries
  on from the day you were at.
- A program's sheet shows what a week of it works: the Lift tab's balance of sets per muscle group, counted from
  the days it plans, with the groups it leaves out named under the bars.
- Live Updates (Android 16 and later): a running workout and a rest between sets show as a chip with their
  clock in the status bar, and as a bar on the lock screen and in the shade. A workout of up to ten intervals
  shows each in its phase's colour with a mark where each round begins; a longer one, one bar in the phase's
  colour. Pause, Resume and End still work from the notification.
- App shortcuts (Android): a long-press on the icon offers "Start a workout", the Timer's workout, and "Start a
  Lift session", which starts or resumes one. Each opens over its tab, so Back lands there, and a workout
  already running is kept: either shortcut returns to it.
- Import: Settings > Your data > Import reads back a file Export wrote, on this phone or another, from 0.2 on. A
  sheet says when it was exported and what in it is new, and imports only that: nothing here is changed or
  removed, and importing the same file again adds nothing. Settings come too only with "Also settings" on. A
  damaged file, another app's, or one from a newer Interval is refused and changes nothing.
- How was it: a finished workout's and a Lift session's summary ask how hard it felt (Easy, Steady, Hard, Very
  hard, All out) and take a one-line note, kept as you choose and type. History's log and a workout's page,
  and a session's page on Lift, show them; sharing adds the note; the export carries both (schema 3); and
  Health Connect gets them as the session's notes when the summary closes.
- Warm-up and cool-down: an easier stretch before the first round and after the last, set under the Timer's
  rows or in the preset editor (off by default), or said in words ("5 min warm-up, 40/20 x8, 3 min cool
  down"). They are part of a preset's shape, so presets, History, Plan and the export keep them, and they count
  in the total, the timeline, the calories (as recovery) and Health Connect. The workout says each, cues and
  notifies it, and ending in the cool-down keeps the workout as finished.
- Your weight from Health Connect (Android): with Health Connect connected, Settings' weight sheet offers the
  latest weight a scale or another app recorded there in the last 30 days ("Use Health Connect's: 82 kg"), in
  your unit. It is taken only when you tap it, never on its own, and the sheet then says where it came from.
  Health Connect's sheet now also asks to read your weight; if you connected before this version, turn Health
  Connect off and on in Settings to be asked.
- Your heart rate from a watch (Android): with Health Connect connected, a finished workout's or Lift session's
  summary shows its average and peak heart rate when a watch or another app recorded it there, and so do its pages
  in History and on Lift. A watch that syncs later shows on the page the next time it opens; the heart rate is
  then kept with the workout and in the export. Health Connect's sheet now also asks to read your heart rate; if
  you connected before this version, turn Health Connect off and on in Settings to be asked.
- A Lift session asks to show notifications as its first rest starts, so a rest's end reaches you with the
  screen off even if you have never started a timed workout or a reminder. On iOS a plan reminder due while
  the app is open now shows as a banner; the workout's and the rest's stay silent there, as the app beeps.
- Balance on the Lift tab: once two sessions are in the last four weeks, a card counts their sets per muscle
  group (chest, shoulders, back, arms, core, glutes and hamstrings, quads and calves), what worked each most and,
  lighter, what only assisted it, and names any group nothing trained.

### Fixed
- Turning Health Connect off in Settings takes effect at once: Android gives the permissions back only as the
  app's process ends, and until then the switch stayed on and finished workouts were still written.
- Lift: what a session's summary says of it (how hard it felt, a note) reaches Health Connect a second after it is
  said, without waiting for the summary to close.
- Lift: deleting a past session, or importing, while a session is open now shows the open session's records,
  suggested loads and "last time" as they stand, rather than as they were when it opened.
- Lift: the session's screen stays smooth as a long history grows: a tap on the Log sheet no longer works out every
  record and recent lift again.
- Lift: a rest, an EMOM or a hold comes back where the clock says it is when the phone closes the app in the
  background to free memory, rather than being lost, as the session is opened again; an EMOM keeps its minutes
  done. One that ended meanwhile is over, with nothing logged or beeped for it.
- Lift (Android): an EMOM or a timed hold keeps counting and beeping with the screen off, as a rest does, and shows
  in the status bar and on the lock screen ("EMOM · minute 2 of 10"); starting one over a rest no longer lets the
  phone sleep. On iOS a notification says when it is done. Lift's timers no longer bend when the clock changes,
  and leaving a session ends its rest.
- Lift: a change to today's plan made straight after logging a set, or a held + on the next set's load, is no
  longer sometimes lost; each change builds on the last.
- Lift: finishing or discarding a session, deleting a program and removing a band each happen whole or not at
  all, so a crash part way leaves nothing half done.
- Lift (Android): rests one after another keep the phone awake to the end of each, however long the session; the
  beeps no longer stop with the screen off fifteen minutes in.
- Import: a file that can't be read now says so, rather than leaving Import stuck on "Reading" until the app is
  restarted.
- A workout's setting or a saved preset, workout or plan damaged on disk now reads as the nearest valid value,
  rather than showing a negative length or leaving the rest of its list empty.
- Plan reminders (Android) keep coming without the app being opened: each one shown sets the next two weeks', where
  before they stopped two weeks after the app was last used. A reminder now says what the plan holds as it shows,
  in the app's current language, and none comes for a day whose workout was already done.
- A workout (Android) keeps running when the system closes the app's screen in the background, and is there to come
  back to from its notification; before, it ended with the screen.

## [0.2.0] — 2026-11-04

### Added
- A signed release bundle: `./kotlin package -m androidApp` signs with `androidApp/keystore.properties`,
  and pushing a `v*` tag builds and attaches the AAB in CI.
- This changelog, and a CI check that Android and iOS carry the same version.
- Backup rules: Android's backup and device-to-device transfer carry all of the app's data.
- Export: Settings > Your data > Export offers one JSON file of your workouts, presets, plan, settings and
  Lift's sessions, programs, exercises and gear (schema 2) to share or save.
- Share: a finished workout (its summary and its page in History) and a finished Lift session (its summary
  and its page) can be sent in words through the system share sheet.
- Accessibility: section titles, dialog titles, sheet titles and the summaries' headings are headings for
  screen readers, so TalkBack and VoiceOver can jump between sections.
- Lift: a rest between sets is heard with the screen off. Android keeps it counting in a notification and
  beeps as it ends; iOS shows a notification when the rest is over (once notifications are allowed).
- Lift: an exercise's page charts your best each session, the weight, reps or hold as the exercise counts,
  once it has been done twice.
- Health Connect (Android): connect it under Settings > Your data, and each workout and Lift session you
  finish is written there as an exercise session, with its intervals, rests, pauses or sets and its calorie
  estimate. The app writes only, and reads nothing. The privacy policy is under About, and is what Health
  Connect opens when asked.
- Plan: a day can hold a Lift session, the next day of the program followed or any session, beside interval
  workouts. A session finished on Lift that day does it, so it counts in "Planned done", in reminders and in
  Up next, which starts the program's day it comes to. The Plan page shows the program, how many of its days
  a week the routine covers, and each lift day's program day; the add sheet offers a one-tap spread of the
  program's days. History's week splits each day's bar by kind, and "kettlebells mon wed fri" describes a
  routine of lifts.

## [0.1.0] — 2026-10-26

The first build: Android, iOS and desktop from one Compose Multiplatform codebase.

### Timer
- Work, rest and rounds with steppers and a value sheet, the total, a calorie estimate and an activity picker.
- Describe a workout in words ("40/20 x8 on the rower", "tabata").
- Presets: four built-ins (Tabata, HIIT 30/30, Hangboard, Long efforts) and your own, drawn to scale,
  with edit, copy, and delete with undo.
- The workout: tap anywhere to pause; Back, Skip, +10s and End; sound, voice, halfway and vibration cues.
  It keeps counting while the app is off screen: a foreground service with Pause and End in its
  notification on Android, a notification per phase change on iOS.
- A summary with time, rounds, calories, the weekly goal and the streak; Repeat and Save as preset.

### History and Plan
- Week, month and all-time summaries: a goal ring, streaks, a 12-week chart, and a log by day that
  counts Lift sessions too.
- Plan: a weekly goal, a routine by weekday, one-off workouts, routines in words ("tabata mon wed fri"),
  and a daily reminder that survives reboots.

### Lift
- The Lift tab: the week, the followed program's next day, the last session, and your equipment
  (bells, bar, bands, records).
- About 100 built-in exercises with cues and muscles, your own exercises, a library with search and
  filters, and each exercise's history and best.
- Sessions: sets, EMOMs and holds, a rest timer, edits with undo, today's plan with skips, and a
  summary with new records and load suggestions.
- 29 built-in programs in six families, a program editor (sets, EMOM and ladder blocks, rep ranges),
  and program progress.

### Settings
- Cues, keep the screen on, get-ready seconds, System/Light/Dark, and body weight and effort for calories.
