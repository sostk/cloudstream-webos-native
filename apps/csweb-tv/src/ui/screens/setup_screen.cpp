// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/screens/setup_screen.hpp"

#include "profiles/profiles.hpp"
#include "ui/screens/profiles_screen.hpp"
#include "ui/theme/theme.hpp"
#include "ui/widgets/glass_dialog.hpp"
#include "ui/widgets/icons.hpp"
#include "ui/widgets/cloud_hills.hpp"
#include "ui/widgets/pill_button.hpp"
#include "ui/widgets/sheet_row.hpp"
#include "ui/widgets/profile_avatar.hpp"

#include "wnk/log.hpp"

#include <algorithm>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr const char *kCat = "csweb";
const char *const kStepNames[] = {"Welcome", "Who's watching", "Ready"};
constexpr int kSteps = 3;
constexpr float kGap = 16;

// The numbered steps at the right: those reached so far in the accent colour.
class StepIndicator : public View {
 public:
    explicit StepIndicator(const int &step) : step_(step) {}

 protected:
    wnk::Size measure_content(Ui &, wnk::Size) override { return {500, kSteps * 98.0f}; }
    void draw(Ui &ui) override {
        auto &r = ui.renderer();
        const wnk::Rect f = frame();
        for (int i = 0; i < kSteps; i++) {
            const float y = f.y + i * 98.0f;
            const bool reached = i <= step_;
            r.fill_rect({f.x, y, 76, 72}, ui.fade(reached ? theme::kAccent : theme::kSurfaceRaised), 24);
            const std::string n = std::to_string(i + 1);
            const wnk::render::TextStyle ns{ui.theme().bold, 36, ui.fade(reached ? theme::kOnAccent : theme::kText)};
            r.draw_text(ns, {f.x + 38 - r.measure_text(ns, n) * 0.5f, y + (72 - r.line_height(ns)) * 0.5f + r.ascent(ns)}, n);
            const wnk::render::TextStyle ls{ui.theme().bold, 38, ui.fade(i == step_ ? theme::kText : theme::kTextSecondary)};
            r.draw_text(ls, {f.x + 100, y + (72 - r.line_height(ls)) * 0.5f + r.ascent(ls)}, kStepNames[i]);
        }
    }

 private:
    const int &step_;
};
}  // namespace

SetupScreen::SetupScreen(app::Services &s, std::function<void(Ui &, bool)> done)
    : Screen("Setup"), s_(s), done_(std::move(done)) {
    name = "setup";
    set_background(theme::kBackground);
    add<CloudHills>();
    auto &page = add<Column>(34);
    page.set_width(Dim::fill()).set_height(Dim::fill());
    page.set_padding({theme::kSafeX + 40, 64, theme::kSafeX, 0});
    auto &logo = page.add<IconView>(asset_url("brand/logo-bright.png"));
    logo.set_size(260, 124);
    main_ = &page.add<Column>(28);
    main_->set_width(Dim::fill());
    auto &steps = add<Column>(0);
    steps.set_padding({1400, 330, 0, 0});
    steps.add<StepIndicator>(step_);
    show_step(nullptr, 0);
}

void SetupScreen::on_show(Ui &ui) {
    Screen::on_show(ui);
    if (first_) ui.focus(first_);
}

bool SetupScreen::on_back(Ui &ui) {
    if (step_ > 0) {
        show_step(&ui, step_ - 1);
        return true;
    }
    if (s_.ctx) s_.ctx->quit("back on setup");  // the setup is the first screen
    return true;
}

void SetupScreen::show_step(Ui *ui, int step) {
    step_ = step;
    main_->clear_children();
    first_ = nullptr;
    if (step == 0) build_welcome();
    else if (step == 1) build_profiles();
    else build_finish();
    if (ui && first_) ui->focus(first_);
}

void SetupScreen::build_welcome() {
    main_->add<Label>("Welcome to CloudStream", TextRole::Title).set_font_size(theme::kHero).set_bold(true).set_max_lines(2).set_width(Dim::fixed(1150));
    main_->add<Label>("This app comes with no content of its own. Everything you browse comes from extensions in "
                      "repositories you choose to add. Only add sources you trust and are allowed to use.")
        .set_font_size(36)
        .set_max_lines(5)
        .set_width(Dim::fixed(1080));
    main_->add<Label>("Next, add the people who watch on this TV.")
        .set_color(theme::kTextSecondary)
        .set_font_size(theme::kBody);
    auto &buttons = main_->add<wnk::ui::Row>(16);
    buttons.set_padding({0, 8, 0, 0});
    auto &go = buttons.add<PillButton>("Get started", "chevron-right", PillButton::Style::Primary,
                                       [this](Ui &ui) { show_step(&ui, 1); }, theme::kPillH);
    go.name = "setup.start";
    first_ = &go;
}

