# Implementation Plan: 007 Fire and Food Chain

## Technical Context

Same stack as 006 (Kotlin, Android View overlay, Canvas drawing, SoundPool with synthesized WAVs).
No new dependencies, no new permissions, no network.

## Design

- **Crater (US1)**: `Shapes.jaggedHole` builds a spiky outline (pure, testable). `MarkPainter.crater`
  takes the rng and paints soot puffs, a crushed-glass ring (short radial cracks, broken ring
  pieces), the jagged hole, an inner pit offset down-right, lit shard edges and glass chips.
- **Claw (US2)**: `WeaponArt.claw()` redrawn as a tabby cat paw. Same design bounds convention
  (claw tips near the origin, arm along -x).
- **Paint (US3)**: `SmashView.firePaintball` picks `nextPaintColor()` per shot.
- **Fire (US4)**: `core/sim/FireField` is a grid of cells about 12 dp across with heat, age and a
  cooldown. `ignite(x, y, r)` sets cells to heat 1; `step(dt)` spreads to random neighbours with a
  chance per second scaled by heat, child heat = parent heat * 0.78..0.9, cells under 0.3 heat do
  not spread, burning cells last 0.9..1.8 s, burnt cells cool down 2.5 s before they can burn
  again, at most 320 cells burn at once. Events report cells that ignite and cells that go out.
  SmashView spawns FLAME/SMOKE particles from random burning cells, draws a cached soft glow sprite
  per cell, bakes a light scorch per ignite and a char blot per burn-out, kills bugs, shortens
  bomb fuses, scares birds. Water and freeze call `extinguish(x, y, r)`. A crackle loop plays
  while fire burns.
- **Birds (US5.1)**: `core/sim/Birds` holds a `Bird` state machine (ARRIVE, HUNT, PECK, LEAVE) with
  steering, flap phase and timers; it picks targets from a list of points passed in (termites).
  SmashView feeds it termite positions, handles EAT/PECK/POOP events, draws birds with
  `CreatureArt.drawBird` (code-drawn sparrow, wings by flap phase).
- **Monster (US5.2)**: `Chomp` objects with an age; `CreatureArt.drawJaws` draws upper and lower
  jaws with teeth opening then snapping; on snap `Shapes.biteOut` makes a scalloped bite outline
  baked with `MarkPainter.chomp`, eats bugs and birds in range.
- **Acid (US5.3)**: `core/sim/AcidDrops`: drops with x, y, speed, wobble phase, remaining run;
  step returns segments to bake. `MarkPainter.acidTrail` etches each segment; BUBBLE particles.
- **Black hole (US5.4)**: `core/sim/Vortex` with strength growing while held; `pull()` moves points
  toward the centre with a swirl; items inside the event horizon are swallowed. Release returns
  the final strength; SmashView bakes `MarkPainter.swirl` (spiral cracks + dark pinch).
- **Sounds**: new Sfx appended after POP: CRACKLE (fire loop), CHIRP, PECK, CHOMP, ACID_LOOP,
  VORTEX_LOOP, COLLAPSE.
- **Bar**: four new tiles, colours and strings (values/, values-vi/).

## Testing

JVM tests for FireField (spread, decay to zero, cap, extinguish), Birds (hunt reaches target,
leaves), AcidDrops (stops), Vortex (pull and swallow), jaggedHole/biteOut (vertex counts and
radii). CoreTests weapon count becomes 19. Art previews in CI are checked by eye.
