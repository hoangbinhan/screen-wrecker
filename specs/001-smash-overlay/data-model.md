# Data Model: Smash Overlay v1

## Weapon (core, immutable catalog)
| Field | Type | Notes |
|-------|------|-------|
| id | enum `WeaponId` | HAMMER, MACHINE_GUN, FLAMETHROWER, BOMB, LIGHTNING, LASER, CHAINSAW, TERMITES |
| mode | `FireMode` | TAP (one action per touch-down) or CONTINUOUS (repeats while held) |
| intervalMs | Long | Min time between actions in CONTINUOUS mode (gun 80, flame 30, laser 16, saw 25) |
| loopSound | Boolean | Whether its sound loops while held |

## Mark (core → baked)
Sealed hierarchy produced by core generators and painted by `MarkPainter`:
- `Crack(lines: List<Polyline>, center: Pt, radius: Float)`
- `BulletHole(center: Pt, radius: Float, cracks: List<Polyline>)`
- `Scorch(center: Pt, radius: Float, strength: Float)`
- `MeltLine(from: Pt, to: Pt, width: Float)`
- `SawCut(points: Polyline, width: Float)`
- `Bite(center: Pt, outline: Polyline)`
- `Splat(center: Pt, outline: Polyline, droplets: List<Circle>)`
- `Bolt(main: Polyline, branches: List<Polyline>)` (also drawn live as a flash)

`Polyline` = `FloatArray` of x,y pairs. `Pt` = (x, y).

## Particle (live, short-lived)
kind (DUST, SPARK, FLAME, SHELL, DEBRIS, SMOKE), x, y, vx, vy, life, maxLife, size, rotation, spin.
Gravity and drag per kind; removed when life ≤ 0 or off-screen.

## Agent (live, long-lived)
- `Bomb(x, y, fuseLeftMs)` → explodes at 0.
- `Termite(x, y, heading, speed, lifeLeftMs, nextBiteMs)` → wanders, bites, burrows at 0.

## Settings (SharedPreferences `wreck_prefs`)
| Key | Type | Default |
|-----|------|---------|
| sound_on | Boolean | true |
| vibration_on | Boolean | true |
| bar_on_top | Boolean | false |
| selected_weapon | String | HAMMER |
| total_hits | Long | 0 |

## Combo
`ComboTracker(windowMs = 700)`: `hit(nowMs) → count`, `current(nowMs) → count or 0`.