void SetupScreen::build_profiles() {
    main_->add<Label>("Who's watching?", TextRole::Title).set_font_size(theme::kHero).set_bold(true).set_width(Dim::fixed(1150));
    main_->add<Label>("Add everyone who watches on this TV. Each profile keeps its own library, continue watching, "
                      "home source and searches. Choose a profile to rename it or change its colour.")
        .set_font_size(36)
        .set_max_lines(4)
        .set_width(Dim::fixed(1080));
    auto &row = main_->add<wnk::ui::Row>(kGap);
    row.set_padding({0, 10, 0, 0});
    // Up to eight and Add, beside the steps while they are few.
    const size_t tiles = s_.profiles.all().size() + (s_.profiles.all().size() < 8 ? 1 : 0);
    const float size = std::min(200.0f, ProfileAvatar::fitting(tiles, kGap, 1640));
    row.set_focus_scope();
    View *focus = nullptr;
    for (const auto &p : s_.profiles.all()) {
        const int key = p.key_index;
        auto &a = row.add<ProfileAvatar>(p.name, profiles::initials(p.name), p.image_index,
                                         [this, key](Ui &ui) { edit_profile(ui, key); }, size);
        a.name = "setup.profile." + std::to_string(key);
        if (focus == nullptr || key == focus_key_) focus = &a;
    }
    if (s_.profiles.all().size() < 8) {
        auto &add = row.add<ProfileAvatar>("Add", "+", -1, [this](Ui &ui) { add_profile(ui); }, size);
        add.name = "setup.add";
        add.accessible_label = "Add profile";
    }
    auto &buttons = main_->add<wnk::ui::Row>(16);
    buttons.set_padding({0, 10, 0, 0});
    auto &next = buttons.add<PillButton>("Continue", "chevron-right", PillButton::Style::Primary,
                                         [this](Ui &ui) { show_step(&ui, 2); }, theme::kPillH);
    next.name = "setup.continue";
    buttons.add<PillButton>("Back", "back", PillButton::Style::Glass, [this](Ui &ui) { show_step(&ui, 0); }, theme::kPillH).name =
        "setup.back";
    first_ = focus_key_ >= 0 && focus ? focus : &next;
    focus_key_ = -1;
}

void SetupScreen::build_finish() {
    main_->add<Label>("You're all set", TextRole::Title).set_font_size(theme::kHero).set_bold(true).set_width(Dim::fixed(1150));
    main_->add<Label>("To start browsing, add a repository of extensions and install the ones you want. You can do it "
                      "now, or later from Settings > Extensions.")
        .set_font_size(36)
        .set_max_lines(4)
        .set_width(Dim::fixed(1080));
    const size_t n = s_.profiles.all().size();
    if (n > 1) {
        main_->add<Label>("When the app starts, it will ask who's watching.")
            .set_color(theme::kTextMuted)
            .set_font_size(theme::kLabel);
    }
    auto &buttons = main_->add<wnk::ui::Row>(16);
    buttons.set_padding({0, 8, 0, 0});
    auto &ext = buttons.add<PillButton>("Open extensions", "extensions", PillButton::Style::Primary,
                                        [this](Ui &ui) { finish(ui, true); }, theme::kPillH);
    ext.name = "setup.extensions";
    buttons.add<PillButton>("Go to Home", "", PillButton::Style::Glass, [this](Ui &ui) { finish(ui, false); }, theme::kPillH).name =
        "setup.home";
    first_ = &ext;
}

void SetupScreen::edit_profile(Ui &ui, int key_index) {
    const profiles::Profile *p = s_.profiles.find(key_index);
    if (p == nullptr) return;
    auto d = std::make_unique<GlassDialog>(p->name);
    Dialog *dlg = d.get();
    auto add = [&](const std::string &text, const std::string &icon, std::function<void(Ui &)> fn, const std::string &id) {
        d->body().add<SheetRow>(text, "", [dlg, fn](Ui &u) {
            dlg->dismiss(u);
            fn(u);
        }).set_icon(icon).name = "setup.edit." + id;
    };
    add("Rename", "edit", [this, key_index](Ui &u) {
        const profiles::Profile *q = s_.profiles.find(key_index);
        ask_profile_name(u, "Rename profile", q ? q->name : "", [this, key_index](Ui &v, const std::string &name) {
            if (s_.profiles.rename(key_index, name)) {
                s_.settings->set(settings::kProfiles, s_.profiles.to_json());
                s_.profile_changed.emit();
            }
            focus_key_ = key_index;
            show_step(&v, 1);
        });
    }, "rename");
    add("Colour", "", [this, key_index](Ui &u) {
        choose_profile_colour(u, s_, key_index, [this, key_index](Ui &v) {
            focus_key_ = key_index;
            show_step(&v, 1);
        });
    }, "colour");
    if (key_index != 0) {
        add("Remove", "trash", [this, key_index](Ui &u) {
            if (s_.profiles.selected() == key_index) s_.router->switch_profile(u, 0, false);
            s_.profiles.remove(key_index);
            s_.settings->set(settings::kProfiles, s_.profiles.to_json());
            s_.settings->erase_profile(key_index);
            s_.library->erase_profile(key_index);
            show_step(&u, 1);
        }, "remove");
    }
    d->add_button("Close");
    ui.show_dialog(std::move(d));
}

void SetupScreen::add_profile(Ui &ui) {
    ask_profile_name(ui, "New profile", "", [this](Ui &u, const std::string &name) {
        if (name.empty()) return;
        const int key = s_.profiles.add(name).key_index;
        s_.settings->set(settings::kProfiles, s_.profiles.to_json());
        WNK_LOGI(kCat, "setup: added profile %d", key);
        focus_key_ = key;
        show_step(&u, 1);
    });
}

void SetupScreen::finish(Ui &ui, bool open_extensions) {
    s_.settings->set(settings::kSetupDone, true);
    WNK_LOGI(kCat, "setup: done (%zu profiles)", s_.profiles.all().size());
    if (auto done = std::move(done_)) {
        done_ = nullptr;
        done(ui, open_extensions);
    }
}

}  // namespace csweb::ui
