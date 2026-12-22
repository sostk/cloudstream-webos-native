// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/sheet_row.hpp"

#include "ui/widgets/icons.hpp"

#include "wnk/ui/ui.hpp"

#include <algorithm>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr float kPadX = 32, kRadius = 30, kIcon = 40, kGrow = 5, kBox = 44;
constexpr float kSwitchW = 88;
constexpr float kLead = 62;  // room of the sign before the name
constexpr float kTitle = 34, kDetail = 30, kTag = 28;

// `text` in one line of at most `room`, ending in an ellipsis when longer.
std::string one_line(wnk::render::Renderer &r, const wnk::render::TextStyle &s, const std::string &text, float room) {
    if (r.measure_text(s, text) <= room + 0.5f) return text;
    const auto lines = Label::wrap(r, s, text, std::max(room, 0.0f), 1);
    return lines.empty() ? std::string() : lines.front();
}
}  // namespace

SheetRow::SheetRow(std::string title, std::string detail, ClickHandler on_click)
    : Button(std::move(title), std::move(on_click)), detail_(std::move(detail)) {
    set_focus_ring(false);
    set_padding({});
    set_width(Dim::fill());
    grow_.rate = 22;
    knob_.rate = 22;
}

SheetRow &SheetRow::set_checked(bool on) {
    checked_ = on;
    return set_icon(on ? "check" : "");
}

SheetRow &SheetRow::set_box(bool on) {
    box_ = true;
    checked_ = on;
    if (light_ == nullptr) set_icon("check");
    return *this;
}

SheetRow &SheetRow::set_switch(bool on) {
    if (!switch_) knob_.snap(on ? 1 : 0);
    switch_ = true;
    checked_ = on;
    knob_.target = on ? 1 : 0;
    return *this;
}

SheetRow &SheetRow::set_detail_lines(int n) {
    detail_lines_ = std::max(1, n);
    invalidate();
    return *this;
}

SheetRow &SheetRow::set_icon(const std::string &name) {
    for (IconView **i : {&light_, &dark_}) {
        if (*i != nullptr) remove_child(*i);
        *i = nullptr;
    }
    if (!name.empty()) {
        light_ = &add<IconView>(icon_url(name));
        dark_ = &add<IconView>(icon_url(name, true));
        dark_->set_visible(false);
    }
    invalidate();
    return *this;
}

SheetRow &SheetRow::set_signs(std::string lead, std::string trail) {
    lead_ = std::move(lead);
    trail_ = std::move(trail);
    return *this;
}

SheetRow &SheetRow::add_tag(std::string text) {
    tags_.push_back(std::move(text));
    return *this;
}

SheetRow &SheetRow::set_progress(float p) {
    progress_ = std::clamp(p, 0.0f, 1.0f);
    return *this;
}

std::string SheetRow::accessible_text() const {
    if (!accessible_label.empty()) return accessible_label;
    const std::string t = detail_.empty() ? text() : text() + ", " + detail_;
    return box_ || switch_ ? t + (checked_ ? ", on" : ", off") : t;
}

float SheetRow::right_room() const { return switch_ ? kSwitchW + 18 : light_ != nullptr ? kIcon + 18 : 0; }

std::vector<std::string> SheetRow::wrapped_detail(Ui &ui, float width) const {
    const wnk::render::TextStyle s{ui.theme().regular, kDetail, theme::kText};
    const float room = width - kPadX * 2 - right_room() - (lead_.empty() ? 0 : kLead) - (trail_.empty() ? 0 : 60) - 8;
    return Label::wrap(ui.renderer(), s, detail_, std::max(room, 1.0f), detail_lines_);
}

wnk::Size SheetRow::measure_content(Ui &ui, wnk::Size available) {
    if (switch_ && text().empty()) return {kSwitchW + kPadX * 2, 76};
    if (detail_.empty()) return {available.w, 92};
    if (detail_lines_ == 1) return {available.w, 116};
    const wnk::render::TextStyle s{ui.theme().regular, kDetail, theme::kText};
    return {available.w, 116 + ui.renderer().line_height(s) * static_cast<float>(std::max<size_t>(1, wrapped_detail(ui, available.w).size()) - 1)};
}

void SheetRow::layout_content(Ui &ui, const wnk::Rect &c) {
    if (light_ == nullptr) return;
    const float icon = box_ ? kIcon - 10 : kIcon;
    const wnk::Rect at{c.x + c.w - kPadX - (kIcon + icon) * 0.5f, c.y + (c.h - icon) * 0.5f, icon, icon};
    light_->layout(ui, at);
    dark_->layout(ui, at);
}

void SheetRow::update(Ui &ui, float dt) {
    Button::update(ui, dt);
    const bool focused = ui.is_focused(this);
    grow_.target = focused ? kGrow : 0;
    grow_.step(dt);
    knob_.step(dt);
    if (light_ == nullptr) return;
    // In a box the tick is on the box's colour, blue or dark: always white.
    const bool dark = !box_ && focused, light = box_ ? checked_ : !focused;
    if (dark_->visible() != dark) dark_->set_visible(dark);
    if (light_->visible() != light) light_->set_visible(light);
}

