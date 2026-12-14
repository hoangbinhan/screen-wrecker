# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

Gradle wrapper, Android app module `:app`. JDK 17+ locally; CI uses Java 21.

- Unit tests (JVM, Robolectric): `./gradlew testDebugUnitTest`
- Single test class: `./gradlew :app:testDebugUnitTest --tests "com.screenwrecker.app.core.CoreTests"`
- Single test method: `./gradlew :app:testDebugUnitTest --tests "com.screenwrecker.app.core.CoreTests.<methodName>"`
- Debug APK: `./gradlew assembleDebug` (output in `app/build/outputs/apk/debug/`)
- Compile only (fast check): `./gradlew :app:compileDebugKotlin`
- CI runs `./gradlew --no-configuration-cache testDebugUnitTest` and `assembleDebug`. Use the same flag if the local configuration cache causes errors.
- No lint or ktlint task is configured in the repo.
- The first test run needs network access to fetch Robolectric; `--offline` fails until dependencies are cached.

Test side-effects worth knowing: `ArtPreviewTest` writes PNGs to `app/build/art-preview/`, and `StoreGraphicsTest` writes Play Store images to `app/build/store/`. CI prints both from the build log, so check there when you change art.

## Architecture

Screen Wrecker is an offline Android toy: a full-screen transparent overlay drawn on top of the user's home screen, where weapons leave cartoon damage. The real screen is never modified.

**Two layers, kept apart on purpose.** `core/` (`com.screenwrecker.app.core.*`) is plain Kotlin with no Android types: weapon rules (`Weapon.kt`: `WeaponId`, `FireMode`, `FireGate`, `Limits`), geometry and shape generators (`core/geometry`), particle/drop/termite simulation (`core/sim`), and sound synthesis (`core/audio`). Everything there is JVM-testable, and `CoreTests` covers it (the `overlay/*Test` files render art and store graphics). The Android layer adapts that core to Canvas, SoundPool, Vibrator and WindowManager. Keep new game logic in `core/`, not in the Android classes.

**Runtime flow.** `MainActivity` (Compose) is the settings and start screen. It asks for overlay permission and notifications, then starts `service/WreckService`, a foreground service with `specialUse` type. `WreckService` adds a `SmashView` to `WindowManager` as a `TYPE_APPLICATION_OVERLAY` window. It also owns the notification (Stop action), a `RestoreBubble` shown while the layer is hidden, and the `SoundBank` and `Haptics` instances. Stopping the service removes every window and trace.

**Rendering (`overlay/SmashView.kt`).** The main custom view has three parts:
- A damage bitmap. Permanent marks (cracks, holes, scorches) are baked into it once through `MarkPainter`, so frames never redraw history.
- Live effects that are drawn each frame: `EffectsRenderer` (bombs, bolts, flyers, shockwaves, glows) and the particle system.
- The weapon in the hand (`WeaponArt` draws the weapon art, `WeaponIcons` the bar icons) and `WeaponBar` on top.

The render loop runs only while something is animating and goes idle otherwise. Hiding the layer stops time and draws nothing.

**Input.** Each weapon is either `FireMode.TAP` (one action per finger-down) or `CONTINUOUS` (acts while the finger is down, rate-limited by `FireGate` with the interval on `WeaponId`). `SmashView` maps touches to these modes.

**Settings.** `settings/WreckPrefs.kt` stores the sound and vibration toggles, bar position, selected weapon and the lifetime hit total (`totalHits`) shown on the main screen.

**Resources.** UI strings ship in English (`values/`) and Vietnamese (`values-vi/`). Add new user-visible text to both.

## Project rules that shape code

Full rules are in `.specify/memory/constitution.md`. The ones that matter day to day:

- **Spec before code.** Each change has a folder `specs/NNN-short-name/` with `spec.md`, `plan.md` and `tasks.md`, and code comments cite the spec and FR numbers (e.g. "spec 003 US1"). The `.claude/skills/speckit-*` skills drive this workflow. Work lands directly on `master`.
- **No copyrighted assets.** All art and audio is generated in code. Any imported image, sound or font must be CC0/public domain and listed in `ASSETS_LICENSES.md` in the same commit. Never use the name of any other game in the app, its store listing or its code.
- **Offline.** No INTERNET permission, no analytics, no accounts. Do not add network dependencies.
- **Battery.** Keep the render loop idle when nothing animates. Bake permanent damage rather than redrawing it.

## Package rename

The package and `applicationId` are `com.screenwrecker.app` (`app/build.gradle.kts`). Older specs and `ASSETS_LICENSES.md` were updated to match. Only `app/release/` (untracked build output) may still contain the old `com.hoangbinhan.screenwrecker` name.
