// SPDX-License-Identifier: GPL-3.0-or-later
//
// The dark clouds along the bottom of the splash, first-start and profile screens
// (docs/design/redesign). Add it first: everything else draws over it.
#pragma once

#include "wnk/ui/view.hpp"

namespace csweb::ui {

class CloudHills : public wnk::ui::View {
 public:
    CloudHills() { set_width(wnk::ui::Dim::fill()).set_height(wnk::ui::Dim::fill()); }

 protected:
    void draw(wnk::ui::Ui &ui) override;
};

}  // namespace csweb::ui
