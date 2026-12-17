// SPDX-License-Identifier: GPL-3.0-or-later
#include "search/cast_photos.hpp"
#include "search/title_details.hpp"
#include "ui/screens/details_screen.hpp"

#include "core/guard.hpp"
#include "settings/preferences.hpp"
#include "ui/theme/theme.hpp"
#include "ui/widgets/top_scroll.hpp"
#include "ui/widgets/art.hpp"
#include "ui/widgets/glass_dialog.hpp"
#include "ui/widgets/link_row.hpp"
#include "ui/widgets/pill_button.hpp"
#include "ui/widgets/poster_card.hpp"
#include "ui/widgets/sheet_row.hpp"
#include "ui/widgets/watch_progress.hpp"

#include "wnk/ui/forms.hpp"

#include "wnk/log.hpp"

#include <algorithm>
#include <utility>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr const char *kCat = "csweb";

bool present(const std::string &s) { return !s.empty() && s != "null"; }
}  // namespace

// ---- screen -------------------------------------------------------------------------------------------

namespace {
constexpr float kActionH = theme::kPillH;  // Play, Resume and the library button (issue #26: 72 read small on a TV)
constexpr float kHeroH = 640;  // a series' seasons and episodes fit under it without scrolling
constexpr float kArtWait = 1.5f;  // seconds for TMDB to answer before the plugin's own artwork shows
constexpr float kTextW = 860, kHeadW = 1000;
constexpr float kTitleSize = 84, kLongTitleSize = 64;
constexpr float kBackTop = 36, kBackH = 64;
constexpr float kStillW = 400, kStillH = 208;
constexpr float kLinkW = 856, kLinkGap = 16;
constexpr int64_t kLinksMs = 20 * 60 * 1000;  // RepoLinkGenerator keeps links this long
constexpr float kWatched = 0.9f;              // NEXT_WATCH_EPISODE_PERCENTAGE
constexpr wnk::Size kEpisodeCell = PosterCard::cell(kStillW, kStillH);
constexpr wnk::Size kPosterCell = PosterCard::cell(theme::kPosterW, theme::kPosterH);
constexpr wnk::Size kCastCell = PosterCard::cell(190, 190);

Label &row_title(View &to, const std::string &text) {
    auto &l = to.add<Label>(text);
    l.set_bold(true).set_font_size(theme::kHeadline).set_padding({kRowLead, 14, 0, 0});
    l.set_visible(false);
    return l;
}
}  // namespace

