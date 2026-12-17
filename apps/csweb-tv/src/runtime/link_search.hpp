// SPDX-License-Identifier: GPL-3.0-or-later
//
// One loadLinks call and what it has found so far. Shared by the screens that show it: a live stream's page hands
// its search to the player, which takes it over where it is (some providers take minutes to try every source).
// The search is cancelled when the last of them lets go of it.
#pragma once

#include "core/signal.hpp"
#include "runtime/runtime_client.hpp"
#include "runtime/runtime_types.hpp"

#include <cstdint>
#include <memory>
#include <string>
#include <vector>

namespace csweb::runtime {

class LinkSearch {
 public:
    static std::shared_ptr<LinkSearch> start(RuntimeClient &runtime, const std::string &provider, const std::string &data, int64_t now_ms);
    ~LinkSearch();
    LinkSearch(const LinkSearch &) = delete;
    LinkSearch &operator=(const LinkSearch &) = delete;

    // In the order found, an address once (RepoLinkGenerator). Both only grow.
    const std::vector<Link> &links() const { return links_; }
    const std::vector<Subtitle> &subtitles() const { return subtitles_; }
    const std::string &check() const { return check_; }  // the site asks for a check: what to tell the viewer
    bool done() const { return done_; }
    bool ok() const { return ok_; }
    const std::string &error() const { return error_; }
    int64_t started_ms() const { return started_ms_; }

    core::Signal changed;  // any of the above

 private:
    LinkSearch(RuntimeClient &runtime, int64_t now_ms) : runtime_(runtime), started_ms_(now_ms) {}
    RuntimeClient &runtime_;
    RuntimeClient::RequestId request_ = 0;
    int64_t started_ms_;
    std::vector<Link> links_;
    std::vector<Subtitle> subtitles_;
    std::string check_, error_;
    bool done_ = false, ok_ = false;
};

}  // namespace csweb::runtime
