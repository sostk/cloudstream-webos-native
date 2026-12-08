// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/screens/runtime_setup_screen.hpp"

#include "ui/theme/theme.hpp"
#include "ui/widgets/pill_button.hpp"

#include "wnk/log.hpp"
#include "wnk/net/http_stream.hpp"
#include "wnk/ui/widgets.hpp"

#include <cstdio>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr const char *kCat = "csweb";

std::string mb(int64_t bytes) {
    char buf[32];
    std::snprintf(buf, sizeof buf, "%.0f MB", static_cast<double>(bytes) / (1 << 20));
    return buf;
}
}  // namespace

RuntimeSetupScreen::RuntimeSetupScreen(app::Services &s, runtime::RuntimeArchive archive, std::string store, Done done)
    : Screen("Setup"), s_(s), archive_(std::move(archive)), store_(std::move(store)), done_(std::move(done)) {
    name = "runtime_setup";
    auto &col = add<Column>(28);
    col.set_padding({theme::kSafeX, 220, theme::kSafeX, 80});
    col.add<Label>("Getting CSWeb TV ready", TextRole::Title).set_font_size(theme::kDisplay).set_bold(true);
    auto &intro = col.add<Label>("CSWeb TV runs extensions in a plugin runtime that is downloaded once, now" +
                                 (archive_.valid() ? " (" + mb(archive_.size) + ")" : std::string()) +
                                 ". Updates of the app download it again only when it changes.");
    intro.set_muted(true).set_max_lines(3);
    intro.set_width(Dim::fixed(1300));
    bar_ = &col.add<ProgressBar>();
    bar_->set_width(Dim::fixed(1300));
    bar_->set_indeterminate(true);
    status_ = &col.add<Label>("Starting the download…");
    detail_ = &col.add<Label>("");
    detail_->set_muted(true).set_max_lines(3);
    detail_->set_width(Dim::fixed(1300));
    retry_ = &col.add<PillButton>("Try again", "refresh", PillButton::Style::Primary, [this](Ui &) { start(); }, 64);
    retry_->name = "runtime_setup.retry";
    retry_->set_visible(false);
}

RuntimeSetupScreen::~RuntimeSetupScreen() { stop_worker(); }

void RuntimeSetupScreen::on_show(Ui &ui) {
    Screen::on_show(ui);
    if (!started_) start();
}

bool RuntimeSetupScreen::on_back(Ui &) {
    return true;  // nothing works without the runtime; Exit or Home leave the app
}

void RuntimeSetupScreen::stop_worker() {
    cancel_->store(true);
    if (stream_) stream_->interrupt();
    if (worker_.joinable()) worker_.join();
    stream_.reset();
}

void RuntimeSetupScreen::show_error(const std::string &why, bool can_retry) {
    running_ = false;
    bar_->set_visible(false);
    status_->set_text(can_retry ? "The plugin runtime could not be downloaded." : "CSWeb TV cannot set up its plugin runtime here.");
    detail_->set_text(why);
    retry_->set_visible(can_retry);
    if (can_retry) {
        if (Ui *u = this->ui()) u->focus(retry_);
    }
}

void RuntimeSetupScreen::start() {
    if (running_) return;
    started_ = true;
    const std::string machine = runtime::kernel_machine();
    if (const std::string why = runtime::check_can_install(store_, archive_, machine); !why.empty()) {
        WNK_LOGW(kCat, "runtime download: %s", why.c_str());
        show_error(why, why.find("space") != std::string::npos);  // space can be freed; the rest cannot change
        return;
    }
    auto transport = s_.ctx ? s_.ctx->http() : nullptr;
    if (!transport) {
        show_error("There is no network stack.", false);
        return;
    }
    stop_worker();
    cancel_ = std::make_shared<std::atomic<bool>>(false);
    running_ = true;
    retry_->set_visible(false);
    bar_->set_visible(true);
    bar_->set_indeterminate(true);
    status_->set_text("Connecting…");
    detail_->set_text("");
    WNK_LOGI(kCat, "runtime download: %s (%lld bytes, sha256 %.16s…) on %s", archive_.url.c_str(),
             static_cast<long long>(archive_.size), archive_.sha256.c_str(), machine.c_str());

    auto &dispatcher = s_.ctx->dispatcher();
    const auto owner = life_.weak();
    wnk::net::HttpStreamOptions o;
    o.max_retries = 6;
    o.stall_timeout_ms = 30000;
    stream_ = std::make_shared<wnk::net::HttpStream>(transport, archive_.url, o);
    worker_ = std::thread([this, &dispatcher, owner, stream = stream_, cancel = cancel_, archive = archive_, store = store_] {
        wnk::net::HttpStream &src = *stream;
        std::string error, dir;
        if (!src.open()) {
            error = "Could not reach the download (" +
                    (src.http_status() > 0 ? "HTTP " + std::to_string(src.http_status()) : src.error_detail()) + ").";
        } else {
            int last_percent = -1;
            dir = runtime::install_runtime(src, archive, store, *cancel, [&](runtime::InstallProgress p) {
                const int percent = p.total > 0 ? static_cast<int>(p.received * 100 / p.total) : 0;
                if (percent == last_percent) return;
                last_percent = percent;
                dispatcher.post([this, owner, p] {
                    if (!owner.alive()) return;
                    bar_->set_value(p.total > 0 ? static_cast<float>(p.received) / static_cast<float>(p.total) : 0.f);
                    status_->set_text("Downloading the plugin runtime: " + mb(p.received) + " of " + mb(p.total));
                });
            }, &error);
        }
        if (*cancel) return;
        dispatcher.post([this, owner, dir, error] {
            if (!owner.alive()) return;
            running_ = false;
            if (dir.empty()) {
                WNK_LOGW(kCat, "runtime download failed: %s", error.c_str());
                show_error(error, true);
                return;
            }
            WNK_LOGI(kCat, "runtime download: installed in %s", dir.c_str());
            status_->set_text("Ready.");
            if (Ui *u = this->ui()) done_(*u, dir);
        });
    });
}

}  // namespace csweb::ui
