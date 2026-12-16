// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/quality_badge.hpp"

#include "ui/theme/theme.hpp"

namespace csweb::ui {

QualityBadge::QualityBadge(std::string text, Kind kind, float font_size)
    : text_(std::move(text)), kind_(kind), font_size_(font_size) {
    set_focus_ring(false);
}

QualityBadge &QualityBadge::set_text(std::string text) {
    if (text_ != text) {
        text_ = std::move(text);
        invalidate();
    }
    return *this;
}

QualityBadge &QualityBadge::set_kind(Kind kind) {
    if (kind_ != kind) {
        kind_ = kind;
        invalidate();
    }
    return *this;
}

wnk::Size QualityBadge::measure_content(wnk::ui::Ui &ui, wnk::Size) {
    if (text_.empty()) return {0, 0};
    wnk::render::TextStyle s{ui.theme().bold, font_size_, theme::kText};
    const float text_w = ui.renderer().measure_text(s, text_);
    const float pad_x = font_size_ * 0.55f;
    const float pad_y = 5.0f;
    const float h = ui.renderer().line_height(s) + pad_y * 2.0f;
    return {text_w + pad_x * 2.0f, h};
}

void QualityBadge::layout_content(wnk::ui::Ui &, const wnk::Rect &) {}

void QualityBadge::draw(wnk::ui::Ui &ui) {
    if (text_.empty()) return;
    auto &r = ui.renderer();
    const auto &f = frame();
    r.fill_rect(f, ui.fade(theme::kScrim.with_alpha(0.62f)), 12.0f);  // over the video's corner: quiet

    wnk::render::TextStyle s{ui.theme().bold, font_size_, ui.fade(theme::kText)};
    const float text_w = r.measure_text(s, text_);
    const float x = f.x + (f.w - text_w) * 0.5f;
    const float y = f.y + (f.h - r.line_height(s)) * 0.5f + r.ascent(s);
    r.draw_text(s, {x, y}, text_);
}

}  // namespace csweb::ui
