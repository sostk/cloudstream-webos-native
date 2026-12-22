// SPDX-License-Identifier: GPL-3.0-or-later
//
// The app's dialogs: the kit's modal Dialog (title, message, body, buttons, focus trapped, Back
// dismisses) as a card at the right of the screen, sliding in over a darkened screen; one that only asks
// (no body), or one set `centred`, stands in the middle. It is as tall as what it holds, up to the screen's height. Its buttons are the app's own (PillButton). A body with more than fits should hold
// a ScrollView of Dim::fill() height.
#pragma once

#include "wnk/ui/navigation.hpp"

#include <functional>
#include <string>

namespace csweb::ui {

class GlassDialog : public wnk::ui::Dialog {
 public:
    explicit GlassDialog(std::string title, std::string message = {});

    // kContentWidth is what body content may use (wider overflows the panel); set_panel_width widens a
    // panel for content that needs more room.
    static constexpr float kPanelWidth = 800, kPadding = 56;
    static constexpr float kContentWidth = kPanelWidth - 2 * kPadding;
    // A scrolling list filling the body, as wide as the content, with room for a focused row.
    wnk::ui::Column &add_list(float gap = 14);
    static constexpr float content_width(float panel_width) { return panel_width - 2 * kPadding; }
    void set_panel_width(float width);
    void set_title_size(float size);
    // In the middle of the screen, fading in, whatever it holds (a plugin's dialog, as Android shows one).
    bool centred = false;
    std::function<bool(wnk::ui::Ui &, const wnk::input::ActionEvent &)> on_key;  // before the dialog; true: done
    wnk::ui::Button &add_button(std::string text, wnk::ui::ClickHandler on_click = {});

 protected:
    void layout_content(wnk::ui::Ui &ui, const wnk::Rect &content) override;
    void update(wnk::ui::Ui &ui, float dt) override;
    bool on_action(wnk::ui::Ui &ui, const wnk::input::ActionEvent &e) override;
    void draw(wnk::ui::Ui &ui) override;

 private:
    bool asks() const;  // only a question and its buttons
    float natural_height(wnk::ui::Ui &ui, wnk::Size room, bool fills);
};

// A text field with the corners and height of the buttons beside it.
void style_field(wnk::ui::View &field);

// The kit's form rows (Toggle, Choice, ValueRow, Slider) with the app's roomier, rounder shape: every
// focusable row directly in `list`.
void style_form_rows(wnk::ui::View &list);

}  // namespace csweb::ui
