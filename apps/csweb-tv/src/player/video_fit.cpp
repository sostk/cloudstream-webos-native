// SPDX-License-Identifier: GPL-3.0-or-later
#include "player/video_fit.hpp"

#include <cmath>

namespace csweb::player {

Resize resize_from(long long ordinal) {
    return ordinal == 1 ? Resize::Fill : ordinal == 2 ? Resize::Zoom : Resize::Fit;
}

Resize next_resize(Resize r) { return resize_from((static_cast<int>(r) + 1) % 3); }

const char *resize_name(Resize r) {
    switch (r) {
        case Resize::Fill: return "Stretch";
        case Resize::Zoom: return "Zoom";
        case Resize::Fit: break;
    }
    return "Fit to screen";
}

wnk::Rect video_area(Resize mode, double aspect, const wnk::Rect &screen) {
    if (mode == Resize::Fill || aspect <= 0 || screen.empty()) return screen;
    const double screen_aspect = static_cast<double>(screen.w) / screen.h;
    // Fit keeps the whole picture: the side that reaches the screen's edge first sets the size.
    // Zoom covers the screen: the other side does.
    const bool wider = aspect > screen_aspect;
    const bool by_width = mode == Resize::Fit ? wider : !wider;
    double w = screen.w, h = screen.h;
    if (by_width) h = w / aspect;
    else w = h * aspect;
    // Whole pixels, centred; within half a pixel of the screen's size it is the screen's size.
    w = std::abs(w - screen.w) < 0.5 ? screen.w : std::round(w);
    h = std::abs(h - screen.h) < 0.5 ? screen.h : std::round(h);
    const float x = screen.x + static_cast<float>(std::round((screen.w - w) / 2));
    const float y = screen.y + static_cast<float>(std::round((screen.h - h) / 2));
    return {x, y, static_cast<float>(w), static_cast<float>(h)};
}

}  // namespace csweb::player
