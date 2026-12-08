# The plugin runtime as a download (combined slim package)

Status: 2026-12-08. 64-bit only version (2026-12-07): tested on the host and on the LG C1 (webOS
6.5.3). Combined version (2026-12-08): built and tested on the host; **not yet run on a TV**.

Releases carry three packages:

| Package | Id | For | Runtime |
|---|---|---|---|
| full | `org.csweb.tv` | 64-bit-kernel TVs | `runtime-aarch64/` inside (~99 MB ipk) |
| legacy (full) | `org.csweb.tv.legacy` | 32-bit-kernel TVs (webOS 4.x and similar) | `runtime-armv7/` and libcurl inside |
| slim | `org.csweb.tv` | every TV | downloaded on first start (~25 MB ipk) |

The slim package checks the TV's kernel on the first start that finds no runtime. It downloads
`runtime-aarch64` on a 64-bit kernel (75 MB) or `runtime-armv7` on a 32-bit one (`armv7l`,
`armv8l`; 73 MB), checks it and keeps it. Plugins run in exactly the runtime the matching full package
carries: the archives are packed from the same `runtime/dist/runtime-<arch>`. It shares the full
package's id, so the two replace each other; the legacy package stays a separate app.

## What differs between TVs, and where it is decided

Everything that used to be `#ifdef CSWEB_LEGACY` and matters at run time is now decided at run time,
in every package:

- **ART options:** `runtime_launcher.cpp` looks at the runtime's loader. An armv7 runtime
  (`ld-musl-armhf.so.1`) gets `-Xint` and the `BOOTCLASSPATH` environment variable; an aarch64 one
  gets neither.
- **Video plane id:** `StarfishOptions::app_id` is the package's own id (`CSWEB_APP_ID`), which is
  what `$APPID` holds.
- **Runtime log mode 0640** (readable by the Dev Manager account) and the **SDL
  `wl_webos_foreign` guard** (`docs/legacy-playback.md`) are in every TV build.
- **libcurl:** the slim package carries the legacy package's libcurl (mbedTLS, static) in
  `curl-fallback/`, deliberately not in `lib/`. `app/curl_fallback.cpp` runs in `main()` before the
  kit starts. If the TV's `libcurl.so.4` loads, it is used, as in the full package. If not (firmware
  before webOS 5.3.1), the package's copy is loaded by path, and the kit's later `dlopen` by name gets
  it, because the dynamic loader matches loaded libraries by SONAME. The log says which:
  `net: the TV's libcurl` or `net: the package's libcurl …`. Its CA bundle is
  `curl-fallback/ca-bundle.pem`, at the path compiled in for an install in `/media/developer`.
- **TorrServer:** armv7 in the slim package, since every TV runs 32-bit ARM programs (the app itself
  is one). The full package keeps arm64.

Still build-time: the app id and title of the legacy package, and its bundled libcurl in `lib/`.

## How it works

- **Build:** `-DCSWEB_RUNTIME_DOWNLOAD=ON` (not with `CSWEB_LEGACY`) leaves the runtime out of the
  package. At configure time, `tools/pack_runtime.py` packs `runtime/dist/runtime-aarch64` and, when
  it exists, `runtime/dist/runtime-armv7` as
  `build/<preset>/runtime-archive/runtime-<arch>-<first 16 hex of SHA-256>.tar.gz`. Without the armv7
  runtime the package serves 64-bit TVs only (a warning at configure, and in the release notes). It
  also writes a header with a table of each archive's SHA-256, size, unpacked size and URL, which is
  compiled into the app. The
  archive is reproducible: the same runtime always gives the same bytes and the same name.
- **URL:** `CSWEB_RUNTIME_URL_BASE`, by default
  `https://github.com/sostk/cloudstream-webos-native/releases/download/v<CSWEB_VERSION>`. The release
  workflow publishes the archives in that release. Test overrides (environment variables):
  - `CSWEB_RUNTIME_URL_BASE` replaces where the archives are fetched from; the SHA-256 check still
    applies.
  - `CSWEB_RUNTIME_MACHINE` replaces `uname -m`. For example, `armv7l` makes a 64-bit TV take the
    armv7 runtime.
  - `CSWEB_FORCE_CURL_FALLBACK=1` skips the TV's libcurl.
