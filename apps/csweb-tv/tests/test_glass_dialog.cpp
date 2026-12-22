// SPDX-License-Identifier: GPL-3.0-or-later
// ui/widgets/glass_dialog: a dialog is as tall as what it holds, and laying it out once settles it: a
// dialog whose list fills its body asks for no further layout (each one re-measures every row).
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include "ui/widgets/glass_dialog.hpp"

#include "wnk/render/font.hpp"
#include "wnk/ui/ui.hpp"

#include <memory>
#include <string>
#include <vector>

using namespace wnk;
using namespace wnk::ui;
using csweb::ui::GlassDialog;

namespace {
// Deterministic metrics: every code point is half the font size wide.
class FakeRenderer : public render::Renderer {
 public:
    std::vector<std::string> texts;
    int textures = 0, images = 0;
    render::CanvasMapping map;
    void set_logical_size(Size) override {}
    void begin_frame(int, int) override { texts.clear(); }
    const render::CanvasMapping &mapping() const override { return map; }
    void clear(render::Color) override {}
    void push_clip(const Rect &) override {}
    void pop_clip() override {}
    void push_translate(float, float) override {}
    void pop_translate() override {}
    void fill_rect(const Rect &, render::Color, float) override {}
    void stroke_rect(const Rect &, render::Color, float, float) override {}
    void draw_image(render::TextureId, const Rect &, render::Color, const Rect &) override { images++; }
    float draw_text(const render::TextStyle &s, Point, std::string_view t) override {
        texts.emplace_back(t);
        return measure_text(s, t);
    }
    float measure_text(const render::TextStyle &s, std::string_view t) const override {
        return static_cast<float>(render::decode_utf8(t).size()) * s.size * 0.5f;
    }
    float line_height(const render::TextStyle &s) const override { return s.size * 1.25f; }
    float ascent(const render::TextStyle &s) const override { return s.size; }
    void end_frame() override {}
    render::TextureId create_texture(int, int, const uint8_t *) override { return ++textures; }
    bool destroy_texture(render::TextureId) override { return true; }
    render::FontId load_font(std::vector<uint8_t>, std::string *) override { return 1; }
    render::FontId load_font_file(const std::string &, std::string *) override { return 1; }
    render::RenderStats stats() const override { return {}; }
    render::GpuInfo gpu_info() const override { return {}; }
};

struct Env {
    FakeRenderer r;
    Ui ui{r, Theme{}};
    void frame() {
        ui.update(1.0f / 60);
        r.begin_frame(1920, 1080);
        ui.draw();
    }
};
}  // namespace

TEST("a dialog with a list settles: no layout after the first while nothing changes") {
    Env env;
    auto d = std::make_unique<GlassDialog>("Settings");
    d->centred = true;
    auto &list = d->add_list();
    for (int i = 0; i < 40; ++i) list.add<Button>("Row " + std::to_string(i));
    env.ui.show_dialog(std::move(d));
    for (int i = 0; i < 3; ++i) env.frame();
    const uint64_t before = env.ui.stats().layouts;
    for (int i = 0; i < 5; ++i) env.frame();
    CHECK_EQ(env.ui.stats().layouts, before);
}

TEST("a short list makes a short dialog; a long one is as tall as the screen allows") {
    for (int rows : {2, 60}) {
        Env env;
        auto d = std::make_unique<GlassDialog>("Settings");
        d->centred = true;
        auto &list = d->add_list();
        for (int i = 0; i < rows; ++i) list.add<Button>("Row " + std::to_string(i));
        Dialog &shown = env.ui.show_dialog(std::move(d));
        env.frame();
        const float h = shown.children().front()->frame().h;
        if (rows == 2) CHECK(h < 600);
        else CHECK_EQ(h, 1080.0f - 2 * 40);
    }
}
