# Assets and licenses

Screen Wrecker ships **no third-party images, sounds, fonts or icon packs**. Every picture and
sound is made by the app's own source code at run time (constitution principle II). There is
nothing to attribute, and no file in this repository was copied from another game.

| Asset | Where it comes from | License |
| --- | --- | --- |
| All sound effects: sledgehammer hit, gunshot, shell clink, flame loop, bomb tick, explosion, thunder, laser hum, chainsaw loop, termite chew, squish, swarm, water spray loop, bomb fizz, clean whoosh, button click, shotgun blast, pump, rocket launch, falling meteor, paint spray loop, paint splat, freeze ray loop, ice shatter, claw scratch, monster growl, storm rumble, bomb landing thud, paintball pop, fire crackle, bird chirp, beak peck, monster chomp, acid fizz, black hole hum, black hole collapse | Synthesized from noise, sine and saw waves in `app/src/main/java/com/screenwrecker/app/core/audio/SoundSynth.kt`, written to the app's cache as WAV on first run | Same as this repository's code (written for this project) |
| Colour weapon pictures (sledgehammer, gatling gun with spinning barrels, shotgun, flamethrower, bomb, rocket launcher and flying rocket, storm cloud with bolt, meteor rock, laser, chainsaw, cat paw with toe beans, monster, freeze ray, paint blaster, termite, water gun, acid flask, black hole, flock of birds) and their soft shadows, used on the bar, in the hand and on the main screen | Vector paths and gradients written by hand in `overlay/WeaponArt.kt`, drawn at run time | Same as this repository's code |
| Utility icons (hide, clean sparkle, move, exit) and the restore bubble | Vector paths written by hand in `overlay/WeaponIcons.kt` and `overlay/RestoreBubble.kt` | Same as this repository's code |
| Damage marks: cracks, dents, bullet holes, scorch, laser slag, saw cuts, termite bites, splats, lightning streaks, wet paint with drips, frost with ice crystals, claw gouges, jagged blast holes, monster bites, acid trails, bird droppings and pecks, black hole swirls | Generated procedurally (`core/geometry/*`) and painted with `overlay/MarkPainter.kt` | Same as this repository's code |
| Live effects: flames, smoke, sparks, dust, glass shards, debris, shells, bombs, termites, bolts, shockwaves, laser beam, water jet and droplets, rockets, meteors, crater glow, freeze beam, ice chips, paint spray and droplets, star-shaped muzzle flashes, impact rings, spreading fire and embers, acid drops, black hole vortex, feathers, bubbles, steam |
| Birds and the monster's jaws | Drawn in code in `overlay/CreatureArt.kt` (spec 007); made up for this project, not traced from any game | Same as this repository's code | Drawn in code in `overlay/EffectsRenderer.kt` and simulated in `core/sim/*` | Same as this repository's code |
| Launcher icon (a sledgehammer smashing a phone screen into cracks and sparks, with a termite crawling on the glass, on a hot burst background), its themed monochrome version, and the notification icons | Hand-written vector XML in `app/src/main/res/drawable/` (paths written for this project in specs 005 and 006) | Same as this repository's code |
| Coloured weapon tiles on the bar, dropped bomb, paintballs, gathering storm cloud | Drawn in code in `overlay/WeaponBar.kt`, `overlay/EffectsRenderer.kt` and `overlay/WeaponArt.kt` | Same as this repository's code |
| Google Play graphics in `store/play/` (512 px icon, feature graphics, phone screenshots in English and Vietnamese) | Rendered by `app/src/test/.../overlay/StoreGraphicsTest.kt` from the app's own drawing code. The phone frame, wallpaper and home screen are made up and drawn in code: generic app tiles with plain glyphs, no real app logos, brands or photos | Same as this repository's code |
| Fonts | Android system font only (also used for the text on the Play graphics) | Part of Android |

## Copyright check (spec 005, 14 Dec 2026)

What was checked, and what was found:

- **Repository files**: every tracked file was checked for its type. The only binary file is
  `gradle/wrapper/gradle-wrapper.jar` (Gradle build tool, Apache License 2.0, not shipped in the app).
  There is no PNG, JPG, WebP, GIF, SVG, sound, video or font file.
- **Git history**: every file that was ever committed was listed; none was an image, sound, video or
  font file.
- **Pictures**: all weapon pictures, effects and marks are drawn by the app's own Kotlin code; the
  launcher and notification icons are vector XML written for this project. None was traced or
  copied from another game, icon pack or stock site.
- **Sounds**: all sounds are synthesized at run time from noise and simple waves
  (`core/audio/SoundSynth.kt`). No recording or sample is used.
- **Fonts**: none bundled; the app uses the phone's system font.
- **The built APK**: the CI step "List media in the APK" prints every file in the APK that is not
  code. The check on 14 Dec 2026 found no sound, video or font file, and no picture made for
  this project. The only pictures inside the APK are a few tiny notification background PNGs
  (`notification_bg_*.9.png`, `notification_oversize_large_icon_bg.png`,
  `notify_panel_notification_icon_bg.png`) that ship inside AndroidX Core, plus the native
  library `libandroidx.graphics.path.so` from AndroidX Graphics. Both are Apache License 2.0,
  which allows use in apps, including paid ones.
- **Name**: "Screen Wrecker" is the app's own name; nothing from "Desktop Destroyer" or any other
  game is used (name, art, sounds, levels or look).

## Libraries

| Library | License |
| --- | --- |
| AndroidX (Core, Activity, Lifecycle, Compose, Material 3, Graphics); Core ships the small notification background PNGs above | Apache License 2.0 |
| Kotlin standard library | Apache License 2.0 |
| JUnit 4 (tests only, not shipped) | Eclipse Public License 1.0 |
| Robolectric (tests only, renders the art previews in CI; not shipped) | MIT |
| GitHub Spec Kit (development tooling in `.specify/`, not shipped) | MIT |

## Rules for new assets

- Use only assets you made yourself, or that are CC0 / public domain, and add a row here with the
  source link and license before committing.
- Never use the name, art or sounds of "Desktop Destroyer" or any other existing game.
