// SPDX-License-Identifier: GPL-3.0-or-later
// The bundled fallback fonts (CMakeLists.txt, src/main.cpp) cover what providers put in names: CineStream
// writes its source names in Mathematical Sans-Serif Bold (toSansSerifBold: A-Z, a-z, 0-9), which the
// app's own font lacks and showed as boxes (#53).
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include <wnk/render/font.hpp>

#include <memory>
#include <string>

using wnk::render::FontFace;

namespace {

std::unique_ptr<FontFace> open(const char *path) {
    std::string err;
    auto face = FontFace::from_file(path, &err);
    if (!face) std::fprintf(stderr, "%s: %s\n", path, err.c_str());
    return face;
}

}  // namespace

TEST("math_font_covers_sans_serif_bold") {
    auto math = open(CSWEB_MATH_FONT);
    CHECK(math != nullptr);
    if (!math) return;
    int missing = 0;
    for (char32_t c = 0; c < 26; ++c) {
        missing += !math->covers(0x1D5D4 + c);  // A-Z
        missing += !math->covers(0x1D5EE + c);  // a-z
    }
    for (char32_t c = 0; c < 10; ++c) missing += !math->covers(0x1D7EC + c);  // 0-9
    CHECK_EQ(missing, 0);
}

TEST("app_font_lacks_them") {
    // Why the fallback is needed: if the app font ever covers them, this test says so.
    auto regular = open(CSWEB_APP_FONT);
    CHECK(regular != nullptr);
    if (regular) CHECK(!regular->covers(0x1D5D4));
}

TEST("emoji_font_covers_provider_symbols") {
    auto emoji = open(CSWEB_EMOJI_FONT);
    CHECK(emoji != nullptr);
    if (!emoji) return;
    for (char32_t c : {U'⚡', U'\U0001F3AC', U'\U0001F4FA', U'\U0001F310'}) CHECK(emoji->covers(c));
}
