# Screen Wrecker

A stress-relief toy for Android. Press **Start**, the app jumps to your real home screen and lays a
clear layer over it. Pick a weapon from the floating bar and wreck the screen: cracks, bullet
holes, scorch marks, explosions, sound and vibration. Press the exit button (or **Stop** in the
notification) and everything disappears. Your real screen is never touched.

## Weapons

| Weapon | How to use | What happens |
| --- | --- | --- |
| Sledgehammer | tap | Spider-web crack, dent, flying glass |
| Gatling gun | hold and drag | Barrels spin up, bullet holes at about 12 per second, muzzle flash, shells bounce silently |
| Shotgun | tap | Nine pellet holes in a spread, a big muzzle blast, then a pump and a red shell (no shell clink) |
| Flamethrower | hold and drag | Sets the glass on fire: the fire spreads slowly across the screen, crackles, leaves scorch and dies out by itself. Water and the freeze ray put it out |
| Bomb | tap (up to 5) | Dropped from above, bounces with a thud, burns its fuse, then a big blast that sets off nearby bombs |
| Rocket launcher | tap (up to 6 in the air) | A rocket with a smoke trail flies in from a bottom corner and blows a jagged hole with cracks where you tapped; small fires start around it |
| Lightning | tap | A dark storm cloud gathers with a rumble, then a moment later drops a bolt: white flash, burn mark |
| Meteor | tap (up to 4 falling) | A flaming rock falls from the sky, punches a jagged glowing hole and starts fires |
| Laser | hold and drag | A glowing melt line that cools down to a dark groove |
| Chainsaw | hold and drag | Ragged cut with sparks; the motor revs while you move |
| Cat paw | hold and drag | A furry tabby paw with toe beans; four claw scratches follow your finger |
| Monster | tap (up to 3) | A green monster pops up, snaps its jaws and bites a toothy hole out of the screen |
| Freeze ray | hold and drag | Frost and ice crystals spread over the glass; freezes bombs, cools laser lines, shatters termites |
| Paint blaster | tap or hold | Fires paintballs that fly to your finger and splat with drips; every shot is a new random colour |
| Acid | hold and drag | Green drops drip and run down the glass, eating a trail and fizzing |
| Black hole | hold and drag | A swirling hole that pulls in termites, birds and bombs; let go and it collapses with a burst |
| Termites | tap, hold for more | A swarm of 10 (up to 120 in all) that keeps chewing holes until you kill it: tap a termite, or hit it with any weapon; hold the finger down to keep hatching more |
| Flock of birds | tap (up to 12) | Birds fly in, hunt termites and eat them, peck the glass and leave droppings; any loud weapon scares them away |
| Water gun | hold and drag | Washes any damage away where you spray (paint and frost too), cools laser lines, defuses bombs, drowns termites |

Every weapon is drawn in colour on the bar and in your hand: the hammer swings down, the guns and
tools point at your finger while you hold, and flip sides only when they reach the edge of the screen. Swipe the weapon row sideways to see all 19. Every
weapon kills termites. Nothing shakes the layer: big hits use flashes, shockwave rings and
vibration instead, so the effects stay on the glass.

The bar also has **Hide** (eye: hide the layer so you can use the phone and open another screen; a
round bubble brings it back with the damage still there), **Clean** (sparkle: wipe everything),
**Move** (put the bar at the top or bottom) and **Exit**. The main screen shows your total hits.

## Install and test

### From GitHub (no Android Studio needed)

1. Open the repository's **Actions** tab and the latest green **Android build** run on `master`.
2. Download the artifact **screen-wrecker-debug-apk** (a zip) and unzip it.
3. Copy `app-debug.apk` to the phone and open it. Allow "install unknown apps" for your file
   manager or browser when Android asks.

### From Android Studio

Open the project, plug in a phone with USB debugging on, and press **Run**.

### First run

1. Tap **Start smashing**.
2. On Android 13+ the app asks to show notifications (this gives you the Stop button; you can say no).
3. Android opens **Display over other apps**: turn it on for Screen Wrecker and go back. The layer
   opens by itself.
4. On Xiaomi, Redmi or POCO, also turn on **Display pop-up windows while running in the background**
   (the main screen has a button for it).

## Build

- JDK 17 or newer, Android SDK with platform 37.
- `./gradlew testDebugUnitTest assembleDebug`
- Every push to `master` runs the same in GitHub Actions and uploads the APK.

## How the project is organised

- Specs live in `specs/` and are written with [GitHub Spec Kit](https://github.com/github/spec-kit)
  before code (`.specify/memory/constitution.md` has the project rules).
- `app/src/main/java/.../core/` is plain Kotlin (geometry, weapons, particles, termites, sound
  synthesis) and is covered by JUnit tests in `app/src/test/`.
- `overlay/` draws everything; `service/WreckService.kt` owns the overlay window.
- All art and sound is generated in code. See `ASSETS_LICENSES.md`.
- `ArtPreviewTest` renders the pictures to PNG in CI (printed in the build log) so the art can be
  checked without a phone.

Screen Wrecker is an original app and is not affiliated with any other game.
