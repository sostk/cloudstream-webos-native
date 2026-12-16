// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/screens/profiles_screen.hpp"

#include "profiles/profiles.hpp"
#include "ui/theme/theme.hpp"
#include "ui/widgets/glass_dialog.hpp"
#include "ui/widgets/cloud_hills.hpp"
#include "ui/widgets/pill_button.hpp"
#include "ui/widgets/sheet_row.hpp"
#include "ui/widgets/pin_pad.hpp"
#include "ui/widgets/profile_avatar.hpp"

#include "wnk/log.hpp"

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr float kTileGap = 40;
constexpr const char *kCat = "csweb";
}  // namespace

void ask_profile_name(Ui &ui, const std::string &title, const std::string &current,
                      std::function<void(Ui &, const std::string &)> done) {
    auto d = std::make_unique<GlassDialog>(title);
    Dialog *dlg = d.get();
    auto &field = d->body().add<TextField>("Name");
    style_field(field);
    field.set_max_length(40);
    field.set_text(current);
    field.set_width(Dim::fixed(GlassDialog::kContentWidth));
    field.name = "profiles.name";
    TextField *f = &field;
    field.set_on_submit([done, dlg](Ui &u, const std::string &name) {
        dlg->dismiss(u);
        done(u, name);
    });
    d->add_button("Cancel");
    d->add_button("OK", [done, f](Ui &u) { done(u, f->text()); }).name = "profiles.name.ok";
    ui.show_dialog(std::move(d));
    ui.focus(f);
}

void choose_profile_colour(Ui &ui, app::Services &s, int key_index, std::function<void(Ui &)> changed) {
    auto d = std::make_unique<GlassDialog>("Colour");
    Dialog *dlg = d.get();
    auto &row = d->body().add<wnk::ui::Row>(0);
    row.set_focus_scope();
    const profiles::Profile *p = s.profiles.find(key_index);
    View *current = nullptr;
    for (int c = 0; c < profiles::kAvatarColours; c++) {
        auto &a = row.add<ProfileAvatar>("", p ? profiles::initials(p->name) : "", c, [&s, dlg, key_index, c, changed](Ui &u) {
            if (s.profiles.set_image(key_index, c)) s.settings->set(settings::kProfiles, s.profiles.to_json());
            s.profile_changed.emit();
            dlg->dismiss(u);
            if (changed) changed(u);
        }, 80);
        a.name = "profiles.colour." + std::to_string(c);
        a.accessible_label = "Colour " + std::to_string(c + 1);
        if (p && p->image_index == c) current = &a;
    }
    d->add_button("Cancel");
    ui.show_dialog(std::move(d));
    if (current) ui.focus(current);
}

ProfilesScreen::ProfilesScreen(app::Services &s, bool startup, std::function<void(Ui &)> on_chosen)
    : Screen("Profiles"), s_(s), startup_(startup), on_chosen_(std::move(on_chosen)) {
    name = "profiles";
    set_background(theme::kBackground);
    hills_ = &add<CloudHills>();
    auto &col = add<Column>(30);
    col.set_width(Dim::fill()).set_height(Dim::fill());
    col.set_padding({theme::kSafeX, 96, theme::kSafeX, 0});
    col.set_align(Align::Center, Align::Start);
    title_ = &col.add<Label>("Who's watching?", TextRole::Title);
    title_->set_font_size(104).set_bold(true);
    title_->set_align(Align::Center, Align::Start);
    hint_ = &col.add<Label>("");
    hint_->set_color(theme::kTextSecondary).set_font_size(theme::kLabel);
    hint_->set_align(Align::Center, Align::Start);
    tiles_ = &col.add<wnk::ui::Row>(kTileGap);
    tiles_->set_align(Align::Center, Align::Start);
    tiles_->set_padding({0, 16, 0, 0});
    tiles_->set_focus_scope();
    manage_ = &col.add<PillButton>("Manage profiles", "edit", PillButton::Style::Glass, [this](Ui &ui) {
        managing_ = !managing_;
        close_pin(ui);
        rebuild();
        if (first_) ui.focus(first_);
    }, theme::kPillH);
    manage_->set_align(Align::Center, Align::Start);
    manage_->name = "profiles.manage";
    pin_ = &add<PinPad>([this](Ui &ui, const std::string &pin) {
        const PinDone done = pin_done_;  // may be replaced while it runs
        if (done) done(ui, pin);
    });
    pin_->on_close = [this](Ui &ui) { close_pin(ui); };
    pin_->set_visible(false);
    rebuild();
}

