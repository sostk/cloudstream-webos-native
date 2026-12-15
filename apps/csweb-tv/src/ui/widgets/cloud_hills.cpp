// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/cloud_hills.hpp"

#include "ui/theme/theme.hpp"

#include "wnk/ui/ui.hpp"

namespace csweb::ui {

void CloudHills::draw(wnk::ui::Ui &ui) {
    struct Circle { float x, y, r; };
    static constexpr Circle back[] = {{240, 1310, 460}, {900, 1410, 560}, {1600, 1290, 500}};
    static constexpr Circle front[] = {{240, 1350, 440}, {900, 1465, 545}, {1600, 1335, 480}};
    const auto draw = [&](const Circle &c, wnk::render::Color colour) {
        ui.renderer().fill_rect({frame().x + c.x - c.r, frame().y + c.y - c.r, c.r * 2, c.r * 2}, ui.fade(colour), c.r);
    };
    for (const Circle &c : back) draw(c, theme::kSurface);
    for (const Circle &c : front) draw(c, theme::Color::hex(0x3B3F48FF));
}

}  // namespace csweb::ui
