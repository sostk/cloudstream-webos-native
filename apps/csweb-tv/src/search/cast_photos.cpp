// SPDX-License-Identifier: GPL-3.0-or-later
#include "search/cast_photos.hpp"

#include "search/tmdb.hpp"

#include <nlohmann/json.hpp>

#include <algorithm>
#include <cstdlib>
#include <tuple>
#include <utility>

namespace csweb::search {
namespace {
constexpr const char *kImages = "https://image.tmdb.org/t/p/w185";
using Words = std::vector<std::string>;

bool blank(const std::string &s) { return s.empty() || s == "null"; }

std::string text(const nlohmann::json &item, const char *key) {
    const auto it = item.find(key);
    return it != item.end() && it->is_string() ? it->get<std::string>() : std::string();
}

// Lower-case words without accents, punctuation and doubled letters.
Words words(const std::string &s) {
    static const char latin[] = "aaaaaaaceeeeiiiidnooooo ouuuuypsaaaaaaaceeeeiiiidnooooo ouuuuypy";  // U+00C0..U+00FF
    Words out;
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

bool contains(const Words &all, const Words &part) {
    return !part.empty() && std::search(all.begin(), all.end(), part.begin(), part.end()) != all.end();
}

// One name is the other with more after it; a first name alone is not enough.
bool begins(const Words &a, const Words &b) {
    const Words &shorter = a.size() < b.size() ? a : b, &longer = a.size() < b.size() ? b : a;
    return shorter.size() >= 2 && std::equal(shorter.begin(), shorter.end(), longer.begin());
}

std::string bare_title(const std::string &name) {
    std::string out;
    int depth = 0;
    for (char c : name) {
        if (c == '(' || c == '[') depth++;
        if (depth == 0) out += c;
        if ((c == ')' || c == ']') && depth > 0) depth--;
    }
    const size_t from = out.find_first_not_of(" \t"), to = out.find_last_not_of(" \t");
    return from == std::string::npos ? name : out.substr(from, to - from + 1);
}
}  // namespace

bool wants_cast_photos(const runtime::Details &d) {
    static const char *const types[] = {"Movie", "AnimeMovie", "TvSeries", "Anime", "OVA", "Cartoon", "AsianDrama", "Documentary"};
    return !blank(d.name) && std::find(std::begin(types), std::end(types), d.type) != std::end(types) &&
           std::any_of(d.actors.begin(), d.actors.end(), [](const runtime::Actor &a) { return blank(a.image); });
}

std::string title_search_url(const std::string &name, bool series) {
    return tmdb_url(series ? "search/tv" : "search/movie", {{"query", bare_title(name)}, {"language", "en-US"}});
}

std::vector<int> title_ids(const std::string &body, const std::string &name, int year, size_t limit) {
    const Words wanted = words(bare_title(name));
    std::vector<std::tuple<int, int, int>> found;  // not the same title, years apart, id; in TMDB's order
    const auto doc = nlohmann::json::parse(body, nullptr, false);
    const auto results = doc.is_object() ? doc.find("results") : doc.end();
    if (!doc.is_object() || results == doc.end() || !results->is_array()) return {};
    for (const auto &r : *results) {
        if (!r.is_object() || !r.contains("id") || !r["id"].is_number_integer()) continue;
        int other = 2;
        for (const char *key : {"title", "name", "original_title", "original_name"}) {
            const Words w = words(text(r, key));
            if (!w.empty() && w == wanted) other = 0;
            else if (contains(w, wanted) || contains(wanted, w)) other = std::min(other, 1);
        }
        if (other == 2) continue;
        std::string date = text(r, "release_date");
        if (date.empty()) date = text(r, "first_air_date");
        const int made = std::atoi(date.substr(0, 4).c_str());
        found.emplace_back(other, year > 0 && made > 0 ? std::abs(made - year) : 100, r["id"].get<int>());
    }
    std::stable_sort(found.begin(), found.end(), [](const auto &a, const auto &b) {
        return std::tie(std::get<0>(a), std::get<1>(a)) < std::tie(std::get<0>(b), std::get<1>(b));
    });
    std::vector<int> ids;
    for (size_t i = 0; i < found.size() && i < limit; i++) ids.push_back(std::get<2>(found[i]));
    return ids;
}

std::string cast_url(int id, bool series) {
    // A series' aggregate_credits: everybody from every season, not only the last.
    return tmdb_url((series ? "tv/" : "movie/") + std::to_string(id) + (series ? "/aggregate_credits" : "/credits"));
}

size_t add_cast_photos(const std::string &body, std::vector<runtime::Actor> &actors) {
    struct Person {
        Words name;
        std::string photo;
    };
    std::vector<Person> people;
    const auto doc = nlohmann::json::parse(body, nullptr, false);
    const auto cast = doc.is_object() ? doc.find("cast") : doc.end();
    if (!doc.is_object() || cast == doc.end() || !cast->is_array()) return 0;
    for (const auto &c : *cast) {
        if (!c.is_object()) continue;
        const std::string photo = text(c, "profile_path");
        for (const char *key : {"name", "original_name"}) {
            Words w = words(text(c, key));
            if (!w.empty() && (key[0] == 'n' || people.empty() || people.back().name != w)) people.push_back({std::move(w), photo});
        }
    }
    size_t added = 0;
    for (auto &a : actors) {
        if (!blank(a.image)) continue;
        const Words name = words(a.name);
        if (name.empty()) continue;
        auto p = std::find_if(people.begin(), people.end(), [&](const Person &x) { return x.name == name; });
        if (p == people.end()) {
            auto fits = [&](const Person &x) { return begins(x.name, name); };
            p = std::find_if(people.begin(), people.end(), fits);
            if (p == people.end() || std::any_of(p + 1, people.end(), [&](const Person &x) { return fits(x) && x.photo != p->photo; })) continue;
        }
        if (p->photo.size() < 2 || p->photo[0] != '/') continue;
        a.image = kImages + p->photo;
        added++;
    }
    return added;
}

}  // namespace csweb::search
