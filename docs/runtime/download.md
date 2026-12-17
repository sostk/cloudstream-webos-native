# The plugin runtime as a download (combined slim package)

Status: 2026-12-09. 64-bit only version (2026-12-07) and combined version (2026-12-09): tested on the
host and on the LG C1 (webOS 6.5.3), the 32-bit path and the fallback libcurl through the test overrides
below. 2026-12-17: the released 0.11.0 reported by the owner to fetch the right runtime on the C1
and, in a VM with an older webOS, the 32-bit one. Not yet run on a physical TV with a 32-bit kernel.

The Homebrew Channel manifest of the slim package is `org.csweb.tv.slim.manifest.json` in each release
(`tools/homebrew_manifest.py`), from 1.0.0.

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

- **Boot image path:** ART records the boot class path in the boot image under `/tmp/<app id>/rt`, a
  symlink the app makes to its runtime (`runtime/make-aot.sh`). `runtime-armv7` is built for the legacy
  package (`/tmp/org.csweb.tv.legacy/rt`), so CI compiles its boot image again for `/tmp/org.csweb.tv/rt`
  before packing it for the slim package (`tools/retarget-aot.sh`, about 2 minutes). Without that, the
  app starts it without the image: on the C1 the runtime took 5.1 s instead of 1.7 s to start and plugins
  up to 41 s instead of 17 s to load. `pack_runtime.py --aot-path` refuses a runtime compiled for another
  path, so this cannot happen silently again.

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
- LG C1, webOS 6.5.3 (2026-12-09), the combined package (0.9.2, 24.7 MB) built with CI's runtimes of
  `54dc67c` and the armv7 boot image compiled for `org.csweb.tv`, archives from a LAN server:
  - **64-bit:** launched from the launcher. `net: the TV's libcurl`. `runtime-aarch64` (74.8 MB)
    downloaded and installed in 17 s, `AOT: ok`, runtime ready 0.9 s later, all 12 plugins loaded,
    home page shown.
  - **32-bit path** (`CSWEB_RUNTIME_MACHINE=armv7l`, started in the app's jail): `runtime-armv7`
    (72.7 MB) downloaded and installed in 19 s, and the aarch64 runtime removed. The log said
    `AOT: ok; interpreter (-Xint); compiler bootclasspath inherited`, with the runtime ready 1.7 s
    later. All 12 plugins loaded (2.8–18 s, interpreter) and the home page was shown; the process
    mapped `ld-musl-armhf.so.1`.
  - **Fallback libcurl** (`CSWEB_FORCE_CURL_FALLBACK=1`): the log said `net: the package's libcurl
    (curl-fallback/)` and `libcurl/8.23.0 mbedTLS/3.6.7`, and the process mapped
    `curl-fallback/libcurl.so.4`. With the image cache emptied, the posters were fetched again over
    HTTPS from four hosts (image.tmdb.org and others) with the package's CA bundle.
  - The full package installed afterwards removed both downloaded runtimes on start (625 MB free again).
  - Found and fixed in this test: the armv7 boot image path (above). Seen in every package, not caused
    by the slim one: on aarch64, ART's compiler for plugins fails (`dex2oat … Failed to match oat boot
    class path`, 12 times, also in the full package), so plugins run without that compilation. The armv7
    runtime avoids it through the `BOOTCLASSPATH` variable.
  - A test instance started through `jailer` keeps running after the launcher closes the app, and a
    second instance then cannot reach the TV's bus (DB8 "unavailable"). Stop it by pid after a test.
- Slim TV package: `check-package` passes. Its DT_NEEDED gains `libz.so.1`, which is already
  required by the bundled FFmpeg.

## Not done / open

- A real 32-bit TV still needs a tester; the C1 covered the armv7 path on its 64-bit kernel, and the owner's VM with
  an older webOS (version not recorded) chose and downloaded `runtime-armv7` (0.11.0, 2026-12-17). Plugins
  loaded and video played there, as reported by the owner.
- aarch64: give the plugin compiler the boot class path, as on armv7 (the `dex2oat` failures above),
  then measure plugin load times on the TV.

- The download from the real GitHub release URL works (0.11.0, the owner's C1 and VM, 2026-12-17).
- Not tested: a physical TV with a 32-bit kernel, or an install in `/media/cryptofs`.
- The Homebrew Channel manifest still points at the full package. The slim package is an extra
  release asset.
- The full and legacy packages always carry their runtimes. `CSWEB_RUNTIME_DOWNLOAD` with
  `CSWEB_LEGACY` is refused, because the slim package already covers 32-bit TVs.
