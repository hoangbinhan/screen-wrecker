# Plan 009: Calmer fire

- FR-001: `core/sim/FireField.kt`: SPREAD_PER_S 9 -> 5, MIN_SPREAD_HEAT 0.3 -> 0.33, spread only
  between 10 % and 65 % of a cell's burn (was 8 % to 75 %), heat kept per hop 0.76-0.88 straight and
  0.68-0.80 diagonal (was 0.84-0.94 and 0.78-0.90), MAX_BURNING 320 -> 180.
- FR-002: `overlay/SmashView.kt`: remove the `igniteAt` calls from explode (bombs), rocketBlast,
  meteorImpact and strike (lightning). The flamethrower's own calls stay.
- Tests: `Spec007Tests.FireFieldTest` now expects the fire to stay within 130 dp.
- FR-004: delete WeaponId.MONSTER and ACID, core/sim/Acid.kt, Chomp and drawJaws, monsterBite,
  chomp/acid marks, drawAcidDrop, Sfx.CHOMP and ACID_LOOP, their icons, tile colours, names and
  strings; store screenshot 2 shows a rocket hole in place of the bite; copy says 17 weapons.
