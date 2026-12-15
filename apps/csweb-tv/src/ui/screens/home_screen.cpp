// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/screens/home_screen.hpp"

#include "core/guard.hpp"
#include "settings/preferences.hpp"
#include "ui/dialogs/clear_watch_history.hpp"
#include "ui/theme/theme.hpp"
#include "ui/widgets/art.hpp"
#include "ui/widgets/glass_dialog.hpp"
#include "ui/widgets/pill_button.hpp"
#include "ui/widgets/poster_card.hpp"
#include "ui/widgets/side_menu.hpp"
#include "ui/widgets/type_chips.hpp"

#include "wnk/log.hpp"

#include <algorithm>
#include <cctype>
#include <ctime>
#include <functional>
#include <memory>
#include <set>

namespace csweb::ui {

using namespace wnk::ui;
using settings::kHomeProvider;
using settings::kNoneProvider;
using settings::kRandomProvider;

namespace {
constexpr const char *kCat = "csweb";
constexpr wnk::Size kPosterCell = PosterCard::cell(theme::kPosterW, theme::kPosterH);
constexpr wnk::Size kStillCell = PosterCard::cell(theme::kStillW, theme::kStillH);
constexpr wnk::Size kResumeCell = PosterCard::cell(theme::kStillW, theme::kStillH, true);
constexpr float kStillAspect = theme::kStillH / theme::kStillW;
constexpr float kBannerH = 580;   // the featured title, edge to edge at the top
constexpr float kTopClear = 170;  // below the source button, when there is no featured title

// Row titles line up with the pictures; the rows themselves start kRowLead further left, with room
// for a focused card.
Label &row_title(View &to, const std::string &text) {
    auto &l = to.add<Label>(text);
    l.set_bold(true).set_font_size(theme::kHeadline).set_padding({kRowLead, 0, 0, 0});
    return l;
}
}  // namespace

HomeScreen::HomeScreen(app::Services &s) : MenuScreen("Home"), s_(s) {
    name = "home";
    auto &scroll = add<ScrollView>();
    scroll.margin = 110;
    auto &layers = scroll.add<View>();  // the page, and the source button over its top right corner
    layers.set_width(Dim::fill());
    auto &page = layers.add<Column>(0);
    page.set_width(Dim::fill());

    // CloudStream's TV home: the featured title is a banner at the top of the scrolling list
    // (home_preview_info_btt), not a background behind every row; it scrolls away with the page.
    banner_ = &page.add<View>();
    banner_->set_width(Dim::fill()).set_height(Dim::fixed(kBannerH));
    banner_->set_visible(false);
    art_ = &banner_->add<HeroArt>();
    art_->set_width(Dim::fill()).set_height(Dim::fill());
    hero_ = &banner_->add<Column>(18);
    hero_->set_width(Dim::fixed(theme::kContentX + 760)).set_height(Dim::fill());
    hero_->set_padding({theme::kContentX, 0, 0, 0});
    hero_->set_align(Align::Start, Align::Center);
    hero_->set_justify(Align::Center);

    content_ = &page.add<Column>(8);
    content_->set_width(Dim::fill());

    hero_title_ = &hero_->add<Label>("", TextRole::Title);
    hero_title_->set_font_size(theme::kHero).set_bold(true).set_max_lines(2);
    hero_meta_ = &hero_->add<Label>("");
    hero_meta_->set_font_size(34);
    auto &buttons = hero_->add<wnk::ui::Row>(20);
    buttons.set_padding({0, 18, 0, 0});
    hero_play_ = &buttons.add<PillButton>("Details", "play", PillButton::Style::Primary, [this](Ui &ui) {
        if (!hero_item_.url.empty()) s_.router->open_details(ui, provider_, hero_item_);
    }, theme::kPillH);
    hero_play_->name = "home.hero.open";
    hero_info_ = &buttons.add<PillButton>("Another pick", "refresh", PillButton::Style::Glass,
                                          [this](Ui &) { pick_hero(); }, theme::kPillH);
    hero_info_->name = "home.hero.another";

    state_ = &content_->add<Column>(28);
    state_->set_padding({kRowLead, 0, theme::kSafeX, 30});
    state_text_ = &state_->add<Label>("Loading plugins…", TextRole::Title);
    state_text_->set_max_lines(3);
    state_button_ = &state_->add<PillButton>("Open extensions", "extensions", PillButton::Style::Primary, [this](Ui &ui) {
        if (state_action_ == StateAction::Extensions) s_.router->open_extensions(ui);
        else open_provider_picker(ui);
    });
    state_button_->name = "home.state.action";
    state_button_->set_visible(false);

    resume_title_ = &content_->add<wnk::ui::Row>(20);
    row_title(*resume_title_, "Continue watching").set_align(Align::Start, Align::Center);
    auto &clear_resume = resume_title_->add<PillButton>("Clear history", "trash", PillButton::Style::Glass,
                                                        [this](Ui &ui) {
        // The row goes away with its button: keep focus near it, not on the profile button.
        confirm_clear_watch_history(ui, s_, [this](Ui &u) {
            u.focus(banner_->visible() ? static_cast<View *>(hero_play_) : menu_->current());
        });
    }, 56);
    clear_resume.name = "home.resume.clear";
    resume_rail_ = &add_card_row(*content_, kResumeCell);
    resume_rail_->name = "home.resume";
    resume_rail_->on_activate = [this](Ui &ui, size_t i) {
        if (i >= resume_.size()) return;
        const auto &r = resume_[i];
        runtime::SearchResult item;
        item.name = r.show.name;
        item.url = r.show.url;
        item.api_name = r.show.provider;
        item.type = r.show.type;
        item.poster_url = r.show.poster_url;
        item.year = r.show.year;
        s_.router->open_details(ui, r.show.provider, item, true);
    };
    because_title_ = &row_title(*content_, "");
    because_title_->set_visible(false);
    because_rail_ = &add_card_row(*content_, kPosterCell);
    because_rail_->set_visible(false);
    because_rail_->name = "home.because";
    because_rail_->on_activate = [this](Ui &ui, size_t i) {
        if (i < because_items_.size()) s_.router->open_details(ui, because_provider_, because_items_[i]);
    };
    library_sub_ = s_.library->changed.subscribe([this] { rebuild_resume(); });
    profile_sub_ = s_.profile_changed.subscribe([this] {
        Ui *u = this->ui();
        if (u == nullptr) return;
        refresh(*u);
        if (s_.router->nav().top() == this) u->focus(menu_->current());
    });
    rebuild_resume();

    rows_box_ = &content_->add<Column>(8);

    auto &corner = layers.add<wnk::ui::Row>(28);
    corner.set_align(Align::End, Align::Start);
    corner.set_padding({0, theme::kSafeTop, 56, 0});
    clock_ = &corner.add<Label>("");
    clock_->set_bold(true).set_font_size(34).set_align(Align::Start, Align::Center);
    provider_button_ = &corner.add<PillButton>("Source", "extensions", PillButton::Style::Glass,
                                               [this](Ui &ui) { open_provider_picker(ui); }, 76);
    provider_button_->set_max_width(420);  // clear of the hero's poster, clock included
    provider_button_->name = "home.provider";

    add_menu(*s_.router, SideMenu::Item::Home);
    set_banner(false);

    plugins_sub_ = s_.plugins_changed.subscribe([this] {
        if (Ui *u = ui()) refresh(*u);
    });
}

HomeScreen::~HomeScreen() { cancel_requests(); }

void HomeScreen::on_show(Ui &ui) {
    MenuScreen::on_show(ui);
    if (!shown_) ui.focus(menu_->current());
    shown_ = true;
    refresh(ui);
}

void HomeScreen::update_because() {
    if (resume_.empty()) {
        because_key_.clear();
        because_items_.clear();
        because_title_->set_visible(false);
        because_rail_->set_visible(false);
        return;
    }
    const library::Show show = resume_.front().show;
    const std::string key = show.provider + "\n" + show.url;
    if (key == because_key_ || because_loading_) return;
    if (s_.runtime->state() != runtime::RuntimeClient::State::Ready || !s_.plugins->provider(show.provider)) return;
    because_loading_ = true;
    auto details = std::make_shared<runtime::Details>();
    s_.runtime->request({{"op", "details"}, {"provider", show.provider}, {"url", show.url}},
                        [details](const nlohmann::json &e) {
                            if (e.value("event", "") == "details") *details = runtime::parse_details(e);
                        },
                        core::guarded(life_.weak(), [this, show, key, details](bool ok, const std::string &) {
                            because_loading_ = false;
                            because_key_ = key;  // not asked again for this show, even when it failed
                            because_items_ = ok ? details->recommendations : std::vector<runtime::SearchResult>{};
                            because_provider_ = show.provider;
                            const bool any = !because_items_.empty();
                            WNK_LOGI(kCat, "home: %zu recommendations after %s", because_items_.size(), show.name.c_str());
                            because_title_->set_text("Because you watched " + show.name);
                            because_title_->set_visible(any);
                            because_rail_->set_visible(any);
                            because_rail_->set_items(because_items_.size(), [this](Ui &, size_t i) {
                                const auto &it = because_items_[i];
                                return std::make_unique<PosterCard>(it.name, it.poster_url,
                                                                    it.year > 0 ? std::to_string(it.year) : std::string());
                            });
                            // The most recent show may have changed while this loaded.
                            update_because();
                        }));
}

void HomeScreen::rebuild_resume() {
    resume_ = s_.library->get().resume_list();
    update_because();
    resume_title_->set_visible(!resume_.empty());
    resume_rail_->set_visible(!resume_.empty());
    resume_rail_->set_items(resume_.size(), [this](Ui &, size_t i) {
        const auto &r = resume_[i];
        const auto at = s_.library->get().view_pos(r.show.provider, r.episode.data);
        std::string line = r.episode.name;
        if (line.empty() && at && at->duration_ms > at->position_ms)
            line = std::to_string(std::max<int64_t>(1, (at->duration_ms - at->position_ms) / 60000)) + " min left";
        auto card = std::make_unique<PosterCard>(r.show.name, r.show.poster_url, line, kStillAspect);
        card->set_progress(at ? library::visual_progress(*at) : 0);
        return card;
    });
}

void HomeScreen::cancel_requests() {
    for (auto id : requests_) s_.runtime->cancel(id);
    requests_.clear();
    pending_.clear();
}

std::string HomeScreen::chosen_provider() const {
    // HomeViewModel.loadAndCancel: the stored provider if it is loaded, else nothing (CloudStream does
    // not pick one by itself; the viewer chooses).
    const std::string want = s_.settings->get_string(kHomeProvider);
    for (const auto &p : s_.plugins->providers()) {
        if (p.name == want) return p.name;
    }
    return {};
}

std::string HomeScreen::random_provider() const {
    // HomeViewModel: a random provider among those the settings allow on Home.
    std::vector<std::string> with_home;
    for (const auto &p : settings::preferred_providers(s_.plugins->providers(), settings::read_filters(*s_.settings), true))
        with_home.push_back(p.name);
    if (with_home.empty()) return {};
    return with_home[std::uniform_int_distribution<size_t>(0, with_home.size() - 1)(rng_)];
}

void HomeScreen::set_state_text(const std::string &text, StateAction action) {
    state_->set_visible(!text.empty());
    state_text_->set_text(text);
    state_action_ = action;
    state_button_->set_visible(action != StateAction::None);
    state_button_->set_text(action == StateAction::Extensions ? "Open extensions" : "Choose a source");
    state_button_->set_icon(action == StateAction::Extensions ? "extensions" : "chevron-down");
}

void HomeScreen::refresh(Ui &ui) {
    update_because();  // the runtime or the show's plugin may have become ready
    if (s_.runtime->state() == runtime::RuntimeClient::State::Failed) {
        set_state_text("The plugin runtime could not start: " + s_.runtime->last_error(), StateAction::None);
        provider_button_->set_text("Source");
        return;
    }
    if (s_.plugins->installed().empty() && !s_.plugins->loading()) {
        set_state_text("No extensions installed yet. Add a repository, then install the plugins you want.",
                       StateAction::Extensions);
        provider_button_->set_text("Source");
        return;
    }
    const std::string want = chosen_provider();
    if (want.empty() && s_.plugins->loading()) {
        set_state_text("Loading plugins…", StateAction::None);  // the stored provider may still load
        return;
    }
    if (want == provider_ && (!rows_.empty() || !requests_.empty() || !pending_.empty())) return;
    load(ui, want);
}

void HomeScreen::load(Ui &ui, const std::string &provider) {
    cancel_requests();
    rows_.clear();
    rows_box_->clear_children();
    hero_seen_.clear();
    hero_set_ = false;
    set_banner(false);
    art_->set_art({}, {});
    provider_ = provider;
    provider_button_->set_text(provider.empty() ? "Source: none" : provider);
    if (provider.empty()) {
        set_state_text("Choose the source shown here, or use Search.", StateAction::ChooseSource);
        return;
    }
    const runtime::Provider *p = s_.plugins->provider(provider);
    if (!p || !p->has_main_page || p->main_page.empty()) {
        set_state_text(provider + " has no home page. Choose another source, or use Search.", StateAction::ChooseSource);
        return;
    }
    set_state_text("Loading " + provider + "…", StateAction::None);
    WNK_LOGI(kCat, "home: %s, %zu sections%s", provider.c_str(), p->main_page.size(), p->sequential_main_page ? " (sequential)" : "");
    const double now = ui.now_ms();
    requested_ms_ = now;
    first_row_logged_ = false;
    for (size_t i = 0; i < p->main_page.size(); i++) {
        const double at = p->sequential_main_page ? now + double(i) * double(p->sequential_delay_ms) : now;
        pending_.push_back({static_cast<int>(i), at});
    }
    // Sequential providers: one section at a time (the next is scheduled when the previous ends).
}

bool HomeScreen::on_action(Ui &ui, const wnk::input::ActionEvent &e) {
    using wnk::input::Action;
    if (e.phase != wnk::input::Phase::Release && banner_->visible()) {
        // The source button stands in the far corner: from the hero's buttons Up, or Right past the last.
        const bool at_source = ui.is_focused(provider_button_), last = ui.is_focused(hero_info_);
        if ((e.action == Action::Up && (last || ui.is_focused(hero_play_))) || (e.action == Action::Right && last)) {
            ui.focus(provider_button_);
            return true;
        }
        // Down to the titles, not to "Clear history", which is nearer (Up from the row reaches it).
        if (e.action == Action::Down && resume_rail_->visible() && (last || ui.is_focused(hero_play_))) return ui.focus_within(resume_rail_);
        if (at_source && (e.action == Action::Down || e.action == Action::Left)) {
            ui.focus(hero_info_);
            return true;
        }
    }
    return MenuScreen::on_action(ui, e);
}

void HomeScreen::update(Ui &ui, float dt) {
    MenuScreen::update(ui, dt);
    // The buttons over the featured artwork take its colour.
    const auto fill = banner_->visible() ? glass::lighter_tone(art_->tone()) : theme::kSurfaceRaised;
    hero_play_->set_fill(fill);
    hero_info_->set_fill(fill);
    provider_button_->set_fill(fill);
    const runtime::Provider *p = provider_.empty() ? nullptr : s_.plugins->provider(provider_);
    const bool sequential = p && p->sequential_main_page;
    while (!pending_.empty() && pending_.front().not_before_ms <= ui.now_ms() && (!sequential || requests_.empty())) {
        const int index = pending_.front().index;
        pending_.pop_front();
        request_section(ui, index);
    }
    if (ui.now_ms() - last_clock_ms_ > 10000) {
        last_clock_ms_ = ui.now_ms();
        const std::time_t t = std::time(nullptr);
        char buf[8];
        std::strftime(buf, sizeof buf, "%H:%M", std::localtime(&t));
        clock_->set_text(buf);
    }
}

HomeScreen::Row &HomeScreen::row_for(const std::string &name, bool horizontal) {
    for (auto &r : rows_) if (r->name == name) return *r;
    auto row = std::make_unique<Row>();
    row->name = name;
    row->horizontal = horizontal;
    row->title = &row_title(*rows_box_, name.empty() ? provider_ : name);
    const wnk::Size cell = horizontal ? kStillCell : kPosterCell;
    row->rail = &add_card_row(*rows_box_, cell);
    Row *raw = row.get();
    row->rail->on_activate = [this, raw](Ui &ui, size_t i) {
        if (i < raw->items.size()) s_.router->open_details(ui, provider_, raw->items[i]);
    };
    rows_.push_back(std::move(row));
    return *rows_.back();
}

void HomeScreen::rebuild_row(Row &row) {
    Row *raw = &row;
    row.rail->set_items(row.items.size(), [raw](Ui &, size_t i) {
        const auto &it = raw->items[i];
        return std::make_unique<PosterCard>(it.name, it.poster_url, it.year > 0 ? std::to_string(it.year) : std::string(),
                                            raw->horizontal ? kStillAspect : 1.5f);
    });
}

void HomeScreen::request_section(Ui &, int index) {
    const std::string provider = provider_;
    // One request answers one MainPageData; its HomePageResponse may hold several HomePageLists, each
    // a row of its own (a "section" event starts each).
    struct List {
        std::string name;
        bool horizontal = false;
        std::vector<runtime::SearchResult> items;
    };
    auto acc = std::make_shared<std::vector<List>>();
    auto empty = std::make_shared<bool>(false);  // the provider answered with nothing ("empty", "unsupported")
    const runtime::Provider *p = s_.plugins->provider(provider);
    nlohmann::json req = {{"op", "mainpage"}, {"provider", provider}, {"section", index}, {"page", 1}, {"limit", 60}};
    if (p && p->main_page_timeout_ms > 0) req["timeout"] = (p->main_page_timeout_ms + 999) / 1000;
    auto id = std::make_shared<runtime::RuntimeClient::RequestId>(0);
    *id = s_.runtime->request(
        req,
        [acc, empty](const nlohmann::json &e) {
            const std::string ev = e.value("event", "");
            if (ev == "empty" || ev == "unsupported") {
                *empty = true;
            } else if (ev == "section") {
                List l;
                l.name = e.value("name", "");
                l.horizontal = e.contains("horizontal") && e["horizontal"].is_boolean() && e["horizontal"].get<bool>();
                acc->push_back(std::move(l));
            } else if (ev == "result") {
                if (acc->empty()) acc->emplace_back();
                acc->back().items.push_back(runtime::parse_search_result(e));
            }
        },
        core::guarded(life_.weak(), [this, acc, empty, provider, index, id](bool ok, const std::string &error) {
            requests_.erase(std::remove(requests_.begin(), requests_.end(), *id), requests_.end());
            if (provider != provider_) return;
            size_t items = 0;
            for (const List &l : *acc) items += l.items.size();
            if (!ok && items == 0) {
                // CloudStream leaves empty sections out; a cancelled one was replaced (a chip, a new source).
                if (*empty) WNK_LOGI(kCat, "home: section %d empty", index);
                else if (error == runtime::kCancelledByApp) WNK_LOGD(kCat, "home: section %d cancelled", index);
                else WNK_LOGW(kCat, "home: section %d failed: %s", index, error.c_str());
            }
            if (items > 0 && !first_row_logged_) {
                // Start-up measurements (docs/performance.md): when Home has something to show.
                first_row_logged_ = true;
                if (Ui *u = this->ui()) {
                    WNK_LOGI(kCat, "home: first row after %.0f ms", u->now_ms() - requested_ms_);
                }
            }
            for (List &l : *acc) {
                if (l.items.empty()) continue;
                Row &row = row_for(l.name, l.horizontal);
                for (auto &it : l.items) row.items.push_back(std::move(it));
                rebuild_row(row);
            }
            if (items > 0 && !hero_set_) pick_hero();
            if (requests_.empty() && pending_.empty()) {
                set_state_text(rows_.empty() ? provider_ + " returned nothing. Try again later or choose another source." : "",
                               rows_.empty() ? StateAction::ChooseSource : StateAction::None);
            } else if (!rows_.empty()) {
                set_state_text("", StateAction::None);
            }
        }));
    if (*id != 0) requests_.push_back(*id);
}

void HomeScreen::pick_hero() {
    // CloudStream's preview: shuffle every item of every row, distinct by url, and load the details.
    std::vector<runtime::SearchResult> all;
    std::set<std::string> seen(hero_seen_.begin(), hero_seen_.end());
    for (const auto &r : rows_) {
        for (const auto &it : r->items) {
            if (!it.url.empty() && seen.insert(it.url).second) all.push_back(it);
        }
    }
    if (all.empty()) return;
    std::shuffle(all.begin(), all.end(), rng_);
    const runtime::SearchResult item = all.front();
    hero_seen_.push_back(item.url);
    hero_set_ = true;
    const std::string provider = provider_;
    auto details = std::make_shared<runtime::Details>();
    s_.runtime->request({{"op", "details"}, {"provider", provider}, {"url", item.url}, {"limit", 1}},
                        [details](const nlohmann::json &e) {
                            if (e.value("event", "") == "details") *details = runtime::parse_details(e);
                        },
                        core::guarded(life_.weak(), [this, item, details, provider](bool ok, const std::string &) {
                            if (provider != provider_) return;
                            if (!ok || details->name.empty()) {
                                hero_set_ = false;
                                if (hero_seen_.size() < 5) pick_hero();  // try another item, a few times
                                return;
                            }
                            hero_item_ = item;
                            show_hero(*details);
                        }));
}

void HomeScreen::set_banner(bool shown) {
    banner_->set_visible(shown);
    // Without the banner the first row starts below the source button.
    content_->set_padding({theme::kContentX - kRowLead, shown ? 22.0f : kTopClear, 0, 60});
}

void HomeScreen::show_hero(const runtime::Details &d) {
    set_banner(true);
    hero_title_->set_text(d.name);
    std::string meta;
    auto add = [&meta](const std::string &s) {
        if (s.empty()) return;
        if (!meta.empty()) meta += "  ·  ";
        meta += s;
    };
    add(d.type == "TvSeries" ? "Series" : d.type == "AnimeMovie" ? "Anime movie" : d.type);
    if (d.year > 0) add(std::to_string(d.year));
    if (d.duration > 0) add(std::to_string(d.duration) + " min");
    if (!d.score.empty() && d.score != "null") add("★ " + d.score);
    if (!d.content_rating.empty() && d.content_rating != "null") add(d.content_rating);
    hero_meta_->set_text(meta);
    art_->set_art(d.background_url, d.poster_url);
}

void HomeScreen::open_provider_picker(Ui &ui) {
    // HomeFragment.selectHomepage (home_select_mainpage): type chips that narrow the list, then a single
    // choice of None, Random and the providers left by the language and media settings, the current one
    // checked. On a TV the two parts are labelled and look different: the chips are small toggles, the
    // sources a list of wide rows; focus starts on the current source.
    static constexpr float kGap = 14, kTileHeight = 84;
    static constexpr float kContent = GlassDialog::kContentWidth;
    auto dialog = std::make_unique<GlassDialog>("Choose a source", "The home page shows one source at a time.");
    GlassDialog *dlg = dialog.get();
    const auto valid = settings::preferred_providers(s_.plugins->providers(), settings::read_filters(*s_.settings), true);
    auto fill = std::make_shared<std::function<void(const std::set<std::string> &)>>();

    dlg->body().set_padding({});
    auto &types_label = dlg->body().add<Label>("Types");
    types_label.set_bold(true).set_padding({8, 0, 0, 0});
    // A wrapping row of chips at their own widths (up to ten, CloudStream's tvtypes_chips).
    auto &chips = dlg->body().add<TypeChips>(0, [this, fill](Ui &, const std::set<std::string> &types) {
        settings::put_set(*s_.settings, settings::kHomeTypes, types);
        (*fill)(types);
    });
    chips.set_width(Dim::fixed(kContent + 16)).set_padding({8, 0, 8, 0});

    auto &heading = dlg->body().add<Label>("Sources");
    heading.set_bold(true);
    heading.set_padding({8, 14, 0, 0});  // apart from the chips: a new part of the dialog
    auto &scroll = dlg->body().add<ScrollView>();
    scroll.set_width(Dim::fixed(kContent + 16)).set_height(Dim::fill());
    scroll.margin = 110;
    auto *grid = &scroll.add<Column>(kGap);
    grid->set_padding({8, 8, 8, 8});
    // As HomeViewModel.loadAndCancel(fromUI = true): None and a provider are stored as chosen; Random
    // picks one now and stores that provider.
    auto choose = [this, dlg](const std::string &value) {
        return [this, dlg, value](Ui &ui) {
            const std::string name = value == kRandomProvider ? random_provider() : value;
            s_.settings->set(kHomeProvider, name.empty() ? std::string(kNoneProvider) : name);
            dlg->dismiss(ui);
            load(ui, chosen_provider());
        };
    };
    auto current = std::make_shared<View *>(nullptr);
    *fill = [this, grid, &heading, valid, choose, current](const std::set<std::string> &types) {
        grid->clear_children();
        *current = nullptr;
        auto tile = [&](const std::string &text, const std::string &icon, const std::string &value, bool chosen) {
            auto &b = grid->add<PillButton>(text, chosen ? "check" : icon, PillButton::Style::Glass, choose(value), kTileHeight);
            b.set_width(Dim::fixed(kContent));
            if (chosen) *current = &b;
            return &b;
        };
        tile("None", "", kNoneProvider, provider_.empty());
        tile("Random", "refresh", kRandomProvider, false);
        // Then the providers by lower-case name (pinned providers are not built).
        const auto providers = settings::home_providers(valid, types);
        for (const auto &p : providers) tile(p.name, "", p.name, p.name == provider_)->name = "provider." + p.name;
        heading.set_text(providers.empty() ? "Sources · none for these types"
                                           : "Sources · " + std::to_string(providers.size()));
    };
    const auto types = settings::get_set(*s_.settings, settings::kHomeTypes, settings::default_chip_types());
    chips.set(valid, types);
    (*fill)(types);
    dlg->add_button("Close");
    ui.show_dialog(std::move(dialog));
    if (*current != nullptr) ui.focus(*current);
}

}  // namespace csweb::ui
