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

void draw_fade_down(Ui &ui, const wnk::Rect &r, wnk::render::Color c, bool up) {
    const auto down = fade_texture(ui.renderer(), true);
    if (up) ui.renderer().draw_image(down, r, ui.fade(c), {0, 1, 1, -1});
    else ui.renderer().draw_image(down, r, ui.fade(c));
}

// ---- HeroArt --------------------------------------------------------------------------------------

namespace {
constexpr float kWashVeil = 0.12f;     // the ground's colour over a blurred poster
constexpr float kTopH = 220, kTopAlpha = 0.6f;   // behind the clock and the source
constexpr float kFootH = 330;                    // into the page
constexpr float kWideFrom = 0.448f;              // a wide "poster" starts here (fraction of the width)
constexpr float kShadow = 110, kShadowDown = 20, kShadowAlpha = 0.42f;

// The sharp poster, at the right and clear of the clock.
wnk::Rect poster_rect(const wnk::Rect &f, float top) {
    const float h = std::min(549.0f, f.h - 250), w = std::round(h / 1.5f);
    return {f.x + f.w - 150 - w, f.y + top, w, h};
}

// The poster's shadow at a point, 0..1.
float shadow_at(float x, float y, const wnk::Rect &p) {
    // Starts a little inside the poster, so it is already fading at the edges and round at the corners.
    constexpr float in = 50;
    const float dx = std::max({p.x + in - x, x - (p.x + p.w - in), 0.0f});
    const float dy = std::max({p.y + kShadowDown + in - y, y - (p.y + kShadowDown + p.h - in), 0.0f});
    return kShadowAlpha * fade_at(std::min(1.0f, std::sqrt(dx * dx + dy * dy) / (kShadow + in)));
}

wnk::render::TextureId shadow_texture(wnk::render::Renderer &r, const wnk::Rect &p) {
    static Shared s;
    static float w = 0, h = 0;
    if (s.renderer == &r && w == p.w && h == p.h) return s.texture;
    if (s.renderer == &r) r.destroy_texture(s.texture);
    constexpr int tw = 128, th = 176;
    const float aw = p.w + kShadow * 2, ah = p.h + kShadow * 2 + kShadowDown;
    std::vector<uint8_t> px(static_cast<size_t>(tw) * th * 4, 0);
    for (int y = 0; y < th; y++) {
        for (int x = 0; x < tw; x++) {
            const float a = shadow_at((x + 0.5f) / tw * aw - kShadow, (y + 0.5f) / th * ah - kShadow, {0, 0, p.w, p.h});
            px[static_cast<size_t>(y * tw + x) * 4 + 3] = static_cast<uint8_t>(a * 255 + 0.5f);
        }
    }
    w = p.w, h = p.h;
    s = {&r, r.create_texture(tw, th, px.data())};
    return s.texture;
}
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
        image_in_ = 0;
    }
    image_->set_visible(!url.empty());
    blur_.set_url(url);
    invalidate();
}

void HeroArt::layout_content(Ui &ui, const wnk::Rect &c) {
    if (poster_) {
        image_->layout(ui, poster_rect(c, poster_top_));
    } else if (wide_poster_ > 0) {
        const float x = std::floor(c.w * kWideFrom), w = c.w - x;
        image_->layout(ui, {c.x + x, c.y, w, std::min(c.h, std::round(w / wide_poster_))});
    } else {
        // 16:9 over the whole width, cropped a little above the middle (faces, titles).
        const float h = std::max(c.h, c.w * 9 / 16);
        image_->layout(ui, {c.x, c.y - std::round((h - c.h) * 0.4f), c.w, h});
    }
}

