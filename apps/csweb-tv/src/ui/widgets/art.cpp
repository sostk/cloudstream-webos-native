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

// How much of the colour draw_fade shows at t 0..1 of its width.
float fade_at(float t) { return 1 - t * t * t * (t * (t * 6 - 15) + 10); }

// From solid at the left to clear at the right, or (`down`) from the top to the bottom.
wnk::render::TextureId fade_texture(wnk::render::Renderer &r, bool down = false) {
    static Shared both[2];
    Shared &s = both[down ? 1 : 0];
    if (s.renderer == &r) return s.texture;
    // With a little noise: in steps of one alpha level a fade this wide shows as vertical bands.
    constexpr int n = 512, rows = 128;
    std::vector<uint8_t> px(static_cast<size_t>(n) * rows * 4, 255);
    uint32_t seed = 0x2545F491u;
    auto noise = [&seed] {
        seed ^= seed << 13, seed ^= seed >> 17, seed ^= seed << 5;
        return static_cast<float>(seed >> 16) / 65535.0f - 0.5f;
    };
    float level[n];
    for (int x = 0; x < n; x++) level[x] = fade_at(x / float(n - 1)) * 255;  // no visible start or end
    for (int y = 0; y < rows; y++) {
        for (int x = 0; x < n; x++) {
            const float a = level[x];
            const float grain = a > 0.5f && a < 254.5f ? (noise() + noise()) * 2.5f : 0;
            px[static_cast<size_t>(down ? x * rows + y : y * n + x) * 4 + 3] = static_cast<uint8_t>(std::clamp(a + grain + 0.5f, 0.0f, 255.0f));
        }
    }
    s = {&r, down ? r.create_texture(rows, n, px.data()) : r.create_texture(n, rows, px.data())};
    return s.texture;
}
}  // namespace

wnk::render::Color mix(wnk::render::Color a, wnk::render::Color b, float t) {
    return {a.r + (b.r - a.r) * t, a.g + (b.g - a.g) * t, a.b + (b.b - a.b) * t, a.a + (b.a - a.a) * t};
}

void round_corners(Ui &ui, const wnk::Rect &r, float radius, wnk::render::Color ground) {
    round_corners(ui, r, radius, {ground, ground, ground, ground});
}

void round_corners(Ui &ui, const wnk::Rect &r, float radius, const wnk::render::Color (&g)[4]) {
    auto &rr = ui.renderer();
    const auto tex = corner_texture(rr);
    // Half a pixel outside, so no line of the picture is left at its edge.
    const float x0 = r.x - 0.5f, y0 = r.y - 0.5f, x1 = r.x + r.w + 0.5f - radius, y1 = r.y + r.h + 0.5f - radius;
    rr.draw_image(tex, {x0, y0, radius, radius}, ui.fade(g[0]), {0, 0, 1, 1});
    rr.draw_image(tex, {x1, y0, radius, radius}, ui.fade(g[1]), {1, 0, -1, 1});
    rr.draw_image(tex, {x0, y1, radius, radius}, ui.fade(g[2]), {0, 1, 1, -1});
    rr.draw_image(tex, {x1, y1, radius, radius}, ui.fade(g[3]), {1, 1, -1, -1});
}

void draw_fade(Ui &ui, const wnk::Rect &r, wnk::render::Color c) {
    ui.renderer().draw_image(fade_texture(ui.renderer()), r, ui.fade(c));
}

// ---- HeroArt --------------------------------------------------------------------------------------

namespace {
constexpr float kPictureFrom = 0.28f;  // wide artwork starts here (fraction of the width)
constexpr float kWashVeil = 0.35f;     // the ground's colour over a blurred poster, so the sharp one stands out
constexpr float kFadeTo = 0.74f;       // and is clear of the ground's colour from here
constexpr float kTopSolid = 110;       // over a wide poster: the height of the clock and the source button,
constexpr float kTopFade = 130;        // and the fade below it
}  // namespace

HeroArt::HeroArt() : shown_(theme::kBackground) {
    image_ = &add<ImageView>();
    image_->set_fit(ImageFit::Cover);
    image_->set_visible(false);
}

HeroArt::~HeroArt() { drop_wash(); }

void HeroArt::drop_wash() {
    if (renderer_ != nullptr && wash_ != wnk::render::kNoTexture) renderer_->destroy_texture(wash_);
    wash_ = wnk::render::kNoTexture;
    wash_id_ = 0;
    wash_in_ = 0;
}

void HeroArt::set_art(const std::string &background_url, const std::string &poster_url) {
    const std::string &url = !background_url.empty() ? background_url : poster_url;
    if (image_->url() != url) {
        image_->set_url(url);
        poster_ = background_url.empty();
        wide_poster_ = 0;
        shape_unknown_ = poster_ && !url.empty();
        old_shape_ = blur_.image() ? blur_.image()->id : 0;
        waited_ = 0;
    }
    image_->set_visible(!url.empty());
    blur_.set_url(url);
    invalidate();
}

float HeroArt::picture_x(const wnk::Rect &f) const {
    const float from = f.w * kPictureFrom;
    return std::floor(wide_poster_ > 0 ? std::max(from, f.w - f.h * wide_poster_) : from);
}

void HeroArt::layout_content(Ui &ui, const wnk::Rect &c) {
    if (poster_) {
        const float h = c.h - 112, w = h / 1.5f;
        image_->layout(ui, {c.x + c.w * 0.52f, c.y + 56, w, h});
    } else {
        const float x = picture_x(c);
        image_->layout(ui, {c.x + x, c.y, c.w - x, c.h});
    }
}

