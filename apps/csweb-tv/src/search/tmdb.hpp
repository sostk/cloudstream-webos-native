// SPDX-License-Identifier: GPL-3.0-or-later
//
// Requests to TheMovieDB (api.themoviedb.org/3), for search suggestions, missing details and cast photos, with the key
// CloudStream publishes for its own (SearchSuggestionApi.TMDB_API_KEY). To use another, change it in
// tmdb.cpp only. The addresses carry the key and what is being looked at: never log them.
#pragma once

#include <string>
#include <utility>
#include <vector>

namespace csweb::search {

// `path` as "search/multi"; the parameters follow the key, encoded as OkHttp's addQueryParameter does.
std::string tmdb_url(const std::string &path, const std::vector<std::pair<std::string, std::string>> &params = {});

// A name as lower-case words without accents, punctuation and doubled letters, for comparing.
std::vector<std::string> title_words(const std::string &s);

}  // namespace csweb::search
