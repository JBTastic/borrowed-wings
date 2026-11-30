# Borrowed Wings for Horizon

A port of the Fabric mod in [`../java`](../java) to [Horizon](https://github.com/rdbtCVS/horizon),
the Rust reimplementation of Minecraft, for **Minecraft 26.3**, made for Horizon build
**nightly-2026-11-22** (`f1bb66f`, see [Horizon version](#horizon-version)). One source, two
packages:

| Package | Folder | What's inside | Installed into |
|---|---|---|---|
| **WebAssembly** (recommended for players) | `wasm/` | `mod.wasm`, built here, plus its sources; runs sandboxed, nothing to compile | `horizon-mods/`, then enabled in `horizon-mods.txt` |
| **Native** | `native/` | Rust sources; the launcher compiles them against the game | `horizon-native-mods/`, built by the launcher |

Both have the same mod id (`borrowed_wings`) and behaviour; install one of them, not both.

## Horizon version

Horizon has no stable mod ABI: a package is made for one Horizon build, its **pin**. Both
packages pin **nightly-2026-11-22** (commit `f1bb66f353cf67f2aa4665293fc75c8d91186fc7`):

| File | Key | Read by |
|---|---|---|
| `native/horizon-mod.toml` | `[native] horizon` | the launcher, which compiles the native package for this build |
| `wasm/Cargo.toml` | `sdk` under `[package.metadata.horizon]` | `cargo horizon-mod build --wasm`, which builds `mod.wasm` against this build's SDK |
| `native/Cargo.toml` | `sdk` under `[package.metadata.horizon]` | nobody; kept equal to the pin above |

The workflows read the pin from `native/horizon-mod.toml` and fail when a `Cargo.toml` pins
another build. The release notes name the build the way Horizon does, `nightly-<date> (<short
sha>)`, or the short sha when no Nightly shipped it; the CHANGELOG names it for every release.

**Compatibility rule:** the Horizon files of a release are made and tested for the Horizon build
that release names. Newer builds usually work too (`cargo horizon-mod fits <file.hmod> --build
<build>` checks a package against another build). Older builds are not supported: a mod version
may use API calls or rely on fixes that an older build does not have.

Moving the pin to a newer build (`<build>` is `nightly-YYYY-MM-DD`, `nightly` or a commit sha):

```bash
(cd horizon/native && cargo horizon-mod update --horizon <build>)   # prints what the move breaks
(cd horizon/wasm && cargo horizon-mod update --horizon <build>)
```

Then run `horizon/sync.sh`, install `cargo-horizon-mod` of the new commit (`cargo install ... --rev <sha>`,
and the same sha in the build commands here and in the main README), run the tests, check the
mod in the game, and name the new build in the CHANGELOG entry of the next release. CI builds its
`cargo-horizon-mod` from the pin by itself.

## Layout

```
horizon/
  sync.sh            copies the shared code into both packages (sync.sh --check: CI)
  build-hmods.sh     builds both .hmod files with release names into horizon/dist/
  native/            the development package: the source of truth for the mod, and the tests
    horizon-mod.toml   [native] pins the game, Horizon and horizon-mixins commits
    Cargo.toml         only dependency: horizon-mod-api from the fetched SDK (.horizon/sdk/)
    src/lib.rs         the hooks
    src/flight.rs      flight controller (Java: FlightController, PlayerFlight, XpBridge)
    src/commands.rs    /flight and /borrowedwings (Java: FlightCommands, ConfigEdits, Units)
    src/config.rs      config/borrowed_wings.json (Java: ConfigManager)
    src/client.rs      HUD timer next to the hotbar (Java: ClientFlightState, FlightHud)
    src/net.rs         status payload server -> client (Java: FlightStatusPayload)
    src/world.rs       the game as the controller sees it, and its Horizon implementation
    src/logic/         GENERATED copy of rust/core/src (core logic, tested against spec/)
    src/*_tests.rs     host tests; fake_world.rs is the in-memory test world
    assets/            translations (en_us, de_de)
  wasm/              GENERATED copies of native/src and native/assets, own manifest + Cargo.toml
```

**Why copies?** A package must be self-contained: the launcher refuses path dependencies that
leave the mod folder, a path dependency inside the mod would move the native build off the
plain API route (it then needs a Cargo registry build and the player's consent), and the wasm
build stages the package folder on its own. So `rust/core` stays the one place where the core
logic is written and tested, `horizon/native/src` the one place for the mod, and `sync.sh`
copies them. The core reaches `serde_json` through `mod_api` (`use mod_api::serde_json as json`
in the generated `logic/mod.rs`), so neither package has a registry dependency of its own.

## Building and testing

```bash
export HORIZON_SDK_BASE=https://horizon-mirror.nikitagrimm.de
# cargo-horizon-mod of the pinned build, once:
cargo install --locked --git https://github.com/rdbtCVS/horizon \
    --rev f1bb66f353cf67f2aa4665293fc75c8d91186fc7 cargo-horizon-mod

cd horizon/native
cargo horizon-mod build    # fetches the SDK into .horizon/sdk/ and packs the source .hmod
cargo test                 # host tests: mod_api::testing + an in-memory world
cargo clippy --all-targets -- -D warnings
cargo horizon-mod check    # the mod against the SDK surface (needs rustup's wasm32 target)

cd ..
./sync.sh                  # after changing rust/core or native/
./build-hmods.sh           # both packages -> horizon/dist/
```

`cargo horizon-mod build --wasm` (in `wasm/`) installs the SDK's pinned Rust toolchain (1.99.1,
with `rust-src` and `wasm32-unknown-unknown`) through rustup on first use, writes `mod.wasm`
and a `[wasm]` table (its hash) into `wasm/horizon-mod.toml`. Both are build outputs: don't
commit the `[wasm]` table.

The native package is never compiled for the game here: that only happens in the player's
launcher (`horizon-launcher native-build`). `cargo check`/`test`/`clippy` compile it against
the same API crate on the host, and `cargo horizon-mod check` checks every API item it uses
against the pinned build's surface.

### What the tests cover

- `rust/core`: the `spec/*.json` cases (the same as the Java JUnit tests) plus the exact text of
  the config file.
- `horizon/native` (67 tests): the Java game tests ported to an in-memory world (hover costs
  exactly 15 XP points in 10 s, empty XP sinks then falls, warnings at 10 s and 5 s, water,
  lava, riding, ban, hunger modes, combat lock, fall damage rules, creative ignored, status
  every 10 ticks), every command with its exact output (units, German decimal comma, bans),
  the config file (defaults written when missing, warnings, reload), the HUD (position on the
  hotbar side without the offhand, colours, countdown), and the hooks through Horizon's
  `mod_api::testing` (`FakeHost`, `dispatch_register_commands`, `dispatch_run_mod_command`,
  `dispatch_register_configs`, `dispatch_register_gui_layers`) and the payload's wire layout.
- Not tested: anything in the running game. The adapter `world.rs` (`HostWorld`) that maps the
  controller onto `ServerHost` is compiled and checked against the API but not exercised,
  because `FakeHost` does not model abilities, XP, food, positions or effects.

## Install

- **WebAssembly:** put `borrowed-wings-horizon-wasm-….hmod` into `horizon-mods/` and enable it in
  `horizon-mods.txt` (or on the Mods page).
- **Native:** put `borrowed-wings-horizon-native-….hmod` into `horizon-native-mods/` and build it
  in the launcher (it asks for permission to compile native code).

Like the Fabric mod it belongs on the client and the server (singleplayer: just once). Without
it on the client you can still fly on the server, but you don't see the flight timer.

## Differences from the Fabric mod

Same flight rules, costs, payment modes, warnings, sinking, restrictions, combat lock, config
file (`config/borrowed_wings.json`, same fields, same layout, same defaults), commands and HUD.
What differs, and why:

| Fabric mod | Horizon | Reason |
|---|---|---|
| Config screen (YACL), Mod Menu button, `/borrowedwings menu` opens it | No config screen. `/borrowedwings menu` answers that there is none and points to the commands and the config file | YACL and Mod Menu are Java libraries. Horizon's own settings page (Options > Mods) only has toggles, choices, sliders and colours, stored per key in its own folder, not number fields in the shared JSON file; a hand-built screen is not part of this port |
| Admin command results are also sent to other operators (`sendSuccess(..., true)`) | Only the player (or console) who ran the command sees the result | `Commands::feedback` only reaches the command's source |
| Command errors are red error messages and the command fails | Same text in red, but sent as normal feedback; the command counts as run | The API has no failure feedback for mod commands |
| `<xpPoints>`/`<exhaustion>` are Brigadier double arguments (0 to 1000) | A mod argument type with the same range and the same vanilla messages | Horizon's `number` kind has no bounds; clients see the argument as a word (no client-side red highlighting while typing) |
| Taking XP also lowers `totalExperience` (the death screen score) | Level and progress are set exactly; `totalExperience` is not lowered | No setter for the total in the API |
| Fall damage while allowed but not flying: mixin on `Player.causeFallDamage` | `player_flyable_fall` (fires when vanilla skipped the damage because of `mayfly`) applies vanilla's damage (`floor((distance + 1e-6 - safe_fall_distance) * multiplier * fall_damage_multiplier)`) as `minecraft:fall` with the small/big fall sound | No mixins on the API route (and none at all on wasm). Not done: the block's landing sound, the `fall_one_cm` statistic and the impact-position clamp of vanilla's landing |
| Combat lock checks `source.getEntity() instanceof LivingEntity` when the hit happens | The hit is noted in `living_damage_post` and checked at the end of the tick; an attacker that is gone by then (an exploded creeper) counts as living | The damage hook only gets a level host, without entity lookups. Same lock timing as the Java mod |
| Config warnings in the game log | Written to standard error (`[Borrowed Wings] [Config] ...`); on wasm they are not visible | A mod on the plain API route has no logger crate (`log` would be a registry dependency) |
| Config changes on disk need `/borrowedwings reload` | Also applied automatically when the file changes | Horizon watches registered config files (`config_reloading`); `/borrowedwings reload` still works |
| Translations: `assets/borrowed_wings/lang` | Same files plus one key (`command.borrowed_wings.menu_unavailable`) | |

Checked in the game (wasm package, Horizon nightly-2026-11-22 (`f1bb66f`), singleplayer): take-off by double
jump in survival, the HUD timer right of the hotbar and its warning colours, the XP costs per
second, per block sideways and upwards, the warnings at 10 s and 5 s, sinking with slow falling,
free fall and vanilla fall damage afterwards (`player_flyable_fall` does fire for a survival
player whose `mayfly` the mod set), catching a fall by taking off, water, combat lock and ban
restrictions, `/flight` and every `/borrowedwings` command. The status payload has the Fabric
mod's channel and body (`borrowed_wings:status`: VarInt phase, three floats); a Fabric client on
a Horizon server (or the other way round) was not tried.

### Native and WebAssembly

The code only uses API calls that exist on both (`cargo horizon-mod check` and the wasm build
both pass). The wasm variant runs in the game's sandbox with its time and memory limits; its
config warnings on standard error are not shown anywhere. Otherwise they behave the same.
