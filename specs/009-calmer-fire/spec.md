# Spec 009: Calmer fire, flamethrower only, no monster or acid

**Status**: Implemented · **Date**: 2026-12-19 · **Input**: Hoang tested v6 (1.1) and asked (Vietnamese, translated):
1. Tone down the spreading fire effect; right now it spreads too much.
2. Bomb explosions do not need the spreading fire effect.
3. The rocket launcher does not need spreading fire either.
4. Follow-up: "Spreading fire is only for the flamethrower. The other weapons don't need it."
5. Follow-up: remove the weapons "monster, acid".

## Requirements

- **FR-001**: A short flamethrower spray makes a smaller fire than in spec 007: it creeps out about
  40 to 60 dp past the flame (was about 100 dp), with roughly a third as many cells alight at once,
  and burns out in about 3 s (was about 5 s). At most 180 cells burn at once (was 320).
- **FR-002**: Only the flamethrower starts spreading fire. Bombs, the rocket launcher, the meteor
  and lightning no longer set the glass alight; they keep their scorch marks, glow, sparks and flash.
- **FR-003**: Everything else about fire from spec 007 stays: it crackles, leaves embers and scorch,
  dies out by itself, water and the freeze ray put it out, it kills termites, scares birds and
  lights the fuse of a bomb it reaches.

- **FR-004**: The Monster and Acid weapons are removed: from the bar, the code (weapon list, drawing,
  simulation, sounds, marks), the strings, the tests, the README and the Play Store pictures and
  copy. The arsenal is 17 weapons.

## Measured (Python port of FireField.step, 8 seeds, 0.3 s spray)

| | reach past centre | peak cells | lasts |
| --- | --- | --- | --- |
| spec 007 | 113 to 150 dp | 48 to 88 | about 5 s |
| spec 009 | 49 to 80 dp | 23 to 31 | about 3 s |
