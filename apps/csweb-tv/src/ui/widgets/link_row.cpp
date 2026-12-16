// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/widgets/link_row.hpp"

#include "settings/preferences.hpp"

namespace csweb::ui {

player::LinkPreferences link_preferences(const app::Services &s) {
    player::LinkPreferences p;
    p.prefer_dolby_vision = settings::prefer_dolby_vision(*s.settings);
    p.prefer_dolby_atmos = settings::prefer_dolby_atmos(*s.settings);
    p.device_dolby_vision = (s.device.dolby_vision == true);
    p.device_dolby_atmos = (s.device.dolby_atmos == true);
    return p;
}

std::vector<std::string> link_tags(const runtime::Link &l) {
    std::vector<std::string> tags;
    std::string q = runtime::quality_label(l.quality);
    if (q.empty()) {
        if (player::is_4k(l)) q = "4K";
        else if (player::is_1080p(l)) q = "1080p";
        else if (player::is_720p(l)) q = "720p";
    }
    if (!q.empty()) tags.push_back(q);
    if (player::is_dolby_vision(l)) tags.push_back("Vision");
    if (player::is_dolby_atmos(l)) tags.push_back("Atmos");
    return tags;
}

std::unique_ptr<SheetRow> make_link_row(const runtime::Link &l, bool failed, wnk::ui::ClickHandler on_click) {
    std::string detail = l.source != l.name ? l.source : std::string();
    if (!player::playable(l)) detail = "Not supported: " + player::unsupported_reason(l);
    else if (failed) detail = "Did not play";
    auto row = std::make_unique<SheetRow>(l.name.empty() ? l.source : l.name, detail, std::move(on_click));
    for (const std::string &t : link_tags(l)) row->add_tag(t);
    return row;
}

}  // namespace csweb::ui
