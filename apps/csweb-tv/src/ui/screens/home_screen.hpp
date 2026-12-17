// SPDX-License-Identifier: GPL-3.0-or-later
//
// Home (design 01), behaving like CloudStream's HomeFragment/HomeViewModel:
//   - one provider at a time, the one the viewer chose ("home_api_used"); none until one is chosen;
//     Random picks one and stores it;
//   - every main page section of that provider is requested (APIRepository.getMainPage): all at once,
//     or one after another with the provider's delay when it sets sequentialMainPage;
//   - each section is a row; the hero shows an item picked from the shuffled, de-duplicated items,
//     with its full details loaded (CloudStream's preview: backdrop, plot);
//   - the hero's place is always there: while the source loads, the title watched last (Resume), or
//     pulsing shapes when there is none; then the source's featured title, or a message (no plugins, no source, a source that failed) with what to do;
//   - the rows and featured title the source had last time are shown meanwhile (library/home_pages), and
//     each is replaced where it stands when the source answers;
//   - above the provider's rows, Continue watching (HomeViewModel.getResumeWatching): the shows with
//     an episode to resume, most recent first; choosing one opens it and resumes.
#pragma once

#include "search/title_lookup.hpp"
#include "ui/widgets/side_menu.hpp"
#include "app/router.hpp"
#include "runtime/runtime_types.hpp"

#include "wnk/ui/collection.hpp"
#include "wnk/ui/navigation.hpp"

#include <deque>
#include <optional>
#include <random>
#include <string>
#include <utility>
#include <vector>

namespace csweb::ui {

class TopScroll;

class HeroArt;
class WatchProgress;
class PillButton;
class Skeleton;

class HomeScreen : public MenuScreen {
 public:
    explicit HomeScreen(app::Services &s);
    ~HomeScreen() override;
    void on_show(wnk::ui::Ui &ui) override;

 protected:
    void focus_page(wnk::ui::Ui &ui) override { focus_start(ui); }
    void update(wnk::ui::Ui &ui, float dt) override;
    bool on_action(wnk::ui::Ui &ui, const wnk::input::ActionEvent &e) override;

 private:
    struct Row {
        std::string name;
        bool horizontal = false;
        bool kept = false;  // from last time: the source has not sent it yet
        int order = 0;      // the source's own order, for keeping the page
        std::vector<runtime::SearchResult> items;
        wnk::ui::Label *title = nullptr;
        wnk::ui::CollectionView *rail = nullptr;
    };
    struct PendingSection {
        int index;
        double not_before_ms;
    };

    void refresh(wnk::ui::Ui &ui);           // providers changed: (re)load if the shown provider changed
    std::string chosen_provider() const;
    std::string random_provider() const;
    void load(wnk::ui::Ui &ui, const std::string &provider);
    void request_section(wnk::ui::Ui &ui, int index);
    Row &row_for(const std::string &name, bool horizontal);
    void drop_row(size_t i);
    // The page the source had last time, under the hero; false when there is none (any more).
    bool show_kept_page();
    void show_kept_hero();
    void focus_start(wnk::ui::Ui &ui);  // Resume, or whatever the hero offers
    void finish_page();  // the source has answered everything: kept rows it did not send go
    void keep_page();
    // The source whose rows are shown: chosen but not loaded yet, or provider_.
    const std::string &rows_source() const { return provider_.empty() ? loading_for_ : provider_; }
    void rebuild_row(Row &row);
    void pick_hero();
    void show_hero(const runtime::Details &d);
    void open_provider_picker(wnk::ui::Ui &ui);
    enum class Phase { Loading, Message, Ready };
    enum class StateAction { None, Extensions, ChooseSource, Retry };  // Retry comes with Choose a source
    std::string wanted_provider() const;  // the stored choice, loaded or not; "" for none
    void clear_page();                    // the source's rows and featured title go
    void show_loading();
    void show_message(const std::string &text, StateAction action);
    void state_text(const std::string &text, StateAction action);
    void retry(wnk::ui::Ui &ui);
    // The title watched last (live events aside) in the hero, from what the library knows of it. At start it stays when the
    // source is ready, until Another pick or the next visit; after choosing a source, until that has one.
    void show_resume_hero();
    bool can_resume() const { return library::first_resumable(resume_) < resume_.size(); }
    void open_resume(wnk::ui::Ui &ui, size_t i);
    void show_item_as_hero(const runtime::SearchResult &item);  // when its details do not come
    // The first and last button in the hero's place; null when there is none.
    std::pair<wnk::ui::View *, wnk::ui::View *> hero_buttons() const;
    void cancel_requests();
    void rebuild_resume();
    // "Because you watched …" (issue #37): the most recent Continue watching show's recommendations
    // (its LoadResponse.recommendations, from its own provider), loaded once per show.
    void update_because();

