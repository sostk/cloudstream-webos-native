// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/side_menu.hpp"

#include "profiles/profiles.hpp"
#include "ui/theme/theme.hpp"
#include "ui/widgets/icons.hpp"

#include "wnk/ui/anim.hpp"

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr float kItemW = 156, kItemH = 124, kIcon = 46, kRadius = 34;
constexpr float kAvatar = 104;
constexpr float kPanelRadius = 72;

// Text centred on x, with its line box starting at y.
void centred(Ui &ui, const wnk::render::TextStyle &s, const std::string &text, float x, float y) {
    auto &r = ui.renderer();
    r.draw_text(s, {x - r.measure_text(s, text) * 0.5f, y + r.ascent(s)}, text);
}
}  // namespace

class SideMenu::Entry : public Button {
 public:
    Entry(std::string text, const std::string &icon, bool current, ClickHandler on_click)
        : Button(std::move(text), std::move(on_click)), current_(current) {
        set_focus_ring(false);
        set_padding({});
        set_size(kItemW, kItemH);
        light_ = &add<IconView>(icon_url(icon));
        dark_ = &add<IconView>(icon_url(icon, true));
        dark_->set_visible(false);
        grow_.rate = 22;
    }

 protected:
    void layout_content(Ui &ui, const wnk::Rect &c) override {
        const wnk::Rect at{c.x + (c.w - kIcon) * 0.5f, c.y + 20, kIcon, kIcon};
        light_->layout(ui, at);
        dark_->layout(ui, at);
    }
    void update(Ui &ui, float dt) override {
        Button::update(ui, dt);
        const bool focused = ui.is_focused(this);
        grow_.target = focused ? 5 : 0;
        grow_.step(dt);
        if (focused == dark_->visible()) return;
        dark_->set_visible(focused);
        light_->set_visible(!focused);
    }
    void draw(Ui &ui) override {
        const wnk::Rect f = frame();
        const bool focused = ui.is_focused(this);
        const float g = grow_.value;
        if (focused || current_) {
            ui.renderer().fill_rect({f.x - g, f.y - g, f.w + g * 2, f.h + g * 2},
                                    ui.fade(focused ? theme::kFocusFill : theme::kSurfaceRaised), kRadius);
        }
        centred(ui, {ui.theme().bold, 28, ui.fade(focused ? theme::kOnFocus : theme::kText)}, text(), f.x + f.w * 0.5f, f.y + 74);
    }

 private:
    bool current_;
    IconView *light_, *dark_;
    Smoothed grow_;
};

class SideMenu::Avatar : public Button {
 public:
    explicit Avatar(ClickHandler on_click) : Button("", std::move(on_click)) {
        set_focus_ring(false);
        set_padding({});
        set_size(kAvatar, kAvatar);
        grow_.rate = 22;
    }
    void show(const profiles::Profile &p) {
        set_text(profiles::initials(p.name));
        colour_ = theme::avatar_colour(p.image_index);
        accessible_label = "Profiles, " + p.name;
    }

 protected:
    void update(Ui &ui, float dt) override {
        Button::update(ui, dt);
        grow_.target = ui.is_focused(this) ? 8 : 0;
        grow_.step(dt);
    }
    void draw(Ui &ui) override {
        auto &r = ui.renderer();
        const wnk::Rect f = frame();
        const float g = grow_.value;
        if (g > 0) r.fill_rect({f.x - g, f.y - g, f.w + g * 2, f.h + g * 2}, ui.fade(theme::kFocusFill), 40 + g);
        r.fill_rect(f, ui.fade(colour_), 40);
        const wnk::render::TextStyle s{ui.theme().bold, text().size() > 1 ? 40.0f : 48.0f, ui.fade(theme::kOnFocus)};
        centred(ui, s, text(), f.x + f.w * 0.5f, f.y + (f.h - r.line_height(s)) * 0.5f);
    }

 private:
    wnk::render::Color colour_;
    Smoothed grow_;
};

SideMenu::SideMenu(app::Router &router, Item current) {
    set_width(Dim::fixed(theme::kMenuW)).set_height(Dim::fill());
    set_align(Align::Start, Align::Stretch);
    set_focus_scope(false, true);

    auto &top = add<Column>(16);
    top.set_padding({0, 44, 0, 0});
    top.set_align(Align::Center, Align::Start);
    auto &cloud = top.add<IconView>(asset_url("brand/logo-bright.png"));
    cloud.set_size(116, 55);
    cloud.set_align(Align::Center, Align::Start);
    top.add<View>().set_height(Dim::fixed(8));

    using Tab = app::Router::Tab;
    auto entry = [&](Item item, const char *text, const char *icon, ClickHandler go) {
        auto &e = top.add<Entry>(text, icon, item == current, std::move(go));
        e.set_align(Align::Center, Align::Start);
        e.name = std::string("nav.") + text;
        entries_.push_back(&e);
        if (item == current) current_ = &e;
    };
    auto tab = [&router](Tab t) { return [&router, t](Ui &ui) { router.open_tab(ui, t); }; };
    entry(Item::Home, "Home", "home", tab(Tab::Home));
    entry(Item::Search, "Search", "search", tab(Tab::Search));
    entry(Item::Library, "Library", "bookmark", tab(Tab::Library));
    entry(Item::Extensions, "Extensions", "extensions", tab(Tab::Extensions));
    entry(Item::Settings, "Settings", "settings", tab(Tab::Settings));

    auto &bottom = add<Column>(0);
    bottom.set_padding({0, 0, 0, 44});
    bottom.set_align(Align::Center, Align::End);
    avatar_ = &bottom.add<Avatar>([&router](Ui &ui) { router.open_profiles(ui); });
    avatar_->name = "nav.profile";
    entries_.push_back(avatar_);
    auto show = [this, &router] { avatar_->show(router.services().profiles.current()); };
    profile_sub_ = router.services().profile_changed.subscribe(show);
    show();
}

void SideMenu::step_aside() {
    aside_ = true;
    for (View *v : entries_) v->set_focusable(false);
}

void SideMenu::update(Ui &ui, float dt) {
    View::update(ui, dt);
    if (aside_) {
        aside_ = false;
        for (View *v : entries_) v->set_focusable(true);
    }
    bool in = false;
    for (View *v = ui.focused(); v != nullptr && !in; v = v->parent()) in = v == this;
    // Coming from the content, always on this screen's own item, whatever was nearest.
    if (in && !inside_ && current_ != nullptr && !ui.is_focused(current_)) ui.focus(current_);
    inside_ = in;
}

void SideMenu::draw(Ui &ui) {
    const wnk::Rect f = frame();
    // Reaches past the left edge, so only its right corners are round.
    ui.renderer().fill_rect({f.x - kPanelRadius, f.y, f.w + kPanelRadius, f.h}, ui.fade(theme::kMenu), kPanelRadius);
}

// ---- MenuScreen -----------------------------------------------------------------------------------

SideMenu &MenuScreen::add_menu(app::Router &router, SideMenu::Item current) {
    menu_ = &add<SideMenu>(router, current);
    return *menu_;
}

bool MenuScreen::on_action(Ui &ui, const wnk::input::ActionEvent &e) {
    using wnk::input::Action;
    const bool other_arrow = e.action == Action::Up || e.action == Action::Down || e.action == Action::Right;
    if (other_arrow && e.phase != wnk::input::Phase::Release && menu_ != nullptr && ui.focused() != nullptr && !ui.has_focus_within(menu_)) {
        menu_->step_aside();
        ui.focus(ui.focused());  // stays; makes the Ui take in the change before it moves
    }
    return false;
}

}  // namespace csweb::ui