DetailsScreen::DetailsScreen(app::Services &s, std::string provider, runtime::SearchResult item, bool resume)
    : Screen(item.name), s_(s), provider_(std::move(provider)), item_(std::move(item)), resume_on_load_(resume) {
    name = "details";
    auto &scroll = add<TopScroll>();
    scroll.margin = 26;
    auto &page = scroll.add<Column>(0);
    page.set_width(Dim::fill());

    // The title over its artwork, from edge to edge, as Home's featured title.
    auto &hero = page.add<View>();
    scroll.head = &hero;
    hero.set_width(Dim::fill()).set_height(Dim::fixed(kHeroH));
    art_ = &hero.add<HeroArt>();
    art_->set_width(Dim::fill()).set_height(Dim::fixed(kHeroH + 140));  // its foot runs under the rows
    art_->set_poster_top(56);
    art_->set_art({}, item_.poster_url);
    auto &head = hero.add<Column>(14);
    head.set_width(Dim::fixed(theme::kSafeX + kHeadW)).set_height(Dim::fill());
    head.set_padding({theme::kSafeX, kBackTop + kBackH + 10, 0, 14});
    head.set_align(Align::Start, Align::Center);
    head.set_justify(Align::End);
    title_ = &head.add<Label>(item_.name, TextRole::Title);
    title_->set_font_size(kTitleSize).set_bold(true).set_max_lines(2);
    meta_ = &head.add<Label>("");
    meta_->set_font_size(32);
    progress_ = &head.add<WatchProgress>();
    tags_ = &head.add<Label>("");
    tags_->set_font_size(theme::kCaption).set_color(theme::kTextSecondary).set_max_lines(1).set_width(Dim::fixed(kTextW));
    plot_ = &head.add<Label>("");
    plot_->set_font_size(theme::kLabel).set_max_lines(3).set_width(Dim::fixed(kTextW));
    // Notes and errors only; while loading, the button row says so (issue #26: a small "Loading…"
    // above a lone bookmark button looked out of place).
    status_ = &head.add<Label>("");
    status_->set_font_size(theme::kBody).set_max_lines(3).set_width(Dim::fixed(kTextW));
    status_->set_visible(false);

    auto &buttons = head.add<wnk::ui::Row>(20);
    buttons.set_padding({0, 12, 0, 0});
    loading_ = &buttons.add<PillButton>("Loading…", "refresh", PillButton::Style::Glass, [](Ui &) {}, kActionH);
    loading_->set_focusable(false);
    loading_->name = "details.loading";
    play_ = &buttons.add<PillButton>("Play", "play", PillButton::Style::Primary, [this](Ui &ui) {
        const auto it = groups_.find(group_);
        play(ui, it != groups_.end() && play_index_ < it->second.size() ? &it->second[play_index_] : nullptr);
    }, kActionH);
    play_->name = "details.play";
    play_->set_visible(false);
    resume_ = &buttons.add<PillButton>("Resume", "play", PillButton::Style::Primary, [this](Ui &ui) { play_resume(ui); }, kActionH);
    resume_->name = "details.resume";
    resume_->set_visible(false);
    retry_ = &buttons.add<PillButton>("Try again", "refresh", PillButton::Style::Primary, [this](Ui &ui) {
        retry_->set_visible(false);
        status_->set_visible(false);
        loading_->set_text("Loading…");
        loading_->set_visible(true);
        ui.focus(bookmark_);
        load(ui);
    }, kActionH);
    retry_->name = "details.retry";
    retry_->set_visible(false);
    bookmark_ = &buttons.add<PillButton>("Add to library", "bookmark", PillButton::Style::Glass, [this](Ui &ui) { choose_list(ui); }, kActionH);
    bookmark_->name = "details.bookmark";
    more_text_ = &buttons.add<PillButton>("Read more", "more", PillButton::Style::Glass, [this](Ui &ui) { read_plot(ui); }, kActionH);
    more_text_->name = "details.more_text";
    more_text_->set_visible(false);
    auto &corner = hero.add<wnk::ui::Row>(0);
    corner.set_padding({theme::kSafeX, kBackTop, 0, 0});  // over the title, in line with it
    back_ = &corner.add<PillButton>("", "back", PillButton::Style::Glass, [this](Ui &ui) { s_.router->back(ui); }, kBackH);
    back_->accessible_label = "Back";
    back_->name = "details.back";
    library_sub_ = s_.library->changed.subscribe([this] { refresh_library(); });

    content_ = &page.add<Column>(8);
    content_->set_width(Dim::fill());
    content_->set_padding({theme::kSafeX - kRowLead, 6, 0, 0});

    links_box_ = &content_->add<Column>(14);
    links_box_->set_padding({kRowLead, 0, 0, 10});
    links_box_->set_visible(false);
    auto &links_head = links_box_->add<wnk::ui::Row>(24);
    auto &links_title = links_head.add<Label>("Links");
    links_title.set_bold(true).set_font_size(theme::kHeadline).set_align(Align::Start, Align::Center);
    links_status_ = &links_head.add<Label>("");
    links_status_->set_font_size(theme::kLabel).set_color(theme::kTextSecondary).set_align(Align::Start, Align::Center);
    links_again_ = &links_head.add<PillButton>("Look again", "refresh", PillButton::Style::Ghost, [this](Ui &ui) {
        ui.focus(play_);  // this button goes while looking
        load_links();
    }, 64);
    links_again_->name = "details.links_again";
    links_list_ = &links_box_->add<Column>(kLinkGap);

    // Season and episode-range chips scroll sideways with focus when there are more than fit.
    for (wnk::ui::Row **row : {&group_row_, &range_row_}) {
        auto &strip = content_->add<ScrollView>(wnk::ui::Axis::Horizontal);
        strip.set_width(Dim::fill());
        strip.set_padding({kRowLead - 8, 8, 0, 8});  // room for a focused chip
        strip.margin = 120;               // keep the next chip in sight
        strip.set_visible(false);         // shown once it has chips
        *row = &strip.add<wnk::ui::Row>(14);
        (*row)->set_focus_scope();
        (*row)->set_padding({8, 0, 8, 0});
    }
    episodes_ = &add_card_row(*content_, kEpisodeCell);
    episodes_->set_visible(false);
    episodes_->name = "details.episodes";
    episodes_->on_activate = [this](Ui &ui, size_t i) {
        const auto it = groups_.find(group_);
        if (it != groups_.end() && first_ + i < it->second.size()) play(ui, &it->second[first_ + i]);
    };
    episodes_->on_focus = [this](Ui &, size_t i) {
        focused_episode_ = static_cast<int>(i);
        show_text();
    };

    cast_title_ = &row_title(*content_, "Cast");
    cast_ = &add_card_row(*content_, kCastCell);
    cast_->set_visible(false);
    cast_->name = "details.cast";
    // On the page itself: the names line up with their title, so the first one's focus shape starts left of it.
    auto &names = page.add<ScrollView>(wnk::ui::Axis::Horizontal);
    names.set_width(Dim::fill());
    names.set_padding({theme::kSafeX - 44, 0, 0, 0});
    names.margin = 120;
    names.set_visible(false);
    cast_names_ = &names.add<wnk::ui::Row>(0);
    cast_names_->set_focus_scope();
    cast_names_->set_padding({16, 14, 16, 8});

    auto &rest = page.add<Column>(8);
    rest.set_width(Dim::fill());
    rest.set_padding({theme::kSafeX - kRowLead, 8, 0, 70});
    more_title_ = &row_title(rest, "More like this");
    more_ = &add_card_row(rest, kPosterCell);
    more_->set_visible(false);
    more_->name = "details.more";
    more_->on_activate = [this](Ui &ui, size_t i) {
        if (i < details_.recommendations.size()) s_.router->open_details(ui, provider_, details_.recommendations[i]);
    };
}

