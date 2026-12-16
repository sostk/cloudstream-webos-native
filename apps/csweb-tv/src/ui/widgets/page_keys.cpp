// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/page_keys.hpp"

#include <algorithm>
#include <vector>

namespace csweb::ui {

using namespace wnk::ui;

namespace {
View *first_focusable(View &v) {
    if (!v.visible()) return nullptr;
    if (v.focusable()) return &v;
    for (const auto &c : v.children()) if (View *f = first_focusable(*c)) return f;
    return nullptr;
}
}  // namespace

bool page_list(Ui &ui, View &list, const wnk::input::ActionEvent &e, int rows) {
    using wnk::input::Action;
    const bool down = e.action == Action::ChannelDown;
    if ((!down && e.action != Action::ChannelUp) || e.phase == wnk::input::Phase::Release) return false;
    std::vector<View *> stops;
    int at = -1;
    for (const auto &c : list.children()) {
        View *f = first_focusable(*c);
        if (f == nullptr) continue;
        if (ui.has_focus_within(c.get())) at = static_cast<int>(stops.size());
        stops.push_back(f);
    }
    if (stops.empty() || (at < 0 && !down)) return false;
    const int to = at < 0 ? 0 : std::clamp(at + (down ? rows : -rows), 0, static_cast<int>(stops.size()) - 1);
    if (to != at) ui.focus(stops[static_cast<size_t>(to)]);
    return true;
}

}  // namespace csweb::ui
