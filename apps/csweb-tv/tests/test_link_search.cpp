// SPDX-License-Identifier: GPL-3.0-or-later
// runtime/LinkSearch against tests/fixtures/fake_runtime.py: one search shared by two screens.
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include "runtime/link_search.hpp"

#include <chrono>
#include <condition_variable>
#include <deque>
#include <mutex>

using namespace csweb::runtime;

namespace {

// The "main thread" of the test: tasks posted from the reader thread run when pump() is called.
struct Loop {
    std::mutex mu;
    std::condition_variable cv;
    std::deque<std::function<void()>> q;
    void post(std::function<void()> f) {
        std::lock_guard<std::mutex> l(mu);
        q.push_back(std::move(f));
        cv.notify_all();
    }
    bool pump_until(const std::function<bool()> &done, int ms = 10000) {
        const auto end = std::chrono::steady_clock::now() + std::chrono::milliseconds(ms);
        while (!done()) {
            std::function<void()> f;
            {
                std::unique_lock<std::mutex> l(mu);
                if (!cv.wait_until(l, end, [&] { return !q.empty(); })) return false;
                f = std::move(q.front());
                q.pop_front();
            }
            f();
        }
        return true;
    }
};

RuntimeClient::SpecFactory fake_spec() {
    return [](csweb::core::ChildSpec *s, std::string *) {
        s->path = "/usr/bin/env";
        s->args = {"python3", CSWEB_FIXTURES "/fake_runtime.py"};
        s->env = {"PATH=/usr/bin:/bin"};
        return true;
    };
}

}  // namespace

TEST("handed_over_while_it_runs") {
    Loop loop;
    RuntimeClient c(fake_spec(), [&](std::function<void()> f) { loop.post(std::move(f)); });
    c.start();
    auto page = LinkSearch::start(c, "P", "u", 5);
    int told = 0;
    auto sub = page->changed.subscribe([&] { told++; });
    REQUIRE(loop.pump_until([&] { return !page->check().empty(); }));
    CHECK_EQ(page->links().size(), size_t(2));  // an address once
    CHECK(!page->done());
    CHECK_EQ(told, 3);
    auto player = page;  // the page closes; the player carries on with the same search
    sub = {};
    page.reset();
    c.request({{"op", "more"}}, {}, {});
    REQUIRE(loop.pump_until([&] { return player->done(); }));
    CHECK(player->ok());
    CHECK_EQ(player->links().size(), size_t(3));
    CHECK_EQ(player->subtitles().size(), size_t(1));
    CHECK_EQ(player->started_ms(), int64_t(5));
    CHECK_EQ(told, 3);
}

TEST("cancelled_when_nobody_holds_it") {
    Loop loop;
    RuntimeClient c(fake_spec(), [&](std::function<void()> f) { loop.post(std::move(f)); });
    c.start();
    auto s = LinkSearch::start(c, "P", "u", 0);
    auto ask = [&] {
        std::string target;
        bool done = false;
        c.request({{"op", "cancelled?"}}, [&](const nlohmann::json &e) { target = e.value("name", ""); }, [&](bool, const std::string &) { done = true; });
        CHECK(loop.pump_until([&] { return done; }));
        return target;
    };
    REQUIRE(loop.pump_until([&] { return !s->check().empty(); }));
    CHECK_EQ(ask(), std::string());
    s.reset();
    CHECK_EQ(ask(), std::string("r1"));
}

TEST("a_listener_may_let_go_of_it") {
    Loop loop;
    RuntimeClient c(fake_spec(), [&](std::function<void()> f) { loop.post(std::move(f)); });
    c.start();
    auto s = LinkSearch::start(c, "P", "u", 0);
    bool gone = false;
    auto sub = s->changed.subscribe([&] {
        s.reset();
        gone = true;
    });
    REQUIRE(loop.pump_until([&] { return gone; }));
    CHECK(s == nullptr);
}

TEST("fails_at_once_without_a_runtime") {
    Loop loop;
    RuntimeClient c([](csweb::core::ChildSpec *, std::string *e) { *e = "none"; return false; }, [&](std::function<void()> f) { loop.post(std::move(f)); });
    c.start();
    auto s = LinkSearch::start(c, "P", "u", 0);
    CHECK(s->done());
    CHECK(!s->ok());
    CHECK_EQ(s->error(), std::string("none"));
}
