<p align="center"><img src="docs/images/icon.png" width="96" alt="Borrowed Wings icon"></p>

<h1 align="center">Borrowed Wings</h1>

<p align="center">
Creative-style flight in survival — paid for with your XP and/or hunger while you fly.<br>
<b>Minecraft 26.3</b> · Fabric and Horizon · client + server
</p>

<p align="center">
<a href="../../releases/latest"><img alt="Latest release" src="https://img.shields.io/badge/download-latest%20release-2ea44f"></a>
<img alt="Minecraft 26.3" src="https://img.shields.io/badge/Minecraft-26.3-62b47a">
<img alt="Fabric" src="https://img.shields.io/badge/loader-Fabric-dbd0b4">
<img alt="Horizon" src="https://img.shields.io/badge/Horizon-wasm%20%7C%20native-5b6ee1">
<img alt="MIT license" src="https://img.shields.io/badge/license-MIT-blue">
</p>

![Flying over a cherry grove, the flight timer next to the hotbar](docs/images/flying.png)

Double jump to take off, just like in creative mode — as long as you can afford it. Hovering
costs a little, travelling and climbing cost more. When the timer next to the hotbar runs out,
you get a warning, sink slowly for 3 seconds, and then gravity takes over.

## Download

Every release has three files. Pick the one for your game:

