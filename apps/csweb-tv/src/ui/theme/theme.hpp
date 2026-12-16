// SPDX-License-Identifier: GPL-3.0-or-later
//
// The app's design tokens, from the approved mockups (docs/design/redesign/): neutral dark surfaces,
// colour from the artwork, CloudStream's blue for progress and choices, solid white for focus. Text
// to read is never under 30; only tags are smaller. Every colour and size a screen uses comes from here.
#pragma once

#include "wnk/render/color.hpp"
#include "wnk/ui/ui.hpp"

namespace csweb::ui::theme {

// Profile avatar colours (profiles::kAvatarColours of them).
wnk::render::Color avatar_colour(int index);

using wnk::render::Color;

// Colour roles
inline constexpr Color kBackground = Color::hex(0x15161AFF);
inline constexpr Color kMenu = Color::hex(0x202228FF);          // toasts
inline constexpr Color kScrim = Color::hex(0x0D0E12FF);         // over artwork, behind text and the side menu
inline constexpr Color kGlassFill = Color::hex(0xFFFFFF2B);     // buttons and the current menu item over artwork
inline constexpr Color kGlass = Color::hex(0x202228F2);         // panels over artwork or video
inline constexpr Color kGlassBorder = Color::hex(0xFFFFFF00);
inline constexpr Color kSurface = Color::hex(0x31343CFF);       // rows
inline constexpr Color kSurfaceRaised = Color::hex(0x41454FFF); // buttons, chips, the current menu item
inline constexpr Color kPanel = Color::hex(0x202228FF);         // side sheets, dialogs
inline constexpr Color kText = Color::hex(0xFFFFFFFF);
inline constexpr Color kTextSecondary = Color::hex(0xDDE0E6FF);
inline constexpr Color kTextMuted = Color::hex(0xDDE0E6FF);
inline constexpr Color kAccent = Color::hex(0x3D50FAFF);        // progress, chosen filters, switches: CloudStream's colorPrimary
inline constexpr Color kOnAccent = Color::hex(0xFFFFFFFF);
inline constexpr Color kFocusFill = Color::hex(0xFFFFFFFF);     // whatever has focus sits on this
inline constexpr Color kOnFocus = Color::hex(0x1B1C22FF);       // text on kFocusFill
inline constexpr Color kOnFocusMuted = Color::hex(0x50545FFF);
inline constexpr Color kTrack = Color::hex(0x777C88FF);         // the unfilled part of a progress bar
inline constexpr Color kOk = Color::hex(0x8CF0C4FF);
inline constexpr Color kWarn = Color::hex(0xFF9A62FF);
inline constexpr Color kPlaceholder = Color::hex(0x31343CFF);

// Type scale (logical px at 1920x1080)
inline constexpr float kHero = 104, kDisplay = 76, kTitle = 52, kHeadline = 42, kBody = 35, kLabel = 33,
                       kCaption = 31, kMicro = 30;

// Layout
inline constexpr float kSafeX = 96;        // horizontal safe margin (overscan)
inline constexpr float kSafeTop = 44;
inline constexpr float kMenuW = 172;       // the side menu of the main screens
inline constexpr float kContentX = 212;    // where content starts beside the menu
inline constexpr float kPillH = 88;
inline constexpr float kRadius = 26;
inline constexpr float kPosterW = 250, kPosterH = 375;   // 2:3 poster cards
inline constexpr float kStillW = 384, kStillH = 200;     // landscape cards

// The kit Theme the shell draws its own widgets (dialogs, toasts, form rows) with.
wnk::ui::Theme make_kit_theme();

}  // namespace csweb::ui::theme
