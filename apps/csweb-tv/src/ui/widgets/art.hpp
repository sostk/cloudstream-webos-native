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

// The top of Home and the details pages (docs/design/redesign/home): the artwork from edge to edge,
// darker at the left where the title and the side menu are, and fading into the page at the bottom. A title
// with only a poster has the poster blurred over all of it and the sharp one at the right; a "poster" that
// is really a wide picture (live events, video sites) is shown whole at the right on a ground of its own
// colour (glass::artwork_tone): it has writing of its own, which must not run under the title or the clock.
class HeroArt : public wnk::ui::View {
 public:
    HeroArt();
    ~HeroArt() override;
    void set_art(const std::string &background_url, const std::string &poster_url);
    void set_poster_top(float y) { poster_top_ = y; }  // where the sharp poster starts
    bool clips_children() const override { return true; }

 protected:
    void layout_content(wnk::ui::Ui &ui, const wnk::Rect &content) override;
    void update(wnk::ui::Ui &ui, float dt) override;
    void draw(wnk::ui::Ui &ui) override;
    void draw_over(wnk::ui::Ui &ui) override;

 private:
    wnk::ui::ImageView *image_;
    glass::BlurSource blur_;
    bool poster_ = false;
    float poster_top_ = 132;
    float wide_poster_ = 0;  // width / height of a "poster" that is a wide picture, else 0
    bool shape_unknown_ = false;  // a poster address whose picture has not arrived: tall or wide?
    uint64_t old_shape_ = 0;      // the picture before it (blur_ keeps that until the new one is there)
    float waited_ = 0;
    float image_in_ = 0;          // 0..1, the picture fades in
    float bright_ = 0;            // 0..1, the artwork's left part, where the text goes
    uint64_t bright_id_ = 0;
    wnk::render::Renderer *renderer_ = nullptr;  // of wash_
    wnk::render::TextureId wash_ = wnk::render::kNoTexture;  // the blurred poster
    uint64_t wash_id_ = 0;
    glass::Blurred soft_;  // what wash_ shows
    float wash_in_ = 0;    // 0..1, fades in
    void drop_wash();
    bool empty() const;  // no artwork, and the last one's colour gone
    wnk::Rect wash_uv() const;         // the part of the blurred poster shown
    void draw_scrims(wnk::ui::Ui &ui) const;
    float left_alpha() const;
    float left_extent() const;
    // What is drawn behind the sharp poster at a point.
    wnk::render::Color ground_at(float x, float y) const;
    wnk::render::Color shown_;  // the ground, moves towards the new artwork's colour
};

// Rounds the corners of a picture just drawn in `r`: the renderer has no rounded clip, so the corners
// are painted over in the `ground` colour around it (which must be solid).
void round_corners(wnk::ui::Ui &ui, const wnk::Rect &r, float radius, wnk::render::Color ground);
// The same with a colour for each corner: top left, top right, bottom left, bottom right.
void round_corners(wnk::ui::Ui &ui, const wnk::Rect &r, float radius, const wnk::render::Color (&grounds)[4]);

// `c` from solid at the left of `r` to clear at its right, smoothly (one stretched texture).
void draw_fade(wnk::ui::Ui &ui, const wnk::Rect &r, wnk::render::Color c);
// The same from the top down, or (`up`) from the bottom up.
void draw_fade_down(wnk::ui::Ui &ui, const wnk::Rect &r, wnk::render::Color c, bool up = false);

// Between two colours, t 0..1.
wnk::render::Color mix(wnk::render::Color a, wnk::render::Color b, float t);

// Fills `r` with `steps` bands from alpha a0 to a1 along x (horizontal) or y.
void draw_ramp(wnk::ui::Ui &ui, const wnk::Rect &r, wnk::render::Color c, float a0, float a1, bool horizontal, int steps = 24);

}  // namespace csweb::ui
