// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/poster_card.hpp"

#include "ui/widgets/art.hpp"

#include <algorithm>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr float kTitleSize = theme::kLabel, kSubtitleSize = theme::kMicro;
constexpr float kBarGap = 14, kBarHeight = 10;
constexpr float kTextInset = 4;
constexpr float kRadius = 22;
// Focus: the picture grows this much on every side, then a gap and the ring, kPad in all.
constexpr float kGrow = 6, kGap = 4, kRing = PosterCard::kPad - kGrow - kGap;
}  // namespace

PosterCard::PosterCard(std::string title, std::string image_url, std::string subtitle, float aspect) : aspect_(aspect) {
    set_focusable(true);
    set_focus_ring(false);
    grow_.rate = 20;
    image_ = &add<ImageView>(std::move(image_url));
    title_ = &add<Label>(std::move(title));
    title_->set_bold(true).set_font_size(kTitleSize);
    subtitle_ = &add<Label>(std::move(subtitle));
    subtitle_->set_font_size(kSubtitleSize).set_color(theme::kTextSecondary);
}

PosterCard &PosterCard::set_progress(float p) {
    progress_ = p < 0 ? -1 : std::clamp(p, 0.0f, 1.0f);
    invalidate();
    return *this;
}

PosterCard &PosterCard::set_seen(float p) {
    seen_ = p;
    return *this;
}

PosterCard &PosterCard::set_person() {
    person_ = true;
    title_->set_text_align(Align::Center);
    subtitle_->set_text_align(Align::Center);
    return *this;
}

std::string PosterCard::accessible_text() const {
    if (!accessible_label.empty()) return accessible_label;
    return subtitle_->text().empty() ? title_->text() : title_->text() + ", " + subtitle_->text();
}

wnk::Size PosterCard::measure_content(Ui &, wnk::Size available) {
    return cell(available.w - kPad * 2, (available.w - kPad * 2) * aspect_, progress_ >= 0);
}

void PosterCard::layout_content(Ui &ui, const wnk::Rect &c) {
    const float w = c.w - kPad * 2;
    float y = c.y + kPad;
    picture_ = {c.x + kPad, y, w, w * aspect_};
    place_picture(ui);
    y += w * aspect_ + kBarGap;
    if (progress_ >= 0) y += kBarHeight + kBarGap - 4;
    const float x = c.x + kPad + kTextInset, tw = w - kTextInset * 2;
    const float th = title_->measure(ui, {tw, 1000}).h;
    title_->layout(ui, {x, y, tw, th});
    subtitle_->layout(ui, {x, y + th, tw, subtitle_->measure(ui, {tw, 1000}).h});
}

void PosterCard::place_picture(Ui &ui) {
    const float g = lit() * kGrow;
    image_->layout(ui, {picture_.x - g, picture_.y - g, picture_.w + g * 2, picture_.h + g * 2});
    title_->set_translation({0, g});  // out of the ring's way
    subtitle_->set_translation({0, g});
}

void PosterCard::update(Ui &ui, float dt) {
    View::update(ui, dt);
    grow_.target = ui.is_focused(this) ? kPad : 0;
    if (grow_.settled()) return;
    grow_.step(dt);
    place_picture(ui);
}

void PosterCard::draw_over(Ui &ui) {
    const wnk::Rect p = image_->frame();
    if (image_->url().empty() && !title_->text().empty()) {
        // No picture (an actor, a plugin without posters): the first letter on one of the app's colours.
        unsigned sum = 0;
        for (unsigned char c : title_->text()) sum += c;
        auto &r = ui.renderer();
        r.fill_rect(p, ui.fade(person_ ? theme::kSurface : theme::avatar_colour(static_cast<int>(sum % 6))));
        size_t n = 1;
        while (n < title_->text().size() && (static_cast<unsigned char>(title_->text()[n]) & 0xC0) == 0x80) n++;
        const std::string letter = title_->text().substr(0, n);
        const wnk::render::TextStyle s{ui.theme().bold, p.w * (person_ ? 0.34f : 0.45f), ui.fade(person_ ? theme::kTextSecondary.with_alpha(0.6f) : theme::kOnFocus)};
        r.draw_text(s, {p.x + (p.w - r.measure_text(s, letter)) * 0.5f, p.y + (p.h - r.line_height(s)) * 0.5f + r.ascent(s)}, letter);
    }
    const float radius = person_ ? p.w * 0.5f : kRadius;
    round_corners(ui, p, radius, theme::kBackground);
    if (grow_.value > 0) {
        const float out = kGap + kRing;
        ui.renderer().stroke_rect({p.x - out, p.y - out, p.w + out * 2, p.h + out * 2}, ui.fade(theme::kFocusFill.with_alpha(lit())), kRing, radius + out);
    }
    if (seen_ >= 0) {
        const wnk::Rect b{p.x + 18, p.y + p.h - 26, p.w - 36, kBarHeight};
        ui.renderer().fill_rect(b, ui.fade(theme::kScrim.with_alpha(0.72f)), kBarHeight / 2);
        ui.renderer().fill_rect({b.x, b.y, std::max(kBarHeight, b.w * std::min(seen_, 1.0f)), b.h}, ui.fade(theme::kAccent), kBarHeight / 2);
    }
    if (progress_ < 0) return;
    const wnk::Rect bar{p.x + kTextInset, p.y + p.h + kBarGap, p.w - kTextInset * 2, kBarHeight};
    ui.renderer().fill_rect(bar, ui.fade(theme::kTrack), kBarHeight / 2);
    ui.renderer().fill_rect({bar.x, bar.y, std::max(kBarHeight, bar.w * progress_), bar.h}, ui.fade(theme::kAccent), kBarHeight / 2);
}

CollectionView &add_card_row(View &to, wnk::Size cell) {
    auto &row = to.add<CollectionView>(Axis::Horizontal, 1, cell, PosterCard::kSpacing);
    row.set_content_padding(Insets::all(PosterCard::kEdge));
    row.set_width(Dim::fill()).set_height(Dim::fixed(PosterCard::row_height(cell)));
    return row;
}

}  // namespace csweb::ui
