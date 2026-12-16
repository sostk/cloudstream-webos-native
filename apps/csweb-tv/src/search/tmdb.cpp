// SPDX-License-Identifier: GPL-3.0-or-later
#include "search/tmdb.hpp"

namespace csweb::search {
namespace {
// SearchSuggestionApi.TMDB_API_KEY: CloudStream's public key.
constexpr const char *kTmdbKey = "e6333b32409e02a4a6eba6fb7ff866bb";

// HttpUrl's QUERY_COMPONENT_ENCODE_SET for addQueryParameter: unreserved bytes stay, a space becomes
// %20 and everything else (including '+', '&', '=' and non-ASCII bytes) is percent-encoded.
std::string encode_query_component(const std::string &s) {
    static const char *hex = "0123456789ABCDEF";
    std::string out;
    for (unsigned char c : s) {
        if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '.' ||
            c == '_' || c == '~') {
            out += static_cast<char>(c);
        } else {
            out += '%';
            out += hex[c >> 4];
            out += hex[c & 15];
        }
    }
    return out;
}

}  // namespace

std::string tmdb_url(const std::string &path, const std::vector<std::pair<std::string, std::string>> &params) {
    std::string url = "https://api.themoviedb.org/3/" + path + "?api_key=" + kTmdbKey;
    for (const auto &p : params) url += "&" + p.first + "=" + encode_query_component(p.second);
    return url;
}

}  // namespace csweb::search
