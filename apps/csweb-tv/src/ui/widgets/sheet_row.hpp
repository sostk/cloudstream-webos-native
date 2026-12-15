// SPDX-License-Identifier: GPL-3.0-or-later
//
// One choice in a side panel (docs/design/redesign: Sources, Subtitles, Tracks, Episodes, sorting): a
// name with a second line under it, small tags and a tick at the right. Solid white when focused.
#pragma once

#include "ui/theme/theme.hpp"

#include "wnk/ui/anim.hpp"
#include "wnk/ui/widgets.hpp"

#include <string>
#include <vector>

namespace csweb::ui {

class IconView;

class SheetRow : public wnk::ui::Button {
 public:
    SheetRow(std::string title, std::string detail, wnk::ui::ClickHandler on_click);
    SheetRow &set_checked(bool on);          // the choice in use
    SheetRow &set_box(bool on);              // one of several to tick: a box at the right, on or off
    bool checked() const { return checked_; }
    SheetRow &set_icon(const std::string &name);  // at the right, where the tick goes
    SheetRow &add_tag(std::string text, wnk::render::Color colour = theme::kAccent);
    SheetRow &set_progress(float p);         // 0..1 along the bottom; 0: none
    std::string accessible_text() const override;

 protected:
    wnk::Size measure_content(wnk::ui::Ui &ui, wnk::Size available) override;
    void layout_content(wnk::ui::Ui &ui, const wnk::Rect &content) override;
    void update(wnk::ui::Ui &ui, float dt) override;
    void draw(wnk::ui::Ui &ui) override;

 private:
    struct Tag { std::string text; wnk::render::Color colour; };
    std::string detail_;
    std::vector<Tag> tags_;
    IconView *light_ = nullptr, *dark_ = nullptr;
    bool checked_ = false, box_ = false;
    float progress_ = 0;
    wnk::ui::Smoothed grow_;
};

}  // namespace csweb::ui
