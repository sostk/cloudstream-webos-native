// SPDX-License-Identifier: GPL-3.0-or-later
//
// The plugin runtime as a download (docs/runtime/download.md): a package built with
// CSWEB_RUNTIME_DOWNLOAD carries no runtime-<arch>/ and fetches the archive tools/pack_runtime.py
// made for the TV's kernel (aarch64 or armv7), once, on the first start that finds none.
//
//   <app>/.wnk-state/runtime/<first 16 hex of the archive's SHA-256>/   the installed runtime
//                                .../<that>/.csweb-runtime            the full SHA-256: complete
//   <app>/.wnk-state/runtime/.staging-<16 hex>/                         while it downloads
//
// .wnk-state is the one directory a Dev Mode (and Homebrew Channel) app may write (kit mkipk); it is
// kept across updates and removed with the app. The download is inflated, hashed and unpacked in one
// pass into the staging directory, and renamed into place only when its SHA-256 and size match the
// values built into the app, so a half-done or altered download is never run. An update whose runtime
// did not change finds it installed and downloads nothing.
#pragma once

#include "wnk/net/byte_reader.hpp"

#include <atomic>
#include <cstdint>
#include <functional>
#include <string>
#include <vector>

namespace csweb::runtime {

struct RuntimeArchive {
    std::string arch;       // "aarch64": the directory in the archive is runtime-<arch>/
    std::string sha256;     // of the .tar.gz, lowercase hex
    int64_t size = 0;       // bytes of the .tar.gz
    int64_t unpacked = 0;   // bytes of file data once unpacked
    std::string url;
    bool valid() const;
};

// The archives this package can download (CSWEB_RUNTIME_DOWNLOAD; empty otherwise). The environment
// variable CSWEB_RUNTIME_URL_BASE replaces where they are fetched from (tests); the hashes still apply.
std::vector<RuntimeArchive> bundled_archives();
// The one for a kernel (uname -m): aarch64 kernels take the aarch64 runtime, 32-bit ARM kernels
// (armv7l, armv8l) the armv7 one, the host its own. Invalid when this package has none for it.
RuntimeArchive archive_for_machine(const std::vector<RuntimeArchive> &archives, const std::string &machine);
// Whether this package downloads its runtime at all.
bool downloads_runtime();

std::string runtime_store_dir(const std::string &app_dir);  // <app>/.wnk-state/runtime
// The installed runtime for `a` under `store`, or empty when it is not (completely) there.
std::string installed_runtime(const std::string &store, const RuntimeArchive &a);

// Why this TV cannot use the download, or empty: a kernel that cannot run `a.arch` (a 32-bit kernel
// needs CSWeb TV Legacy), a store that cannot be written (an install whose app directory is
// read-only), or too little free space.
std::string check_can_install(const std::string &store, const RuntimeArchive &a, const std::string &machine);
std::string kernel_machine();  // uname -m, or $CSWEB_RUNTIME_MACHINE (tests)

struct InstallProgress {
    int64_t received = 0, total = 0;  // bytes of the archive
};

// Blocking: reads the archive from `src` (opened), unpacks and checks it, and moves it into place.
// `progress` is called now and then from this thread. Stops early when `cancel` is set (the caller
// also interrupts `src`). Returns the installed directory, or empty with *error set; on failure
// nothing is left behind. Older runtimes in the store are removed after a success.
std::string install_runtime(wnk::net::ByteReader &src, const RuntimeArchive &a, const std::string &store,
                            const std::atomic<bool> &cancel, const std::function<void(InstallProgress)> &progress,
                            std::string *error);

// Removes leftover staging directories and every runtime but `keep` (a directory name in `store`).
void tidy_runtime_store(const std::string &store, const std::string &keep);

}  // namespace csweb::runtime
