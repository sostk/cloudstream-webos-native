// SPDX-License-Identifier: GPL-3.0-or-later
//
// CH up and down move a long list by a page of rows.
#pragma once

#include "wnk/input/input.hpp"
#include "wnk/ui/ui.hpp"

namespace csweb::ui {

// `list`: rows as its children, each focusable or holding something focusable (others are skipped).
// False when the key is not CH, or focus is not in the list and cannot go there.
bool page_list(wnk::ui::Ui &ui, wnk::ui::View &list, const wnk::input::ActionEvent &e, int rows = 8);

}  // namespace csweb::ui
