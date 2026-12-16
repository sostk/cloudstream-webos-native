#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Builds Lightwebview's lwv-host (the engine behind android.webkit.WebView) for the TV into build/webview/,
# where apps/csweb-tv packages it from. Needs the webOS NDK.
#   tools/build-webview-host.sh <NDK dir>
set -euo pipefail
NDK=${1:?the arm-webos-linux-gnueabi_sdk-buildroot directory}
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMMIT=9a68482c94bdbf1a8738eee33a1803eb55077b5e
SRC="$ROOT/build/webview-src"; OUT="$ROOT/build/webview"
[ -d "$SRC" ] || git clone -q https://github.com/sostk/Lightwebview "$SRC"
git -C "$SRC" cat-file -e "$COMMIT" 2>/dev/null || git -C "$SRC" fetch -q origin
git -C "$SRC" checkout -q -f "$COMMIT"
git -C "$SRC" clean -qfd src include tools tests
(cd "$SRC" && tools/fetch-deps.sh)
cmake -S "$SRC" -B "$SRC/build-tv" -DCMAKE_TOOLCHAIN_FILE="$NDK/share/buildroot/toolchainfile.cmake" \
    -DLWV_BUILD_TESTS=OFF -DLWV_BUILD_RENDER=OFF -DCMAKE_EXE_LINKER_FLAGS="-static-libstdc++ -static-libgcc"
cmake --build "$SRC/build-tv" -j"$(nproc)" --target lwv-host
mkdir -p "$OUT/licenses"
"$NDK/bin/arm-webos-linux-gnueabi-strip" -o "$OUT/lwv-host" "$SRC/build-tv/lwv-host"
cp "$SRC/LICENSE" "$OUT/"
cp "$SRC/third_party/quickjs/LICENSE" "$OUT/licenses/quickjs.txt"
cp "$SRC/third_party/lexbor/LICENSE" "$OUT/licenses/lexbor.txt"
cp "$SRC/third_party/curl/COPYING" "$OUT/licenses/curl.txt"
