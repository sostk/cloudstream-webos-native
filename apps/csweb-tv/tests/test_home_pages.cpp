// SPDX-License-Identifier: GPL-3.0-or-later
// library/home_pages: what is kept of a source's Home page, and for how long.
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include "library/home_pages.hpp"

using namespace csweb::library;
using csweb::runtime::SearchResult;

namespace {
SearchResult item(const std::string &name, const std::string &type) {
    SearchResult r;
    r.name = name, r.url = "https://s/" + name, r.type = type, r.poster_url = "https://s/p", r.year = 2020;
    return r;
}
HomePage page(const std::string &type, size_t items = 1, size_t rows = 1) {
    HomePage p;
    for (size_t r = 0; r < rows; r++) p.rows.push_back({"Row " + std::to_string(r), r == 0, std::vector<SearchResult>(items, item("a", type))});
    return p;
}
constexpr int64_t kNow = 1800000000000, kHour = 3600 * 1000;
}  // namespace

TEST("live_titles_go_sooner") {
    HomePages pages;
    HomePage p = page("Live");
    p.rows.push_back({"Mixed", false, {item("live", "Live"), item("film", "Movie")}});
    p.hero = HomePage::Hero{item("live", "Live"), {}};
    pages.put("A", p, kNow);
    REQUIRE(pages.get("A", kNow + kHour).has_value());
    CHECK_EQ(pages.get("A", kNow + kHour)->rows.size(), size_t(2));
    CHECK(pages.get("A", kNow + kHour)->hero.has_value());
    const auto later = pages.get("A", kNow + 4 * kHour);
    REQUIRE(later.has_value());
    REQUIRE(later->rows.size() == 1);
    REQUIRE(later->rows[0].items.size() == 1);
    CHECK_EQ(later->rows[0].items[0].name, std::string("film"));
    CHECK(!later->hero);
    CHECK(!pages.get("A", kNow + 8 * 24 * kHour));
    CHECK(!pages.get("A", kNow - kHour));  // the clock went back
    CHECK(!pages.get("B", kNow));
}

TEST("limits") {
    HomePages pages;
    pages.put("big", page("Movie", 60, 30), kNow);
    CHECK_EQ(pages.get("big", kNow)->rows.size(), HomePages::kRows);
    CHECK_EQ(pages.get("big", kNow)->rows[0].items.size(), HomePages::kItems);
    for (const char *s : {"b", "c", "d"}) pages.put(s, page("Movie"), kNow);
    pages.put("big", page("Movie"), kNow);  // used again: "b" is now the oldest
    pages.put("e", page("Movie"), kNow);
    CHECK(pages.get("big", kNow).has_value());
    CHECK(!pages.get("b", kNow));
    pages.put("e", HomePage(), kNow);  // an empty page replaces nothing
    CHECK(pages.get("e", kNow).has_value());
}

TEST("hero_stays_without_a_new_one") {
    HomePages pages;
    HomePage p = page("Movie");
    p.hero = HomePage::Hero{item("film", "Movie"), {}};
    pages.put("A", p, kNow);
    pages.put("A", page("Movie"), kNow + 6 * 24 * kHour);
    CHECK(pages.get("A", kNow + 6 * 24 * kHour)->hero.has_value());
    CHECK(!pages.get("A", kNow + 8 * 24 * kHour)->hero);  // by its own age
}

TEST("json") {
    HomePages pages;
    HomePage p = page("Movie", 2);
    p.hero = HomePage::Hero{item("film", "Movie"), {}};
    p.hero->details.name = "Film", p.hero->details.background_url = "https://s/b", p.hero->details.duration = 90;
    pages.put("A", p, kNow);
    const auto back = HomePages::from_json(nlohmann::json::parse(pages.to_json().dump())).get("A", kNow);
    REQUIRE(back.has_value());
    CHECK_EQ(back->rows[0].name, std::string("Row 0"));
    CHECK(back->rows[0].horizontal);
    REQUIRE(back->rows[0].items.size() == 2);
    CHECK_EQ(back->rows[0].items[1].url, std::string("https://s/a"));
    CHECK_EQ(back->rows[0].items[1].year, 2020);
    REQUIRE(back->hero.has_value());
    CHECK_EQ(back->hero->item.name, std::string("film"));
    CHECK_EQ(back->hero->details.background_url, std::string("https://s/b"));
    CHECK_EQ(back->hero->details.duration, 90);
    for (const char *bad : {"null", "{}", "[1,{}]", "[{\"source\":\"A\",\"rows\":[1,{\"items\":[2]}],\"hero\":{\"item\":3}}]"})
        CHECK(!HomePages::from_json(nlohmann::json::parse(bad)).get("A", 0));
}
