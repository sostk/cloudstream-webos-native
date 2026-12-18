// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/screens/settings_screen.hpp"

#include "core/app_update.hpp"
#include "runtime/network_settings.hpp"
#include "net/proxy_pool.hpp"
#include "settings/preferences.hpp"
#include "settings/proxy_rules.hpp"
#include "ui/dialogs/clear_watch_history.hpp"
#include "ui/dialogs/share_logs.hpp"
#include "ui/dialogs/multi_select.hpp"
#include "ui/theme/theme.hpp"
#include "ui/widgets/glass_dialog.hpp"
#include "ui/widgets/pill_button.hpp"
#include "ui/widgets/sheet_row.hpp"
#include "ui/widgets/side_menu.hpp"

#include "wnk/log.hpp"
#include "wnk/ui/forms.hpp"

#include <algorithm>
#include <cctype>
#include <iterator>
#include <memory>
#include <functional>
#include <set>

#ifndef CSWEB_VERSION
#define CSWEB_VERSION "dev"
#endif

namespace csweb::ui {

using namespace wnk::ui;

namespace {
// A setting with a few values: the row shows the one in use and OK lists them in a side panel.
ValueRow &choice_row(Column &list, const std::string &title, std::vector<std::string> names, int selected,
                     std::function<void(Ui &, int)> on_change) {
    auto state = std::make_shared<int>(selected);
    auto row = std::make_shared<ValueRow *>(nullptr);
    const std::string value = selected >= 0 && selected < static_cast<int>(names.size()) ? names[static_cast<size_t>(selected)] : "";
    auto &r = list.add<ValueRow>(title, value, [=](Ui &ui) {
        show_single_select(ui, title, names, static_cast<size_t>(std::max(0, *state)), [=](Ui &u, size_t i) {
            *state = static_cast<int>(i);
            (*row)->set_value(names[i]);
            if (on_change) on_change(u, static_cast<int>(i));
        });
    });
    *row = &r;
    return r;
}

constexpr float kPagesX = 690;  // where a category's settings start

std::string join(const std::vector<std::string> &v, size_t max) {
    std::string out;
    for (size_t i = 0; i < v.size() && i < max; i++) out += (out.empty() ? "" : ", ") + v[i];
    if (v.size() > max) out += " +" + std::to_string(v.size() - max);
    return out;
}

std::vector<std::string> seek_options() { return {"5 s", "10 s", "15 s", "20 s", "30 s", "45 s", "60 s"}; }
constexpr int kSeekValues[] = {5, 10, 15, 20, 30, 45, 60};
int seek_index(long long seconds) {
    for (int i = 0; i < 7; i++) {
        if (kSeekValues[i] == seconds) return i;
    }
    return 1;
}
constexpr int kSubtitleSizes[] = {75, 100, 125, 150, 175, 200};

// Proxy countries: every country ProxyScrape's free list had proxies for on 2026-11-23 (its
// proxies/countries/<code>/ files), by name. A country that has none at the moment reports that.
struct ProxyCountry {
    const char *name, *code;
};
constexpr ProxyCountry kProxyCountries[] = {
    {"Albania", "al"}, {"Argentina", "ar"}, {"Australia", "au"}, {"Austria", "at"}, {"Bangladesh", "bd"},
    {"Belgium", "be"}, {"Benin", "bj"}, {"Bolivia", "bo"}, {"Brazil", "br"}, {"Bulgaria", "bg"}, {"Cambodia", "kh"},
    {"Cameroon", "cm"}, {"Canada", "ca"}, {"Chile", "cl"}, {"China", "cn"}, {"Colombia", "co"}, {"Cyprus", "cy"},
    {"Czechia", "cz"}, {"Denmark", "dk"}, {"Dominican Republic", "do"}, {"Ecuador", "ec"}, {"Egypt", "eg"},
    {"Finland", "fi"}, {"France", "fr"}, {"Georgia", "ge"}, {"Germany", "de"}, {"Greece", "gr"}, {"Guatemala", "gt"},
    {"Honduras", "hn"}, {"Hong Kong", "hk"}, {"Hungary", "hu"}, {"India", "in"}, {"Indonesia", "id"}, {"Iran", "ir"},
    {"Iraq", "iq"}, {"Italy", "it"}, {"Japan", "jp"}, {"Kazakhstan", "kz"}, {"Kenya", "ke"}, {"Kyrgyzstan", "kg"},
    {"Latvia", "lv"}, {"Lebanon", "lb"}, {"Libya", "ly"}, {"Lithuania", "lt"}, {"Malawi", "mw"}, {"Malaysia", "my"},
    {"Mexico", "mx"}, {"Mongolia", "mn"}, {"Nepal", "np"}, {"Nigeria", "ng"}, {"Pakistan", "pk"},
    {"Palestine", "ps"}, {"Panama", "pa"}, {"Paraguay", "py"}, {"Peru", "pe"}, {"Philippines", "ph"},
    {"Poland", "pl"}, {"Puerto Rico", "pr"}, {"Qatar", "qa"}, {"Romania", "ro"}, {"Russia", "ru"},
    {"Saudi Arabia", "sa"}, {"Serbia", "rs"}, {"Seychelles", "sc"}, {"Singapore", "sg"}, {"South Africa", "za"},
    {"South Korea", "kr"}, {"Spain", "es"}, {"Sweden", "se"}, {"Switzerland", "ch"}, {"Syria", "sy"},
    {"Taiwan", "tw"}, {"Thailand", "th"}, {"The Netherlands", "nl"}, {"Turkey", "tr"}, {"Ukraine", "ua"},
    {"United Arab Emirates", "ae"}, {"United Kingdom", "gb"}, {"United States", "us"}, {"Uruguay", "uy"},
    {"Uzbekistan", "uz"}, {"Venezuela", "ve"}, {"Vietnam", "vn"},
};
const char *country_name(const std::string &code) {
    for (const auto &c : kProxyCountries) {
        if (code == c.code) return c.name;
    }
    return "?";
}

std::string rule_label(const settings::ProxyRule &r) {
    switch (r.type) {
        case settings::ProxyRule::Type::Free: return std::string("Free proxy · ") + country_name(r.country);
        case settings::ProxyRule::Type::Personal: return "My proxy · " + net::proxy_label(r.url);
        case settings::ProxyRule::Type::Off: break;
    }
    return "Direct";
}

// user:password for a proxy URL, each part percent-encoded (':' and '@' are separators there).
std::string url_login(const std::string &user, const std::string &password) {
    auto enc = [](const std::string &v) {
        static const char *hex = "0123456789ABCDEF";
        std::string out;
        for (unsigned char c : v) {
            if (std::isalnum(c) || c == '-' || c == '_' || c == '.' || c == '~') {
                out += static_cast<char>(c);
            } else {
                out += '%';
                out += hex[c >> 4];
                out += hex[c & 15];
            }
        }
        return out;
    };
    if (user.empty() && password.empty()) return {};
    return enc(user) + (password.empty() ? "" : ":" + enc(password));
}
}  // namespace

SettingsScreen::SettingsScreen(app::Services &s) : MenuScreen("Settings"), s_(s) {
    name = "settings";
    // The categories on the left; the focused one's settings on the right.
    auto &side = add<Column>(12);
    side.set_padding({theme::kContentX, 56, 0, 0});
    side.add<Label>("Settings", TextRole::Title).set_font_size(theme::kDisplay).set_bold(true).set_padding({0, 0, 0, 18});
    categories_ = &side.add<Column>(12);
    categories_->set_focus_scope();
    pages_ = &add<View>();
    pages_->set_width(Dim::fill()).set_height(Dim::fill());
    pages_->set_padding({kPagesX, 56, 60, 0});
    auto category = [this](const std::string &title) -> Column & {
        const size_t i = categories_->children().size();
        auto &b = categories_->add<PillButton>(title, "", PillButton::Style::Ghost, [this, i](Ui &ui) {
            show_category(i);
            ui.focus_within(pages_->children()[i].get());
        }, 84);
        b.set_width(Dim::fixed(400));
        b.name = "settings.category." + title;
        auto &scroll = pages_->add<ScrollView>();
        scroll.set_width(Dim::fill()).set_height(Dim::fill());
        scroll.margin = 130;
        scroll.set_focus_scope();
        auto &rows = scroll.add<Column>(14);
        rows.set_width(Dim::fill());
        rows.set_padding({8, 8, 8, 70});
        return rows;
    };
    auto *st = s_.settings;

    auto &profiles = category("Profiles");
    profiles_ = &profiles.add<ValueRow>("Profiles", "", [this](Ui &ui) { s_.router->open_profiles(ui); });
    profiles_->name = "settings.profiles";
    profiles.add<Toggle>("Choose a profile at start", !st->get_bool(settings::kSkipProfileSelect, false), [st](Ui &, bool on) {
        st->set(settings::kSkipProfileSelect, !on);
    }).set_description("With more than one profile; a profile with a PIN always asks").name = "settings.profile_start";

    auto &providers = category("Providers");
    providers.add<ValueRow>("Extensions", "Repositories and plugins", [this](Ui &ui) { s_.router->open_extensions(ui); })
        .name = "settings.extensions";
    langs_ = &providers.add<ValueRow>("Provider languages", "", [this](Ui &ui) { choose_languages(ui); });
    langs_->name = "settings.langs";
    media_ = &providers.add<ValueRow>("Preferred media", "", [this](Ui &ui) { choose_media(ui); });
    media_->set_description("Which sources Home and Search use");
    media_->name = "settings.media";
    providers.add<ValueRow>("Test extensions", "", [this](Ui &ui) { s_.router->open_provider_tests(ui); }).name = "settings.tests";

    auto &network = category("Network");
    {
        // SettingsGeneral: "DNS over HTTPS — Useful for bypassing ISP blocks"; applied at once (initClient).
        std::vector<std::string> names;
        for (const auto &d : settings::dns_choices()) names.push_back(d.name);
        auto &c = choice_row(network, "DNS over HTTPS", names, settings::dns_index(settings::dns_value(*st)),
                                   [this, st](Ui &, int i) {
                                       const int v = settings::dns_choices()[static_cast<size_t>(i)].value;
                                       st->set(settings::kDns, v);
                                       runtime::send_dns(*s_.runtime, v);
                                   });
        c.set_description("Useful for bypassing ISP blocks. Applies to plugins' requests");
        c.name = "settings.dns";
    }

    // Not in CloudStream: videos some services send only to viewers in their country (JioTV: HTTP 451
    // elsewhere) go through a proxy there, per provider: a free public one or the user's own.
    proxies_ = &network.add<ValueRow>("Proxies", "", [this](Ui &ui) { open_proxies(ui); });
    proxies_->set_description("Per provider: send its videos through a free proxy in a chosen country, or your own "
                              "proxy server. Free proxies are slow and change often, and their operators can see "
                              "which sites you reach");
    proxies_->name = "settings.proxies";

    auto &player = category("Player");
    {
        std::vector<std::string> names;
        int sel = 0;
        const int cur = settings::preferred_max_height(*st);
        for (size_t i = 0; i < settings::quality_choices().size(); i++) {
            const int q = settings::quality_choices()[i];
            names.push_back(runtime::quality_label(q));
            if (q == cur) sel = static_cast<int>(i);
        }
        auto &c = choice_row(player, "Preferred quality", names, sel, [st](Ui &, int i) {
            st->set(settings::kQualityPref, settings::quality_choices()[static_cast<size_t>(i)]);
        });
        c.set_description("Highest resolution picked from adaptive streams");
        c.name = "settings.quality";
    }
    player.add<Toggle>("Prefer Dolby Vision", settings::prefer_dolby_vision(*st), [st](Ui &, bool on) {
        st->set(settings::kPreferDolbyVision, on);
    }).set_description(s_.device.dolby_vision == true
                           ? "Choose Dolby Vision streams first. Off: they play as HDR10 where they can"
                           : (s_.device.dolby_vision == false
                                  ? "Prioritize Dolby Vision streams (not supported by this TV display)"
                                  : "Prioritize Dolby Vision streams when available"))
      .name = "settings.dolby_vision";
    player.add<Toggle>("Prefer Dolby Atmos", settings::prefer_dolby_atmos(*st), [st](Ui &, bool on) {
        st->set(settings::kPreferDolbyAtmos, on);
    }).set_description(s_.device.dolby_atmos == true
                           ? "Enable immersive audio pass-through (supported by this TV)"
                           : (s_.device.dolby_atmos == false
                                  ? "Enable immersive audio pass-through (not supported by this TV)"
                                  : "Enable immersive audio pass-through when available"))
      .name = "settings.dolby_atmos";
    player.add<Toggle>("Autoplay next episode", st->get_bool(settings::kAutoplayNext, true), [st](Ui &, bool on) {
        st->set(settings::kAutoplayNext, on);
    }).name = "settings.autoplay";
    choice_row(player, "Seek time with controls shown", seek_options(), seek_index(st->get_int(settings::kSeekOn, 10)),
                     [st](Ui &, int i) { st->set(settings::kSeekOn, kSeekValues[i]); })
        .name = "settings.seek_on";
    choice_row(player, "Seek time with controls hidden", seek_options(), seek_index(st->get_int(settings::kSeekOff, 10)),
                     [st](Ui &, int i) { st->set(settings::kSeekOff, kSeekValues[i]); })
        .name = "settings.seek_off";

    auto &subtitles = category("Subtitles");
    {
        std::vector<std::string> names;
        int sel = 0;
        const std::string cur = settings::subtitle_language(*st);
        for (size_t i = 0; i < settings::subtitle_languages().size(); i++) {
            names.push_back(settings::subtitle_languages()[i].name);
            if (settings::subtitle_languages()[i].tag == cur) sel = static_cast<int>(i);
        }
        auto &c = choice_row(subtitles, "Auto-select language", names, sel, [st](Ui &, int i) {
            st->set(settings::kSubtitleLang, settings::subtitle_languages()[static_cast<size_t>(i)].tag);
        });
        c.set_description("Subtitles in this language turn on when a video has them");
        c.name = "settings.sub_lang";
        std::vector<std::string> sizes;
        int size_sel = 1;
        for (int i = 0; i < 6; i++) {
            sizes.push_back(std::to_string(kSubtitleSizes[i]) + " %");
            if (kSubtitleSizes[i] == st->get_int(settings::kSubtitleSize, 100)) size_sel = i;
        }
        choice_row(subtitles, "Text size", sizes, size_sel, [st](Ui &, int i) { st->set(settings::kSubtitleSize, kSubtitleSizes[i]); })
            .name = "settings.sub_size";
        subtitles.add<Toggle>("Dark box behind the text", st->get_bool(settings::kSubtitleBox, false), [st](Ui &, bool on) {
            st->set(settings::kSubtitleBox, on);
        }).name = "settings.sub_box";
    }

    auto &layout = category("Search and layout");
    layout.add<Toggle>("Show cast in details", st->get_bool(settings::kShowCast, true), [st](Ui &, bool on) {
        st->set(settings::kShowCast, on);
    }).name = "settings.cast";
    layout.add<Toggle>("Backdrops and missing details from TMDB", st->get_bool(settings::kTitleDetails, true), [st](Ui &, bool on) {
        st->set(settings::kTitleDetails, on);
    }).set_description("Backdrops for films and series; plot, year, rating and cast where a plugin leaves them out").name = "settings.title_details";
    layout.add<Toggle>("Find missing cast photos on TMDB", st->get_bool(settings::kCastPhotos, true), [st](Ui &, bool on) {
        st->set(settings::kCastPhotos, on);
    }).name = "settings.cast_photos";

    layout.add<ValueRow>("Clear search history", "", [st](Ui &ui) {
        st->set(settings::kSearchHistory, "[]");
        ui.toast("Search history cleared.");
    }).name = "settings.clear_history";
    // SettingsUIScreen: "Search Suggestions — Show search suggestions while typing", on by default.
    layout.add<Toggle>("Search suggestions while typing", st->get_bool(settings::kSearchSuggestions, true),
                     [st](Ui &, bool on) { st->set(settings::kSearchSuggestions, on); })
        .name = "settings.search_suggestions";
    layout.add<ValueRow>("Clear watch history", "Continue Watching", [this](Ui &ui) {
        confirm_clear_watch_history(ui, s_);
    }).name = "settings.clear_watch_history";

    auto &about = category("About");
    home_ = &about.add<Label>("");
    home_->set_muted(true);
    runtime_ = &about.add<Label>("");
    runtime_->set_muted(true).set_max_lines(3);
    about.add<Label>(std::string("CSWeb TV ") + CSWEB_VERSION + " · runs CloudStream plugins on this TV").set_muted(true);
    // TMDB's terms ask for this notice.
    about.add<Label>("Search suggestions, backdrops, details a plugin leaves out and some cast photos come from TMDB. This product uses the TMDB API but is not "
                     "endorsed or certified by TMDB.").set_muted(true).set_max_lines(2);
    update_ = &about.add<ValueRow>("Check for updates", std::string("Version ") + CSWEB_VERSION,
                                  [this](Ui &ui) { check_for_updates(ui); });
    update_->name = "settings.check_updates";
    // For a bug report: the logs to a phone on the home network (CloudStream: Settings → "Show logcat").
    about.add<ValueRow>("Share logs", "For a bug report", [this](Ui &ui) {
        std::string dir = s_.ctx->runtime_dir();
        open_share_logs(ui, dir, CSWEB_VERSION);
    }).name = "settings.share_logs";
    add_menu(*s_.router, SideMenu::Item::Settings);
    for (const auto &p : pages_->children()) style_form_rows(*p->children().front());
    show_category(0);
    sub_ = s_.plugins_changed.subscribe([this] { refresh(); });
}

void SettingsScreen::show_category(size_t index) {
    for (size_t i = 0; i < categories_->children().size(); i++) {
        static_cast<PillButton *>(categories_->children()[i].get())->set_selected(i == index);
        pages_->children()[i]->set_visible(i == index);
    }
}

// Up and Down stay in the column they are in: past the last setting they must not land on a category (and
// so change the page), nor past the last category on a setting.
bool SettingsScreen::on_action(Ui &ui, const wnk::input::ActionEvent &e) {
    using wnk::input::Action;
    const bool up = e.action == Action::Up, down = e.action == Action::Down;
    if ((up || down) && e.phase != wnk::input::Phase::Release) {
        const auto &cats = categories_->children();
        if (ui.is_focused(up ? cats.front().get() : cats.back().get())) return true;
        if (ui.has_focus_within(pages_)) {
            for (const auto &c : cats) c->set_focusable(false);
            categories_aside_ = true;
        }
    }
    return MenuScreen::on_action(ui, e);
}

void SettingsScreen::update(Ui &ui, float dt) {
    MenuScreen::update(ui, dt);
    if (categories_aside_) {
        categories_aside_ = false;
        for (const auto &c : categories_->children()) c->set_focusable(true);
    }
    for (size_t i = 0; i < categories_->children().size(); i++) {
        if (ui.is_focused(categories_->children()[i].get()) && !pages_->children()[i]->visible()) show_category(i);
    }
}

void SettingsScreen::check_for_updates(Ui &ui) {
    if (checking_) return;
    if (s_.http == nullptr) {
        ui.toast("No network.");
        return;
    }
    checking_ = true;
    update_->set_value("Checking…");
    update_cancel_ = wnk::async::CancellationSource();
    wnk::net::HttpRequest req;
    req.url = core::update_manifest_url();
    req.timeout_ms = 15000;
    req.max_response_bytes = 64u << 10;
    const bool sent = s_.http->send(req, update_cancel_.token(), life_.weak(), [this](wnk::net::HttpResponse res) {
        checking_ = false;
        Ui *u = this->ui();
        const std::string latest = res.ok() ? core::manifest_version(res.body, core::release_app_id()) : std::string();
        if (latest.empty()) {
            WNK_LOGW("csweb", "update check: no release manifest (status %ld)", res.status);
            update_->set_value("Could not check");
            if (u) u->toast("Could not reach GitHub to check for updates.", 4000);
            return;
        }
        if (core::version_newer(latest, CSWEB_VERSION)) {
            update_->set_value("Version " + latest + " available");
            if (u) {
                u->toast("CSWeb TV " + latest + " is available (you have " + CSWEB_VERSION +
                             "). Update it from the Homebrew Channel, or get it at " + core::kReleasesPage + ".",
                         8000);
            }
        } else {
            update_->set_value(std::string("Up to date · ") + CSWEB_VERSION);
            if (u) u->toast("You have the latest version.");
        }
    });
    if (!sent) {
        checking_ = false;
        update_->set_value("Could not check");
    }
}

void SettingsScreen::on_show(Ui &ui) {
    MenuScreen::on_show(ui);
    if (!shown_) ui.focus(categories_->children().front().get());
    shown_ = true;
    refresh();
}

void SettingsScreen::refresh() {
    const settings::Filters f = settings::read_filters(*s_.settings);
    if (f.langs.count(settings::kAllLanguages)) langs_->set_value("All languages");
    else langs_->set_value(join(std::vector<std::string>(f.langs.begin(), f.langs.end()), 4));
    std::vector<std::string> media;
    for (const auto &t : settings::tv_types()) {
        if (f.media.count(t)) media.push_back(t);
    }
    media_->set_value(f.media == settings::default_media() ? "All but NSFW" : media.empty() ? "Any" : join(media, 3));

    {
        const settings::ProxyRules rules = settings::read_proxy_rules(*s_.settings);
        if (rules.empty()) proxies_->set_value("Off");
        else if (rules.size() == 1) proxies_->set_value(rules.begin()->first + " · " + rule_label(rules.begin()->second));
        else proxies_->set_value(std::to_string(rules.size()) + " providers");
    }
    profiles_->set_value(s_.profiles.current().name + (s_.profiles.all().size() > 1 ? " · " + std::to_string(s_.profiles.all().size()) + " profiles" : ""));
    const std::string home = s_.settings->get_string(settings::kHomeProvider);
    home_->set_text("Home source: " + (home.empty() ? std::string("none chosen") : home) + " (change it on Home)");
    std::string state;
    switch (s_.runtime->state()) {
        case runtime::RuntimeClient::State::Stopped: state = "stopped"; break;
        case runtime::RuntimeClient::State::Starting: state = "starting"; break;
        case runtime::RuntimeClient::State::Ready: state = "running"; break;
        case runtime::RuntimeClient::State::Failed: state = "failed: " + s_.runtime->last_error(); break;
    }
    runtime_->set_text("Plugin runtime: " + state + " · " + std::to_string(s_.plugins->providers().size()) +
                       " providers loaded");
}

void SettingsScreen::choose_languages(Ui &ui) {
    // SettingsProviders: "All languages" first, then the languages of the loaded providers.
    std::vector<std::string> tags = {settings::kAllLanguages};
    for (const auto &p : s_.plugins->providers()) {
        if (!p.lang.empty() && std::find(tags.begin(), tags.end(), p.lang) == tags.end()) tags.push_back(p.lang);
    }
    std::sort(tags.begin() + 1, tags.end());
    std::vector<std::string> names;
    for (const auto &t : tags) names.push_back(t == settings::kAllLanguages ? "All languages" : t);
    const auto cur = settings::read_filters(*s_.settings).langs;
    std::set<size_t> checked;
    for (size_t i = 0; i < tags.size(); i++) {
        if (cur.count(tags[i])) checked.insert(i);
    }
    show_multi_select(ui, "Provider languages", names, checked, [this, tags](Ui &, const std::set<size_t> &sel) {
        std::set<std::string> out;
        for (size_t i : sel) out.insert(tags[i]);
        settings::put_set(*s_.settings, settings::kProviderLangs, out);
        refresh();
    });
}

void SettingsScreen::open_proxies(Ui &ui, const std::string &focus) {
    // Every loaded provider, plus any with a rule whose plugin is not loaded now (kept).
    std::vector<std::string> names;
    for (const auto &p : s_.plugins->providers()) {
        if (std::find(names.begin(), names.end(), p.name) == names.end()) names.push_back(p.name);
    }
    const settings::ProxyRules rules = settings::read_proxy_rules(*s_.settings);
    for (const auto &[name, r] : rules) {
        if (std::find(names.begin(), names.end(), name) == names.end()) names.push_back(name);
    }
    auto d = std::make_unique<GlassDialog>("Proxies", "Choose a provider to change how its videos are fetched.");
    Dialog *dlg = d.get();
    auto &list = d->add_list();
    View *first = nullptr, *focused = nullptr;
    if (names.empty()) list.add<Label>("No providers are loaded.");
    for (const auto &name : names) {
        const auto it = rules.find(name);
        auto &row = list.add<ValueRow>(name, it == rules.end() ? "Direct" : rule_label(it->second), [this, dlg, name](Ui &u) {
            dlg->dismiss(u);
            open_proxy_rule(u, name);
        });
        row.name = "proxies." + name;
        if (!first) first = &row;
        if (name == focus) focused = &row;
    }
    style_form_rows(list);
    d->add_button("Done");
    ui.show_dialog(std::move(d));
    if (focused) ui.focus(focused);
    else if (first) ui.focus(first);
}

void SettingsScreen::open_proxy_rule(Ui &ui, const std::string &provider) {
    const settings::ProxyRule cur = settings::proxy_rule_for(*s_.settings, provider);
    auto d = std::make_unique<GlassDialog>(provider, "Now: " + rule_label(cur) + ".");
    auto apply = [this, provider](Ui &u, const settings::ProxyRule &r) {
        settings::set_proxy_rule(*s_.settings, provider, r);
        refresh();
        open_proxies(u, provider);
    };
    using Type = settings::ProxyRule::Type;
    Dialog *dlg = d.get();
    auto option = [&](const char *title, const char *detail, Type type, const char *id, std::function<void(Ui &)> go) {
        auto &row = d->body().add<SheetRow>(title, detail, [dlg, go](Ui &u) {
            dlg->dismiss(u);
            go(u);
        });
        row.set_checked(cur.type == type);
        row.name = id;
    };
    option("Direct", "No proxy", Type::Off, "proxy.direct", [apply](Ui &u) { apply(u, settings::ProxyRule{}); });
    option("Free proxy", "A public one in a country you choose", Type::Free, "proxy.free", [this, provider, cur, apply](Ui &u) {
        std::vector<std::string> names;
        size_t sel = 0;
        for (size_t i = 0; i < std::size(kProxyCountries); i++) {
            names.push_back(kProxyCountries[i].name);
            if (cur.country == kProxyCountries[i].code) sel = i;
        }
        show_single_select(u, provider + ": proxy country", names, sel, [apply](Ui &v, size_t i) {
            settings::ProxyRule r;
            r.type = settings::ProxyRule::Type::Free;
            r.country = kProxyCountries[i].code;
            apply(v, r);
        });
    });
    option("My proxy", "Your own server", Type::Personal, "proxy.mine",
           [this, provider, cur](Ui &u) { open_personal_proxy(u, provider, cur); });
    d->add_button("Cancel", [this, provider](Ui &u) { open_proxies(u, provider); });
    ui.show_dialog(std::move(d));
}

void SettingsScreen::open_personal_proxy(Ui &ui, const std::string &provider, const settings::ProxyRule &cur) {
    auto d = std::make_unique<GlassDialog>(provider + ": my proxy",
                                           "The proxy's address with its port, like socks5://1.2.3.4:1080 or "
                                           "1.2.3.4:8080 (HTTP). Login only if it needs one.");
    Dialog *dlg = d.get();
    auto &addr = d->body().add<TextField>("socks5://host:port or host:port");
    style_field(addr);
    addr.set_width(Dim::fixed(GlassDialog::kContentWidth));
    addr.name = "proxy.mine.address";
    if (cur.type == settings::ProxyRule::Type::Personal) {
        // The saved address without its login (the login fields start empty; leaving them empty
        // keeps the saved login).
        std::string scheme = cur.url.substr(0, cur.url.find("://") + 3);
        addr.set_text(scheme + net::proxy_label(cur.url));
    }
    auto &user = d->body().add<TextField>("Username (optional)");
    style_field(user);
    user.set_width(Dim::fixed(GlassDialog::kContentWidth));
    user.name = "proxy.mine.user";
    auto &pass = d->body().add<TextField>("Password (optional)");
    style_field(pass);
    pass.set_width(Dim::fixed(GlassDialog::kContentWidth));
    pass.set_password(true);
    pass.name = "proxy.mine.password";
    TextField *a = &addr, *us = &user, *pw = &pass;
    auto save = [this, provider, cur, a, us, pw](Ui &u) {
        std::string typed = a->text();
        std::string login = url_login(us->text(), pw->text());
        if (login.empty() && cur.type == settings::ProxyRule::Type::Personal) {
            const size_t s = cur.url.find("://"), at = cur.url.rfind('@');
            if (s != std::string::npos && at != std::string::npos && at > s) login = cur.url.substr(s + 3, at - s - 3);
        }
        if (!login.empty()) {
            const size_t s = typed.find("://");
            typed = s == std::string::npos ? login + "@" + typed : typed.substr(0, s + 3) + login + "@" + typed.substr(s + 3);
        }
        std::string url, error;
        if (!settings::normalize_proxy_url(typed, &url, &error)) {
            u.toast(error, 4000);
            open_personal_proxy(u, provider, cur);
            return;
        }
        settings::ProxyRule r;
        r.type = settings::ProxyRule::Type::Personal;
        r.url = url;
        settings::set_proxy_rule(*s_.settings, provider, r);
        refresh();
        u.toast("Saved: " + provider + " uses " + net::proxy_label(url), 2500);
        open_proxies(u, provider);
    };
    addr.set_on_submit([us](Ui &u, const std::string &) { u.focus(us); });
    user.set_on_submit([pw](Ui &u, const std::string &) { u.focus(pw); });
    pass.set_on_submit([save, dlg](Ui &u, const std::string &) {
        dlg->dismiss(u);
        save(u);
    });
    d->add_button("Cancel", [this, provider](Ui &u) { open_proxies(u, provider); });
    d->add_button("Save", save).name = "proxy.mine.save";
    ui.show_dialog(std::move(d));
    ui.focus(a);
}

void SettingsScreen::choose_media(Ui &ui) {
    // Every TvType, stored as ordinals (prefer_media_type_key_2).
    const auto cur = settings::read_filters(*s_.settings).media;
    std::set<size_t> checked;
    for (size_t i = 0; i < settings::tv_types().size(); i++) {
        if (cur.count(settings::tv_types()[i])) checked.insert(i);
    }
    show_multi_select(ui, "Preferred media", settings::tv_types(), checked, [this](Ui &, const std::set<size_t> &sel) {
        std::set<std::string> out;
        for (size_t i : sel) out.insert(std::to_string(i));
        settings::put_set(*s_.settings, settings::kPreferMediaTypes, out);
        refresh();
    });
}

}  // namespace csweb::ui
