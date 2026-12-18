// SPDX-License-Identifier: GPL-3.0-or-later
//
// Where the picture goes on the screen. CloudStream's player has a resize button with three modes
// (PlayerResize: Fit, Fill, Zoom, kept per account as "resize_mode", Fit at first), which set
// ExoPlayer's AspectRatioFrameLayout to RESIZE_MODE_FIT, _FILL and _ZOOM.
#pragma once

#include "wnk/geometry.hpp"

namespace csweb::player {

enum class Resize { Fit = 0, Fill = 1, Zoom = 2 };

inline constexpr const char *kResizeMode = "resize_mode";  // the setting: a Resize ordinal

// The mode a stored ordinal names; Fit for anything else.
Resize resize_from(long long ordinal);
// The next mode, as CloudStream's button goes round them.
Resize next_resize(Resize r);
// CloudStream's names for the modes (resize_fit, resize_fill, resize_zoom).
const char *resize_name(Resize r);

// The video's area for a picture `aspect` wide per unit of height (display_aspect_ratio):
// Fit: the whole picture, centred, with bars where its shape differs from the screen's;
// Fill: the whole screen, the picture stretched to it; Zoom: the screen covered, centred, the
// picture's overflow cut off (the area goes past the screen's edges). Without a known shape
// (aspect <= 0) every mode takes the screen.
wnk::Rect video_area(Resize mode, double aspect, const wnk::Rect &screen);

}  // namespace csweb::player
