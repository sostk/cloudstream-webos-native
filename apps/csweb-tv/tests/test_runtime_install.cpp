// SPDX-License-Identifier: GPL-3.0-or-later
// core/tar_gz and runtime/runtime_install: the downloaded runtime is unpacked only when it is exactly
// the archive the package names, and nothing unsafe in an archive gets written.
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include "core/sha256.hpp"
#include "core/tar_gz.hpp"
#include "runtime/runtime_install.hpp"

#include <zlib.h>

#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <sstream>
#include <sys/stat.h>
#include <unistd.h>

using namespace csweb;

namespace {

struct Entry {
    std::string name;
    char type = '0';
    std::string data;
    int mode = 0644;
};

std::string octal(uint64_t v, size_t width) {
    char buf[32];
    std::snprintf(buf, sizeof buf, "%0*llo", static_cast<int>(width - 1), static_cast<unsigned long long>(v));
    return std::string(buf, width - 1) + '\0';
}

std::string tar(const std::vector<Entry> &entries, bool end = true) {
    std::string out;
    for (const Entry &e : entries) {
        std::string h(512, '\0');
        std::memcpy(&h[0], e.name.data(), std::min<size_t>(e.name.size(), 100));
        std::memcpy(&h[100], octal(e.mode, 8).data(), 8);
        std::memcpy(&h[108], octal(0, 8).data(), 8);
        std::memcpy(&h[116], octal(0, 8).data(), 8);
        std::memcpy(&h[124], octal(e.data.size(), 12).data(), 12);
        std::memcpy(&h[136], octal(1262304000, 12).data(), 12);
        h[156] = e.type;
        std::memcpy(&h[257], "ustar\0" "00", 8);
        std::memset(&h[148], ' ', 8);
        unsigned sum = 0;
        for (unsigned char c : h) sum += c;
        std::memcpy(&h[148], octal(sum, 7).data(), 7);
        h[155] = ' ';
        out += h + e.data + std::string((512 - e.data.size() % 512) % 512, '\0');
    }
    if (end) out += std::string(1024, '\0');
    return out;
}

std::string gzip(const std::string &raw) {
    z_stream z{};
    deflateInit2(&z, 9, Z_DEFLATED, 16 + MAX_WBITS, 8, Z_DEFAULT_STRATEGY);
    std::string out(deflateBound(&z, raw.size()) + 64, '\0');
    z.next_in = reinterpret_cast<Bytef *>(const_cast<char *>(raw.data()));
    z.avail_in = static_cast<uInt>(raw.size());
    z.next_out = reinterpret_cast<Bytef *>(&out[0]);
    z.avail_out = static_cast<uInt>(out.size());
    deflate(&z, Z_FINISH);
    out.resize(z.total_out);
    deflateEnd(&z);
    return out;
}

std::string temp_dir() {
    char tmpl[] = "/tmp/csweb-rt-test-XXXXXX";
    return ::mkdtemp(tmpl);
}

std::string slurp(const std::string &path) {
    std::ifstream f(path, std::ios::binary);
    std::stringstream ss;
    ss << f.rdbuf();
    return ss.str();
}

bool exists(const std::string &p) {
    struct stat st {};
    return ::lstat(p.c_str(), &st) == 0;
}

// The whole archive fed in small pieces, as a download arrives.
bool extract(const std::string &gz, const std::string &dest, std::string *error) {
    core::TarGzExtractor x(dest, "runtime-test");
    for (size_t i = 0; i < gz.size(); i += 777) {
        if (!x.feed(gz.data() + i, std::min<size_t>(777, gz.size() - i))) {
            *error = x.error();
            return false;
        }
    }
    const bool ok = x.finish();
    *error = x.error();
    return ok;
}

const std::vector<Entry> kGood = {
    {"runtime-test/", '5', "", 0755},
    {"runtime-test/bin/", '5', "", 0755},
    {"runtime-test/bin/tool", '0', "#!/bin/sh\necho hi\n", 0755},
    {"runtime-test/lib/libx.so", '0', std::string(3000, 'x'), 0644},  // parent made from the path
    {"runtime-test/empty", '0', "", 0644},
};

class MemReader : public wnk::net::ByteReader {
 public:
    explicit MemReader(std::string data, int64_t fail_at = -1) : data_(std::move(data)), fail_at_(fail_at) {}
    int64_t read(void *dst, size_t n) override {
        if (fail_at_ >= 0 && pos_ >= fail_at_) return -1;
        const size_t k = std::min(n, data_.size() - static_cast<size_t>(pos_));
        std::memcpy(dst, data_.data() + pos_, k);
        pos_ += static_cast<int64_t>(k);
        return static_cast<int64_t>(k);
    }
    int64_t size() const override { return static_cast<int64_t>(data_.size()); }
    int64_t position() const override { return pos_; }
    void interrupt() override {}
    void reset_interrupt() override {}
    wnk::net::NetError error() const override { return wnk::net::NetError::None; }
    long http_status() const override { return 0; }
    std::string error_detail() const override { return fail_at_ >= 0 ? "connection reset" : ""; }

