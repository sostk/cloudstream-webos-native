// SPDX-License-Identifier: GPL-3.0-or-later
//
// The menu down the left of every main screen (docs/design/redesign/home): the cloud, then Home, Search,
// Library, Extensions and Settings with their names always shown, and the current profile at the
// bottom (it opens the profiles, as CloudStream's account button on TV). It has no panel of its own: the
// page's artwork runs behind it. Left from the content comes here.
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
    std::function<void(wnk::ui::Ui &)> on_leave;  // chosen the page that is already shown

 protected:
    void update(wnk::ui::Ui &ui, float dt) override;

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
// up in the menu because it happens to be the nearest thing below. The page fades in when it opens; the
// menu, the same on every page, stands still.
class MenuScreen : public wnk::ui::Screen {
 public:
    using Screen::Screen;
    // Starts in the page, not in the menu it was chosen from.
    void on_show(wnk::ui::Ui &ui) override;
    void fade_page(wnk::ui::Ui &ui);

 protected:
    void update(wnk::ui::Ui &ui, float dt) override;
    bool on_action(wnk::ui::Ui &ui, const wnk::input::ActionEvent &e) override;
    SideMenu &add_menu(app::Router &router, SideMenu::Item current);
    virtual void focus_page(wnk::ui::Ui &ui);  // the page's first control, or the one it starts on
    SideMenu *menu_ = nullptr;

 private:
    void set_page_opacity(float opacity);
    void return_to_page(wnk::ui::Ui &ui);  // to the control the menu was opened from
    wnk::ui::Tween fade_;
    const wnk::ui::View *last_ = nullptr;  // that control; may be gone, so only ever compared
};

}  // namespace csweb::ui
