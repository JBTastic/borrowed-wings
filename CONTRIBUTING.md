# Contributing to Borrowed Wings

Borrowed Wings is one mod in two implementations: a Fabric mod in Java (`java/`) and a Horizon
mod in Rust (`horizon/`). Both share their core logic through language-independent test cases
(`spec/`). A change to the behaviour should reach both, with the same test cases.

## Prerequisites

- **JDK 25.** Gradle itself is downloaded by the wrapper (`java/gradlew`).
- **Rust** (stable, with `cargo`) for `rust/` and the Horizon host tests.
- **Xvfb** (`xvfb-run`) for the client game tests, which must never open a window on your desktop.
- **rustup**, only to build the Horizon WebAssembly package: `cargo horizon-mod build --wasm`
  installs the SDK's pinned toolchain (Rust 1.99.1 with `rust-src` and `wasm32-unknown-unknown`)
  through it, and `cargo horizon-mod check` needs the `wasm32-unknown-unknown` target.
- **`cargo-horizon-mod`** of the pinned Horizon build, and the SDK mirror (see
  [Building](#building)).

## Building

### Fabric mod

```bash
cd java
./gradlew build
```

The jar is `java/build/libs/borrowed-wings-fabric-<version>+mc<minecraft>.jar`. It contains
`core` as a nested jar.

### Horizon packages

```bash
# once: cargo-horizon-mod of the pinned Horizon build (see "Horizon pin")
cargo install --locked --git https://github.com/rdbtCVS/horizon \
    --rev f1bb66f353cf67f2aa4665293fc75c8d91186fc7 cargo-horizon-mod
export HORIZON_SDK_BASE=https://horizon-mirror.nikitagrimm.de

(cd horizon/native && cargo horizon-mod build)   # fetches the SDK into .horizon/sdk/, packs the native .hmod
horizon/sync.sh                                  # after changing rust/core or horizon/native
horizon/build-hmods.sh                           # both .hmod files -> horizon/dist/
```

`build-hmods.sh` writes `borrowed-wings-horizon-native-<version>+mc<game>.hmod` (the sources;
packing compiles nothing, the player's launcher compiles them) and
`borrowed-wings-horizon-wasm-<version>+mc<game>.hmod` (`mod.wasm`, compiled here). The wasm build
also writes a `[wasm]` table into `horizon/wasm/horizon-mod.toml`; it is a build output, do not
commit it.

## Running the tests

```bash
cd java
./gradlew build                  # JUnit (java/core, against spec/) + server game tests
env -u WAYLAND_DISPLAY SDL_VIDEODRIVER=x11 xvfb-run -a ./gradlew --no-daemon runClientGameTest
cd ..
(cd rust && cargo test --locked)                 # Rust core against spec/
horizon/sync.sh --check                          # the copies in horizon/ are up to date
(cd horizon/native && cargo test --locked)       # Horizon host tests (needs the fetched SDK)
```

- **JUnit** (`java/core`): the game-independent logic, no Minecraft needed. Runs in seconds.
- **Server game tests** (`fabric-gametest`, `java/src/gametest`): a real world without graphics,
  part of `./gradlew build`. They use their own survival test player (`TestPlayers`), because
  vanilla's mock player is fixed in creative mode.
- **Client game tests** (`fabric-client-gametest-api-v1`): start a real client, create worlds or
  a dedicated server, press keys and take screenshots. Run them **only** with the command above.
  Minecraft uses SDL, which picks Wayland whenever `WAYLAND_DISPLAY` is set and then opens the
  game window on the real desktop, even under xvfb; the command removes it and forces X11, and
  `java/build.gradle` does the same for the client test tasks. Screenshots end up in
  `java/build/run/clientGameTest/screenshots/`.
- **Rust core** (`rust/core/tests`): the same `spec/*.json` cases as JUnit, plus the exact text of
  the written config file (`rust/core/tests/golden/`).
- **Horizon host tests** (`horizon/native`): the Java game tests ported to an in-memory world,
  every command, the config file, the HUD, and the hooks through Horizon's `mod_api::testing`.
  What they cover: [horizon/README.md](horizon/README.md#what-the-tests-cover).

Before a pull request, also run clippy as CI does:
`cargo clippy --locked --all-targets -- -D warnings` in `rust/` and in `horizon/native/`, and
`cargo horizon-mod check` in `horizon/native/` (the mod against the pinned SDK surface).

The README screenshots come from `ScreenshotClientGameTest` (in `java/`):

```bash
BW_SCREENSHOTS=$PWD/../docs/images env -u WAYLAND_DISPLAY SDL_VIDEODRIVER=x11 xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew --no-daemon runClientGameTest
```

## Project layout

```
java/            the Fabric mod (Gradle, Loom)
  core/          game-independent logic: costs, XP math, flight phases, rules, HUD text, config (JUnit)
  src/main/      the mod: server tick, abilities, commands, config file, payloads, mixins
  src/client/    HUD timer, config screen (YACL), Mod Menu entry
  src/gametest/  server and client game tests
rust/core/       the same core logic in Rust, a 1:1 port of java/core
horizon/         the Horizon mod (see horizon/README.md)
  native/        the source of truth for the mod, and its host tests
  wasm/          the WebAssembly package: a generated copy of native/ (horizon/sync.sh)
spec/            shared test cases (JSON), read by the Java and the Rust tests
docs/images/     README images
```

`spec/` describes the behaviour independently of the language (see [spec/README.md](spec/README.md)).
New shared behaviour gets its test cases there first; then both `java/core` and `rust/core` must
pass them. `rust/core/src` is copied into `horizon/native/src/logic/` and from there into
`horizon/wasm/` by `horizon/sync.sh`, because a Horizon package must be self-contained; edit
`rust/core` and `horizon/native`, never the copies, and run `horizon/sync.sh` afterwards (CI
checks it with `--check`).

## Design notes

- **Server authoritative.** Only the server allows flying (`mayfly`) and charges for it, so the
  jar must be installed on the server. Clients without the mod can still fly, but see no timer.
- **Flight is vanilla creative flight** (double jump, speed, keys); the mod only decides when it
  is allowed and charges for it, every tick, with a fractional accumulator against rounding losses.
- **Exact XP.** Vanilla stores the progress inside a level as a `float`, so
  `giveExperiencePoints(-n)` loses points. The mod keeps the total points as an integer
  (`XpAccount`) and sets level and progress from it (`XpBridge`).
- **Remaining time** is estimated from the steady speed the player is heading for, predicted from
  the last ticks of movement (`MotionPredictor`, `spec/estimate.json`), so the timer settles about
  1 s after a change. The client counts down smoothly by itself (`CountdownSmoother`,
  `spec/countdown.json`).
- **Default costs** sit between the reference mods: hovering while building is cheap, travelling
  costs more. With creative speeds (about 10.9 blocks/s sideways, 21.6 sprinting, 7.5 climbing):

  | Flight | XP per second | Level 30 lasts |
  |---|---|---|
  | Hovering | 1.5 points | 15.5 min |
  | Flying | 3.1 points | 7.4 min |
  | Sprint flying | 4.7 points | 4.9 min |
  | Climbing | 3.4 points | 6.9 min |

  With hunger (full bar and saturation down to the floor of 6 = 136 exhaustion): hovering about
  7.5 min, flying about 1:40 min, sprint flying about 55 s.
- **Fall damage:** none while flying; taking off resets the fall distance. The 3 s sinking phase
  does not count; the fall distance counts from free fall on.

## Code style

- Keep the Java and the Rust core in step: same names, same structure, same `spec/` cases.
- Java: tabs for indentation.
- Rust: rustfmt style; `cargo clippy --all-targets -- -D warnings` must pass.
- Comments, commit messages and documentation in English. User-facing texts go into the language
  files (`en_us.json` and `de_de.json`; the Horizon packages have their own copies).
- Write the test first: a failing case in `spec/`, JUnit or a game test, then the code.

## Horizon pin

Horizon has no stable mod ABI: a package is made for one Horizon build, its **pin**. The pin is
the full commit sha in:

| File | Key | Read by |
|---|---|---|
| `horizon/native/horizon-mod.toml` | `[native] horizon` | the launcher, which compiles the native package for this build |
| `horizon/wasm/Cargo.toml` | `sdk` under `[package.metadata.horizon]` | `cargo horizon-mod build --wasm` |
| `horizon/native/Cargo.toml` | `sdk` under `[package.metadata.horizon]` | nobody; kept equal to the pin |

The workflows read the pin from `horizon/native/horizon-mod.toml`, build `cargo-horizon-mod`
from that commit, and fail when a `Cargo.toml` pins another build. Every release names the
build its `.hmod` files are made and tested for; newer builds usually work, older ones are not
supported ([horizon/README.md](horizon/README.md#horizon-version)).

To move the pin (`<build>` is `nightly-YYYY-MM-DD`, `nightly` or a commit sha):

```bash
(cd horizon/native && cargo horizon-mod update --horizon <build>)   # prints what the move breaks
(cd horizon/wasm && cargo horizon-mod update --horizon <build>)
horizon/sync.sh
```

Then install `cargo-horizon-mod` of the new commit (`cargo install ... --rev <sha>`), update
that sha in [Building](#horizon-packages), run all tests, check the mod in the game, and name the
new build in the CHANGELOG entry of the next release.

## Releases

1. Set the new version `X.Y.Z` in `java/gradle.properties` (`mod_version`),
   `horizon/native/horizon-mod.toml` and `horizon/wasm/horizon-mod.toml` (`version`).
2. Add a section `## [X.Y.Z] - YYYY-MM-DD` to `CHANGELOG.md`, with the Minecraft line and
   `Horizon build: nightly-<date> (<short sha>)` below the heading, and update the download table
   in `README.md`.
3. Commit, then create a **signed** tag and push it:
   `git tag -s vX.Y.Z -m "Release X.Y.Z" && git push origin vX.Y.Z`.
   Release tags are signed with the maintainer's GPG key (`3683A1222399FD44`, also on the
   maintainer's GitHub account); commits are not. Check a tag with `git tag -v vX.Y.Z`.

Pushing the tag runs `.github/workflows/release.yml`. It checks that the tag matches all three
versions and that the CHANGELOG has the section, runs the tests, builds the jar and both `.hmod`
files, and publishes a GitHub release titled *"Borrowed Wings X.Y.Z for Minecraft A.B"*. The
notes list the three files, the Horizon build (read from the pin), the Fabric requirements, the
Horizon install notes and the CHANGELOG section. `build.yml` builds and tests every push and pull
request.

If the Horizon job cannot run in CI, build the `.hmod` files by hand
(`HORIZON_SDK_BASE=https://horizon-mirror.nikitagrimm.de horizon/build-hmods.sh`) and attach
them: `gh release upload vX.Y.Z horizon/dist/*.hmod`.

Every release also gets `SHA256SUMS.txt` and, while the repository is public, a build provenance
attestation (`gh attestation verify <file> --repo JBTastic/borrowed-wings`). The release notes explain both to
players under "Verify your download".

## Bugs and pull requests

- **Bugs:** open an issue with the mod version and file (Fabric jar, Horizon wasm or native),
  the Minecraft version, for Horizon the Horizon build, other installed mods, steps to
  reproduce, and the log (`logs/latest.log` on Fabric).
- **Pull requests:** keep them focused, against `main`. Add or update tests (in `spec/` for
  shared behaviour), keep Java and Rust in step, run all tests above, and describe changes that
  players notice in `CHANGELOG.md`. CI must be green.
