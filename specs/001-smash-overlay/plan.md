# Implementation Plan: Smash Overlay v1

**Branch**: `001-smash-overlay` (on `master`) | **Date**: 2026-12-13 | **Spec**: [spec.md](./spec.md)

## Summary

A Kotlin Android app. The main screen (Jetpack Compose) handles permissions and settings and starts
`WreckService`, a foreground service that adds one full-screen `TYPE_APPLICATION_OVERLAY` window
holding `SmashView`. `SmashView` owns a damage bitmap (permanent marks), lists of particles and
agents (animated), and the weapon bar (drawn and hit-tested in the same view, so it is always on top
and needs no second window). All geometry, weapon rules and sound synthesis live in a framework-free
`core` package with JVM unit tests. Sounds are synthesized as WAV files at first launch and played
through `SoundPool`.

## Technical Context

**Language/Version**: Kotlin 2.2 (AGP 9 built-in Kotlin), Java 11 bytecode

**Primary Dependencies**: AndroidX core-ktx, activity-compose, Compose BOM + Material 3 (same
versions as the owner's Snow Screen app). No third-party libraries.

**Storage**: SharedPreferences (sound, vibration, bar position, total hits); generated WAVs in
`cacheDir/sfx`.

**Testing**: JUnit 4 JVM unit tests for `core/*`; GitHub Actions runs them on every push (spec 002).

**Target Platform**: Android 7.0+ (minSdk 24), compile/target SDK 37.

**Project Type**: mobile-app (single `:app` module)

**Performance Goals**: 60 fps while animating; zero frames while idle.

**Constraints**: offline, no INTERNET permission, ≤ ~12 MB extra memory (one ARGB bitmap at screen
size), only code-generated or CC0 assets.

**Scale/Scope**: 8 weapons, 2 languages, 1 main screen, 1 overlay.

## Constitution Check

| Principle | Status |
|-----------|--------|
| I. Spec before code | This folder; spec 002 covers the CI build |
| II. Free assets only | All icons are vector paths/Canvas drawing in code; all sounds synthesized by `core/audio/SoundSynth.kt`; logged in `ASSETS_LICENSES.md` |
| III. Screen stays intact | Overlay only; no MediaProjection |
| IV. Light on battery | Choreographer loop runs only while particles/agents/flash/fade exist |
| V. Testable core | `core/` has no `android.*` imports; covered by unit tests |
| VI. Offline | No INTERNET permission |

## Project Structure

### Documentation (this feature)

```text
specs/001-smash-overlay/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── checklists/requirements.md
└── tasks.md
```

### Source Code

```text
app/src/main/java/com/hoangbinhan/screenwrecker/
├── MainActivity.kt            # Compose main screen, permission flow, Start
├── ui/                        # Theme, weapon icon composables
├── service/WreckService.kt    # Foreground service + overlay window
├── overlay/
│   ├── SmashView.kt           # Touch, render loop, damage bitmap
│   ├── WeaponBar.kt           # Bar layout, hit-testing, drawing
│   ├── WeaponIcons.kt         # Code-drawn icons (Canvas paths)
│   ├── MarkPainter.kt         # Bakes core marks into the bitmap
│   └── effects/               # Particles + agents rendering
├── audio/SoundBank.kt         # Writes synthesized WAVs, SoundPool playback
├── haptics/Haptics.kt         # Vibration patterns
├── settings/WreckPrefs.kt     # SharedPreferences wrapper
└── core/                      # Pure Kotlin (unit tested)
    ├── Weapon.kt              # Catalog + rules
    ├── geometry/              # Cracks, lightning, cuts, bites, rng
    ├── combo/ComboTracker.kt
    ├── sim/                   # Particle & termite simulation math
    └── audio/                 # SoundSynth + WavWriter
app/src/test/java/com/hoangbinhan/screenwrecker/core/  # JVM tests
```

**Structure Decision**: single `:app` module; the `core` package boundary (no `android.*`) gives
testability without a second Gradle module.

## Complexity Tracking

None.
