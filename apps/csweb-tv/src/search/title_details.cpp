// SPDX-License-Identifier: GPL-3.0-or-later
#include "search/title_details.hpp"

#include "search/tmdb.hpp"

#include <nlohmann/json.hpp>

#include <algorithm>
#include <cstdio>
#include <cstdlib>

namespace csweb::search {
namespace {
using Json = nlohmann::json;
constexpr const char *kImages = "https://image.tmdb.org/t/p/";
constexpr const char *kBackdropSize = "w1280";  // the next one up is the original, up to 4K
constexpr size_t kShortPlot = 60;  // bytes: hardly a sentence
constexpr size_t kCast = 20;
constexpr int kVotes = 10;         // fewer say little

bool blank(const std::string &s) { return s.empty() || s == "null"; }

std::string text(const Json &item, const char *key) {
    const auto it = item.find(key);
    return it != item.end() && it->is_string() ? it->get<std::string>() : std::string();
}
double number(const Json &item, const char *key) {
    const auto it = item.find(key);
    return it != item.end() && it->is_number() ? it->get<double>() : 0;
}
const Json &list(const Json &item, const char *key) {
    static const Json none = Json::array();
    const auto it = item.find(key);
    return it != item.end() && it->is_array() ? *it : none;
}
int year_of(const Json &item) {
    std::string date = text(item, "release_date");
    if (date.empty()) date = text(item, "first_air_date");
    return std::atoi(date.substr(0, 4).c_str());
}
std::string image(const Json &item, const char *key, const char *size) {
    const std::string path = text(item, key);
    return path.size() > 1 && path[0] == '/' ? kImages + std::string(size) + path : std::string();
}
// "(2021)" or "[2021]" at `i`: 2021, else 0.
int bracketed_year(const std::string &s, size_t i) {
    if (i + 5 >= s.size() || (s[i] != '(' && s[i] != '[') || (s[i + 5] != ')' && s[i + 5] != ']')) return 0;
    for (size_t k = i + 1; k < i + 5; ++k) if (s[k] < '0' || s[k] > '9') return 0;
    const int y = std::atoi(s.substr(i + 1, 4).c_str());
    return y >= 1880 && y <= 2100 ? y : 0;
}
}  // namespace

bool on_tmdb(const std::string &type) {
    static const char *const types[] = {"Movie", "AnimeMovie", "TvSeries", "Anime", "OVA", "Cartoon", "AsianDrama", "Documentary"};
    return std::find(std::begin(types), std::end(types), type) != std::end(types);
}

std::string backdrop_url(const std::string &body) {
    const Json doc = Json::parse(body, nullptr, false);
    return doc.is_object() ? image(doc, "backdrop_path", kBackdropSize) : std::string();
}

bool is_backdrop(const std::string &url) { return url.rfind(kImages + std::string(kBackdropSize) + "/", 0) == 0; }

TitleKey title_key(const std::string &name, int year) {
    TitleKey key{name, year};
    for (size_t i = 1; i < name.size(); ++i) {
        if (const int y = bracketed_year(name, i); y != 0) {
            key.name = name.substr(0, i);  // what follows is about the file
            if (year <= 0) key.year = y;
            break;
        }
    }
    const size_t end = key.name.find_last_not_of(" \t");
    key.name.resize(end == std::string::npos ? 0 : end + 1);
    return key;
}

int same_title(const std::string &body, const TitleKey &key) {
    const Json doc = Json::parse(body, nullptr, false);
    const auto wanted = title_words(key.name);
    if (!doc.is_object() || wanted.empty()) return 0;
    int best = 0, apart = 2, same = 0;
    for (const auto &r : list(doc, "results")) {
        if (!r.is_object() || !r.contains("id") || !r["id"].is_number_integer()) continue;
        const bool named = [&] {
            for (const char *k : {"title", "name", "original_title", "original_name"}) if (title_words(text(r, k)) == wanted) return true;
            return false;
        }();
        if (!named) continue;
        ++same;
        const int made = year_of(r);
        if (key.year <= 0) {
            best = r["id"].get<int>();
        } else if (made > 0 && std::abs(made - key.year) < apart) {
            apart = std::abs(made - key.year);
            best = r["id"].get<int>();
        }
    }
    return key.year <= 0 && same > 1 ? 0 : best;
}

std::string title_details_url(int id, bool series) {
    return tmdb_url((series ? "tv/" : "movie/") + std::to_string(id),
                    {{"language", "en-US"}, {"append_to_response", series ? "aggregate_credits" : "credits"}});
}

bool fill_details(const std::string &body, bool series, runtime::Details &d) {
    const Json doc = Json::parse(body, nullptr, false);
    if (!doc.is_object()) return false;
    bool any = false;
    auto put = [&any](std::string &to, std::string value) {
        if (!blank(to) || value.empty()) return;
        to = std::move(value);
        any = true;
    };
    if (const std::string plot = text(doc, "overview"); (blank(d.plot) || d.plot.size() < kShortPlot) && plot.size() > d.plot.size()) {
        d.plot = plot;
        any = true;
    }
    if (const int y = year_of(doc); d.year <= 0 && y > 0) {
        d.year = y;
        any = true;
    }
    if (const int minutes = static_cast<int>(number(doc, "runtime")); !series && d.duration <= 0 && minutes > 0) {
        d.duration = minutes;
        any = true;
    }
    if (const double v = number(doc, "vote_average"); v > 0 && v <= 10 && number(doc, "vote_count") >= kVotes) {
        char buf[8];
        std::snprintf(buf, sizeof buf, "%.1f", v);
        put(d.score, buf);
    }
    if (const std::string b = image(doc, "backdrop_path", kBackdropSize); !b.empty() && b != d.background_url) {
        d.background_url = b;
        any = true;
    }
    put(d.poster_url, image(doc, "poster_path", "w500"));
    if (d.tags.empty()) {
        for (const auto &g : list(doc, "genres")) {
            if (g.is_object() && !text(g, "name").empty()) d.tags.push_back(text(g, "name"));
        }
        any = any || !d.tags.empty();
    }
    const auto credits = doc.find(series ? "aggregate_credits" : "credits");
    if (d.actors.empty() && credits != doc.end() && credits->is_object()) {
        for (const auto &c : list(*credits, "cast")) {
            if (d.actors.size() >= kCast) break;
            if (!c.is_object() || text(c, "name").empty()) continue;
            std::string role = text(c, "character");
            if (const Json &roles = list(c, "roles"); role.empty() && !roles.empty() && roles[0].is_object()) role = text(roles[0], "character");
            d.actors.push_back({text(c, "name"), image(c, "profile_path", "w185"), role});
        }
        any = any || !d.actors.empty();
    }
    return any;
}

}  // namespace csweb::search
