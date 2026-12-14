# Feature Specification: Polish and a Bigger Arsenal

**Feature Branch**: `004-polish-arsenal` (work lands on `master`)

**Created**: 2026-12-14

**Status**: Implemented

**Input**: The owner tested v2 and is happy with it (Vietnamese, translated): "Very good, it's
pretty much OK now. Review it once more, make the assets a bit nicer, and add many more weapons."
The v2 question about the hammer and bomb shake got no answer; the owner's reason for removing the
lightning shake ("it shakes the overlay, not the screen, so it looks fake") applies to every shake.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - A bigger arsenal (Priority: P1)

Six new weapons join the nine from v2, each with its own picture, sound, damage and feel:

| Weapon | Use | What happens |
| --- | --- | --- |
| Shotgun | tap | A spread of 9 pellet holes around the tap, big muzzle blast, pump sound, two red shells fly out |
| Rocket launcher | tap | A rocket with a smoke trail flies in from the bottom corner on the far side (so the flight is long enough to see) and explodes at the tap point (smaller than a bomb, no fuse) |
| Meteor | tap | A burning rock falls in from the top at an angle and leaves a crater with a glowing molten rim, rocks and smoke |
| Paint blaster | hold and drag | Bright paint splats with drips that run down the screen; the colour changes every time you start spraying |
| Freeze ray | hold and drag | Frost spreads where you aim, with ice crystals; termites freeze into ice cubes and shatter |
| Monster claw | drag | Three parallel deep scratches follow the finger, with a growl |

**Acceptance Scenarios**:

1. **Given** the bar, **Then** all 15 weapons are reachable: the weapon row scrolls sideways with a
   finger swipe, and a tap (without a swipe) selects a weapon.
2. **Given** any new weapon, **When** used, **Then** it makes its marks, sound and vibration as in
   the table, and it kills termites it hits (fire, rocket and meteor leave burnt marks, freeze
   leaves ice shards).
3. **Given** paint or frost on the screen, **When** the water gun sprays it, **Then** it washes away
   like other damage.
4. The main screen lists all 15 weapons with their pictures.

### User Story 2 - Nicer pictures and effects (Priority: P1)

The weapon pictures look more finished: soft drop shadows, highlights, cleaner shapes, consistent
outlines; held tools cast a shadow on the screen. Effects read better: impact rings and glass glints
on hammer hits, shinier glass shards, better muzzle flashes.

**Acceptance Scenarios**:

1. **Given** the bar and the main screen, **Then** every weapon has a colour picture with a shadow
   and a highlight, readable at bar size.
2. **Given** a held tool, **Then** a soft shadow is drawn under it on the screen.

### User Story 3 - No fake shaking (Priority: P1)

No weapon shakes the layer any more (hammer, guns, bomb, rocket, meteor). Big hits use flash,
shockwave rings, debris and vibration instead.

**Acceptance Scenarios**:

1. **Given** any weapon, **When** it hits, **Then** the damage layer does not move.

### User Story 4 - Review fixes (Priority: P2)

A review pass over the app fixes problems found in code and in rendered previews (listed in
plan.md as they are found).

## Requirements *(mandatory)*

- **FR-001**: Add SHOTGUN, ROCKET, METEOR, PAINT, FREEZE, CLAW to the weapon list with EN + VI names.
- **FR-002**: The weapon row scrolls horizontally when the weapons do not fit; selection is by tap.
- **FR-003**: All new pictures and sounds are drawn or synthesized by the app's own code; nothing is
  copied from another game; ASSETS_LICENSES.md lists them.
- **FR-004**: Remove every layer shake.
- **FR-005**: Every new weapon kills termites in its hit area.
- **FR-006**: Water washes away every kind of mark, including paint and frost.
- **FR-007**: A test renders the pictures and a damage scene to PNG files (art previews) with real
  Android graphics, and CI prints them so they can be reviewed without a phone.
- **FR-008**: Performance stays as in v1: rendering only while something moves, particle cap kept.

## Success Criteria *(mandatory)*

- **SC-001**: 15 weapons, each usable from the bar on a 360 dp wide phone.
- **SC-002**: CI green: unit tests (including art previews) and debug APK.
- **SC-003**: The owner can install the APK from the Actions artifact and test as an end user.
