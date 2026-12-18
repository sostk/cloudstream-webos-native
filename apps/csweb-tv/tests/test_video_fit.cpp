// SPDX-License-Identifier: GPL-3.0-or-later
// player/video_fit: the picture's area for CloudStream's resize modes (issue #61: films stretched).
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include "player/video_fit.hpp"

using namespace csweb::player;

namespace {
const wnk::Rect kScreen{0, 0, 1920, 1080};
bool same(const wnk::Rect &a, const wnk::Rect &b) { return a.x == b.x && a.y == b.y && a.w == b.w && a.h == b.h; }
}  // namespace

TEST("fit_keeps_the_whole_picture_with_bars") {
    // Sintel on the Internet Archive: 1126x480, square pixels.
    CHECK(same(video_area(Resize::Fit, 1126.0 / 480, kScreen), {0, 131, 1920, 818}));
    // 4:3 gets bars at the sides.
    CHECK(same(video_area(Resize::Fit, 4.0 / 3, kScreen), {240, 0, 1440, 1080}));
    // 16:9 (and anamorphic 720x576 shown at 16:9) fills the screen exactly.
    CHECK(same(video_area(Resize::Fit, 16.0 / 9, kScreen), kScreen));
    CHECK(same(video_area(Resize::Fit, 720 * (64.0 / 45) / 576, kScreen), kScreen));
}

TEST("fill_stretches_and_zoom_covers") {
    CHECK(same(video_area(Resize::Fill, 1126.0 / 480, kScreen), kScreen));
    // Zoom: the height fills, the sides go past the screen's edges.
    CHECK(same(video_area(Resize::Zoom, 2.4, kScreen), {-336, 0, 2592, 1080}));
    CHECK(same(video_area(Resize::Zoom, 4.0 / 3, kScreen), {0, -180, 1920, 1440}));
}

TEST("unknown_shape_takes_the_screen") {
    CHECK(same(video_area(Resize::Fit, 0, kScreen), kScreen));
    CHECK(same(video_area(Resize::Zoom, -1, kScreen), kScreen));
}

TEST("modes_go_round_as_cloudstreams_button") {
    CHECK(resize_from(0) == Resize::Fit);
    CHECK(resize_from(2) == Resize::Zoom);
    CHECK(resize_from(7) == Resize::Fit);
    CHECK(next_resize(Resize::Fit) == Resize::Fill);
    CHECK(next_resize(Resize::Fill) == Resize::Zoom);
    CHECK(next_resize(Resize::Zoom) == Resize::Fit);
    CHECK_EQ(std::string(resize_name(Resize::Fit)), std::string("Fit to screen"));
    CHECK_EQ(std::string(resize_name(Resize::Fill)), std::string("Stretch"));
}