DetailsScreen::~DetailsScreen() {
    if (request_ != 0) s_.runtime->cancel(request_);
    cast_cancel_.cancel();
    stop_links();
}

void DetailsScreen::update(Ui &ui, float dt) {
    Screen::update(ui, dt);
    if (art_wait_ > 0 && (art_wait_ -= dt) <= 0) show_art();
    if (focus_play_) {
        PillButton *b = resume_->visible() ? resume_ : play_;
        if (!b->visible() || (!b->frame().empty() && ui.focus(b))) focus_play_ = false;
    }
    if (focused_episode_ >= 0 && !ui.has_focus_within(episodes_)) {
        focused_episode_ = -1;
        show_text();
    }
    // Once laid out: does the plot end in an ellipsis?
    if (loaded_ && focused_episode_ < 0 && plot_->text() == plot_text_ && !plot_->lines().empty()) {
        const std::string &last = plot_->lines().back();
        const bool cut = plot_text_.size() > 3 && last.size() >= 3 && last.compare(last.size() - 3, 3, "…") == 0 &&
                         plot_text_.compare(plot_text_.size() - 3, 3, "…") != 0;
        if (cut != more_text_->visible()) more_text_->set_visible(cut);
    }
    for (PillButton *b : {play_, resume_, retry_, bookmark_, more_text_, loading_, back_}) b->set_fill(theme::kGlassFill);
}

void DetailsScreen::show_text() {
    const auto it = groups_.find(group_);
    const size_t i = first_ + static_cast<size_t>(std::max(focused_episode_, 0));
    const runtime::Episode *ep = focused_episode_ >= 0 && it != groups_.end() && i < it->second.size() ? &it->second[i] : nullptr;
    if (ep != nullptr && present(ep->description)) {
        if (tags_->visible()) tags_->set_text("Episode " + std::to_string(ep->episode) + (present(ep->name) ? "  ·  " + ep->name : std::string()));
        plot_->set_text(ep->description);
        return;
    }
    std::string tags;
    for (const auto &t : details_.tags) tags += (tags.empty() ? "" : "  ·  ") + t;
    tags_->set_text(tags);
    tags_->set_visible(!tags.empty());
    plot_->set_text(plot_text_);
    plot_->set_visible(!plot_text_.empty());
}

void DetailsScreen::read_plot(Ui &ui) {
    auto d = std::make_unique<GlassDialog>(title_->text());
    d->set_panel_width(1100);
    auto &text = d->body().add<Label>(plot_text_);
    text.set_font_size(theme::kLabel).set_max_lines(17).set_width(Dim::fill());
    d->add_button("Close");
    ui.show_dialog(std::move(d));
}

void DetailsScreen::on_show(Ui &ui) {
    Screen::on_show(ui);
    if (ui.is_focused(back_)) ui.focus(bookmark_);  // the first control on the page, but not the one to start on
    // What was watched may have turned Resume into Play, or the other way round.
    focus_play_ = std::exchange(from_play_, false);
    if (!loaded_ && request_ == 0) load(ui);
    // Back from the player: the links may be incomplete (it took over looking) or too old.
    else if (loaded_ && links_box_->visible() && links_request_ == 0 && (!links_complete_ || library::now_ms() - links_ms_ > kLinksMs))
        load_links();
}

bool DetailsScreen::on_action(Ui &ui, const wnk::input::ActionEvent &e) {
    // Left from the first of the title's buttons: to Back, not down to the row whose cards begin further left.
    if (e.action == wnk::input::Action::Left && e.phase != wnk::input::Phase::Release) {
        for (const auto &b : bookmark_->parent()->children()) {
            if (!b->visible() || !b->focusable()) continue;
            if (ui.is_focused(b.get())) return ui.focus(back_);
            break;
        }
    }
    return Screen::on_action(ui, e);
}

