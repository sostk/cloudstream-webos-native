// SPDX-License-Identifier: GPL-3.0-or-later
//
// The player (designs 05 and 06), behaving like CloudStream's GeneratorPlayer:
//   - it asks the provider for the links of what was chosen (loadLinks) and shows them arriving,
//     with "Skip loading (n)" once one is usable;
//   - when loading ends (or the viewer skips, or a link reaches AUTO_SKIP_PRIORITY) it plays the best
//     link (player/link_priority.hpp);
//   - a link that fails is marked and the next one is tried (nextMirror); none left: "No links found";
//   - Sources, Subtitles (the plugin's subtitle files and the stream's own tracks) and Audio are
//     chosen from the controls;
//   - it starts where the viewer stopped (getPos), saves the position as it plays
//     (setViewPosAndResume), and plays the next episode when one ends (autoplay_next_key);
//   - subtitles in the chosen language turn on by themselves (autoSelectSubtitles), can be delayed
//     or advanced (subtitle offset), and use the size and style from Settings;
//   - Left/Right seek by the times set for controls shown and hidden (FullScreenPlayer);
//   - Episodes lists the episodes this one is among, the current one focused (showEpisodesOverlay).
// Playback is the kit's: PlaybackController with the TV's decoder under a transparent UI.
#pragma once

#include "app/router.hpp"
#include "player/link_priority.hpp"
#include "player/media_factory.hpp"
#include "player/subtitle_file.hpp"
#include "player/video_fit.hpp"
#include "settings/proxy_rules.hpp"
#include "runtime/runtime_types.hpp"
#include "ui/widgets/quality_badge.hpp"

#include "wnk/app/wake_lock.hpp"
#include "wnk/media/controller.hpp"
#include "wnk/media/subtitle_view.hpp"
#include "wnk/ui/anim.hpp"
#include "wnk/ui/navigation.hpp"

#include <memory>
#include <set>
#include <string>
#include <vector>

namespace csweb::ui {

class PillButton;
class SeekBar;

class PlayerScreen : public wnk::ui::Screen {
 public:
    PlayerScreen(app::Services &s, app::PlayTarget target);
    ~PlayerScreen() override;

    void on_show(wnk::ui::Ui &ui) override;
    void on_hide(wnk::ui::Ui &ui) override;
    bool on_back(wnk::ui::Ui &ui) override;

    // The app went to the background / came back (Application::on_lifecycle).
    void pause_for_background();
    void return_from_background();

 protected:
    bool on_action(wnk::ui::Ui &ui, const wnk::input::ActionEvent &e) override;
    void update(wnk::ui::Ui &ui, float dt) override;

 private:
    void begin();  // with the links it was given, or by loading them
    void search_changed(bool tell = true);  // tell: of an error, if it ended with one
    void links_changed();
    void start_best(wnk::ui::Ui &ui);
    void play_link(wnk::ui::Ui &ui, size_t index);
    // Opens `link` (links_[current_], or a torrent link turned into its local stream) in the player.
    void start_link(wnk::ui::Ui &ui, const runtime::Link &link);
    // A torrent or magnet link: through the torrent server first (Torrent.kt transformLink).
    void begin_torrent(wnk::ui::Ui &ui, size_t index);
    // Settings → Network → Proxies: this provider's rule (Off for a local torrent stream).
    settings::ProxyRule proxy_rule(const runtime::Link &link) const;
    // Opens `link` in a new player, through `proxy` when not empty: a free one of `country`, or the
    // user's own when `country` is empty.
    void open_link(wnk::ui::Ui &ui, const runtime::Link &link, const std::string &proxy, const std::string &country);
    void poll_torrent(wnk::ui::Ui &ui);  // the torrent's seeds, peers and speed on the control bar
    void next_mirror(wnk::ui::Ui &ui);
    void no_links(const std::string &why, bool link_hints = true);
    void stop_playback();
    void show_controls();
    void update_controls(bool visible, float dt);  // fades and slides them
    std::string info_text(bool live) const;         // episode, source, when it ends
    void open_sources(wnk::ui::Ui &ui);
    void open_subtitles(wnk::ui::Ui &ui);
    // CloudStream's Tracks dialog (player_select_tracks): the stream's video qualities, then its audio.
    void open_tracks(wnk::ui::Ui &ui);
    void next_resize(wnk::ui::Ui &ui);  // CloudStream's resize button: Fit, Stretch, Zoom
    void place_video();                 // the video's area for the mode and the picture's shape
    // Plays the current link again with `q` (automatic when empty), where it was.
    void set_quality(wnk::ui::Ui &ui, player::PinnedQuality q);
    void select_external_subtitle(wnk::ui::Ui &ui, size_t index, bool by_itself = false);
    void auto_select_subtitles();
    void open_subtitle_delay(wnk::ui::Ui &ui);
    int64_t seek_us(bool controls_hidden) const;
    void save_position();
    void play_next(wnk::ui::Ui &ui);
    // After an episode, with autoplay on: the next one's name and a countdown, Play now or Cancel.
    void show_up_next(wnk::ui::Ui &ui);
    void hide_up_next(wnk::ui::Ui &ui);
    void update_up_next(wnk::ui::Ui &ui);  // last in update(): may replace this screen
    void play_episode(wnk::ui::Ui &ui, size_t index);
    void open_episodes(wnk::ui::Ui &ui);
    std::string link_source(const runtime::Link &l) const;
    void populate_quality_badges(const runtime::Link &link, const wnk::media::PlaybackSnapshot *snap = nullptr);

