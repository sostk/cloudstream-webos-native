// SPDX-License-Identifier: GPL-3.0-or-later
// core/share_server: one file for a phone on the home network, nothing else.
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include "core/share_server.hpp"

#include <arpa/inet.h>
#include <netinet/in.h>
#include <sys/socket.h>
#include <unistd.h>

using namespace csweb::core;

namespace {

std::string fetch(uint16_t port, const std::string &request) {
    const int fd = ::socket(AF_INET, SOCK_STREAM, 0);
    sockaddr_in a{};
    a.sin_family = AF_INET;
    a.sin_port = htons(port);
    a.sin_addr.s_addr = htonl(INADDR_LOOPBACK);
    if (::connect(fd, reinterpret_cast<sockaddr *>(&a), sizeof a) != 0) {
        ::close(fd);
        return "connect failed";
    }
    (void)!::write(fd, request.data(), request.size());
    std::string out;
    char buf[4096];
    for (ssize_t n; (n = ::read(fd, buf, sizeof buf)) > 0;) out.append(buf, static_cast<size_t>(n));
    ::close(fd);
    return out;
}

}  // namespace

TEST("serves_the_file_at_its_secret_path_only") {
    ShareServer s;
    std::string error;
    CHECK(s.start("csweb-log.txt", [] { return std::string("the log\n"); }, &error));
    CHECK(s.port() != 0);
    CHECK_EQ(s.path().size(), size_t(1 + 32 + 1 + 13));  // "/<32 hex>/csweb-log.txt"

    const std::string ok = fetch(s.port(), "GET " + s.path() + " HTTP/1.1\r\nHost: tv\r\n\r\n");
    CHECK(ok.rfind("HTTP/1.1 200 OK\r\n", 0) == 0);
    CHECK(ok.find("Content-Length: 8\r\n") != std::string::npos);
    CHECK(ok.find("attachment; filename=\"csweb-log.txt\"") != std::string::npos);
    CHECK(ok.size() > 8 && ok.compare(ok.size() - 8, 8, "the log\n") == 0);
    CHECK_EQ(s.downloads(), 1);

    CHECK(fetch(s.port(), "GET /csweb-log.txt HTTP/1.1\r\n\r\n").rfind("HTTP/1.1 404", 0) == 0);
    CHECK(fetch(s.port(), "GET / HTTP/1.1\r\n\r\n").rfind("HTTP/1.1 404", 0) == 0);
    CHECK(fetch(s.port(), "POST " + s.path() + " HTTP/1.1\r\n\r\n").rfind("HTTP/1.1 405", 0) == 0);
    const std::string head = fetch(s.port(), "HEAD " + s.path() + " HTTP/1.1\r\n\r\n");
    CHECK(head.rfind("HTTP/1.1 200", 0) == 0);
    CHECK(head.find("the log") == std::string::npos);
    CHECK_EQ(s.downloads(), 2);

    const uint16_t port = s.port();
    s.stop();
    CHECK_EQ(fetch(port, "GET / HTTP/1.1\r\n\r\n"), std::string("connect failed"));
}

TEST("a_new_secret_each_time") {
    ShareServer s;
    CHECK(s.start("a.txt", {}, nullptr));
    const std::string first = s.path();
    CHECK(s.start("a.txt", {}, nullptr));
    CHECK(s.path() != first);
}

TEST("lan_address_prefers_wired_then_wireless") {
    const std::vector<NetInterface> ifs = {{"lo", "127.0.0.1", true, true},
                                           {"wlan0", "192.168.50.33", true, false},
                                           {"eth0", "10.0.0.5", false, false}};
    CHECK_EQ(pick_lan_address(ifs), std::string("192.168.50.33"));  // eth0 is down
    auto wired = ifs;
    wired[2].up = true;
    CHECK_EQ(pick_lan_address(wired), std::string("10.0.0.5"));
    CHECK_EQ(pick_lan_address({{"lo", "127.0.0.1", true, true}}), std::string());
    CHECK_EQ(pick_lan_address({{"tun0", "100.64.0.2", true, false}}), std::string("100.64.0.2"));
}
