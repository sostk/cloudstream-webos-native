// SPDX-License-Identifier: GPL-3.0-or-later
//
// A film's or series' backdrop, and what a plugin leaves out about it (an addition to CloudStream, which
// shows the gap), from TheMovieDB: plot, year, length, rating, genres, poster and cast. TMDB's backdrop goes before
// the plugin's, which is often small, cropped or missing; all else the plugin says stays. A title that may
// be another one of the same name gives nothing.
#pragma once

#include "runtime/runtime_types.hpp"

#include <string>

namespace csweb::search {

// A film or a series, so not a live event, music, or adult titles.
bool on_tmdb(const std::string &type);

// A plugin's name for it, taken apart: "Title (2021) [Hindi]" is "Title" of 2021. `year` (0: unknown) is
// the plugin's own, which counts for more.
struct TitleKey {
    std::string name;
    int year = 0;
};
TitleKey title_key(const std::string &name, int year);

// The one title in a title_search_url answer that has this very name, made in that year or the one next to
// it; with no year to go by, only when no other has the name. 0: none, or not to be told apart.
int same_title(const std::string &body, const TitleKey &key);

// Everything fill_details() reads, in one answer.
std::string title_details_url(int id, bool series);

// The backdrop in such an answer, empty without one. One of these is told by is_backdrop().
std::string backdrop_url(const std::string &body);
bool is_backdrop(const std::string &url);

// Takes the backdrop and fills the gaps in `d`; whether anything changed.
bool fill_details(const std::string &body, bool series, runtime::Details &d);

}  // namespace csweb::search
