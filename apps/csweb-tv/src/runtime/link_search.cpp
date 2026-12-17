// SPDX-License-Identifier: GPL-3.0-or-later
#include "runtime/link_search.hpp"

#include <algorithm>

namespace csweb::runtime {

std::shared_ptr<LinkSearch> LinkSearch::start(RuntimeClient &runtime, const std::string &provider, const std::string &data, int64_t now_ms) {
    std::shared_ptr<LinkSearch> s(new LinkSearch(runtime, now_ms));
    // The handlers keep the search alive while they run: a listener may be the last to let go of it.
    s->request_ = runtime.request(
        {{"op", "links"}, {"provider", provider}, {"url", data}, {"withHeaders", true}},
        [weak = std::weak_ptr<LinkSearch>(s)](const nlohmann::json &e) {
            const auto self = weak.lock();
            if (!self) return;
            const std::string ev = e.value("event", "");
            if (ev == "link") {
                Link l = parse_link(e);
                if (std::any_of(self->links_.begin(), self->links_.end(), [&](const Link &o) { return o.url == l.url; })) return;
                self->links_.push_back(std::move(l));
            } else if (ev == "subtitle") {
                self->subtitles_.push_back(parse_subtitle(e));
            } else if (ev == "site_check") {
                self->check_ = site_check_text(e, "You can wait, or go back.");
            } else {
                return;
            }
            self->changed.emit();
        },
        [weak = std::weak_ptr<LinkSearch>(s)](bool ok, const std::string &error) {
            const auto self = weak.lock();
            if (!self) return;
            self->done_ = true;
            self->ok_ = ok;
            if (!ok) self->error_ = error;
            self->changed.emit();
        });
    return s;
}

LinkSearch::~LinkSearch() {
    if (!done_ && request_ != 0) runtime_.cancel(request_);
}

}  // namespace csweb::runtime
