// SPDX-License-Identifier: GPL-3.0-or-later
#include "ui/theme/theme.hpp"

namespace csweb::ui::theme {

Color avatar_colour(int index) {
    static const Color colours[] = {Color::hex(0x8CC4FFFF), Color::hex(0xFFB3C7FF), Color::hex(0x8CF0C4FF),
                                    Color::hex(0xFF9A62FF), Color::hex(0xC9B2FFFF), Color::hex(0x9DA8FFFF)};
    return colours[index >= 0 && index < 6 ? index : 0];
}

wnk::ui::Theme make_kit_theme() {
    wnk::ui::Theme t;
    t.background = kBackground;
    t.surface = kSurface;
    t.raised = kSurface;
    t.raised_focused = kSurfaceRaised;
    t.text = kText;
    t.text_muted = kTextMuted;
    t.text_disabled = Color::hex(0x9296A1FF);
    t.accent = kAccent;
    t.focus_ring = kFocusFill;
    t.focus_fill = true;  // settings rows turn white when focused, as every other control
    t.focus_fill_color = kFocusFill;
    t.on_focus_fill = kOnFocus;
    t.on_focus_fill_muted = kOnFocusMuted;
    t.toast = kMenu;
    t.toast_text = kText;
    t.scrim = Color::hex(0x00000099);
    t.placeholder = Color::hex(0x4B4F5AFF);  // also a switch that is off: must show on a row
    t.radius = kRadius;
    t.ring_width = 4;
    t.ring_gap = 6;
    t.text_size = kBody;
    t.small_size = kCaption;
    t.title_size = kTitle;
    return t;
}

}  // namespace csweb::ui::theme
