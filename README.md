# Borrowed Wings

Creative flight in survival that costs something while you fly: XP and/or hunger.
Double jump like in creative mode, as long as you can afford it.

- **Phase 1:** Java mod for Minecraft 26.3, Fabric only (folder `java/`).
- **Phase 2 (later):** Rust port for the Horizon launcher (folder `rust/`).

## Features

- **Fly like in creative mode** (double jump, same speed), but it costs:
  - A base amount per second (also while hovering) + an extra amount per block sideways + per block upwards.
  - Pay with **XP points** (default), **hunger**, XP first then hunger, hunger first then XP, or both.
  - XP is charged exactly in points (no rounding errors like in vanilla).
- **Minimum values to start** (default: 1 level or hunger 8).
- **Warnings** at 10 s and 5 s remaining (text + sound). Once everything is used up: 3 s of slow sinking, then free fall.
- **Fall damage:** none while flying; starting flight resets the fall distance (catching yourself just above the ground works).
- **Restrictions** (can be turned off): no flight in water, lava, or while riding; 5 s combat lock after damage from mobs/players (fall damage does not count).
- **HUD:** remaining flight time next to the hotbar (white/yellow/red).
- **Config screen** (YACL, reachable through Mod Menu) and the file `config/borrowed_wings.json`.
- Creative and spectator mode are not affected.

Default costs: 1.5 XP points/s while hovering, +0.15 per block sideways, +0.25 per block upwards.
With that, level 30 lasts about 15 min of hovering or about 7 min of traveling (derivation in [docs/PLAN.md](docs/PLAN.md)).

## Installation

Requires **Fabric Loader**, **Fabric API** and **YACL** (YetAnotherConfigLib); **Mod Menu** is optional.
The mod must be installed **on the client and on the server** (in singleplayer just put it in the `mods` folder).
Without the mod on the client you can still fly on a server, but you won't see the HUD display.

## Commands

| Command | Who | Effect |
|---|---|---|
| `/flight` | everyone | your own status: mode, phase, hover time left |
| `/borrowedwings menu` | everyone | open the config screen (client mod required) |
| `/borrowedwings mode` | OP | current mode, default and allowed values |
| `/borrowedwings mode <XP\|HUNGER\|XP_THEN_HUNGER\|HUNGER_THEN_XP\|BOTH>` | OP | what you pay with |
| `/borrowedwings cost` | OP | all costs: current and default, with units |
| `/borrowedwings cost xp [<field>]` / `cost hunger [<field>]` | OP | show the costs of a resource or a field |
| `/borrowedwings cost xp <field> <xpPoints>` | OP | set XP costs (in XP points) |
| `/borrowedwings cost hunger <field> <exhaustion>` | OP | set hunger costs (in exhaustion) |
| `/borrowedwings ban <player>` / `unban <player>` | OP | player may not fly (any more) / may fly again |
| `/borrowedwings bans` | OP | list of banned players |
| `/borrowedwings reload` | OP | reload the config file |

Fields: `perSecond` (always while flying, also while hovering), `perBlockHorizontal` (per block
sideways), `perBlockUp` (per block upwards; sinking costs nothing extra).

Units:
- **XP points**: experience points. Level 1 costs 7 points, higher levels need more
  (level 30 = 1395 points in total).
- **Exhaustion**, as in vanilla: **4.0 exhaustion = 1 saturation point or half a
  hunger shank**. For comparison: sprinting costs 0.1 exhaustion per block.

Changes made by command are saved immediately.

## Development

```bash
cd java
./gradlew build                                    # JUnit + server gametests
xvfb-run -a ./gradlew runClientGameTest            # client gametests without a window
./gradlew runProductionClientGameTest              # start the finished jar in a production environment
```

Finished jar: `java/build/libs/borrowed-wings-<version>.jar`.

Layout:

```
docs/   plan, questions, concept (for both versions)
spec/   shared test cases (JSON) that the Java and Rust tests run against
java/   Fabric mod (Gradle): core/ = pure logic, src/ = mod, src/gametest/ = game tests
rust/   Horizon mod (cargo), coming in phase 2
```

One branch, `main`. One shared release tag `vX.Y.Z` per release; each release contains the
Fabric jar and, once it exists, the Horizon mod (`.hmod`). GitHub Actions builds releases
automatically when a tag is pushed (`.github/workflows/release.yml`).

- [docs/PLAN.md](docs/PLAN.md): concept, architecture, milestones, publishing
- [docs/QUESTIONS.md](docs/QUESTIONS.md): decisions
- [docs/REFERENCES.md](docs/REFERENCES.md): similar mods
- [docs/TESTING.md](docs/TESTING.md): automated testing (Fabric and Horizon)

## Credits / Inspiration

Builder's Dream (Lothrazar), HyskExpFly (YkinLing), Flight Mod (ewewukek, MIT),
Survival Fly (Dillon8775). No code is taken from Survival Fly (All Rights Reserved).

License: MIT (see [LICENSE](LICENSE)).
