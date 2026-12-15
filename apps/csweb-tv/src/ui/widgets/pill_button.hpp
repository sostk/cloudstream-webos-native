// SPDX-License-Identifier: GPL-3.0-or-later
//
// The app's buttons (docs/design/redesign): a rounded block with an optional icon that turns solid
// white and grows a little when focused; that is the focus mark, not the kit's ring. Primary and Glass
// look the same at rest (Primary says which one is the main action in the code); Ghost has no fill
// until focused. With no text it is a square icon button (give it an accessible_label). Over artwork,
// set_fill gives it the artwork's own colour; set_selected outlines the chosen one. A button is never
// wider than the room it is given: text that does not fit ends in an ellipsis, and a suffix (an
// episode's "· 100 %") is kept whole after it.
#pragma once

#include "ui/widgets/icons.hpp"

#include "wnk/ui/anim.hpp"
#include "wnk/ui/widgets.hpp"

#include <string>

namespace csweb::ui {

class PillButton : public wnk::ui::Button {
 public:
    enum class Style { Primary, Glass, Ghost };
    PillButton(std::string text, std::string icon, Style style, wnk::ui::ClickHandler on_click = {}, float height = 64);
    PillButton &set_selected(bool on);  // the chosen filter, season or tab
    PillButton &set_icon(std::string icon);
    PillButton &set_fill(wnk::render::Color c);  // at rest, instead of the theme's button colour
    PillButton &set_max_width(float w);          // a longer text ends in an ellipsis
    PillButton &set_suffix(std::string suffix);  // drawn after the text, never cut
    bool selected() const { return selected_; }

 protected:
    wnk::Size measure_content(wnk::ui::Ui &ui, wnk::Size available) override;
    void layout_content(wnk::ui::Ui &ui, const wnk::Rect &content) override;
    void update(wnk::ui::Ui &ui, float dt) override;
    void draw(wnk::ui::Ui &ui) override;

 private:
    float max_width_ = 0;  // 0: as wide as the text
    float text_size() const;
    Style style_;
    std::string icon_;
    std::string suffix_;
    float height_;
    bool selected_ = false;
    bool shown_dark_ = false;
    wnk::render::Color fill_;
    wnk::ui::Smoothed grow_;  // 0 at rest, kGrow when focused
    IconView *icon_light_ = nullptr;
    IconView *icon_dark_ = nullptr;
};

}  // namespace csweb::ui
