// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/pill_button.hpp"

#include "ui/theme/theme.hpp"
#include "ui/widgets/icons.hpp"

#include <algorithm>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr float kGrow = 6;  // a focused button reaches this far outside its frame
float corner(float height) { return std::min(44.0f, height * 0.5f); }
}  // namespace

PillButton::PillButton(std::string text, std::string icon, Style style, ClickHandler on_click, float height)
    : Button(std::move(text), std::move(on_click)), style_(style), height_(height), fill_(theme::kSurfaceRaised) {
    grow_.rate = 22;
    set_focus_ring(false);
    set_padding({});  // the pill's own insets are part of its measured size (Button pads otherwise)
    set_icon(std::move(icon));
    if (this->text().empty() && accessible_label.empty()) accessible_label = icon_;
}

PillButton &PillButton::set_selected(bool on) {
    selected_ = on;
    return *this;
}

PillButton &PillButton::set_fill(wnk::render::Color c) {
    fill_ = c;
    return *this;
}

PillButton &PillButton::set_suffix(std::string suffix) {
    suffix_ = std::move(suffix);
    invalidate();
    return *this;
}

PillButton &PillButton::set_icon(std::string icon) {
    if (icon == icon_ && (icon_.empty() || icon_light_)) return *this;  // callers may set it every frame
    icon_ = std::move(icon);
    if (icon_light_) remove_child(icon_light_);
    if (icon_dark_) remove_child(icon_dark_);
    icon_light_ = icon_dark_ = nullptr;
    shown_dark_ = false;  // new views start light: update() picks the variant again
    if (!icon_.empty()) {
        icon_light_ = &add<IconView>(icon_url(icon_));
        icon_dark_ = &add<IconView>(icon_url(icon_, true));
        icon_dark_->set_visible(false);
    }
    invalidate();
    return *this;
}

float PillButton::text_size() const { return height_ >= 84 ? 34 : height_ >= 64 ? theme::kLabel : theme::kCaption; }

PillButton &PillButton::set_max_width(float w) {
    max_width_ = w;
    invalidate();
    return *this;
}

wnk::Size PillButton::measure_content(Ui &ui, wnk::Size available) {
    if (max_width_ > 0) available.w = std::min(available.w, max_width_);
    const float icon = icon_.empty() ? 0 : height_ * 0.42f;
    if (text().empty()) return {height_, height_};
    const wnk::render::TextStyle s{ui.theme().bold, text_size(), theme::kText};
    const float pad = height_ * 0.47f;
    const float gap = icon > 0 ? 12 : 0;
    const float natural = pad * 2 + icon + gap + ui.renderer().measure_text(s, text() + suffix_);
    // No wider than the room given (a dialog's content width); draw() ends the text in an ellipsis.
    // A width under two heights is a measuring pass without room, not a limit.
    const bool limited = available.w >= height_ * 2 && natural > available.w;
    return {limited ? available.w : natural, height_};
}

void PillButton::layout_content(Ui &ui, const wnk::Rect &content) {
    if (icon_.empty()) return;
    const float icon = height_ * 0.42f;
    float x;
    if (text().empty()) {
        x = content.x + (content.w - icon) * 0.5f;
    } else {
        x = content.x + height_ * 0.47f;
    }
    const wnk::Rect r{x, content.y + (content.h - icon) * 0.5f, icon, icon};
    icon_light_->layout(ui, r);
    icon_dark_->layout(ui, r);
}

void PillButton::update(Ui &ui, float dt) {
    Button::update(ui, dt);
    const bool focused = ui.is_focused(this);
    const bool dark = focused;
    grow_.target = focused ? kGrow : 0;
    grow_.step(dt);
    if (icon_light_ && dark != shown_dark_) {
        shown_dark_ = dark;
        icon_light_->set_visible(!dark);
        icon_dark_->set_visible(dark);
    }
}

void PillButton::draw(Ui &ui) {
    auto &r = ui.renderer();
    const wnk::Rect f = frame();
    const bool focused = ui.is_focused(this);
    const float g = grow_.value;
    const wnk::Rect box{f.x - g, f.y - g * 0.6f, f.w + g * 2, f.h + g * 1.2f};
    const float radius = corner(f.h);
    if (focused) {
        r.fill_rect(box, ui.fade(theme::kFocusFill), radius + g * 0.5f);
    } else {
        if (style_ != Style::Ghost || selected_) r.fill_rect(box, ui.fade(fill_), radius);
        if (selected_ && style_ != Style::Ghost) r.stroke_rect(f, ui.fade(theme::kAccent), 4, radius);
    }
    if (text().empty()) return;
    const bool dark = focused;
    const wnk::render::TextStyle s{ui.theme().bold, text_size(),
                                   ui.fade(!enabled() ? theme::kTextMuted : dark ? theme::kOnFocus : theme::kText)};
    const float icon = icon_.empty() ? 0 : height_ * 0.42f + 12;
    const float lh = r.line_height(s);
    const float pad = height_ * 0.47f;
    const float suffix_w = suffix_.empty() ? 0 : r.measure_text(s, suffix_);
    const float room = f.w - pad * 2 - icon - suffix_w;
    std::string shown = text();
    if (r.measure_text(s, shown) > room + 4) {  // text measured to fit is not cut by rounding (the padding takes it)
        const auto lines = Label::wrap(r, s, shown, std::max(room, 0.0f), 1);
        shown = lines.empty() ? std::string() : lines.front();
    }
    const float baseline = f.y + (f.h - lh) * 0.5f + r.ascent(s);
    const float x = f.x + pad + icon;
    const float advance = r.draw_text(s, {x, baseline}, shown);
    if (!suffix_.empty()) r.draw_text(s, {x + advance, baseline}, suffix_);
}

}  // namespace csweb::ui
