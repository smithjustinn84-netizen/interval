# Graphics Sprint — "Track & Chalk, finished to the edge"

Two weeks, 2026-11-30 to 2026-12-11, one developer and AI tooling (Nano Banana, Recraft, Blender, Compose),
ten working days. The goal is to bring every remaining flat surface, icon gap, editorial plate, and storefront
visual up to the standard already set by `RingShader`, `BodyShading`, and the best of Today's studio plates—with
no Room or export schema changes and no bloat to the offline binary. A release tag happens only when the user
asks for one, never as a ticket.

## Context

Every ticket of this sprint is built, and the sprint was verified as a whole on 2026-11-30 (the last section says
what was run and what was not). The plan below is kept as it was written; what came next:
[sprint-performance.md](../sprint-performance.md).

`0.6.0` is feature-complete on `main` (unreleased; last sprint: [archive/sprint-0.6.md](sprint-0.6.md)).
The visual system already has strong foundations: the deep pine & warm chalk palette (`Theme.kt`), Barlow
Condensed tabular numerals, custom SkSL/AGSL shaders (`RingShader`, `HeartRateChartShader`, `SensorPulseShader`,
`SHEEN_SKSL`), sculpted Bézier anatomy (`BodyShading`, `BodySilhouette`), and Blender 3D hardware mockups
(`tools/render_icon_3d.py`, `tools/render_store_frames.py`).

A visual audit of the current rendered screens (`docs/screenshots/01_today.png` through `16_tablet_today.png`)
and assets found four distinct gaps where the craft drops off:

1. **Seamed editorial plates and uneven tab headers.** Three Today plates (`today_art_bjj.jpg`,
   `today_art_rest.jpg`, `today_art_empty.jpg`) plus `docs/assets/feature-graphic.png` and `docs/hero.png` carry
   a sharp vertical table-edge split down the middle-right (visible in `01_today.png` and `16_tablet_today.png`),
   whereas `today_art_strength.jpg` and `today_art_climbing.jpg` fade seamlessly into dark pine. Meanwhile,
   `Train → Conditioning` and `Train → Mobility` open flat with no hero plates, and `ProgramHeroBand` leaves
   the left two-thirds largely empty beside a small figure.
2. **Incomplete vector iconography.** In `LiftIcons.kt`, `Equipment.iconRes()` only covers `Kettlebell` and
   `Band` (`Barbell`, `Bodyweight`, and `Mat` render text-only chips in `14_library.png`), and `Pattern.iconRes()`
   only covers 5 of 9 patterns (`Lunge`, `Pull`, `Core`, `Other` return `null`). Exercise rows repeat the same
   stick-figure glyph across distinct lifts, unlike `06_flow_sheet.png`'s crisp pose thumbnails.
3. **First-pass flat Compose canvases.** `MuscleBodyMap` (`15_exercise.png`), `BarbellDiagram`,
   `KettlebellRack`, the `11_lift_emom.png` ghost-figure stage, `WelcomePages`'s three static XML cards,
   `Timeline` bars, and `WorkoutSummary`'s finished ring lag behind `BodyShading` and `RingShader` in lighting,
   depth, and motion.
4. **Isolated storefront renders and static web hero.** `tools/render_icon_3d.py`'s powder coat reads slightly
   smooth compared to the cast-iron studio plates; `docs/assets/store/*` renders float on blank backgrounds; and
   the GitHub Pages landing hero (`docs/hero.png`) and store listing have no motion preview yet.

## Tooling & asset discipline

- **Nano Banana (`image-generator`)**: photorealistic Track & Chalk studio plates (cast iron, chalk dust, dark
  slate, warm rim light) and subtle share-card textures. Exported as compressed JPEG/WebP sized for mobile
  headers so binary size stays lean.
- **Recraft MCP (`generate_image`, `inpaint_image`, `vectorize_image`, `image_to_video`)**: seamless inpainting
  of seamed plates, monochrome 24 dp SVG icon sets converted cleanly to Compose Multiplatform Android
  VectorDrawable XML, and atmospheric 3–5 s B-roll clips for docs/store showcase.
- **Blender (`tools/render_icon_3d.py`, `tools/render_store_frames.py`)**: procedural cast-iron icon material
  and framed Track & Chalk storefront compositing.
