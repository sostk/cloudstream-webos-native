// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/pin_pad.hpp"

#include "ui/theme/theme.hpp"

#include <algorithm>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
constexpr size_t kDigits = 4;
constexpr float kKeyW = 248, kKeyH = 176, kKeyGap = 24, kKeysW = kKeyW * 3 + kKeyGap * 2;
constexpr float kTextW = 700, kColumnGap = 120;
constexpr float kDot = 64, kDotStep = 104;

// A digit key, white when focused.
class Key : public Button {
 public:
    Key(std::string text, ClickHandler on_click) : Button(std::move(text), std::move(on_click)) {
        set_focus_ring(false);
        set_padding({});
    }

 protected:
    wnk::Size measure_content(Ui &, wnk::Size) override {
        return {kKeyW, kKeyH};
    }
    void draw(Ui &ui) override {
        auto &r = ui.renderer();
        const wnk::Rect f = frame();
        const bool focused = ui.is_focused(this);
        r.fill_rect(f, ui.fade(focused ? theme::kFocusFill : theme::kSurfaceRaised), 48);
        const wnk::render::TextStyle s{ui.theme().bold, text().size() > 1 ? 42.0f : 76.0f, ui.fade(focused ? theme::kOnFocus : theme::kText)};
        const float w = r.measure_text(s, text());
        r.draw_text(s, {f.x + (f.w - w) * 0.5f, f.y + (f.h - r.line_height(s)) * 0.5f + r.ascent(s)}, text());
    }
};

class Dots : public View {
 public:
    explicit Dots(const std::string &entered) : entered_(entered) {}

 protected:
    wnk::Size measure_content(Ui &, wnk::Size) override { return {(kDigits - 1) * kDotStep + kDot, kDot}; }
    void draw(Ui &ui) override {
        auto &r = ui.renderer();
        const wnk::Rect f = frame();
        for (size_t i = 0; i < kDigits; i++) {
            const wnk::Rect d{f.x + i * kDotStep, f.y, kDot, kDot};
            if (i < entered_.size()) {
                r.fill_rect(d, ui.fade(theme::kAccent), kDot / 2);
            } else {
                r.stroke_rect(d, ui.fade(theme::kText), 5, kDot / 2);
            }
        }
    }

 private:
    const std::string &entered_;
};
}  // namespace

PinPad::PinPad(Submit on_submit) : Row(kColumnGap), on_submit_(std::move(on_submit)) {
    set_width(Dim::fill()).set_height(Dim::fill());
    const float side = (1920 - kTextW - kColumnGap - kKeysW) / 2;
    set_padding({side, 0, side, 0});
    auto &left = add<Column>(44);
    left.set_width(Dim::fixed(kTextW));
    left.set_align(Align::Start, Align::Center);
    prompt_ = &left.add<Label>("");
    prompt_->set_bold(true).set_font_size(84).set_max_lines(3);
    prompt_->set_width(Dim::fill());
    dots_ = &left.add<Dots>(entered_);
    hint_ = &left.add<Label>("");
    hint_->set_font_size(36).set_max_lines(2);
    hint_->set_width(Dim::fill());
    hint_->set_height(Dim::fixed(96));  // the rest stays in place when it appears
    auto &keys = add<Grid>(3, kKeyGap);
    keys.set_width(Dim::fixed(kKeysW));
    keys.set_align(Align::Start, Align::Center);
    keys.set_focus_scope();
    auto digit = [&](char c) {
        auto &k = keys.add<Key>(std::string(1, c), [this, c](Ui &ui) { press(ui, c); });
        k.name = std::string("pin.") + c;
        k.accessible_label = std::string(1, c);
        if (first_ == nullptr) first_ = &k;
    };
    for (char c : std::string("123456789")) digit(c);
    auto &del = keys.add<Key>("Delete", [this](Ui &) { backspace(); });
    del.name = "pin.delete";
    del.accessible_label = "Delete";
    digit('0');
    auto &close = keys.add<Key>("Close", [this](Ui &ui) {
        if (on_close) on_close(ui);
    });
    close.name = "pin.close";
    close.accessible_label = "Close";
}

void PinPad::set_prompt(const std::string &text) { prompt_->set_text(text); }

void PinPad::clear(const std::string &hint) {
    entered_.clear();
    hint_->set_text(hint);
    hint_->set_color(theme::kTextSecondary);
}

void PinPad::show_error(const std::string &text) {
    entered_.clear();
    hint_->set_text(text);
    hint_->set_color(theme::kWarn);
}

void PinPad::press(Ui &ui, char digit) {
    if (entered_.size() >= kDigits) return;
    entered_.push_back(digit);
    if (entered_.size() == kDigits && on_submit_) {
        const std::string pin = entered_;
        on_submit_(ui, pin);  // may destroy this pad
    }
}

void PinPad::backspace() {
    if (!entered_.empty()) entered_.pop_back();
}

}  // namespace csweb::ui