 private:
    std::string data_;
    int64_t pos_ = 0, fail_at_;
};

runtime::RuntimeArchive archive_for(const std::string &gz) {
    runtime::RuntimeArchive a;
    a.arch = "test";
    a.sha256 = core::Sha256::hex(gz);
    a.size = static_cast<int64_t>(gz.size());
    a.unpacked = 1 << 20;
    a.url = "https://example.invalid/runtime-test.tar.gz";
    return a;
}

}  // namespace

TEST("a runtime archive unpacks under the top directory, keeping execute bits") {
    const std::string d = temp_dir();
    std::string err;
    REQUIRE(extract(gzip(tar(kGood)), d, &err));
    CHECK_EQ(slurp(d + "/bin/tool"), std::string("#!/bin/sh\necho hi\n"));
    CHECK_EQ(slurp(d + "/lib/libx.so").size(), size_t{3000});
    CHECK(exists(d + "/empty"));
    struct stat st {};
    REQUIRE(::stat((d + "/bin/tool").c_str(), &st) == 0);
    CHECK_EQ(st.st_mode & 0777, mode_t{0755});
    REQUIRE(::stat((d + "/lib/libx.so").c_str(), &st) == 0);
    CHECK_EQ(st.st_mode & 0777, mode_t{0644});
}

TEST("unsafe or unexpected archives are refused") {
    auto refused = [](std::vector<Entry> extra, const std::string &why) {
        std::vector<Entry> all = kGood;
        all.insert(all.end(), extra.begin(), extra.end());
        const std::string d = temp_dir();
        std::string err;
        const bool ok = extract(gzip(tar(all)), d, &err);
        if (ok || err.find(why) == std::string::npos) std::printf("  got: %s\n", ok ? "ok" : err.c_str());
        return !ok && err.find(why) != std::string::npos;
    };
    CHECK(refused({{"runtime-test/../evil", '0', "x"}}, "unsafe path"));
    CHECK(refused({{"runtime-test/a/../../evil", '0', "x"}}, "unsafe path"));
    CHECK(refused({{"/etc/evil", '0', "x"}}, "outside"));
    CHECK(refused({{"other/evil", '0', "x"}}, "outside"));
    CHECK(refused({{"runtime-test/link", '2', ""}}, "unsupported entry type"));
    CHECK(refused({{"runtime-test/hard", '1', ""}}, "unsupported entry type"));
    CHECK(refused({{"runtime-test/bin/tool", '0', "again"}}, "File exists"));  // no overwriting
    CHECK(refused({{"runtime-test/bin/tool/x", '0', "x"}}, "not a directory"));
}

TEST("a symlink planted in the destination is not followed") {
    const std::string d = temp_dir(), outside = temp_dir();
    REQUIRE(::symlink(outside.c_str(), (d + "/bin").c_str()) == 0);
    std::string err;
    CHECK(!extract(gzip(tar(kGood)), d, &err));
    CHECK(err.find("not a directory") != std::string::npos);
    CHECK(!exists(outside + "/tool"));
}

TEST("truncated, corrupt and over-long downloads fail") {
    const std::string gz = gzip(tar(kGood));
    std::string err;
    CHECK(!extract(gz.substr(0, gz.size() / 2), temp_dir(), &err));
    CHECK(!extract(gzip(tar(kGood, false)), temp_dir(), &err));
    CHECK(err.find("incomplete") != std::string::npos);
    CHECK(!extract(gz + "trailing", temp_dir(), &err));
    std::string bad = gz;
    bad[bad.size() / 2] ^= 0x55;
    CHECK(!extract(bad, temp_dir(), &err));
    core::TarGzLimits small;
    small.max_bytes = 100;
    core::TarGzExtractor x(temp_dir(), "runtime-test", small);
    CHECK(!x.feed(gz.data(), gz.size()));
    CHECK(x.error().find("larger") != std::string::npos);
}

