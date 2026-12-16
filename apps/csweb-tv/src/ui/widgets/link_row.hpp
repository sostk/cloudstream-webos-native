// SPDX-License-Identifier: GPL-3.0-or-later
//
// A provider's link as the viewer sees it, in the player's Sources and on a live stream's page: its
// name, where it is from or why it cannot play, and its quality as tags.
#pragma once

#include "app/services.hpp"
#include "player/link_priority.hpp"
#include "ui/widgets/sheet_row.hpp"

#include <memory>
#include <string>
#include <vector>

namespace csweb::ui {

// What the viewer and the TV prefer (Settings › Player), for ranking links.
player::LinkPreferences link_preferences(const app::Services &s);
std::vector<std::string> link_tags(const runtime::Link &l);
std::unique_ptr<SheetRow> make_link_row(const runtime::Link &l, bool failed, wnk::ui::ClickHandler on_click);

}  // namespace csweb::ui
