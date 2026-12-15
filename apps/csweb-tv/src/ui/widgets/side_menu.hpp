// SPDX-License-Identifier: GPL-3.0-or-later
//
// The menu down the left of every main screen (docs/design/redesign): the cloud, then Home, Search,
// Library, Extensions and Settings with their names always shown, and the current profile at the
// bottom (it opens the profiles, as CloudStream's account button on TV). Left from the content comes
// here; it is drawn over the screen's left edge, theme::kMenuW wide.
#pragma once

#include "app/router.hpp"

#include "wnk/ui/navigation.hpp"
#include "wnk/ui/widgets.hpp"

#include <vector>

namespace csweb::ui {

class SideMenu : public wnk::ui::View {
 public:
    enum class Item { Home, Search, Library, Extensions, Settings };
    SideMenu(app::Router &router, Item current);
    // The item of the screen showing this menu (where focus starts on Home).
    wnk::ui::View *current() const { return current_; }
    // Out of the arrows' way until the next frame.
    void step_aside();

 protected:
    void update(wnk::ui::Ui &ui, float dt) override;
    void draw(wnk::ui::Ui &ui) override;

 private:
    class Entry;
    class Avatar;
    wnk::ui::View *current_ = nullptr;
    Avatar *avatar_ = nullptr;
    std::vector<wnk::ui::View *> entries_;
    bool aside_ = false;
    bool inside_ = false;  // focus was in the menu last frame
    core::Signal::Subscription profile_sub_;
};

// A screen with the menu. Only Left opens it: Down from the last row, or past a short one, must not end
// up in the menu because it happens to be the nearest thing below.
class MenuScreen : public wnk::ui::Screen {
 public:
    using Screen::Screen;

 protected:
    bool on_action(wnk::ui::Ui &ui, const wnk::input::ActionEvent &e) override;
    SideMenu &add_menu(app::Router &router, SideMenu::Item current);
    SideMenu *menu_ = nullptr;
};

}  // namespace csweb::ui
