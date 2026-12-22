// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/glass_dialog.hpp"

#include "ui/theme/theme.hpp"
#include "ui/widgets/pill_button.hpp"

#include <algorithm>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr float kCorner = 56;
constexpr float kMargin = 40;  // between the card and the screen's edges
constexpr float kEdge = 8;     // around a list, so a focused row is not clipped
constexpr float kSlide = 120;  // the panel comes in from this far to the right
constexpr float kPanelGap = 22;  // between the title, the message, the body and the buttons
constexpr float kBodyGap = 16;   // between the body's parts: the kit's Dialog makes its body Column(16)
}  // namespace

// The kit's Dialog adds its panel (a Column) first, and in it the title, the message, the body and the
// button row, in that order.
GlassDialog::GlassDialog(std::string title, std::string message) : Dialog(std::move(title), std::move(message)) {
    View &panel = *children().front();
    panel.set_width(Dim::fixed(kPanelWidth));
    panel.set_padding({kPadding - kEdge, 48, kPadding - kEdge, 44});
    static_cast<Box &>(panel).set_gap(kPanelGap);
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

void GlassDialog::set_title_size(float size) {
    for (const auto &c : children().front()->children()) {
        if (auto *l = dynamic_cast<Label *>(c.get())) {
            l->set_font_size(size);
            return;
        }
    }
}

bool GlassDialog::on_action(Ui &ui, const wnk::input::ActionEvent &e) {
    return (on_key && on_key(ui, e)) || Dialog::on_action(ui, e);
}

Button &GlassDialog::add_button(std::string text, ClickHandler on_click) {
    View &row = *children().front()->children().back();
    return row.add<PillButton>(std::move(text), "", PillButton::Style::Glass, [this, on_click](Ui &ui) {
        // Dismiss first: the handler may open another dialog, which must end up on top.
        dismiss(ui);
        if (on_click) on_click(ui);
    }, 80);
}

// The panel's height as its parts would have it, at most the room. A body that fills is measured part by
// part (the panel's column, at the room's size, would give it all that is left): what does not fill at its
// own height, and a list that fills at the height of all its rows.
float GlassDialog::natural_height(Ui &ui, wnk::Size room, bool fills) {
    View &panel = *children().front();
    if (!fills) return std::min(panel.measure(ui, room).h, room.h);
    const wnk::Size inner{room.w - panel.padding().horizontal(), room.h - panel.padding().vertical()};
    const wnk::Size body_inner{inner.w - body().padding().horizontal(), inner.h - body().padding().vertical()};
    float h = panel.padding().vertical();
    int shown = 0;
    for (const auto &part : panel.children()) {
        if (!part->visible()) continue;
        ++shown;
        if (part.get() != &body()) {
            h += part->measure(ui, inner).h;
            continue;
        }
        h += body().padding().vertical();
        int rows = 0;
        for (const auto &v : body().children()) {
            if (!v->visible()) continue;
            ++rows;
            if (v->height().kind != Dim::Fill) {
                h += v->measure(ui, body_inner).h;
                continue;
            }
            // The scrolling list itself, or a row with one in it.
            const View *list = v.get();
            if (dynamic_cast<const ScrollView *>(list) == nullptr) {
                const View *inside = nullptr;
                for (const auto &c : v->children()) if (dynamic_cast<const ScrollView *>(c.get()) != nullptr) inside = c.get();
                list = inside;
            }
            if (list == nullptr || list->children().empty()) return room.h;
            const float w = body_inner.w - v->padding().horizontal();
            h += list->children().front()->measure(ui, {w, 100000}).h + v->padding().vertical();
        }
        h += kBodyGap * static_cast<float>(std::max(0, rows - 1));
    }
    h += kPanelGap * static_cast<float>(std::max(0, shown - 1));
    return std::min(h, room.h);
}

bool GlassDialog::asks() const { return const_cast<GlassDialog *>(this)->body().children().empty(); }

void GlassDialog::layout_content(Ui &ui, const wnk::Rect &c) {
    View &panel = *children().front();
    bool fills = false;
    for (const auto &v : body().children()) fills = fills || (v->visible() && v->height().kind == Dim::Fill);
    const wnk::Size room{std::min(panel.width().value, c.w - kMargin * 2), c.h - kMargin * 2};
    // Set only when it changes: setting it asks for another layout, and one asked for on every layout
    // never settles (every frame then re-measured every row: about a second a key on the TV).
    const Dim body_height = fills ? Dim::fill() : Dim::automatic();
    if (body().height().kind != body_height.kind) body().set_height(body_height);
    const float h = natural_height(ui, room, fills);
    // A question in the middle of the screen; a list or a form down the right side.
    if (asks() || centred) {
        panel.layout(ui, {c.x + (c.w - room.w) * 0.5f, c.y + (c.h - h) * 0.5f, room.w, h});
        return;
    }
    // From the top, so a list that changes while it is open does not move its title.
    panel.layout(ui, {c.x + c.w - room.w - kMargin, c.y + kMargin, room.w, h});
}

void GlassDialog::update(Ui &ui, float dt) {
    Dialog::update(ui, dt);  // fades the panel in
    View &panel = *children().front();
    if (asks() || centred) panel.set_translation({0, 0});
    else panel.set_translation({(1 - panel.opacity()) * kSlide, 0});
}

void GlassDialog::draw(Ui &ui) {
    const View &panel = *children().front();
    const float t = panel.opacity();
    const Theme &th = ui.theme();
    ui.renderer().fill_rect(frame(), ui.fade(th.scrim.with_alpha(th.scrim.a * t)));
    const wnk::Rect f = panel.frame();
    ui.renderer().fill_rect({f.x + panel.translation().x, f.y, f.w, f.h}, ui.fade(theme::kPanel.with_alpha(t)), kCorner);
}

void style_field(View &field) {
    field.set_background(wnk::render::kTransparent, 30);
    field.set_padding(Insets::xy(34, 22));
}

void style_form_rows(View &list) {
    for (const auto &v : list.children()) {
        if (!v->focusable() || dynamic_cast<PillButton *>(v.get()) != nullptr) continue;
        v->set_background(wnk::render::kTransparent, 30);
        v->set_padding(Insets::xy(34, 25));
    }
}

}  // namespace csweb::ui
