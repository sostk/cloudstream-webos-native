// SPDX-License-Identifier: GPL-3.0-or-later
//
// A streaming .tar.gz unpacker for the downloaded plugin runtime (runtime/runtime_install.hpp). Bytes
// go in as they arrive (feed), are inflated with zlib and written out under `dest` as the tar entries
// come; nothing is buffered beyond one header. Only what tools/pack_runtime.py writes is accepted:
//   - ustar headers (checksum checked), regular files and directories, nothing else (no links,
//     devices, PAX or GNU extensions);
//   - every name under one top directory (`top`, e.g. "runtime-aarch64/"), which is stripped;
//   - names without "..", absolute paths, backslashes or NULs, at most 255 bytes;
//   - at most `max_entries` entries and `max_bytes` of file data;
//   - one gzip member, ending with the tar archive (two zero blocks), and nothing after it.
// Files are created new (O_EXCL, no symlinks followed) with mode 0755 when the archive gives any
// execute bit, else 0644. Any violation fails the whole extraction; the caller removes `dest`.
#pragma once

#include <cstddef>
#include <cstdint>
#include <memory>
#include <string>

namespace csweb::core {

struct TarGzLimits {
    uint64_t max_bytes = uint64_t(1) << 30;  // file data in total
    size_t max_entries = 20000;
};

class TarGzExtractor {
 public:
    // `dest` must exist and be empty; `top` is the one top-level directory name (without '/').
    TarGzExtractor(std::string dest, std::string top, TarGzLimits limits = {});
    ~TarGzExtractor();
    TarGzExtractor(const TarGzExtractor &) = delete;
    TarGzExtractor &operator=(const TarGzExtractor &) = delete;

    // False with error() set at the first problem; later calls keep failing.
    bool feed(const void *data, size_t size);
    // After the last byte: true only when the gzip stream and the tar archive both ended properly.
    bool finish();

    const std::string &error() const { return error_; }
    uint64_t bytes_written() const { return written_; }
    size_t entries() const { return entries_; }

 private:
    struct Impl;
    bool fail(std::string why);
    bool consume(const uint8_t *p, size_t n);  // tar bytes
    bool header(const uint8_t *h);
    std::unique_ptr<Impl> impl_;
    std::string dest_, top_, error_;
    TarGzLimits limits_;
    uint64_t written_ = 0;
    size_t entries_ = 0;
};

// True for a relative path with no "." / ".." / empty parts, no backslash, NUL or drive letter.
bool safe_relative_path(const std::string &path);

}  // namespace csweb::core
