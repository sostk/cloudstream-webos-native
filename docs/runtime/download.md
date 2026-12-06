# The plugin runtime as a download (slim package)

Status: 2026-12-07. Built; tested on the host end to end and on the LG C1 (webOS 6.5.3, aarch64 kernel).

The full package carries `runtime-aarch64/` (about 183 MB unpacked, most of the package). The slim
package (`org.csweb.tv_<version>_arm-slim.ipk`, about 24 MB) is the same app without it. On the first
start that finds no runtime, the app downloads it, checks it and keeps it. Plugins run in exactly the
same runtime either way: the archive is packed from the same `runtime/dist/runtime-aarch64` the full
package carries.

## How it works

- **Build:** `-DCSWEB_RUNTIME_DOWNLOAD=ON` leaves the runtime out of the package. At configure time,
  `tools/pack_runtime.py` packs `runtime/dist/runtime-aarch64` as
  `build/<preset>/runtime-archive/runtime-aarch64-<first 16 hex of SHA-256>.tar.gz`. It also writes a
  header with the archive's SHA-256, size, unpacked size and URL, which is compiled into the app. The
  archive is reproducible: the same runtime always gives the same bytes and the same name.
- **URL:** `CSWEB_RUNTIME_URL_BASE`, by default
  `https://github.com/sostk/cloudstream-webos-native/releases/download/v<CSWEB_VERSION>`. The release
  workflow publishes the archive in that release. For tests, the `CSWEB_RUNTIME_URL` environment
  variable replaces the URL; the SHA-256 check still applies.
- **First start** (`ui/screens/RuntimeSetupScreen`, `runtime/runtime_install.cpp`):
  1. Checks the TV first. A 32-bit kernel (`uname -m` other than `aarch64`) is told to install CSWeb TV
     Legacy. An app folder that cannot be written (e.g. a read-only `/media/cryptofs` install) is told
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

- Not tested: a download from the real GitHub release URL (it redirects to a CDN), a TV with a
  32-bit kernel, or an install in `/media/cryptofs`.
- The Homebrew Channel manifest still points at the full package. The slim package is an extra
  release asset.
- The legacy package always carries its runtime. Its libcurl reads the CA bundle from inside the
  runtime, so the legacy build refuses `CSWEB_RUNTIME_DOWNLOAD`.