- **Compose Canvas & SkSL/AGSL**: every in-app animation, diagram upgrade, and Welcome canvas. Keep procedural
  rendering in-app (never ship MP4 exercise clips inside the APK/IPA). Respect `prefersReducedMotion()` and
  `isLargeText()`, and cache all `Path` and `Brush` instances in `drawWithCache` (no per-frame allocations).

## Definition of done (every ticket)

- `./kotlin build` (full, links iOS), `./kotlin check lint detekt`, `./kotlin test -p jvm -p android`,
  `python3 tools/check_module_rules.py`, and `python3 tools/check_ios_shards.py` pass. A `-p jvm` pass alone is
  not done.
- Visual regressions are checked in light mode, dark mode, `isLargeText()`, and portrait/landscape/tablet
  previews (`@PreviewFormFactors`). Every new animation snaps cleanly under `prefersReducedMotion()`.
- Any new or updated UI test lives in the owning module's `test@jvm/` (and shader changes stay pinned by
  `ShaderSourcesTest` in `core/core/test@jvm/ui/`).
- No new per-frame `Brush`, `Path`, or `RuntimeShader` allocations inside `onDrawBehind` / `Canvas`.
- Binary budget: new raster drawables are compressed (target ≤ 60 KB per header plate; total new in-app assets
  ≤ 600 KB). Video assets live under `docs/` or store export folders only—never inside `composeResources/`.
- A line under `## [0.6.0] — Unreleased` in `CHANGELOG.md` for user-visible visual changes; docs screenshots
  refreshed at sprint end (`mkdocs build --strict` green).
- One commit per ticket on `main` (`jj`), message in the repo's `Area: what changed` style.

Sizes: XS ≤ half a day, S ≈ 1 day, M ≈ 2 days, L ≈ 3 days. Tickets 1 to 7 come to eight days. The cut line is
after ticket 7; ticket 8 (external showcase video and framed store renders) sits below it for days 9–10.

## The backlog, in order

### Week 1 — Editorial plates, vector iconography, and sculpted Lift diagrams

**1. Seamless Today plates and horizontal scrim** (done) · XS
- Regenerate or inpaint the three seamed plates so every surface fades organically leftward into matte dark pine
  (`#0E1714`) with zero vertical table/mat seam:
  - `interval/interval-today/composeResources/drawable/today_art_bjj.jpg`
  - `interval/interval-today/composeResources/drawable/today_art_rest.jpg`
  - `interval/interval-today/composeResources/drawable/today_art_empty.jpg`
  - Also clean up the matching vertical split in `docs/assets/feature-graphic.png` and `docs/hero.png`.
- In `interval/interval-today/src/today/DayHeroArt.kt` (`DayHeroBand`), add a subtle cached left-to-right
  horizontal dissolve scrim in `drawWithCache` alongside the bottom scrim so plates integrate cleanly on both
  narrow phones and wide tablet cards (`16_tablet_today.png`), in dark and light themes.
- Done when:
  - `01_today.png` and `16_tablet_today.png` show no hard vertical seam on BJJ, Rest, or Empty cards.
  - `TodayScreenTest` passes and all 10 `today_art_*.jpg` assets stay ≤ 60 KB each.
- As built: edited `today_art_bjj.jpg` (13 KB, clean unbranded gi & belt on seamless tatami-to-pine dissolve),
  `today_art_rest.jpg` (13 KB, linen & stoneware on seamless slate), and the shared stopwatch+kettlebell master
  via Recraft `image_edit` (`nano_banana_2`) to produce seamless `docs/hero.png` (1376×688),
  `docs/assets/feature-graphic.png` (1024×500), and `today_art_empty.jpg` (9.1 KB, 960×240). Added cached
  `heroSideScrim` in `DayHeroArt.kt` (dissolving into `surface` in dark mode and `PhaseColors.ground` in light).

