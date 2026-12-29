#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
root=$PWD
src=${SYNCTHING_SRC:-$root/out/syncthing}
if [[ ! -d "$src" ]]; then
  git clone --depth 1 --branch v2.2.0 https://github.com/syncthing/syncthing.git "$src"
fi
cd "$src"
test "$(git rev-parse HEAD)" = 4c7658921531133bfcb7f73679bf4263555d5332
test -z "$(git status --porcelain)"
export GOOS=android GOARCH=arm64 CGO_ENABLED=0
go build -trimpath -buildvcs=false -tags noassets,noupgrade -ldflags="-checklinkname=0 -s -w -X github.com/syncthing/syncthing/lib/build.Version=v2.2.0" -o "$root/out/libsyncthingnative.so" ./cmd/syncthing
