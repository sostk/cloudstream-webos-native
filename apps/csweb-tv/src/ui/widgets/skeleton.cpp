// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/skeleton.hpp"

#include "ui/theme/theme.hpp"
#include "ui/widgets/art.hpp"

#include <algorithm>
#include <cmath>

namespace csweb::ui {

using namespace wnk::ui;

Skeleton::Skeleton(std::vector<Shape> shapes) : shapes_(std::move(shapes)) {}

void Skeleton::set_loading(bool on) {
    loading_ = on;
    if (!on) return;
    shown_ = 1;
    set_visible(true);
}

void Skeleton::update(Ui &ui, float dt) {
    View::update(ui, dt);
    if (loading_) return;
    shown_ = std::max(0.0f, shown_ - dt * 4);
    if (shown_ <= 0) set_visible(false);
}

void Skeleton::draw(Ui &ui) {
    auto &r = ui.renderer();
    const wnk::Rect f = frame();
    const float pulse = 0.5f + 0.5f * std::sin(static_cast<float>(std::fmod(ui.now_ms() / 1000.0, 2.0) * 3.14159265));
    if (ground_) r.fill_rect(f, ui.fade(mix(theme::kBackground, theme::kSurface, 0.45f).with_alpha(shown_)));
    const auto c = ui.fade(mix(theme::kSurface, theme::kSurfaceRaised, 0.15f + 0.6f * pulse).with_alpha(shown_));
    for (const Shape &s : shapes_) r.fill_rect({f.x + s.at.x, f.y + s.at.y, s.at.w, s.at.h}, c, s.radius);
}

}  // namespace csweb::ui
