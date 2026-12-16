// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/screens/details_screen.hpp"

#include "core/guard.hpp"
#include "settings/preferences.hpp"
#include "ui/theme/theme.hpp"
#include "ui/widgets/art.hpp"
#include "ui/widgets/glass_dialog.hpp"
#include "ui/widgets/pill_button.hpp"
#include "ui/widgets/poster_card.hpp"
#include "ui/widgets/sheet_row.hpp"

#include "wnk/ui/forms.hpp"

#include "wnk/log.hpp"


namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr const char *kCat = "csweb";

bool present(const std::string &s) { return !s.empty() && s != "null"; }
}  // namespace

// ---- screen -------------------------------------------------------------------------------------------

namespace {
constexpr float kActionH = theme::kPillH;  // Play, Resume and the library button (issue #26: 72 read small on a TV)
constexpr float kHeroH = 660;
constexpr float kStillW = 400, kStillH = 208;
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
    auto &scroll = add<ScrollView>();
    scroll.margin = 120;
    auto &page = scroll.add<Column>(0);
    page.set_width(Dim::fill());

    // The title over its artwork, from edge to edge, as Home's featured title.
    auto &hero = page.add<View>();
    hero.set_width(Dim::fill()).set_height(Dim::fixed(kHeroH));
    art_ = &hero.add<HeroArt>();
    art_->set_width(Dim::fill()).set_height(Dim::fixed(kHeroH + 140));  // its foot runs under the rows
    art_->set_art({}, item_.poster_url);
    auto &head = hero.add<Column>(14);
    head.set_width(Dim::fixed(theme::kSafeX + 900)).set_height(Dim::fill());
    head.set_padding({theme::kSafeX, 0, 0, 0});
    head.set_align(Align::Start, Align::Center);
    head.set_justify(Align::Center);
    title_ = &head.add<Label>(item_.name, TextRole::Title);
    title_->set_font_size(88).set_bold(true).set_max_lines(2);
    meta_ = &head.add<Label>("");
    meta_->set_font_size(32);
    tags_ = &head.add<Label>("");
    tags_->set_font_size(theme::kCaption).set_color(theme::kTextSecondary).set_max_lines(1).set_width(Dim::fixed(780));
    plot_ = &head.add<Label>("");
    plot_->set_font_size(theme::kLabel).set_max_lines(3).set_width(Dim::fixed(780));
    // Notes and errors only; while loading, the button row says so (issue #26: a small "Loading…"
    // above a lone bookmark button looked out of place).
    status_ = &head.add<Label>("");
    status_->set_font_size(theme::kBody).set_max_lines(3).set_width(Dim::fixed(780));
    status_->set_visible(false);

    auto &buttons = head.add<wnk::ui::Row>(20);
    buttons.set_padding({0, 12, 0, 0});
    loading_ = &buttons.add<PillButton>("Loading…", "refresh", PillButton::Style::Glass, [](Ui &) {}, kActionH);
    loading_->set_focusable(false);
    loading_->name = "details.loading";
    play_ = &buttons.add<PillButton>("Play", "play", PillButton::Style::Primary, [this](Ui &ui) {
        const auto it = groups_.find(group_);
        play(ui, it != groups_.end() && !it->second.empty() ? &it->second.front() : nullptr);
    }, kActionH);
    play_->name = "details.play";
    play_->set_visible(false);
    resume_ = &buttons.add<PillButton>("Resume", "play", PillButton::Style::Primary, [this](Ui &ui) { play_resume(ui); }, kActionH);
    resume_->name = "details.resume";
    resume_->set_visible(false);
    bookmark_ = &buttons.add<PillButton>("Add to library", "bookmark", PillButton::Style::Glass, [this](Ui &ui) { choose_list(ui); }, kActionH);
    bookmark_->name = "details.bookmark";
    library_sub_ = s_.library->changed.subscribe([this] { refresh_library(); });

    content_ = &page.add<Column>(8);
    content_->set_width(Dim::fill());
    content_->set_padding({theme::kSafeX - kRowLead, 18, 0, 70});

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
    // The focused episode's synopsis, under the row.
    synopsis_ = &content_->add<Label>("");
    synopsis_->set_font_size(theme::kLabel).set_color(theme::kTextSecondary).set_max_lines(3);
    synopsis_->set_padding({kRowLead, 0, 0, 10}).set_width(Dim::fixed(1400)).set_visible(false);
    episodes_->on_focus = [this](Ui &, size_t i) { show_synopsis(i); };

    cast_title_ = &row_title(*content_, "Cast");
    cast_ = &add_card_row(*content_, kCastCell);
    cast_->set_visible(false);
    cast_->name = "details.cast";

    more_title_ = &row_title(*content_, "More like this");
    more_ = &add_card_row(*content_, kPosterCell);
    more_->set_visible(false);
    more_->name = "details.more";
    more_->on_activate = [this](Ui &ui, size_t i) {
        if (i < details_.recommendations.size()) s_.router->open_details(ui, provider_, details_.recommendations[i]);
    };
}

