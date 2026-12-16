// SPDX-License-Identifier: GPL-3.0-or-later
// search/title_details: which title is taken for the plugin's, and what it may fill in.
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include "search/title_details.hpp"

using namespace csweb;
using namespace csweb::search;

TEST("a title with gaps is looked up, a full one or an event is not") {
    runtime::Details d;
    d.name = "A Film";
    d.type = "Movie";
    CHECK(wants_title_details(d));
    d.plot = std::string(80, 'x');
    d.year = 2020;
    d.duration = 90;
    d.score = "7.0";
    d.tags = {"Drama"};
    d.background_url = "https://h/b.jpg";
    d.actors = {{"One Person", "", ""}};
    CHECK(!wants_title_details(d));
    d.score = "null";
    CHECK(wants_title_details(d));
    d.type = "Live";
    CHECK(!wants_title_details(d));
}

TEST("the year in the name is used, and what follows it is not part of the title") {
    const TitleKey a = title_key("A Film (2021) [Hindi] 1080p", 0);
    CHECK_EQ(a.name, std::string("A Film"));
    CHECK_EQ(a.year, 2021);
    CHECK_EQ(title_key("A Film (2021)", 2020).year, 2020);
    CHECK_EQ(title_key("2012", 0).name, std::string("2012"));
    CHECK_EQ(title_key("A Film (Extended)", 0).name, std::string("A Film (Extended)"));
}

TEST("only the same name in the same year or the next is the same title") {
    const std::string body = R"({"results":[
        {"id":1,"title":"Harbour Lights Two","release_date":"2020-01-01"},
        {"id":2,"title":"Harbour Lights","release_date":"1960-01-01"},
        {"id":3,"title":"Harbour-Lights!","release_date":"2019-12-30"}, null]})";
    CHECK_EQ(same_title(body, {"Harbour Lights", 2020}), 3);
    CHECK_EQ(same_title(body, {"Harbour Lights", 1990}), 0);
    CHECK_EQ(same_title(body, {"Harbour Lights", 0}), 0);      // two of that name
    CHECK_EQ(same_title(body, {"Harbour Lights Two", 0}), 1);  // one
    CHECK_EQ(same_title(body, {"Harbour", 2020}), 0);
    CHECK_EQ(same_title("<html>", {"Harbour Lights", 2020}), 0);
}

TEST("gaps are filled and the plugin's own words stay") {
    const std::string body = R"({"overview":"A long enough plot about a harbour, its lights, and whoever keeps them burning.",
        "runtime":101,"release_date":"2020-02-03","vote_average":7.25,"vote_count":400,"backdrop_path":"/b.jpg","poster_path":"/p.jpg",
        "genres":[{"name":"Drama"},{"id":4}],"credits":{"cast":[{"name":"One Person","character":"Keeper","profile_path":"/o.jpg"},
        {"name":"Two Person","profile_path":null},{"character":"Nobody"}]}})";
    runtime::Details d;
    d.name = "Harbour Lights";
    d.score = "null";
    d.poster_url = "https://h/own.jpg";
    CHECK(fill_details(body, false, d));
    CHECK_EQ(d.year, 2020);
    CHECK_EQ(d.duration, 101);
    CHECK(d.score == "7.2" || d.score == "7.3");
    CHECK_EQ(d.poster_url, std::string("https://h/own.jpg"));
    CHECK_EQ(d.background_url, std::string("https://image.tmdb.org/t/p/w1280/b.jpg"));
    CHECK(d.tags == (std::vector<std::string>{"Drama"}));
    REQUIRE(d.actors.size() == 2);
    CHECK_EQ(d.actors[0].role, std::string("Keeper"));
    CHECK_EQ(d.actors[1].image, std::string());
    CHECK(!fill_details(body, false, d));  // nothing left to fill
    CHECK(!fill_details("[]", false, d));
    runtime::Details tv;
    CHECK(fill_details(R"({"first_air_date":"2011-01-01","runtime":5,"aggregate_credits":{"cast":[{"name":"A B","roles":[{"character":"C"}]}]}})", true, tv));
    CHECK_EQ(tv.year, 2011);
    CHECK_EQ(tv.duration, 0);
    CHECK_EQ(tv.actors.at(0).role, std::string("C"));
}
