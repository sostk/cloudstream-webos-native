// SPDX-License-Identifier: GPL-3.0-or-later
//
// The app's logs as one text file a user can send with a bug report (Settings → About → Share logs):
// this run's events, the previous run's (an app reopened after a crash), the plugin runtime's. Every
// line is masked again on the way out (wnk::log::redact, and cookie values), because the runtime's
// log is a child process's raw output that never went through the logger.
#pragma once

#include <cstddef>
#include <string>
#include <string_view>
#include <vector>

namespace csweb::core {

struct LogPart {
    std::string title;  // "This run (events.log)"
    std::string path;
};

// At most `max_bytes` from the end of the file, starting at a whole line. Empty, with *missing set,
// if it cannot be read.
std::string read_tail(const std::string &path, size_t max_bytes, bool *missing = nullptr);

// One line as it may leave the TV: credentials, query values, token-like path segments and cookie
// values masked.
std::string redact_log_line(std::string_view line);

// `header`, then each part under a "===== title =====" line, at most `max_bytes_each` of its end.
std::string log_bundle(const std::string &header, const std::vector<LogPart> &parts, size_t max_bytes_each);

// The last `max` warnings and errors of an events.log, oldest first, masked: what the share dialog
// shows on the screen when the logs cannot be fetched from it.
std::vector<std::string> recent_problems(std::string_view events_log, size_t max);

}  // namespace csweb::core
