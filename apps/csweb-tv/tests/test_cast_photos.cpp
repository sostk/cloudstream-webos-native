// SPDX-License-Identifier: GPL-3.0-or-later
// search/cast_photos: which TMDB title is asked, and whose photo goes to whom.
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include "search/cast_photos.hpp"

using namespace csweb;
using namespace csweb::search;

namespace {
std::vector<runtime::Actor> people(std::vector<std::string> names) {
    std::vector<runtime::Actor> out;
    for (auto &n : names) out.push_back({n, "", ""});
    return out;
}
}  // namespace

TEST("films and series with somebody missing a photo are looked up") {
    runtime::Details d;
    d.name = "A Film";
    d.type = "Movie";
    CHECK(!wants_cast_photos(d));
    d.actors = people({"One Person"});
    CHECK(wants_cast_photos(d));
    d.actors[0].image = "null";
    CHECK(wants_cast_photos(d));
    d.actors[0].image = "https://h/p.jpg";
    CHECK(!wants_cast_photos(d));
    d.actors[0].image.clear();
    for (const char *type : {"Live", "NSFW", "Music"}) {
        d.type = type;
        CHECK(!wants_cast_photos(d));
    }
}

TEST("the title is asked for without what stands in brackets") {
    const auto movie = title_search_url("A Film (2021) [Hindi]", false), tv = title_search_url("[Show]", true);
    CHECK(movie.find("/3/search/movie?") != std::string::npos);
    CHECK(movie.find("&query=A%20Film&") != std::string::npos);
    CHECK(tv.find("/3/search/tv?") != std::string::npos);
    CHECK(tv.find("&query=%5BShow%5D&") != std::string::npos);
    CHECK(cast_url(7, true).find("/3/tv/7/aggregate_credits?") != std::string::npos);
    CHECK(cast_url(7, false).find("/3/movie/7/credits?") != std::string::npos);
}

TEST("the same title comes first, then the nearest year, and unrelated ones never") {
    const std::string body = R"({"results":[
        {"id":1,"title":"Harbour Lights Two","release_date":"2020-01-01"},
        {"id":2,"title":"Something Else","release_date":"2020-01-01"},
        {"id":3,"title":"Harbour Lights","release_date":"1960-01-01"},
        {"id":4,"title":"Harbour-Lights!","release_date":"2019-12-30"},
        {"id":"5","title":"Harbour Lights"}, null]})";
    CHECK(title_ids(body, "Harbour Lights (2020)", 2020, 5) == (std::vector<int>{4, 3, 1}));
    CHECK(title_ids(body, "Harbour Lights", 0) == (std::vector<int>{3, 4}));
    CHECK(title_ids("<html>", "Harbour Lights", 0).empty());
    CHECK(title_ids(R"({"results":{}})", "Harbour Lights", 0).empty());
}

TEST("photos go to the same name, or to the only one that fits") {
    const std::string body = R"({"cast":[
        {"name":"Radhikka Madan","profile_path":"/r.jpg"},
        {"name":"Juhi Chawla Mehta","profile_path":"/j.jpg"},
        {"name":"José Duarte","profile_path":"/d.jpg"},
        {"name":"Sam Lee Park","profile_path":"/s1.jpg"},
        {"name":"Sam Lee Moss","profile_path":"/s2.jpg"},
        {"name":"No Photo","profile_path":null},
        {"name":"Own Photo","profile_path":"/o.jpg"}, 3]})";
    auto a = people({"Radhika Madan", "Juhi Chawla", "Jose Duarte", "Sam Lee", "No Photo", "Juhi", "Stranger", "Own Photo"});
    a[7].image = "https://plugin/own.jpg";
    CHECK_EQ(add_cast_photos(body, a), size_t{3});
    CHECK_EQ(a[0].image, std::string("https://image.tmdb.org/t/p/w185/r.jpg"));
    CHECK_EQ(a[1].image, std::string("https://image.tmdb.org/t/p/w185/j.jpg"));
    CHECK_EQ(a[2].image, std::string("https://image.tmdb.org/t/p/w185/d.jpg"));
    for (size_t i : {3, 4, 5, 6}) CHECK(a[i].image.empty());
    CHECK_EQ(a[7].image, std::string("https://plugin/own.jpg"));
    CHECK_EQ(add_cast_photos(R"({"status_message":"Invalid API key"})", a), size_t{0});
}
