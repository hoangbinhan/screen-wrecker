# Tasks: Smash Overlay v1

**Input**: Design documents from `specs/001-smash-overlay/`

## Phase 1: Setup

- [x] T001 Gradle project skeleton (`settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, wrapper) and `app/build.gradle.kts`
- [x] T002 `AndroidManifest.xml`: overlay, foreground service (specialUse), notification, vibrate permissions; no INTERNET
- [x] T003 [P] Code-drawn launcher icon (adaptive vector) and notification icon
- [x] T004 [P] `ASSETS_LICENSES.md` started

## Phase 2: Foundational (core, unit tested)

- [x] T005 [P] `core/geometry/Geometry.kt` (random helpers, polyline helpers)
- [x] T006 [P] `core/geometry/CrackGenerator.kt` + tests
- [x] T007 [P] `core/geometry/LightningGenerator.kt` + tests
- [x] T008 [P] `core/geometry/Shapes.kt` (saw cut, bite, splat) + tests
- [x] T009 [P] `core/Weapon.kt` catalog + `FireGate` (interval limiter) + tests
- [x] T010 [P] `core/combo/ComboTracker.kt` + tests
- [x] T011 [P] `core/audio/SoundSynth.kt` + `WavWriter.kt` + tests
- [x] T012 [P] `core/sim/Termites.kt` (TermiteBrain wander math) and `core/sim/Particles.kt` + tests

## Phase 3: User Story 1 - Hammer on the home screen (P1) 🎯 MVP

- [x] T013 `settings/WreckPrefs.kt`
- [x] T014 `service/WreckService.kt`: foreground notification with Stop, add/remove overlay
- [x] T015 `overlay/SmashView.kt`: damage bitmap, touch routing, idle-aware render loop
- [x] T016 `overlay/MarkPainter.kt`: crack + dent painting
- [x] T017 Particles drawn by `overlay/EffectsRenderer.kt` (simulation in `core/sim/Particles.kt`)
- [x] T018 `audio/SoundBank.kt`, `haptics/Haptics.kt`
- [x] T019 `MainActivity.kt`: permission explanation, Start → home, Xiaomi hint

## Phase 4: User Story 2 - Arsenal (P1)

- [x] T020 `overlay/WeaponBar.kt` + `WeaponIcons.kt`
- [x] T021 Machine gun: holes, flash, shells
- [x] T022 Flamethrower: flames + scorch
- [x] T023 Bomb agent: fuse, explosion, shake
- [x] T024 Lightning: bolt flash + burn
- [x] T025 Laser: glowing melt line cooling
- [x] T026 Chainsaw: torn cut + sparks
- [x] T027 Termites: swarm, bites, squash

## Phase 5: User Story 3 - Clean + combo (P2)

- [x] T028 Clean fade, combo popup text, total hits counter

## Phase 6: User Story 4 - Settings (P3)

- [x] T029 Sound/vibration toggles on main screen; bar top/bottom move persisted

## Phase 7: Polish

- [x] T030 English + Vietnamese strings
- [x] T031 README with install/test steps
- [x] T032 Finish `ASSETS_LICENSES.md`
