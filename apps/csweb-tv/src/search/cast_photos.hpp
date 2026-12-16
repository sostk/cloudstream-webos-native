// SPDX-License-Identifier: GPL-3.0-or-later
//
// Photos for a cast whose plugin sends only names (an addition to CloudStream, which leaves them empty):
// the title is looked up on TheMovieDB, and the names are compared with that title's own cast. A title
// that is not the same one therefore gives no photos rather than somebody else's.
#pragma once

#include "runtime/runtime_types.hpp"

#include <string>
#include <vector>

namespace csweb::search {

// Is there anything to look up: a film or a series (not a live event, music, or adult titles) with a name
// and at least one person without a photo?
bool wants_cast_photos(const runtime::Details &d);

// The search for the title, without what plugins add in brackets ("Title (2021) [Hindi]").
std::string title_search_url(const std::string &name, bool series);

// The ids worth asking for their cast, best first: the same title, then one that contains it or is
// contained in it; the year nearest to `year` (0: unknown) first. At most `limit`.
std::vector<int> title_ids(const std::string &body, const std::string &name, int year, size_t limit = 2);

std::string cast_url(int id, bool series);

// Fills in the missing photos from a cast_url answer; returns how many. Spelling may differ a little
// ("Radhika Madan" / "Radhikka Madan", "Juhi Chawla" / "Juhi Chawla Mehta") when only one person fits.
size_t add_cast_photos(const std::string &body, std::vector<runtime::Actor> &actors);

}  // namespace csweb::search
