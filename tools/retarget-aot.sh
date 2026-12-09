#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Compiles a built runtime's boot image again for another app's stable path (runtime/make-aot.sh), so one
# runtime can serve a package whose app id differs from the one it was built for:
#   tools/retarget-aot.sh <runtime dir> <stable path>
#   e.g. tools/retarget-aot.sh runtime/dist/runtime-armv7 /tmp/org.csweb.tv/rt
# The slim package (docs/runtime/download.md) is org.csweb.tv, but runtime-armv7 is built for the
# legacy package (/tmp/org.csweb.tv.legacy/rt). ART records the boot class path under that path, and the
# launcher starts a runtime whose AOT.json names another path without its boot image (much slower).
# Rewrites boot/, csweb/oat/, AOT.json and MANIFEST.json in <runtime dir>; nothing else changes. Needs docker.
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
[[ $# == 2 ]] || { echo "usage: $0 <runtime dir> <stable path>" >&2; exit 2; }
DIST=$(cd "$1" && pwd); STABLE=$2
name=$(basename "$DIST")
[[ $name == runtime-* ]] || { echo "retarget-aot: $1: the directory must be named runtime-<arch>" >&2; exit 2; }
ARCH=${name#runtime-}
[[ $STABLE == /tmp/*/rt ]] || { echo "retarget-aot: stable path must be /tmp/<app id>/rt" >&2; exit 2; }
[[ -f $DIST/AOT.json ]] || { echo "retarget-aot: $DIST has no AOT.json (built without AOT)" >&2; exit 2; }
if python3 -I -c 'import json,sys; sys.exit(json.load(open(sys.argv[1]))["stable_path"] != sys.argv[2])' \
    "$DIST/AOT.json" "$STABLE"; then
    echo "retarget-aot: $DIST is already compiled for $STABLE"
    exit 0
fi
# make-aot.sh works on /p/runtime/dist/runtime-<arch>: mount only that directory and the script.
docker run --rm -v "$DIST":/p/runtime/dist/"$name" -v "$ROOT/runtime/make-aot.sh":/p/runtime/make-aot.sh:ro \
    alpine:edge sh /p/runtime/make-aot.sh "$ARCH" "$STABLE"
python3 "$ROOT/runtime/make_dist.py" --manifest "$DIST"
echo "retarget-aot: $DIST compiled for $STABLE"
