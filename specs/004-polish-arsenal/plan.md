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
