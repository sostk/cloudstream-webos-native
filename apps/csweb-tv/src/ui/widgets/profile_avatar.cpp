// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/profile_avatar.hpp"

#include "ui/theme/theme.hpp"
#include "ui/widgets/art.hpp"
#include "ui/widgets/icons.hpp"

#include <algorithm>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr float kNameGap = 26;
constexpr float kMark = 10;  // the line under the profile in use, and the space above it

std::string shown_name(wnk::render::Renderer &r, const wnk::render::TextStyle &s, const std::string &name, float room) {
    if (r.measure_text(s, name) <= room) return name;
    const auto lines = Label::wrap(r, s, name, std::max(room, 0.0f), 1);
    return lines.empty() ? std::string() : lines.front();
}
}  // namespace

float ProfileAvatar::fitting(size_t count, float gap, float room) {
    const float n = static_cast<float>(std::max<size_t>(count, 1));
    return std::clamp((room - gap * (n - 1)) / n - kPad * 2, 90.0f, kSize);
}

ProfileAvatar::ProfileAvatar(std::string name, std::string initials, int colour, ClickHandler on_click, float size)
    : name_(std::move(name)), initials_(std::move(initials)), colour_(colour), on_click_(std::move(on_click)), size_(size) {
    set_focusable(true);
    set_focus_ring(false);
    grow_.rate = 20;
}

ProfileAvatar &ProfileAvatar::set_badge(Badge b) {
    if (b == badge_) return *this;
    badge_ = b;
    if (badge_icon_ != nullptr) remove_child(badge_icon_);
    badge_icon_ = b == Badge::None ? nullptr : &add<IconView>(icon_url(b == Badge::Lock ? "lock" : "edit"));
    invalidate();
    return *this;
}

ProfileAvatar &ProfileAvatar::set_current(bool on) {
    current_ = on;
    return *this;
}

ProfileAvatar &ProfileAvatar::set_name(std::string name) {
    name_ = std::move(name);
    return *this;
}

std::string ProfileAvatar::accessible_text() const {
    std::string t = name_;
    if (badge_ == Badge::Lock) t += ", locked";
    return t;
}

float ProfileAvatar::name_size() const { return size_ > 200 ? 38 : 28; }

wnk::Size ProfileAvatar::measure_content(Ui &, wnk::Size) {
    return {size_ + kPad * 2, size_ + kPad * 2 + (name_.empty() ? 0 : kNameGap + name_size() * 1.3f + kMark)};
}

bool ProfileAvatar::on_action(Ui &ui, const wnk::input::ActionEvent &e) {
    if (e.action != wnk::input::Action::Confirm || !on_click_) return false;
    if (e.phase == wnk::input::Phase::Press) on_click_(ui);
    return true;
}

void ProfileAvatar::update(Ui &ui, float dt) {
    View::update(ui, dt);
    grow_.target = ui.is_focused(this) ? 1 : 0;
    grow_.step(dt);
}

void ProfileAvatar::layout_content(Ui &ui, const wnk::Rect &c) {
    if (badge_icon_ == nullptr) return;
    // After the name, the two centred together (as draw() places the name).
    const float b = name_size() * 0.8f;
    const wnk::render::TextStyle ns{ui.theme().bold, name_size(), theme::kText};
    const float nw = std::min(ui.renderer().measure_text(ns, name_), size_ - b - 10);
    const float x = c.x + (c.w + nw + 10 - b) * 0.5f, y = c.y + kPad + size_ + kNameGap + (name_size() * 1.25f - b) * 0.5f;
    badge_icon_->layout(ui, {x, y, b, b});
}

void ProfileAvatar::draw(Ui &ui) {
    auto &r = ui.renderer();
    const wnk::Rect f = frame();
    const float t = std::clamp(grow_.value, 0.0f, 1.0f), grown = t * size_ * 0.02f;
    const wnk::Rect tile{f.x + kPad - grown, f.y + kPad - grown, size_ + grown * 2, size_ + grown * 2};
    const float radius = size_ * 0.24f + grown;
    if (t > 0.01f) {
        // A ring with the same gap all round and corners that follow the square's.
        const float line = size_ > 150 ? 7 : 5, out = (size_ > 150 ? 7 : 5) + line;
        r.stroke_rect({tile.x - out, tile.y - out, tile.w + out * 2, tile.h + out * 2}, ui.fade(theme::kFocusFill.with_alpha(t)), line, radius + out);
    }
    r.fill_rect(tile, ui.fade(colour_ < 0 ? theme::Color::hex(0xC9CDD6FF) : theme::avatar_colour(colour_)), radius);
    const wnk::render::TextStyle ts{ui.theme().bold, size_ * 0.42f, ui.fade(theme::kOnFocus)};
    const float tw = r.measure_text(ts, initials_), cx = f.x + f.w * 0.5f;
    r.draw_text(ts, {cx - tw * 0.5f, tile.y + (tile.h - r.line_height(ts)) * 0.5f + r.ascent(ts)}, initials_);
    if (name_.empty()) return;
    const wnk::render::TextStyle ns{ui.theme().bold, name_size(), ui.fade(mix(theme::kTextSecondary, theme::kText, t))};
    const float icon = badge_ == Badge::None ? 0 : name_size() * 0.8f + 10;
    const std::string name = shown_name(r, ns, name_, size_ - icon);
    const float nw = r.measure_text(ns, name), ny = f.y + kPad + size_ + kNameGap;
    r.draw_text(ns, {cx - (nw + icon) * 0.5f, ny + r.ascent(ns)}, name);
    if (current_) r.fill_rect({cx - 28, f.y + f.h - 8, 56, 8}, ui.fade(theme::kAccent), 4);
}

}  // namespace csweb::ui
