// SPDX-License-Identifier: GPL-3.0-or-later
#include "search/title_lookup.hpp"

#include "search/cast_photos.hpp"

#include <utility>

namespace csweb::search {

TitleLookup::~TitleLookup() { cancel_.cancel(); }

void TitleLookup::cancel() {
    cancel_.cancel();
    cancel_ = wnk::async::CancellationSource();
}

bool TitleLookup::find(wnk::net::HttpClient &http, const TitleKey &key, bool series, std::function<void(const std::string &body)> done) {
    cancel();
    wnk::net::HttpRequest req;
    req.url = title_search_url(key.name, series);
    req.timeout_ms = 5000;
    req.max_response_bytes = 1u << 20;
    return http.send(req, cancel_.token(), life_.weak(), [this, &http, key, series, done = std::move(done)](wnk::net::HttpResponse res) {
        const int id = res.ok() ? same_title(res.body, key) : 0;
        if (id == 0) return done({});
        wnk::net::HttpRequest more;
        more.url = title_details_url(id, series);
        more.timeout_ms = 5000;
        more.max_response_bytes = 4u << 20;
        const bool sent = http.send(more, cancel_.token(), life_.weak(), [done](wnk::net::HttpResponse r) { done(r.ok() ? r.body : std::string()); });
        if (!sent) done({});
    });
}

}  // namespace csweb::search
