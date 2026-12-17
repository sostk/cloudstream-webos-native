// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/screens/home_screen.hpp"

#include "core/guard.hpp"
#include "settings/preferences.hpp"
#include "ui/dialogs/clear_watch_history.hpp"
#include "ui/theme/theme.hpp"
#include "ui/widgets/art.hpp"
#include "ui/widgets/glass_dialog.hpp"
#include "ui/widgets/page_keys.hpp"
#include "ui/widgets/top_scroll.hpp"
#include "ui/widgets/pill_button.hpp"
#include "ui/widgets/poster_card.hpp"
#include "ui/widgets/side_menu.hpp"
#include "ui/widgets/skeleton.hpp"
#include "ui/widgets/watch_progress.hpp"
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
constexpr wnk::Size kResumeCell = PosterCard::cell(theme::kStillW, theme::kStillH);
constexpr float kStillAspect = theme::kStillH / theme::kStillW;
constexpr float kBannerH = 676;   // the featured title, edge to edge at the top
constexpr float kArtH = 800;      // its artwork, fading out under the first row
constexpr float kHeroFoot = 36;   // under the hero's buttons
constexpr float kArtWait = 1.5f;       // for TMDB to answer before the source's own artwork shows
constexpr float kSlowSeconds = 10;     // after this a loading source says so and offers another
constexpr float kHeroWaitSeconds = 8;  // a featured title's details, once there are rows

// The featured title's shape: name, line of facts, two buttons.
std::vector<Skeleton::Shape> hero_shapes() {
    const float x = theme::kContentX;
    return {{{x, 350, 700, 108}, 28}, {{x, 484, 430, 38}, 18}, {{x, 552, 240, theme::kPillH}, 44}, {{x + 260, 552, 310, theme::kPillH}, 44}};
}

std::string type_name(const std::string &type) { return type == "TvSeries" ? "Series" : type == "AnimeMovie" ? "Anime movie" : type; }

