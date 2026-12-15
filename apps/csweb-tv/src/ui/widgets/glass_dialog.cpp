// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/glass_dialog.hpp"

#include "ui/theme/theme.hpp"
#include "ui/widgets/pill_button.hpp"

#include <algorithm>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr float kCorner = 72;
constexpr float kEdge = 8;     // around a list, so a focused row is not clipped
constexpr float kSlide = 120;  // the panel comes in from this far to the right
}  // namespace

// The kit's Dialog adds its panel (a Column) first, and in it the title, the message, the body and the
// button row, in that order.
GlassDialog::GlassDialog(std::string title, std::string message) : Dialog(std::move(title), std::move(message)) {
    View &panel = *children().front();
    panel.set_width(Dim::fixed(kPanelWidth));
    panel.set_padding({kPadding - kEdge, 60, kPadding - kEdge, 56});
    static_cast<Box &>(panel).set_gap(22);
    bool titled = false;
    for (const auto &c : panel.children()) {
        if (auto *l = dynamic_cast<Label *>(c.get())) {
            l->set_padding({kEdge, 0, kEdge, 0});
            if (!titled) l->set_font_size(60).set_bold(true);
            else l->set_color(theme::kTextSecondary).set_font_size(theme::kLabel);
        }
        titled = true;  // (an empty title has no label; then the message is the heading)
    }
    body().set_padding({kEdge, 0, kEdge, 0});
    body().set_width(Dim::fill());
    panel.children().back()->set_padding({kEdge, 10, 0, 6});
}

Column &GlassDialog::add_list(float gap) {
    body().set_padding({});
    auto &scroll = body().add<ScrollView>();
    scroll.set_width(Dim::fill()).set_height(Dim::fill());
    scroll.margin = 120;
    auto &list = scroll.add<Column>(gap);
    list.set_width(Dim::fill()).set_padding(Insets::all(kEdge));
    return list;
}

void GlassDialog::set_panel_width(float width) { children().front()->set_width(Dim::fixed(width)); }

Button &GlassDialog::add_button(std::string text, ClickHandler on_click) {
    View &row = *children().front()->children().back();
    return row.add<PillButton>(std::move(text), "", PillButton::Style::Glass, [this, on_click](Ui &ui) {
        // Dismiss first: the handler may open another dialog, which must end up on top.
        dismiss(ui);
        if (on_click) on_click(ui);
    }, 80);
}

void GlassDialog::layout_content(Ui &ui, const wnk::Rect &c) {
    View &panel = *children().front();
    // With something to choose from, the buttons stay at the bottom; a question keeps them under it.
    bool long_body = false;
    for (const auto &v : body().children()) long_body = long_body || (v->visible() && v->height().kind == Dim::Fill);
    body().set_height(long_body ? Dim::fill() : Dim::automatic());
    const float w = std::min(panel.width().value, c.w);
    panel.layout(ui, {c.x + c.w - w, c.y, w, c.h});
}

void GlassDialog::update(Ui &ui, float dt) {
    Dialog::update(ui, dt);  // fades the panel in
    View &panel = *children().front();
    panel.set_translation({(1 - panel.opacity()) * kSlide, 0});
}

void GlassDialog::draw(Ui &ui) {
    const View &panel = *children().front();
    const float t = panel.opacity();
    const Theme &th = ui.theme();
    ui.renderer().fill_rect(frame(), ui.fade(th.scrim.with_alpha(th.scrim.a * t)));
    // Reaches past the right edge, so only its left corners are round.
    const wnk::Rect f = panel.frame();
    ui.renderer().fill_rect({f.x + panel.translation().x, f.y, f.w + kCorner + kSlide, f.h}, ui.fade(theme::kPanel.with_alpha(t)), kCorner);
}

void style_form_rows(View &list) {
    for (const auto &v : list.children()) {
        if (!v->focusable() || dynamic_cast<PillButton *>(v.get()) != nullptr) continue;
        v->set_background(wnk::render::kTransparent, 30);
        v->set_padding(Insets::xy(34, 25));
    }
}

}  // namespace csweb::ui
