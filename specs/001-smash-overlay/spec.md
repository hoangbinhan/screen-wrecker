# Feature Specification: Smash Overlay v1

**Feature Branch**: `001-smash-overlay` (work lands on `master`)

**Created**: 2026-12-13

**Status**: Approved for implementation

**Input**: Owner description (Vietnamese, summarized): "A stress-relief app for Android. Press Start,
the app goes to the home screen, and the user smashes their real home screen directly (hammer, gun,
fire, bugs...). Exiting leaves the screen intact. No picking photos, no fake room. Inspired by the
legendary Windows XP desktop-smashing game. First run asks for the overlay permission. Pick a weapon
on a floating bar, tap to smash; every tap has an image, a sound and a vibration. An Exit button (or
Stop in the notification) removes the overlay. App name: Screen Wrecker. Be creative with gameplay
and items. Never use copyrighted assets."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Smash the home screen with a hammer (Priority: P1)

The user opens Screen Wrecker, presses **Start**, lands on their own home screen and taps it. Every
tap leaves a cracked-glass impact with dust, a heavy thud, and a short strong vibration. Pressing the
**Exit** button removes every crack and the home screen is exactly as before.

**Why this priority**: This is the whole promise of the app. With only this story the app is
already a working stress-relief toy.

**Independent Test**: Install, grant the overlay permission, press Start, tap the home screen 10
times, press Exit. Cracks appear on each tap with sound and vibration; after Exit the launcher works
normally and nothing remains.

**Acceptance Scenarios**:

1. **Given** the overlay permission is missing, **When** the user presses Start, **Then** the app
   explains why the permission is needed and opens the system "Display over other apps" screen for
   Screen Wrecker.
2. **Given** the permission is granted, **When** the user presses Start, **Then** the app goes to
   the home screen within 1 second and a transparent smash layer covers it, with the weapon bar
   visible.
3. **Given** the smash layer is active and the hammer selected, **When** the user taps anywhere
   outside the weapon bar, **Then** a crack pattern appears at the tap point, a thud plays and the
   phone vibrates.
4. **Given** the smash layer is active, **When** the user presses Exit on the bar or Stop in the
   notification, **Then** the layer and the notification disappear and the home screen is usable.

---

### User Story 2 - Choose from a creative arsenal (Priority: P1)

The floating bar offers eight weapons, each with its own look, sound and feel:

| Weapon | Gesture | What happens |
|--------|---------|--------------|
| Sledgehammer | tap | Radial glass cracks, dent, dust puff, thud |
| Machine gun | hold / drag | Rapid bullet holes with small cracks, muzzle flash, brass shells that fall and bounce |
| Flamethrower | drag | Rising flames that leave black scorch marks, crackling loop |
| Bomb | tap | Bomb with a lit fuse ticks for 1.5 s, then explodes: flash, shockwave, flying debris, big scorch and cracks, screen shake |
| Lightning | tap | Branching bolt from the top edge to the finger, white flash, burn mark |
| Laser | drag | Glowing red beam that melts a glowing cut which cools to dark slag, humming loop |
| Chainsaw | drag | Ragged torn cut with sparks, engine loop, continuous rumble |
| Termites | tap | A small swarm crawls around chewing holes in the screen; tapping a termite squashes it |

**Why this priority**: Variety is what keeps a stress toy fun beyond the first minute.

**Independent Test**: Select each weapon in turn and use its gesture; each produces its distinct
visuals, sound and vibration.

**Acceptance Scenarios**:

1. **Given** the bar is visible, **When** the user taps a weapon icon, **Then** that weapon becomes
   selected and highlighted, and the next touch uses it.
2. **Given** the machine gun is selected, **When** the user holds a finger down, **Then** shots fire
   continuously (about 12 per second) at the finger until it lifts.
3. **Given** a bomb is ticking, **When** the user places more bombs, **Then** up to 5 bombs can tick
   at once; extra taps are ignored until one explodes.
4. **Given** termites are crawling, **When** the user taps one of them, **Then** it is squashed into
   a splat instead of spawning a new swarm.

---

### User Story 3 - Clean up and keep going (Priority: P2)

The bar has a **Clean** button that wipes all damage with a quick fade so the user can start a fresh
round without leaving. Rapid hits build a **combo** counter ("COMBO x12") that pops up briefly.

