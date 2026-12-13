# Tasks: Smash Overlay v1

**Input**: Design documents from `specs/001-smash-overlay/`

## Phase 1: Setup

- [ ] T001 Gradle project skeleton (`settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, wrapper) and `app/build.gradle.kts`
- [ ] T002 `AndroidManifest.xml`: overlay, foreground service (specialUse), notification, vibrate permissions; no INTERNET
- [ ] T003 [P] Code-drawn launcher icon (adaptive vector) and notification icon
- [ ] T004 [P] `ASSETS_LICENSES.md` started

## Phase 2: Foundational (core, unit tested)

- [ ] T005 [P] `core/geometry/Rng.kt`, `Pt`, polyline helpers
- [ ] T006 [P] `core/geometry/CrackGenerator.kt` + tests
- [ ] T007 [P] `core/geometry/LightningGenerator.kt` + tests
- [ ] T008 [P] `core/geometry/Shapes.kt` (saw cut, bite, splat) + tests
- [ ] T009 [P] `core/Weapon.kt` catalog + `FireGate` (interval limiter) + tests
- [ ] T010 [P] `core/combo/ComboTracker.kt` + tests
- [ ] T011 [P] `core/audio/SoundSynth.kt` + `WavWriter.kt` + tests
- [ ] T012 [P] `core/sim/TermiteBrain.kt` (wander math) + tests

## Phase 3: User Story 1 - Hammer on the home screen (P1) 🎯 MVP

- [ ] T013 `settings/WreckPrefs.kt`
- [ ] T014 `service/WreckService.kt`: foreground notification with Stop, add/remove overlay
- [ ] T015 `overlay/SmashView.kt`: damage bitmap, touch routing, idle-aware render loop
- [ ] T016 `overlay/MarkPainter.kt`: crack + dent painting
- [ ] T017 `overlay/effects/Particles.kt`: dust
- [ ] T018 `audio/SoundBank.kt`, `haptics/Haptics.kt`
- [ ] T019 `MainActivity.kt`: permission explanation, Start → home, Xiaomi hint

## Phase 4: User Story 2 - Arsenal (P1)

- [ ] T020 `overlay/WeaponBar.kt` + `WeaponIcons.kt`
- [ ] T021 Machine gun: holes, flash, shells
- [ ] T022 Flamethrower: flames + scorch
- [ ] T023 Bomb agent: fuse, explosion, shake
- [ ] T024 Lightning: bolt flash + burn
- [ ] T025 Laser: glowing melt line cooling
- [ ] T026 Chainsaw: torn cut + sparks
- [ ] T027 Termites: swarm, bites, squash

## Phase 5: User Story 3 - Clean + combo (P2)

- [ ] T028 Clean fade, combo popup text, total hits counter

## Phase 6: User Story 4 - Settings (P3)

- [ ] T029 Sound/vibration toggles on main screen; bar top/bottom move persisted

## Phase 7: Polish

- [ ] T030 English + Vietnamese strings
- [ ] T031 README with install/test steps
- [ ] T032 Finish `ASSETS_LICENSES.md`