void DetailsScreen::load(Ui &) {
    // Opened before the plugins have loaded (Continue watching, the library, a link at start): wait
    // for the provider instead of failing with "no loaded provider".
    if (s_.plugins->provider(provider_) == nullptr && s_.plugins->loading()) {
        loading_->set_text("Loading " + provider_ + "…");
        if (!waiting_plugins_) {
            waiting_plugins_ = true;
            plugins_sub_ = s_.plugins_changed.subscribe([this] {
                if (s_.plugins->provider(provider_) == nullptr && s_.plugins->loading()) return;
                if (Ui *u = this->ui(); u != nullptr && !loaded_ && request_ == 0) load(*u);
            });
        }
        return;
    }
    if (s_.plugins->provider(provider_) == nullptr) {
        loading_->set_visible(false);
        status_->set_text(provider_ + " is not loaded. Install or enable its plugin in Settings › Extensions.");
        status_->set_visible(true);
        return;
    }
    auto details = std::make_shared<runtime::Details>();
    auto episodes = std::make_shared<std::vector<runtime::Episode>>();
    auto got = std::make_shared<bool>(false);
    request_ = s_.runtime->request(
        {{"op", "details"}, {"provider", provider_}, {"url", item_.url}, {"limit", 100000}},
        core::guarded(life_.weak(), [this, details, episodes, got](const nlohmann::json &e) {
            const std::string ev = e.value("event", "");
            if (ev == "details") {
                *details = runtime::parse_details(e);
                *got = true;
            } else if (ev == "episode") {
                episodes->push_back(runtime::parse_episode(e));
            } else if (ev == "site_check") {
                status_->set_text(runtime::site_check_text(e, "You can wait, or go back."));
                status_->set_visible(true);
                loading_->set_text("Still trying…");
            }
        }),
        core::guarded(life_.weak(), [this, details, episodes, got](bool ok, const std::string &error) {
            request_ = 0;
            if (!*got) {
                WNK_LOGW(kCat, "details failed: %s", error.c_str());
                loading_->set_visible(false);
                status_->set_text(error.empty() ? "This item could not be loaded." : runtime::error_text("Could not load: ", error));
                status_->set_visible(true);
                retry_->set_visible(true);
                if (Ui *u = this->ui()) u->focus(retry_);
                return;
            }
            if (!ok) WNK_LOGW(kCat, "details ended early: %s", error.c_str());
            loaded_ = true;
            details_ = std::move(*details);
            details_.episodes = std::move(*episodes);
            if (Ui *u = this->ui()) show(*u);
        }));
}

std::string DetailsScreen::group_label(const runtime::EpisodeGroup &g) const {
    std::string label;
    if (groups_.size() > 1 || g.season > 0) {
        for (const auto &s : details_.seasons) {
            if (s.season == g.season && present(s.name)) label = s.name;
        }
        if (label.empty()) label = g.season > 0 ? "Season " + std::to_string(g.season) : "Episodes";
    }
    if (!g.dub.empty()) label += (label.empty() ? "" : " · ") + g.dub;
    return label.empty() ? "Episodes" : label;
}

void DetailsScreen::show_facts(Ui &ui) {
    const runtime::Details &d = details_;
    if (present(d.name)) title_->set_text(d.name);
    // A name of two lines: smaller, and less of the plot, so it stays clear of Back.
    title_->set_font_size(kTitleSize);
    const bool longer = ui.renderer().measure_text(title_->style(ui), title_->text()) > kHeadW;
    if (longer) title_->set_font_size(kLongTitleSize);
    plot_->set_max_lines(longer ? 2 : 3);
    std::string meta;
    auto add = [&meta](const std::string &s) {
        if (!present(s)) return;
        if (!meta.empty()) meta += "  ·  ";
        meta += s;
    };
    add(d.type == "TvSeries" ? "Series" : d.type == "AnimeMovie" ? "Anime movie" : d.type);
    if (d.year > 0) add(std::to_string(d.year));
    if (d.duration > 0) add(std::to_string(d.duration) + " min");
    if (present(d.score)) add("★ " + d.score);
    add(d.content_rating);
    add(d.show_status);
    if (d.coming_soon) add("Coming soon");
    meta_->set_text(meta);
    plot_text_ = present(d.plot) ? d.plot : std::string();
    show_text();
}

void DetailsScreen::show(Ui &ui) {
    runtime::use_movie(details_);
    const runtime::Details &d = details_;
    show_facts(ui);

    groups_ = d.episodes.empty() ? decltype(groups_){} : group_episodes(d.episodes);
    const bool episodic = !groups_.empty();
    status_->set_text(d.coming_soon && !episodic && d.data_url.empty() ? "Not available yet." : "");
    status_->set_visible(!status_->text().empty());
    loading_->set_visible(false);
    if (live()) {
        play_->set_text("Play livestream");
        // Only its icon: an event's picture has writing of its own, which a third long button would cover.
        more_text_->set_text("");
        more_text_->accessible_label = "Read more";
    }

    group_row_->clear_children();
    if (episodic) {
        // Where the viewer stopped, else season 1 (ResultViewModel2's preferStartSeason and -Episode).
        const auto at = s_.library->get().resume(provider_, show_info().url);
        group_ = runtime::first_group(groups_, at ? at->episode.season : 1)->first;
        size_t range = 0;
        for (const auto &kv : groups_) {
            const auto ep = std::find_if(kv.second.begin(), kv.second.end(),
                                         [&](const runtime::Episode &e) { return at && e.data == at->episode.data; });
            if (ep == kv.second.end()) continue;
            group_ = kv.first;
            const auto n = static_cast<size_t>(ep - kv.second.begin());
            const auto rs = runtime::episode_ranges(kv.second);
            for (size_t i = 0; i < rs.size(); i++) if (n >= rs[i].start && n < rs[i].start + rs[i].length) range = i;
            break;
        }
        if (groups_.size() > 1) {
            for (const auto &kv : groups_) {
                const runtime::EpisodeGroup g = kv.first;
                auto &b = group_row_->add<PillButton>(group_label(g), "", PillButton::Style::Glass, [this, g](Ui &) {
                    show_group(g, 0);
                }, 72);
                b.name = "details.group." + std::to_string(g.season) + g.dub;
            }
        }
        show_group(group_, range);
    }
    group_row_->parent()->set_visible(!group_row_->children().empty());

    links_box_->set_visible(live() && !episodic && !d.data_url.empty() && !d.coming_soon);
    if (links_box_->visible()) load_links();

    find_details();
    find_cast_photos();
    show_cast();

    more_title_->set_visible(!d.recommendations.empty());
    more_->set_visible(!d.recommendations.empty());
    more_->set_items(d.recommendations.size(), [this](Ui &, size_t i) {
        const auto &it = details_.recommendations[i];
        return std::make_unique<PosterCard>(it.name, it.poster_url, it.year > 0 ? std::to_string(it.year) : std::string());
    });
    refresh_library();
    if (resume_on_load_) {
        resume_on_load_ = false;
        if (resume_->visible()) {
            from_play_ = true;
            play_resume(ui);
            return;
        }
    }
    if (resume_->visible()) ui.focus(resume_);
    else if (play_->visible()) ui.focus(play_);
    WNK_LOGI(kCat, "details: %s, %zu episodes in %zu groups, %zu recommendations", d.type.c_str(), d.episodes.size(),
             groups_.size(), d.recommendations.size());
}

