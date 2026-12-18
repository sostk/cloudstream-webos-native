// SPDX-License-Identifier: GPL-3.0-or-later
// core/log_bundle: the logs a user sends with a bug report, masked on the way out.
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include "core/log_bundle.hpp"

#include <cstdio>
#include <fstream>
#include <unistd.h>

using namespace csweb::core;

namespace {

std::string temp_file(const std::string &name, const std::string &text) {
    const std::string path = "/tmp/csweb-test-log-bundle-" + std::to_string(::getpid()) + "-" + name;
    std::ofstream(path, std::ios::binary) << text;
    return path;
}

}  // namespace

TEST("tail_starts_at_a_whole_line") {
    const std::string p = temp_file("tail", "first line\nsecond line\nthird\n");
    CHECK_EQ(read_tail(p, 1000), std::string("first line\nsecond line\nthird\n"));
    CHECK_EQ(read_tail(p, 12), std::string("third\n"));  // "ond line\n" is cut, so it starts after it
    bool missing = false;
    CHECK_EQ(read_tail(p + ".none", 100, &missing), std::string());
    CHECK(missing);
    std::remove(p.c_str());
}

TEST("lines_are_masked") {
    CHECK_EQ(redact_log_line("GET https://cdn.example/v.m3u8?token=abc123"),
             std::string("GET https://cdn.example/v.m3u8?token=<redacted>"));
    CHECK_EQ(redact_log_line("headers: Cookie: cf_clearance=xyz; sid=42"), std::string("headers: Cookie: <redacted>"));
    CHECK_EQ(redact_log_line("{\"set-cookie\":\"a=b\"}"), std::string("{\"set-cookie\": <redacted>"));
    CHECK_EQ(redact_log_line("plain line"), std::string("plain line"));
}

TEST("bundle_has_each_part_masked") {
    const std::string a = temp_file("a", "      10 INFO  [csweb] (1) opened https://x.example/a.mp4?sig=SECRET\n");
    const std::string out = log_bundle("CSWeb TV 1.0.2", {{"This run", a}, {"Runtime", a + ".none"}}, 1 << 20);
    CHECK(out.rfind("CSWeb TV 1.0.2\n", 0) == 0);
    CHECK(out.find("===== This run =====\n") != std::string::npos);
    CHECK(out.find("SECRET") == std::string::npos);
    CHECK(out.find("===== Runtime =====\n(none)\n") != std::string::npos);
    std::remove(a.c_str());
}

TEST("recent_problems_are_warnings_and_errors") {
    const std::string log = "      10 INFO  [csweb] (1) a WARN in a message\n"
                            "      20 WARN  [media] (2) one\n"
                            "      30 DEBUG [key] (2) x\n"
                            "      40 ERROR [csweb] (1) two https://h.example/p?k=v\n"
                            "      50 FATAL [app] (1) three\n";
    const auto all = recent_problems(log, 10);
    CHECK_EQ(all.size(), size_t(3));
    CHECK(all[0].find("one") != std::string::npos);
    CHECK(all[1].find("k=v") == std::string::npos);
    const auto last = recent_problems(log, 2);
    CHECK_EQ(last.size(), size_t(2));
    CHECK(last[0].find("two") != std::string::npos);
    CHECK(last[1].find("three") != std::string::npos);
}
