# Feature Specification: Weapon Feel, More Bugs and Brighter Icons

**Feature Branch**: `005-feel-and-icons` (work lands on `master`)

**Created**: 2026-12-14

**Status**: Implemented

**Input**: The owner tested v3 and sent eight changes (Vietnamese, translated):
1. Check the assets and sounds for copyright problems.
2. Let the user add more bugs.
3. Lightning should not strike the moment you touch: a dark cloud appears first, waits a little,
   then strikes.
4. Same for the paint gun: when it fires, the paint ball should come out with a little delay.
5. Machine gun: remove the sound of falling shells.
6. Dragging a held weapon past the middle of the screen flips it. That makes sense, but it should
   flip only when the weapon nearly touches the left or right edge.
7. The bomb should bounce when it lands, as if dropped, instead of sitting still.
8. Make the icon prettier and more exciting.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Copyright check (Priority: P1)

Every picture, sound, font, icon and library that ends up in the app is checked, and the result is
written down in ASSETS_LICENSES.md.

**Acceptance Scenarios**:

1. **Given** the repository and its whole git history, **Then** it holds no image, sound, font or
   video file; every picture and sound is drawn or synthesized by the app's own code.
2. **Given** the built APK, **Then** it contains no image, sound or font file other than Android's
   own and the hand-written vector XML of this project.
3. **Given** the libraries, **Then** each one's license allows use in a free or paid app, and the
   list matches what the app depends on.
4. The app name, the pictures and the sounds do not copy any existing game.

### User Story 2 - More bugs (Priority: P2)

The swarm can be much bigger: up to 120 termites at once (was 40), 10 per tap (was 6). Holding the
finger down keeps adding bugs along the drag, so a screen can be filled quickly.

**Acceptance Scenarios**:

1. **Given** termites selected, **When** the user taps empty glass, **Then** 10 termites appear.
2. **When** the user holds and drags, **Then** a few more termites hatch along the path at a steady
   rate, until there are 120.
3. A tap on a termite still squashes it.

### User Story 3 - Lightning gathers before it strikes (Priority: P1)

A tap with lightning first brings a dark storm cloud above the point, with a low rumble and
flickers of light inside it. About 0.6 s later the bolt strikes the point. Several taps make
several clouds, each striking on its own time.

**Acceptance Scenarios**:

1. **When** the user taps, **Then** no damage appears at once; the cloud grows and darkens.
2. **After** about 0.6 s, **Then** the bolt strikes with the flash, thunder, scorch and crack.
3. Clean removes clouds that have not struck yet.

### User Story 4 - Paintballs fly (Priority: P1)

The paint blaster fires paint balls. Each ball leaves the nozzle, flies to the finger for about
0.15 s, and splats there with drips and droplets. Holding keeps firing about 8 balls a second; the
colour still changes on every press.

**Acceptance Scenarios**:

1. **When** the user taps, **Then** a coloured ball is seen flying from the gun and the splat
   appears only when it lands.
2. Termites are killed where a ball lands.

### User Story 5 - Quieter machine gun (Priority: P2)

Machine-gun shells no longer clink when they hit the floor. Shotgun shells, which are few, keep
their clink.

### User Story 6 - Held weapons flip only at the edges (Priority: P1)

A held tool keeps pointing the same way while it is dragged across the screen. It flips only when
its body would reach the left or right edge of the screen, so it never goes off screen.

**Acceptance Scenarios**:

1. **Given** a gun pointing up-left (body to the right of the finger), **When** the finger is
   dragged right past the middle, **Then** it does not flip; it flips when its body nearly touches
   the right edge.
2. **Given** a gun pointing up-right, **When** dragged left, **Then** it flips when its body nearly
   touches the left edge.
3. The hammer swing follows the same rule.

### User Story 7 - Bombs are dropped (Priority: P1)

A bomb falls onto the tap point from above, bounces two or three times with a thud, squashes a
little on each landing, then rests and burns its fuse. Its shadow on the glass grows as it falls.
The fuse time is unchanged; it explodes where it rests (the tap point).

**Acceptance Scenarios**:

1. **When** the user taps with bomb, **Then** the bomb drops and bounces, each bounce lower.
2. The bomb is drawn with the same picture as on the weapon bar.
3. Water and freeze still defuse it, chain reactions still work.

### User Story 8 - Brighter icons (Priority: P1)

The launcher icon becomes eye-catching: a sledgehammer smashing a phone whose screen bursts into
cracks and sparks, on a hot orange-to-red background with a burst of rays. The monochrome
(themed) icon follows the new shape.

The weapon bar icons sit on glossy coloured tiles (each kind of weapon has its own colour), the
selected weapon glows and pops up slightly bigger, and the icons are drawn larger.

**Acceptance Scenarios**:

1. **Given** the launcher icon in a round, square or squircle mask, **Then** the hammer, the phone
   and the cracks stay inside the safe zone.
2. **Given** the bar, **Then** every weapon sits on its coloured tile and the selected one glows.

## Requirements *(mandatory)*

- **FR-001**: No third-party image, sound, font or icon may be added; new art and sound are code or
  hand-written vector XML (constitution principle II).
- **FR-002**: Termite limits: 120 max, 10 per tap, one more every 70 ms of drag.
- **FR-003**: Lightning: 600 ms from tap to strike.
- **FR-004**: Paintball flight 150 ms, fire interval 120 ms.
- **FR-005**: Held tools flip only when their body would come within 6 dp of a side edge.
- **FR-006**: Bomb drop from 140 dp, three bounces, fuse 1.5 s as before.
- **FR-007**: New sounds (storm rumble, bomb thud, paintball pop) are synthesized in code and listed
  in ASSETS_LICENSES.md.

## Success Criteria *(mandatory)*

- **SC-001**: CI builds the APK and the tests pass.
- **SC-002**: Art previews show the new launcher icon and the tiled bar.
- **SC-003**: The audit result is written in ASSETS_LICENSES.md.