**2. Complete Equipment and Pattern SVG icon family + Library row thumbnails** (done) · S
- Use Recraft vector generation (`generate_image` vector style / `vectorize_image`) to design a cohesive 24 dp
  monochrome icon set with uniform 2 dp rounded-cap strokes matching `ic_equip_kettlebell.xml`, converted to
  Android VectorDrawable XML in `core/core/composeResources/drawable/`:
  - Missing equipment: `ic_equip_barbell.xml`, `ic_equip_bodyweight.xml`, `ic_equip_mat.xml`.
  - Missing movement patterns: `ic_pattern_lunge.xml`, `ic_pattern_pull.xml`, `ic_pattern_core.xml`.
  - Refresh `ic_pattern_hinge.xml`, `ic_pattern_squat.xml`, `ic_pattern_press.xml`, `ic_pattern_carry.xml`, and
    `ic_pattern_getup.xml` so stroke weight, proportions, and visual density are consistent across all 9 patterns.
- Wire every new icon in `lift/lift-ui/src/ui/LiftIcons.kt` (`Equipment.iconRes`, `Pattern.iconRes`) so all
  five equipment filter chips and every built-in exercise row in `lift/lift-library/src/library/ExerciseLibrary.kt`
  display a crisp glyph.
- Add compact static `ExerciseThumb` pose previews on the trailing edge of built-in exercise rows in
  `ExerciseLibrary` / `ExercisePicker` (matching `06_flow_sheet.png`, using `ExerciseDemoCanvas` static still
  frame with zero animation effects and hidden under `isLargeText()`).
- Done when:
  - `14_library.png` shows icons on all 5 equipment chips (`Kettlebell`, `Barbell`, `Bodyweight`, `Band`, `Mat`)
    and distinct pose thumbnails across built-in rows.
  - `LiftIconsTest` (new) verifies every `Equipment` and non-`Other` `Pattern` resolves a non-null drawable.
  - `ExerciseRowsKeyedTest` and `ExerciseLibraryAcceptanceTest` pass.
- As built: generated vector references with Recraft `recraftv4_1_vector` and authored six 24 dp 2 dp-stroke
  VectorDrawables (`ic_equip_barbell`, `ic_equip_bodyweight`, `ic_equip_mat`, `ic_pattern_lunge`,
  `ic_pattern_pull`, `ic_pattern_core`) matching the existing ten icons' stroke weight and optical balance.
  Wired non-null `Equipment.iconRes` and `Exercise.iconRes` plus `Pattern.iconRes` in `LiftIcons.kt`, cleaned up
  nullable fallbacks in `ProgramHeroBand.kt` and `ProgramRecapArt.kt`, added trailing static `ExerciseThumb`
  previews in `ExercisePicker.kt` (`ExerciseRow`, collapsed under `isLargeText()`), and added `LiftIconsTest`.

**3. Train tab editorial plates and Strength hero rebalance** (done) · S
- Generate cohesive dark-pine studio plates via Nano Banana / Recraft for:
  - Strength equipment variants (kettlebell, barbell, bodyweight) so `ProgramHeroBand` reflects the followed
    program's actual gear.
  - Compact editorial header plates for `Train → Conditioning` and `Train → Mobility` (matching `DayHeroBand`'s
    registration corner ticks, tapered phase ribbon, and `isLargeText()` collapse).
- Rebalance `lift/lift-today/src/today/ProgramHeroBand.kt`: scale up the lead `ExerciseDemoCanvas` figure with
  a subtle studio floor line and directional glow so it anchors the plate instead of floating small in the corner.
- Done when:
  - `03_train_strength.png`, `04_train_conditioning.png`, and `05_train_mobility.png` share one unified Track &
    Chalk header rhythm with `Today`.
  - All `Train` and `lift-today` screen tests pass in light, dark, and `isLargeText()` modes.
- As built: extracted reusable `StudioHeroPlate` (`StudioPlateAnchor.Start` / `End`, cached side & bottom
  scrims, tapered top ribbon, registration ticks, `isLargeText()` collapse) in `core/core/src/ui/StudioPlate.kt`
  and delegated `DayHeroArt.kt` to it. Generated five 960×240 progressive JPEG plates via Recraft
  (`nano_banana_2`, 73.7 KB total): `lift_art_kettlebell.jpg`, `lift_art_barbell.jpg`, `lift_art_bodyweight.jpg`,
  `train_art_conditioning.jpg`, and `train_art_mobility.jpg`. Rebalanced `ProgramHeroBand` (124 dp height, 184 dp
  figure width, left-anchored gear photo + right dot-matrix stage, spotlight, and floor hairline) with
  `ProgramHeroArtTest`, added the conditioning plate to `TimerCard` in `PresetsScreen.kt`, and added the mobility
  plate header card in `MobilityScreen.kt`.

