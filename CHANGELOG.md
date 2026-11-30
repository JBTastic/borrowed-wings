# Changelog

All notable changes. Versions follow [semantic versioning](https://semver.org); every
release says which Minecraft version it is for and, for the Horizon files, which Horizon build
they are made and tested for (newer builds usually work, older ones are not supported).

## [1.0.1] - 2026-11-30

Minecraft **26.3**: Fabric (Java edition) and Horizon.
Horizon build: nightly-2026-11-22 (`f1bb66f`).

- File names now follow the common `name-loader-version+mcX` scheme (as Fabric API, Sodium,
  Lithium, Iris and YACL do): `…-fabric-1.0.1+mc26.3.jar`, `…-horizon-wasm-1.0.1+mc26.3.hmod`,
  `…-horizon-native-1.0.1+mc26.3.hmod`.
- Java packages moved from `io.github.jbtastic` to `de.jbtastic`; mod ids, config files and
  saved data are unchanged.
- Fixed a crash at start-up when Borrowed Wings and Bottomless Pockets are installed together
  (both nested a library with the same id).
- Horizon (Minecraft 26.3 in Rust): the mod as two `.hmod` packages, WebAssembly (recommended,
  `horizon-mods/`) and native (`horizon-native-mods/`, compiled by the launcher). Same flight
  rules, config file, commands and HUD; no config screen. Differences: `horizon/README.md`.
- Every release now has three files: Fabric jar, Horizon wasm and Horizon native.

## [1.0.0] - 2026-11-30

Minecraft **26.3**: Fabric (Java edition).

First release.

- Creative-style flight in survival (double jump), paid with XP points, hunger or both
  (five modes), charged per second plus per block sideways and per block upwards.
- Exact XP accounting (no rounding losses), minimum level/hunger to take off.
- Warnings at 10 s and 5 s (text + sound), then 3 s of slow sinking and free fall.
- No fall damage while flying; taking off resets the fall distance.
- Restrictions (each can be turned off): water, lava, riding, 5 s combat lock.
- HUD timer next to the hotbar that settles about 1 s after you change how you fly.
- Config screen (YACL, also through Mod Menu), config file and admin commands
  (`/flight`, `/borrowedwings ...`), player bans.
