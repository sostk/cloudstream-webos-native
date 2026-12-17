// SPDX-License-Identifier: GPL-3.0-or-later
//
// CloudStream shows a title's plot and its episodes' descriptions through HtmlCompat.fromHtml
// (FROM_HTML_MODE_LEGACY), so a plugin may hand over HTML ("<div>", "<br>", "&amp;") and the phone
// shows formatted text. Labels here draw plain text, so the plot is turned into the text Android
// would show first.
#pragma once

#include <string>
#include <string_view>

namespace csweb::core {

// The text Android's legacy fromHtml shows for `html`, without its styling:
// - runs of spaces, tabs and line breaks become one space, none at the start of a line;
// - <br> starts a new line; <p>, <div>, <h1>..<h6>, <blockquote>, <ul>, <ol>, <li>, <table> and
//   <tr> are set apart by an empty line, and each <li> starts with "• ";
// - other tags, comments and the contents of <script> and <style> are dropped;
// - character references (&amp; &#39; &#x2019; and the common named ones) are decoded, an unknown
//   one is kept as written; a '<' that does not open a tag is text;
// - the result is trimmed.
std::string html_to_text(std::string_view html);

}  // namespace csweb::core
