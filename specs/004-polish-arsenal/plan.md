# Implementation Plan: Polish and a Bigger Arsenal

**Spec**: [spec.md](spec.md)

## Approach

- `core/Weapon.kt`: six new `WeaponId` entries (mode + fire interval). New `PKind`s if needed
  (rocket and meteor are live objects in the overlay, not particles).
- `core/audio/SoundSynth.kt`: new synthesized sounds: shotgun blast + pump, rocket launch whoosh,
  meteor rumble/impact, paint spray loop + splat, freeze hiss loop + ice crack, claw scratch + growl.
- `overlay/WeaponArt.kt`: pictures for the new weapons; shared drop shadow and highlight pass for
  every picture (icon and held).
- `overlay/MarkPainter.kt`: paint splat with drips, frost patch with crystals, claw scratches,
  crater with molten rim, pellet holes reuse bullet holes.
- `overlay/EffectsRenderer.kt`: rocket (body + flame + smoke trail), meteor (rock + fire tail),
  frozen termite, impact ring, glints; nicer flash and shards.
- `overlay/WeaponBar.kt`: horizontal scroll for the weapon row (drag > 8 dp scrolls, tap selects),
  scroll the selected weapon into view, fade edges to show there is more.
- `overlay/SmashView.kt`: the new weapons, termite kills, no `shake`, held-tool shadows.
- `app/src/test/.../overlay/ArtPreviewTest.kt` (Robolectric, native graphics): writes
  `app/build/art-preview/*.png`; the workflow prints them as base64 so the art can be checked.

## Review findings

Filled in during the review pass (US4).

Fixed:

1. Pressing Start in the app while the layer was hidden did nothing; the bubble stayed and the
   layer stayed hidden. Start now brings the layer back.
2. Shake was left on the hammer, guns and bomb after lightning lost it. All shake is gone; big hits
   use flashes, shockwave rings and vibration.
3. The termite picture was a plain beige shape. Redrawn with stripes, eyes, mandibles and jointed
   legs; the live bugs got shading, a shadow and eyes too.
4. Fifteen weapons would squeeze into 27 dp slots on a 412 dp phone. The weapon row now keeps
   54 dp slots and scrolls sideways, with faded edges and arrows when there is more.
5. Gun recoil only worked for the machine gun. It is now per weapon (the shotgun kicks harder).
6. The bomb chain-reaction loop was copied code; one helper now serves bomb, rocket and meteor.
7. The held-tool preview overlapped rows; the preview test now gives each picture room.

Checked and fine: the hidden layer passes touches through (alpha 0 plus not-touchable meets the
Android 12 rules for overlays); sounds load in the background and are skipped until ready; the
frame loop stops when nothing moves; damage is kept across rotation; every loop sound stops on
lift, Hide, Clean and Exit.