void DetailsScreen::show_group(const runtime::EpisodeGroup &g, size_t range) {
    group_ = g;
    range_ = range;
    for (auto &child : group_row_->children()) {
        auto *b = static_cast<PillButton *>(child.get());
        b->set_selected(b->text() == group_label(g));
    }
    const auto &eps = groups_[g];
    const auto rs = runtime::episode_ranges(eps);
    range_row_->clear_children();
    if (rs.size() > 1) {
        for (size_t i = 0; i < rs.size(); i++) {
            const std::string text = std::to_string(rs[i].min_episode) + "-" + std::to_string(rs[i].max_episode);
            auto &b = range_row_->add<PillButton>(text, "", PillButton::Style::Glass, [this, g, i](Ui &) { show_group(g, i); }, 72);
            b.set_selected(i == range);
            b.name = "details.range." + std::to_string(i);
        }
    }
    range_row_->parent()->set_visible(!range_row_->children().empty());
    const runtime::EpisodeRange r = range < rs.size() ? rs[range] : runtime::EpisodeRange{0, eps.size(), 0, 0};
    first_ = r.start;
    shown_ = std::min(r.length, eps.size() - std::min(r.start, eps.size()));
    fill_episodes();
    refresh_library();
    // The row starts at the episode to go on with.
    size_t at = play_index_;
    if (const auto r = s_.library->get().resume(provider_, show_info().url)) {
        for (size_t i = first_; i < first_ + shown_; i++) if (eps[i].data == r->episode.data) at = i;
    }
    episodes_->scroll_to_index(at - first_, false);
}

// ResultFragmentTv's firstUnwatched: the episode after the last one watched of those shown, else the first.
void DetailsScreen::refresh_play() {
    const auto it = groups_.find(group_);
    if (it == groups_.end() || shown_ == 0) return;
    const auto &eps = it->second;
    play_index_ = first_;
    for (size_t i = first_; i < first_ + shown_; i++) {
        const auto p = s_.library->get().view_pos(provider_, eps[i].data);
        if (p && library::visual_progress(*p) >= kWatched) play_index_ = i + 1 < first_ + shown_ ? i + 1 : first_;
    }
    const auto &ep = eps[play_index_];
    play_->set_text((ep.season > 0 ? "Play S" + std::to_string(ep.season) + " E" : std::string("Play E")) + std::to_string(ep.episode));
}

// ---- the cast --------------------------------------------------------------------------------------------

void DetailsScreen::show_cast() {
    // ResultFragmentTv: the cast only when show_cast_in_details_key is on (the default).
    const auto &actors = details_.actors;
    const bool show = s_.settings->get_bool(settings::kShowCast, true) && !actors.empty();
    // A row of nothing but stand-ins says less than the names alone.
    const bool photos = cast_pending_ || std::any_of(actors.begin(), actors.end(), [](const runtime::Actor &a) { return present(a.image); });
    Ui *u = this->ui();
    const bool focused = u != nullptr && u->has_focus_within(cast_);
    cast_title_->set_visible(show);
    cast_->set_visible(show && photos);
    cast_->set_items(show && photos ? actors.size() : 0, [this](Ui &, size_t i) {
        const auto &a = details_.actors[i];
        auto card = std::make_unique<PosterCard>(a.name, present(a.image) ? a.image : std::string(), present(a.role) ? a.role : std::string(), 1.0f);
        card->set_person();
        return card;
    });
    cast_names_->clear_children();
    cast_names_->parent()->set_visible(show && !photos);
    if (!show || photos) return;
    for (const auto &a : actors) {
        cast_names_->add<PillButton>(a.name + (present(a.role) ? " (" + a.role + ")" : std::string()), "", PillButton::Style::Ghost, [](Ui &) {}, 64);
    }
    if (focused) u->focus(cast_names_->children().front().get());
}

