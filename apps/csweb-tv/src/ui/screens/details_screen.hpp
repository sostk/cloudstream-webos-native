// SPDX-License-Identifier: GPL-3.0-or-later
//
// Details (designs 03 and 04), behaving like CloudStream's ResultFragmentTv/ResultViewModel2:
//   - the provider's load() for the item: backdrop, title, meta line, tags, plot, cast, recommendations;
//   - a movie (or live stream) plays its own data; a series lists its episodes grouped by
//     (dub status, season) and, past 60 episodes, split into ranges of 50 (EPISODE_RANGE_SIZE on TV);
//     it opens on season 1 or where the viewer stopped;
//   - Play starts the episode after the last one watched of those shown; with a place to go back to (an
//     episode, or a movie's position) Resume stands there instead;
//   - a live stream's links are looked for at once and listed; choosing one plays it, and Play the best;
//     choosing an episode opens the player; episodes show how much was watched;
//   - the bookmark button puts the show in one of the library lists (WatchType).
#pragma once

#include "search/title_lookup.hpp"
#include "app/router.hpp"
#include "runtime/episode_groups.hpp"
#include "runtime/runtime_types.hpp"

#include "wnk/ui/collection.hpp"
#include "wnk/ui/navigation.hpp"

#include <map>
#include <string>
#include <vector>

namespace csweb::ui {

class HeroArt;
class PillButton;
class WatchProgress;

class DetailsScreen : public wnk::ui::Screen {
 public:
    DetailsScreen(app::Services &s, std::string provider, runtime::SearchResult item, bool resume = false);
    ~DetailsScreen() override;
    void on_show(wnk::ui::Ui &ui) override;
    bool on_action(wnk::ui::Ui &ui, const wnk::input::ActionEvent &e) override;

 protected:
    void update(wnk::ui::Ui &ui, float dt) override;


 private:
    void load(wnk::ui::Ui &ui);
    void show(wnk::ui::Ui &ui);
    void show_group(const runtime::EpisodeGroup &g, size_t range);
    void fill_episodes();          // the shown range's cards
    void show_text();              // the show's plot, or the focused episode's name and synopsis
    void read_plot(wnk::ui::Ui &ui);
    void refresh_play();           // which episode Play starts
    bool live() const { return details_.type == "Live" || item_.type == "Live"; }
    void show_facts(wnk::ui::Ui &ui);  // the name, the line of facts, and the plot
    void find_details();               // the backdrop and what the plugin leaves out; then the artwork
    void show_art();
    void show_cast();
    void find_cast_photos();       // for those the plugin sends without one
    void try_cast(std::vector<int> ids, bool series);
    void cast_done();
    void load_links();             // a live stream's
    void stop_links();
    void show_links();
    void add_link(size_t i);
    void links_text();
    void play_link(wnk::ui::Ui &ui, size_t i);
    void play(wnk::ui::Ui &ui, const runtime::Episode *ep, int link = -1);
    void play_resume(wnk::ui::Ui &ui);
    void refresh_library();
    void choose_list(wnk::ui::Ui &ui);
    library::Show show_info() const;
    static library::EpisodeRef episode_ref(const runtime::Episode &ep);
    std::string group_label(const runtime::EpisodeGroup &g) const;

    app::Services &s_;
    std::string provider_;
    runtime::SearchResult item_;
    runtime::Details details_;
    std::map<runtime::EpisodeGroup, std::vector<runtime::Episode>> groups_;
    runtime::EpisodeGroup group_;
    size_t range_ = 0;
    runtime::RuntimeClient::RequestId request_ = 0;
    bool loaded_ = false;
    bool resume_on_load_ = false;
    size_t first_ = 0, shown_ = 0;  // the episodes of group_ in the row
    size_t play_index_ = 0;         // Play's, in group_
    bool from_play_ = false;        // the player was opened with Play or Resume
    bool focus_play_ = false;       // back from it: the selection goes there once it is laid out
    int focused_episode_ = -1;      // the card with focus, its text is in the hero
    std::string plot_text_;
    // A live stream's links; their addresses run out, so they are looked for again after a while.
    std::vector<runtime::Link> links_;
    std::vector<runtime::Subtitle> subtitles_;
    runtime::RuntimeClient::RequestId links_request_ = 0;
    bool links_complete_ = false;
    int64_t links_ms_ = 0;
    std::string links_error_;
    std::string links_check_;  // the site asks for a check while the links are looked for

    HeroArt *art_ = nullptr;
    wnk::ui::Column *content_ = nullptr;
    wnk::ui::Label *title_ = nullptr, *meta_ = nullptr, *tags_ = nullptr, *plot_ = nullptr, *status_ = nullptr;
    PillButton *play_ = nullptr, *resume_ = nullptr, *bookmark_ = nullptr;
    PillButton *back_ = nullptr;  // top left; never where the page starts
    PillButton *more_text_ = nullptr, *retry_ = nullptr;
    WatchProgress *progress_ = nullptr;
    PillButton *loading_ = nullptr;  // stands where Play will be until the details arrive (issue #26)
    core::Signal::Subscription library_sub_;
    core::Signal::Subscription plugins_sub_;  // waiting for the provider's plugin to load
    bool waiting_plugins_ = false;
    wnk::ui::Row *group_row_ = nullptr, *range_row_ = nullptr;
    wnk::ui::CollectionView *episodes_ = nullptr;
    wnk::ui::Column *links_box_ = nullptr, *links_list_ = nullptr;
    wnk::ui::Label *links_status_ = nullptr;
    PillButton *links_again_ = nullptr;
    wnk::ui::Label *cast_title_ = nullptr, *more_title_ = nullptr;
    wnk::ui::CollectionView *cast_ = nullptr;  // ActorAdaptor: photo, name, role
    wnk::ui::Row *cast_names_ = nullptr;       // in its place when nobody has a photo
    bool cast_pending_ = false;                // photos are being looked for
    wnk::async::CancellationSource cast_cancel_;
    search::TitleLookup lookup_;
    float art_wait_ = 0;  // above 0: the artwork waits for TMDB
    wnk::ui::CollectionView *more_ = nullptr;
    wnk::async::Lifetime life_;
};

}  // namespace csweb::ui
