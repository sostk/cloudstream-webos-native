// SPDX-License-Identifier: GPL-3.0-or-later
//
// A profile in the "Who's watching?" row (docs/design/redesign): a rounded square in the profile's
// colour with its initials, its name under it. Focused, the whole of it sits on a white block. A small
// icon by the name marks a locked profile (lock) or the manage mode (pencil); the "add" tile is grey
// with a plus.
#pragma once

#include "ui/widgets/icons.hpp"

#include "wnk/ui/anim.hpp"
#include "wnk/ui/widgets.hpp"

#include <string>

namespace csweb::ui {

class ProfileAvatar : public wnk::ui::View {
 public:
    static constexpr float kSize = 270;
    static constexpr float kPad = 16;  // the white block around the square
    // The square's size for `count` of them with `gap` between, within `room`.
    static float fitting(size_t count, float gap, float room);
    enum class Badge { None, Lock, Edit };
    // `colour` < 0: the "add" tile (no initials; `initials` is drawn as given, e.g. "+").
    ProfileAvatar(std::string name, std::string initials, int colour, wnk::ui::ClickHandler on_click, float size = kSize);
    ProfileAvatar &set_badge(Badge b);
    ProfileAvatar &set_current(bool on);  // a line in the accent colour under the name
    ProfileAvatar &set_name(std::string name);
    std::string accessible_text() const override;

 protected:
    wnk::Size measure_content(wnk::ui::Ui &ui, wnk::Size available) override;
    bool on_action(wnk::ui::Ui &ui, const wnk::input::ActionEvent &e) override;
    void update(wnk::ui::Ui &ui, float dt) override;
    void draw(wnk::ui::Ui &ui) override;
    void layout_content(wnk::ui::Ui &ui, const wnk::Rect &content) override;

 private:
    std::string name_, initials_;
    int colour_;
    wnk::ui::ClickHandler on_click_;
    float size_;
    Badge badge_ = Badge::None;
    bool current_ = false;
    wnk::ui::Smoothed grow_;
    IconView *badge_light_ = nullptr, *badge_dark_ = nullptr;
    float name_size() const;
};

}  // namespace csweb::ui