void ProfilesScreen::on_show(Ui &ui) {
    Screen::on_show(ui);
    if (first_) ui.focus(first_);
}

bool ProfilesScreen::on_back(Ui &ui) {
    if (pin_for_ >= 0) {
        close_pin(ui);
        return true;
    }
    if (managing_) {
        managing_ = false;
        rebuild();
        if (first_) ui.focus(first_);
        return true;
    }
    if (startup_) {
        // AccountSelectActivity is the first screen: Back leaves instead of skipping the choice.
        if (s_.ctx) s_.ctx->quit("back on profile selection");
        return true;
    }
    return false;
}

void ProfilesScreen::save() { s_.settings->set(settings::kProfiles, s_.profiles.to_json()); }

void ProfilesScreen::rebuild() {
    tiles_->clear_children();
    first_ = nullptr;
    hint_->set_text(managing_ ? "Choose a profile to change it."
                              : "Each profile has its own library, home source and searches.");
    manage_->set_text(managing_ ? "Done" : "Manage profiles");
    manage_->set_icon(managing_ ? "check" : "edit");
    const float size = ProfileAvatar::fitting(s_.profiles.all().size() + 1, kTileGap, 1920 - theme::kSafeX * 2);
    for (const auto &p : s_.profiles.all()) {
        const int key = p.key_index;
        auto &a = tiles_->add<ProfileAvatar>(p.name, profiles::initials(p.name), p.image_index, [this, key](Ui &ui) {
            if (managing_) edit(ui, key);
            else choose(ui, key);
        }, size);
        a.set_badge(managing_ ? ProfileAvatar::Badge::Edit : p.locked() ? ProfileAvatar::Badge::Lock : ProfileAvatar::Badge::None);
        a.set_current(!managing_ && key == s_.profiles.selected() && s_.profiles.all().size() > 1);
        a.name = "profiles.profile." + std::to_string(key);
        if (first_ == nullptr || key == s_.profiles.selected()) first_ = &a;
    }
    auto &add = tiles_->add<ProfileAvatar>("Add", "+", -1, [this](Ui &ui) { add_profile(ui); }, size);
    add.name = "profiles.add";
    add.accessible_label = "Add profile";
}

void ProfilesScreen::add_profile(Ui &ui) {
    ask_profile_name(ui, "New profile", "", [this](Ui &u, const std::string &name) {
        if (name.empty()) return;
        const int key = s_.profiles.add(name).key_index;
        save();
        WNK_LOGI(kCat, "profiles: added %d", key);
        rebuild();
        for (const auto &v : tiles_->children()) {
            if (v->name == "profiles.profile." + std::to_string(key)) u.focus(v.get());
        }
    });
}

void ProfilesScreen::choose(Ui &ui, int key_index) {
    const profiles::Profile *p = s_.profiles.find(key_index);
    if (p == nullptr) return;
    unlock(ui, key_index, [this, key_index](Ui &u) {
        auto chosen = on_chosen_;
        const bool startup = startup_;
        close_pin(u);
        s_.router->switch_profile(u, key_index);  // pops this screen
        if (startup && chosen) chosen(u);
    });
}

void ProfilesScreen::open_pin(Ui &ui, int key_index, const std::string &prompt, const std::string &hint, PinDone done) {
    pin_for_ = key_index;
    pin_done_ = std::move(done);
    pin_->clear(hint);
    pin_->set_prompt(prompt);
    show_tiles(false);
    pin_->set_visible(true);
    if (pin_->first_key()) ui.focus(pin_->first_key());
}

void ProfilesScreen::unlock(Ui &ui, int key_index, std::function<void(Ui &)> then) {
    const profiles::Profile *p = s_.profiles.find(key_index);
    if (p == nullptr) return;
    if (!p->locked()) return then(ui);
    open_pin(ui, key_index, "Enter the PIN for " + p->name, "", [this, key_index, then = std::move(then)](Ui &u, const std::string &pin) {
        // The PIN itself is never logged or shown.
        if (s_.profiles.check_pin(key_index, pin)) then(u);
        else pin_->show_error("Wrong PIN. Try again.");
    });
}

