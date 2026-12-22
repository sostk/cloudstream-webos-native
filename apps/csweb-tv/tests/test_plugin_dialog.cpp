// SPDX-License-Identifier: GPL-3.0-or-later
// ui/dialogs/plugin_dialog_host: a plugin's settings screen is laid out as the plugin asked (widths in
// rows, menu rows across the dialog) and its settings are single rows, named by their text.
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include "ui/dialogs/plugin_dialog_host.hpp"

#include "wnk/render/font.hpp"
#include "wnk/ui/ui.hpp"

#include <memory>
#include <string>
#include <vector>

using namespace wnk;
using namespace wnk::ui;
using nlohmann::json;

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

struct Shown : Env {
    csweb::runtime::RuntimeClient runtime{[](csweb::core::ChildSpec *, std::string *) { return false; }, [](std::function<void()> f) { f(); }};
    csweb::ui::PluginDialogHost host{runtime, "/tmp"};
    explicit Shown(const std::string &children) {
        host.handle(ui, json::parse(R"({"event":"dialog","dialog":1,"title":"Settings","view":{"key":"v0","type":"column","children":[)" + children + "]}}"));
        for (int i = 0; i < 3; ++i) frame();
    }
    View *named(const std::string &key) { return find(ui.focused(), "plugin.dialog.v." + key); }
    static View *find(View *v, const std::string &name) {
        while (v != nullptr && v->parent() != nullptr) v = v->parent();
        return v == nullptr ? nullptr : down(v, name);
    }
    static View *down(View *v, const std::string &name) {
        if (v->name == name) return v;
        for (const auto &c : v->children()) if (View *f = down(c.get(), name)) return f;
        return nullptr;
    }
    bool drew(const std::string &t) const {
        for (const auto &x : r.texts) if (x == t) return true;
        return false;
    }
};

std::string entry(const std::string &n, const std::string &name) {
    return R"({"type":"row","children":[{"key":"n)" + n + R"(","type":"button","text":")" + n + R"("},{"type":"space"},{"type":"label","text":")" + name +
           R"(","weight":1.0},{"key":"d)" + n + R"(","type":"button","text":"\u2193"},{"type":"row","children":[{"key":"s)" + n +
           R"(","type":"switch","text":"","checked":true}]}]})";
}
}  // namespace

TEST("controls after a name with a weight end at the same place in every row") {
    Shown s(entry("1", "Short") + "," + entry("12", "A provider with a much longer name"));
    View *a = s.named("s1"), *b = s.named("s12");
    REQUIRE(a != nullptr);
    REQUIRE(b != nullptr);
    CHECK_EQ(a->frame().right(), b->frame().right());
    CHECK_EQ(s.named("d1")->frame().x, s.named("d12")->frame().x);
}

TEST("a menu row spans the dialog, in parts") {
    Shown s(R"({"key":"m","type":"button","text":"X  Links  Hide some  >","icon":"X","title":"Links","detail":"Hide some","trail":">","fill":true},
               {"key":"p","type":"button","text":"Plain"})");
    CHECK(s.named("m")->frame().w > 900);
    CHECK(s.named("p")->frame().w < 400);
    CHECK(s.drew("Links"));
    CHECK(s.drew("Hide some"));
}

TEST("a name and explanation beside a switch are one row, under the switch's own key") {
    Shown s(R"({"type":"row","children":[{"type":"column","weight":1.0,"children":[{"type":"label","text":"New providers"},{"type":"label","text":"Enable them"}]},
               {"type":"row","children":[{"key":"sw","type":"switch","text":"","checked":false}]}]})");
    View *v = s.named("sw");
    REQUIRE(v != nullptr);
    CHECK(v->frame().w > 900);
    CHECK_EQ(v->accessible_text(), std::string("New providers, Enable them, off"));
    input::ActionEvent e;
    e.action = input::Action::Confirm;
    e.phase = input::Phase::Press;
    s.ui.handle(e);
    e.phase = input::Phase::Release;
    s.ui.handle(e);
    CHECK_EQ(v->accessible_text(), std::string("New providers, Enable them, on"));
}

TEST("a row without widths too long for the dialog wraps its text and keeps its switch inside") {
    std::string words;
    for (int i = 0; i < 40; ++i) words += "word ";
    Shown s(R"({"type":"row","children":[{"type":"label","text":")" + words + R"("},{"key":"b","type":"button","text":"Test"}]})");
    CHECK(s.named("b")->frame().right() <= 960 + 600);
}
