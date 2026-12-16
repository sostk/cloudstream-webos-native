// SPDX-License-Identifier: GPL-3.0-or-later
//
// A page with a featured title at its head: with the selection there it is at its very top, not just
// far enough to show the buttons.
#pragma once

#include "wnk/ui/ui.hpp"
#include "wnk/ui/widgets.hpp"

namespace csweb::ui {

class TopScroll : public wnk::ui::ScrollView {
 public:
    wnk::ui::View *head = nullptr;

 protected:
    void on_descendant_focused(wnk::ui::Ui &ui, wnk::ui::View *child, wnk::ui::View *focused) override {
        for (const wnk::ui::View *v = focused; v != nullptr; v = v->parent()) {
            if (v != head) continue;
            if (ui.focus_source() != wnk::ui::FocusSource::Pointer) scroll_to(0);
            return;
        }
        ScrollView::on_descendant_focused(ui, child, focused);
    }
};

}  // namespace csweb::ui
