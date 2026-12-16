// SPDX-License-Identifier: GPL-3.0-or-later
//
// How CloudStream's result page arranges a series' episodes (ResultViewModel2): grouped by
// (dub status, season) — EpisodeIndexer — with a missing episode number taken as its position + 1,
// and a group of more than size + 10 episodes split into ranges of `size` by episode number
// (getRanges; the TV page uses 50).
#pragma once

#include "runtime/runtime_types.hpp"

#include <map>
#include <string>
#include <tuple>
#include <vector>

namespace csweb::runtime {

struct EpisodeGroup {
    std::string dub;  // "" (none), else the DubStatus name ("Dubbed", "Subbed")
    int season = 0;
    bool operator<(const EpisodeGroup &o) const { return std::tie(dub, season) < std::tie(o.dub, o.season); }
};

struct EpisodeRange {
    size_t start = 0, length = 0;
    int min_episode = 0, max_episode = 0;
};

std::map<EpisodeGroup, std::vector<Episode>> group_episodes(const std::vector<Episode> &episodes);
std::vector<EpisodeRange> episode_ranges(const std::vector<Episode> &episodes, int size = 50);

// The group a series opens on (ResultViewModel2): season `season`, or the nearest to it. Specials
// (season 0) are therefore not shown first when there is a season 1. end() when there are none.
std::map<EpisodeGroup, std::vector<Episode>>::const_iterator first_group(
    const std::map<EpisodeGroup, std::vector<Episode>> &groups, int season = 1);

// TvType.isMovieType. Some plugins send a film as a series of one episode (CNCVerse's Netflix); like
// CloudStream (ResultViewModel2.getMovie), its first episode is then the film and none are listed.
bool is_movie_type(const std::string &type);
void use_movie(Details &d);

}  // namespace csweb::runtime
