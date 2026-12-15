// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/art.hpp"

#include "ui/theme/theme.hpp"

#include <algorithm>
#include <cmath>
#include <vector>

namespace csweb::ui {

using namespace wnk::ui;

void draw_ramp(Ui &ui, const wnk::Rect &r, wnk::render::Color c, float a0, float a1, bool horizontal, int steps) {
    auto &rr = ui.renderer();
    for (int i = 0; i < steps; i++) {
        const float t = (i + 0.5f) / steps;
        const float a = a0 + (a1 - a0) * t;
        if (a <= 0.003f) continue;
        // Whole-pixel edges shared by neighbours: overlapping bands would draw darker seams.
        wnk::Rect band = r;
        if (horizontal) {
            band.x = std::floor(r.x + r.w * i / steps);
            band.w = std::floor(r.x + r.w * (i + 1) / steps) - band.x;
        } else {
            band.y = std::floor(r.y + r.h * i / steps);
            band.h = std::floor(r.y + r.h * (i + 1) / steps) - band.y;
        }
        rr.fill_rect(band, ui.fade(c.with_alpha(a)));
    }
}

Backdrop::Backdrop(std::string url) {
    image_ = &add<ImageView>(url);
    image_->set_fit(ImageFit::Cover);
    image_->set_visible(!url.empty());  // no artwork: the screen background, not a placeholder
    blur_.set_url(url);
}

void Backdrop::set_url(const std::string &url) {
    if (image_->url() != url) image_->set_url(url);
    image_->set_visible(!url.empty());
    blur_.set_url(url);
}

void Backdrop::layout_content(Ui &ui, const wnk::Rect &content) { image_->layout(ui, content); }

void Backdrop::draw_over(Ui &ui) {
    const wnk::Rect f = frame();
    draw_ramp(ui, {f.x, f.y, f.w * left_extent, f.h}, theme::kBackground, left_strength, 0.0f, true);
    const float h = f.h * bottom_extent;
    draw_ramp(ui, {f.x, f.y + f.h - h, f.w, h}, theme::kBackground, 0.0f, fade_to_background ? 1.0f : 0.8f, false);
    if (image_->visible() && image_->state() == ImageView::State::Ready && blur_.image()) {
        const wnk::Point at = glass::scroll_shift(*this);
        glass::publish(ui, {blur_.image(), {f.x + at.x, f.y + at.y, f.w, f.h}, left_strength, left_extent, bottom_extent,
                            fade_to_background});
    }
}

// ---- corners and fades ----------------------------------------------------------------------------

namespace {
struct Shared {
    wnk::render::Renderer *renderer = nullptr;
    wnk::render::TextureId texture = wnk::render::kNoTexture;
};

// White outside a quarter circle centred on the bottom right, clear inside: a picture's top left corner.
wnk::render::TextureId corner_texture(wnk::render::Renderer &r) {
    static Shared s;
    if (s.renderer == &r) return s.texture;
    constexpr int n = 64;
    std::vector<uint8_t> px(n * n * 4, 255);
    for (int y = 0; y < n; y++) {
        for (int x = 0; x < n; x++) {
            const float dx = n - (x + 0.5f), dy = n - (y + 0.5f);
            const float out = std::sqrt(dx * dx + dy * dy) - n + 0.5f;
            // A wide edge: the texture is drawn at about half its size.
            px[static_cast<size_t>(y * n + x) * 4 + 3] = static_cast<uint8_t>(std::clamp(out / 2 + 0.25f, 0.0f, 1.0f) * 255);
        }
    }
    s = {&r, r.create_texture(n, n, px.data())};
    return s.texture;
}

wnk::render::TextureId fade_texture(wnk::render::Renderer &r) {
    static Shared s;
    if (s.renderer == &r) return s.texture;
    constexpr int n = 256;
    std::vector<uint8_t> px(n * 2 * 4, 255);
    for (int y = 0; y < 2; y++) {
        for (int x = 0; x < n; x++) {
            const float t = x / float(n - 1);
            px[static_cast<size_t>(y * n + x) * 4 + 3] = static_cast<uint8_t>((1 - t * t * (3 - 2 * t)) * 255 + 0.5f);
        }
    }
    s = {&r, r.create_texture(n, 2, px.data())};
    return s.texture;
}
}  // namespace

wnk::render::Color mix(wnk::render::Color a, wnk::render::Color b, float t) {
    return {a.r + (b.r - a.r) * t, a.g + (b.g - a.g) * t, a.b + (b.b - a.b) * t, a.a + (b.a - a.a) * t};
}

void round_corners(Ui &ui, const wnk::Rect &r, float radius, wnk::render::Color ground) {
    auto &rr = ui.renderer();
    const auto tex = corner_texture(rr);
    const auto c = ui.fade(ground);
    // Half a pixel outside, so no line of the picture is left at its edge.
    const float x0 = r.x - 0.5f, y0 = r.y - 0.5f, x1 = r.x + r.w + 0.5f - radius, y1 = r.y + r.h + 0.5f - radius;
    rr.draw_image(tex, {x0, y0, radius, radius}, c, {0, 0, 1, 1});
    rr.draw_image(tex, {x1, y0, radius, radius}, c, {1, 0, -1, 1});
    rr.draw_image(tex, {x0, y1, radius, radius}, c, {0, 1, 1, -1});
    rr.draw_image(tex, {x1, y1, radius, radius}, c, {1, 1, -1, -1});
}

void draw_fade(Ui &ui, const wnk::Rect &r, wnk::render::Color c) {
    ui.renderer().draw_image(fade_texture(ui.renderer()), r, ui.fade(c));
}

// ---- HeroArt --------------------------------------------------------------------------------------

namespace {
constexpr float kPictureFrom = 0.28f;  // wide artwork starts here (fraction of the width)
constexpr float kFadeTo = 0.70f;       // and is clear of the ground's colour from here
}  // namespace

HeroArt::HeroArt() : shown_(theme::kBackground) {
    image_ = &add<ImageView>();
    image_->set_fit(ImageFit::Cover);
    image_->set_visible(false);
}

void HeroArt::set_art(const std::string &background_url, const std::string &poster_url) {
    const std::string &url = !background_url.empty() ? background_url : poster_url;
    poster_ = background_url.empty();
    if (image_->url() != url) image_->set_url(url);
    image_->set_visible(!url.empty());
    blur_.set_url(url);
    invalidate();
}

void HeroArt::layout_content(Ui &ui, const wnk::Rect &c) {
    if (poster_) {
        const float h = c.h - 112, w = h / 1.5f;
        image_->layout(ui, {c.x + c.w * 0.55f, c.y + 56, w, h});
    } else {
        const float x = std::floor(c.w * kPictureFrom);
        image_->layout(ui, {c.x + x, c.y, c.w - x, c.h});
    }
}

void HeroArt::update(Ui &ui, float dt) {
    View::update(ui, dt);
    const auto want = blur_.image() ? blur_.image()->tone : theme::kBackground;
    const float t = std::min(1.0f, dt * 5);
    shown_ = std::fabs(want.r - shown_.r) + std::fabs(want.g - shown_.g) + std::fabs(want.b - shown_.b) < 0.004f
                 ? want : mix(shown_, want, t);
}

void HeroArt::draw(Ui &ui) { ui.renderer().fill_rect(frame(), ui.fade(shown_)); }

void HeroArt::draw_over(Ui &ui) {
    if (!image_->visible()) return;
    const wnk::Rect f = frame();
    if (image_->state() != ImageView::State::Ready) {
        ui.renderer().fill_rect(f, ui.fade(shown_));  // no grey placeholder over the ground
    } else if (poster_) {
        round_corners(ui, image_->frame(), theme::kRadius, shown_);
    } else {
        const float x = std::floor(f.w * kPictureFrom);
        draw_fade(ui, {f.x + x, f.y, std::floor(f.w * kFadeTo) - x, f.h}, shown_);
    }
}

}  // namespace csweb::ui