    app::Services &s_;
    std::string provider_;  // shown provider name ("" when none)
    std::vector<std::unique_ptr<Row>> rows_;
    std::deque<PendingSection> pending_;
    std::vector<runtime::RuntimeClient::RequestId> requests_;
    std::vector<std::string> hero_seen_;
    bool hero_set_ = false;
    bool fresh_ = false;        // the source has sent rows (rows_ may hold kept ones before that)
    bool page_done_ = false;    // and has answered every request
    bool held_ = false;         // the selection was in what clear_page() took away
    bool kept_hero_ = false;    // the featured title is last time's
    std::string loading_for_;   // the source show_loading() was about
    std::optional<library::HomePage::Hero> kept_, page_hero_;  // last time's, and this time's
    Phase phase_ = Phase::Message;
    float waited_ = 0;        // seconds in this stage of loading
    bool resume_hero_ = false, keep_resume_ = true;
    bool used_ = false;       // a key was pressed here: the next visit is a new one
    std::string site_check_;  // what to say while this source's site asks for a check
    bool failed_ = false;     // a section of this source ended in an error
    float hero_in_ = 0;       // 0..1, the featured title fading in
    runtime::SearchResult hero_asked_;  // whose details are on their way
    Skeleton *hero_skeleton_ = nullptr, *rows_skeleton_ = nullptr;
    wnk::ui::Label *rows_loading_ = nullptr;  // "Loading <source>…", where its first row's title goes
    mutable std::mt19937 rng_{std::random_device{}()};

    wnk::ui::View *banner_ = nullptr;  // the featured title: artwork with hero_ over it
    HeroArt *art_ = nullptr;
    // The featured title's artwork: TMDB's backdrop, or after a moment what is given here.
    void show_art(const std::string &name, int year, const std::string &type, bool series, std::string background, std::string poster);
    void clear_art();
    search::TitleLookup lookup_;
    std::string art_for_, art_found_;      // the title last asked about, and its backdrop
    std::string art_own_, art_poster_;     // the source's pictures of it
    float art_wait_ = 0;                   // above 0: waiting for TMDB

    bool shown_ = false;
    double requested_ms_ = 0;      // when the current source's rows were asked for
    bool first_row_logged_ = false;
    void focus_source(wnk::ui::Ui &ui);  // the source button, with the page at its top
    TopScroll *scroll_ = nullptr;
    wnk::ui::Row *corner_ = nullptr;  // clock and source button: stay while the page scrolls under them
    PillButton *provider_button_ = nullptr;
    wnk::ui::Label *clock_ = nullptr;
    wnk::ui::Column *content_ = nullptr;
    wnk::ui::Column *hero_ = nullptr;
    wnk::ui::Label *hero_title_ = nullptr, *hero_meta_ = nullptr;
    WatchProgress *hero_progress_ = nullptr;  // how far the title to resume has been watched
    PillButton *hero_play_ = nullptr, *hero_info_ = nullptr;
    runtime::SearchResult hero_item_;
    wnk::ui::Column *state_ = nullptr;
    wnk::ui::Label *state_text_ = nullptr;
    PillButton *state_button_ = nullptr, *state_choose_ = nullptr;
    StateAction state_action_ = StateAction::None;
    wnk::ui::Column *rows_box_ = nullptr;
    wnk::ui::Row *resume_title_ = nullptr;  // the title and CloudStream's Clear history button
    wnk::ui::CollectionView *resume_rail_ = nullptr;
    wnk::ui::Label *because_title_ = nullptr;
    wnk::ui::CollectionView *because_rail_ = nullptr;
    std::vector<runtime::SearchResult> because_items_;
    std::string because_provider_, because_key_;  // the show they came from (provider + url)
    bool because_loading_ = false;
    std::vector<library::Resume> resume_;
    core::Signal::Subscription library_sub_;
    core::Signal::Subscription profile_sub_;  // another profile: its home source
    core::Signal::Subscription plugins_sub_, pages_sub_;
    double last_clock_ms_ = -1e9;
    wnk::async::Lifetime life_;  // destroyed first: late runtime answers find the screen gone
};

}  // namespace csweb::ui
