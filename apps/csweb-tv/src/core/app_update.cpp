// SPDX-License-Identifier: GPL-3.0-or-later
#include "core/app_update.hpp"

#include <nlohmann/json.hpp>

#include <algorithm>
#include <vector>

namespace csweb::core {
namespace {
// "0.9.2" → {0, 9, 2}; false for anything but dot-separated integers.
bool parse_version(const std::string &v, std::vector<long> *out) {
    out->clear();
    if (v.empty() || v.size() > 32) return false;
    long part = 0;
    bool digits = false;
    for (char c : v) {
        if (c >= '0' && c <= '9') {
            part = part * 10 + (c - '0');
            digits = true;
            if (part > 1000000) return false;
        } else if (c == '.' && digits) {
            out->push_back(part);
            part = 0;
            digits = false;
        } else {
            return false;
        }
    }
    if (!digits) return false;
    out->push_back(part);
    return true;
}
}  // namespace

const char *release_app_id() {
#if defined(CSWEB_LEGACY)
    return "org.csweb.tv.legacy";
#else
    return "org.csweb.tv";
#endif
}

std::string update_manifest_url() {
    return std::string("https://github.com/sostk/cloudstream-webos-native/releases/latest/download/") + release_app_id() +
           ".manifest.json";
}

std::string manifest_version(const std::string &body, const std::string &app_id) {
    const auto doc = nlohmann::json::parse(body, nullptr, false);
    if (!doc.is_object()) return {};
    const auto id = doc.find("id"), version = doc.find("version");
    if (id == doc.end() || !id->is_string() || id->get<std::string>() != app_id) return {};
    if (version == doc.end() || !version->is_string()) return {};
    std::vector<long> parts;
    const std::string v = version->get<std::string>();
    return parse_version(v, &parts) ? v : std::string();
}

bool version_newer(const std::string &candidate, const std::string &current) {
    std::vector<long> a, b;
    if (!parse_version(candidate, &a) || !parse_version(current, &b)) return false;
    const size_t n = std::max(a.size(), b.size());
    a.resize(n, 0);
    b.resize(n, 0);
    return a > b;
}

}  // namespace csweb::core
