// SPDX-License-Identifier: GPL-3.0-or-later
//
// The last Home page of the sources used most recently, so Home has their rows at once while the
// plugin loads and answers. Only what a row of posters shows is kept (names, addresses, posters), in one
// blob ("home-pages"); never headers, cookies or links to videos.
// Live titles are kept for a few hours only, everything else for a week.
#pragma once

#include "runtime/runtime_types.hpp"

#include "wnk/async/async.hpp"
#include "wnk/storage/kv.hpp"

#include <cstdint>
#include <functional>
#include <memory>
#include <mutex>
#include <optional>
#include <string>
#include <vector>

namespace csweb::library {

struct HomePage {
    struct Row {
        std::string name;
        bool horizontal = false;
        std::vector<runtime::SearchResult> items;
    };
    // The featured title: the item to open, and the details shown (name, facts, artwork).
    struct Hero {
        runtime::SearchResult item;
        runtime::Details details;
    };
    std::vector<Row> rows;
    std::optional<Hero> hero;
    int64_t saved_ms = 0, hero_ms = 0;
};

class HomePages {
 public:
    static constexpr size_t kSources = 4, kRows = 12, kItems = 20;
    static constexpr int64_t kLiveMs = 3 * 3600 * 1000LL, kMostMs = 7 * 24 * 3600 * 1000LL;

    // What may still be shown of `source` at `now`; nullopt when no row is left.
    std::optional<HomePage> get(const std::string &source, int64_t now) const;
    // `page` as of `now`, cut to the limits. Without a hero the one kept before stays. The source used
    // longest ago makes room.
    void put(const std::string &source, HomePage page, int64_t now);

    nlohmann::json to_json() const;
    static HomePages from_json(const nlohmann::json &j);  // what cannot be read is left out

 private:
    std::vector<std::pair<std::string, HomePage>> pages_;  // latest first
};

// HomePages in the platform store, read and written on a worker.
class HomePagesStore {
 public:
    HomePagesStore(wnk::storage::KeyValueStore *kv, wnk::async::WorkerPool &pool, wnk::async::MainDispatcher &dispatcher);
    void load(std::function<void()> on_loaded);
    const HomePages &get() const { return pages_; }
    void put(const std::string &source, HomePage page);

 private:
    struct Writer {
        std::mutex mu;
        uint64_t written = 0;
    };
    void save();
    wnk::storage::KeyValueStore *kv_;
    wnk::async::WorkerPool &pool_;
    wnk::async::MainDispatcher &dispatcher_;
    HomePages pages_;
    bool loaded_ = false;
    std::vector<std::pair<std::string, HomePage>> early_;  // put before the stored pages were read
    std::shared_ptr<Writer> writer_ = std::make_shared<Writer>();
    uint64_t seq_ = 0;
    wnk::async::Lifetime life_;
};

}  // namespace csweb::library
