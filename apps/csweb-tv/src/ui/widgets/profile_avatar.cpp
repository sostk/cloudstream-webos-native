// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/profile_avatar.hpp"

#include "ui/theme/theme.hpp"
#include "ui/widgets/art.hpp"
#include "ui/widgets/icons.hpp"

#include <algorithm>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr float kNameGap = 14;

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
    for (IconView **i : {&badge_light_, &badge_dark_}) {
        if (*i != nullptr) remove_child(*i);
        *i = nullptr;
    }
    if (b != Badge::None) {
        const char *icon = b == Badge::Lock ? "lock" : "edit";
        badge_light_ = &add<IconView>(icon_url(icon));
        badge_dark_ = &add<IconView>(icon_url(icon, true));
        badge_dark_->set_visible(false);
    }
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
    return {size_ + kPad * 2, size_ + kPad * 2 + (name_.empty() ? 0 : kNameGap + name_size() * 1.3f)};
}

bool ProfileAvatar::on_action(Ui &ui, const wnk::input::ActionEvent &e) {
    if (e.action != wnk::input::Action::Confirm || !on_click_) return false;
    if (e.phase == wnk::input::Phase::Press) on_click_(ui);
    return true;
}

void ProfileAvatar::update(Ui &ui, float dt) {
    View::update(ui, dt);
    const bool focused = ui.is_focused(this);
    grow_.target = focused ? 1 : 0;
    grow_.step(dt);
    if (badge_light_ != nullptr && badge_dark_->visible() != focused) {
        badge_dark_->set_visible(focused);
        badge_light_->set_visible(!focused);
    }
}

void ProfileAvatar::layout_content(Ui &ui, const wnk::Rect &c) {
    if (badge_light_ == nullptr) return;
    // After the name, the two centred together (as draw() places the name).
    const float b = name_size() * 0.8f;
    const wnk::render::TextStyle ns{ui.theme().bold, name_size(), theme::kText};
    const float nw = std::min(ui.renderer().measure_text(ns, name_), size_ - b - 10);
    const float x = c.x + (c.w + nw + 10 - b) * 0.5f, y = c.y + kPad + size_ + kNameGap + (name_size() * 1.25f - b) * 0.5f;
    badge_light_->layout(ui, {x, y, b, b});
    badge_dark_->layout(ui, {x, y, b, b});
}

void ProfileAvatar::draw(Ui &ui) {
    auto &r = ui.renderer();
    const wnk::Rect f = frame();
    const float t = grow_.value, radius = size_ * 0.26f;
    if (t > 0) {
        const float in = kPad - t * (kPad + 4);
        r.fill_rect({f.x + in, f.y + in, f.w - in * 2, f.h - in * 2}, ui.fade(theme::kFocusFill.with_alpha(std::min(1.0f, t))), radius + kPad);
    }
    const wnk::Rect tile{f.x + kPad, f.y + kPad, size_, size_};
    r.fill_rect(tile, ui.fade(colour_ < 0 ? theme::Color::hex(0xC9CDD6FF) : theme::avatar_colour(colour_)), radius);
    const wnk::render::TextStyle ts{ui.theme().bold, size_ * 0.42f, ui.fade(theme::kOnFocus)};
    const float tw = r.measure_text(ts, initials_), cx = f.x + f.w * 0.5f;
    r.draw_text(ts, {cx - tw * 0.5f, tile.y + (size_ - r.line_height(ts)) * 0.5f + r.ascent(ts)}, initials_);
    if (name_.empty()) return;
    const wnk::render::TextStyle ns{ui.theme().bold, name_size(), ui.fade(mix(theme::kText, theme::kOnFocus, std::min(1.0f, t)))};
    const float icon = badge_ == Badge::None ? 0 : name_size() * 0.8f + 10;
    const std::string name = shown_name(r, ns, name_, size_ - icon);
    const float nw = r.measure_text(ns, name), ny = tile.y + size_ + kNameGap;
    r.draw_text(ns, {cx - (nw + icon) * 0.5f, ny + r.ascent(ns)}, name);
    if (current_) r.fill_rect({cx - 28, f.y + f.h + 10, 56, 8}, ui.fade(theme::kAccent), 4);
}

}  // namespace csweb::ui
