// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/seek_bar.hpp"

#include "ui/theme/theme.hpp"

#include "wnk/ui/ui.hpp"

#include <algorithm>

namespace csweb::ui {

using namespace wnk::ui;
using player::Scrub;

namespace {
constexpr float kHeight = 44;  // room for the knob
constexpr float kTrack = 8, kTrackLit = 14;
constexpr float kKnob = 20, kKnobLit = 38;
}  // namespace

SeekBar::SeekBar(SeekFn on_seek, ScrubFn on_scrub) : on_seek_(std::move(on_seek)), on_scrub_(std::move(on_scrub)) {
    set_focusable(true);
    set_focus_ring(false);
    accessible_label = "Seek bar";
}

SeekBar &SeekBar::set_times(int64_t position_us, int64_t duration_us) {
    position_us_ = position_us;
    duration_us_ = duration_us;
    return *this;
}

SeekBar &SeekBar::set_active(bool on) {
    active_ = on;
    return *this;
}

int64_t SeekBar::shown_position() const { return scrub_.active() ? scrub_.target_us() : position_us_; }

wnk::Size SeekBar::measure_content(Ui &, wnk::Size available) { return {available.w, kHeight}; }

void SeekBar::commit(Ui &ui, int64_t target) {
    if (target != Scrub::kNone && on_seek_) on_seek_(ui, target);
}

SeekBar &SeekBar::set_scrub_text(std::string text) {
    scrub_text_ = std::move(text);
    return *this;
}

void SeekBar::update(Ui &ui, float dt) {
    lit_.target = ui.is_focused(this) ? 100 : 0;  // Smoothed settles within 0.05: in percent
    if (!lit_.settled()) lit_.step(dt);
    if (scrub_.active()) commit(ui, scrub_.finish(static_cast<int64_t>(ui.now_ms())));
}

bool SeekBar::on_action(Ui &ui, const wnk::input::ActionEvent &e) {
    using wnk::input::Action;
    using wnk::input::Phase;
    if (!active_ || e.phase == Phase::Release) return false;
    if (e.action == Action::Left || e.action == Action::Right) {
        if (!scrub_.step(e.action == Action::Right ? 1 : -1, position_us_, duration_us_, static_cast<int64_t>(ui.now_ms()))) {
            return false;  // live: the arrows move focus as elsewhere
        }
        if (on_scrub_) on_scrub_(ui);
        return true;
    }
    if (e.action == Action::Confirm && scrub_.active()) {
        commit(ui, scrub_.finish(static_cast<int64_t>(ui.now_ms()), /*now=*/true));
        return true;
    }
    return false;
}

void SeekBar::on_focus_changed(Ui &ui, bool focused) {
    if (!focused && scrub_.active()) commit(ui, scrub_.finish(static_cast<int64_t>(ui.now_ms()), /*now=*/true));
}

void SeekBar::draw(Ui &ui) {
    auto &r = ui.renderer();
    const wnk::Rect f = frame();
    const float lit = lit_.value / 100, h = kTrack + (kTrackLit - kTrack) * lit, knob = kKnob + (kKnobLit - kKnob) * lit;
    const wnk::Rect track{f.x, f.y + (f.h - h) * 0.5f, f.w, h};
    r.fill_rect(track, ui.fade(theme::kText.with_alpha(0.3f)), h * 0.5f);
    const int64_t at = shown_position();
    if (duration_us_ <= 0 || at == Scrub::kNone) return;  // live: no place in it
    const float frac = std::clamp(static_cast<float>(static_cast<double>(at) / static_cast<double>(duration_us_)), 0.0f, 1.0f);
    const float cx = track.x + track.w * frac;
    if (frac > 0) r.fill_rect({track.x, track.y, std::max(h, track.w * frac), h}, ui.fade(theme::kAccent), h * 0.5f);
    r.fill_rect({cx - knob * 0.5f, f.y + (f.h - knob) * 0.5f, knob, knob}, ui.fade(theme::kFocusFill), knob * 0.5f);
    if (!scrub_.active() || scrub_text_.empty()) return;
    const wnk::render::TextStyle s{ui.theme().bold, 40, ui.fade(theme::kOnFocus)};
    const float w = r.measure_text(s, scrub_text_) + 48, th = r.line_height(s) + 16;
    const float x = std::clamp(cx - w * 0.5f, f.x, std::max(f.x, f.x + f.w - w)), y = f.y - th - 12;
    r.fill_rect({x, y, w, th}, ui.fade(theme::kFocusFill), th * 0.5f);
    r.draw_text(s, {x + 24, y + 8 + r.ascent(s)}, scrub_text_);
}

}  // namespace csweb::ui