- **First start** (`ui/screens/RuntimeSetupScreen`, `runtime/runtime_install.cpp`):
  1. Picks the archive for `uname -m` and checks the TV. A kernel this package has no runtime for (a
     32-bit TV, when built without armv7) is told to install CSWeb TV Legacy. An app folder that cannot be written (e.g. a read-only `/media/cryptofs` install) is told
     to install the full package. Too little free space is reported with the numbers, and a retry is
     offered.
  2. Downloads with the kit's `HttpStream`, which resumes and reconnects (7 attempts). The bytes are
     hashed and unpacked in one pass into `<app>/.wnk-state/runtime/.staging-<id>/`.
  3. Moves the staging folder into place as `<app>/.wnk-state/runtime/<id>/`, but only when the size
     and SHA-256 match the values built in and the archive ended properly. A marker file with the full
     SHA-256 then marks the runtime complete.
  4. Starts the runtime and carries on to the normal setup or profiles.
- **Back to the full package:** a full package that finds `.wnk-state/runtime` on start removes it, so
  the downloaded copy does not keep ~180 MB.
- **Later starts** find `<id>/.csweb-runtime` with the right hash and start at once. An update whose
  runtime did not change downloads nothing. One whose runtime changed downloads the new archive and
  then removes the old one.
- **Where:** `.wnk-state` is the one folder a Developer Mode or Homebrew Channel app can write (kit
  `tools/mkipk.py`, mode 1777). It survives updates and is removed with the app. The TV test on
  2026-12-07 (memory: runtime-download feasibility) confirmed that a runtime there runs inside the
  jail.

## What the unpacker accepts

`core/tar_gz.cpp` accepts only what `pack_runtime.py` writes:

- ustar headers with a valid checksum, holding regular files and directories only (no links,
  devices, PAX or GNU entries);
- everything under `runtime-<arch>/`;
- no `..`, absolute paths, backslashes or drive letters;
- file data no larger than the built-in unpacked size;
- one gzip member, with nothing after the end of the archive.

Files are created with `O_EXCL | O_NOFOLLOW`, and parent directories are checked with `lstat`, so a
planted symlink is not followed. Modes are 0755 or 0644. Any problem fails the whole install and
removes the staging folder.

## Tests

- `csweb.runtime_install` (host ctest) covers: unpacking; refusal of `..`, absolute, outside, symlink,
  hardlink and duplicate entries; a planted symlink in the destination; truncated, corrupt, trailing
  and oversized data; install, re-detection and tidying; a wrong hash, a wrong size, a dropped
  connection and cancellation leaving nothing behind; the 32-bit kernel and read-only checks.
- Host end to end (2026-12-07): a `-DCSWEB_RUNTIME_DOWNLOAD=ON` host build (x86_64 runtime, 49 MB
  archive) against a throttled local server. Results:
  - progress shown; installed in 6.7 s; runtime `ready`;
  - a second start downloaded nothing;
  - server down: an error after 7 attempts, with **Try again** focused;
  - quit during the download: exited in 63 ms, with no staging folder left.
- LG C1, webOS 6.5.3 (2026-12-07). The slim 0.9.2 package (24 MB) was installed with `ares-install`
  over the full one and launched from the launcher. It downloaded the archive from a LAN server
  (a `CSWEB_RUNTIME_URL_BASE` build), installed it as `.wnk-state/runtime/4b8d7c89fdd1294e/`
  (182.8 MB, owned by the app uid) and loaded the home page with plugin content. `/proc/<pid>/maps`
  showed `ld-musl` and `libart.so` mapped from that folder inside the jail.
  - A second start with the server stopped went straight to the home page.
  - The full package installed over it then removed `.wnk-state/runtime` on start and ran from its own
    `runtime-aarch64/`; free space went back to 414 MB.
- Slim TV package: `check-package` passes. Its DT_NEEDED gains `libz.so.1`, which is already
  required by the bundled FFmpeg.

## Not done / open

- The combined package is not yet run on a TV. Planned on the C1:
  - the aarch64 path, and that the log says `net: the TV's libcurl`;
  - the armv7 path (`CSWEB_RUNTIME_MACHINE=armv7l`);
  - the fallback libcurl (`CSWEB_FORCE_CURL_FALLBACK=1`).

  A real 32-bit TV still needs a tester.

- Not tested: a download from the real GitHub release URL (it redirects to a CDN), a TV with a
  32-bit kernel, or an install in `/media/cryptofs`.
- The Homebrew Channel manifest still points at the full package. The slim package is an extra
  release asset.
- The full and legacy packages always carry their runtimes. `CSWEB_RUNTIME_DOWNLOAD` with
  `CSWEB_LEGACY` is refused, because the slim package already covers 32-bit TVs.
