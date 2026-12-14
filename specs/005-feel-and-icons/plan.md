# Implementation Plan: Weapon Feel, More Bugs and Brighter Icons

**Spec**: [spec.md](spec.md)

## Approach

- **Audit**: list every tracked file and every file in git history by type; unzip the CI APK and
  list everything that is not code; compare the dependency list with ASSETS_LICENSES.md.
- **Termites**: raise `Limits`; `TERMITES` becomes a continuous weapon with a 70 ms gate so a drag
  hatches more, while the first touch keeps the tap behaviour (squash or swarm).
- **Lightning**: `Cloud` gets a target and a `struck` flag; `step()` strikes when the cloud's age
  reaches 600 ms. The cloud draws darker while charging, with a soft inner flicker.
- **Paintballs**: a `Paintball` list (reuses `Flyer`), drawn as a shaded ball; splat on arrival.
  The spray stream and loop sound are dropped (`Sfx.PAINT_LOOP` stays in the enum so the other
  sounds keep their seeds).
- **Shell clink**: `onShellBounce` plays only for shotgun shells (variant 1).
- **Flip**: a `faceRight` state; the reach of the held picture (design length times scale, plus the
  standoff, projected on x) decides when it must flip.
- **Bomb**: `Bomb` gains height and vertical speed; simple gravity with restitution 0.45, three
  bounces; drawn with `WeaponArt` bomb sprite plus the burning fuse spark.
- **Launcher icon**: new vector XML background (gradient + rays) and foreground (phone, cracks,
  hammer, sparks), new monochrome. Preview rendered in ArtPreviewTest.
- **Bar tiles**: per-weapon tile colour in `WeaponBar`; selected tile glow and 1.1x scale.
