// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/dialogs/share_logs.hpp"

#include "core/log_bundle.hpp"
#include "core/share_server.hpp"
#include "ui/widgets/glass_dialog.hpp"

#include "wnk/log.hpp"
#include "wnk/ui/forms.hpp"

#include <ctime>
#include <memory>

namespace csweb::ui {

using namespace wnk::ui;

namespace {

constexpr const char *kCat = "csweb";
constexpr size_t kMaxBytesEach = 2 << 20;  // the end of each log: enough for a session, small for a phone
constexpr size_t kProblemsShown = 6;

std::string bundle(const std::string &dir, const std::string &version) {
    char when[32] = {};
    const std::time_t now = std::time(nullptr);
    std::tm tm{};
    ::gmtime_r(&now, &tm);
    std::strftime(when, sizeof when, "%Y-%m-%d %H:%M:%S UTC", &tm);
    return core::log_bundle("CSWeb TV " + version + " logs, " + when +
                                "\nPasswords, cookies, tokens and the values in links are removed. What was searched and "
                                "played is not.",
                            {{"This run (events.log)", dir + "/events.log"},
                             {"The run before (events.prev.log)", dir + "/events.prev.log"},
                             {"Plugin runtime (runtime.log)", dir + "/runtime.log"},
                             {"Plugin runtime, the run before (runtime.log.1)", dir + "/runtime.log.1"},
                             {"Last crash (crash.log)", dir + "/crash.log"}},
                            kMaxBytesEach);
}

}  // namespace

void open_share_logs(Ui &ui, const std::string &runtime_dir, const std::string &version) {
    const std::string address = core::pick_lan_address(core::net_interfaces());
    // The dialog owns the server: it stops when the dialog goes, however it goes.
    auto server = std::make_shared<core::ShareServer>();
    std::string error = address.empty() ? std::string("the TV has no network address") : std::string();
    const bool serving = !address.empty() &&
                         server->start("csweb-tv-log.txt", [runtime_dir, version] { return bundle(runtime_dir, version); },
                                       &error);
    std::unique_ptr<GlassDialog> d;
    if (serving) {
        const std::string url = "http://" + address + ":" + std::to_string(server->port()) + server->path();
        WNK_LOGI(kCat, "share logs: offered at %s:%u until the dialog closes", address.c_str(), server->port());
        d = std::make_unique<GlassDialog>("Share logs",
                                          "Scan this with a phone on the same Wi-Fi to download this TV's logs, then "
                                          "attach them to your bug report. They can be fetched only while this is open.");
        auto &row = d->body().add<Row>(32);
        auto &qr = row.add<QrCode>(url);
        qr.set_width(Dim::fixed(280)).set_height(Dim::fixed(280));
        auto &side = row.add<Column>(12);
        side.set_width(Dim::fill());
        side.add<Label>("Or open this on a computer:").set_muted(true);
        side.add<Label>(url).set_max_lines(4);
        side.add<Label>("Passwords, cookies and tokens are removed. What you searched for and played is included.")
            .set_muted(true)
            .set_max_lines(4);
    } else {
        WNK_LOGW(kCat, "share logs: cannot offer them (%s)", error.c_str());
        d = std::make_unique<GlassDialog>("Share logs", "The logs cannot be fetched from this TV (" + error +
                                                            "). These are its latest problems:");
        const auto problems =
            core::recent_problems(core::read_tail(runtime_dir + "/events.log", kMaxBytesEach), kProblemsShown);
        if (problems.empty()) d->body().add<Label>("None").set_muted(true);
        for (const std::string &p : problems) {
            d->body().add<Label>(p).set_max_lines(2).set_width(Dim::fixed(GlassDialog::kContentWidth));
        }
    }
    d->on_dismiss = [server](Ui &) {
        if (server->port() != 0) WNK_LOGI(kCat, "share logs: closed after %d downloads", server->downloads());
        server->stop();
    };
    d->add_button("Done").name = "share_logs.done";
    ui.show_dialog(std::move(d));
}

}  // namespace csweb::ui