**Why this priority**: Makes long sessions satisfying; not required for the core loop.

**Independent Test**: Smash, press Clean, confirm the screen is clear and the layer still active.
Tap rapidly and confirm the combo text grows.

**Acceptance Scenarios**:

1. **Given** damage on screen, **When** the user presses Clean, **Then** all marks fade out within
   0.5 s and the weapon stays selected.
2. **Given** hits less than 0.7 s apart, **When** the user keeps hitting, **Then** a combo number
   increases and is shown near the last hit; it resets after 0.7 s without a hit.

---

### User Story 4 - Control sound, vibration and the bar position (Priority: P3)

On the app's main screen the user can turn sound and vibration on or off. On the bar, a button moves
the bar between the bottom and the top of the screen so it never hides what they want to smash.

**Acceptance Scenarios**:

1. **Given** sound is off, **When** the user smashes, **Then** no sound plays (visuals and vibration
   still work).
2. **Given** the bar is at the bottom, **When** the user presses the move button, **Then** the bar
   jumps to the top, and the choice is remembered next time.

---

### Edge Cases

- Overlay permission revoked while running: the service stops itself cleanly.
- Notification permission denied (Android 13+): the app still works; Exit on the bar still stops it.
- Xiaomi/MIUI/HyperOS: the main screen shows a hint to also allow "Display pop-up windows while
  running in the background" with a button to the app's permission page.
- Screen rotation or size change: existing damage is scaled to the new size; nothing crashes.
- Very fast multi-finger input: only the first pointer is used; no crash.
- Start pressed while already running: the app just goes home; no second layer is added.
- Memory: the damage layer is a single screen-sized bitmap; it is released on Exit.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The app MUST draw all effects on its own transparent full-screen overlay and MUST NOT
  change the launcher, wallpaper or other apps.
- **FR-002**: The app MUST request the overlay permission with an in-app explanation first.
- **FR-003**: Pressing Start MUST send the user to the home screen and show the smash layer.
- **FR-004**: The app MUST provide the eight weapons in the table above, each with distinct
  visuals, a sound and a vibration pattern.
- **FR-005**: The weapon bar MUST stay on top of the damage, and touches on the bar MUST NOT cause
  damage.
- **FR-006**: The bar MUST include Clean, Move (top/bottom) and Exit buttons.
- **FR-007**: A foreground notification with a Stop action MUST be shown while the layer is active.
- **FR-008**: Exit/Stop MUST remove the overlay and all damage immediately.
- **FR-009**: Sound and vibration MUST each be switchable on the main screen and remembered.
- **FR-010**: Every visual and sound MUST be generated by code in the repo or be CC0, and MUST be
  listed in `ASSETS_LICENSES.md`.
- **FR-011**: UI text MUST be available in English (default) and Vietnamese.
- **FR-012**: The main screen MUST show the total number of hits the user has ever made (persisted).
- **FR-013**: The app MUST NOT request internet access.

### Key Entities

- **Weapon**: id, display name, gesture (tap / continuous), fire interval, vibration pattern, sound.
- **Mark**: a permanent change baked into the damage layer (crack, hole, scorch, cut, bite, splat).
- **Particle**: a short-lived animated element (dust, spark, flame, shell, debris).
- **Agent**: a long-lived animated actor (ticking bomb, termite).
- **Settings**: sound on/off, vibration on/off, bar position, total hits.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: From pressing Start to a tappable smash layer takes under 1 second on a mid-range phone
  (permission already granted).
- **SC-002**: Each hit shows its first visual within one frame (≤ 16 ms) of the touch.
- **SC-003**: After Exit, nothing of the app is visible and the launcher responds to the very next
  touch.
- **SC-004**: When nothing is animating, the app draws no frames (idle CPU).
- **SC-005**: 0 copyrighted assets: every asset appears in `ASSETS_LICENSES.md` as code-generated or
  CC0.

## Assumptions

- Real icons are not shattered in v1; that needs screen capture consent and is a later Pro idea.
- The status bar and navigation bar stay above the overlay (system rule); users can always swipe home
  or pull the notification shade.
- No ads, purchases or accounts in v1.
- Target: Android 7.0+ (minSdk 24), tuned for Android 14/15/16.