DetailsScreen::~DetailsScreen() {
    if (request_ != 0) s_.runtime->cancel(request_);
}

void DetailsScreen::update(Ui &ui, float dt) {
    Screen::update(ui, dt);
    for (PillButton *b : {play_, resume_, bookmark_, loading_}) b->set_fill(theme::kGlassFill);
}

void DetailsScreen::show_synopsis(size_t i) {
    const auto it = groups_.find(group_);
    std::string text;
    if (it != groups_.end() && first_ + i < it->second.size() && present(it->second[first_ + i].description))
        text = it->second[first_ + i].description;
    synopsis_->set_text(text);
    synopsis_->set_visible(!text.empty());
}

void DetailsScreen::on_show(Ui &ui) {
    Screen::on_show(ui);
    if (!loaded_ && request_ == 0) load(ui);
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
        [details, episodes, got](const nlohmann::json &e) {
            const std::string ev = e.value("event", "");
            if (ev == "details") {
                *details = runtime::parse_details(e);
                *got = true;
            } else if (ev == "episode") {
                episodes->push_back(runtime::parse_episode(e));
            }
        },
        core::guarded(life_.weak(), [this, details, episodes, got](bool ok, const std::string &error) {
            request_ = 0;
            if (!*got) {
                WNK_LOGW(kCat, "details failed: %s", error.c_str());
                loading_->set_visible(false);
                status_->set_text(error.empty() ? "This item could not be loaded." : "Could not load: " + error);
                status_->set_visible(true);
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

void DetailsScreen::show(Ui &ui) {
    const runtime::Details &d = details_;
    if (present(d.name)) title_->set_text(d.name);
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
    std::string tags;
    for (const auto &t : d.tags) tags += (tags.empty() ? "" : "  ·  ") + t;
    tags_->set_text(tags);
    plot_->set_text(present(d.plot) ? d.plot : std::string());
    art_->set_art(d.background_url, !d.poster_url.empty() ? d.poster_url : item_.poster_url);

    groups_ = d.episodes.empty() ? decltype(groups_){} : group_episodes(d.episodes);
    const bool episodic = !groups_.empty();
    status_->set_text(d.coming_soon && !episodic && d.data_url.empty() ? "Not available yet." : "");
    status_->set_visible(!status_->text().empty());
    loading_->set_visible(false);
    play_->set_visible(episodic || !d.data_url.empty());

    group_row_->clear_children();
    if (episodic) {
        group_ = groups_.begin()->first;
        if (groups_.size() > 1) {
            for (const auto &kv : groups_) {
                const runtime::EpisodeGroup g = kv.first;
                auto &b = group_row_->add<PillButton>(group_label(g), "", PillButton::Style::Glass, [this, g](Ui &) {
                    show_group(g, 0);
                }, 72);
                b.name = "details.group." + std::to_string(g.season) + g.dub;
            }
        }
        show_group(group_, 0);
    }
    group_row_->parent()->set_visible(!group_row_->children().empty());

    // ResultFragmentTv: the cast only when show_cast_in_details_key is on (the default).
    const bool show_cast = s_.settings->get_bool(settings::kShowCast, true) && !d.actors.empty();
    cast_title_->set_visible(show_cast);
    cast_->set_visible(show_cast);
    cast_->set_items(show_cast ? d.actors.size() : 0, [this](Ui &, size_t i) {
        const auto &a = details_.actors[i];
        return std::make_unique<PosterCard>(a.name, a.image, present(a.role) ? a.role : std::string(), 1.0f);
    });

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
            ui.focus(resume_);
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
    episodes_->scroll_to_index(0, false);
    show_synopsis(0);
    if (!eps.empty()) {
        const auto &first = eps[r.start];
        play_->set_text(groups_.size() > 1 || first.season > 0
                            ? "Play S" + std::to_string(first.season) + " E" + std::to_string(first.episode)
                            : "Play E" + std::to_string(first.episode));
    }
    refresh_library();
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

void DetailsScreen::play(Ui &ui, const runtime::Episode *ep) {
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
    }
    if (t.data.empty()) {
        ui.toast("Nothing to play for this item.");
        return;
    }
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
    // Resume: series only (a movie resumes inside the player from its saved position).
    const auto r = loaded_ && !groups_.empty() ? lib.resume(sh.provider, sh.url) : std::nullopt;
    resume_->set_visible(r.has_value());
    if (r) resume_->set_text("Resume " + (r->episode.season > 0 ? "S" + std::to_string(r->episode.season) + " " : std::string()) +
                             "E" + std::to_string(r->episode.episode));
    if (loaded_ && shown_ > 0) fill_episodes();  // progress may have changed
}

void DetailsScreen::play_resume(Ui &ui) {
    const auto r = s_.library->get().resume(provider_, show_info().url);
    if (!r) return;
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