**4. Sculpted Compose diagrams: MuscleBodyMap, BarbellDiagram, and KettlebellRack** (done) · M
- **`MuscleBodyMap`** (`lift/lift-ui/src/ui/MuscleBodyMap.kt`):
  - Replace flat alpha fills with cached directional studio gradients aligned to `BodyShading.kt`'s key-light
    vector, subtle inner rim highlight on primary muscles, clearer front/back contour separation, and a
    reduced-motion-aware fade-in when the card enters.
- **`BarbellDiagram`** (`lift/lift-ui/src/ui/BarbellDiagram.kt`):
  - Add cylindrical vertical lighting gradients across the bar shaft, sleeves, collars, and competition plates,
    subtle knurling hatch marks on the shaft, and smooth spring slide-in/out when plates change in the load
    picker.
- **`KettlebellRack`** (`lift/lift-ui/src/ui/KettlebellRack.kt`):
  - Upgrade flat silhouettes to cast-iron vertical shading, metallic handle rim highlight, soft floor contact
    shadow under each bell, and spring scale animation when toggling owned bells in Set up / Gear.
- Keep every `Path` and `Brush` built in `drawWithCache` keyed only on size and palette.
- Done when:
  - `15_exercise.png` "Works" muscle map matches the studio-lit quality of the exercise figure above it.
  - `@PreviewFormFactors` renders cleanly in light and dark modes for all three components.
  - Existing `lift-ui` and `lift-today` tests pass with zero new detekt or lint suppressions.
- As built: all three draw from `drawWithCache` (paths and brushes once a size, palette and input; `Canvas` gone).
  core's `STUDIO_LIGHT_X` / `STUDIO_LIGHT_Y` are public so Lift's diagrams share the figure's key light.
  `MuscleBodyMap`: the silhouette and every region graded along it (`litAcross`), a clipped inner rim on primary
  muscles, crease paths a side (`MuscleBodyPaths.frontCreases` / `backCreases`: sternum, abs, collarbones,
  kneecaps; spine, shoulder blades, glute folds, knee hollows), and the worked fills fading in over
  `Motion.ENTER_MILLIS` (`rememberReveal`, read in the draw phase). `BarbellDiagram`: `steelBrush` cylinders for
  shaft, sleeves and collars, crossed knurling as one path, a brush a plate size, and `PlateStack`, which keeps the
  inner plates two loads share and springs the rest off and on the sleeve's end. `KettlebellRack`: iron graded
  along the key light, a rim along the handle, a sheen, a shaded band and a flattened radial contact shadow; each
  bell an `AnimatedVisibility` scaling from the floor (`RackBell`). Two new cases in `EquipmentGraphicsTest`, no new
  suppression. Checked in light and dark by `PreviewRenderTest`, not
  on a device.

### Week 2 — Active session stage, animated Welcome, share cards, and showcase

**5. Active EMOM/Density stage, Done ring sheen, and Timeline/Log micro-polish** (done) · S
- **EMOM / Density stage** (`lift/lift-session/src/session/TimedBlockScaffold.kt`, `EmomScreen.kt`,
  `DensityScreen.kt`):
  - Scale up `ExerciseGhost` in portrait so it anchors the space between `ProgressRing` and the primary CTA with
    a faint ground hairline.
  - Add a compact horizontal minute-pip track on EMOM (completed gold ticks, active pulsing tick, upcoming dim
    ticks; collapses past 20 minutes to a clean summary bar) so progress through the block reads at a glance.
- **Done celebration** (`interval/interval-workout/src/workout/WorkoutSummary.kt`):
  - Add a warm radial ambient halo behind the completed gold `ProgressRing` and a one-shot metallic sheen sweep
    (`SHEEN_SKSL`) on entry (skipped under `prefersReducedMotion()`).
- **Waveforms & Week bars** (`interval/interval-ui/src/ui/Timeline.kt`,
  `interval/interval-history/src/history/HistorySummary.kt`):
  - Add subtle top-lit vertical gradient bevels and a crisp hairline baseline to `Timeline` work/rest blocks and
    `HistorySummary`'s weekly stacked bars, plus a reduced-motion-aware spring grow-in when switching to Week.
