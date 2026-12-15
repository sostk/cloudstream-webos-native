// SPDX-License-Identifier: GPL-3.0-or-later
//
// Artwork with the legibility scrims of the designs: a backdrop image filling the view, darkened
// towards the left (where hero text sits) and towards the bottom (where rows start). The renderer
// has no gradients, so each ramp is a stack of thin bands. A blurred copy of the image is kept for
// the glass panels drawn over it (glass.hpp).
#pragma once

#include "ui/widgets/glass.hpp"

#include "wnk/ui/widgets.hpp"

#include <string>

namespace csweb::ui {

class Backdrop : public wnk::ui::View {
 public:
    explicit Backdrop(std::string url = {});
    void set_url(const std::string &url);
    float left_strength = 0.92f;    // alpha at the left edge
    float left_extent = 0.75f;      // fraction of the width the left ramp covers
    float bottom_extent = 0.5f;     // fraction of the height the bottom ramp covers
    bool fade_to_background = true;  // bottom ramp ends in the screen background colour

 protected:
    void layout_content(wnk::ui::Ui &ui, const wnk::Rect &content) override;  // the image fills the view
    void draw_over(wnk::ui::Ui &ui) override;

 private:
    wnk::ui::ImageView *image_;
    glass::BlurSource blur_;
};

// The top of Home and the details pages: wide artwork at the right, from edge to edge, fading at the
// left into a ground of the artwork's own colour (glass::artwork_tone) where the title sits. A title
// with only a poster gets the same ground with the poster standing at the right.
class HeroArt : public wnk::ui::View {
 public:
    HeroArt();
    void set_art(const std::string &background_url, const std::string &poster_url);
    wnk::render::Color tone() const { return shown_; }

 protected:
    void layout_content(wnk::ui::Ui &ui, const wnk::Rect &content) override;
    void update(wnk::ui::Ui &ui, float dt) override;
    void draw(wnk::ui::Ui &ui) override;
    void draw_over(wnk::ui::Ui &ui) override;

 private:
    wnk::ui::ImageView *image_;
    glass::BlurSource blur_;
    bool poster_ = false;
    wnk::render::Color shown_;  // moves towards the new artwork's colour
};

// Rounds the corners of a picture just drawn in `r`: the renderer has no rounded clip, so the corners
// are painted over in the `ground` colour around it (which must be solid).
void round_corners(wnk::ui::Ui &ui, const wnk::Rect &r, float radius, wnk::render::Color ground);

// `c` from solid at the left of `r` to clear at its right, smoothly (one stretched texture).
void draw_fade(wnk::ui::Ui &ui, const wnk::Rect &r, wnk::render::Color c);

// Between two colours, t 0..1.
wnk::render::Color mix(wnk::render::Color a, wnk::render::Color b, float t);

// Fills `r` with `steps` bands from alpha a0 to a1 along x (horizontal) or y.
void draw_ramp(wnk::ui::Ui &ui, const wnk::Rect &r, wnk::render::Color c, float a0, float a1, bool horizontal, int steps = 24);

}  // namespace csweb::ui