    app::Services &s_;
    app::PlayTarget target_;
    std::vector<runtime::Link> links_;
    std::vector<runtime::Subtitle> subtitles_;
    std::set<size_t> errored_;
    std::shared_ptr<runtime::LinkSearch> search_;
    core::Signal::Subscription search_sub_;
    size_t taken_ = 0, subtitles_taken_ = 0;  // how much of what it found is in links_ and subtitles_
    bool begun_ = false;
    bool loading_ = true;
    bool started_ = false;   // a link was chosen (GeneratorPlayer.isPlayerActive)
    size_t current_ = SIZE_MAX;
    std::string load_error_;

    std::unique_ptr<wnk::media::PlaybackController> controller_;
    std::vector<wnk::media::TrackInfo> tracks_;
    std::vector<wnk::media::VideoVariant> variants_;  // the adaptive stream's qualities
    player::PinnedQuality quality_;                     // picked in Tracks; reset for another link
    int64_t reopen_at_us_ = wnk::media::kNoTime;        // where to continue after a quality change
    int external_sub_ = -1;  // index into subtitles_ when a plugin subtitle file is shown
    std::vector<std::shared_ptr<const wnk::media::SubtitleCue>> external_cues_;
    int64_t sub_delay_us_ = 0;     // positive: subtitles later
    bool subs_auto_done_ = false;  // auto-select ran (once per player)
    int64_t position_us_ = wnk::media::kNoTime;
    bool resume_on_return_ = false;
    bool next_pending_ = false;  // the playing link failed: try the next one
    bool retry_pending_ = false;  // the link failed through a proxy: again through the next proxy
    static constexpr int kMaxProxyRetries = 4;
    std::string proxy_in_use_;   // the playing link's proxy ("" direct)
    std::string proxy_country_;  // its country for a free proxy, "" for the user's own
    size_t proxy_retry_index_ = static_cast<size_t>(-1);
    int proxy_retries_ = 0;
    wnk::async::CancellationSource proxy_cancel_;  // a proxy being found
    bool held_pending_ = false;  // the decoder is still held by an earlier player: stop trying links
    bool ended_pending_ = false;  // the episode ended: play the next one
    bool resumed_ = false;        // the saved position was applied
    player::Resize resize_ = player::Resize::Fit;
    double video_aspect_ = 0;  // the playing picture's width over height, 0 until it is known
    double last_save_ms_ = 0;
    int64_t duration_us_ = wnk::media::kNoTime;
    PillButton *next_ = nullptr;
    wnk::app::WakeLock screen_on_;

    // Loading overlay
    wnk::ui::View *loading_view_ = nullptr;
    wnk::ui::Label *loading_text_ = nullptr;
    PillButton *skip_ = nullptr;
    wnk::ui::Spinner *loading_spinner_ = nullptr;
    // Controls
    wnk::media::SubtitleView *subs_view_ = nullptr;
    wnk::ui::View *bar_ = nullptr;         // all the controls, on their shade
    wnk::ui::Column *top_ = nullptr, *bottom_ = nullptr;
    bool controls_shown_ = true;
    static constexpr float kToastAboveTimeline = 110;  // a toast's height and a gap
    wnk::ui::Smoothed controls_in_;        // 0..100, on their way in or out
    wnk::ui::Label *duration_ = nullptr;
    wnk::ui::Column *up_next_ = nullptr;
    wnk::ui::Label *up_next_text_ = nullptr;
    double up_next_at_ms_ = 0;
    bool remove_up_next_ = false;
    wnk::ui::Label *title_ = nullptr, *info_ = nullptr, *time_ = nullptr;
    std::string source_;
    SeekBar *progress_ = nullptr;
    PillButton *pause_ = nullptr;
    wnk::ui::Spinner *spinner_ = nullptr;
    double last_input_ms_ = 0;
    bool was_playing_ = false;               // the previous frame's state was Playing
    wnk::ui::Row *buttons_row_ = nullptr;     // the bar's bottom row: Down there hides the bar

    // The quality tags, top right: at the start of the video and with the controls
    wnk::ui::Row *starter_hud_ = nullptr;
    wnk::ui::Row *starter_badge_row_ = nullptr;
    double playback_start_ms_ = 0;
    player::VideoQualityInfo detected_quality_;
    wnk::async::Lifetime life_;
    wnk::async::CancellationSource torrent_cancel_;  // the torrent being started, if any
    // The torrent playing (its hash; empty for other links), polled for the control bar's seeds,
    // peers and speed.
    std::string torrent_hash_;
    wnk::ui::Label *torrent_info_ = nullptr;
    double torrent_polled_ms_ = 0;
    bool torrent_polling_ = false;
};

}  // namespace csweb::ui