- Done when:
  - `11_lift_emom.png`, `10_summary.png`, and `12_log_week.png` show the upgraded balance and lighting without
    changing any semantics or hit targets.
  - `EmomScreenTest`, `DensityScreenTest`, `WorkoutSummaryTest`, and `HistoryScreenTest` pass.
- As built: `TimedBlockScaffold`'s figure slot is told when it is on its stage (upright), where `BlockFigure`
  draws the ghost at `LiftSizes.blockFigure` (112 dp; `ExerciseGhost` takes a `size`) on `stageFloor`, a cached
  hairline fading at both ends; sideways it keeps a ghost's 64 dp. A new `track` slot under the top row holds
  `MinutePips` (`MinutePips.kt`): done gold, the minute under way in the phase colour breathing
  (`Motion.BREATH_*`, still under reduced motion), one bar past `MAX_MINUTE_PIPS` (20). The summary's ring has
  `ringHalo` (a cached radial of the done colour coming up with the sweep) and core's new `Modifier.sheenSweep`
  (`Tilt.kt`: `SHEEN_SKSL` drawn `SrcAtop` in an offscreen layer, so the light lies only on the ring's band; one
  pass over `Motion.SHEEN_SWEEP_MILLIS` after the ring closes, a finished workout only, none under reduced
  motion). `Timeline` draws from `drawWithCache`, a top-lit brush a phase and a hairline baseline. The Log's
  week bars are `WeekStrip`'s stacked day bars (`HistoryCalendar.kt`): `topLit`, a lip of light over the stack's
  top fifth and nothing under it, so each kind's colour stays exact (`HistoryScreenTest` reads it), one baseline
  across the strip, and a staggered spring in place of the tween. core's `ProgressBar` and `Bars` are top-lit
  too (`Bars` on a baseline), and the week's kind bars pass `ProgressBar`'s new `growIn`. Checked in light and
  dark by `PreviewRenderTest`; the sheen's pass and the breathing were not watched moving, nor run on a device.

**6. Animated Compose Welcome canvases** (done) · S
- Replace the three static XML panel illustrations in `apps/app/src/welcome/WelcomePages.kt`
  (`illus_welcome_week_ring.xml`, `illus_welcome_intervals.xml`, `illus_welcome_offline_telemetry.xml`) with
  three lightweight animated Compose canvases inside `apps/app/src/welcome/WelcomeIllustrations.kt`:
  1. **Week ring & strip**: the chalk hand sweeps gently onto today as the ring segments settle into place.
  2. **Interval playhead**: a crisp playhead scans smoothly across stepped work/rest blocks, EMOM minute ticks,
     and the time-cap bar, illuminating each segment as it passes.
  3. **Offline telemetry**: a live heart-rate waveform scrolls subtly inside the pine telemetry panel beside the
     on-device privacy mark.
- Pause animations whenever `pagerState.currentPage` is not on that page, and render the clean static keyframe
  immediately under `prefersReducedMotion()`. Remove the three superseded XML drawables once replaced.
- Done when:
  - `WelcomeScreenTest` and `journeys/welcome.xml` pass on `amper-37`.
  - No background animation clock runs on off-screen pager pages or under reduced motion.
- As built: `WelcomeIllustrations.kt` holds the three composables and their clocks, `WelcomeArt.kt` what each
  draws: the drawables' own path data parsed once a size in `drawWithCache` and drawn in the 320 by 180 viewport,
  the three XML files removed. The week's seven segments and blocks settle in a day at a time and the hand turns
  from upright to today (`rememberSettled`, one `Animatable`, once). The playhead crosses on a 7 s turn and
  lights each block and EMOM pip it has reached, the cap filling behind it and its rounds' dots appearing. The
  heart's trace is a function of x (`heartAt`) written each frame into one kept `Path`, sliding one whole
  interval a turn with the work columns under it. The welcome has no pager: `AnimatedContent` composes only the
  page shown and, for the length of the change, the one leaving, which `TabPage`'s `active` holds still; a loop
  is a `rememberInfiniteTransition` composed only while `active` and not under reduced motion (`rememberLoop`),
  so otherwise there is no clock, and the phase reads 0, the drawable's own frame. The app's welcome tests pass;
  `journeys/welcome.xml` was not run on `amper-37`, and the motion was checked as stills only.

