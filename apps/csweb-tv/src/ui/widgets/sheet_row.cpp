// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/sheet_row.hpp"

#include "ui/widgets/icons.hpp"

#include "wnk/ui/ui.hpp"

#include <algorithm>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr float kPadX = 32, kRadius = 30, kIcon = 40, kGrow = 5, kBox = 44;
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

SheetRow &SheetRow::add_tag(std::string text, wnk::render::Color colour) {
    tags_.push_back({std::move(text), colour});
    return *this;
}

SheetRow &SheetRow::set_progress(float p) {
    progress_ = std::clamp(p, 0.0f, 1.0f);
    return *this;
}

std::string SheetRow::accessible_text() const {
    if (!accessible_label.empty()) return accessible_label;
    const std::string t = detail_.empty() ? text() : text() + ", " + detail_;
    return box_ ? t + (checked_ ? ", on" : ", off") : t;
}

wnk::Size SheetRow::measure_content(Ui &, wnk::Size available) { return {available.w, detail_.empty() ? 92.0f : 116.0f}; }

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
    if (light_ == nullptr) return;
    // In a box the tick is on the box's colour: dark on yellow, white on the dark box of a focused row.
    const bool dark = box_ ? checked_ && !focused : focused, light = box_ ? checked_ && focused : !focused;
    if (dark_->visible() != dark) dark_->set_visible(dark);
    if (light_->visible() != light) light_->set_visible(light);
}

void SheetRow::draw(Ui &ui) {
    auto &r = ui.renderer();
    const wnk::Rect f = frame();
    const bool focused = ui.is_focused(this);
    const float g = grow_.value;
    r.fill_rect({f.x - g, f.y - g * 0.6f, f.w + g * 2, f.h + g * 1.2f}, ui.fade(focused ? theme::kFocusFill : theme::kSurface), kRadius);

    if (box_) {
        const wnk::Rect b{f.x + f.w - kPadX - kBox + 2, f.y + (f.h - kBox) * 0.5f, kBox, kBox};
        if (checked_) r.fill_rect(b, ui.fade(focused ? theme::kOnFocus : theme::kAccent), 12);
        else r.stroke_rect(b, ui.fade(focused ? theme::kOnFocusMuted : theme::kTrack), 4, 12);
    }
    float right = f.x + f.w - kPadX - (light_ != nullptr ? kIcon + 18 : 0);
    const wnk::render::TextStyle tag{ui.theme().bold, kTag, ui.fade(theme::kOnFocus)};
    for (auto it = tags_.rbegin(); it != tags_.rend(); ++it) {
        const float w = r.measure_text(tag, it->text) + 28, h = 48;
        r.fill_rect({right - w, f.y + (f.h - h) * 0.5f, w, h}, ui.fade(it->colour), 14);
        r.draw_text(tag, {right - w + 14, f.y + (f.h - r.line_height(tag)) * 0.5f + r.ascent(tag)}, it->text);
        right -= w + 10;
    }
    const float x = f.x + kPadX, room = right - x - 8;
    const theme::Color ink = !enabled() ? theme::kTrack : focused ? theme::kOnFocus : theme::kText;
    const wnk::render::TextStyle title{ui.theme().bold, kTitle, ui.fade(ink)};
    const wnk::render::TextStyle detail{ui.theme().regular, kDetail, ui.fade(focused ? theme::kOnFocusMuted : theme::kTextSecondary)};
    const float h = r.line_height(title) + (detail_.empty() ? 0 : r.line_height(detail));
    const float y = f.y + (f.h - h) * 0.5f - (progress_ > 0 ? 4 : 0);
    r.draw_text(title, {x, y + r.ascent(title)}, one_line(r, title, text(), room));
    if (!detail_.empty()) r.draw_text(detail, {x, y + r.line_height(title) + r.ascent(detail)}, one_line(r, detail, detail_, room));
    if (progress_ > 0) {
        const wnk::Rect bar{x, f.y + f.h - 13, f.w - kPadX * 2, 6};
        r.fill_rect(bar, ui.fade(theme::kTrack), 3);
        r.fill_rect({bar.x, bar.y, std::max(6.0f, bar.w * progress_), bar.h}, ui.fade(theme::kAccent), 3);
    }
}

}  // namespace csweb::ui