TEST("install: verified, moved into place, found again, older ones removed") {
    const std::string app = temp_dir();
    const std::string store = runtime::runtime_store_dir(app);
    ::mkdir((app + "/.wnk-state").c_str(), 0755);
    ::mkdir(store.c_str(), 0755);
    ::mkdir((store + "/0123456789abcdef").c_str(), 0755);  // an older runtime
    ::mkdir((store + "/.staging-old").c_str(), 0755);       // a download cut short
    const std::string gz = gzip(tar(kGood));
    const runtime::RuntimeArchive a = archive_for(gz);
    CHECK(runtime::installed_runtime(store, a).empty());
    MemReader src(gz);
    std::atomic<bool> cancel{false};
    int64_t last = 0;
    std::string err;
    const std::string dir = runtime::install_runtime(src, a, store, cancel, [&](runtime::InstallProgress p) { last = p.received; }, &err);
    REQUIRE(!dir.empty());
    CHECK_EQ(dir, store + "/" + a.sha256.substr(0, 16));
    CHECK_EQ(last, a.size);
    CHECK_EQ(runtime::installed_runtime(store, a), dir);
    CHECK(exists(dir + "/bin/tool"));
    CHECK(!exists(store + "/0123456789abcdef"));
    CHECK(!exists(store + "/.staging-old"));
    CHECK(!exists(store + "/.staging-" + a.sha256.substr(0, 16)));
}

TEST("install: a wrong hash, size or a failed download leaves nothing") {
    const std::string gz = gzip(tar(kGood));
    std::atomic<bool> cancel{false};
    auto attempt = [&](runtime::RuntimeArchive a, MemReader src, const std::string &why) {
        const std::string store = temp_dir();
        std::string err;
        const std::string dir = runtime::install_runtime(src, a, store, cancel, nullptr, &err);
        const bool empty_store = !exists(store + "/" + a.sha256.substr(0, 16)) && !exists(store + "/.staging-" + a.sha256.substr(0, 16));
        if (!dir.empty() || err.find(why) == std::string::npos) std::printf("  got: %s\n", err.c_str());
        return dir.empty() && empty_store && err.find(why) != std::string::npos && runtime::installed_runtime(store, a).empty();
    };
    runtime::RuntimeArchive wrong = archive_for(gz);
    wrong.sha256 = core::Sha256::hex("something else");
    CHECK(attempt(wrong, MemReader(gz), "SHA-256"));
    runtime::RuntimeArchive bigger = archive_for(gz);
    bigger.size += 10;
    CHECK(attempt(bigger, MemReader(gz), "expected"));
    CHECK(attempt(archive_for(gz), MemReader(gz, 100), "connection reset"));
    cancel = true;
    CHECK(attempt(archive_for(gz), MemReader(gz), "cancelled"));
}

TEST("install checks: a 32-bit kernel, a read-only directory") {
    runtime::RuntimeArchive a = archive_for("x");
    a.arch = "aarch64";
    const std::string app = temp_dir();
    ::mkdir((app + "/.wnk-state").c_str(), 0755);
    const std::string store = runtime::runtime_store_dir(app);
    CHECK(runtime::check_can_install(store, a, "aarch64").empty());
    CHECK(runtime::check_can_install(store, a, "armv7l").find("CSWeb TV Legacy") != std::string::npos);
    if (::geteuid() != 0) {  // root writes anywhere
        const std::string ro = temp_dir();
        ::mkdir((ro + "/.wnk-state").c_str(), 0555);
        CHECK(runtime::check_can_install(runtime::runtime_store_dir(ro), a, "aarch64").find("full package") != std::string::npos);
    }
    CHECK(runtime::check_can_install(store, runtime::RuntimeArchive{}, "armv7l").find("CSWeb TV Legacy") != std::string::npos);
    CHECK(runtime::check_can_install(store, runtime::RuntimeArchive{}, "mips").find("no plugin runtime") != std::string::npos);
    a.unpacked = int64_t(1) << 60;
    CHECK(runtime::check_can_install(store, a, "aarch64").find("not enough space") != std::string::npos);
}

TEST("the archive follows the kernel") {
    std::vector<runtime::RuntimeArchive> both(2, archive_for("x"));
    both[0].arch = "aarch64";
    both[1].arch = "armv7";
    CHECK_EQ(runtime::archive_for_machine(both, "aarch64").arch, std::string("aarch64"));
    CHECK_EQ(runtime::archive_for_machine(both, "armv7l").arch, std::string("armv7"));
    CHECK_EQ(runtime::archive_for_machine(both, "armv8l").arch, std::string("armv7"));  // 32-bit kernel, 64-bit CPU
    CHECK(!runtime::archive_for_machine(both, "x86_64").valid());
    const std::vector<runtime::RuntimeArchive> only64(1, both[0]);
    CHECK(!runtime::archive_for_machine(only64, "armv7l").valid());
    const std::vector<runtime::RuntimeArchive> only32(1, both[1]);
    CHECK(!runtime::archive_for_machine(only32, "aarch64").valid());  // a 64-bit TV takes the aarch64 runtime only
}
