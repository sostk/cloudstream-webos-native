// SPDX-License-Identifier: GPL-3.0-or-later
#include "core/html_text.hpp"

#include <cctype>
#include <cstdint>

namespace csweb::core {

namespace {

bool is_space(char c) { return c == ' ' || c == '\n' || c == '\t' || c == '\r' || c == '\f'; }

char lower(char c) { return static_cast<char>(std::tolower(static_cast<unsigned char>(c))); }

void append_utf8(std::string &out, uint32_t cp) {
    if (cp == 0 || cp > 0x10FFFF || (cp >= 0xD800 && cp <= 0xDFFF)) cp = 0xFFFD;
    if (cp < 0x80) {
        out += static_cast<char>(cp);
    } else if (cp < 0x800) {
        out += static_cast<char>(0xC0 | (cp >> 6));
        out += static_cast<char>(0x80 | (cp & 0x3F));
    } else if (cp < 0x10000) {
        out += static_cast<char>(0xE0 | (cp >> 12));
        out += static_cast<char>(0x80 | ((cp >> 6) & 0x3F));
        out += static_cast<char>(0x80 | (cp & 0x3F));
    } else {
        out += static_cast<char>(0xF0 | (cp >> 18));
        out += static_cast<char>(0x80 | ((cp >> 12) & 0x3F));
        out += static_cast<char>(0x80 | ((cp >> 6) & 0x3F));
        out += static_cast<char>(0x80 | (cp & 0x3F));
    }
}

struct Named {
    const char *name;
    uint32_t cp;
};

constexpr Named kNamed[] = {
    {"amp", '&'},       {"lt", '<'},        {"gt", '>'},        {"quot", '"'},      {"apos", '\''},
    {"nbsp", 0xA0},     {"hellip", 0x2026}, {"mdash", 0x2014},  {"ndash", 0x2013},  {"lsquo", 0x2018},
    {"rsquo", 0x2019},  {"ldquo", 0x201C},  {"rdquo", 0x201D},  {"laquo", 0xAB},    {"raquo", 0xBB},
    {"copy", 0xA9},     {"reg", 0xAE},      {"trade", 0x2122},  {"bull", 0x2022},   {"middot", 0xB7},
    {"deg", 0xB0},      {"times", 0xD7},    {"eacute", 0xE9},   {"egrave", 0xE8},   {"aacute", 0xE1},
    {"agrave", 0xE0},   {"iacute", 0xED},   {"oacute", 0xF3},   {"uacute", 0xFA},   {"ntilde", 0xF1},
    {"ccedil", 0xE7},   {"auml", 0xE4},     {"ouml", 0xF6},     {"uuml", 0xFC},     {"szlig", 0xDF},
};

// The code point of the reference "&name;" whose name is `name`, or -1.
long decode_reference(std::string_view name) {
    if (name.empty()) return -1;
    if (name[0] == '#') {
        const bool hex = name.size() > 1 && (name[1] == 'x' || name[1] == 'X');
        const std::string_view digits = name.substr(hex ? 2 : 1);
        if (digits.empty() || digits.size() > 8) return -1;
        long v = 0;
        for (char c : digits) {
            int d;
            if (c >= '0' && c <= '9') d = c - '0';
            else if (hex && c >= 'a' && c <= 'f') d = c - 'a' + 10;
            else if (hex && c >= 'A' && c <= 'F') d = c - 'A' + 10;
            else return -1;
            v = v * (hex ? 16 : 10) + d;
        }
        return v;
    }
    for (const Named &n : kNamed) {
        if (name == n.name) return static_cast<long>(n.cp);
    }
    return -1;
}

bool is_block(std::string_view tag) {
    for (const char *b : {"p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "ul", "ol", "table", "tr"}) {
        if (tag == b) return true;
    }
    return false;
}

class Converter {
public:
    void text(char c) {
        if (is_space(c)) {
            // As HtmlToSpannedConverter.characters(): one space, never at the start of a line.
            if (out_.empty() || out_.back() == ' ' || out_.back() == '\n') return;
            out_ += ' ';
            return;
        }
        out_ += c;
    }

    void literal(uint32_t cp) {
        if (cp == 0xA0) {
            out_ += ' ';  // a non-breaking space stays, but drawn as a plain one
            return;
        }
        append_utf8(out_, cp);
    }

    void line_break() {
        trim_trailing_spaces();
        out_ += '\n';
    }

    // At least `n` line breaks at the end, as appendNewlines() in Android's Html; none at the start.
    void newlines(int n) {
        trim_trailing_spaces();
        if (out_.empty()) return;
        int have = 0;
        for (auto it = out_.rbegin(); it != out_.rend() && *it == '\n'; ++it) ++have;
        for (; have < n; ++have) out_ += '\n';
    }

    void raw(const char *s) { out_ += s; }

    std::string finish() {
        trim_trailing_spaces();
        while (!out_.empty() && out_.back() == '\n') out_.pop_back();
        std::string r;
        r.reserve(out_.size());
        for (size_t i = 0; i < out_.size(); ++i) {
            // No space left at the end of a line.
            if (out_[i] == ' ' && i + 1 < out_.size() && out_[i + 1] == '\n') continue;
            r += out_[i];
        }
        size_t start = 0;
        while (start < r.size() && (r[start] == ' ' || r[start] == '\n')) ++start;
        return r.substr(start);
    }

private:
    void trim_trailing_spaces() {
        while (!out_.empty() && out_.back() == ' ') out_.pop_back();
    }

    std::string out_;
};

// The index just past the '>' that ends the tag starting at `i`, skipping quoted attribute values;
// npos if the tag never ends.
size_t tag_end(std::string_view s, size_t i) {
    char quote = 0;
    for (; i < s.size(); ++i) {
        const char c = s[i];
        if (quote != 0) {
            if (c == quote) quote = 0;
        } else if (c == '"' || c == '\'') {
            quote = c;
        } else if (c == '>') {
            return i + 1;
        }
    }
    return std::string_view::npos;
}

// The index of "</name" (any case) at or after `from`, or npos.
size_t find_close(std::string_view s, size_t from, std::string_view name) {
    for (size_t i = s.find("</", from); i != std::string_view::npos; i = s.find("</", i + 2)) {
        if (i + 2 + name.size() > s.size()) return std::string_view::npos;
        bool same = true;
        for (size_t k = 0; k < name.size() && same; ++k) same = lower(s[i + 2 + k]) == name[k];
        if (same) return i;
    }
    return std::string_view::npos;
}

}  // namespace

std::string html_to_text(std::string_view s) {
    Converter c;
    size_t i = 0;
    while (i < s.size()) {
        const char ch = s[i];
        if (ch == '&') {
            const size_t semi = s.find(';', i + 1);
            if (semi != std::string_view::npos && semi - i <= 12) {
                const long cp = decode_reference(s.substr(i + 1, semi - i - 1));
                if (cp >= 0) {
                    c.literal(static_cast<uint32_t>(cp));
                    i = semi + 1;
                    continue;
                }
            }
            c.text(ch);
            ++i;
            continue;
        }
        if (ch != '<' || i + 1 >= s.size()) {
            c.text(ch);
            ++i;
            continue;
        }
        const char next = s[i + 1];
        if (next == '!' && s.compare(i, 4, "<!--") == 0) {
            const size_t end = s.find("-->", i + 4);
            i = end == std::string_view::npos ? s.size() : end + 3;
            continue;
        }
        const bool closing = next == '/';
        const size_t name_at = i + (closing ? 2 : 1);
        const bool opens_tag = next == '!' || next == '?' ||
                               (name_at < s.size() && std::isalpha(static_cast<unsigned char>(s[name_at])));
        const size_t end = opens_tag ? tag_end(s, i + 1) : std::string_view::npos;
        if (end == std::string_view::npos) {
            c.text(ch);  // "a < b": not a tag
            ++i;
            continue;
        }
        std::string name;
        for (size_t k = name_at; k < end && std::isalnum(static_cast<unsigned char>(s[k])); ++k) name += lower(s[k]);
        i = end;
        if (next == '!' || next == '?') continue;
        if (!closing && (name == "script" || name == "style")) {
            const size_t close = find_close(s, i, name);
            const size_t close_end = close == std::string_view::npos ? std::string_view::npos : tag_end(s, close + 2);
            i = close_end == std::string_view::npos ? s.size() : close_end;
            continue;
        }
        if (name == "br") {
            if (!closing) c.line_break();
        } else if (name == "li") {
            c.newlines(2);
            if (!closing) c.raw("\xE2\x80\xA2 ");
        } else if (is_block(name)) {
            c.newlines(2);
        }
    }
    return c.finish();
}

}  // namespace csweb::core
