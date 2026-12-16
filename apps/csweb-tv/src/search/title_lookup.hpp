// SPDX-License-Identifier: GPL-3.0-or-later
//
// Asks TMDB for one title (title_details.hpp): the search, then its details. A new question or the
// end of the owner drops the last one.
#pragma once

#include "search/title_details.hpp"

#include "wnk/async/async.hpp"
#include "wnk/net/http.hpp"

#include <functional>
#include <string>

namespace csweb::search {

class TitleLookup {
 public:
    ~TitleLookup();
    // `done` gets the title_details_url answer, or nothing when the title was not found or not told apart.
    // False when nothing was asked (`done` is not called).
    bool find(wnk::net::HttpClient &http, const TitleKey &key, bool series, std::function<void(const std::string &body)> done);
    void cancel();

 private:
    wnk::async::CancellationSource cancel_;
    wnk::async::Lifetime life_;
};

}  // namespace csweb::search