// Twice: the fourth digit submits, so a slip could not be taken back.
void ProfilesScreen::set_new_pin(Ui &ui, int key_index) {
    open_pin(ui, key_index, "Choose a new PIN", "Four digits, asked when this profile is chosen.", [this, key_index](Ui &u, const std::string &first) {
        open_pin(u, key_index, "Enter the new PIN again", "", [this, key_index, first](Ui &v, const std::string &pin) {
            if (pin != first) {
                set_new_pin(v, key_index);
                pin_->show_error("The two PINs were different. Try again.");
                return;
            }
            if (!s_.profiles.set_pin(key_index, pin)) return pin_->show_error("The PIN could not be set.");
            save();
            rebuild();
            close_pin(v);
            v.toast("PIN set.");
        });
    });
}

void ProfilesScreen::show_tiles(bool on) {
    for (View *v : {static_cast<View *>(title_), static_cast<View *>(hint_), static_cast<View *>(tiles_), static_cast<View *>(manage_), hills_})
        v->set_visible(on);
}

void ProfilesScreen::close_pin(Ui &ui) {
    if (pin_for_ < 0) return;
    const int key = pin_for_;
    pin_for_ = -1;
    pin_done_ = {};
    pin_->clear();
    pin_->set_visible(false);
    show_tiles(true);
    for (const auto &v : tiles_->children()) {
        if (v->name == "profiles.profile." + std::to_string(key)) ui.focus(v.get());
    }
}


void ProfilesScreen::edit(Ui &ui, int key_index) {
    const profiles::Profile *p = s_.profiles.find(key_index);
    if (p == nullptr) return;
    auto d = std::make_unique<GlassDialog>(p->name);
    Dialog *dlg = d.get();
    auto add = [&](const std::string &text, const std::string &icon, std::function<void(Ui &)> fn, const std::string &id) {
        d->body().add<SheetRow>(text, "", [dlg, fn](Ui &u) {
            dlg->dismiss(u);
            fn(u);
        }).set_icon(icon).name = "profiles.edit." + id;
    };
    add("Rename", "edit", [this, key_index](Ui &u) {
        const profiles::Profile *q = s_.profiles.find(key_index);
        ask_profile_name(u, "Rename profile", q ? q->name : "", [this, key_index](Ui &v, const std::string &name) {
            if (s_.profiles.rename(key_index, name)) save();
            rebuild();
            if (first_) v.focus(first_);
        });
    }, "rename");
    add("Colour", "", [this, key_index](Ui &u) {
        choose_profile_colour(u, s_, key_index, [this](Ui &) { rebuild(); });
    }, "colour");
    // Changing or removing a PIN asks for the current one first.
    add(p->locked() ? "Change PIN" : "Set a PIN", "lock", [this, key_index](Ui &u) {
        unlock(u, key_index, [this, key_index](Ui &v) { set_new_pin(v, key_index); });
    }, "pin");
    if (p->locked()) {
        add("Remove PIN", "", [this, key_index](Ui &u) {
            unlock(u, key_index, [this, key_index](Ui &v) {
                s_.profiles.set_pin(key_index, "");
                save();
                rebuild();
                close_pin(v);
                v.toast("PIN removed.");
            });
        }, "unpin");
    }
    if (key_index != 0) {
        add("Delete profile", "trash", [this, key_index](Ui &u) {
            unlock(u, key_index, [this, key_index](Ui &v) {
                const bool was_current = s_.profiles.selected() == key_index;
                if (was_current) s_.router->switch_profile(v, 0, false);  // stay here
                s_.profiles.remove(key_index);
                save();
                s_.settings->erase_profile(key_index);
                s_.library->erase_profile(key_index);
                WNK_LOGI(kCat, "profiles: deleted %d", key_index);
                rebuild();
                close_pin(v);
                if (first_) v.focus(first_);
            });
        }, "delete");
    }
    d->add_button("Close");
    ui.show_dialog(std::move(d));
}

}  // namespace csweb::ui