// Two rows of posters with their titles.
constexpr float kShapeRowH = 60 + PosterCard::row_height(kPosterCell);
std::vector<Skeleton::Shape> row_shapes() {
    std::vector<Skeleton::Shape> out;
    for (int row = 0; row < 2; row++) {
        const float y = row * kShapeRowH;
        if (row > 0) out.push_back({{kRowLead, y + 10, 300, 36}, 14});  // the first says what is loading
        for (int i = 0; i < 7; i++) {
            const float x = kRowLead + i * (kPosterCell.w + PosterCard::kSpacing), top = y + 60 + kRowLead;
            out.push_back({{x, top, theme::kPosterW, theme::kPosterH}, 22});
            out.push_back({{x + 4, top + theme::kPosterH + 22, 180, 26}, 10});
        }
    }
    return out;
}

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
    auto &scroll = add<TopScroll>();
    scroll_ = &scroll;
    scroll.margin = 124;  // a focused card stays clear of the clock and the source button
    auto &page = scroll.add<Column>(0);
    page.set_width(Dim::fill());

    // CloudStream's TV home: the featured title is a banner at the top of the scrolling list
    // (home_preview_info_btt), not a background behind every row; it scrolls away with the page.
    banner_ = &page.add<View>();
    banner_->set_width(Dim::fill()).set_height(Dim::fixed(kBannerH));
    scroll.head = banner_;
    art_ = &banner_->add<HeroArt>();
    art_->set_width(Dim::fill()).set_height(Dim::fixed(kArtH));
    hero_ = &banner_->add<Column>(20);
    hero_->set_width(Dim::fixed(theme::kContentX + 900)).set_height(Dim::fill());
    hero_->set_padding({theme::kContentX, 0, 0, kHeroFoot});
    hero_->set_align(Align::Start, Align::Start);
    hero_->set_justify(Align::End);

    content_ = &page.add<Column>(8);
    content_->set_width(Dim::fill());
    content_->set_padding({theme::kContentX - kRowLead, 10, 0, 60});

    hero_title_ = &hero_->add<Label>("", TextRole::Title);
    hero_title_->set_font_size(118).set_bold(true).set_max_lines(2);
    hero_meta_ = &hero_->add<Label>("");
    hero_meta_->set_font_size(36);
    hero_progress_ = &hero_->add<WatchProgress>();
    hero_progress_->set_visible(false);
    auto &buttons = hero_->add<wnk::ui::Row>(20);
    buttons.set_padding({0, 14, 0, 0});
    hero_play_ = &buttons.add<PillButton>("Details", "play", PillButton::Style::Primary, [this](Ui &ui) {
        if (resume_hero_) open_resume(ui, library::first_resumable(resume_));
        else if (!hero_item_.url.empty()) s_.router->open_details(ui, rows_source(), hero_item_);
    }, theme::kPillH);
    hero_play_->name = "home.hero.open";
    hero_info_ = &buttons.add<PillButton>("Another pick", "refresh", PillButton::Style::Glass,
                                          [this](Ui &) {
                                              keep_resume_ = false;
                                              pick_hero();
                                          }, theme::kPillH);
    hero_info_->name = "home.hero.another";
    hero_play_->set_fill(theme::kGlassFill);
    hero_info_->set_fill(theme::kGlassFill);

    hero_skeleton_ = &banner_->add<Skeleton>(hero_shapes());
    hero_skeleton_->set_width(Dim::fill()).set_height(Dim::fill());

    state_ = &banner_->add<Column>(28);
    state_->set_width(Dim::fixed(theme::kContentX + 1060)).set_height(Dim::fill());
    state_->set_padding({theme::kContentX, 0, 0, kHeroFoot});
    state_->set_justify(Align::End);
    state_text_ = &state_->add<Label>("", TextRole::Title);
    state_text_->set_bold(true).set_max_lines(4);
    auto &state_buttons = state_->add<wnk::ui::Row>(20);
    state_button_ = &state_buttons.add<PillButton>("Open extensions", "extensions", PillButton::Style::Primary, [this](Ui &ui) {
        if (state_action_ == StateAction::Extensions) s_.router->open_extensions(ui);
        else if (state_action_ == StateAction::Retry) retry(ui);
        else open_provider_picker(ui);
    }, theme::kPillH);
    state_button_->name = "home.state.action";
    state_choose_ = &state_buttons.add<PillButton>("Choose a source", "extensions", PillButton::Style::Glass,
                                                   [this](Ui &ui) { open_provider_picker(ui); }, theme::kPillH);
    state_choose_->name = "home.state.choose";

    resume_title_ = &content_->add<wnk::ui::Row>(20);
    row_title(*resume_title_, "Continue watching").set_align(Align::Start, Align::Center);
    auto &clear_resume = resume_title_->add<PillButton>("Clear history", "trash", PillButton::Style::Ghost,
                                                        [this](Ui &ui) {
        // The row goes away with its button: keep focus near it, not on the profile button.
        confirm_clear_watch_history(ui, s_, [this](Ui &u) {
            View *at = hero_buttons().first;
            u.focus(at != nullptr ? at : menu_->current());
        });
    }, 56);
    clear_resume.name = "home.resume.clear";
    resume_rail_ = &add_card_row(*content_, kResumeCell);
    resume_rail_->name = "home.resume";
    resume_rail_->on_activate = [this](Ui &ui, size_t i) { open_resume(ui, i); };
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
        if (s_.router->nav().top() == this) {
            used_ = false;
            focus_start(*u);
        }
    });
    rebuild_resume();

    rows_skeleton_ = &content_->add<Skeleton>(row_shapes());
    rows_skeleton_->set_width(Dim::fill()).set_height(Dim::fixed(kShapeRowH * 2));
    rows_loading_ = &row_title(*rows_skeleton_, "");
    rows_box_ = &content_->add<Column>(8);

    // Over the page, not in it: it stays in its place while the rows scroll under it.
    auto &place = add<wnk::ui::Row>(0);
    place.set_align(Align::End, Align::Start);
    place.set_padding({0, 30, 36, 0});
    auto &corner = place.add<wnk::ui::Row>(14);
    corner.set_padding({28, 0, 0, 0});
    corner_ = &corner;
    clock_ = &corner.add<Label>("");
    clock_->set_bold(true).set_font_size(34).set_align(Align::Start, Align::Center);
    provider_button_ = &corner.add<PillButton>("Source", "extensions", PillButton::Style::Ghost,
                                               [this](Ui &ui) { open_provider_picker(ui); }, 76);
    provider_button_->set_max_width(420);  // clear of the hero's poster, clock included
    provider_button_->name = "home.provider";

    add_menu(*s_.router, SideMenu::Item::Home);
    show_loading();

    pages_sub_ = s_.home_pages_loaded.subscribe([this] {
        if (phase_ == Phase::Loading && rows_.empty()) show_loading();
    });
    plugins_sub_ = s_.plugins_changed.subscribe([this] {
        if (Ui *u = ui()) refresh(*u);
    });
}

HomeScreen::~HomeScreen() { cancel_requests(); }

void HomeScreen::open_resume(Ui &ui, size_t i) {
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
}

void HomeScreen::on_show(Ui &ui) {
    MenuScreen::on_show(ui);
    if (used_ && keep_resume_) {
        // Back from somewhere else: from now on the hero is the source's.
        keep_resume_ = false;
        if (resume_hero_ && fresh_) pick_hero();
    }
    const bool first = !shown_;
    shown_ = true;
    refresh(ui);
    if (first) focus_start(ui);
}

void HomeScreen::focus_source(Ui &ui) {
    scroll_->scroll_to(0);
    ui.focus(provider_button_);
}

