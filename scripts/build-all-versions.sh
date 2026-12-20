#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
if [[ ${1:-} == --use-pinned-pack ]]; then
    python3 scripts/fetch-pack.py
    shift
    set -- -PpackMods=build/pack-mods "$@"
fi
exec ./gradlew distMod "$@"