void DetailsScreen::find_details() {
    lookup_.cancel();
    art_wait_ = 0;
    const bool series = !groups_.empty() || details_.type == "TvSeries";
    const bool asked = s_.http != nullptr && s_.settings->get_bool(settings::kTitleDetails, true) && present(details_.name) &&
                       search::on_tmdb(details_.type) &&
                       lookup_.find(*s_.http, search::title_key(details_.name, details_.year > 0 ? details_.year : item_.year), series,
                                    [this, series](const std::string &body) {
        const bool no_cast = details_.actors.empty(), any = search::fill_details(body, series, details_);
        WNK_LOGI(kCat, "details: %s", any ? "filled in from TMDB" : "nothing from TMDB");
        if (Ui *u = this->ui(); any && u != nullptr) {
            show_facts(*u);
            if (no_cast) show_cast();
        }
        show_art();
    });
    // The plugin's picture would be there for a moment only.
    if (asked) art_wait_ = kArtWait;
    else show_art();
}

void DetailsScreen::show_art() {
    art_wait_ = 0;
    const auto &d = details_;
    art_->set_art(present(d.background_url) ? d.background_url : std::string(), present(d.poster_url) ? d.poster_url : item_.poster_url);
}

void DetailsScreen::find_cast_photos() {
    cast_cancel_.cancel();
    cast_cancel_ = wnk::async::CancellationSource();
    cast_pending_ = false;
    if (s_.http == nullptr || !s_.settings->get_bool(settings::kShowCast, true) ||
        !s_.settings->get_bool(settings::kCastPhotos, true) || !search::wants_cast_photos(details_)) return;
    const bool series = !groups_.empty();
    wnk::net::HttpRequest req;
    req.url = search::title_search_url(details_.name, series);
    req.timeout_ms = 5000;
    req.max_response_bytes = 1u << 20;
    cast_pending_ = s_.http->send(req, cast_cancel_.token(), life_.weak(), [this, series](wnk::net::HttpResponse res) {
        try_cast(res.ok() ? search::title_ids(res.body, details_.name, details_.year) : std::vector<int>{}, series);
    });
}

void DetailsScreen::try_cast(std::vector<int> ids, bool series) {
    if (ids.empty()) return cast_done();
    wnk::net::HttpRequest req;
    req.url = search::cast_url(ids.front(), series);
    req.timeout_ms = 5000;
    req.max_response_bytes = 4u << 20;  // a long series lists everybody who was ever in it
    ids.erase(ids.begin());
    const bool sent = s_.http->send(req, cast_cancel_.token(), life_.weak(), [this, ids, series](wnk::net::HttpResponse res) {
        if (res.ok() && search::add_cast_photos(res.body, details_.actors) > 0) cast_done();
        else try_cast(ids, series);
    });
    if (!sent) cast_done();
}

void DetailsScreen::cast_done() {
    cast_pending_ = false;
    const auto with = std::count_if(details_.actors.begin(), details_.actors.end(), [](const runtime::Actor &a) { return present(a.image); });
    WNK_LOGI(kCat, "details: photos for %d of %zu of the cast", static_cast<int>(with), details_.actors.size());
    show_cast();
}

// ---- a live stream's links ------------------------------------------------------------------------------

void DetailsScreen::stop_links() {
    if (links_request_ != 0) s_.runtime->cancel(std::exchange(links_request_, 0));
}

void DetailsScreen::load_links() {
    stop_links();
    links_.clear();
    subtitles_.clear();
    links_error_.clear();
    links_check_.clear();
    links_complete_ = false;
    links_ms_ = library::now_ms();
    if (Ui *u = this->ui(); u != nullptr && u->has_focus_within(links_list_)) u->focus(play_);
    show_links();
    const int64_t mine = links_ms_;  // which search: one that was cancelled still reports its end
    auto current = [this, mine] { return links_request_ != 0 && links_ms_ == mine; };
    links_request_ = s_.runtime->request(
        {{"op", "links"}, {"provider", provider_}, {"url", details_.data_url}, {"withHeaders", true}},
        core::guarded(life_.weak(), [this, current](const nlohmann::json &e) {
            if (!current()) return;
            const std::string ev = e.value("event", "");
            if (ev == "subtitle") subtitles_.push_back(runtime::parse_subtitle(e));
            if (ev == "site_check") {
                links_check_ = runtime::site_check_text(e, "You can wait, or go back.");
                links_text();
            }
            if (ev != "link") return;
            runtime::Link l = runtime::parse_link(e);
            if (!player::has_address(l)) return;  // nothing behind it: not listed
            if (std::any_of(links_.begin(), links_.end(), [&](const runtime::Link &o) { return o.url == l.url; })) return;
            links_.push_back(std::move(l));
            add_link(links_.size() - 1);
            links_text();
        }),
        core::guarded(life_.weak(), [this, current](bool ok, const std::string &error) {
            if (!current()) return;
            links_request_ = 0;
            links_complete_ = true;
            if (!ok) links_error_ = error;
            WNK_LOGI(kCat, "details: %zu live links%s%s", links_.size(), ok ? "" : ", error: ", error.c_str());
            // The best first, as the player's Sources has them, unless the viewer is already among them.
            Ui *u = this->ui();
            if (u != nullptr && !u->has_focus_within(links_list_)) {
                std::vector<runtime::Link> sorted;
                for (size_t i : player::sort_links(links_, link_preferences(s_))) sorted.push_back(std::move(links_[i]));
                std::stable_partition(sorted.begin(), sorted.end(), [](const runtime::Link &l) { return player::playable(l); });
                links_ = std::move(sorted);
                show_links();
            } else {
                links_text();
            }
        }));
    links_text();
}

