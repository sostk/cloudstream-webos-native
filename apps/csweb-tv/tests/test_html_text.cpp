// SPDX-License-Identifier: GPL-3.0-or-later
// core/html_text: plots and descriptions shown as CloudStream shows them through fromHtml.
#define WNK_TEST_MAIN
#include "wnk_test.hpp"

#include "core/html_text.hpp"

using csweb::core::html_to_text;

TEST("plain_text_is_kept") {
    CHECK_EQ(html_to_text("A rabbit takes revenge."), std::string("A rabbit takes revenge."));
    CHECK_EQ(html_to_text(""), std::string());
}

TEST("whitespace_collapses_as_in_html") {
    // fromHtml joins the lines of plain text too, as CloudStream shows them.
    CHECK_EQ(html_to_text("  One\n\ntwo \t three  "), std::string("One two three"));
}

TEST("internet_archive_description") {
    CHECK_EQ(html_to_text("4k 60fps version of Big Buck Bunny\n<div>\n<br>\n</div>\n<div>Blender Foundation, "
                          "<a href=\"https://peach.blender.org/\">peach.blender.org</a></div>"),
             std::string("4k 60fps version of Big Buck Bunny\n\n\nBlender Foundation, peach.blender.org"));
}

TEST("breaks_and_blocks") {
    CHECK_EQ(html_to_text("a<br>b<BR/>c"), std::string("a\nb\nc"));
    CHECK_EQ(html_to_text("<p>One</p><p>Two</p>"), std::string("One\n\nTwo"));
    CHECK_EQ(html_to_text("<h2>Plot</h2>Text"), std::string("Plot\n\nText"));
    CHECK_EQ(html_to_text("Cast:<ul><li>A</li><li>B</li></ul>"), std::string("Cast:\n\n\xE2\x80\xA2 A\n\n\xE2\x80\xA2 B"));
    CHECK_EQ(html_to_text("<b>Bold</b> and <i class='x'>italic</i>"), std::string("Bold and italic"));
}

TEST("references") {
    CHECK_EQ(html_to_text("Tom &amp; Jerry &lt;3 &quot;hi&quot; it&#39;s it&#x2019;s"),
             std::string("Tom & Jerry <3 \"hi\" it's it\xE2\x80\x99s"));
    CHECK_EQ(html_to_text("caf&eacute;&hellip;"), std::string("caf\xC3\xA9\xE2\x80\xA6"));
    CHECK_EQ(html_to_text("a&nbsp;&nbsp;b"), std::string("a  b"));
    CHECK_EQ(html_to_text("AT&T &unknown; &#xZZ; & so"), std::string("AT&T &unknown; &#xZZ; & so"));
    CHECK_EQ(html_to_text("&#0;&#xD800;&#99999999;"), std::string("\xEF\xBF\xBD\xEF\xBF\xBD\xEF\xBF\xBD"));
}

TEST("not_tags_and_dropped_parts") {
    CHECK_EQ(html_to_text("1 < 2 and 3 <4"), std::string("1 < 2 and 3 <4"));
    CHECK_EQ(html_to_text("x <3"), std::string("x <3"));
    CHECK_EQ(html_to_text("a<!-- note -->b<!DOCTYPE html>c"), std::string("abc"));
    CHECK_EQ(html_to_text("a<script>if (x < 1) y = '</p>';</script>b<style>p{}</STYLE>c"), std::string("abc"));
    CHECK_EQ(html_to_text("<a title=\"a > b\">link</a>"), std::string("link"));
    CHECK_EQ(html_to_text("unclosed <b"), std::string("unclosed <b"));
}
