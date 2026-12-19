# Feature Specification: Natural Craters, Cat Paw, Rainbow Paint, Spreading Fire and a Food Chain

**Feature Branch**: `007-fire-and-food-chain` (work lands on `master`)

**Created**: 2026-12-18

**Status**: Implemented (fire toned down and limited to the flamethrower by spec 009)

**Input**: The owner tested v5 and asked (Vietnamese, translated):
1. The hole left by the rocket launcher or the meteor shows two balls, one grey and one black. It
   looks unnatural; make it more natural.
2. The monster claw arm looks quite ugly; redraw it so it looks good.
3. When the paint blaster is held, it fires only one colour. Make a held blaster fire random colours.
4. Flamethrower: the fire should spread across the screen. Spray one point and the fire spreads
   out little by little, then slowly dies out. Make it look natural.
5. Brainstorm and invent more weapons and effects in your own way. For example: release bugs that
   eat the screen, then release birds that eat the bugs, ... release a monster, and so on.

All art and sound stay generated in code; no copyrighted assets, no other game's name.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Natural blast craters (Priority: P1)

A rocket or meteor punches a ragged hole through the glass. The hole is an irregular, jagged
shape (no circles): a near-black opening with a darker inner pit, bright broken-glass edges on
some of its sides, a ring of crushed glass around it with short radial cracks and broken ring
fragments, small glass chips scattered on the rim, and uneven soot made of several offset puffs.
No concentric grey ring and no round rim arcs remain.

**Acceptance Scenarios**:

1. **Given** a rocket hits, **Then** the hole is jagged and uneven and no two craters look alike.
2. **Given** a meteor hits, **Then** the crater is larger and its soot spreads unevenly.

### User Story 2 - Cat paw claw (Priority: P1)

The claw is a cute but fierce cat paw: a fluffy tabby forearm with stripes and soft fur tufts,
a round paw with pink toe beans, and four curved, sharp, glossy claws out at the tip. It keeps the
same scratching behaviour.

### User Story 3 - Rainbow paint (Priority: P1)

Every paintball picks a random colour, never the same colour twice in a row, so holding the
blaster sprays a rainbow.

### User Story 4 - Spreading fire (Priority: P1)

The flamethrower sets the glass on fire. Fire starts where the flame touches and creeps outward
cell by cell in an uneven, organic front; the fire gets weaker as it travels so it stops by
itself, and every burning patch flickers, smokes and then dies out to embers, leaving soot that
darkens while it burns. Holding the flame in one place keeps feeding it.

- Fire burns bugs it reaches and scares birds away.
- Fire that reaches a bomb lights its fuse short (chain).
- The water gun and the freeze ray put fire out.
- A crackling sound plays while anything burns.
- The fire never covers the whole screen at once (a cap on burning cells) and goes idle when out.

**Acceptance Scenarios**:

1. **Given** a single short spray, **Then** the fire spreads for about a second and a half to
   roughly a hand's width, then dies out within a few seconds.
2. **Given** fire is burning, **When** water is sprayed on it, **Then** that part goes out with
   steam.

### User Story 5 - New weapons and a food chain (Priority: P1)

Four new weapons, all drawn and voiced in code:

1. **Birds** ("Đàn chim"): a tap releases a small flock of sparrows that fly in from the edge.
   Each bird hunts the nearest bug, lands on it and eats it (bugs -> birds). With no bugs left
   they peck the glass (small chips and cracks), now and then leave a little white dropping, and
   fly away after a while. Explosions, fire and the black hole scare them off.
2. **Monster** ("Quái vật"): a tap makes a huge toothy jaw burst up at that spot and snap shut,
   biting a large chunk out of the screen with tooth-shaped notches. It eats every bug and bird
   inside the bite (bugs -> birds -> monster); eaten birds leave a puff of feathers.
3. **Acid** ("Axit"): holding drips glowing green acid. Each drop runs down the glass with a
   wobble, eating a corroded trail with a yellow-green edge and fizzing bubbles, slows down and
   stops. Acid kills bugs it touches.
4. **Black hole** ("Hố đen"): holding opens a swirling vortex under the finger that grows the
   longer it is held. It pulls in nearby sparks, debris, bugs and birds and swallows them, and
   it swallows bombs. Lifting the finger collapses it: a flash, a shockwave and a spiral crack
   baked into the glass, bigger the longer it was held.

The bar keeps scrolling sideways, so 19 weapons stay usable.

## Requirements *(mandatory)*

- **FR-001**: Craters are irregular: jagged hole outline, inner pit, lit shard edges, crushed ring
  with radial cracks, chips and uneven soot; no circles or arcs (US1).
- **FR-002**: The claw picture is a cat paw with toe beans and four curved claws (US2).
- **FR-003**: Each paintball uses a random colour different from the previous shot (US3).
- **FR-004**: A fire field simulates ignition, spread with decaying strength, burn-out and a
  cooldown on a coarse grid in plain Kotlin, unit tested (US4).
- **FR-005**: Burning cells draw live flames and glow, bake soot gradually and a char mark when
  they go out; fire kills bugs, lights bombs, scares birds; water and freeze put it out (US4).
- **FR-006**: Birds, Monster, Acid and Black hole exist with bar names and colour pictures in
  English and Vietnamese, sounds synthesized in code (US5).
- **FR-007**: Bird, acid-drop and black-hole logic lives in plain Kotlin under core/ and is
  unit tested (constitution principle V).
- **FR-008**: The render loop stays idle once fire, birds, drips and the vortex are gone
  (constitution principle IV). Clean clears them all.
- **FR-009**: Store copy counts 19 weapons; README and ASSETS_LICENSES list the new work.

## Success Criteria

- **SC-001**: CI builds the APK and all unit tests pass.
- **SC-002**: The preview images show the new claw, the four new pictures and natural craters.
