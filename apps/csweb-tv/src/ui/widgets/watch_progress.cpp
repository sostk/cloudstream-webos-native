// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/watch_progress.hpp"

#include "ui/theme/theme.hpp"

#include "wnk/ui/ui.hpp"

#include <algorithm>

namespace csweb::ui {

using namespace wnk::ui;

WatchProgress::WatchProgress() : Row(22) {
    bar_ = &add<View>();
    bar_->set_size(420, 8);
    bar_->set_align(Align::Start, Align::Center);
    left_ = &add<Label>("");
    left_->set_font_size(theme::kCaption).set_color(theme::kTextSecondary).set_align(Align::Start, Align::Center);
    set_visible(false);
}

void WatchProgress::show(const library::Position &at) {
    part_ = std::clamp(library::visual_progress(at), 0.0f, 1.0f);
    left_->set_text(std::to_string(std::max<int64_t>(1, (at.duration_ms - at.position_ms) / 60000)) + " min left");
    set_visible(true);
}

void WatchProgress::draw_over(Ui &ui) {
    const wnk::Rect b = bar_->frame();
    ui.renderer().fill_rect(b, ui.fade(wnk::render::kWhite.with_alpha(0.3f)), b.h / 2);
    ui.renderer().fill_rect({b.x, b.y, std::max(b.h, b.w * part_), b.h}, ui.fade(theme::kAccent), b.h / 2);
}

}  // namespace csweb::ui