void DetailsScreen::show_links() {
    links_list_->clear_children();
    for (size_t i = 0; i < links_.size(); i++) add_link(i);
    links_text();
}

void DetailsScreen::add_link(size_t i) {
    View *row = i % 2 == 0 ? &links_list_->add<wnk::ui::Row>(kLinkGap) : links_list_->children().back().get();
    auto link = make_link_row(links_[i], false, [this, i](Ui &ui) { play_link(ui, i); });
    link->set_width(Dim::fixed(kLinkW));
    link->name = "details.link." + std::to_string(i);
    row->add_child(std::move(link));
}

void DetailsScreen::links_text() {
    const std::string n = std::to_string(links_.size());
    std::string text;
    if (links_request_ != 0) text = links_.empty() ? (links_check_.empty() ? "Looking for links…" : links_check_) : n + " found, still looking…";
    else if (!links_.empty()) {
        const auto good = static_cast<size_t>(std::count_if(links_.begin(), links_.end(), player::playable));
        text = good == links_.size() ? n + " available"
               : good == 0           ? n + " found, but none can play here"
                                     : std::to_string(good) + " available, " + std::to_string(links_.size() - good) + " cannot play here";
    }
    // "failed" is all the runtime says when loadLinks returns false: it found none.
    else if (!links_error_.empty() && links_error_ != "failed") {
        text = runtime::error_text("Could not load them: ", links_error_);
    }
    else text = "None yet. Events often get theirs shortly before they start.";
    links_status_->set_text(text);
    links_again_->set_visible(links_request_ == 0);
}

void DetailsScreen::play_link(Ui &ui, size_t i) {
    if (i >= links_.size()) return;
    if (!player::playable(links_[i])) {
        ui.toast("This link cannot play here: " + player::unsupported_reason(links_[i]) + ".", 3500);
        return;
    }
    if (library::now_ms() - links_ms_ > kLinksMs) {
        ui.toast("These links are old. Looking again…", 3000);
        load_links();
        return;
    }
    play(ui, nullptr, static_cast<int>(i));
}

void DetailsScreen::fill_episodes() {
    episodes_->set_visible(shown_ > 0);
    episodes_->set_items(shown_, [this](Ui &, size_t i) {
        const runtime::Episode &ep = groups_[group_][first_ + i];
        std::string title = ep.episode > 0 ? std::to_string(ep.episode) + ". " : std::string();
        title += present(ep.name) ? ep.name : "Episode" + (ep.episode > 0 ? " " + std::to_string(ep.episode) : std::string());
        const auto p = s_.library->get().view_pos(provider_, ep.data);
        const float seen = p ? library::visual_progress(*p) : 0.0f;
        std::string meta;
        auto add = [&meta](const std::string &s) { meta += (meta.empty() ? "" : " · ") + s; };
        if (seen >= 0.95f) add("Watched");
        if (ep.run_time > 0) add(std::to_string(ep.run_time) + " min");
        if (present(ep.score)) add("★ " + ep.score);
        if (!ep.dub.empty()) add(ep.dub);
        const std::string fallback = !details_.background_url.empty() ? details_.background_url : details_.poster_url;
        auto card = std::make_unique<PosterCard>(title, ep.poster_url.empty() ? fallback : ep.poster_url, meta, kStillH / kStillW);
        if (seen > 0 && seen < 0.95f) card->set_seen(seen);
        return card;
    });
}

void DetailsScreen::play(Ui &ui, const runtime::Episode *ep, int link) {
    app::PlayTarget t;
    t.provider = provider_;
    t.title = present(details_.name) ? details_.name : item_.name;
    t.poster_url = !details_.poster_url.empty() ? details_.poster_url : item_.poster_url;
    t.details_url = !details_.url.empty() ? details_.url : item_.url;
    t.show = show_info();
    if (ep != nullptr) {
        // The episodes after this one in its group (CloudStream's next episode).
        const auto it = groups_.find(group_);
        if (it != groups_.end()) {
            bool after = false;
            for (const auto &e : it->second) {
                if (after) t.queue.push_back(episode_ref(e));
                if (!after && (&e == ep || e.data == ep->data)) {
                    after = true;
                    t.index = t.episodes.size();
                }
                t.episodes.push_back(episode_ref(e));
            }
        }
        t.data = ep->data;
        t.season = ep->season;
        t.episode = ep->episode;
        t.subtitle = (ep->season > 0 ? "S" + std::to_string(ep->season) + " · " : std::string()) + "E" +
                     std::to_string(ep->episode) + (present(ep->name) ? " " + ep->name : std::string());
    } else {
        t.data = details_.data_url;
        if (!links_.empty() && library::now_ms() - links_ms_ <= kLinksMs) {
            t.links = links_;
            t.subtitles = subtitles_;
            t.links_complete = links_complete_;
            t.link = link;
        }
        stop_links();  // the player looks for the rest
    }
    if (t.data.empty()) {
        ui.toast("Nothing to play for this item.");
        return;
    }
    from_play_ = from_play_ || ui.is_focused(play_) || ui.is_focused(resume_);
    s_.router->open_sources(ui, t);
}

