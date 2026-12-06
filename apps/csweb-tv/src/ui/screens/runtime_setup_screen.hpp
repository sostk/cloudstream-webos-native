// SPDX-License-Identifier: GPL-3.0-or-later
//
// First start of a package without the plugin runtime (runtime/runtime_install.hpp): downloads and
// installs it with progress, then calls `done` with the installed directory (the app starts the
// runtime and pops this screen). A failure shows why and offers to try again; a TV that cannot use
// the download (32-bit kernel, read-only app directory, no space) is told what to install instead.
#pragma once

#include "app/router.hpp"
#include "runtime/runtime_install.hpp"

#include "wnk/async/async.hpp"
#include "wnk/net/http.hpp"
#include "wnk/ui/navigation.hpp"

#include <atomic>
#include <functional>
#include <memory>
#include <string>
#include <thread>

namespace wnk::net {
class HttpStream;
}
namespace wnk::ui {
class Label;
class ProgressBar;
}  // namespace wnk::ui

namespace csweb::ui {

class PillButton;

class RuntimeSetupScreen : public wnk::ui::Screen {
 public:
    using Done = std::function<void(wnk::ui::Ui &, const std::string &dir)>;
    RuntimeSetupScreen(app::Services &s, runtime::RuntimeArchive archive, std::string store, Done done);
    ~RuntimeSetupScreen() override;
    void on_show(wnk::ui::Ui &ui) override;
    bool on_back(wnk::ui::Ui &ui) override;

 private:
    void start();
    void stop_worker();
    void show_error(const std::string &why, bool can_retry);

    app::Services &s_;
    runtime::RuntimeArchive archive_;
    std::string store_;
    Done done_;
    wnk::ui::Label *status_ = nullptr, *detail_ = nullptr;
    wnk::ui::ProgressBar *bar_ = nullptr;
    PillButton *retry_ = nullptr;
    std::thread worker_;
    std::shared_ptr<wnk::net::HttpStream> stream_;  // interrupted to stop the worker at once
    std::shared_ptr<std::atomic<bool>> cancel_ = std::make_shared<std::atomic<bool>>(false);
    bool running_ = false, started_ = false;
    wnk::async::Lifetime life_;
};

}  // namespace csweb::ui
