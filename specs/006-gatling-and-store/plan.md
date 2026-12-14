# Plan: 006 Gatling Gun, Silent Shells, Bug on the Icon and Play Store Graphics

- `overlay/WeaponArt.kt`: replace `machineGun()` with `gatling()`, new bounds; add
  `drawGatlingSpin()` that draws moving highlights over the barrels in the held picture's space.
- `overlay/SmashView.kt`: barrel spin state (`spinPhase`, `spinSpeed`), ramps while the gatling
  fires and decays after; drawn after the held picture. Shell bounce callback made silent.
- `res/values*/strings.xml`: weapon name.
- `res/drawable/ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`: termite group.
- `test/.../StoreGraphicsTest.kt`: posters drawn with Canvas: gradient, rays, headline text, phone
  frame, scene inside built with `MarkPainter`, `EffectsRenderer`, `WeaponArt`, `WeaponBar`.
- `.github/workflows/android.yml`: print `app/build/store/*` and upload them as an artifact.
- `store/play/`: committed outputs, plus `store/README.md` explaining each file.
