// SPDX-License-Identifier: GPL-3.0-or-later
//
// What a plugin leaves out about a film or a series (an addition to CloudStream, which shows the gap),
// from TheMovieDB: plot, year, length, rating, genres, artwork and cast. What the plugin says stays, and a title
// that may be another one of the same name gives nothing.
#pragma once

#include "runtime/runtime_types.hpp"

#include <string>

namespace csweb::search {

// A film or a series (not a live event, music, or adult titles) with something missing?
bool wants_title_details(const runtime::Details &d);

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

// Fills the gaps in `d`; whether there was anything to fill in.
bool fill_details(const std::string &body, bool series, runtime::Details &d);

}  // namespace csweb::search
