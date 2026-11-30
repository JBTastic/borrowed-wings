# Borrowed Wings core in Rust

- `core/`: the game-independent logic, a 1:1 port of `java/core` (XP math, costs, flight
  phases, warnings, combat lock, motion prediction, countdown, HUD text, config file).
  `cargo test` runs it against the same `spec/*.json` test cases as the Java tests, plus the
  exact text of the written config file (`core/tests/golden/`).
- The Horizon mod that uses it is in [`../horizon`](../horizon/README.md) (native and
  WebAssembly package). `horizon/sync.sh` copies `core/src` into the mod as `src/logic/`,
  because a mod package must be self-contained. That is why the modules refer to each other
  with `super::` (not `crate::`) and reach JSON through the `json` alias in `lib.rs`
  (`serde_json` here, `mod_api::serde_json` in the mod), and why the config file is written
  by hand instead of with a serde derive. After changing `core/src`, run `horizon/sync.sh`
  (CI checks it with `--check`).

```bash
cd rust
cargo test
cargo clippy --all-targets -- -D warnings
```