library::Show DetailsScreen::show_info() const {
    library::Show sh;
    sh.provider = provider_;
    sh.url = !details_.url.empty() ? details_.url : item_.url;
    sh.name = present(details_.name) ? details_.name : item_.name;
    sh.type = !details_.type.empty() ? details_.type : item_.type;
    sh.poster_url = !details_.poster_url.empty() ? details_.poster_url : item_.poster_url;
    sh.year = details_.year > 0 ? details_.year : item_.year;
    return sh;
}

library::EpisodeRef DetailsScreen::episode_ref(const runtime::Episode &ep) {
    std::string name = (ep.season > 0 ? "S" + std::to_string(ep.season) + " · " : std::string()) + "E" +
                       std::to_string(ep.episode) + (present(ep.name) ? " " + ep.name : std::string());
    return {ep.data, name, ep.season, ep.episode};
}

void DetailsScreen::refresh_library() {
    const library::Library &lib = s_.library->get();
    const library::Show sh = show_info();
    const library::WatchType wt = lib.watch_type(sh.provider, sh.url);
    bookmark_->set_text(wt == library::WatchType::None ? "Add to library" : library::watch_type_label(wt));
    bookmark_->set_icon(wt == library::WatchType::None ? "bookmark" : "bookmark-filled");
    if (!loaded_) return;
    refresh_play();
    // ResultFragmentTv: Resume takes Play's place. A live stream has no place to go back to.
    auto r = live() ? std::nullopt : lib.resume(sh.provider, sh.url);
    if (r && !groups_.empty() && std::none_of(details_.episodes.begin(), details_.episodes.end(),
                                              [&](const runtime::Episode &e) { return e.data == r->episode.data; }))
        r.reset();  // no longer listed
    const bool playable = !groups_.empty() || !details_.data_url.empty();
    resume_->set_visible(r.has_value() && playable);
    play_->set_visible(!r && playable);
    const auto at = r ? lib.view_pos(sh.provider, r->episode.data) : std::nullopt;
    if (at && at->duration_ms > at->position_ms) progress_->show(*at);
    else progress_->set_visible(false);
    if (r) resume_->set_text(groups_.empty() ? std::string("Resume") :
                             "Resume " + (r->episode.season > 0 ? "S" + std::to_string(r->episode.season) + " " : std::string()) +
                             "E" + std::to_string(r->episode.episode));
    if (shown_ > 0) fill_episodes();  // progress may have changed
}

void DetailsScreen::play_resume(Ui &ui) {
    const auto r = s_.library->get().resume(provider_, show_info().url);
    if (!r) return;
    if (groups_.empty()) {
        play(ui, nullptr);  // the player goes to the saved position
        return;
    }
    for (const auto &kv : groups_) {
        for (const auto &e : kv.second) {
            if (e.data != r->episode.data) continue;
            group_ = kv.first;
            play(ui, &e);
            return;
        }
    }
    ui.toast("That episode is no longer listed by " + provider_ + ".");
}

void DetailsScreen::choose_list(Ui &ui) {
    // CloudStream's bookmark menu: every WatchType, the current one marked, None removes it.
    auto d = std::make_unique<GlassDialog>("Library");
    Dialog *dlg = d.get();
    const library::Show sh = show_info();
    const library::WatchType cur = s_.library->get().watch_type(sh.provider, sh.url);
    View *current = nullptr;
    std::vector<library::WatchType> types = library::watch_types();
    types.push_back(library::WatchType::None);
    for (library::WatchType t : types) {
        const std::string text = t == library::WatchType::None ? "Remove from library" : library::watch_type_label(t);
        auto &b = d->body().add<SheetRow>(text, "", [this, dlg, sh, t](Ui &u) {
            s_.library->update([&](library::Library &lib) { lib.set_watch_type(sh, t, library::now_ms()); });
            dlg->dismiss(u);
        });
        b.set_checked(t == cur);
        if (t == cur) current = &b;
        b.name = "library.type." + std::to_string(static_cast<int>(t));
        if (t == library::WatchType::None) b.set_visible(cur != library::WatchType::None);
    }
    d->add_button("Close");
    ui.show_dialog(std::move(d));
    if (current != nullptr && cur != library::WatchType::None) ui.focus(current);
}

}  // namespace csweb::ui