void HomeScreen::focus_start(Ui &ui) {
    View *at = hero_buttons().first;
    if (at != nullptr) ui.focus(at);
    else focus_source(ui);  // until the hero has something (update())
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
    if (phase_ == Phase::Loading || resume_hero_) {
        // The library has been read, or changed under the hero.
        if (can_resume() && !kept_hero_) show_resume_hero();
        else if (resume_hero_ && !fresh_) show_loading();
        else if (resume_hero_) pick_hero();
    }
    resume_title_->set_visible(!resume_.empty());
    resume_rail_->set_visible(!resume_.empty());
    resume_rail_->set_items(resume_.size(), [this](Ui &, size_t i) {
        const auto &r = resume_[i];
        const auto at = s_.library->get().view_pos(r.show.provider, r.episode.data);
        std::string line = r.episode.name;
        if (r.show.live()) line = "Live";
        else if (line.empty() && at && at->duration_ms > at->position_ms)
            line = std::to_string(std::max<int64_t>(1, (at->duration_ms - at->position_ms) / 60000)) + " min left";
        auto card = std::make_unique<PosterCard>(r.show.name, r.show.poster_url, line, kStillAspect);
        card->set_seen(r.show.live() ? -1 : at ? library::visual_progress(*at) : 0);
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

std::string HomeScreen::wanted_provider() const {
    const std::string want = s_.settings->get_string(kHomeProvider);
    return want == kNoneProvider ? std::string() : want;
}

void HomeScreen::clear_page() {
    Ui *u = ui();
    held_ = u != nullptr && (u->has_focus_within(rows_box_) || u->has_focus_within(hero_));
    cancel_requests();
    rows_.clear();
    rows_box_->clear_children();
    hero_seen_.clear();
    hero_set_ = false;
    failed_ = false;
    site_check_.clear();
    fresh_ = page_done_ = kept_hero_ = false;
    kept_.reset();
    page_hero_.reset();
}

bool HomeScreen::show_kept_page() {
    auto page = s_.home_pages->get().get(loading_for_, library::now_ms());
    if (!page) return false;
    for (auto &r : page->rows) {
        Row &row = row_for(r.name, r.horizontal);
        row.kept = true;
        row.order = static_cast<int>(rows_.size());
        row.items = std::move(r.items);
        rebuild_row(row);
    }
    kept_ = std::move(page->hero);
    return true;
}

void HomeScreen::show_kept_hero() {
    hero_item_ = kept_->item;
    hero_set_ = true;
    show_hero(kept_->details);
    kept_hero_ = true;
    phase_ = Phase::Loading;
    hero_info_->set_visible(false);  // nothing to pick from yet
}

void HomeScreen::drop_row(size_t i) {
    rows_box_->remove_child(rows_[i]->rail);
    rows_box_->remove_child(rows_[i]->title);
    rows_.erase(rows_.begin() + static_cast<std::ptrdiff_t>(i));
}

void HomeScreen::finish_page() {
    page_done_ = true;
    if (failed_) return;  // a section that failed this time keeps last time's row
    Ui *u = ui();
    for (size_t i = rows_.size(); i-- > 0;) {
        if (!rows_[i]->kept) continue;
        const bool held = u != nullptr && u->has_focus_within(rows_[i]->rail);
        drop_row(i);
        if (held && !rows_.empty()) u->focus_within(rows_[std::min(i, rows_.size() - 1)]->rail);
    }
    keep_page();
}

void HomeScreen::keep_page() {
    if (!page_done_ || failed_) return;
    std::vector<const Row *> in_order;
    for (const auto &r : rows_) in_order.push_back(r.get());
    std::stable_sort(in_order.begin(), in_order.end(), [](const Row *a, const Row *b) { return a->order < b->order; });
    library::HomePage page;
    for (const Row *r : in_order) page.rows.push_back({r->name, r->horizontal, r->items});
    page.hero = page_hero_;
    s_.home_pages->put(provider_, std::move(page));
}

void HomeScreen::show_loading() {
    phase_ = Phase::Loading;
    held_ = false;
    waited_ = 0;
    state_->set_visible(false);
    const std::string name = wanted_provider();
    loading_for_ = name;
    if (!rows_.empty() || show_kept_page()) {
        rows_skeleton_->set_loading(false);
        rows_skeleton_->set_visible(false);
    } else {
        rows_skeleton_->set_loading(true);
    }
    rows_loading_->set_text(name.empty() ? "Loading your plugins…" : "Loading " + name + "…");
    if (can_resume() && (keep_resume_ || !kept_)) {
        show_resume_hero();
        return;
    }
    if (kept_) {
        show_kept_hero();
        return;
    }
    resume_hero_ = false;
    clear_art();
    hero_->set_visible(false);
    hero_skeleton_->set_shapes(hero_shapes());
    hero_skeleton_->set_loading(true);
}

void HomeScreen::show_resume_hero() {
    const auto &r = resume_[library::first_resumable(resume_)];
    if (!hero_->visible()) hero_in_ = 0;
    resume_hero_ = true;
    state_->set_visible(false);
    hero_skeleton_->set_loading(false);
    hero_skeleton_->set_visible(false);
    hero_->set_visible(true);
    hero_title_->set_text(r.show.name);
    const auto at = s_.library->get().view_pos(r.show.provider, r.episode.data);
    std::string line = r.episode.name;
    for (const std::string &s : {type_name(r.show.type), r.show.year > 0 ? std::to_string(r.show.year) : std::string()}) {
        if (s.empty()) continue;
        if (!line.empty()) line += "  ·  ";
        line += s;
    }
    hero_meta_->set_text(line);
    if (at && at->duration_ms > at->position_ms)
        hero_progress_->show(*at);
    else hero_progress_->set_visible(false);
    hero_play_->set_text("Resume");
    hero_info_->set_visible(fresh_);  // nothing to pick from yet
    show_art(r.show.name, r.show.year, r.show.type, r.show.type == "TvSeries" || r.episode.season > 0, {}, r.show.poster_url);
}

void HomeScreen::state_text(const std::string &text, StateAction action) {
    state_action_ = action;
    state_text_->set_text(text);
    state_button_->set_visible(action != StateAction::None);
    state_choose_->set_visible(action == StateAction::Retry);
    state_button_->set_text(action == StateAction::Extensions ? "Open extensions"
                            : action == StateAction::Retry    ? "Try again"
                                                              : "Choose a source");
    state_button_->set_icon(action == StateAction::Retry ? "refresh" : "extensions");
    state_->set_visible(true);
}

void HomeScreen::show_message(const std::string &text, StateAction action) {
    const bool was_hero = ui() != nullptr && ui()->has_focus_within(hero_);
    phase_ = Phase::Message;
    resume_hero_ = false;
    clear_art();
    hero_->set_visible(false);
    hero_skeleton_->set_loading(false);
    rows_skeleton_->set_loading(false);
    rows_skeleton_->set_visible(false);
    Ui *u = ui();
    const bool held = held_ || (u != nullptr && (u->has_focus_within(rows_box_) || was_hero));
    held_ = false;
    if (!fresh_) {  // last time's rows do not stand under "could not be loaded"
        rows_.clear();
        rows_box_->clear_children();
        kept_hero_ = false;
        kept_.reset();
    }
    state_text(text, action);
    if (held && u != nullptr && !fresh_) {
        if (state_button_->visible()) u->focus(state_button_);
        else focus_source(*u);
    }
}

void HomeScreen::retry(Ui &ui) {
    focus_source(ui);  // the button pressed goes away
    if (!provider_.empty()) {
        load(ui, provider_);
        return;
    }
    // The chosen source is missing: perhaps its plugin is one of those that did not load.
    std::vector<std::string> failed;
    for (const auto &[id, error] : s_.plugins->load_errors()) if (!error.empty()) failed.push_back(id);
    for (const auto &id : failed) s_.plugins->reload(id);
    refresh(ui);
}

void HomeScreen::refresh(Ui &ui) {
    update_because();  // the runtime or the show's plugin may have become ready
    const std::string stored = wanted_provider();
    if (s_.runtime->state() == runtime::RuntimeClient::State::Failed) {
        show_message("The plugin runtime could not start: " + s_.runtime->last_error(), StateAction::None);
        provider_button_->set_text("Source");
        return;
    }
    if (s_.plugins->installed().empty() && !s_.plugins->loading()) {
        clear_page();
        provider_.clear();
        show_message("No extensions installed yet. Add a repository, then install the plugins you want.",
                     StateAction::Extensions);
        provider_button_->set_text("Source");
        return;
    }
    const std::string want = chosen_provider();
    if (want.empty() && s_.plugins->loading()) {
        // The stored source may still load, or it was shown and its plugin is being replaced.
        if (phase_ != Phase::Loading || !provider_.empty() || loading_for_ != stored) {
            clear_page();
            provider_.clear();
            show_loading();
        }
        provider_button_->set_text(stored.empty() ? "Source" : stored);
        return;
    }
    if (want.empty() && !stored.empty()) {
        clear_page();
        provider_.clear();
        const auto &errors = s_.plugins->load_errors();
        const bool failed = std::any_of(errors.begin(), errors.end(), [](const auto &e) { return !e.second.empty(); });
        show_message(stored + (failed ? " did not load." : " is not installed any more."),
                     failed ? StateAction::Retry : StateAction::ChooseSource);
        provider_button_->set_text("Source");
        return;
    }
    // Other plugins coming and going leave the page alone; so does a message about this source, which
    // has its own Try again.
    if (want == provider_ && !want.empty() &&
        (fresh_ || !requests_.empty() || !pending_.empty() || phase_ == Phase::Message)) return;
    load(ui, want);
}

void HomeScreen::load(Ui &ui, const std::string &provider) {
    // Last time's rows of this source stay where they are until its own come.
    if (phase_ == Phase::Loading && !fresh_ && !rows_.empty() && loading_for_ == provider) cancel_requests();
    else clear_page();
    provider_ = provider;
    provider_button_->set_text(provider.empty() ? "Source: none" : provider);
    if (provider.empty()) {
        show_message("Choose the source shown here, or use Search.", StateAction::ChooseSource);
        return;
    }
    const runtime::Provider *p = s_.plugins->provider(provider);
    if (!p || !p->has_main_page || p->main_page.empty()) {
        show_message(provider + " has no home page. Choose another source, or use Search.", StateAction::ChooseSource);
        return;
    }
    show_loading();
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

std::pair<View *, View *> HomeScreen::hero_buttons() const {
    if (hero_->visible()) return {hero_play_, hero_info_->visible() ? hero_info_ : hero_play_};
    if (!state_->visible() || !state_button_->visible()) return {nullptr, nullptr};
    return {state_button_, state_choose_->visible() ? state_choose_ : state_button_};
}

bool HomeScreen::on_action(Ui &ui, const wnk::input::ActionEvent &e) {
    using wnk::input::Action;
    used_ = true;
    const auto [first, last] = hero_buttons();
    if (e.phase != wnk::input::Phase::Release && first != nullptr) {
        // The source button stands in the far corner: from the hero's buttons Up, or Right past the last.
        const bool at_last = ui.is_focused(last), at_hero = at_last || ui.is_focused(first);
        if ((e.action == Action::Up && at_hero) || (e.action == Action::Right && at_last)) {
            focus_source(ui);
            return true;
        }
        // Down to the titles, not to "Clear history", which is nearer (Up from the row reaches it).
        if (e.action == Action::Down && resume_rail_->visible() && at_hero) return ui.focus_within(resume_rail_);
        const bool at_top = scroll_->scroll_offset().y < 1;
        if (at_top && ui.is_focused(provider_button_) && (e.action == Action::Down || e.action == Action::Left)) {
            ui.focus(last);
            return true;
        }
        // It is in sight from every row: an arrow among the rows must not end on it. Back in update().
        if (!ui.is_focused(provider_button_)) provider_button_->set_focusable(false);
    }
    return MenuScreen::on_action(ui, e);
}

void HomeScreen::update(Ui &ui, float dt) {
    MenuScreen::update(ui, dt);
    provider_button_->set_focusable(true);
    if (art_wait_ > 0 && (art_wait_ -= dt) <= 0) art_->set_art(art_own_, art_poster_);
    // Nothing behind it over the artwork; a dark shape once rows pass under it.
    wnk::render::Color back = theme::kGlass;
    back.a *= std::clamp(scroll_->scroll_offset().y / 160, 0.0f, 1.0f);
    corner_->set_background(back, 38);
    if (!used_ && ui.is_focused(provider_button_) && hero_buttons().first != nullptr) focus_start(ui);
    if (hero_->visible()) {
        hero_in_ = std::min(1.0f, hero_in_ + dt * 4);
        hero_->set_opacity(hero_in_);
    }
    if (phase_ == Phase::Loading) {
        waited_ += std::min(dt, 0.1f);
        const std::string name = wanted_provider();
        const bool slow = !fresh_ && (waited_ > kSlowSeconds || !site_check_.empty());
        const std::string why = !site_check_.empty() ? site_check_
                                : name.empty()       ? "Your plugins are taking a while to load…"
                                                     : name + " is taking a while to load…";
        if (slow && (resume_hero_ || kept_hero_)) {
            rows_loading_->set_text(why);
        } else if (slow && (!state_->visible() || state_text_->text() != why)) {
            rows_loading_->set_text("");
            hero_skeleton_->set_shapes({});
            // Nothing to choose from before the first plugin is in.
            state_text(why, s_.plugins->providers().empty() ? StateAction::None : StateAction::ChooseSource);
        } else if (fresh_ && waited_ > kHeroWaitSeconds && !hero_asked_.url.empty()) {
            show_item_as_hero(hero_asked_);
        }
    }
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
    for (auto &r : rows_) if (r->name == name && !(r->kept && r->horizontal != horizontal)) return *r;
    auto row = std::make_unique<Row>();
    row->name = name;
    row->horizontal = horizontal;
    row->title = &row_title(*rows_box_, name.empty() ? rows_source() : name);
    const wnk::Size cell = horizontal ? kStillCell : kPosterCell;
    row->rail = &add_card_row(*rows_box_, cell);
    Row *raw = row.get();
    row->rail->on_activate = [this, raw](Ui &ui, size_t i) {
        if (i < raw->items.size()) s_.router->open_details(ui, rows_source(), raw->items[i]);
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
        core::guarded(life_.weak(), [this, acc, empty, provider](const nlohmann::json &e) {
            const std::string ev = e.value("event", "");
            if (ev == "site_check") {
                if (provider == provider_) site_check_ = runtime::site_check_text(e, "You can wait, or choose another source.");
            } else if (ev == "empty" || ev == "unsupported") {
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
        }),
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
                // In the place of last time's row; the title selected there stays selected.
                std::string selected;
                Ui *u = this->ui();
                if (row.kept) {
                    if (u != nullptr && u->has_focus_within(row.rail) && row.rail->focused_index() < row.items.size())
                        selected = row.items[row.rail->focused_index()].url;
                    row.items.clear();
                    row.kept = false;
                }
                if (row.items.empty()) row.order = index * 1000 + static_cast<int>(&l - acc->data());
                for (auto &it : l.items) row.items.push_back(std::move(it));
                rebuild_row(row);
                if (!selected.empty()) {
                    const auto at = std::find_if(row.items.begin(), row.items.end(), [&](const auto &i) { return i.url == selected; });
                    if (at != row.items.end()) row.rail->focus_index(*u, static_cast<size_t>(at - row.items.begin()));
                }
            }
            if (items > 0 && !fresh_) {
                fresh_ = true;
                // There are rows: what is left to wait for is the featured title.
                rows_skeleton_->set_loading(false);
                rows_skeleton_->set_visible(false);
                waited_ = 0;
                if (state_->visible()) {  // "is taking a while"
                    Ui *u = this->ui();
                    if (u != nullptr && u->has_focus_within(state_)) focus_source(*u);
                    state_->set_visible(false);
                    hero_skeleton_->set_shapes(hero_shapes());
                }
            }
            if (!ok && items == 0 && !*empty && error != runtime::kCancelledByApp) failed_ = true;
            if (items > 0 && resume_hero_) hero_info_->set_visible(true);
            if (items > 0 && kept_hero_) {
                kept_hero_ = false;  // it stays, as if picked now
                hero_info_->set_visible(true);
                phase_ = Phase::Ready;
            }
            if (items > 0 && resume_hero_ && keep_resume_) phase_ = Phase::Ready;
            else if (items > 0 && !hero_set_) pick_hero();
            if (requests_.empty() && pending_.empty() && fresh_) finish_page();
            if (requests_.empty() && pending_.empty() && !fresh_) {
                Ui *u = this->ui();
                const bool held = u != nullptr && u->has_focus_within(state_);
                show_message(!site_check_.empty() ? provider_ + " could not be loaded: its site asks for a Cloudflare check, which the TV cannot complete."
                                                  : provider_ + (failed_ ? " could not be loaded. The site may be down or blocking the TV."
                                                  : " returned nothing. Try again later or choose another source."),
                             StateAction::Retry);
                if (held) u->focus(state_button_);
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
    if (all.empty()) {
        // Nothing (more) that can be opened: no featured title to wait for.
        if (phase_ == Phase::Loading && !rows_.empty() && !rows_.front()->items.empty()) show_item_as_hero(rows_.front()->items.front());
        return;
    }
    std::shuffle(all.begin(), all.end(), rng_);
    const runtime::SearchResult item = all.front();
    hero_seen_.push_back(item.url);
    hero_set_ = true;
    hero_asked_ = item;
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
                                else if (phase_ == Phase::Loading) show_item_as_hero(item);
                                return;
                            }
                            hero_item_ = item;
                            show_hero(*details);
                            page_hero_ = library::HomePage::Hero{item, *details};
                            keep_page();
                        }));
}

void HomeScreen::show_item_as_hero(const runtime::SearchResult &item) {
    runtime::Details d;
    d.name = item.name;
    d.type = item.type;
    d.year = item.year;
    d.poster_url = item.poster_url;
    hero_item_ = item;
    hero_set_ = true;
    show_hero(d);
}

void HomeScreen::show_hero(const runtime::Details &d) {
    phase_ = Phase::Ready;
    if (resume_hero_ || !hero_->visible()) hero_in_ = 0;  // another title in its place: fades in
    resume_hero_ = false;
    state_->set_visible(false);
    hero_play_->set_text("Details");
    hero_progress_->set_visible(false);
    hero_info_->set_visible(true);
    hero_->set_visible(true);
    hero_skeleton_->set_loading(false);
    hero_title_->set_text(d.name);
    std::string meta;
    auto add = [&meta](const std::string &s) {
        if (s.empty()) return;
        if (!meta.empty()) meta += "  ·  ";
        meta += s;
    };
    add(type_name(d.type));
    if (d.year > 0) add(std::to_string(d.year));
    if (d.duration > 0) add(std::to_string(d.duration) + " min");
    if (!d.score.empty() && d.score != "null") add("★ " + d.score);
    if (!d.content_rating.empty() && d.content_rating != "null") add(d.content_rating);
    hero_meta_->set_text(meta);
    show_art(d.name, d.year, d.type, d.type == "TvSeries" || !d.episodes.empty(), d.background_url, d.poster_url);
}

void HomeScreen::clear_art() {
    lookup_.cancel();
    art_for_.clear();
    art_wait_ = 0;
    art_->set_art({}, {});
}

void HomeScreen::show_art(const std::string &name, int year, const std::string &type, bool series, std::string background, std::string poster) {
    const std::string key = name + "\n" + std::to_string(year) + type;
    art_own_ = std::move(background);
    art_poster_ = std::move(poster);
    if (key == art_for_) {  // said again (the library changed): no second question
        if (art_wait_ <= 0) art_->set_art(!art_found_.empty() ? art_found_ : art_own_, art_poster_);
        return;
    }
    lookup_.cancel();
    art_for_ = key;
    art_found_.clear();
    art_wait_ = 0;
    const bool asked = !search::is_backdrop(art_own_) && !name.empty() && s_.http != nullptr &&  // last time's page has it already
                       s_.settings->get_bool(settings::kTitleDetails, true) && search::on_tmdb(type) &&
                       lookup_.find(*s_.http, search::title_key(name, year), series, [this, key](const std::string &body) {
        art_wait_ = 0;
        art_found_ = search::backdrop_url(body);
        art_->set_art(!art_found_.empty() ? art_found_ : art_own_, art_poster_);
        if (art_found_.empty() || resume_hero_ || !page_hero_ || page_hero_->details.name + "\n" + std::to_string(page_hero_->details.year) + page_hero_->details.type != key) return;
        page_hero_->details.background_url = art_found_;  // there at once at the next start
        keep_page();
    });
    if (asked) {
        art_wait_ = kArtWait;
        art_->set_art({}, {});  // not the last title's picture behind this one's name
    } else {
        art_->set_art(art_own_, art_poster_);
    }
}

namespace {
// Beside a source in the picker: pins it to the top. Seen on a pinned source and on the row in focus.
class PinButton : public PillButton {
 public:
    PinButton(bool pinned, ClickHandler on_click)
        : PillButton("", pinned ? "pin-filled" : "pin", Style::Ghost, std::move(on_click), kHeight), pinned_(pinned) {
        accessible_label = pinned ? "Unpin" : "Pin to the top";
    }
    static constexpr float kHeight = 66;

 protected:
    void update(Ui &ui, float dt) override {
        PillButton::update(ui, dt);
        set_opacity(pinned_ || ui.has_focus_within(parent()) ? 1 : 0);
    }

 private:
    bool pinned_;
};

// One letter of the strip down the left of a long list: in focus, the list shows its first source.
class LetterButton : public Button {
 public:
    LetterButton(char letter, float height, std::function<void(Ui &)> on_reach, ClickHandler on_click)
        : Button(std::string(1, letter), std::move(on_click)), on_reach_(std::move(on_reach)) {
        set_focus_ring(false);
        set_padding({});
        set_size(44, height);
        name = std::string("letter.") + letter;
    }

 protected:
    void on_focus_changed(Ui &ui, bool focused) override {
        Button::on_focus_changed(ui, focused);
        if (focused && on_reach_) on_reach_(ui);
    }
    void draw(Ui &ui) override {
        auto &r = ui.renderer();
        const wnk::Rect f = frame();
        const bool focused = ui.is_focused(this);
        if (focused) r.fill_rect({f.x, f.y + (f.h - 40) * 0.5f, f.w, 40}, ui.fade(theme::kFocusFill), 14);
        const wnk::render::TextStyle s{ui.theme().bold, focused ? 30.0f : 25.0f, ui.fade(focused ? theme::kOnFocus : theme::kTextSecondary)};
        r.draw_text(s, {f.x + (f.w - r.measure_text(s, text())) * 0.5f, f.y + (f.h - r.line_height(s)) * 0.5f + r.ascent(s)}, text());
    }

 private:
    std::function<void(Ui &)> on_reach_;
};

char initial(const std::string &name) {
    const char c = name.empty() ? '#' : name[0];
    return c >= 'a' && c <= 'z' ? static_cast<char>(c - 'a' + 'A') : c >= 'A' && c <= 'Z' ? c : '#';
}
constexpr size_t kLettersFrom = 12;  // sources: fewer are in view at once
}  // namespace

void HomeScreen::open_provider_picker(Ui &ui) {
    // HomeFragment.selectHomepage (home_select_mainpage): type chips that narrow the list, then a single
    // choice of None, Random and the providers left by the language and media settings, the pinned ones
    // first and the current one checked. Focus starts on the current source. CloudStream pins by holding
    // a row; here Right goes to the row's pin. A long list has its letters at the left (Left from a row)
    // and moves by pages with CH up and down.
    static constexpr float kWidth = 700, kContent = GlassDialog::content_width(kWidth);
    auto dialog = std::make_unique<GlassDialog>("Choose a source");
    GlassDialog *dlg = dialog.get();
    dlg->set_panel_width(kWidth);
    dlg->set_title_size(46);
    const auto valid = settings::preferred_providers(s_.plugins->providers(), settings::read_filters(*s_.settings), true);
    auto fill = std::make_shared<std::function<void(const std::set<std::string> &)>>();

    dlg->body().set_padding({});
    auto &strip = dlg->body().add<ScrollView>(Axis::Horizontal);
    strip.set_width(Dim::fixed(kContent + 16)).set_height(Dim::fixed(76));
    auto &chips = strip.add<TypeChips>(0, [this, fill](Ui &, const std::set<std::string> &types) {
        settings::put_set(*s_.settings, settings::kHomeTypes, types);
        (*fill)(types);
    });
    chips.set_chip_height(60).set_padding({8, 8, 8, 8});

    // The letters stand in the panel's left edge, so the rows keep their place under the title.
    auto &area = dlg->body().add<wnk::ui::Row>(0);
    area.set_width(Dim::fixed(kContent + 16)).set_height(Dim::fill());
    auto *letters = &area.add<Column>(0);
    letters->set_align(Align::Start, Align::Center);
    auto &scroll = area.add<ScrollView>();
    scroll.set_width(Dim::fill()).set_height(Dim::fill());
    scroll.margin = 150;
    auto *list = &scroll.add<Column>(6);
    list->set_padding({8, 8, 8, 8});
    // As HomeViewModel.loadAndCancel(fromUI = true): None and a provider are stored as chosen; Random
    // picks one now and stores that provider.
    auto choose = [this, dlg](const std::string &value) {
        return [this, dlg, value](Ui &ui) {
            const std::string name = value == kRandomProvider ? random_provider() : value;
            s_.settings->set(kHomeProvider, name.empty() ? std::string(kNoneProvider) : name);
            dlg->dismiss(ui);
            keep_resume_ = false;  // the viewer asked for this source's titles
            scroll_->scroll_to(0);
            load(ui, chosen_provider());
        };
    };
    auto current = std::make_shared<View *>(nullptr);
    std::weak_ptr<std::function<void(const std::set<std::string> &)>> again = fill;  // its own rows hold it
    auto jump = std::make_shared<std::map<char, View *>>();  // a letter: its first source not pinned
    *fill = [this, list, letters, &scroll, jump, valid, choose, current, again](const std::set<std::string> &types) {
        list->clear_children();
        letters->clear_children();
        jump->clear();
        *current = nullptr;
        auto add_row = [&](const std::string &text, const std::string &icon, const std::string &value, bool chosen) {
            auto &row = list->add<wnk::ui::Row>(8);
            row.set_width(Dim::fill());
            auto &b = row.add<PillButton>(text, chosen ? "check" : icon, PillButton::Style::Ghost, choose(value), PinButton::kHeight);
            b.set_width(Dim::fill());
            b.set_selected(chosen);
            b.name = "provider." + value;
            if (chosen) *current = &b;
            return &row;
        };
        add_row("None", "", kNoneProvider, provider_.empty());
        add_row("Random", "refresh", kRandomProvider, false);
        const auto pinned = settings::pinned_providers(*s_.settings);
        const auto providers = settings::home_providers(valid, types, pinned);
        for (const auto &p : providers) {
            auto *row = add_row(p.name, "", p.name, p.name == provider_);
            if (settings::needs_site_check(*s_.settings, p.name))
                static_cast<PillButton *>(row->children().front().get())->set_suffix(" · Cloudflare check");
            const bool is_pinned = std::find(pinned.begin(), pinned.end(), p.name) != pinned.end();
            const std::string name = p.name;
            if (!is_pinned) jump->emplace(initial(name), row->children().front().get());
            row->add<PinButton>(is_pinned, [this, list, types, again, name](Ui &ui) {
                const auto fill_again = again.lock();
                if (!fill_again) return;
                settings::toggle_pinned(*s_.settings, name);
                // The rows, this button among them, are made again; what is needed after is copied first.
                Ui &u = ui;
                View *rows = list;
                const std::string wanted = "provider." + name;
                (*fill_again)(types);
                for (const auto &r : rows->children()) {
                    for (const auto &c : r->children()) if (c->name == wanted) u.focus(c.get());
                }
            }).name = "pin." + name;
        }
        letters->set_visible(providers.size() >= kLettersFrom);
        if (letters->visible()) {
            const float h = std::min(44.0f, 760.0f / static_cast<float>(jump->size()));
            for (const auto &[letter, row] : *jump) {
                View *to = row;
                letters->add<LetterButton>(letter, h, [to, &scroll](Ui &) { scroll.scroll_to(to->frame().y - scroll.frame().y - 8); },
                                           [to](Ui &ui) { ui.focus(to); });
            }
        }
        if (providers.empty()) list->add<Label>("No sources of these types.").set_color(theme::kTextSecondary).set_padding({30, 12, 0, 12});
    };
    const auto types = settings::get_set(*s_.settings, settings::kHomeTypes, settings::default_chip_types());
    chips.set(valid, types);
    (*fill)(types);
    dlg->on_key = [list, letters, &chips, jump, fill](Ui &u, const wnk::input::ActionEvent &e) {
        using wnk::input::Action;
        View *at = u.focused();
        if (at == nullptr || e.phase == wnk::input::Phase::Release) return false;
        // Left from a source to its own letter, Right back to the letter's first source.
        static const std::string kRow = "provider.";
        if (e.action == Action::Left && letters->visible() && at->name.rfind(kRow, 0) == 0) {
            const std::string want = std::string("letter.") + initial(at->name.substr(kRow.size()));
            View *go = nullptr;
            for (const auto &l : letters->children()) if (l->name == want || go == nullptr) go = l.get();
            if (go != nullptr) u.focus(go);
            return go != nullptr;
        }
        if (e.action == Action::Right && u.has_focus_within(letters)) {
            const auto it = jump->find(at->name.back());
            if (it != jump->end()) u.focus(it->second);
            return true;
        }
        if (e.action == Action::Down && u.has_focus_within(&chips)) return u.focus_within(list);  // not the letters
        return page_list(u, *list, e);
    };
    ui.show_dialog(std::move(dialog));
    if (*current != nullptr) ui.focus(*current);
}

}  // namespace csweb::ui
