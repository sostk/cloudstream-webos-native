// SPDX-License-Identifier: GPL-3.0-or-later
#include "library/home_pages.hpp"

#include "library/library_store.hpp"

#include "wnk/log.hpp"
#include "wnk/storage/blob.hpp"

#include <algorithm>

namespace csweb::library {

using nlohmann::json;

namespace {
constexpr const char *kBlob = "home-pages";
constexpr size_t kMaxBytes = 1u << 20;

json item_json(const runtime::SearchResult &r) {
    return {{"name", r.name}, {"url", r.url}, {"apiName", r.api_name}, {"type", r.type}, {"posterUrl", r.poster_url},
            {"quality", r.quality}, {"year", r.year}};
}

std::string text(const json &j, const char *key) {
    const auto it = j.find(key);
    return it != j.end() && it->is_string() ? it->get<std::string>() : std::string();
}
int64_t number(const json &j, const char *key) {
    const auto it = j.find(key);
    return it != j.end() && it->is_number() ? it->get<int64_t>() : 0;
}

bool fresh(const std::string &type, int64_t saved, int64_t now) {
    const int64_t age = now - saved;  // below 0: the clock was wrong then or is now
    return age >= 0 && age <= (type == "Live" ? HomePages::kLiveMs : HomePages::kMostMs);
}
}  // namespace

std::optional<HomePage> HomePages::get(const std::string &source, int64_t now) const {
    const auto at = std::find_if(pages_.begin(), pages_.end(), [&](const auto &p) { return p.first == source; });
    if (at == pages_.end()) return std::nullopt;
    HomePage page = at->second;
    for (auto &row : page.rows) {
        row.items.erase(std::remove_if(row.items.begin(), row.items.end(),
                                       [&](const auto &i) { return !fresh(i.type, page.saved_ms, now); }),
                        row.items.end());
    }
    page.rows.erase(std::remove_if(page.rows.begin(), page.rows.end(), [](const auto &r) { return r.items.empty(); }),
                    page.rows.end());
    if (page.rows.empty()) return std::nullopt;
    if (page.hero && (!fresh(page.hero->item.type, page.hero_ms, now) || !fresh(page.hero->details.type, page.hero_ms, now)))
        page.hero.reset();
    return page;
}

void HomePages::put(const std::string &source, HomePage page, int64_t now) {
    if (source.empty() || page.rows.empty()) return;
    if (page.rows.size() > kRows) page.rows.resize(kRows);
    for (auto &row : page.rows) if (row.items.size() > kItems) row.items.resize(kItems);
    page.saved_ms = page.hero_ms = now;
    const auto at = std::find_if(pages_.begin(), pages_.end(), [&](const auto &p) { return p.first == source; });
    if (at != pages_.end()) {
        if (!page.hero) {
            page.hero = at->second.hero;
            page.hero_ms = at->second.hero_ms;
        }
        pages_.erase(at);
    }
    pages_.insert(pages_.begin(), {source, std::move(page)});
    if (pages_.size() > kSources) pages_.resize(kSources);
}

json HomePages::to_json() const {
    json out = json::array();
    for (const auto &[source, page] : pages_) {
        json rows = json::array();
        for (const auto &r : page.rows) {
            json items = json::array();
            for (const auto &i : r.items) items.push_back(item_json(i));
            rows.push_back({{"name", r.name}, {"horizontal", r.horizontal}, {"items", std::move(items)}});
        }
        json p = {{"source", source}, {"saved", page.saved_ms}, {"rows", std::move(rows)}};
        if (page.hero) {
            const auto &d = page.hero->details;
            p["hero"] = {{"saved", page.hero_ms}, {"item", item_json(page.hero->item)}, {"name", d.name}, {"type", d.type},
                         {"poster", d.poster_url}, {"background", d.background_url}, {"score", d.score},
                         {"rating", d.content_rating}, {"year", d.year}, {"duration", d.duration}};
        }
        out.push_back(std::move(p));
    }
    return out;
}

HomePages HomePages::from_json(const json &j) {
    HomePages out;
    if (!j.is_array()) return out;
    for (const auto &p : j) {
        if (!p.is_object() || text(p, "source").empty() || out.pages_.size() >= kSources) continue;
        HomePage page;
        page.saved_ms = number(p, "saved");
        if (const auto rows = p.find("rows"); rows != p.end() && rows->is_array()) {
            for (const auto &r : *rows) {
                if (!r.is_object()) continue;
                HomePage::Row row;
                row.name = text(r, "name");
                const auto h = r.find("horizontal");
                row.horizontal = h != r.end() && h->is_boolean() && h->get<bool>();
                if (const auto items = r.find("items"); items != r.end() && items->is_array()) {
                    for (const auto &i : *items) if (i.is_object()) row.items.push_back(runtime::parse_search_result(i));
                }
                page.rows.push_back(std::move(row));
            }
        }
        if (const auto h = p.find("hero"); h != p.end() && h->is_object() && h->contains("item") && (*h)["item"].is_object()) {
            HomePage::Hero hero;
            hero.item = runtime::parse_search_result((*h)["item"]);
            auto &d = hero.details;
            d.name = text(*h, "name"), d.type = text(*h, "type");
            d.poster_url = text(*h, "poster"), d.background_url = text(*h, "background");
            d.score = text(*h, "score"), d.content_rating = text(*h, "rating");
            d.year = static_cast<int>(number(*h, "year")), d.duration = static_cast<int>(number(*h, "duration"));
            page.hero_ms = number(*h, "saved");
            page.hero = std::move(hero);
        }
        out.pages_.emplace_back(text(p, "source"), std::move(page));
    }
    return out;
}

// ---- the store ------------------------------------------------------------------------------------

HomePagesStore::HomePagesStore(wnk::storage::KeyValueStore *kv, wnk::async::WorkerPool &pool,
                               wnk::async::MainDispatcher &dispatcher)
    : kv_(kv), pool_(pool), dispatcher_(dispatcher) {}

void HomePagesStore::load(std::function<void()> on_loaded) {
    if (!kv_) {
        loaded_ = true;
        return;
    }
    auto *kv = kv_;
    wnk::async::run_then_post<HomePages>(
        pool_, dispatcher_, life_.weak(), {},
        [kv](const wnk::async::CancellationToken &) {
            wnk::storage::BlobStore blobs(*kv, kMaxBytes);
            std::string data;
            if (blobs.get(kBlob, &data) != wnk::storage::Status::Ok) return HomePages();
            return HomePages::from_json(json::parse(data, nullptr, false));
        },
        [this, on_loaded = std::move(on_loaded)](HomePages pages) {
            pages_ = std::move(pages);
            loaded_ = true;
            for (auto &[source, page] : early_) pages_.put(source, std::move(page), now_ms());
            if (!early_.empty()) save();
            early_.clear();
            on_loaded();
        });
}

void HomePagesStore::put(const std::string &source, HomePage page) {
    if (!loaded_) {
        early_.emplace_back(source, std::move(page));
        return;
    }
    pages_.put(source, std::move(page), now_ms());
    save();
}

void HomePagesStore::save() {
    if (!kv_) return;
    auto *kv = kv_;
    const uint64_t seq = ++seq_;
    auto w = writer_;
    pool_.submit([kv, seq, w, pages = pages_](const wnk::async::CancellationToken &) {
        std::lock_guard<std::mutex> lock(w->mu);
        if (seq <= w->written) return;
        w->written = seq;
        // Names come from plugins: not always valid UTF-8.
        const std::string data = pages.to_json().dump(-1, ' ', false, json::error_handler_t::replace);
        wnk::storage::BlobStore blobs(*kv, kMaxBytes);
        if (blobs.put(kBlob, data) != wnk::storage::Status::Ok) WNK_LOGW("csweb", "home pages: not saved (%zu bytes)", data.size());
    });
}

}  // namespace csweb::library
