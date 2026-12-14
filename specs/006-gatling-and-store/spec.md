# Feature Specification: Gatling Gun, Silent Shells, Bug on the Icon and Play Store Graphics

**Feature Branch**: `006-gatling-and-store` (work lands on `master`)

**Created**: 2026-12-14

**Status**: Implemented

**Input**: The owner tested v4 and asked (Vietnamese, translated):
1. Replace the machine gun picture with a gatling gun.
2. Remove the falling-shell sound; the shotgun still makes it.
3. Update the icon a little more: add a bug to it.
4. Prepare a set of pictures (icon, phone screenshots, ...) to register the app on the Play Store.
   Make them look great.
(A fifth item, a privacy page on the owner's product site, is a separate task.)
The app will later sell a Pro upgrade; nothing is built for that here, and the store pictures must
not promise Pro features.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Gatling gun (Priority: P1)

The machine gun is now a gatling gun: a cluster of rotating barrels with clamps, a motor housing,
a carry handle, a grip and an ammo box with a brass belt. Its name on the bar is "Gatling gun"
("Súng Gatling"). While firing, the barrels visibly spin; they spin down after the finger lifts.
Firing rate, damage and sound are unchanged.

**Acceptance Scenarios**:

1. **Given** the weapon bar, **Then** the gatling gun picture and name replace the machine gun.
2. **Given** the gatling gun is firing, **Then** bright streaks run across the barrels to show them
   spinning; **When** the finger lifts, **Then** the spin slows to a stop.

### User Story 2 - No shell sound (Priority: P1)

No weapon plays a sound when spent shells hit the screen, the shotgun included. The shells still
fly and bounce silently.

### User Story 3 - Bug on the app icon (Priority: P2)

The launcher icon keeps the cracked phone and hammer and adds a termite crawling on the screen
toward the crack. The themed (monochrome) icon gets the same termite outline.

### User Story 4 - Play Store graphics (Priority: P1)

A ready-to-upload set in `store/play/`, all drawn by the app's own code (no stock pictures, fonts
other than the phone's system font, or other people's art):

- `icon-512.png`: 512 x 512, 32-bit PNG, full square (Play rounds the corners).
- `feature-graphic-en.jpg`, `feature-graphic-vi.jpg`: 1024 x 500.
- `phone-en-1.jpg` ... `phone-en-5.jpg` and `phone-vi-1.jpg` ... `phone-vi-5.jpg`: 1080 x 1920,
  each a bright gradient poster with a big headline over a phone showing a real scene from the app
  (home screen with damage, the weapon bar, held weapons and effects).

Screenshot themes: smash with the hammer; 15 weapons on the bar with the gatling gun firing; the
termite swarm; storm, bomb and meteor; clean up in one tap (water gun and broom), noting that the
real phone is never harmed.

**Acceptance Scenarios**:

1. Sizes and formats match Google Play's rules (icon 512 x 512 PNG up to 1 MB; feature graphic
   1024 x 500 JPEG or 24-bit PNG; phone screenshots 9:16 with sides between 320 and 3840 px, each
   file up to 8 MB).
2. The pictures are made by a test (`StoreGraphicsTest`) so they can be regenerated after any art
   change; CI prints them so they can be committed.
3. Nothing in them claims features the app does not have, and Pro is not mentioned.

## Requirements *(mandatory)*

- **FR-001**: `WeaponArt` draws a gatling gun for `WeaponId.MACHINE_GUN`; the id stays so saved
  settings keep working.
- **FR-002**: The shell-bounce callback plays no sound for any weapon.
- **FR-003**: Launcher foreground and monochrome vectors include a termite.
- **FR-004**: `StoreGraphicsTest` writes the store set; the CI log prints it between
  `=== STORE-ASSET name` and `=== END`; the files are committed under `store/play/`.
- **FR-005**: ASSETS_LICENSES.md and README list the new pictures.

## Success Criteria

- CI is green and the debug APK artifact is produced.
- The store pictures are reviewed by eye before they are committed.