void SheetRow::draw(Ui &ui) {
    auto &r = ui.renderer();
    const wnk::Rect f = frame();
    const bool focused = ui.is_focused(this);
    const float g = grow_.value;
    if (focused || !switch_ || !text().empty()) {
        r.fill_rect({f.x - g, f.y - g * 0.6f, f.w + g * 2, f.h + g * 1.2f}, ui.fade(focused ? theme::kFocusFill : theme::kSurface), kRadius);
    }
    if (switch_) {
        const float k = std::clamp(knob_.value, 0.0f, 1.0f);
        const theme::Color a = focused ? theme::kOnFocusMuted : theme::kTrack, b = theme::kAccent;
        const theme::Color track{a.r + (b.r - a.r) * k, a.g + (b.g - a.g) * k, a.b + (b.b - a.b) * k, 1};
        const wnk::Rect t{f.x + f.w - kPadX - kSwitchW, f.y + (f.h - 44) * 0.5f, kSwitchW, 44};
        r.fill_rect(t, ui.fade(enabled() ? track : track.with_alpha(0.4f)), 22);
        r.fill_rect({t.x + 4 + k * (t.w - 44), t.y + 4, 36, 36}, ui.fade(theme::kText.with_alpha(enabled() ? 1.0f : 0.4f)), 18);
        if (text().empty()) return;
    }

    if (box_) {
        const wnk::Rect b{f.x + f.w - kPadX - kBox + 2, f.y + (f.h - kBox) * 0.5f, kBox, kBox};
        if (checked_) r.fill_rect(b, ui.fade(focused ? theme::kOnFocus : theme::kAccent), 12);
        else r.stroke_rect(b, ui.fade(focused ? theme::kOnFocusMuted : theme::kTrack), 4, 12);
    }
    float right = f.x + f.w - kPadX - right_room();
    const wnk::render::TextStyle tag{ui.theme().bold, kTag, ui.fade(theme::kOnAccent)};
    for (auto it = tags_.rbegin(); it != tags_.rend(); ++it) {
        const float w = r.measure_text(tag, *it) + 28, h = 48;
        r.fill_rect({right - w, f.y + (f.h - h) * 0.5f, w, h}, ui.fade(theme::kAccent), 14);
        r.draw_text(tag, {right - w + 14, f.y + (f.h - r.line_height(tag)) * 0.5f + r.ascent(tag)}, *it);
        right -= w + 10;
    }
    const theme::Color ink = !enabled() ? theme::kTrack : focused ? theme::kOnFocus : theme::kText;
    const wnk::render::TextStyle sign{ui.theme().bold, kTitle, ui.fade(ink)};
    const float sign_y = f.y + (f.h - r.line_height(sign)) * 0.5f + r.ascent(sign);
    if (!trail_.empty()) {
        right -= r.measure_text(sign, trail_);
        r.draw_text(sign, {right, sign_y}, trail_);
        right -= 18;
    }
    if (!lead_.empty()) r.draw_text(sign, {f.x + kPadX, sign_y}, lead_);
    const float x = f.x + kPadX + (lead_.empty() ? 0 : kLead), room = right - x - 8;
    const wnk::render::TextStyle title{ui.theme().bold, kTitle, ui.fade(ink)};
    const wnk::render::TextStyle detail{ui.theme().regular, kDetail, ui.fade(focused ? theme::kOnFocusMuted : theme::kTextSecondary)};
    const auto lines = detail_.empty() || detail_lines_ == 1 ? std::vector<std::string>{} : wrapped_detail(ui, f.w);
    const float h = r.line_height(title) + (detail_.empty() ? 0 : r.line_height(detail) * static_cast<float>(std::max<size_t>(1, lines.size())));
    const float y = f.y + (f.h - h) * 0.5f - (progress_ > 0 ? 4 : 0);
    r.draw_text(title, {x, y + r.ascent(title)}, one_line(r, title, text(), room));
    float line = y + r.line_height(title) + r.ascent(detail);
    if (!detail_.empty() && lines.empty()) r.draw_text(detail, {x, line}, one_line(r, detail, detail_, room));
    for (const auto &l : lines) {
        r.draw_text(detail, {x, line}, l);
        line += r.line_height(detail);
    }
    if (progress_ > 0) {
        const wnk::Rect bar{x, f.y + f.h - 13, f.w - kPadX * 2, 6};
        r.fill_rect(bar, ui.fade(theme::kTrack), 3);
        r.fill_rect({bar.x, bar.y, std::max(6.0f, bar.w * progress_), bar.h}, ui.fade(theme::kAccent), 3);
    }
}

}  // namespace csweb::ui
