# Borrowed Wings for Horizon (Rust)

Status: **work in progress, not released yet.**

- `core/`: the game-independent logic, a 1:1 port of `java/core` (XP math, costs, flight
  phases, warnings, combat lock, motion prediction, countdown, HUD text, config file).
  `cargo test` runs it against the same `spec/*.json` test cases as the Java tests.
- The Horizon mod itself (hooks for flight, XP, hunger, HUD) is not written yet. It needs
  Horizon's mod SDK (`cargo horizon-mod`, the `sdk-<build>` releases), which is currently not
  downloadable: the official `horizon-rust/horizon` repository is offline. As soon as the SDK
  is available again, the mod crate goes into `rust/mod/` and its `.hmod` is attached to the
  same `vX.Y.Z` releases as the Fabric jar.

```bash
cd rust
cargo test
```
