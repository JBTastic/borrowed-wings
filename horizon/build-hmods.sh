#!/usr/bin/env bash
# Builds the two Horizon packages and copies them, with release names, into <out dir>
# (default: horizon/dist):
#   borrowed-wings-horizon-native-<version>+mc<game>.hmod  source package; the player's
#       launcher compiles it (`horizon-launcher native-build`), nothing is compiled here
#   borrowed-wings-horizon-wasm-<version>+mc<game>.hmod    mod.wasm, built here with the
#       SDK's pinned Rust toolchain (installed through rustup on first use)
# Needs `cargo-horizon-mod` of the pinned Horizon build on PATH and HORIZON_SDK_BASE set.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
out=$(mkdir -p "${1:-$here/dist}" && cd "${1:-$here/dist}" && pwd)
: "${HORIZON_SDK_BASE:?set HORIZON_SDK_BASE (for example https://horizon-mirror.nikitagrimm.de)}"

field() { grep "^$1 *=" "$2" | head -1 | cut -d'"' -f2; }
version=$(field version "$here/native/horizon-mod.toml")
game=$(field game "$here/native/horizon-mod.toml")
if [[ "$(field version "$here/wasm/horizon-mod.toml")" != "$version" ]]; then
    echo "horizon/native and horizon/wasm have different versions in horizon-mod.toml" >&2
    exit 1
fi

"$here/sync.sh" --check
(cd "$here/native" && cargo horizon-mod build)
(cd "$here/wasm" && cargo horizon-mod build --wasm)

cp "$here/native/target/horizon-mod/borrowed_wings.hmod" "$out/borrowed-wings-horizon-native-$version+mc$game.hmod"
cp "$here/wasm/target/horizon-mod/borrowed_wings.hmod" "$out/borrowed-wings-horizon-wasm-$version+mc$game.hmod"
ls -l "$out"/borrowed-wings-"$version"-mc"$game"-horizon-*.hmod
