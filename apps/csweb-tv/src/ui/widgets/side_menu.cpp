// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/side_menu.hpp"

#include "profiles/profiles.hpp"
#include "ui/theme/theme.hpp"
#include "ui/widgets/icons.hpp"

#include "wnk/ui/anim.hpp"

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr float kItemW = 144, kItemH = 118, kIcon = 42, kRadius = 32;
constexpr float kAvatar = 72;
constexpr double kPageFadeMs = 180;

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
    }

 protected:
    void layout_content(Ui &ui, const wnk::Rect &c) override {
        const wnk::Rect at{c.x + (c.w - kIcon) * 0.5f, c.y + 18, kIcon, kIcon};
        light_->layout(ui, at);
        dark_->layout(ui, at);
    }
    void update(Ui &ui, float dt) override {
        Button::update(ui, dt);
        const bool focused = ui.is_focused(this);
        if (focused == dark_->visible()) return;
        dark_->set_visible(focused);
        light_->set_visible(!focused);
    }
    void draw(Ui &ui) override {
        const wnk::Rect f = frame();
        const bool focused = ui.is_focused(this);
        if (focused || current_) ui.renderer().fill_rect(f, ui.fade(focused ? theme::kFocusFill : theme::kGlassFill), kRadius);
        centred(ui, {ui.theme().bold, 28, ui.fade(focused ? theme::kOnFocus : theme::kText)}, text(), f.x + f.w * 0.5f, f.y + 68);
    }

 private:
    bool current_;
    IconView *light_, *dark_;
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
        grow_.target = ui.is_focused(this) ? 7 : 0;
        grow_.step(dt);
    }
    void draw(Ui &ui) override {
        auto &r = ui.renderer();
        const wnk::Rect f = frame();
        const float g = grow_.value;
        if (g > 0) r.fill_rect({f.x - g, f.y - g, f.w + g * 2, f.h + g * 2}, ui.fade(theme::kFocusFill), kAvatar / 2 + g);
        r.fill_rect(f, ui.fade(colour_), kAvatar / 2);
        const wnk::render::TextStyle s{ui.theme().bold, text().size() > 1 ? 30.0f : 36.0f, ui.fade(theme::kOnFocus)};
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

    auto &top = add<Column>(12);
    top.set_padding({0, 44, 0, 0});
    top.set_align(Align::Center, Align::Start);
    auto &cloud = top.add<IconView>(asset_url("brand/logo-bright.png"));
    cloud.set_size(92, 44);
    cloud.set_align(Align::Center, Align::Start);
    top.add<View>().set_height(Dim::fixed(18));

    using Tab = app::Router::Tab;
    auto entry = [&](Item item, const char *text, const char *icon, ClickHandler go) {
        auto &e = top.add<Entry>(text, icon, item == current, std::move(go));
        e.set_align(Align::Center, Align::Start);
        e.name = std::string("nav.") + text;
        entries_.push_back(&e);
        if (item == current) current_ = &e;
    };
    auto tab = [this, &router](Tab t) {
        return [this, &router, t](Ui &ui) {
            if (!router.open_tab(ui, t) && on_leave) on_leave(ui);
        };
    };
    entry(Item::Home, "Home", "home", tab(Tab::Home));
    entry(Item::Search, "Search", "search", tab(Tab::Search));
    entry(Item::Library, "Library", "bookmark", tab(Tab::Library));
    entry(Item::Extensions, "Extensions", "extensions", tab(Tab::Extensions));
    entry(Item::Settings, "Settings", "settings", tab(Tab::Settings));

    auto &bottom = add<Column>(0);
    bottom.set_padding({0, 0, 0, 42});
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

// ---- MenuScreen -----------------------------------------------------------------------------------

SideMenu &MenuScreen::add_menu(app::Router &router, SideMenu::Item current) {
    menu_ = &add<SideMenu>(router, current);
    menu_->on_leave = [this](Ui &ui) { return_to_page(ui); };
    return *menu_;
}

void MenuScreen::focus_page(Ui &ui) {
    for (const auto &c : children()) if (c.get() != menu_ && ui.focus_within(c.get())) return;
}

void MenuScreen::on_show(Ui &ui) {
    Screen::on_show(ui);
    if (opacity() < 1) fade_page(ui);  // just pushed
    if (menu_ != nullptr && (ui.focused() == nullptr || ui.has_focus_within(menu_))) focus_page(ui);
}

void MenuScreen::set_page_opacity(float opacity) {
    for (const auto &c : children()) if (c.get() != menu_) c->set_opacity(opacity);
}

void MenuScreen::return_to_page(Ui &ui) {
    std::vector<View *> todo;
    for (const auto &c : children()) if (c.get() != menu_) todo.push_back(c.get());
    while (!todo.empty()) {
        View *v = todo.back();
        todo.pop_back();
        if (v == last_ && v->focusable()) {
            ui.focus(v);
            return;
        }
        for (const auto &c : v->children()) todo.push_back(c.get());
    }
    focus_page(ui);
}

void MenuScreen::fade_page(Ui &ui) {
    fade_.start(0, 1, ui.now_ms(), kPageFadeMs);
    set_opacity(1);
    set_page_opacity(0);
}

void MenuScreen::update(Ui &ui, float dt) {
    Screen::update(ui, dt);
    // The Navigator fades and slides a new screen as a whole, menu included: the page alone instead.
    set_opacity(1);
    set_translation({0, 0});
    if (ui.focused() != nullptr && ui.has_focus_within(this) && !ui.has_focus_within(menu_)) last_ = ui.focused();
    if (fade_.duration_ms <= 0) return;
    set_page_opacity(fade_.value(ui.now_ms()));
    if (fade_.done(ui.now_ms())) fade_ = Tween{};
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