| Minecraft | Game / loader | File | For |
|---|---|---|---|
| **26.3** | Fabric (Java edition) | `borrowed-wings-fabric-X.Y.Z+mc26.3.jar` | Minecraft Java Edition with Fabric |
| **26.3** | [Horizon](#horizon), WebAssembly | `borrowed-wings-horizon-wasm-X.Y.Z+mc26.3.hmod` | Horizon players: **recommended** |
| **26.3** | [Horizon](#horizon), native | `borrowed-wings-horizon-native-X.Y.Z+mc26.3.hmod` | Horizon, compiled by your launcher |

| Mod version | Minecraft | Horizon build | Download |
|---|---|---|---|
| **1.0.1** (latest) | 26.3 | nightly-2026-11-22 (`f1bb66f`) | [v1.0.1](../../releases/tag/v1.0.1): jar, wasm, native |
| 1.0.0 | 26.3 | – | [v1.0.0](../../releases/tag/v1.0.0): jar only |

Every release is titled *"Borrowed Wings X.Y.Z for Minecraft A.B"* and the file names contain
the Minecraft version (`…+mc26.3.jar` / `…+mc26.3.hmod`), so you can always pick the newest file
for your game version from the [releases page](../../releases). Changes are listed in
[CHANGELOG.md](CHANGELOG.md).

### Horizon build

Horizon build: **nightly-2026-11-22** (`f1bb66f`).

Each Horizon file is made and tested for the Horizon build named in its release (and in the
table above). Newer Horizon builds usually work too; older builds are not supported. Details:
[horizon/README.md](horizon/README.md#horizon-version).

### Required mods (Fabric)

| Mod | Needed | Where |
|---|---|---|
| [Fabric Loader](https://fabricmc.net/use/installer/) 0.20.1+ | yes | client + server |
| [Fabric API](https://modrinth.com/mod/fabric-api) | yes | client + server |
| [YetAnotherConfigLib (YACL)](https://modrinth.com/mod/yacl) 3.9.7+ | yes | client + server |
| [Mod Menu](https://modrinth.com/mod/modmenu) | optional | client (config button in the mod list) |

Always pick the version of each mod that matches your Minecraft version. Horizon needs no other
mods.

## Installation

### Fabric

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.3.
2. Put `borrowed-wings-fabric-….jar`, Fabric API and YACL into your `mods` folder
   (`.minecraft/mods`, or the `mods` folder of your launcher instance).
3. Start the game. In singleplayer that's all.

**Servers:** install the same jar (plus Fabric API and YACL) on the server. Players should have
the mod too: without it they can still fly on the server, but they don't see the flight timer.

### Horizon

[Horizon](https://github.com/rdbtCVS/horizon) is Minecraft 26.3 rewritten in Rust, with its own
mod format (`.hmod`). Borrowed Wings comes in two Horizon variants with the same features; install
**one** of them (both have the mod id `borrowed_wings`):

- **WebAssembly (recommended):** put `borrowed-wings-horizon-wasm-….hmod` into the
  `horizon-mods/` folder of your Horizon instance and enable it in `horizon-mods.txt` (or on the
  Mods page). Nothing is compiled; the mod runs sandboxed.
- **Native:** put `borrowed-wings-horizon-native-….hmod` into `horizon-native-mods/` and build it
  in the Horizon launcher (it compiles the mod against your game; it asks you to trust native
  code, since a native mod runs unsandboxed).

As with Fabric, install the same variant on a server. Without the mod on the client you can still
fly, but you don't see the flight timer. The Horizon variants have no config screen: use the
commands below or edit `config/borrowed_wings.json` (changes on disk apply immediately). The
other differences are listed in [horizon/README.md](horizon/README.md#differences-from-the-fabric-mod).

## How it works

- **Take off** with a double jump, like in creative mode (same speed). Creative and spectator
  mode are not affected.
- **Costs** while flying: a base amount per second (also while hovering) + an amount per block
  sideways + an amount per block upwards. Sinking costs nothing extra.
- **Pay with** XP points (default), hunger, XP first then hunger, hunger first then XP, or both
  at once. XP is charged exactly to the point, no rounding losses.
- **Minimum to take off:** 1 level (XP) or hunger 8 (hunger); hunger never goes below 6, so
  you can still sprint.
- **Running out:** warnings at 10 s and 5 s (text and sound), then 3 s of slow sinking, then
  free fall.
- **Fall damage:** none while flying, and taking off resets your fall distance — catching
  yourself just above the ground works.
- **Restrictions** (each can be turned off): no flying in water or lava, while riding, or for
  5 s after taking damage from mobs or players.

With the default costs, level 30 lasts about **15 minutes of hovering** or about **7 minutes of
travelling**.

| | |
|---|---|
| ![Warning when the flight time is almost used up](docs/images/warning.png) | ![The /flight command shows your status](docs/images/flight-command.png) |
| Warning shortly before the flight ends | `/flight` shows mode, phase and hover time |

## Configuration

Open the config screen with **`/borrowedwings menu`** or through **Mod Menu** (Fabric only).
Everything is also stored in `config/borrowed_wings.json` and can be changed with commands
(saved immediately); the file is the same for Fabric and Horizon.

![Config screen](docs/images/config.png)

Default costs:

| | XP (points) | Hunger (exhaustion) |
|---|---|---|
| per second | 1.5 | 0.3 |
| per block sideways | 0.15 | 0.1 |
| per block upwards | 0.25 | 0.15 |

Units: **XP points** — level 1 costs 7 points, level 30 = 1395 points in total.
**Exhaustion** as in vanilla — 4.0 exhaustion = 1 saturation point or half a hunger shank
(sprinting costs 0.1 per block).

### Commands

| Command | Who | Effect |
|---|---|---|
| `/flight` | everyone | your own status: mode, phase, hover time left |
| `/borrowedwings menu` | everyone | open the config screen (needs the mod on the client; Fabric only) |
| `/borrowedwings mode [<mode>]` | OP | show or set what you pay with: `XP`, `HUNGER`, `XP_THEN_HUNGER`, `HUNGER_THEN_XP`, `BOTH` |
| `/borrowedwings cost` | OP | all costs, current and default, with units |
| `/borrowedwings cost xp\|hunger [<field>] [<value>]` | OP | show or set a cost; fields: `perSecond`, `perBlockHorizontal`, `perBlockUp` |
| `/borrowedwings ban <player>` / `unban <player>` | OP | forbid / allow flying for a player |
| `/borrowedwings bans` | OP | list banned players |
| `/borrowedwings reload` | OP | reload the config file |

## Controls

Flying works like in creative mode (same keys, same speed):

| Action | How |
|---|---|
| Take off | double-tap **Jump** (needs enough XP or hunger, see above) |
| Fly up / down | **Jump** / **Sneak** |
| Fly faster | **Sprint** |
| Stop flying | double-tap **Jump** again, or land on the ground |

## Building from source

### Fabric

Requirements: **JDK 25** (Gradle itself is downloaded by the wrapper).

```bash
git clone https://github.com/JBTastic/borrowed-wings.git
cd borrowed-wings/java
./gradlew build
```

The mod is then in `java/build/libs/borrowed-wings-fabric-<version>+mc<minecraft>.jar`.

### Horizon

Requirements: Rust, rustup and `cargo-horizon-mod` built from the Horizon commit the mod pins
(see [horizon/README.md](horizon/README.md#horizon-version)):

```bash
cargo install --locked --git https://github.com/rdbtCVS/horizon \
    --rev f1bb66f353cf67f2aa4665293fc75c8d91186fc7 cargo-horizon-mod
export HORIZON_SDK_BASE=https://horizon-mirror.nikitagrimm.de
(cd horizon/native && cargo horizon-mod build)   # fetches the SDK, packs the native .hmod
horizon/build-hmods.sh                           # both .hmod files -> horizon/dist/
```

## Tests

```bash
cd java
./gradlew build      # unit tests (JUnit) + server game tests
# client game tests in a virtual display, never on the desktop (Linux, needs xvfb):
env -u WAYLAND_DISPLAY SDL_VIDEODRIVER=x11 xvfb-run -a ./gradlew --no-daemon runClientGameTest
# the same with the finished jar and its dependencies:
env -u WAYLAND_DISPLAY SDL_VIDEODRIVER=x11 xvfb-run -a ./gradlew --no-daemon runProductionClientGameTest
cd ..
(cd rust && cargo test)                          # core logic against spec/
horizon/sync.sh --check                          # the copies in horizon/ are up to date
(cd horizon/native && cargo test)                # Horizon host tests
```

Minecraft uses SDL, which picks Wayland whenever `WAYLAND_DISPLAY` is set and then opens the game
window on the real desktop, even under xvfb. The commands above remove it and force X11, and
`java/build.gradle` does the same for both client test tasks.

README screenshots are made by a client game test:
`BW_SCREENSHOTS=$PWD/../docs/images env -u WAYLAND_DISPLAY SDL_VIDEODRIVER=x11 xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew --no-daemon runClientGameTest`
(in `java/`).

## Project layout

`java/` is the Fabric mod (`core/` = game-independent logic, `src/` = the mod, `src/gametest/` =
game tests), `rust/core/` is the same core logic in Rust, `horizon/` is the Horizon mod
(`native/` = the source and its tests, `wasm/` = the WebAssembly package, a copy made by
`horizon/sync.sh`), `spec/` holds language-independent test cases (JSON) that the Java and Rust
tests run against, `docs/` has the design notes ([PLAN.md](docs/PLAN.md),
[TESTING.md](docs/TESTING.md)).

Releases are built by GitHub Actions: pushing a tag `vX.Y.Z` (matching `mod_version` in
`java/gradle.properties`, `version` in both `horizon/*/horizon-mod.toml` and a section in
`CHANGELOG.md`) builds, tests and publishes the release with all three files.

## Credits

Inspired by Builder's Dream (Lothrazar), HyskExpFly (YkinLing), Flight Mod (ewewukek, MIT)
and Survival Fly (Dillon8775). No code is taken from Survival Fly (All Rights Reserved).

## License

[MIT](LICENSE)