void HeroArt::update(Ui &ui, float dt) {
    View::update(ui, dt);
    const auto &b = blur_.image();
    if (shape_unknown_) {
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
    if (b && b->id != bright_id_) {
        bright_id_ = b->id;
        double sum = 0;
        size_t n = 0;
        for (int y = 0; y < b->height; y++) {
            for (int x = 0; x < b->width * 6 / 10; x++, n++) {
                const uint8_t *p = &b->rgba[static_cast<size_t>(y * b->width + x) * 4];
                sum += p[0] * 0.3 + p[1] * 0.59 + p[2] * 0.11;
            }
        }
        bright_ = n > 0 ? static_cast<float>(sum / static_cast<double>(n) / 255) : 0;
    }
    const bool ready = image_->state() == ImageView::State::Ready && !shape_unknown_;
    image_in_ = ready ? std::min(1.0f, image_in_ + dt * 4) : 0;
    image_->set_opacity(image_in_);
    const auto want = b ? b->tone : theme::kBackground;
    wash_in_ = wash_ == wnk::render::kNoTexture ? 0 : std::min(1.0f, wash_in_ + dt * 4);
    shown_ = std::fabs(want.r - shown_.r) + std::fabs(want.g - shown_.g) + std::fabs(want.b - shown_.b) < 0.004f
                 ? want : mix(shown_, want, std::min(1.0f, dt * 5));
}

// Brighter artwork is darkened more, and further, so white text reads on any of it.
float HeroArt::left_alpha() const { return wide_poster_ > 0 ? 0.6f : std::min(0.96f, 0.82f + bright_ * 0.22f); }
float HeroArt::left_extent() const { return std::min(0.95f, 0.68f + bright_ * 0.35f); }

wnk::Rect HeroArt::wash_uv() const {
    const wnk::Rect f = frame();
    const float v = std::min(1.0f, (f.h / f.w) * static_cast<float>(soft_.width) / static_cast<float>(soft_.height));
    return {0, (1 - v) * 0.4f, 1, v};
}

wnk::render::Color HeroArt::ground_at(float x, float y) const {
    const wnk::Rect f = frame();
    auto c = shown_;
    if (wash_ != wnk::render::kNoTexture && !soft_.rgba.empty()) {
        const wnk::Rect uv = wash_uv();
        const int px = std::clamp(static_cast<int>((x - f.x) / f.w * soft_.width), 0, soft_.width - 1);
        const int py = std::clamp(static_cast<int>((uv.y + (y - f.y) / f.h * uv.h) * soft_.height), 0, soft_.height - 1);
        const uint8_t *p = &soft_.rgba[static_cast<size_t>(py * soft_.width + px) * 4];
        c = mix(shown_, {p[0] / 255.0f, p[1] / 255.0f, p[2] / 255.0f, 1}, wash_in_ * (1 - kWashVeil));
    }
    auto over = [&c](wnk::render::Color s, float a) { c = mix(c, s, a); };
    over(theme::kScrim, left_alpha() * fade_at(std::clamp((x - f.x) / (f.w * left_extent()), 0.0f, 1.0f)));
    over(theme::kScrim, kTopAlpha * fade_at(std::clamp((y - f.y) / kTopH, 0.0f, 1.0f)));
    over(theme::kBackground, 1 - fade_at(std::clamp((y - f.y - f.h + kFootH) / (kFootH - 20), 0.0f, 1.0f)));
    over({0, 0, 0, 1}, shadow_at(x, y, poster_rect(f, poster_top_)));
    return c;
}

void HeroArt::draw_scrims(Ui &ui) const {
    auto &r = ui.renderer();
    const wnk::Rect f = frame();
    draw_fade(ui, {f.x, f.y, std::floor(f.w * left_extent()), f.h}, theme::kScrim.with_alpha(left_alpha()));
    const auto down = fade_texture(r, true);
    if (wide_poster_ <= 0) r.draw_image(down, {f.x, f.y, f.w, kTopH}, ui.fade(theme::kScrim.with_alpha(kTopAlpha)));
    // Solid a little before its end: where the two meet nothing of the picture is left.
    r.draw_image(down, {f.x, f.y + f.h - kFootH, f.w, kFootH - 20}, ui.fade(theme::kBackground), {0, 1, 1, -1});
    r.fill_rect({f.x, f.y + f.h - 24, f.w, 28}, ui.fade(theme::kBackground));
}

bool HeroArt::empty() const {
    const auto &b = theme::kBackground;
    return !image_->visible() && shown_.r == b.r && shown_.g == b.g && shown_.b == b.b;
}

void HeroArt::draw(Ui &ui) {
    auto &r = ui.renderer();
    const wnk::Rect f = frame();
    if (empty()) return;  // the page as it is
    // Short of the bottom, which is the page's colour: no line of the picture is left along the edge.
    const wnk::Rect g{f.x, f.y, f.w, f.h - 8};
    r.fill_rect(g, ui.fade(shown_));
    const auto &b = blur_.image();
    if (!poster_ || shape_unknown_ || !image_->visible() || !b || b->width <= 0 || b->height <= 0 || f.w <= 0) {
        if (wash_ != wnk::render::kNoTexture) drop_wash();
    } else {
        if (wash_id_ != b->id || renderer_ != &r) {
            drop_wash();
            renderer_ = &r;
            // Softer than the glass panels' copy: colours and light, not a second picture.
            wnk::image::ImageRGBA src;
            src.width = b->width, src.height = b->height, src.pixels = b->rgba;
            soft_ = glass::blur(src, 64, 5);
            if (!soft_.rgba.empty()) wash_ = r.create_texture(soft_.width, soft_.height, soft_.rgba.data());
            wash_id_ = b->id;
        }
        if (wash_ != wnk::render::kNoTexture) {
            r.draw_image(wash_, g, ui.fade(wnk::render::kWhite.with_alpha(wash_in_ * (1 - kWashVeil))), wash_uv());
        }
    }
    if (!poster_) return;  // over the picture: draw_over
    draw_scrims(ui);
    if (image_->visible() && image_in_ > 0) {
        const wnk::Rect p = image_->frame();
        r.draw_image(shadow_texture(r, p), {p.x - kShadow, p.y - kShadow, p.w + kShadow * 2, p.h + kShadow * 2 + kShadowDown},
                     ui.fade(wnk::render::kWhite.with_alpha(image_in_)));
    }
}

void HeroArt::draw_over(Ui &ui) {
    auto &r = ui.renderer();
    const wnk::Rect f = frame(), p = image_->frame();
    if (empty()) return;
    if (poster_) {
        if (!image_->visible() || image_in_ <= 0) return;
        // The ground is so soft that one colour per corner passes for it.
        const float q = theme::kRadius * 0.15f, x1 = p.x + p.w - q, y1 = p.y + p.h - q;
        wnk::render::Color g[4] = {ground_at(p.x + q, p.y + q), ground_at(x1, p.y + q), ground_at(p.x + q, y1), ground_at(x1, y1)};
        for (auto &c : g) c.a = image_in_;
        round_corners(ui, p, theme::kRadius, g);
        return;
    }
    if (wide_poster_ > 0 && image_->visible() && image_in_ > 0) {
        // The picture into its ground: at the left, under the clock, and at its foot.
        draw_fade(ui, {p.x - 1, f.y, std::floor(p.w * 0.36f), p.h}, shown_);
        const auto down = fade_texture(r, true);
        const auto c = ui.fade(shown_.with_alpha(0.92f));
        r.fill_rect({p.x, f.y, p.w, 90}, c);
        r.draw_image(down, {p.x, f.y + 90, p.w, 110}, c);
        const float foot = std::floor(p.h * 0.3f);
        r.draw_image(down, {p.x, p.y + p.h - foot, p.w, foot + 1}, ui.fade(shown_), {0, 1, 1, -1});
    }
    draw_scrims(ui);
}

}  // namespace csweb::ui
