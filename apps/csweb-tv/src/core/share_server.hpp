// SPDX-License-Identifier: GPL-3.0-or-later
//
// One file offered to the home network while a dialog is open: a phone scans a QR code of
// http://<the TV>:<port>/<secret>/<name> and downloads it. Nothing leaves the home network, and nothing
// else is served: any other path is 404, and the secret (128 random bits) is new each time.
// Requests are answered one at a time on the server's own thread; stop() (or the destructor) closes
// the port.
#pragma once

#include <atomic>
#include <cstdint>
#include <functional>
#include <string>
#include <thread>
#include <vector>

namespace csweb::core {

class ShareServer {
 public:
    using Body = std::function<std::string()>;  // called on the server's thread for each download

    ShareServer() = default;
    ~ShareServer();
    ShareServer(const ShareServer &) = delete;
    ShareServer &operator=(const ShareServer &) = delete;

    // Listens on every interface at a free port (0) or `port`. False, with *error, if it cannot.
    bool start(std::string file_name, Body body, std::string *error, uint16_t port = 0);
    void stop();

    uint16_t port() const { return port_; }
    const std::string &path() const { return path_; }  // "/<secret>/<file_name>"
    int downloads() const { return downloads_.load(); }

 private:
    void run();
    void answer(int client);

    std::string path_, file_name_;
    Body body_;
    uint16_t port_ = 0;
    int listen_fd_ = -1;
    int wake_[2] = {-1, -1};
    std::atomic<int> downloads_{0};
    std::thread thread_;
};

struct NetInterface {
    std::string name;     // "wlan0"
    std::string address;  // IPv4, "192.168.1.20"
    bool up = false, loopback = false;
};

// The address a phone on the same network reaches this device at: the first interface that is up,
// not loopback, preferring wired, then wireless, then any. Empty if there is none.
std::string pick_lan_address(const std::vector<NetInterface> &interfaces);
std::vector<NetInterface> net_interfaces();

}  // namespace csweb::core
