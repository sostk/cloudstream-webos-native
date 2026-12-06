// SPDX-License-Identifier: GPL-3.0-or-later
#include "core/tar_gz.hpp"

#include <zlib.h>

#include <algorithm>
#include <cerrno>
#include <cstring>
#include <fcntl.h>
#include <sys/stat.h>
#include <unistd.h>

namespace csweb::core {

namespace {
constexpr size_t kBlock = 512;

bool all_zero(const uint8_t *p, size_t n) {
    for (size_t i = 0; i < n; i++) {
        if (p[i] != 0) return false;
    }
    return true;
}

// A NUL- or space-terminated octal field; false for anything else (base-256 sizes included).
bool octal(const uint8_t *p, size_t n, uint64_t *out) {
    uint64_t v = 0;
    size_t i = 0;
    while (i < n && p[i] == ' ') i++;
    bool digits = false;
    for (; i < n && p[i] >= '0' && p[i] <= '7'; i++) {
        if (v > (UINT64_MAX >> 3)) return false;
        v = v * 8 + (p[i] - '0');
        digits = true;
    }
    for (; i < n; i++) {
        if (p[i] != 0 && p[i] != ' ') return false;
    }
    *out = v;
    return digits;
}

std::string field(const uint8_t *p, size_t n) {
    size_t len = 0;
    while (len < n && p[len] != 0) len++;
    return std::string(reinterpret_cast<const char *>(p), len);
}

bool write_all(int fd, const uint8_t *p, size_t n) {
    while (n > 0) {
        const ssize_t w = ::write(fd, p, n);
        if (w < 0) {
            if (errno == EINTR) continue;
            return false;
        }
        p += w;
        n -= static_cast<size_t>(w);
    }
    return true;
}
}  // namespace

bool safe_relative_path(const std::string &path) {
    if (path.empty() || path.size() > 255 || path[0] == '/') return false;
    if (path.find('\\') != std::string::npos || path.find('\0') != std::string::npos) return false;
    if (path.size() >= 2 && path[1] == ':') return false;
    size_t start = 0;
    while (true) {
        const size_t end = path.find('/', start);
        const std::string part = path.substr(start, end == std::string::npos ? std::string::npos : end - start);
        if (part.empty() || part == "." || part == "..") return false;
        if (end == std::string::npos) return true;
        start = end + 1;
    }
}

struct TarGzExtractor::Impl {
    z_stream z{};
    bool z_ok = false, z_end = false;
    uint8_t head[kBlock];
    size_t head_len = 0;
    uint64_t file_left = 0;  // bytes of the current file still to come
    uint64_t pad_left = 0;   // padding to the next block
    int fd = -1;
    int zero_blocks = 0;     // consecutive zero headers; two end the archive
    bool ended = false;      // the tar archive ended
    bool failed = false;
    uint8_t out[64 * 1024];
};

TarGzExtractor::TarGzExtractor(std::string dest, std::string top, TarGzLimits limits)
    : impl_(std::make_unique<Impl>()), dest_(std::move(dest)), top_(std::move(top)), limits_(limits) {
    impl_->z_ok = inflateInit2(&impl_->z, 16 + MAX_WBITS) == Z_OK;  // gzip wrapper only
}

TarGzExtractor::~TarGzExtractor() {
    if (impl_->fd >= 0) ::close(impl_->fd);
    if (impl_->z_ok) inflateEnd(&impl_->z);
}

bool TarGzExtractor::fail(std::string why) {
    if (!impl_->failed) error_ = std::move(why);
    impl_->failed = true;
    if (impl_->fd >= 0) {
        ::close(impl_->fd);
        impl_->fd = -1;
    }
    return false;
}

bool TarGzExtractor::feed(const void *data, size_t size) {
    Impl &m = *impl_;
    if (m.failed) return false;
    if (!m.z_ok) return fail("zlib could not start");
    if (size == 0) return true;
    if (m.z_end) return fail("data after the end of the gzip stream");
    m.z.next_in = static_cast<Bytef *>(const_cast<void *>(data));
    m.z.avail_in = static_cast<uInt>(size);
    while (m.z.avail_in > 0 && !m.z_end) {
        m.z.next_out = m.out;
        m.z.avail_out = sizeof m.out;
        const int rc = inflate(&m.z, Z_NO_FLUSH);
        if (rc != Z_OK && rc != Z_STREAM_END && rc != Z_BUF_ERROR) {
            return fail(std::string("gzip: ") + (m.z.msg ? m.z.msg : "corrupt data"));
        }
        const size_t got = sizeof m.out - m.z.avail_out;
        if (got > 0 && !consume(m.out, got)) return false;
        if (rc == Z_STREAM_END) m.z_end = true;
        else if (rc == Z_BUF_ERROR && got == 0) break;  // needs more input
    }
    if (m.z_end && m.z.avail_in > 0) return fail("data after the end of the gzip stream");
    return true;
}

bool TarGzExtractor::consume(const uint8_t *p, size_t n) {
    Impl &m = *impl_;
    while (n > 0) {
        if (m.file_left > 0) {
            const size_t k = static_cast<size_t>(std::min<uint64_t>(m.file_left, n));
            if (!write_all(m.fd, p, k)) return fail(std::string("write failed: ") + std::strerror(errno));
            m.file_left -= k;
            p += k;
            n -= k;
            if (m.file_left == 0) {
                if (::close(m.fd) != 0) {
                    m.fd = -1;
                    return fail(std::string("write failed: ") + std::strerror(errno));
                }
                m.fd = -1;
            }
            continue;
        }
        if (m.pad_left > 0) {
            const size_t k = static_cast<size_t>(std::min<uint64_t>(m.pad_left, n));
            m.pad_left -= k;
            p += k;
            n -= k;
            continue;
        }
        const size_t k = std::min(kBlock - m.head_len, n);
        std::memcpy(m.head + m.head_len, p, k);
        m.head_len += k;
        p += k;
        n -= k;
        if (m.head_len < kBlock) continue;
        m.head_len = 0;
        if (m.ended) {
            if (!all_zero(m.head, kBlock)) return fail("data after the end of the tar archive");
            continue;  // tar pads the archive to its record size with zero blocks
        }
        if (all_zero(m.head, kBlock)) {
            if (++m.zero_blocks == 2) m.ended = true;
            continue;
        }
        if (m.zero_blocks > 0) return fail("a lone zero block inside the tar archive");
        if (!header(m.head)) return false;
    }
    return true;
}

bool TarGzExtractor::header(const uint8_t *h) {
    Impl &m = *impl_;
    if (std::memcmp(h + 257, "ustar", 5) != 0) return fail("not a ustar archive");
    uint64_t sum = 0, want = 0;
    if (!octal(h + 148, 8, &want)) return fail("bad header checksum field");
    for (size_t i = 0; i < kBlock; i++) sum += (i >= 148 && i < 156) ? ' ' : h[i];
    if (sum != want) return fail("header checksum mismatch");
    if (++entries_ > limits_.max_entries) return fail("too many entries");

    std::string name = field(h, 100);
    const std::string prefix = field(h + 345, 155);
    if (!prefix.empty()) name = prefix + "/" + name;
    const char type = static_cast<char>(h[156]);
    const bool dir = type == '5';
    if (!dir && type != '0' && type != '\0') return fail("unsupported entry type '" + std::string(1, type) + "': " + name);
    uint64_t size = 0, mode = 0;
    if (!octal(h + 124, 12, &size)) return fail("bad size: " + name);
    if (!octal(h + 100, 8, &mode)) return fail("bad mode: " + name);
    if (dir && size != 0) return fail("directory with data: " + name);
    while (!name.empty() && name.back() == '/') name.pop_back();
    if (name == top_ && dir) return true;  // the top directory itself
    if (name.compare(0, top_.size() + 1, top_ + "/") != 0) return fail("entry outside " + top_ + "/: " + name);
    const std::string rel = name.substr(top_.size() + 1);
    if (!safe_relative_path(rel)) return fail("unsafe path: " + name);
    if (written_ + size > limits_.max_bytes) return fail("archive larger than allowed");

    // Parent directories (each part already checked), then the entry.
    for (size_t slash = rel.find('/'); slash != std::string::npos; slash = rel.find('/', slash + 1)) {
        const std::string d = dest_ + "/" + rel.substr(0, slash);
        if (::mkdir(d.c_str(), 0755) != 0 && errno != EEXIST) return fail("mkdir " + rel.substr(0, slash) + ": " + std::strerror(errno));
        struct stat st {};
        if (::lstat(d.c_str(), &st) != 0 || !S_ISDIR(st.st_mode)) return fail("not a directory: " + rel.substr(0, slash));
    }
    const std::string path = dest_ + "/" + rel;
    if (dir) {
        if (::mkdir(path.c_str(), 0755) != 0 && errno != EEXIST) return fail("mkdir " + rel + ": " + std::strerror(errno));
        struct stat st {};
        if (::lstat(path.c_str(), &st) != 0 || !S_ISDIR(st.st_mode)) return fail("not a directory: " + rel);
        return true;
    }
    const mode_t perm = (mode & 0111) ? 0755 : 0644;
    m.fd = ::open(path.c_str(), O_WRONLY | O_CREAT | O_EXCL | O_NOFOLLOW | O_CLOEXEC, perm);
    if (m.fd < 0) return fail("create " + rel + ": " + std::strerror(errno));
    ::fchmod(m.fd, perm);  // not narrowed by the umask
    written_ += size;
    m.file_left = size;
    m.pad_left = (kBlock - size % kBlock) % kBlock;
    if (size == 0) {
        ::close(m.fd);
        m.fd = -1;
    }
    return true;
}

bool TarGzExtractor::finish() {
    Impl &m = *impl_;
    if (m.failed) return false;
    if (!m.z_end) return fail("the download ended before the gzip stream did");
    if (!m.ended || m.file_left > 0 || m.head_len != 0) return fail("the tar archive is incomplete");
    return true;
}

}  // namespace csweb::core
