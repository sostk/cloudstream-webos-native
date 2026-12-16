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

std::vector<std::string> title_words(const std::string &s) {
    static const char latin[] = "aaaaaaaceeeeiiiidnooooo ouuuuypsaaaaaaaceeeeiiiidnooooo ouuuuypy";  // U+00C0..U+00FF
    std::vector<std::string> out;
    std::string word;
    auto put = [&word](char c) {
        if (word.empty() || word.back() != c) word += c;
    };
    for (size_t i = 0; i < s.size(); i++) {
        const auto c = static_cast<unsigned char>(s[i]);
        const auto next = static_cast<unsigned char>(i + 1 < s.size() ? s[i + 1] : 0);
        if (c == 0xC3 && next >= 0x80 && next <= 0xBF) {
            if (latin[next - 0x80] != ' ') put(latin[next - 0x80]);
            i++;
        } else if (c >= 0x80) {
            word += s[i];
        } else if (c >= 'A' && c <= 'Z') {
            put(static_cast<char>(c - 'A' + 'a'));
        } else if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
            put(s[i]);
        } else if (c != '\'' && !word.empty()) {
            out.push_back(std::exchange(word, {}));
        }
    }
    if (!word.empty()) out.push_back(word);
    return out;
}

}  // namespace csweb::search