void HeroArt::update(Ui &ui, float dt) {
    View::update(ui, dt);
    if (shape_unknown_) {
        const auto &b = blur_.image();
        waited_ += dt;
        if (b && b->id != old_shape_) {
            shape_unknown_ = false;
            poster_ = b->height >= b->width;
            if (!poster_) wide_poster_ = static_cast<float>(b->width) / static_cast<float>(b->height);
            invalidate();
        } else if (waited_ > 3 && image_->state() == ImageView::State::Ready) {
            shape_unknown_ = false;  // no small copy to tell from: shown as a poster
        }
    }
    const auto want = blur_.image() ? blur_.image()->tone : theme::kBackground;
    const float t = std::min(1.0f, dt * 5);
    wash_in_ = wash_ == wnk::render::kNoTexture ? 0 : std::min(1.0f, wash_in_ + dt * 4);
    shown_ = std::fabs(want.r - shown_.r) + std::fabs(want.g - shown_.g) + std::fabs(want.b - shown_.b) < 0.004f
                 ? want : mix(shown_, want, t);
}

// The part wide artwork takes.
wnk::Rect HeroArt::wash_area() const {
    const wnk::Rect f = frame();
    const float x = std::floor(f.w * kPictureFrom);
    return {f.x + x, f.y, f.w - x, f.h};
}

// Cropped to the area, a little above the middle (faces, titles).
wnk::Rect HeroArt::wash_uv(const wnk::Rect &area) const {
    const float v = std::min(1.0f, (area.h / area.w) * static_cast<float>(soft_.width) / static_cast<float>(soft_.height));
    return {0, (1 - v) * 0.4f, 1, v};
}

wnk::render::Color HeroArt::wash_colour(float x, float y) const {
    if (wash_ == wnk::render::kNoTexture || soft_.rgba.empty()) return shown_;
    const wnk::Rect area = wash_area(), uv = wash_uv(area);
    const int px = std::clamp(static_cast<int>((x - area.x) / area.w * soft_.width), 0, soft_.width - 1);
    const int py = std::clamp(static_cast<int>((uv.y + (y - area.y) / area.h * uv.h) * soft_.height), 0, soft_.height - 1);
    const uint8_t *p = &soft_.rgba[static_cast<size_t>(py * soft_.width + px) * 4];
    const wnk::render::Color c{p[0] / 255.0f, p[1] / 255.0f, p[2] / 255.0f, 1};
    const float fade = fade_at(std::clamp((x - area.x) / (frame().w * (kFadeTo - kPictureFrom)), 0.0f, 1.0f));
    return mix(shown_, c, wash_in_ * (1 - kWashVeil) * (1 - fade));
}

void HeroArt::draw(Ui &ui) {
    auto &r = ui.renderer();
    const wnk::Rect f = frame();
    r.fill_rect(f, ui.fade(shown_));
    const auto &b = blur_.image();
    if (!poster_ || shape_unknown_ || !image_->visible() || !b || b->width <= 0 || b->height <= 0 || f.w <= 0) {
        if (wash_ != wnk::render::kNoTexture) drop_wash();
        return;
    }
    if (wash_id_ != b->id || renderer_ != &r) {
        drop_wash();
        renderer_ = &r;
        // Softer than the glass panels' copy: colours and light, not a second picture.
        wnk::image::ImageRGBA src;
        src.width = b->width, src.height = b->height, src.pixels = b->rgba;
        soft_ = glass::blur(src, 64, 5);
        if (soft_.rgba.empty()) return;
        wash_ = r.create_texture(soft_.width, soft_.height, soft_.rgba.data());
        wash_id_ = b->id;
    }
    if (wash_ == wnk::render::kNoTexture) return;
    const wnk::Rect area = wash_area();
    r.draw_image(wash_, area, ui.fade(wnk::render::kWhite.with_alpha(wash_in_)), wash_uv(area));
    r.fill_rect(area, ui.fade(shown_.with_alpha(kWashVeil)));
    draw_fade(ui, {area.x, f.y, std::floor(f.w * kFadeTo) - (area.x - f.x), f.h}, shown_);
}

void HeroArt::draw_over(Ui &ui) {
    if (!image_->visible()) return;
    const wnk::Rect f = frame();
    if (image_->state() != ImageView::State::Ready || shape_unknown_) {
        ui.renderer().fill_rect(poster_ ? image_->frame() : f, ui.fade(shown_));  // no grey placeholder over the ground
    } else if (poster_) {
        // The wash is so soft that one colour per corner passes for it.
        const wnk::Rect p = image_->frame();
        const float q = theme::kRadius * 0.15f, x1 = p.x + p.w - q, y1 = p.y + p.h - q;
        round_corners(ui, p, theme::kRadius,
                      {wash_colour(p.x + q, p.y + q), wash_colour(x1, p.y + q), wash_colour(p.x + q, y1), wash_colour(x1, y1)});
    } else {
        const float x = picture_x(f);
        draw_fade(ui, {f.x + x, f.y, std::floor(f.w * kFadeTo) - x, f.h}, shown_);
        if (wide_poster_ > 0) {
            auto &r = ui.renderer();
            const wnk::Rect top{f.x + x, f.y, f.w - x, kTopSolid};
            const auto c = ui.fade(shown_.with_alpha(0.92f));
            r.fill_rect(top, c);
            r.draw_image(fade_texture(r, true), {top.x, top.y + top.h, top.w, kTopFade}, c);
        }
    }
}

}  // namespace csweb::ui