**7. ShareCard studio backdrop toggle and cast-iron 3D app icon** (done) · S
- **ShareCard backdrop** (`core/core/src/ui/ShareCard.kt`, `ShareCardParts.kt`):
  - Generate one lightweight tileable/full-bleed dark chalk-slate studio texture via Nano Banana (≤ 50 KB) and
    add a `"Backdrop"` toggle chip in `ShareLayerControls` (`ShareCardConfig.studioBackdrop: Boolean = false`)
    so users can export either the pure telemetry grid or the textured Track & Chalk poster at 1080×1350 PNG.
- **3D App Icon material** (`tools/render_icon_3d.py`):
  - Refine the Blender kettlebell shader with fine procedural cast-iron micro-roughness, warmer side rim light,
    and sharper chamfer speculars on the machined phase arcs.
  - Re-run `uv run --with pillow tools/render_icon_3d.py` to refresh Android adaptive `ic_launcher_foreground_3d.png`
    densities, iOS light/dark/tinted icons, and `interval/interval-settings/composeResources/drawable/app_icon_kettlebell.png`.
- Done when:
  - `ShareCardLogicTest` covers the new `studioBackdrop` config toggle and PNG export stays 1080×1350.
  - `tools/render_icon_3d.py` runs reproducibly and Settings' icon picker card (`Tilt.kt`) displays the updated
    cast-iron bell cleanly.
- As built: one slate photograph from Recraft (`nano_banana_2`, 4:5), kept as
  `core/core/composeResources/drawable/share_backdrop_slate.jpg` at half the card's size (540 by 675, 27 KB, the
  texture soft enough for it). `ShareCardConfig.studioBackdrop` (off by default) has `ShareTelemetryBackdrop` paint
  it across the card under the same grid, brackets and ruler; the Backdrop chip is always in `ShareLayerControls`,
  so the sheet always shows its controls. `ShareCardLogicTest` covers the toggle; the card's size is unchanged
  (`Sizes.shareCard*` in its own density), though no test captures a PNG with the backdrop on. In
  `tools/render_icon_3d.py` the coat lies over cast iron (a coarser second bump and a roughness that wanders
  `CAST_ROUGHNESS_WANDER` either side), the arcs are smoother under a clear coat (`ARC_ROUGHNESS`, `ARC_COAT`) so
  their chamfers catch a hard highlight, and the rim light is warm (`RIM_WARMTH`); both scripts re-run, every
  density, iOS's three icons and Settings' `app_icon_kettlebell.png` refreshed.

--- *Cut line* ---

### Below the cut line (Days 9–10 — External showcase, docs hero video, and storefront)

