// SPDX-License-Identifier: GPL-3.0-or-later
#include "core/log_bundle.hpp"

#include "wnk/log.hpp"

#include <algorithm>
#include <cctype>
#include <fstream>

namespace csweb::core {

namespace {

bool iequals_at(std::string_view s, size_t at, std::string_view word) {
    if (at + word.size() > s.size()) return false;
    for (size_t i = 0; i < word.size(); i++) {
        if (std::tolower(static_cast<unsigned char>(s[at + i])) != word[i]) return false;
    }
    return true;
}

// "Cookie: a=1; b=2", "set-cookie=…", "\"cookie\":\"…\"": everything after the name's separator, to
// the end of the line, is a cookie's value.
std::string mask_cookies(std::string line) {
    for (size_t i = 0; i < line.size(); i++) {
        if (!iequals_at(line, i, "cookie")) continue;
        size_t j = i + 6;
        while (j < line.size() && (line[j] == '"' || line[j] == '\'' || line[j] == ' ')) j++;
        if (j < line.size() && (line[j] == ':' || line[j] == '=')) {
            return line.substr(0, j + 1) + " <redacted>";
        }
    }
    return line;
}

}  // namespace

std::string read_tail(const std::string &path, size_t max_bytes, bool *missing) {
    if (missing) *missing = false;
    std::ifstream in(path, std::ios::binary | std::ios::ate);
    if (!in) {
        if (missing) *missing = true;
        return {};
    }
    const std::streamoff size = in.tellg();
    const std::streamoff from = size > static_cast<std::streamoff>(max_bytes) ? size - static_cast<std::streamoff>(max_bytes) : 0;
    in.seekg(from);
    std::string text(static_cast<size_t>(size - from), '\0');
    in.read(text.data(), static_cast<std::streamsize>(text.size()));
    text.resize(static_cast<size_t>(in.gcount()));
    if (from > 0) {  // cut in the middle of a line: start at the next one
        const size_t nl = text.find('\n');
        text.erase(0, nl == std::string::npos ? text.size() : nl + 1);
    }
    return text;
}

std::string redact_log_line(std::string_view line) { return mask_cookies(wnk::log::redact(line)); }

std::string log_bundle(const std::string &header, const std::vector<LogPart> &parts, size_t max_bytes_each) {
    std::string out = header;
    if (!out.empty() && out.back() != '\n') out += '\n';
    for (const LogPart &p : parts) {
        out += "\n===== " + p.title + " =====\n";
        bool missing = false;
        const std::string text = read_tail(p.path, max_bytes_each, &missing);
        if (missing) {
            out += "(none)\n";
            continue;
        }
        size_t at = 0;
        while (at < text.size()) {
            size_t nl = text.find('\n', at);
            if (nl == std::string::npos) nl = text.size();
            out += redact_log_line(std::string_view(text).substr(at, nl - at));
            out += '\n';
            at = nl + 1;
        }
    }
    return out;
}

std::vector<std::string> recent_problems(std::string_view events_log, size_t max) {
    std::vector<std::string> out;
    size_t at = 0;
    while (at < events_log.size()) {
        size_t nl = events_log.find('\n', at);
        if (nl == std::string_view::npos) nl = events_log.size();
        const std::string_view line = events_log.substr(at, nl - at);
        // "<ms> <LEVEL> [<category>] (<tid>) <message>", the time right-aligned.
        size_t i = line.find_first_not_of(' ');
        while (i < line.size() && std::isdigit(static_cast<unsigned char>(line[i]))) i++;
        const std::string_view level = i < line.size() ? line.substr(i + 1, line.find(' ', i + 1) - (i + 1)) : std::string_view();
        if (level == "WARN" || level == "ERROR" || level == "FATAL") {
            out.push_back(redact_log_line(line));
            if (out.size() > max) out.erase(out.begin());
        }
        at = nl + 1;
    }
    return out;
}

}  // namespace csweb::core
