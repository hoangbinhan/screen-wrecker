# Assets and licenses

Screen Wrecker ships **no third-party images, sounds, fonts or icon packs**. Every picture and
sound is made by the app's own source code at run time (constitution principle II). There is
nothing to attribute, and no file in this repository was copied from another game.

| Asset | Where it comes from | License |
| --- | --- | --- |
| All sound effects: sledgehammer hit, gunshot, shell clink, flame loop, bomb tick, explosion, thunder, laser hum, chainsaw loop, termite chew, squish, swarm, water spray loop, bomb fizz, clean whoosh, button click, shotgun blast, pump, rocket launch, falling meteor, paint spray loop, paint splat, freeze ray loop, ice shatter, claw scratch, monster growl | Synthesized from noise, sine and saw waves in `app/src/main/java/com/hoangbinhan/screenwrecker/core/audio/SoundSynth.kt`, written to the app's cache as WAV on first run | Same as this repository's code (written for this project) |
| Colour weapon pictures (sledgehammer, machine gun, shotgun, flamethrower, bomb, rocket launcher and flying rocket, storm cloud with bolt, meteor rock, laser, chainsaw, monster claw, freeze ray, paint blaster, termite, water gun) and their soft shadows, used on the bar, in the hand and on the main screen | Vector paths and gradients written by hand in `overlay/WeaponArt.kt`, drawn at run time | Same as this repository's code |
| Utility icons (hide, clean sparkle, move, exit) and the restore bubble | Vector paths written by hand in `overlay/WeaponIcons.kt` and `overlay/RestoreBubble.kt` | Same as this repository's code |
| Damage marks: cracks, dents, bullet holes, scorch, laser slag, saw cuts, termite bites, splats, lightning streaks, wet paint with drips, frost with ice crystals, claw gouges, craters | Generated procedurally (`core/geometry/*`) and painted with `overlay/MarkPainter.kt` | Same as this repository's code |
| Live effects: flames, smoke, sparks, dust, glass shards, debris, shells, bombs, termites, bolts, shockwaves, laser beam, water jet and droplets, rockets, meteors, crater glow, freeze beam, ice chips, paint spray and droplets, star-shaped muzzle flashes, impact rings | Drawn in code in `overlay/EffectsRenderer.kt` and simulated in `core/sim/*` | Same as this repository's code |
| Launcher icon (phone with a cracked screen) and notification icons | Hand-written vector XML in `app/src/main/res/drawable/` | Same as this repository's code |
| Fonts | Android system font only | Part of Android |

## Libraries (code, not assets)

| Library | License |
| --- | --- |
| AndroidX (Core, Activity, Lifecycle, Compose, Material 3) | Apache License 2.0 |
| Kotlin standard library | Apache License 2.0 |
| JUnit 4 (tests only, not shipped) | Eclipse Public License 1.0 |
| Robolectric (tests only, renders the art previews in CI; not shipped) | MIT |
| GitHub Spec Kit (development tooling in `.specify/`, not shipped) | MIT |

## Rules for new assets

- Use only assets you made yourself, or that are CC0 / public domain, and add a row here with the
  source link and license before committing.
- Never use the name, art or sounds of "Desktop Destroyer" or any other existing game.
