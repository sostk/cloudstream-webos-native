// SPDX-License-Identifier: GPL-3.0-or-later
#include "core/share_server.hpp"

#include <arpa/inet.h>
#include <cerrno>
#include <cstring>
#include <fcntl.h>
#include <ifaddrs.h>
#include <net/if.h>
#include <netinet/in.h>
#include <poll.h>
#include <random>
#include <sys/socket.h>
#include <unistd.h>

namespace csweb::core {

namespace {

constexpr size_t kMaxRequest = 8192;
constexpr int kClientTimeoutMs = 5000;

std::string random_secret() {
    std::random_device rd;  // getrandom / /dev/urandom on Linux
    static const char hex[] = "0123456789abcdef";
    std::string s;
    for (int i = 0; i < 4; i++) {
        const uint32_t v = rd();
        for (int b = 0; b < 8; b++) s += hex[(v >> (b * 4)) & 0xF];
    }
    return s;
}

bool send_all(int fd, const char *data, size_t size) {
    while (size > 0) {
        const ssize_t n = ::send(fd, data, size, MSG_NOSIGNAL);
        if (n < 0 && errno == EINTR) continue;
        if (n <= 0) {
            if (n < 0 && (errno == EAGAIN || errno == EWOULDBLOCK)) {
                pollfd p{fd, POLLOUT, 0};
                if (::poll(&p, 1, kClientTimeoutMs) > 0) continue;
            }
            return false;
        }
        data += n;
        size -= static_cast<size_t>(n);
    }
    return true;
}

}  // namespace

ShareServer::~ShareServer() { stop(); }

bool ShareServer::start(std::string file_name, Body body, std::string *error, uint16_t port) {
    stop();
    const int fd = ::socket(AF_INET, SOCK_STREAM | SOCK_CLOEXEC, 0);
    if (fd < 0) {
        if (error) *error = std::string("socket: ") + std::strerror(errno);
        return false;
    }
    const int one = 1;
    ::setsockopt(fd, SOL_SOCKET, SO_REUSEADDR, &one, sizeof one);
    sockaddr_in a{};
    a.sin_family = AF_INET;
    a.sin_addr.s_addr = htonl(INADDR_ANY);
    a.sin_port = htons(port);
    socklen_t len = sizeof a;
    if (::bind(fd, reinterpret_cast<sockaddr *>(&a), sizeof a) != 0 || ::listen(fd, 4) != 0 ||
        ::getsockname(fd, reinterpret_cast<sockaddr *>(&a), &len) != 0 || ::pipe2(wake_, O_CLOEXEC) != 0) {
        if (error) *error = std::string("listen: ") + std::strerror(errno);
        ::close(fd);
        return false;
    }
    listen_fd_ = fd;
    port_ = ntohs(a.sin_port);
    file_name_ = std::move(file_name);
    path_ = "/" + random_secret() + "/" + file_name_;
    body_ = std::move(body);
    downloads_ = 0;
    thread_ = std::thread([this] { run(); });
    return true;
}

void ShareServer::stop() {
    if (thread_.joinable()) {
        const char c = 0;
        (void)!::write(wake_[1], &c, 1);
        thread_.join();
    }
    for (int *fd : {&listen_fd_, &wake_[0], &wake_[1]}) {
        if (*fd >= 0) ::close(*fd);
        *fd = -1;
    }
    port_ = 0;
}

void ShareServer::run() {
    for (;;) {
        pollfd p[2] = {{listen_fd_, POLLIN, 0}, {wake_[0], POLLIN, 0}};
        if (::poll(p, 2, -1) < 0) {
            if (errno == EINTR) continue;
            return;
        }
        if (p[1].revents != 0) return;
        if ((p[0].revents & POLLIN) == 0) continue;
        const int client = ::accept4(listen_fd_, nullptr, nullptr, SOCK_CLOEXEC | SOCK_NONBLOCK);
        if (client < 0) continue;
        answer(client);
        ::close(client);
    }
}

void ShareServer::answer(int client) {
    // The request line and headers, until the blank line; a slow or endless one is dropped.
    std::string req;
    char buf[1024];
    while (req.find("\r\n\r\n") == std::string::npos && req.find("\n\n") == std::string::npos) {
        pollfd p{client, POLLIN, 0};
        if (req.size() >= kMaxRequest || ::poll(&p, 1, kClientTimeoutMs) <= 0) return;
        const ssize_t n = ::recv(client, buf, sizeof buf, 0);
        if (n <= 0) return;
        req.append(buf, static_cast<size_t>(n));
    }
    const size_t sp1 = req.find(' '), sp2 = sp1 == std::string::npos ? sp1 : req.find(' ', sp1 + 1);
    const std::string method = req.substr(0, sp1);
    const std::string target = sp2 == std::string::npos ? std::string() : req.substr(sp1 + 1, sp2 - sp1 - 1);
    std::string status = "404 Not Found", type = "text/plain; charset=utf-8", extra, content = "Not found\n";
    if (method != "GET" && method != "HEAD") {
        status = "405 Method Not Allowed";
        content = "Only GET\n";
        extra = "Allow: GET, HEAD\r\n";
    } else if (target == path_) {
        status = "200 OK";
        content = body_ ? body_() : std::string();
        extra = "Content-Disposition: attachment; filename=\"" + file_name_ + "\"\r\n";
        downloads_++;
    }
    const std::string head = "HTTP/1.1 " + status + "\r\nContent-Type: " + type +
                             "\r\nContent-Length: " + std::to_string(content.size()) + "\r\n" + extra +
                             "Cache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nConnection: close\r\n\r\n";
    if (!send_all(client, head.data(), head.size())) return;
    if (method == "GET") send_all(client, content.data(), content.size());
    ::shutdown(client, SHUT_WR);
}

std::string pick_lan_address(const std::vector<NetInterface> &interfaces) {
    auto first = [&](auto &&match) -> std::string {
        for (const NetInterface &i : interfaces) {
            if (i.up && !i.loopback && !i.address.empty() && match(i.name)) return i.address;
        }
        return {};
    };
    auto starts = [](const std::string &s, const char *p) { return s.rfind(p, 0) == 0; };
    std::string a = first([&](const std::string &n) { return starts(n, "eth") || starts(n, "en"); });
    if (a.empty()) a = first([&](const std::string &n) { return starts(n, "wlan") || starts(n, "wl"); });
    if (a.empty()) a = first([](const std::string &) { return true; });
    return a;
}

std::vector<NetInterface> net_interfaces() {
    std::vector<NetInterface> out;
    ifaddrs *list = nullptr;
    if (::getifaddrs(&list) != 0) return out;
    for (ifaddrs *i = list; i != nullptr; i = i->ifa_next) {
        if (i->ifa_addr == nullptr || i->ifa_addr->sa_family != AF_INET) continue;
        char text[INET_ADDRSTRLEN] = {};
        ::inet_ntop(AF_INET, &reinterpret_cast<sockaddr_in *>(i->ifa_addr)->sin_addr, text, sizeof text);
        out.push_back({i->ifa_name ? i->ifa_name : "", text, (i->ifa_flags & IFF_UP) != 0,
                       (i->ifa_flags & IFF_LOOPBACK) != 0});
    }
    ::freeifaddrs(list);
    return out;
}

}  // namespace csweb::core
