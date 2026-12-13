# Implementation Plan: Tester Feedback Round 1

**Spec**: `specs/003-tester-feedback/spec.md`

## Technical Context

Same stack as 001 (Kotlin, Views for the overlay, Compose for the main screen, minSdk 26). No new
libraries, no image files.

## Constitution Check

- Spec before code: this spec. Free assets only: all new art is code-drawn vector paths
  (`overlay/WeaponArt.kt`), new sounds are synthesized (`SoundSynth`). Screen stays intact: hiding
  makes the overlay window fully transparent and untouchable (Android 12+ lets touches pass through
  an overlay whose window alpha is 0). Light on battery: nothing animates while hidden. Testable
  core: termite kill checks and sounds live in `core` with unit tests. Offline: unchanged.

## Design

- `core/WeaponId`: add `WATER_GUN(CONTINUOUS, 30 ms, loop)`.
- `core/sim/Termites.kt`: drop lifetime and dig-in; add `hitAll(list, x, y, r)` and
  `hitSegment(list, x0, y0, x1, y1, r)` returning the indexes hit (highest first, safe to remove).
- `core/combo/` removed with its tests.
- `core/audio/SoundSynth`: add `WATER_LOOP` (filtered noise hiss with gurgle) and `FIZZ`.
- `core/sim/Particles`: add `WATER` droplets (gravity, no bounce).
- `overlay/WeaponArt.kt`: colour drawings for each weapon plus a storm cloud, rendered once into
  bitmaps (held size and icon size) and drawn with a matrix. Held tools have their tip at the
  origin, pointing along +x.
- `overlay/SmashView.kt`: hammer swings (`Swing` list, impact at 70 ms), held tool drawing with
  recoil and jitter, lightning cloud, water gun, termite kill calls, hidden mode
  (`setHidden(Boolean)` stops loops and pauses the frame loop).
- `overlay/WeaponBar.kt`: colour pictures, 9 weapon slots, Hide in the utility row.
- `service/WreckService.kt`: `hide()` / `show()` switch window flags and alpha and add or remove the
  round button window (`overlay/RestoreBubble.kt`).
- Main screen: weapon grid uses the colour pictures.
