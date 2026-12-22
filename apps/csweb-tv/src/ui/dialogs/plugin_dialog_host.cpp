// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/dialogs/plugin_dialog_host.hpp"

#include "plugins/dialog_image.hpp"
#include "ui/theme/theme.hpp"
#include "ui/widgets/glass_dialog.hpp"
#include "ui/widgets/pill_button.hpp"
#include "ui/widgets/sheet_row.hpp"

#include "wnk/log.hpp"
#include "wnk/render/font.hpp"
#include "wnk/ui/forms.hpp"

#include <algorithm>
#include <memory>

namespace csweb::ui {

using namespace wnk::ui;
using nlohmann::json;

namespace {
constexpr float kScreenWidth = 1200;  // a plugin's settings screen: two thirds of the 1920 px screen

std::string text_of(const json &j, const char *key) {
    auto it = j.find(key);
    return it != j.end() && it->is_string() ? it->get<std::string>() : std::string();
}
bool bool_of(const json &j, const char *key, bool def) {
    auto it = j.find(key);
    return it != j.end() && it->is_boolean() ? it->get<bool>() : def;
}
int int_of(const json &j, const char *key) {
    auto it = j.find(key);
    return it != j.end() && it->is_number_integer() ? it->get<int>() : 0;
}
// The views built from a description are named after their keys, so focus can follow a redraw.
std::string view_name(const std::string &key) { return "plugin.dialog.v." + key; }
// A list that fades out where more of it is scrolled away, into the panel's own colour.
class FadingScroll : public ScrollView {
 protected:
    void draw_over(Ui &ui) override {
        const wnk::Rect f = frame();
        constexpr int kSteps = 10;
        constexpr float kStep = 5;
        const bool above = scroll_offset().y > 2, below = scroll_offset().y < max_scroll() - 2;
        for (int i = 0; i < kSteps; i++) {
            const auto c = ui.fade(theme::kPanel.with_alpha(1 - static_cast<float>(i) / kSteps));
            if (above) ui.renderer().fill_rect({f.x, f.y + static_cast<float>(i) * kStep, f.w, kStep}, c);
            if (below) ui.renderer().fill_rect({f.x, f.y + f.h - static_cast<float>(i + 1) * kStep, f.w, kStep}, c);
            if (i == 0 && above) ui.renderer().fill_rect({f.x, f.y - 2, f.w, 4}, c);  // and the pixel the clip rounds out
            if (i == 0 && below) ui.renderer().fill_rect({f.x, f.y + f.h - 2, f.w, 4}, c);
        }
    }
};
View *find_named(View *v, const std::string &name) {
    if (v->name == name) return v;
    for (const auto &c : v->children()) {
        if (View *f = find_named(c.get(), name)) return f;
    }
    return nullptr;
}
}  // namespace

void PluginDialogHost::handle(Ui &ui, const json &e) {
    const std::string ev = e.value("event", "");
    if (ev == "toast") {
        ui.toast(text_of(e, "text"), bool_of(e, "long", false) ? 3500 : 2000);
    } else if (ev == "dialog") {
        if (!bool_of(e, "answerable", true)) return;
        show(ui, e);
    } else if (ev == "dialog_closed") {
        if (current_ != nullptr && e.value("dialog", 0) == current_id_) close_current(ui);
    } else if (ev == "open_url") {
        show_link(ui, text_of(e, "url"));
    }
}

// A plugin asked to open a web page (a login page). The TV cannot hand it to a phone, so the viewer is
// shown the link to open there. The link may carry a login code: it is shown, never logged.
void PluginDialogHost::show_link(Ui &ui, const std::string &url) {
    if (url.rfind("https://", 0) != 0 && url.rfind("http://", 0) != 0) return;
    WNK_LOGI("csweb", "plugin asked to open a web page (shown to the viewer)");
    ui.toast("Open this on your phone or computer: " + url, 8000);
}

void PluginDialogHost::close_current(Ui &ui) {
    if (current_ == nullptr) return;
    answered_ = true;  // closed by the plugin: nothing to answer
    Dialog *d = current_;
    current_ = nullptr;
    d->dismiss(ui);
}

void PluginDialogHost::answer(int dialog, json extra) {
    json a = std::move(extra);
    json fields = json::object();
    for (const auto &f : fields_) {
        if (f.changed && !f.changed()) continue;
        fields[f.key] = f.value();
    }
    // What was done, never what was typed.
    WNK_LOGI("csweb", "plugin dialog %d answered: %s, %zu fields", dialog,
             a.contains("button") ? a["button"].get<std::string>().c_str() : a.contains("click") ? "click" : "item", fields.size());
    if (!fields.empty()) a["fields"] = std::move(fields);
    answered_ = true;
    runtime_.answer_dialog(dialog, std::move(a));
}

void PluginDialogHost::show(Ui &ui, const json &d) {
    const int id = d.value("dialog", 0);
    const bool cancelable = bool_of(d, "cancelable", true);
    const std::string heading = text_of(d, "title") + '\n' + text_of(d, "message");
    if (current_ != nullptr && id == current_id_ && heading == current_heading_) {
        // The same dialog described again, after an answer or because the plugin changed it: redrawn in
        // place, focus kept on the view with the same key (else the dialog's first focusable).
        View *f = ui.focused();
        const std::string focus = f != nullptr && ui.has_focus_within(current_) ? f->name : std::string();
        answered_ = false;
        current_->back_dismisses = cancelable;
        fill(ui, *current_, d, id);
        View *again = focus.empty() ? nullptr : find_named(current_, focus);
        if (again == nullptr || !ui.focus(again)) ui.focus_within(current_);
        return;
    }
    if (current_ != nullptr) close_current(ui);  // a new dialog
    ui.clear_toast(kOpeningSettings);             // it is open
    answered_ = false;
    WNK_LOGI("csweb", "plugin dialog %d (%s)", id, text_of(d, "stage").c_str());
    auto dialog = std::make_unique<GlassDialog>(text_of(d, "title"), text_of(d, "message"));
    // Centred, as Android shows a plugin's dialog; a whole screen of settings (a view) gets the room it
    // was designed for, a list or a question keeps the app's dialog width.
    dialog->centred = true;
    const bool screen = d.contains("view") && d["view"].is_object();
    dialog->set_panel_width(screen ? kScreenWidth : GlassDialog::kPanelWidth);
    content_width_ = GlassDialog::content_width(screen ? kScreenWidth : GlassDialog::kPanelWidth);
    Dialog *dlg = dialog.get();
    dlg->back_dismisses = cancelable;
    fill(ui, *dlg, d, id);
    dlg->on_dismiss = [this, id, dlg](Ui &) {
        if (current_ == dlg) current_ = nullptr;
        if (!answered_ && dlg->back_dismisses) runtime_.answer_dialog(id, {{"button", "cancel"}});
    };
    current_ = dlg;
    current_id_ = id;
    current_heading_ = heading;
    ui.show_dialog(std::move(dialog));
}

void PluginDialogHost::fill(Ui &ui, Dialog &dlg, const json &d, int id) {
    fields_.clear();
    needs_heading_ = text_of(d, "title").empty() && text_of(d, "message").empty();
    dlg.body().clear_children();
    auto &scroll = dlg.body().add<FadingScroll>();
    scroll.set_width(Dim::fill());
    scroll.margin = 120;
    auto &body = scroll.add<Column>(14);
    body.set_width(Dim::fill()).set_padding(Insets::all(8));
    if (auto v = d.find("view"); v != d.end() && v->is_object()) build(ui, body, *v, id);
    if (auto items = d.find("items"); items != d.end() && items->is_array()) {
        const std::string choice = d.value("choice", "items");
        std::vector<int> checked;
        if (choice == "single" && d.contains("checkedItem") && d["checkedItem"].is_number_integer()) {
            checked.push_back(d["checkedItem"].get<int>());
        } else if (choice == "multiple" && d.contains("checkedItems") && d["checkedItems"].is_array()) {
            const auto &ci = d["checkedItems"];
            for (size_t i = 0; i < ci.size(); i++) {
                if (ci[i].is_boolean() && ci[i].get<bool>()) checked.push_back(static_cast<int>(i));
            }
        }
        for (size_t i = 0; i < items->size(); i++) {
            const bool on = std::find(checked.begin(), checked.end(), static_cast<int>(i)) != checked.end();
            const std::string text = (*items)[i].is_string() ? (*items)[i].get<std::string>() : std::string();
            auto &item = body.add<PillButton>(text, on ? "check" : "", PillButton::Style::Glass, [this, id, i](Ui &) {
                answer(id, {{"item", i}});
            }, 84);
            item.name = "plugin.dialog.item." + std::to_string(i);
        }
    }
    // A scroll area filling the panel only for content: a plain message dialog (PlayFy's "Restart Required")
    // keeps its buttons under its text.
    const bool has_content = !body.children().empty();
    scroll.set_height(has_content ? Dim::fill() : Dim::fixed(0));
    scroll.set_visible(has_content);
    // The plugin's buttons answer, then close. Not Dialog::add_button: it dismisses before its handler
    // runs, and a dismissal not preceded by an answer is a cancel.
    if (auto b = d.find("buttons"); b != d.end() && b->is_object()) {
        auto &row = dlg.body().add<wnk::ui::Row>(16);
        row.set_padding({8, 16, 0, 0});  // in line with the list, which keeps this much around its rows
        Dialog *dp = &dlg;
        for (const char *which : {"negative", "neutral", "positive"}) {
            const std::string text = text_of(*b, which);
            if (text.empty()) continue;
            const std::string button = which;
            auto &pb = row.add<PillButton>(text, "", std::string(which) == "positive" ? PillButton::Style::Primary : PillButton::Style::Glass,
                                           [this, id, button, dp](Ui &u) {
                                               answer(id, {{"button", button}});
                                               dp->dismiss(u);
                                           }, 84);
            pb.name = std::string("plugin.dialog.") + which;
        }
    }
}


namespace {
bool is_switch(const std::string &t) { return t == "switch" || t == "checkbox" || t == "toggle"; }

// The one unnamed switch or tick `v` is, or is a box around; null for anything else.
const json *lone_switch(const json &v) {
    if (!v.is_object()) return nullptr;
    if (is_switch(text_of(v, "type"))) return text_of(v, "text").empty() ? &v : nullptr;
    const auto c = v.find("children");
    if (c == v.end() || !c->is_array()) return nullptr;
    const json *found = nullptr;
    for (const auto &child : *c) {
        if (text_of(child, "type") == "space") continue;
        if (found != nullptr) return nullptr;
        found = lone_switch(child);
        if (found == nullptr) return nullptr;
    }
    return found;
}

// The texts of a label or of a box of nothing but labels, into `out`; false for anything else.
bool only_texts(const json &v, std::vector<std::string> *out) {
    const std::string type = text_of(v, "type");
    if (type == "label") {
        if (!text_of(v, "text").empty()) out->push_back(text_of(v, "text"));
        return true;
    }
    const auto c = v.find("children");
    if (c == v.end() || !c->is_array()) return false;
    for (const auto &child : *c) {
        if (text_of(child, "type") != "space" && !only_texts(child, out)) return false;
    }
    return true;
}

// A row that is a setting's name (and explanation) beside its switch, as that one control, named: the
// whole row takes focus and turns it. Null when the row holds anything more.
json named_switch(const json &children) {
    const json *control = nullptr;
    std::vector<std::string> texts;
    for (const auto &c : children) {
        if (!c.is_object() || text_of(c, "type") == "space") continue;
        if (const json *s = lone_switch(c)) {
            if (control != nullptr) return nullptr;
            control = s;
        } else if (!only_texts(c, &texts)) {
            return nullptr;
        }
    }
    if (control == nullptr || texts.empty()) return nullptr;
    json out = *control;
    out["text"] = texts.front();
    std::string detail;
    for (size_t i = 1; i < texts.size(); i++) detail += (i > 1 ? "  " : "") + texts[i];
    if (!detail.empty()) out["detail"] = detail;
    return out;
}

bool is_short(const std::string &text) { return wnk::render::decode_utf8(text).size() <= 32; }

// A label and a button and nothing else: a screen's heading and what its corner does.
bool is_header(const json &children) {
    std::string types;
    for (const auto &c : children) {
        if (const std::string t = text_of(c, "type"); t != "space") types += t + " ";
    }
    return types == "label button ";
}

// Whether a row reads as one entry of a list, a text with its controls, to be drawn on a card. Not a
// screen's heading beside its Back and Save, nor a line of buttons, nor a line of text.
bool is_entry(const json &children) {
    bool text = false, control = false;
    for (const auto &c : children) {
        const std::string type = text_of(c, "type");
        if (type == "label" && int_of(c, "size") >= 18) return false;
        text |= type == "label" || type == "column";
        control |= type == "button" || lone_switch(c) != nullptr;
    }
    return text && control;
}

bool starts_with_control(const json &v) {
    const std::string type = text_of(v, "type");
    if (type == "button" || is_switch(type)) return true;
    if (const auto c = v.find("children"); c != v.end() && c->is_array()) {
        for (const auto &child : *c) {
            if (text_of(child, "type") != "space") return type == "row" ? is_entry(*c) : starts_with_control(child);
        }
    }
    return false;
}

// A short text right above controls, not a heading: the name of a section.
bool is_section(const json &children, size_t i) {
    const json &v = children[i];
    if (text_of(v, "type") != "label" || int_of(v, "size") >= 18) return false;
    if (!is_short(text_of(v, "text"))) return false;
    size_t next = i + 1;
    while (next < children.size() && text_of(children[next], "type") == "space") next++;
    if (next >= children.size()) return false;
    return starts_with_control(children[next]);
}

// An arrow button's text ("↑"), or the plain label a plugin puts in its place where it does nothing.
bool is_arrow(const std::string &t) {
    return t == "\u2191" || t == "\u2193" || t == "\u2190" || t == "\u2192" || t == "\u25B2" || t == "\u25BC";
}

double weight_of(const json &v) {
    auto it = v.find("weight");
    if (it != v.end() && it->is_number() && it->get<double>() > 0) return it->get<double>();
    return bool_of(v, "fill", false) ? 1 : 0;
}

// The plugin's text size and weight, as one of three the TV can be read at: a heading, a name, and
// the smaller text that explains it. Text it did not style stays as the app's dialogs have it.
void style_label(Label &l, int sp, bool bold) {
    l.set_color(theme::kTextSecondary);
    if (sp >= 20) l.set_font_size(theme::kHeadline).set_bold(true).set_color(theme::kText);
    else if (bold || sp >= 16) l.set_bold(true).set_color(theme::kText);
    else if (sp >= 14) l.set_color(theme::kText);
    else if (sp > 0) l.set_font_size(theme::kMicro);
}
}  // namespace

// A row as the plugin laid it out: a child with a weight takes that share of the room the others leave,
// the rest are as wide as their content, all on one centre line.
void PluginDialogHost::build_row(Ui &ui, View &row, const json &children, int dialog, bool spans) {
    bool arrows = false, shares = false;
    for (const auto &c : children) arrows |= c.is_object() && text_of(c, "type") == "button" && is_arrow(text_of(c, "text"));
    View *text = nullptr;
    for (const auto &c : children) {
        if (!c.is_object()) continue;
        const std::string type = text_of(c, "type");
        if (type == "space" && weight_of(c) == 0) continue;  // the row has its own gaps
        const double weight = spans ? weight_of(c) : 0;
        const size_t before = row.children().size();
        if (arrows && type == "label" && is_arrow(text_of(c, "text"))) {
            // The first row's "move up": a button like those under it, greyed out.
            json off = c;
            off["type"] = "button";
            off["enabled"] = false;
            build(ui, row, off, dialog, true, false);
        } else {
            build(ui, row, c, dialog, true, weight > 0);
        }
        if (row.children().size() == before) continue;
        View &made = *row.children().back();
        if (arrows && type == "label" && is_arrow(text_of(c, "text"))) made.set_opacity(0.4f);
        made.set_align(made.align_x(), Align::Center);
        if (weight > 0) made.set_width(Dim::fill(static_cast<float>(weight)));
        shares |= made.width().kind == Dim::Fill;
        if (text == nullptr && (type == "label" || type == "column")) text = &made;
    }
    // No shares given and too long for the dialog: the text wraps beside its controls (issue #66).
    constexpr float kAny = 100000;
    if (!shares && text != nullptr && row.measure(ui, {kAny, kAny}).w > content_width_ - 44) text->set_width(Dim::fill());
}

void PluginDialogHost::build(Ui &ui, View &parent, const json &v, int dialog, bool in_row, bool spans) {
    const std::string type = v.value("type", "");
    const std::string key = v.value("key", "");
    const bool enabled = bool_of(v, "enabled", true);
    if (type == "column" || type == "row") {
        const bool row = type == "row";
        const auto c = v.find("children");
        if (c == v.end() || !c->is_array()) return;
        if (row && !in_row && spans) {
            if (const json one = named_switch(*c); one.is_object()) {
                build(ui, parent, one, dialog);
                return;
            }
        }
        View *box = row ? static_cast<View *>(&parent.add<wnk::ui::Row>(12)) : &parent.add<Column>(12);
        if (row) {
            build_row(ui, *box, *c, dialog, spans);
            if (in_row || !spans) return;
            box->set_width(Dim::fill());  // across its column
            if (is_entry(*c)) {
                static_cast<Box *>(box)->set_gap(16);
                box->set_background(theme::kSurface, 30).set_padding({20, 12, 0, 12});
            }
            return;
        }
        if (needs_heading_ && spans && !in_row && is_header(*c)) {
            json line = v;
            line["type"] = "row";
            for (auto &child : line["children"]) {
                child.erase("fill");
                if (text_of(child, "type") == "label") child["size"] = 20, child["weight"] = 1;
            }
            parent.remove_child(box);
            build(ui, parent, line, dialog);
            return;
        }
        for (size_t i = 0; i < c->size(); i++) {
            const json &child = (*c)[i];
            const bool heading = needs_heading_;
            // Spacers and divider lines: the column's gaps and the cards' edges do their work.
            if (!child.is_object() || text_of(child, "type") == "space") continue;
            build(ui, *box, child, dialog, false, spans);
            if (!heading && is_section(*c, i)) {
                auto &l = static_cast<Label &>(*box->children().back());
                l.set_font_size(theme::kLabel).set_bold(true).set_color(theme::kTextSecondary).set_padding({4, 22, 0, 4});
            } else if (text_of(child, "type") == "label" && (i + 1 == c->size() || text_of((*c)[i + 1], "type") != "label")) {
                box->children().back()->set_padding({0, 0, 0, 10});  // the end of a text, before what it is about
            }
        }
    } else if (type == "label") {
        auto &l = parent.add<Label>(text_of(v, "text"));
        l.set_max_lines(6);
        const bool heading = needs_heading_ && is_short(text_of(v, "text"));
        needs_heading_ = false;
        style_label(l, heading ? 20 : int_of(v, "size"), bool_of(v, "bold", false));
    } else if (type == "image") {
        // A bitmap the plugin made (Kartoons' login QR code): drawn up to 360 px, so a phone can scan it
        // from across the room.
        std::string error;
        const std::string path = plugins::write_dialog_image(image_dir_, text_of(v, "mime"), text_of(v, "data"), &error);
        const int w = int_of(v, "width"), h = int_of(v, "height");
        if (path.empty() || w <= 0 || h <= 0) {
            WNK_LOGW("csweb", "plugin dialog image not shown: %s", path.empty() ? error.c_str() : "no size");
            if (!text_of(v, "text").empty()) parent.add<Label>(text_of(v, "text")).set_color(theme::kTextSecondary);
            return;
        }
        const float scale = std::min(360.0f / static_cast<float>(w), 360.0f / static_cast<float>(h));
        auto &img = parent.add<ImageView>("file://" + path);
        img.set_fit(ImageFit::Contain).set_animate(false);
        img.set_size(static_cast<float>(w) * scale, static_cast<float>(h) * scale);
        img.name = view_name(key);
    } else if (type == "text-field") {
        auto &f = parent.add<TextField>(text_of(v, "hint"));
        const bool password = v.value("input", "") == "password";
        style_field(f);
        f.set_password(password);
        f.set_width(Dim::fill());  // its row's or column's width, inside the list's padding
        if (!password) f.set_text(text_of(v, "value"));
        else if (bool_of(v, "hasValue", false)) f.set_placeholder("(unchanged)");
        f.set_enabled(enabled);
        f.name = view_name(key);
        auto touched = std::make_shared<bool>(false);
        f.set_on_change([touched](Ui &, const std::string &) { *touched = true; });
        TextField *fp = &f;
        fields_.push_back({key, [fp] { return json(fp->text()); },
                           password ? std::function<bool()>([touched] { return *touched; }) : std::function<bool()>()});
    } else if (type == "checkbox") {
        auto self = std::make_shared<SheetRow *>(nullptr);
        auto &t = parent.add<SheetRow>(text_of(v, "text"), text_of(v, "detail"), [self](Ui &) { (*self)->set_box(!(*self)->checked()); });
        *self = &t;
        t.set_box(bool_of(v, "checked", false)).set_detail_lines(3);
        t.set_width(in_row || spans ? Dim::fill() : Dim::fixed(content_width_ - 16));
        t.set_enabled(enabled);
        t.name = view_name(key);
        SheetRow *tp = &t;
        fields_.push_back({key, [tp] { return json(tp->checked()); }, {}});
    } else if (type == "switch" || type == "toggle") {
        auto self = std::make_shared<SheetRow *>(nullptr);
        auto &t = parent.add<SheetRow>(text_of(v, "text"), text_of(v, "detail"), [self](Ui &) { (*self)->set_switch(!(*self)->checked()); });
        *self = &t;
        t.set_switch(bool_of(v, "checked", false)).set_detail_lines(3);
        // Without a name it stands beside one, in a row: only the switch.
        t.set_width(text_of(v, "text").empty() ? Dim::automatic() : in_row || spans ? Dim::fill() : Dim::fixed(content_width_ - 16));
        t.set_enabled(enabled);
        t.name = view_name(key);
        SheetRow *tp = &t;
        fields_.push_back({key, [tp] { return json(tp->checked()); }, {}});
    } else if (type == "button") {
        const auto click = [this, dialog, key](Ui &) { answer(dialog, {{"click", key}}); };
        const bool across = !in_row && spans && bool_of(v, "fill", false);  // drawn across its column by the plugin
        if (const std::string title = text_of(v, "title"); across && !title.empty()) {
            // A menu row: its name, what it is about under it, and the plugin's own signs at the ends.
            auto &m = parent.add<SheetRow>(title, text_of(v, "detail"), click);
            m.set_detail_lines(2);
            m.set_signs(text_of(v, "icon"), text_of(v, "trail")).set_enabled(enabled);
            m.name = view_name(key);
            return;
        }
        auto &b = parent.add<PillButton>(text_of(v, "text"), "", PillButton::Style::Glass, click, in_row ? 76 : 84);
        b.set_enabled(enabled);
        if (across) b.set_width(Dim::fill());
        b.name = view_name(key);
    } else if (type == "space") {
        parent.add<View>().set_size(1, 16);
    }
}

}  // namespace csweb::ui
