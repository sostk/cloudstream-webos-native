// SPDX-License-Identifier: GPL-3.0-or-later
//
// The menu down the left of every main screen (docs/design/redesign/home): the cloud, icons for Home,
// Search, Library, Extensions and Settings, and the current profile at the bottom (it opens the
// profiles, as CloudStream's account button on TV). It has no panel of its own: the page's artwork runs
// behind it. Left from the content comes here; while focus is in it, it opens to show the names and the
// page moves aside (MenuScreen::slide_page).
#pragma once

#include "app/router.hpp"

#include "wnk/ui/anim.hpp"
#include "wnk/ui/navigation.hpp"
#include "wnk/ui/widgets.hpp"

#include <functional>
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
    bool shade = false;  // open, darkens what is behind it: for a page with artwork there
    std::function<void(wnk::ui::Ui &)> on_leave;  // chosen the page that is already shown
    float open() const { return open_.value; }  // 0 icons only .. 1 with the names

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
    wnk::ui::Smoothed open_;
    core::Signal::Subscription profile_sub_;
};

// A screen with the menu. Only Left opens it: Down from the last row, or past a short one, must not end
// up in the menu because it happens to be the nearest thing below.
class MenuScreen : public wnk::ui::Screen {
 public:
    using Screen::Screen;
    // Starts in the page, not in the menu it was chosen from.
    void on_show(wnk::ui::Ui &ui) override;

 protected:
    bool on_action(wnk::ui::Ui &ui, const wnk::input::ActionEvent &e) override;
    void update(wnk::ui::Ui &ui, float dt) override;
    // Moves the page `x` to the right of its place (draw-time only): everything but the menu.
    virtual void slide_page(float x);
    SideMenu &add_menu(app::Router &router, SideMenu::Item current);
    virtual void focus_page(wnk::ui::Ui &ui);  // the page's first control, or the one it starts on
    SideMenu *menu_ = nullptr;
};

}  // namespace csweb::ui