**8. Framed storefront renders and Recraft B-roll video showcase** (done; the hero loop is drawn locally, not Recraft's) · S
- **Atmospheric B-roll clips (Recraft `image_to_video`)**:
  - Animate `today_art_strength.jpg` (slow chalk dust drifting across the rim-lit bell) and
    `today_art_conditioning.jpg` (dramatic lighting drift over the track stopwatch) into 3–5 s seamless loops.
  - Encode a lightweight muted looping hero clip (`docs/assets/hero.mp4` + poster `docs/hero.png`, ≤ 1.5 MB) for
    the GitHub Pages landing page (`docs/index.md`), respecting `prefers-reduced-motion` in CSS/JS fallback.
  - Keep raw B-roll clips ready in `docs/assets/video/` (or external release folder, excluded from app resources)
    for cutting a 20–30 s App Store / Play Store preview video with live device captures of `RingShader`, the HR
    bezel, and the exercise phase scrubber.
- **Framed storefront mockups** (`tools/render_store_frames.py`):
  - Add a Track & Chalk studio compositing pass (dark slate ground, subtle chalk radial glow, track arc
    hairlines, Barlow Condensed headlines) around the existing Blender phone and tablet renders in
    `docs/assets/store/`.
- Refresh `docs/screenshots/*.png` from the updated UI and verify `mkdocs build --strict`.
- Done when:
  - `docs/assets/store/*` and `docs/screenshots/*` reflect the sprint's visual upgrades.
  - `mkdocs build --strict` passes with zero broken links or warnings.
- As built: all sixteen `docs/screenshots/` were drawn again from the whole app over a seeded week (a throwaway
  `test@jvm` capture, deleted after). `render_store_frames.py` now writes its transparent renders to
  `build/store_frames/`, and a new `tools/compose_store_frames.py` (Pillow) sets each on the slate ground under a
  chalk glow, with the track's lanes as hairline arcs and a Barlow Condensed headline, into `docs/assets/store/`.
  The landing page's hero is a `<video>` over its poster (`docs/assets/hero.mp4`, 226 KB, six seconds), started
  by the page only where motion isn't reduced. **The hero clip is not Recraft's**: `image_to_video` (Seedance,
  four seconds, first frame as last) was called for `docs/hero.png` and both Today plates, 308 credits in all, but
  every call outlived the connector and returned no URL. The plates' clips were downloaded from the account by
  hand and are in `docs/assets/video/`, their letterbox cut off (1034 by 256): `strength_chalk_dust.mp4` and two
  takes of the conditioning plate, `conditioning_light_drift.mp4` (the light crosses, the hand holds) and
  `conditioning_light_drift_take2.mp4` (the hand jumps). The hero's clip came after, `hero_chalk_dust.mp4`
  (1358 by 678): it is framed tighter than the still, the bell cut off at the right edge, and drifts, so it is
  kept as B-roll and the loop shipped is drawn by `tools/render_hero_loop.py`: chalk motes adrift over the still and its light breathing, seamless by
  construction.

## Explicitly not this sprint

- **Bundled exercise videos inside the app.** Shipping MP4 clips for 134 exercises would bloat binary size and
  sacrifice 120 fps scrubbing, light/dark theming, and offline speed; `ExerciseDemoCanvas` stays procedural.
- **Room or export schema changes.** Zero database migrations and zero `ExportBundle.SCHEMA` bumps.
- **Tagging a release.** Releases happen only on explicit user request (`docs/release.md`).
- **Unscheduled product and performance items.** Everything else waiting for a sprint remains in
  [backlog.md](../backlog.md).

## Suggested order and calendar

| Day | Tickets |
|---|---|
| 1 | 1 seamless Today plates & horizontal scrim; start 2 Recraft SVG icon set |
| 2 | finish 2 `LiftIcons` + Library pose thumbnails |
| 3 | 3 Train tab editorial plates & `ProgramHeroBand` rebalance |
| 4–5 | 4 volumetric `MuscleBodyMap`, `BarbellDiagram`, `KettlebellRack` |
| 6 | 5 active EMOM/Density stage, Done sheen, Timeline/Log bevel polish |
| 7 | 6 animated Compose Welcome canvases |
| 8 | 7 ShareCard studio backdrop toggle + Blender cast-iron 3D app icon |
| 9 | 8 Recraft `image_to_video` docs hero + framed storefront mockups |
| 10 | Refresh `docs/screenshots/`, full `./kotlin build`, `mkdocs build --strict`, device check on `amper-37` |

The order follows dependencies and risk:
- **1 → 3** establishes the seamless Track & Chalk plate & scrim convention on Today before extending it to Train.
- **2** lands early so every subsequent screenshot (`14_library.png`, `03_train_strength.png`) uses the complete
  icon family.
- **4 → 5 → 6** tackles all Compose Canvas/shader upgrades together while caching & reduced-motion patterns are
  fresh.
- **8** sits last (below the cut line) so store renders and docs screenshots capture the final upgraded UI once.

## Risks

- **Raster asset bloat in APK/IPA.** Adding too many high-res JPEGs or PNGs inflates install size.
  - Mitigation: Cap header plates at ≤ 60 KB each (800–1024 px wide, quality ~82 JPEG/WebP), reuse one shared
    slate texture on `ShareCard`, and never put video files inside `composeResources/`.
- **Style drift across AI-generated plates and icons.** Generated art can subtly shift color temperature or
  stroke weight away from Track & Chalk.
  - Mitigation: Anchor every Nano Banana / Recraft prompt to the exact palette (`#0E1714` pine ground, `#E5A910`
    gold, `#F0583A` clay, `#F7F3E9` chalk) and validate side-by-side against `today_art_strength.jpg` and
    `ic_equip_kettlebell.xml` before committing.
- **Frame drops or jank from new gradients/animations.** Per-frame `Brush` creation or always-running animations
  hurt scroll and battery life.
  - Mitigation: Build every gradient and `Path` inside `drawWithCache`, gate all infinite animations on visible
    page state + `prefersReducedMotion()`, and spot-check frames on `amper-37`.
- **Light-mode and large-text regressions.** Dark studio art can clash on parchment light surfaces or crowd tall
  type.
  - Mitigation: Keep `isLargeText()` collapse on all hero plates and library thumbnails, keep crisp hairline
    borders on light-mode plates, and inspect `@PreviewFormFactors` in both themes on every ticket.

## Verification of the sprint as a whole

1. `./kotlin check lint detekt`, `./kotlin test -p jvm -p android`, `./kotlin build`,
   `python3 tools/check_module_rules.py`, and `python3 tools/check_ios_shards.py` are green on `main`.
2. Visual spot-check on `amper-37` (dark + light theme, normal + large text, reduced motion on/off) covering
   `journeys/today.xml`, `journeys/welcome.xml`, `journeys/exercise-library.xml`, `journeys/lift-emom-screen-off.xml`,
   and `journeys/settings.xml`.
3. Every `Equipment` and non-`Other` `Pattern` renders a matched monochrome icon; zero seamed hero plates remain.
4. `ShareCard` exports clean 1080×1350 PNGs in both telemetry and studio-backdrop modes.
5. `CHANGELOG.md` under `## [0.6.0] — Unreleased` records the user-visible upgrades, and `mkdocs build --strict`
   passes with refreshed screenshots and storefront art.

### As run, 2026-11-30

- 1 is green on `main` at `823c406d`: `./kotlin check lint detekt`, `./kotlin test -p jvm -p android`, the full
  `./kotlin build` (iOS linked), `check_module_rules.py`, `check_ios_shards.py` and `check_versions.py`. This is the
  first `-p android` run of the sprint; tickets 5 and 7 had left it out.
- 2: the debug build was looked at on `amper-37` over the data it held (a program followed, a free session open):
  Today, Train's three pillars, the exercise library and an exercise's page (the icons on all five chips, a still
  a row, the lit muscle map), Settings with the cast-iron icon card, the same in the light theme, Today and Train
  at a font scale of 2 (every plate left out), and Conditioning on the tablet. Nothing seamed, clipped or unlit.
  Then, with the app's data cleared, `journeys/welcome.xml` and `journeys/today.xml` were walked whole and pass:
  the welcome's three drawings move (the playhead lighting what it has reached, the heart's trace running) and
  hold through a turn of the phone. On the way an EMOM's stage was seen running (the minute pips, the larger ghost
  on its floor line), a finished flow's summary with its halo and the sheen crossing the ring, and the share card
  with Backdrop on. The notification prompt was declined each time. **Not checked on a device**:
  `journeys/exercise-library.xml`, `lift-emom-screen-off.xml` and `settings.xml` as journeys, reduced motion, and
  the share card's exported PNG.
- (Both journey files were brought in step after this run.) The journeys' words had drifted from the app, the app being right each time: Set up asks "What do you train
  with?" before the bells; a summary's button is "Close", not "Done"; with a session already done today the
  coach's line over the program's day is "One more today." and putting that day off leaves the day "done", not a
  rest day (the journey's "Not today" step holds only on a day with nothing done); and 5 minutes lists Hangboard
  (5:20) over Tabata.
- 3 and 5 hold (`LiftIconsTest`; the changelog's lines; `mkdocs build --strict` passed with ticket 8). 4's export
  with the backdrop on is covered by `ShareCardLogicTest`, with no PNG captured.
- Seen in passing, none of it this sprint's: at a font scale of 2 Train's pillar picker cuts its names short
  ("Stren…", "Condi…"); Strength's card wraps "Resume session" onto two lines beside "Start day 1"; a free
  session left open for days reads its time as minutes ("12085:14"); and Today offers "Resume session" under the
  program's day while the session open is a free one. From the journeys: on a day done with nothing more due,
  "Done for today" and "Nothing more due" wear the same plate one over the other; and the notification prompt
  comes up again at the next workout's start after it is declined.
