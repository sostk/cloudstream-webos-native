// SPDX-License-Identifier: GPL-3.0-or-later
#include "app/curl_fallback.hpp"

#include <climits>
#include <cstdlib>
#include <cstring>
#include <dlfcn.h>
#include <unistd.h>

namespace csweb::app {

namespace {
std::string &status() {
    static std::string s;
    return s;
}

[[maybe_unused]] std::string dl_error() {
    const char *e = dlerror();
    return e ? e : "unknown error";
}
}  // namespace

const std::string &curl_fallback_status() { return status(); }

void load_curl_fallback() {
#if defined(CSWEB_CURL_FALLBACK)
    const char *force = std::getenv("CSWEB_FORCE_CURL_FALLBACK");
    std::string firmware = "skipped (CSWEB_FORCE_CURL_FALLBACK)";
    if (!(force && std::strcmp(force, "1") == 0)) {
        if (dlopen("libcurl.so.4", RTLD_NOW | RTLD_LOCAL) != nullptr) {  // kept open, as the kit will
            status() = "the TV's libcurl";
            return;
        }
        firmware = dl_error();
    }
    char exe[PATH_MAX];
    const ssize_t n = ::readlink("/proc/self/exe", exe, sizeof exe - 1);
    if (n <= 0) {
        status() = "no libcurl: the TV's: " + firmware + "; cannot find the app folder";
        return;
    }
    std::string path(exe, static_cast<size_t>(n));
    path = path.substr(0, path.rfind('/')) + "/curl-fallback/libcurl.so.4";
    if (dlopen(path.c_str(), RTLD_NOW | RTLD_GLOBAL) != nullptr) {
        status() = "the package's libcurl (curl-fallback/); the TV's: " + firmware;
    } else {
        status() = "no libcurl: the TV's: " + firmware + "; the package's: " + dl_error();
    }
#endif
}

}  // namespace csweb::app
