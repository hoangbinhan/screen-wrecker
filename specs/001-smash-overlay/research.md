# Research: Smash Overlay v1

## R1. How to draw on top of the home screen
- **Decision**: `WindowManager.addView` with `TYPE_APPLICATION_OVERLAY` (API 26+, `TYPE_PHONE` below),
  `FLAG_NOT_FOCUSABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_HARDWARE_ACCELERATED`, `MATCH_PARENT`,
  `PixelFormat.TRANSLUCENT`, display cutout mode `SHORT_EDGES`, owned by a foreground service.
- **Rationale**: Same proven approach as the owner's Snow Screen app. Not focusable, so Home/Back
  gestures and the notification shade keep working; touchable, so taps hit our view.
- **Alternatives**: Screenshot + full-screen activity (needs MediaProjection consent, fakes the home
  screen, rejected by the owner's "no fake room" rule). Accessibility overlay (heavy policy risk on
  Google Play).

## R2. Foreground service type
- **Decision**: `foregroundServiceType="specialUse"` with
  `PROPERTY_SPECIAL_USE_FGS_SUBTYPE = "User-started full-screen visual effect overlay"`.
- **Rationale**: Android 14 requires a type; none of the predefined ones fit an overlay toy. Snow
  Screen ships the same type on Play.

## R3. Rendering
- **Decision**: One custom `View`. Permanent marks are painted once into a screen-sized ARGB bitmap;
  each frame draws that bitmap + live particles/agents + the bar. Frames are driven by
  `postInvalidateOnAnimation` only while something is alive.
- **Rationale**: History never redraws, so cost per frame is flat no matter how much damage exists.
- **Alternatives**: SurfaceView (no transparency blending with the launcher on all devices);
  OpenGL (overkill for 2D strokes).

## R4. Assets without copyright risk
- **Decision**: Every visual is drawn from code (Paths, gradients, procedural noise). Every sound is
  synthesized in Kotlin (oscillators, filtered noise, envelopes) and written to WAV at first launch.
- **Rationale**: Zero licensing exposure, tiny APK, deterministic output testable on JVM.
- **Alternatives**: CC0 packs (Kenney, freesound CC0). Fine legally, but each file needs provenance
  tracking; not needed for v1.

## R5. Sound playback
- **Decision**: `SoundPool` (max 12 streams, `USAGE_GAME`). Loop sounds (flame, laser, chainsaw)
  play with `loop = -1` and stop on finger up.
- **Rationale**: Low latency for short effects; supports looping.

## R6. Haptics
- **Decision**: `VibrationEffect.createOneShot` / `createWaveform` with amplitudes on API 26+,
  legacy `vibrate(ms)` below. `VIBRATE` is a normal permission.

## R7. Going home after Start
- **Decision**: Start the service, then launch `Intent.ACTION_MAIN` + `CATEGORY_HOME` with
  `FLAG_ACTIVITY_NEW_TASK`.
- **Rationale**: Lands on the user's real launcher regardless of brand.

## R8. Xiaomi
- **Decision**: Detect `Build.MANUFACTURER` in {xiaomi, redmi, poco}; show a hint card with a button
  that opens `miui.intent.action.APP_PERM_EDITOR` (fallback: app details settings).
