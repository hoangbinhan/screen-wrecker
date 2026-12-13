# Feature Specification: Tester Feedback Round 1

**Feature Branch**: `003-tester-feedback` (work lands on `master`)

**Created**: 2026-12-13

**Status**: Implemented

**Input**: The owner tested v1 on a phone and asked for seven changes (Vietnamese, translated):

1. Add a button to the bar that hides the overlay so the phone can be used normally, so the user
   can open another screen and then start smashing it.
2. Remove the shake from lightning: it shakes the overlay, not the screen, so it looks fake.
3. Termites must not die on their own (in v1 they disappear after a while).
4. Termites are killed when another weapon hits them.
5. Remove the combo number display.
6. Add a water gun that cleans whatever it sprays.
7. Weapons need pictures; without them it looks dull.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Hide the layer, pick a screen, smash it (Priority: P1)

While smashing, the user taps **Hide** on the bar. The smash layer disappears and the phone works
normally; a small round button stays on screen. The user opens any app or screen, then taps the
round button and the smash layer is back, ready to smash that screen.

**Independent Test**: Start, smash a few times, tap Hide, open another app and scroll it, tap the
round button, smash again, Exit.

**Acceptance Scenarios**:

1. **Given** the layer is shown, **When** the user taps Hide, **Then** the layer and bar vanish,
   touches reach the apps underneath, and a draggable round button appears.
2. **Given** the layer is hidden, **When** the user drags the round button, **Then** it moves and
   does not open the layer.
3. **Given** the layer is hidden, **When** the user taps the round button, **Then** the layer comes
   back with the same weapon selected and the round button disappears.
4. **Given** the layer is hidden, **When** the user taps Stop in the notification, **Then**
   everything closes.
5. Damage made before hiding is kept (the broom clears it); sounds and vibration stop while hidden.

### User Story 2 - Weapons look like weapons (Priority: P1)

Every weapon has a colour picture drawn by the app itself. The pictures appear on the weapon bar and
on the main screen. While smashing, the weapon appears on screen: the sledgehammer swings down onto
the tap point, guns and tools are held at the finger (muzzle or blade at the touch point, body away
from the finger) and kick or shake while working, and lightning comes from a storm cloud.

**Acceptance Scenarios**:

1. **Given** the bar is shown, **Then** each weapon slot shows a colour picture, not a flat glyph.
2. **Given** the hammer, **When** the user taps, **Then** a hammer swings down and the crack appears
   as it lands (within 0.1 s of the tap), then the hammer lifts away.
3. **Given** a hold weapon (machine gun, flamethrower, laser, chainsaw, water gun), **When** the user
   holds and drags, **Then** the weapon follows the finger with its tip at the touch point, on the
   side of the finger facing the middle of the screen, and fades out after release.
4. **Given** lightning, **When** the user taps, **Then** a dark cloud appears at the top above the
   strike and the bolt comes out of it.

### User Story 3 - Water gun cleans (Priority: P1)

A ninth weapon, the **water gun** (hold and drag), sprays a jet of water to the finger. Wherever it
sprays, damage fades away gradually (a few passes clean a spot fully). Water also cools glowing laser
cuts at once, puts out bomb fuses (the bomb fizzles and disappears), and drowns termites it hits.

### User Story 4 - Termites are tough until hit (Priority: P2)

Termites no longer die by themselves: they wander and chew until the user kills them, presses the
broom, or exits. Any weapon that hits a termite kills it: tapping it (termite weapon), the hammer
impact area, a bullet, flames, a bomb blast, a lightning strike, the laser or chainsaw line, or the
water jet. Burnt termites leave a dark mark, crushed ones a splat.

### User Story 5 - Calmer feedback (Priority: P2)

1. Lightning no longer shakes the layer (the white flash stays).
2. No combo numbers are shown anywhere. The total hit count on the main screen stays.

### Edge Cases

- Hide while a bomb is ticking or termites are walking: time stops while hidden and continues after.
- Hide while holding a hold weapon: the loop sound stops.
- Termite cap stays at 40 alive at once; new swarms are refused when full (as v1).
- Water gun on a clean area does nothing visible except the splash.

## Requirements *(mandatory)*

- **FR-001** The utility row has a Hide button next to Clean, Move and Exit.
- **FR-002** Hidden state: the overlay window takes no touches and is fully transparent; a separate
  56 dp round button window is shown; dragging more than 10 dp moves it, a tap restores the layer.
- **FR-003** Lightning does not call screen shake. Other weapons keep their shake.
- **FR-004** Termites have no lifetime; they are removed only when killed, cleaned or on exit.
- **FR-005** A shared kill check removes termites within a weapon's hit radius or near a hit segment.
- **FR-006** Combo tracking and the combo popup are removed.
- **FR-007** New weapon `WATER_GUN` (continuous, about 33 sprays a second) erases damage with a soft
  brush, removes hot laser lines and bombs it touches, kills termites, and has a looping spray sound
  and a fizz sound, all synthesized in code.
- **FR-008** All weapon pictures are vector drawings in code (no image files), logged in
  `ASSETS_LICENSES.md`.

## Success Criteria *(mandatory)*

- **SC-001** The owner can hide the layer, open another app, return and smash it without restarting.
- **SC-002** Every weapon has a recognisable colour picture on the bar and while in use.
- **SC-003** Unit tests cover termite kills, termites never disappearing alone, and the water and
  fizz sounds.
